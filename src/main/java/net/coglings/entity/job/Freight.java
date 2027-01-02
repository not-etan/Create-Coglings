package net.coglings.entity.job;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.ItemPort;
import net.coglings.ships.Ships;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * What happens to the goods at a stop of a route. Nobody walks up to a chest there: whatever is marked within a throw of the stop is loaded and unloaded by tossing,
 * first everything out that is meant for this stop, then everything in that is waiting here. The same for a car with a chest and for someone on foot with full arms.
 */
final class Freight {
    private static final int TOSS_EVERY = 10;
    private static final double LONG = 24;
    private final Cogling c;
    private final FilterItemStack filter;
    private final List<WorkPoint> sources, deposits;
    private int tossIn;
    /** Everything for this stop is out, and what waits here is coming in. */
    boolean loading;
    /** Something waits here that there is no room for any more. And something that belongs here doesn't fit in. */
    private boolean full, over;
    /** With how many stops this one shares what it has brought, itself as well, and what of each thing is still to come out here. */
    private int among = 1;
    @Nullable private Map<Item, Integer> share;

    Freight(Cogling c, WorkCard card) {
        this.c = c;
        filter = CardFilter.of(card);
        sources = card.points(PointMode.TAKE);
        deposits = card.points(PointMode.DEPOSIT);
    }

    private ServerLevel level() { return (ServerLevel) c.level(); }

    /** True while something that was just thrown is still in the air: one thing at a time. */
    boolean pauses() {
        if (tossIn <= 0) return false;
        tossIn--;
        return true;
    }

    /** A new stop, or the same one again after some time away. */
    void reset() {
        tossIn = 0;
        loading = full = over = false;
        among = 1;
        share = null;
    }

    boolean isFull() { return full; }
    List<WorkPoint> points() { return java.util.stream.Stream.concat(sources.stream(), deposits.stream()).toList(); }
    boolean hasLeftovers() { return over; }

    /** How far it throws. */
    double reach() { return c.knows(Talent.LONG_TOSS) ? LONG : CoglingsConfig.TOSS.get() + 2; }

    boolean loadsAt(Vec3 stop) { return isAt(sources, stop); }
    boolean unloadsAt(Vec3 stop) { return isAt(deposits, stop); }
    private boolean isAt(List<WorkPoint> points, Vec3 stop) {
        double r = reach();
        for (WorkPoint p : points) if (Ships.centre(level(), p.pos()).distanceToSqr(stop) <= r * r) return true;
        return false;
    }

    /** From here on, with this stop, it has that many to supply before it loads again. */
    void shareAmong(int stops) { among = Math.max(1, stops); }

    /** How many of these may come out at this stop. */
    private int due(IItemHandler hold, ItemStack s, int fits) {
        if (among <= 1) return fits;
        if (share == null) {
            share = new HashMap<>();
            for (IItemHandler h : hold instanceof Arms ? List.of(hold) : List.of(hold, new Arms(c))) for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) share.merge(h.getStackInSlot(i).getItem(), h.getStackInSlot(i).getCount(), Integer::sum);
            share.replaceAll((i, n) -> Mth.positiveCeilDiv(n, among));
        }
        return Math.min(fits, share.getOrDefault(s.getItem(), 0));
    }

    /** Something from the road. What is left of it. */
    ItemStack sweep(@Nullable IItemHandler hold, ItemStack s) {
        if (!filter.test(level(), s)) return s;
        if (hold != null) s = fill(hold, s, false);
        return s.isEmpty() || hold != null ? s : fill(new Arms(c), s, false);
    }

    /**
     * True as long as something moved.
     * @param from who or what stands at the stop: the car, or the Cogling itself
     * @param hold the chest of a car, or null for what the Cogling can hold on to
     */
    boolean move(Entity from, @Nullable IItemHandler hold) {
        if (hold == null) hold = new Arms(c);
        boolean moved = step(from, hold);
        if (moved && c.knows(Talent.TWO_AT_A_TIME)) step(from, hold);
        return moved;
    }

    private boolean step(Entity from, IItemHandler hold) {
        if (!loading) {
            over = false;
            if (unload(from, hold) || c.isCarrying() && !(hold instanceof Arms) && unload(from, new Arms(c))) return true;
            loading = true;
        }
        full = false;
        if (load(from, hold)) return true;
        if (!full || hold instanceof Arms || !c.knows(Talent.FULL_ARMS)) return false;
        full = false; // the chest is, its arms may not be
        return load(from, new Arms(c));
    }

    private boolean inThrow(Entity from, WorkPoint p) {
        double r = reach();
        return level().isPositionEntityTicking(p.pos()) && p.isHere(level()) && Ships.centre(level(), p.pos()).distanceToSqr(from.position()) <= r * r;
    }

    private boolean unload(Entity from, IItemHandler hold) {
        for (WorkPoint p : deposits) if (inThrow(from, p) && c.port(p) instanceof ItemPort port) for (int i = 0; i < hold.getSlots(); i++) {
            ItemStack seen = hold.extractItem(i, c.loadLimit(), true);
            if (seen.isEmpty() || !filter.test(level(), seen)) continue;
            int fits = seen.getCount() - port.insert(seen, true).getCount();
            if (fits <= 0) over = true;
            else fits = due(hold, seen, fits);
            if (fits <= 0) continue;
            ItemStack got = hold.extractItem(i, fits, false);
            if (got.isEmpty()) continue;
            ItemStack shown = got.copy();
            if (share != null) share.merge(got.getItem(), -got.getCount(), Integer::sum);
            keep(hold, port.insert(got, back -> keep(p, back)));
            tossed(p, shown, false);
            return true;
        }
        return false;
    }

    private boolean load(Entity from, IItemHandler hold) {
        for (WorkPoint p : sources) if (inThrow(from, p) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots(); i++) {
            ItemStack seen = port.peek(i, c.loadLimit());
            if (seen.isEmpty() || !filter.test(level(), seen)) continue;
            int fits = seen.getCount() - fill(hold, seen.copy(), true).getCount();
            if (fits <= 0) {
                full = true;
                continue;
            }
            ItemStack got = port.take(i, fits);
            if (got.isEmpty()) continue;
            ItemStack shown = got.copy();
            keep(p, fill(hold, got, false));
            tossed(p, shown, true);
            return true;
        }
        return false;
    }

    private void tossed(WorkPoint p, ItemStack what, boolean back) {
        c.toss(p.pos(), what, back);
        tossIn = c.getVehicle() != null && net.coglings.route.Yards.isServed(c.getVehicle().getUUID()) ? net.coglings.route.Yards.quick(TOSS_EVERY) : TOSS_EVERY;
    }

    /** What didn't fit after all goes back where it came from, or falls at its feet. */
    private void keep(IItemHandler hold, ItemStack rest) {
        rest = fill(hold, rest, false);
        if (!rest.isEmpty()) c.spawnAtLocation(rest);
    }

    private void keep(WorkPoint p, ItemStack rest) {
        if (!rest.isEmpty() && c.port(p) instanceof ItemPort port) rest = port.insert(rest, false);
        if (!rest.isEmpty()) c.spawnAtLocation(rest);
    }

    /** Arms have no slots to choose from: what there is room for, there is room for once. */
    private static ItemStack fill(IItemHandler hold, ItemStack s, boolean simulate) { return hold instanceof Arms a ? a.insertItem(0, s, simulate) : ItemHandlerHelper.insertItemStacked(hold, s, simulate); }

    /** For a car without a chest, and for whoever goes on foot: what a Cogling can hold on to. */
    private record Arms(Cogling c) implements IItemHandler {
        @Override public int getSlots() { return c.load().getContainerSize(); }
        @Override public ItemStack getStackInSlot(int i) { return c.load().getItem(i); }
        @Override public int getSlotLimit(int i) { return c.loadLimit(); }
        @Override public boolean isItemValid(int i, ItemStack s) { return true; }

        @Override
        public ItemStack insertItem(int i, ItemStack s, boolean simulate) {
            if (i != 0 || s.isEmpty()) return s; // all of them at once
            return simulate ? s.copyWithCount(s.getCount() - Math.min(s.getCount(), c.roomFor(s))) : c.pickUp(s);
        }

        @Override
        public ItemStack extractItem(int i, int n, boolean simulate) {
            ItemStack s = getStackInSlot(i);
            if (simulate || s.isEmpty()) return s.copyWithCount(Math.min(n, s.getCount()));
            ItemStack got = c.load().removeItem(i, n);
            c.loadChanged();
            return got;
        }
    }
}
