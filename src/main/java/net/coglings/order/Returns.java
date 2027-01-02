package net.coglings.order;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packagerLink.PackagerLinkBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.entity.Cogling;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * What players want back in their storage. Until a Cogling is there to take it, everything stays in the player's own pockets, and only the wish is kept here:
 * so nothing can get lost when nobody comes, or when the server stops.
 */
public final class Returns {
    private Returns() {}

    /** One wish. Whoever has it in hand has to say so again and again, or the next one may have it. */
    public static final class Wish {
        public final UUID player, network;
        private final List<BigItemStack> items = new ArrayList<>();
        private int age, held;
        @Nullable private UUID by;

        private Wish(UUID player, UUID network) {
            this.player = player;
            this.network = network;
        }
    }

    private static final int WAIT = 20 * 60, HOLD = 40, SLOTS = 9;
    private static final Map<UUID, Wish> WISHES = new HashMap<>();

    /** Packages and bags don't go into a package. */
    public static boolean fits(ItemStack s) { return !s.isEmpty() && !PackageItem.isPackage(s) && s.getItem().canFitInsideContainerItems() && !(s.getItem() instanceof OrderPadItem); }

    /** What a player has of this, without what they wear. */
    public static int has(Player p, ItemStack what) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (ItemStack.isSameItemSameComponents(s, what)) n += s.getCount();
        return n;
    }

    /** A new wish takes the place of the last one. */
    static boolean wish(ServerPlayer p, UUID network, List<BigItemStack> items) {
        Wish w = new Wish(p.getUUID(), network);
        for (BigItemStack s : items) {
            int n = fits(s.stack) ? Math.min(s.count, has(p, s.stack)) : 0;
            if (n > 0) w.items.add(new BigItemStack(s.stack.copyWithCount(1), n));
        }
        if (w.items.isEmpty()) return false;
        WISHES.put(p.getUUID(), w);
        return true;
    }

    /** Whether the Packager there puts things into this network's storage. */
    public static boolean belongs(Level level, BlockPos packager, UUID network) {
        for (Direction d : Direction.values()) if (level.getBlockEntity(packager.relative(d)) instanceof PackagerLinkBlockEntity l && network.equals(l.behaviour.freqId) && l.getPackager() != null && l.getPackager().getBlockPos().equals(packager)) return true;
        return false;
    }

    /** A wish that nobody is seeing to, from a player the Cogling can get to, for the network of this Packager. */
    @Nullable
    public static Wish find(Cogling c, BlockPos packager, Predicate<ServerPlayer> near) {
        for (Wish w : WISHES.values()) {
            if (w.by != null && !w.by.equals(c.getUUID())) continue;
            ServerPlayer p = player(c, w);
            if (p != null && near.test(p) && belongs(c.level(), packager, w.network)) return w;
        }
        return null;
    }

    @Nullable
    public static ServerPlayer player(Cogling c, Wish w) {
        ServerPlayer p = c.level().getServer() == null ? null : c.level().getServer().getPlayerList().getPlayer(w.player);
        return p == null || p.level() != c.level() || !p.isAlive() || p.isSpectator() ? null : p;
    }

    /** False if the wish is gone, or someone else has it. */
    public static boolean hold(Cogling c, Wish w) {
        if (WISHES.get(w.player) != w || w.by != null && !w.by.equals(c.getUUID())) return false;
        w.by = c.getUUID();
        w.held = HOLD;
        return true;
    }

    public static void release(Cogling c, Wish w) { if (c.getUUID().equals(w.by)) w.by = null; }

    /** As much of it as goes into one package, out of the player's pockets. Empty when they have none of it any more. */
    public static ItemStack take(ServerPlayer p, Wish w) {
        ItemStackHandler box = new ItemStackHandler(SLOTS);
        int slot = 0;
        Inventory pockets = p.getInventory();
        for (Iterator<BigItemStack> i = w.items.iterator(); i.hasNext() && slot < SLOTS; ) {
            BigItemStack s = i.next();
            s.count = Math.min(s.count, has(p, s.stack));
            while (s.count > 0 && slot < SLOTS) {
                int want = Math.min(s.count, s.stack.getMaxStackSize()), got = 0;
                for (int k = pockets.items.size() - 1; k >= 0 && got < want; k--) { // the hotbar last
                    ItemStack there = pockets.items.get(k);
                    if (!ItemStack.isSameItemSameComponents(there, s.stack)) continue;
                    int n = Math.min(want - got, there.getCount());
                    there.shrink(n);
                    got += n;
                }
                box.setStackInSlot(slot++, s.stack.copyWithCount(got));
                s.count -= got;
            }
            if (s.count <= 0) i.remove();
        }
        pockets.setChanged();
        if (w.items.isEmpty()) WISHES.remove(w.player, w);
        w.age = 0;
        return slot == 0 ? ItemStack.EMPTY : PackageItem.containing(box);
    }

    public static void tick(ServerTickEvent.Post e) {
        OrderPacket.tick();
        if (WISHES.isEmpty()) return;
        for (Iterator<Wish> i = WISHES.values().iterator(); i.hasNext(); ) {
            Wish w = i.next();
            if (w.by != null && w.held-- > 0) continue;
            w.by = null;
            if (++w.age < WAIT) continue;
            i.remove();
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(w.player);
            if (p != null) p.displayClientMessage(Component.translatable("create_coglings.order.nobody").withStyle(ChatFormatting.GOLD), false);
        }
    }

    public static void stopped(ServerStoppedEvent e) {
        WISHES.clear();
        Stocked.forget();
    }
}
