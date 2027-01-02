package net.coglings.entity.job;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.ItemPort;
import net.coglings.ships.Ships;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * What happens to the goods at a stop of a route. Nobody walks up to a chest there: whatever is marked within a throw of the stop is loaded and unloaded by tossing,
 * first everything out that is meant for this stop, then everything in that is waiting here. The same for a car with a chest and for someone on foot with full arms.
 */
final class Freight {
    private static final int TOSS_EVERY = 10;
    private final Cogling c;
    private final FilterItemStack filter;
    private final List<WorkPoint> sources, deposits;
    private int tossIn;
    /** Everything for this stop is out, and what waits here is coming in. */
    boolean loading;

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
        loading = false;
    }

    /**
     * True as long as something moved.
     * @param from who or what stands at the stop: the car, or the Cogling itself
     * @param hold the chest of a car, or null for what the Cogling can hold on to
     */
    boolean move(Entity from, @Nullable IItemHandler hold) {
        if (hold == null) hold = new Arms(c);
        if (!loading) {
            if (unload(from, hold) || c.isCarrying() && !(hold instanceof Arms) && unload(from, new Arms(c))) return true;
            loading = true;
        }
        return load(from, hold);
    }

    private boolean inThrow(Entity from, WorkPoint p) {
        double r = CoglingsConfig.TOSS.get() + 2;
        return level().isPositionEntityTicking(p.pos()) && p.isHere(level()) && Ships.centre(level(), p.pos()).distanceToSqr(from.position()) <= r * r;
    }

    private boolean unload(Entity from, IItemHandler hold) {
        for (WorkPoint p : deposits) if (inThrow(from, p) && c.port(p) instanceof ItemPort port) for (int i = 0; i < hold.getSlots(); i++) {
            ItemStack seen = hold.extractItem(i, c.loadLimit(), true);
            if (seen.isEmpty() || !filter.test(level(), seen)) continue;
            int fits = seen.getCount() - port.insert(seen, true).getCount();
            if (fits <= 0) continue;
            ItemStack got = hold.extractItem(i, fits, false);
            if (got.isEmpty()) continue;
            ItemStack shown = got.copy();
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
            if (fits <= 0) continue;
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
