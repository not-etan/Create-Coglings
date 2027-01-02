package net.coglings.order;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.Create;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.entity.job.Crafting;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What an Order Pad and its network have to say to each other. The network is always that of the pad in the player's hand, never one that the client names. */
public final class OrderPacket {
    private OrderPacket() {}

    /** As many kinds of items as fit on one order, and the longest address. */
    public static final int KINDS = 9, ADDRESS = 64;
    private static final int PART = 200;

    /** What is there? */
    public record Ask() implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Coglings.id("order_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.unit(new Ask());
        @Override public Type<Ask> type() { return TYPE; }
    }

    /** A part of the list, because a big storage is too much for one packet, and a bit for each kind of bench that somebody can work at. */
    public record Stock(List<BigItemStack> items, boolean first, boolean last, int benches) implements CustomPacketPayload {
        public static final Type<Stock> TYPE = new Type<>(Coglings.id("order_stock"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Stock> STREAM_CODEC = StreamCodec.composite(BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), Stock::items, ByteBufCodecs.BOOL, Stock::first, ByteBufCodecs.BOOL, Stock::last, ByteBufCodecs.VAR_INT, Stock::benches, Stock::new);
        @Override public Type<Stock> type() { return TYPE; }
    }

    public record Order(List<BigItemStack> items, String address) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(Coglings.id("order"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Order> STREAM_CODEC = StreamCodec.composite(BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(KINDS)), Order::items, ByteBufCodecs.stringUtf8(ADDRESS), Order::address, Order::new);
        @Override public Type<Order> type() { return TYPE; }
    }

    /** Things from the player's pockets that are to go into the storage. */
    public record Back(List<BigItemStack> items) implements CustomPacketPayload {
        public static final Type<Back> TYPE = new Type<>(Coglings.id("order_back"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Back> STREAM_CODEC = StreamCodec.composite(BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(KINDS)), Back::items, Back::new);
        @Override public Type<Back> type() { return TYPE; }
    }

    /** What the player always wants on them, written on the pad in their hand. */
    public record Keep(List<BigItemStack> items) implements CustomPacketPayload {
        public static final Type<Keep> TYPE = new Type<>(Coglings.id("order_keep"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Keep> STREAM_CODEC = StreamCodec.composite(BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(KINDS)), Keep::items, Keep::new);
        @Override public Type<Keep> type() { return TYPE; }
    }

    /** Something to be made. */
    public record Craft(BigItemStack what, String address) implements CustomPacketPayload {
        public static final Type<Craft> TYPE = new Type<>(Coglings.id("order_craft"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Craft> STREAM_CODEC = StreamCodec.composite(BigItemStack.STREAM_CODEC, Craft::what, ByteBufCodecs.stringUtf8(ADDRESS), Craft::address, Craft::new);
        @Override public Type<Craft> type() { return TYPE; }
    }

    /** Set by the side that has a screen. */
    public static Consumer<Stock> arrived = s -> {};
    private static final Map<ServerPlayer, Long> ASKED = new WeakHashMap<>(), ORDERED = new WeakHashMap<>();

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToServer(Ask.TYPE, Ask.STREAM_CODEC, OrderPacket::asked);
        r.playToServer(Order.TYPE, Order.STREAM_CODEC, OrderPacket::ordered);
        r.playToServer(Back.TYPE, Back.STREAM_CODEC, OrderPacket::sentBack);
        r.playToServer(Keep.TYPE, Keep.STREAM_CODEC, OrderPacket::keep);
        r.playToServer(Craft.TYPE, Craft.STREAM_CODEC, OrderPacket::craft);
        r.playToClient(Stock.TYPE, Stock.STREAM_CODEC, (s, ctx) -> arrived.accept(s));
    }

    @Nullable
    private static UUID network(ServerPlayer p) {
        UUID id = OrderPadItem.network(OrderPadItem.held(p));
        return id == null || p.isSpectator() || !Create.LOGISTICS.mayInteract(id, p) ? null : id;
    }

    /** False if they have only just asked. */
    private static boolean mayAsk(Map<ServerPlayer, Long> times, ServerPlayer p, int every) {
        long now = p.level().getGameTime();
        Long last = times.get(p);
        if (last != null && now >= last && now - last < every) return false;
        times.put(p, now);
        return true;
    }

    private static void asked(Ask a, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer p) || !mayAsk(ASKED, p, 8)) return;
        UUID id = network(p);
        List<BigItemStack> all = id == null ? List.of() : LogisticsManager.getSummaryOfNetwork(id, true).getStacksByCount();
        int benches = id == null ? 0 : Crafting.benches(p.level(), id);
        for (int k = 0; k == 0 || k < all.size(); k += PART) PacketDistributor.sendToPlayer(p, new Stock(List.copyOf(all.subList(k, Math.min(all.size(), k + PART))), k == 0, k + PART >= all.size(), benches));
    }

    private static void ordered(Order o, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer p) || !mayAsk(ORDERED, p, 5)) return;
        fill(p, o, true);
    }

    /** Orders that came right after another one, when the network hadn't counted anew yet. They get a second look. */
    private record Late(ServerPlayer player, Order order, long until) {}
    private static final List<Late> LATE = new ArrayList<>();

    static void tick() {
        if (LATE.isEmpty()) return;
        for (Late l : List.copyOf(LATE)) if (l.player.level().getGameTime() >= l.until) {
            LATE.remove(l);
            if (!l.player.hasDisconnected()) fill(l.player, l.order, false);
        }
    }

    private static void fill(ServerPlayer p, Order o, boolean mayWait) {
        UUID id = network(p);
        if (id == null) {
            say(p, "locked", ChatFormatting.RED);
            return;
        }
        var there = LogisticsManager.getSummaryOfNetwork(id, true);
        List<BigItemStack> items = new ArrayList<>();
        for (BigItemStack s : o.items) {
            int n = s.stack.isEmpty() ? 0 : Math.min(s.count, there.getCountOf(s.stack));
            if (n > 0 && items.stream().noneMatch(i -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(i.stack, s.stack))) items.add(new BigItemStack(s.stack.copyWithCount(1), n));
        }
        if (mayWait && LATE.size() < 100 && o.items.stream().anyMatch(s -> !s.stack.isEmpty() && s.count > 0 && there.getCountOf(s.stack) <= 0)) {
            LATE.add(new Late(p, o, p.level().getGameTime() + 25));
            return;
        }
        if (items.isEmpty()) {
            say(p, "gone", ChatFormatting.GOLD);
            return;
        }
        String to = o.address.isBlank() ? p.getGameProfile().getName() : o.address.trim();
        if (!LogisticsManager.broadcastPackageRequest(id, LogisticallyLinkedBehaviour.RequestType.PLAYER, PackageOrderWithCrafts.simple(items), null, to)) {
            say(p, "busy", ChatFormatting.GOLD);
            return;
        }
        AllSoundEvents.STOCK_TICKER_REQUEST.playOnServer(p.level(), p.blockPosition());
        p.displayClientMessage(Component.translatable("create_coglings.order.sent", to).withStyle(ChatFormatting.GREEN), true);
    }

    private static void sentBack(Back b, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer p) || !mayAsk(ORDERED, p, 5)) return;
        UUID id = network(p);
        if (id == null) say(p, "locked", ChatFormatting.RED);
        else if (Returns.wish(p, id, b.items)) say(p, "fetched", ChatFormatting.GREEN);
    }

    private static void keep(Keep k, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer p) || !mayAsk(ORDERED, p, 5)) return;
        if (network(p) == null) {
            say(p, "locked", ChatFormatting.RED);
            return;
        }
        ItemStack pad = OrderPadItem.held(p);
        Stocked.write(pad, k.items);
        say(p, Stocked.of(pad).isEmpty() ? "keep_none" : "keep_saved", ChatFormatting.GREEN);
    }

    private static void craft(Craft o, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer p) || !mayAsk(ORDERED, p, 5)) return;
        UUID id = network(p);
        if (id == null) say(p, "locked", ChatFormatting.RED);
        else if (!o.what.stack.isEmpty() && o.what.count > 0) p.displayClientMessage(Crafting.order(p, id, o.what.stack, Math.min(o.what.count, Crafting.MOST), o.address.isBlank() ? p.getGameProfile().getName() : o.address.trim()), true);
    }

    private static void say(ServerPlayer p, String what, ChatFormatting colour) { p.displayClientMessage(Component.translatable("create_coglings.order." + what).withStyle(colour), true); }
}
