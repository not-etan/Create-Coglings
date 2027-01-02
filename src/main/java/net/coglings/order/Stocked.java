package net.coglings.order;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.Create;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.coglings.ModRegistry;
import net.coglings.entity.Cogling;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * What a player always wants on them. It is written on their Order Pad, and a Postie with nothing else to do looks whether its packager has to send more.
 * It is always a Postie that orders, for somebody it can get to, so no packages pile up while the player is away.
 */
public final class Stocked {
    private Stocked() {}

    /** One kind of thing, and how many of it. */
    public record Thing(ItemStack what, int count) {
        static final Codec<Thing> CODEC = RecordCodecBuilder.create(i -> i.group(ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(Thing::what), Codec.intRange(1, 10_000).fieldOf("count").forGetter(Thing::count)).apply(i, Thing::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Thing> STREAM_CODEC = StreamCodec.composite(ItemStack.STREAM_CODEC, Thing::what, ByteBufCodecs.VAR_INT, Thing::count, Thing::new);
        @Override public boolean equals(Object o) { return o instanceof Thing t && t.count == count && ItemStack.isSameItemSameComponents(t.what, what); }
        @Override public int hashCode() { return 31 * ItemStack.hashItemAndComponents(what) + count; }
    }

    public static final Codec<List<Thing>> CODEC = Thing.CODEC.listOf(0, OrderPacket.KINDS);
    public static final StreamCodec<RegistryFriendlyByteBuf, List<Thing>> STREAM_CODEC = Thing.STREAM_CODEC.apply(ByteBufCodecs.list(OrderPacket.KINDS));

    /** Ordered and not in the player's hands yet. */
    private static final class Coming {
        private final ItemStack what;
        private final long until;
        private int count;

        private Coming(ItemStack what, int count, long until) {
            this.what = what;
            this.count = count;
            this.until = until;
        }
    }

    /** Ticks: between two looks at the same player, and how long an order counts as being on its way. */
    private static final int LOOK = 60, WAIT = 24000, STACKS = 9;
    private static final Map<UUID, List<Coming>> COMING = new HashMap<>();
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    public static List<Thing> of(ItemStack pad) { return pad.getOrDefault(ModRegistry.KEEP.get(), List.of()); }
    public static int most(ItemStack what) { return what.getMaxStackSize() * STACKS; }

    static void write(ItemStack pad, List<BigItemStack> wanted) {
        List<Thing> all = new ArrayList<>();
        for (BigItemStack s : wanted) if (Returns.fits(s.stack) && s.count > 0 && all.size() < OrderPacket.KINDS && all.stream().noneMatch(t -> ItemStack.isSameItemSameComponents(t.what, s.stack))) all.add(new Thing(s.stack.copyWithCount(1), Math.min(s.count, most(s.stack))));
        if (all.isEmpty()) pad.remove(ModRegistry.KEEP.get());
        else pad.set(ModRegistry.KEEP.get(), List.copyOf(all));
    }

    /** With them, also in the packages that they haven't opened yet, and in their other hand. */
    private static int has(Player p, ItemStack what) {
        int n = Returns.has(p, what);
        Inventory pockets = p.getInventory();
        for (ItemStack s : pockets.offhand) if (ItemStack.isSameItemSameComponents(s, what)) n += s.getCount();
        for (ItemStack s : pockets.items) if (PackageItem.isPackage(s)) {
            ItemStackHandler in = PackageItem.getContents(s);
            for (int i = 0; i < in.getSlots(); i++) if (ItemStack.isSameItemSameComponents(in.getStackInSlot(i), what)) n += in.getStackInSlot(i).getCount();
        }
        return n;
    }

    private static List<ItemStack> pads(Player p) {
        List<ItemStack> all = new ArrayList<>();
        for (List<ItemStack> l : List.of(p.getInventory().items, p.getInventory().offhand)) for (ItemStack s : l) if (s.getItem() instanceof OrderPadItem && OrderPadItem.network(s) != null && !of(s).isEmpty()) all.add(s);
        return all;
    }

    /** A Postie with time to spare, at its packager. */
    public static void look(Cogling c, BlockPos packager, Predicate<ServerPlayer> near) {
        long now = c.level().getGameTime();
        for (Player q : c.level().players()) {
            if (!(q instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) continue;
            Long next = NEXT.get(p.getUUID());
            if (next != null && now < next && next - now <= LOOK || !near.test(p)) continue;
            for (ItemStack pad : pads(p)) {
                UUID id = OrderPadItem.network(pad);
                if (!Returns.belongs(c.level(), packager, id)) continue;
                NEXT.put(p.getUUID(), now + LOOK);
                if (Create.LOGISTICS.mayInteract(id, p) && p.getInventory().getFreeSlot() >= 0) order(p, id, of(pad), now);
            }
        }
    }

    /** More of everything of which less than half is left. */
    private static void order(ServerPlayer p, UUID id, List<Thing> wanted, long now) {
        List<Coming> coming = COMING.computeIfAbsent(p.getUUID(), u -> new ArrayList<>());
        coming.removeIf(o -> o.count <= 0 || now >= o.until || o.until - now > WAIT);
        List<BigItemStack> items = new ArrayList<>();
        var there = LogisticsManager.getSummaryOfNetwork(id, true);
        for (Thing t : wanted) {
            if (coming.stream().anyMatch(o -> ItemStack.isSameItemSameComponents(o.what, t.what))) continue;
            int has = has(p, t.what);
            int n = has * 2 >= t.count ? 0 : Math.min(t.count - has, there.getCountOf(t.what));
            if (n > 0) items.add(new BigItemStack(t.what.copyWithCount(1), n));
        }
        if (items.isEmpty() || !LogisticsManager.broadcastPackageRequest(id, LogisticallyLinkedBehaviour.RequestType.PLAYER, PackageOrderWithCrafts.simple(items), null, p.getGameProfile().getName())) return;
        for (BigItemStack s : items) coming.add(new Coming(s.stack, s.count, now + WAIT));
        BigItemStack first = items.get(0);
        p.displayClientMessage(Component.translatable(items.size() == 1 ? "create_coglings.order.more" : "create_coglings.order.more_kinds", first.count, first.stack.getHoverName(), items.size() - 1).withStyle(ChatFormatting.GREEN), true);
    }

    /** A package has been handed over. */
    public static void arrived(Player p, ItemStack box) {
        List<Coming> coming = COMING.get(p.getUUID());
        if (coming == null || !PackageItem.isPackage(box)) return;
        ItemStackHandler in = PackageItem.getContents(box);
        for (int i = 0; i < in.getSlots(); i++) for (Coming o : coming) if (ItemStack.isSameItemSameComponents(o.what, in.getStackInSlot(i))) o.count -= in.getStackInSlot(i).getCount();
    }

    static void forget() {
        COMING.clear();
        NEXT.clear();
    }
}
