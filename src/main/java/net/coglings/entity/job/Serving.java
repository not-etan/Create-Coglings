package net.coglings.entity.job;

import com.simibubi.create.content.logistics.BigItemStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.card.PointMode;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Travel;
import net.coglings.order.Cookbook;
import net.coglings.order.Dishes;
import net.coglings.order.MenuPacket;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A steward: a hauler whose card has tables on it. Players at a table order from the menu; what is in the pantry is brought, and the rest is made by a cook who works from the same pantry.
 * The pantry is all that the two have in common, so neither has to be told of the other.
 */
public final class Serving {
    private static final double SIDE = 4.5, UP = 3;
    private static final int AWAY = 20 * 20, AGAIN = 20 * 60 * 3, MOST_ORDERS = 3, LONGEST = 20 * 60 * 15, TRIES = 3;

    /** What a guest waits for. "Cooking" has the cook's order for each dish that wasn't there. */
    private static final class Ticket {
        final UUID guest;
        final List<BigItemStack> wants = new ArrayList<>();
        final Map<BigItemStack, UUID> cooking = new IdentityHashMap<>();
        final Map<BigItemStack, Integer> tries = new IdentityHashMap<>();
        int away;
        long since;

        Ticket(UUID guest, long since) { this.guest = guest; this.since = since; }
    }

    private final HaulJob job;
    private final Cogling c;
    private final List<WorkPoint> tables, pantry;
    private final List<Ticket> tickets = new ArrayList<>();
    /** When each guest was last seen at a table. */
    private final Map<UUID, Long> seen = new HashMap<>();
    /** On its way to someone, with their food or to ask what they would like. */
    @Nullable private UUID to;
    private boolean back;

    Serving(HaulJob job, Cogling c) {
        this.job = job;
        this.c = c;
        pantry = job.card.points(PointMode.TAKE);
        tables = job.card.sorts() ? job.card.points(PointMode.WORK) : List.of();
    }

    public boolean isOn() { return !pantry.isEmpty() && tables.stream().anyMatch(this::isTable); }

    /** The other marks are benches for a cook. */
    private boolean isTable(WorkPoint p) { return c.level().isLoaded(p.pos()) && p.isHere(c.level()) && Cookbook.Bench.at(c.level(), p.pos()) == null; }

    /** At one of its tables, sitting or standing. */
    public boolean isGuest(Player p) {
        if (p.isSpectator() || !p.isAlive() || p.level() != c.level()) return false;
        for (WorkPoint t : tables) {
            if (!isTable(t)) continue;
            Vec3 d = p.position().subtract(Ships.centre(c.level(), t.pos()));
            if (d.horizontalDistanceSqr() <= SIDE * SIDE && Math.abs(d.y) <= UP) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ the menu

    public void showMenu(ServerPlayer p) {
        List<BigItemStack> stock = Crafting.stock(job, null), ready = new ArrayList<>();
        for (BigItemStack s : stock) if (Dishes.is(s.stack) && ready.size() < 200) ready.add(s);
        List<ItemStack> fresh = new ArrayList<>();
        for (ItemStack s : Crafting.fresh(job)) if (ready.stream().noneMatch(r -> ItemStack.isSameItemSameComponents(r.stack, s)) && fresh.stream().noneMatch(f -> ItemStack.isSameItemSameComponents(f, s))) fresh.add(s.copyWithCount(1));
        PacketDistributor.sendToPlayer(p, new MenuPacket.Menu(c.getId(), ready, fresh));
    }

    public void order(ServerPlayer p, List<BigItemStack> what) {
        if (!isGuest(p)) return;
        if (tickets.stream().filter(t -> t.guest.equals(p.getUUID())).count() >= MOST_ORDERS) {
            tell(p, Component.translatable("create_coglings.menu.patience", c.getDisplayName()), ChatFormatting.GOLD);
            return;
        }
        Ticket t = new Ticket(p.getUUID(), c.level().getGameTime());
        int left = Dishes.MOST;
        for (BigItemStack b : what) if (Dishes.is(b.stack) && b.count > 0 && left > 0) {
            t.wants.add(new BigItemStack(b.stack.copyWithCount(1), Math.min(left, b.count)));
            left -= Math.min(left, b.count);
        }
        if (t.wants.isEmpty()) return;
        tickets.add(t);
        tell(p, Component.translatable("create_coglings.menu.taken", c.getDisplayName()), ChatFormatting.GREEN);
        c.salute();
    }

    private static void tell(ServerPlayer p, Component what, ChatFormatting colour) { p.displayClientMessage(what.copy().withStyle(colour), true); }

    // ------------------------------------------------------------------------------------------------ serving

    boolean holds() { return c.isCarrying() && (to != null || back); }

    /** Somebody at a table still waits for what they ordered. */
    boolean isAwaited() { return tickets.stream().anyMatch(t -> !t.wants.isEmpty() && guest(t.guest) != null); }

    /** While it fills its spare time with something else: somebody waits, or has just sat down. */
    boolean isCalled() {
        if (!isOn()) return false;
        if (isAwaited()) return true;
        long now = c.level().getGameTime();
        for (Player p : c.level().players()) if (isGuest(p)) {
            if (now - seen.getOrDefault(p.getUUID(), now - AGAIN - 1) > AGAIN) return true;
            seen.put(p.getUUID(), now); // it has said hello
        }
        return false;
    }

    void interrupt() { if (!c.isCarrying()) to = null; }

    /** Null when nobody wants anything. */
    @Nullable
    CoglingStatus tick() {
        if (!isOn()) return null;
        if (c.isCarrying()) return back ? putBack() : serve();
        back = false;
        if (to != null) return welcome();
        if (c.tickCount % 10 != 0) return null;
        for (Iterator<Ticket> i = tickets.iterator(); i.hasNext(); ) {
            Ticket t = i.next();
            ServerPlayer p = guest(t.guest);
            t.away = p == null ? t.away + 10 : 0;
            if (t.wants.isEmpty() || t.away > AWAY || c.level().getGameTime() - t.since > LONGEST) i.remove();
        }
        List<BigItemStack> stock = tickets.isEmpty() ? List.of() : Crafting.stock(job, null);
        for (Ticket t : tickets) if (guest(t.guest) instanceof ServerPlayer p) for (BigItemStack w : List.copyOf(t.wants)) { // the cook can start while the rest is brought
            if (free(stock, t, w) > 0 || isCooking(t, w)) continue;
            UUID id = t.tries.merge(w, 1, Integer::sum) > TRIES ? null : Crafting.cook(job, p, w.stack, w.count); // also once more, if what was made for them has gone to somebody else
            if (id != null) {
                t.cooking.put(w, id);
                continue;
            }
            t.wants.remove(w); // somebody else had the last one, or the cook ran out of something
            tell(p, Component.translatable("create_coglings.menu.sorry", w.stack.getHoverName()), ChatFormatting.GOLD);
        }
        for (Ticket t : tickets) if (guest(t.guest) != null) {
            List<BigItemStack> ready = t.wants.stream().filter(w -> free(stock, t, w) > 0).toList();
            if (!ready.isEmpty()) return collect(t, ready, stock);
        }
        long now = c.level().getGameTime();
        for (Player p : c.level().players()) if (isGuest(p)) {
            Long last = seen.put(p.getUUID(), now);
            if ((last == null || now - last > AGAIN) && to == null && tickets.stream().noneMatch(t -> t.guest.equals(p.getUUID()))) to = p.getUUID();
        }
        return to == null ? null : CoglingStatus.WORKING;
    }

    /** How many of a dish this guest may have: none while theirs is still being made, and not what was made for others. */
    private int free(List<BigItemStack> stock, Ticket t, BigItemStack w) {
        if (isCooking(t, w)) return 0;
        int n = count(stock, w.stack);
        if (!t.cooking.containsKey(w)) for (Ticket other : tickets) if (other != t) for (BigItemStack o : other.wants) if (other.cooking.containsKey(o) && !isCooking(other, o) && ItemStack.isSameItemSameComponents(o.stack, w.stack)) n -= o.count;
        return Math.min(n, w.count);
    }

    private static boolean isCooking(Ticket t, BigItemStack w) { return t.cooking.get(w) instanceof UUID id && Crafting.isCooking(id); }

    private static int count(List<BigItemStack> stock, ItemStack what) {
        for (BigItemStack b : stock) if (ItemStack.isSameItemSameComponents(b.stack, what)) return b.count;
        return 0;
    }

    /** Null while they aren't at a table. */
    @Nullable
    private ServerPlayer guest(UUID id) {
        ServerPlayer p = c.level().getServer() == null ? null : c.level().getServer().getPlayerList().getPlayer(id);
        return p != null && isGuest(p) ? p : null;
    }

    private CoglingStatus welcome() {
        ServerPlayer p = guest(to);
        CoglingStatus s = p == null || job.missed > 100 ? CoglingStatus.NOTHING : job.after(p);
        if (s != null && s != CoglingStatus.NOTHING) return s;
        if (s == null) {
            c.lookAt(p, 90, 30);
            c.salute();
            tell(p, Component.translatable("create_coglings.menu.welcome", c.getDisplayName()), ChatFormatting.GREEN);
        }
        leave();
        return CoglingStatus.WORKING;
    }

    private void leave() {
        to = null;
        job.leave();
    }

    /** From the pantry, as much of an order as it can carry. */
    private CoglingStatus collect(Ticket t, List<BigItemStack> ready, List<BigItemStack> stock) {
        for (WorkPoint at : pantry) {
            if (!(Crafting.store(job, at, null) instanceof IItemHandler h) || !holdsAny(h, ready)) continue;
            Travel.Result r = job.reach(at);
            if (r == Travel.Result.MOVING) return CoglingStatus.WALKING;
            if (r == Travel.Result.FAILED) continue;
            ItemStack shown = ItemStack.EMPTY;
            for (BigItemStack w : ready) for (int i = 0, most = free(stock, t, w); i < h.getSlots() && most > 0; i++) {
                if (!ItemStack.isSameItemSameComponents(h.getStackInSlot(i), w.stack)) continue;
                ItemStack got = h.extractItem(i, Math.min(most, c.roomFor(w.stack)), false);
                if (got.isEmpty()) continue;
                shown = got.copy();
                w.count -= got.getCount();
                most -= got.getCount();
                if (w.count == 0) t.wants.remove(w);
                ItemStack over = c.pickUp(got);
                if (!over.isEmpty()) c.spawnAtLocation(over);
            }
            if (shown.isEmpty()) continue;
            job.handle(at, shown, true);
            tickets.remove(t); // the next time somebody else comes first
            tickets.add(t);
            to = t.guest;
            job.missed = 0;
            return CoglingStatus.WORKING;
        }
        return job.unreachableOr(CoglingStatus.UNREACHABLE);
    }

    private static boolean holdsAny(IItemHandler h, List<BigItemStack> ready) {
        for (int i = 0; i < h.getSlots(); i++) for (BigItemStack w : ready) if (ItemStack.isSameItemSameComponents(h.getStackInSlot(i), w.stack)) return true;
        return false;
    }

    private CoglingStatus serve() {
        ServerPlayer p = to == null ? null : guest(to);
        if (p == null || job.missed > AWAY) {
            if (p == null && to != null && job.missed++ < AWAY / 2) return CoglingStatus.WATCHING; // just stretching their legs
            back = true;
            leave();
            return CoglingStatus.WORKING;
        }
        CoglingStatus s = job.after(p);
        if (s != null) return s;
        ItemStack shown = ItemStack.EMPTY;
        int n = 0;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack dish = c.load().removeItemNoUpdate(i);
            if (dish.isEmpty()) continue;
            shown = dish.copy();
            n += dish.getCount();
            if (!p.getInventory().add(dish)) p.drop(dish, false);
        }
        c.loadChanged();
        job.give(p, shown);
        c.service().add(job.card.job(), n);
        c.award("job/serve");
        p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 1.2F);
        tell(p, Component.translatable("create_coglings.menu.served", shown.getHoverName()), ChatFormatting.GREEN);
        seen.put(p.getUUID(), c.level().getGameTime());
        leave();
        return CoglingStatus.WORKING;
    }

    /** Nobody is there to eat it: back into the pantry. */
    private CoglingStatus putBack() {
        CoglingStatus said = CoglingStatus.BLOCKED;
        for (WorkPoint at : pantry) {
            if (!(Crafting.store(job, at, null) instanceof IItemHandler h)) continue;
            boolean fits = false;
            for (ItemStack s : c.load().getItems()) fits |= !s.isEmpty() && net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(h, s.copy(), true).getCount() < s.getCount();
            if (!fits) continue;
            Travel.Result r = job.reach(at);
            if (r == Travel.Result.MOVING) return CoglingStatus.WALKING;
            if (r == Travel.Result.FAILED) {
                said = CoglingStatus.UNREACHABLE;
                continue;
            }
            for (int i = 0; i < c.load().getContainerSize(); i++) c.load().setItem(i, net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(h, c.load().getItem(i), false));
            c.loadChanged();
            job.handle(at, ItemStack.EMPTY, false);
            return CoglingStatus.WORKING;
        }
        return said;
    }

    // ------------------------------------------------------------------------------------------------ after a restart

    /** Guests can order again. Only what is in its arms must not stay there. */
    void save(CompoundTag t) { if (holds()) t.putBoolean("Serving", true); }
    void load(CompoundTag t) { back = t.getBoolean("Serving"); }
}
