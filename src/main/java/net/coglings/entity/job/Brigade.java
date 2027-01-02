package net.coglings.entity.job;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Specialty;
import net.coglings.card.PointMode;
import net.coglings.card.Trade;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Toss;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * Haulers on copies of one card are a bucket brigade. Nobody tells them where to stand: whoever has its arms full and meets one that comes back with empty arms throws it the load, and both turn round.
 * With empty arms each goes no further back than to its own place on the way, if somebody nearer to the source is at work, and waits there for the next load.
 * The places follow from who is there at the moment, so the line sorts itself out anew when one leaves it or joins it.
 * The way a load makes through the air is saved for both, which pays for the moment they stand still.
 */
final class Brigade {
    /** Blocks: how near to throw, how near is too near for it, and how much of the way has to be left on both sides to make it worth while. */
    private static final double FAR = 3.8, NEAR = 1.2, WORTH = 4;
    private static final int REST = 30;
    private final Cogling c;
    private final HaulJob job;
    private final WorkCard card;
    /** Until when it doesn't pass on anything again. */
    private int rest;
    /** Where it got what it carries, and how many of these have been counted for those before it already. */
    private BlockPos got;
    private int counted;

    Brigade(Cogling c, HaulJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        this.card = card;
    }

    /** With a Catcher's Mitt it throws farther and better in its own way, a Sorting Satchel holds too many kinds to hand on, and with the tools of a Stoker it fetches for one fire: none of them has a place in the line. */
    private static boolean isOwnWay(Cogling c) { return c.is(Specialty.CATCHERS_MITT) || c.is(Specialty.SORTING_SATCHEL) || c.is(Specialty.FIRE_TONGS) || c.is(Specialty.THERMOMETER); }

    private boolean isFit() {
        return !isOwnWay(c) && card.trade() != Trade.MERCHANT && !card.sorts() && c.onGround() && !c.isPassenger() && !c.party().isIn() && (c.status() == CoglingStatus.WALKING || c.status() == CoglingStatus.IN_LINE) && Ships.under(c) == null;
    }

    private boolean isSame(WorkCard o) {
        return card.equals(o) || card.trade() == o.trade() && card.sorts() == o.sorts() && card.points().equals(o.points()) && card.dimension().equals(o.dimension()) && ItemStack.matches(card.filter(), o.filter());
    }

    /** It has just taken something out of a container itself. */
    void loaded() {
        got = c.blockPosition();
        counted = 0;
    }

    /** How many of those that it delivers are its own work. */
    int own(int n) {
        int own = Math.max(0, n - counted);
        counted = Math.max(0, counted - n);
        return own;
    }

    /** With full arms, on its way: whether there is somebody to take it on. True if it is gone. */
    boolean pass(WorkPoint to) {
        if (c.tickCount < rest || (c.tickCount + c.getId()) % 3 != 0 || !CoglingsConfig.BRIGADE.get() || !isFit()) return false;
        List<Cogling> near = c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(FAR, 1, FAR), o -> o != c && !o.isCarrying() && o.hauling() != null);
        for (Cogling o : near) {
            Brigade b = o.hauling().brigade();
            WorkPoint source = o.hauling().source();
            double gap = o.distanceTo(c);
            if (source == null || gap > FAR || gap < NEAR || o.tickCount < b.rest || !b.isFit() || !isSame(b.card) || !Objects.equals(o.getOwnerUUID(), c.getOwnerUUID())) continue;
            double back = away(c, source), on = away(o, to);
            if (o.status() != CoglingStatus.IN_LINE && (back < WORTH || on < WORTH || away(o, source) < back + gap / 2) || away(c, to) < on + gap / 2 || !takesAll(o) || !c.hasLineOfSight(o)) continue;
            hand(o, b, to);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ a place in the line

    /** Blocks: the shortest stretch for one of them, and how far apart several marks of one kind may be to count as one place. Ticks: between two looks at the others, and how long to wait in vain. */
    private static final int STRETCH = 4, CLOSE = 8, LOOK = 20, PATIENCE = 400, APART = 2400;
    /** Those who were on their way to it with something when it last looked. One that then turns up behind it has come another way: this is no place to meet. */
    private final Set<UUID> expected = new HashSet<>();
    private BlockPos place;
    private int nextLook, waited, alone;

    /** On its way back: to its place in the line, or null if it is the one to fetch something. */
    @Nullable
    CoglingStatus line(WorkPoint source, List<WorkPoint> deposits) {
        if (c.tickCount < alone || !CoglingsConfig.BRIGADE.get()) return null;
        if (c.tickCount >= nextLook) {
            nextLook = c.tickCount + LOOK;
            place = place(source, deposits);
        }
        if (place == null) {
            waited = 0;
            return null;
        }
        if (++waited > PATIENCE) { // whoever should bring something doesn't
            waited = 0;
            alone = c.tickCount + PATIENCE;
            return null;
        }
        return switch (c.travel().onto(place)) {
            case MOVING -> CoglingStatus.WALKING;
            case ARRIVED -> {
                if (c.tickCount % 20 == 0) c.getLookControl().setLookAt(source.pos().getCenter());
                yield CoglingStatus.IN_LINE;
            }
            case FAILED -> {
                alone = c.tickCount + PATIENCE;
                yield null;
            }
        };
    }

    private boolean isAtWork() {
        return switch (c.status()) { case WALKING, WORKING, IN_LINE -> c.isCarrying() || job.source() != null; default -> false; };
    }

    @Nullable
    private BlockPos place(WorkPoint source, List<WorkPoint> deposits) {
        if (isOwnWay(c) || card.trade() == Trade.MERCHANT || card.sorts() || c.party().isIn() || c.isPassenger() || Ships.under(c) != null || deposits.isEmpty()) return null;
        WorkPoint to = deposits.get(0);
        for (WorkPoint p : card.points()) if (p.ship().isPresent() || p.mode() != PointMode.WATCH && Math.min(p.pos().distSqr(source.pos()), p.pos().distSqr(to.pos())) > CLOSE * CLOSE) return null;
        double way = Math.sqrt(source.pos().distSqr(to.pos())), mine = along(c, source, to);
        if (way < 2 * STRETCH) return null;
        AABB all = AABB.encapsulatingFullBlocks(source.pos(), to.pos()).inflate(6);
        int before = 0, crew = 1;
        boolean waits = c.status() == CoglingStatus.IN_LINE, missed = false;
        if (!waits) expected.clear();
        for (Cogling o : c.level().getEntities(ModRegistry.COGLING.get(), all, o -> o != c && o.hauling() != null && Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()))) {
            Brigade b = o.hauling().brigade();
            if (isOwnWay(o) || o.tickCount < b.alone || !isSame(b.card) || !b.isAtWork()) continue;
            crew++;
            double its = along(o, source, to);
            if (waits && o.isCarrying()) {
                if (its < mine) expected.add(o.getUUID());
                else missed |= its > mine + 0.05 && expected.contains(o.getUUID());
            } else expected.remove(o.getUUID());
            if (its < mine || its == mine && o.getId() < c.getId()) before++;
        }
        if (missed) {
            alone = c.tickCount + APART;
            expected.clear();
            return null;
        }
        if (before == 0 || way / crew < STRETCH) return null;
        double at = (double) before / crew;
        BlockPos p = BlockPos.containing(source.pos().getCenter().lerp(to.pos().getCenter(), at));
        for (int i = 0; i < 9; i++) for (int up : new int[] {0, -1, 1, -2, 2, -3, 3}) {
            BlockPos q = p.offset((i / 3 + 1) % 3 - 1, up, (i % 3 + 1) % 3 - 1); // the middle first
            if (Travel.canStand(c.level(), q) && c.level().getFluidState(q).isEmpty()) return q;
        }
        return null;
    }

    /** How much of the way from one place to the other is behind it: 0 to 1. */
    private static double along(Cogling c, WorkPoint source, WorkPoint to) {
        double a = away(c, source), b = away(c, to);
        return a / Math.max(0.01, a + b);
    }

    private static double away(Cogling c, WorkPoint p) { return Math.sqrt(p.pos().distToCenterSqr(c.position())); }

    private boolean takesAll(Cogling o) {
        ItemStack kind = ItemStack.EMPTY;
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty()) {
            if (!kind.isEmpty() && !ItemStack.isSameItemSameComponents(kind, s)) return false;
            kind = s;
        }
        return o.roomFor(kind) >= c.carried();
    }

    private void hand(Cogling o, Brigade b, WorkPoint to) {
        int n = c.carried();
        ItemStack shown = ItemStack.EMPTY;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty()) continue;
            if (shown.isEmpty()) shown = s.copy();
            c.load().setItem(i, o.pickUp(s));
        }
        c.loadChanged();
        // everybody's share of the way is their share of the work
        int own = got == null ? 0 : Mth.clamp((int) Math.round(n * Math.sqrt(got.distSqr(o.blockPosition())) / Math.max(1, Math.sqrt(got.distSqr(o.blockPosition())) + away(o, to))), 0, Math.max(0, n - counted));
        if (own > 0) c.service().add(card.job(), own);
        b.got = o.blockPosition();
        b.counted = counted + own;
        counted = 0;
        rest = c.tickCount + REST;
        b.rest = o.tickCount + REST;
        b.waited = waited = 0;
        b.expected.clear();
        c.toss(o.blockPosition(), shown, false);
        o.getLookControl().setLookAt(c, 30, 30);
        job.turnBack(o.hauling());
        net.coglings.Coglings.LOG.debug("Passed on {} from {} to {}, gap {}", n, c.blockPosition(), o.blockPosition(), Math.round(10 * c.distanceTo(o)) / 10.0);
        c.award("brigade");
    }
}
