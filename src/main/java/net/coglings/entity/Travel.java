package net.coglings.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.WorkPoint;
import net.coglings.dock.WindingDockBlock;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Walking to a block, noticing when that is impossible, and remembering it for a while. On a ship all measuring happens in the ship's own coordinates. */
public final class Travel {
    public enum Result { ARRIVED, MOVING, FAILED }

    private static final double REACH = 1.85; // enough for a block two above the floor from anywhere the pathfinder calls "there"
    private static final double SEATED_REACH = 2.5; // leaning out of a seat, which has machines on all sides
    private static final double TALL_REACH = 3.7;
    private static final int AVOID_TICKS = 200, REFUSED_TICKS = 12000;
    private final Cogling c;
    private final Map<BlockPos, Long> avoided = new HashMap<>();
    private double reach = REACH;
    private int lowest = -2;
    private BlockPos target;
    private int ticks, still, retries;
    private Vec3 last = Vec3.ZERO;
    private final ChainRide chain;
    private final LiftRide lift;

    Travel(Cogling c) {
        this.c = c;
        chain = new ChainRide(c);
        lift = new LiftRide(c);
    }

    /** In a Create elevator to another floor. */
    public LiftRide lift() { return lift; }

    /** Hanging on a Chain Conveyor for part of the way. */
    public ChainRide chain() { return chain; }

    public boolean isAvoided(BlockPos pos) {
        Long until = avoided.get(pos);
        if (until == null) return false;
        if (until > c.level().getGameTime()) return true;
        avoided.remove(pos);
        return false;
    }

    /** Longer each time, up to two minutes: looking for a way that isn't there takes the server the most time. */
    public void avoid(BlockPos pos) {
        failures.merge(pos.immutable(), 1, Integer::sum);
        shun(pos);
    }

    /** Land that isn't its own: it could get there, but may not touch it. Ten minutes at once, or a whole border full of such places would keep it from what it may do. */
    public void refuse(BlockPos pos) { avoided.put(pos.immutable(), c.level().getGameTime() + REFUSED_TICKS); }

    /** The wait that goes with the failures so far. An eighth more or less for each Cogling, so that a crew that got stuck together doesn't look again all in the same tick. */
    private void shun(BlockPos pos) {
        int wait = Math.min(2400, AVOID_TICKS << Math.min(failures.getOrDefault(pos, 1) - 1, 4));
        avoided.put(pos.immutable(), c.level().getGameTime() + wait - wait / 8 + c.getRandom().nextInt(wait / 4 + 1));
    }

    /** There is a new way to it now. */
    public void forgive(BlockPos pos) {
        avoided.remove(pos);
        failures.remove(pos);
    }

    private final Map<BlockPos, Integer> failures = new HashMap<>();
    private BlockPos settled, settledFeet;
    private long settledUntil;

    /** Stands where it should for this block. Whether that is still a good place is only asked again once a second, or when it has moved. */
    public void settle(BlockPos pos) {
        settled = pos;
        settledFeet = BlockPos.containing(seenFrom(pos));
        settledUntil = c.level().getGameTime() + 20;
        failures.remove(pos);
    }

    public boolean isSettled(BlockPos pos) { return pos.equals(settled) && c.level().getGameTime() < settledUntil && c.isSteady() && BlockPos.containing(seenFrom(pos)).equals(settledFeet); }

    public void forget() {
        avoided.clear();
        failures.clear();
        counted = null;
        stop();
    }

    public void stop() {
        if (target != null) c.getNavigation().stop();
        target = null;
        chain.letGo();
        lift.leave();
    }

    /** Like to, for work with a tool overhead: a deck of ordinary height can be reached all over. */
    public Result upTo(BlockPos pos) {
        if (stretchesTo(pos, TALL_REACH + 1)) return stretch(pos, TALL_REACH + 1);
        reach = TALL_REACH;
        lowest = -4;
        try {
            return to(pos);
        } finally {
            reach = REACH;
            lowest = -2;
        }
    }

    /** Walk until the block is so near that something can be tossed there. */
    public Result near(BlockPos pos, double range) { return near(pos, range, Math.max(1, (int) range - 2)); }

    /** What is over its head and a step into the wall. */
    public Result above(BlockPos pos) { return near(pos, 3, 4); }

    private Result near(BlockPos pos, double range, int steps) {
        double d = pos.distToCenterSqr(seenFrom(pos).add(0, 0.8, 0));
        if (d <= range * range && c.isSteady() || d <= (range + 2) * (range + 2) && c.isPassenger()) {
            stop();
            failures.remove(pos);
            return Result.ARRIVED;
        }
        if (c.isPassenger() && !c.ride().isDriver()) return fail(pos);
        about = steps;
        try {
            return walk(pos, false, Set.of(pos));
        } finally {
            about = 0;
        }
    }

    private int about;
    private static final int TIDE = 100;
    @Nullable private BlockPos aim, aimedFor;
    /** The block to which a way was looked for in vain a moment ago, before trying a throw instead. When the throw fails too, that is one failure and not two. */
    @Nullable private BlockPos counted;
    /** While it only tries to get near enough for a throw, a walk that fails is not held against the place it aims for: across() keeps that count itself. */
    private boolean quiet;

    /** The ship it belongs to at the moment, or null for the ground. A hop in the air doesn't count as leaving. */
    @Nullable public UUID side() {
        if (c.aboard().dive().isOut()) return null;
        UUID under = Ships.under(c);
        return under != null ? under : c.aboard().ship();
    }

    /** Walk, without leaving the ship or the ground it is on, until something can be tossed to a block over there. A ship that is away gets another look every few seconds. */
    public Result across(BlockPos pos, double range) {
        UUID here = side();
        boolean gap = Objects.equals(here, Ships.of(c.level(), pos)); // nothing but a ditch in between
        if (gap && avoided.remove(pos) != null) counted = pos.immutable();
        if ((c.isSteady() || c.isPassenger()) && pos.distToCenterSqr(seenFrom(pos).add(0, 0.8, 0)) <= range * range && (!gap || sees(pos))) {
            stop();
            failures.remove(pos);
            counted = null;
            return Result.ARRIVED;
        }
        if (c.aboard().crosses(pos)) return Result.MOVING;
        Vec3 world = Ships.centre(c.level(), pos), there = here == null ? world : Ships.aboard(c.level(), here, world);
        Result r = Result.FAILED;
        if (there != null && !c.isPassenger() && (here != null || isHarbour(BlockPos.containing(there)))) {
            BlockPos now = BlockPos.containing(there);
            if (!pos.equals(aimedFor) || aim == null || aim.distSqr(now) > 3 * 3) aim = now;
            aimedFor = pos.immutable();
            float wet = c.getPathfindingMalus(PathType.WATER);
            if (!c.isInWater()) c.setPathfindingMalus(PathType.WATER, -1); // it throws because it doesn't want to swim
            about = Math.max(1, (int) range - 2);
            thrown = range;
            quiet = true;
            try {
                r = walk(aim, false, Set.of(aim));
            } finally {
                about = 0;
                thrown = 0;
                quiet = false;
                c.setPathfindingMalus(PathType.WATER, wet);
            }
        }
        if (r != Result.FAILED) return r;
        aimedFor = null;
        // On dry land the aim is the block itself. Its failures used to be wiped here like those of any aim, so the wait started from the shortest every time and never grew.
        if (!gap) avoided.put(pos.immutable(), c.level().getGameTime() + TIDE);
        else if (pos.equals(counted)) shun(pos);
        else avoid(pos);
        counted = null;
        return r;
    }

    /** From where it stands, in sight. It stops for that. */
    public boolean canToss(BlockPos pos, double range) {
        if (!c.isSteady() && !c.isPassenger() || pos.distToCenterSqr(seenFrom(pos).add(0, 0.8, 0)) > range * range || !sees(pos)) return false;
        stop();
        return true;
    }

    private static final int HARBOUR = 24;
    private double thrown;

    /** The best it can do on this side may still be near enough for a throw. */
    private boolean endsWithin(Path path, BlockPos pos) {
        return thrown > 0 && path.getEndNode() != null && pos.distToCenterSqr(Vec3.atBottomCenterOf(path.getEndNode().asBlockPos()).add(0, 0.8, 0)) <= (thrown - 0.5) * (thrown - 0.5);
    }

    /** A deck has an end, but ashore it would run after a ship that sets sail, and be lost: it stays around the marks on its own side. */
    private boolean isHarbour(BlockPos there) {
        boolean any = false;
        if (!c.party().isIn()) for (WorkPoint p : c.workCard().points()) if (p.ship().isEmpty()) {
            any = true;
            if (p.pos().distSqr(there) <= HARBOUR * HARBOUR) return true;
        }
        return !any && c.blockPosition().distSqr(there) <= HARBOUR * HARBOUR;
    }

    /** Nothing in the way of a throw. */
    public boolean sees(BlockPos pos) {
        BlockHitResult hit = c.level().clip(new ClipContext(Ships.toLocal(c.level(), pos, c.getEyePosition()), Vec3.atCenterOf(pos), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    /** Where the Cogling is, in the coordinates of the ship that a block belongs to. */
    public Vec3 seenFrom(BlockPos pos) { return Ships.toLocal(c.level(), pos, c.position()); }

    public boolean inReach(BlockPos pos) {
        double reach = c.isPassenger() ? Math.max(SEATED_REACH, this.reach) : this.reach;
        return new AABB(pos).distanceToSqr(Ships.toLocal(c.level(), pos, c.position().add(0, 0.6, 0))) <= reach * reach;
    }

    /** With Extendo Arms: near enough for those, and nothing in between. */
    public boolean stretchesTo(BlockPos pos) { return stretchesTo(pos, CoglingsConfig.EXTENDO_RANGE.get()); }

    private boolean stretchesTo(BlockPos pos, double far) {
        return c.has(Upgrade.EXTENDO) && (c.isSteady() || c.isPassenger()) && new AABB(pos).distanceToSqr(Ships.toLocal(c.level(), pos, c.position().add(0, 0.6, 0))) <= far * far && sees(pos);
    }

    /** Like to, for work that long arms do as well from some way off. */
    public Result stretch(BlockPos pos) { return stretch(pos, CoglingsConfig.EXTENDO_RANGE.get()); }

    private Result stretch(BlockPos pos, double far) {
        if (!stretchesTo(pos, far)) return to(pos);
        stop();
        failures.remove(pos);
        return Result.ARRIVED;
    }

    /** Walk until the block is within arm's reach. Whoever sits stays seated. */
    public Result to(BlockPos pos) {
        if (c.ride().isDriver() && !inReach(pos)) {
            Result r = c.ride().drive(pos);
            return r == Result.FAILED ? fail(pos) : r;
        }
        if (c.isPassenger()) return inReach(pos) ? Result.ARRIVED : fail(pos);
        boolean onDock = onDock(c.level(), c.getOnPos().above()); // no place to work from, it would block the dock
        if (inReach(pos) && c.isSteady() && (!onDock || pos.equals(target) && c.getNavigation().isDone())) {
            stop();
            failures.remove(pos);
            return Result.ARRIVED;
        }
        return walk(pos, false, null);
    }

    /** Walk to the best place for working on this block. When that fails, the block is not avoided: there may be another way. */
    public Result front(BlockPos pos, Set<BlockPos> spots) {
        if (c.isPassenger()) return Result.FAILED;
        if (c.isSteady() && spots.stream().anyMatch(this::standsOn)) {
            stop();
            failures.remove(pos);
            return Result.ARRIVED;
        }
        if (c.aboard().isHeld()) return inReach(pos) ? Result.FAILED : Result.MOVING;
        Result r = walk(pos, false, spots);
        if (r == Result.FAILED) {
            avoided.remove(pos);
            failures.computeIfPresent(pos, (p, n) -> n > 1 ? n - 1 : null); // not yet a failure
        }
        return r;
    }

    private BlockPos beside;
    private long looseUntil;
    private int steps, slips;

    /** Walk right up to a machine, to the side it is worked from if there is room. Otherwise any place within reach will do for a while. */
    public Result beside(BlockPos pos, Direction side) {
        if (c.isPassenger()) return to(pos);
        long now = c.level().getGameTime();
        if (!pos.equals(beside)) {
            beside = pos.immutable();
            steps = slips = 0;
            looseUntil = 0;
        }
        if (now < looseUntil) return to(pos);
        switch (front(pos, besideSpots(c.level(), pos, side))) {
            case FAILED -> { looseUntil = now + 3 * AVOID_TICKS; slips = steps = 0; return Result.MOVING; }
            case MOVING -> {
                if (steps > 0 && ++slips > 3) looseUntil = now + 3 * AVOID_TICKS; // it keeps losing its place
                steps = 0;
                return Result.MOVING;
            }
            case ARRIVED -> { }
        }
        if (steps < STEPS && !c.aboard().isHeld()) {
            Vec3 here = seenFrom(pos), mid = Vec3.atBottomCenterOf(pos);
            Vec3 step = new Vec3(mid.x + Integer.signum(Mth.floor(here.x) - pos.getX()) * NEAR - here.x, 0, mid.z + Integer.signum(Mth.floor(here.z) - pos.getZ()) * NEAR - here.z);
            double left = step.length();
            steps++;
            if (left > 0.05 && c.shuffle(Ships.turned(c.level(), pos, step.scale(Math.min(1, 0.09 / left))))) return Result.MOVING;
            steps = STEPS;
        }
        return Result.ARRIVED;
    }

    private static final int STEPS = 12;
    private static final double NEAR = 0.85;

    /** Where to stand for a machine: on the side it was marked from or faces, else on any side. */
    private static Set<BlockPos> besideSpots(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        Direction front = side.getAxis().isHorizontal() ? side : state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
        Set<BlockPos> best = front == null ? Set.of() : crankSpots(level, pos, front);
        return best.isEmpty() ? crankSpots(level, pos, Direction.UP) : best;
    }

    private boolean standsOn(BlockPos p) {
        Vec3 at = seenFrom(p);
        if (Mth.floor(at.x) != p.getX() || Mth.floor(at.z) != p.getZ()) return false;
        double above = at.y - floor(c.level(), p);
        return above > -0.6 && above < 0.3; // stairs: the last step can lead down to the lower half
    }

    /** Walk onto exactly this block. */
    public Result onto(BlockPos pos) {
        Vec3 off = seenFrom(pos).subtract(Vec3.atBottomCenterOf(pos));
        if (off.x * off.x + off.z * off.z < 0.6 * 0.6 && Math.abs(off.y) < 1) { // big chairs are almost a block high
            stop();
            failures.remove(pos);
            return Result.ARRIVED;
        }
        Result r = walk(pos, true, Set.of(pos));
        if (r == Result.FAILED) failures.remove(pos); // whoever has a seat should be back soon: always the shortest wait
        return r;
    }

    private Result walk(BlockPos pos, boolean exact, @Nullable Set<BlockPos> only) {
        if (c.isPassenger()) c.stopRiding();
        if (c.aboard().isHeld()) { // waits until the deck levels out
            c.getNavigation().stop();
            return Result.MOVING;
        }
        if (!quiet && c.aboard().crosses(pos)) return Result.MOVING;
        if (chain.isOn()) { // part of the way on a Chain Conveyor: from where it lets go, it looks for the rest of the way afresh
            if (chain.ride()) return Result.MOVING;
            ticks = still = retries = 0;
        }
        boolean fresh = !pos.equals(target);
        Vec3 here = seenFrom(pos);
        if (fresh) {
            lift.leave();
            target = pos.immutable();
            ticks = still = retries = queued = 0;
            last = here;
            chain.plan(pos);
            if (lift.knows(pos)) lift.plan(pos); // it took the elevator there before: no looking for stairs again
        }
        if (lift.isBusy()) { // to another floor in an elevator: from where it steps out, it looks for the rest of the way afresh
            Result ride = lift.tick();
            if (ride == Result.MOVING) return ride;
            ticks = still = retries = 0;
            c.getNavigation().stop();
            if (ride == Result.FAILED) return fail(pos);
        }
        if (chain.grab()) {
            ticks = still = retries = 0;
            return Result.MOVING;
        }
        ticks++;
        if (ticks % 20 == 0) {
            still = here.distanceToSqr(last) < 0.25 ? still + 1 : 0;
            last = here;
        }
        if (exact && !fresh && c.getNavigation().isDone()) {
            // the pathfinder is content with "close enough", which can be the edge of the block next to it
            Vec3 mid = Vec3.atBottomCenterOf(pos);
            if (here.distanceToSqr(mid) < 2 * 2) {
                Vec3 to = Ships.toWorld(c.level(), pos, mid);
                c.getMoveControl().setWantedPosition(to.x, to.y, to.z, 1.0);
            }
        }
        boolean lost = c.getNavigation().isDone() || still >= 2;
        if (fresh || queued > 0 || lost && ticks % 10 == 0) {
            boolean first = fresh || queued > 0 && queuedFirst;
            Turn turn = turn(c.level());
            boolean again = failures.containsKey(pos); // no way there the last time: most likely the long kind of search once more
            if (turn.nanos >= SEARCH_NANOS || again && turn.again) { // the others have used up this tick: wait for the next
                if (queued < PATIENCE || turn.forced) {
                    if (queued++ == 0) queuedFirst = first;
                    return Result.MOVING;
                }
                turn.forced = true; // nobody waits for ever, but only one per tick jumps the queue
            }
            queued = 0;
            if (!first && ++retries > 6) return fail(pos);
            if (still >= 2) still = 0;
            Set<BlockPos> spots = chain.boarding() != null ? Set.of(chain.boarding()) : only != null ? only : standingSpots(pos);
            boolean adrift = !c.isSteady() && !c.isInWater() && !Climb.isOn(c); // on a ladder it knows where it is
            Path path = null;
            if (!spots.isEmpty() && !adrift) {
                long began = System.nanoTime();
                path = c.parasol().find(pos, () -> c.getNavigation().createPath(spots, about));
                turn.nanos += System.nanoTime() - began;
                turn.again |= again;
            }
            if (chain.boarding() != null && (path == null || !path.canReach())) { // no way under the wheel: on foot then
                chain.forget();
                return Result.MOVING;
            }
            if (path == null || !path.canReach() && !endsWithin(path, pos)) {
                if (adrift) return Result.MOVING; // falling: try again after landing
                if (lift.plan(pos)) return Result.MOVING; // no stairs, but an elevator
                return fail(pos);
            }
            c.getNavigation().moveTo(path, 1.0);
        }
        if (ticks > 1200) return fail(pos);
        return Result.MOVING;
    }

    private Result fail(BlockPos pos) {
        if (!quiet) avoid(pos);
        stop();
        return Result.FAILED;
    }

    // ------------------------------------------------------------------------------------------------ taking turns

    /**
     * Looking for a way is the dearest thing a Cogling does, above all when there is none: one such search takes as long as the whole tick of a few hundred Coglings.
     * A crew that is stuck together, or loaded together, would all look in the same tick and stall the server. So each world spends only so much time per tick on it,
     * and lets only one Cogling per tick look again for a way it didn't find before. Whoever comes after that stands and waits for the next tick.
     */
    private static final long SEARCH_NANOS = 8_000_000L;
    private static final int PATIENCE = 40;
    private static final class Turn { long tick = Long.MIN_VALUE, nanos; boolean again, forced; }
    private static final Map<Level, Turn> TURNS = new WeakHashMap<>();
    private int queued;
    private boolean queuedFirst;

    private static Turn turn(Level level) {
        Turn t = TURNS.computeIfAbsent(level, l -> new Turn());
        long now = level.getGameTime();
        if (t.tick != now) {
            t.tick = now;
            t.nanos = 0;
            t.again = t.forced = false;
        }
        return t;
    }

    /** Free floor around the block from which it can be reached, from two below to one above. */
    private Set<BlockPos> standingSpots(BlockPos pos) {
        Set<BlockPos> out = new HashSet<>();
        Level level = c.level();
        if (c.canBeIn(pos)) out.add(pos);
        if (c.canBeIn(pos.above())) out.add(pos.above());
        if (c.swims() && !canStand(level, pos.below()) && c.canBeIn(pos.below())) out.add(pos.below());
        for (Direction d : Direction.Plane.HORIZONTAL)
            for (int dy = lowest; dy <= 1; dy++) {
                BlockPos p = pos.relative(d).above(dy);
                if (canStand(level, p) || dy > -2 && c.canBeIn(p)) out.add(p); // afloat it is not so exact
            }
        if (out.stream().anyMatch(p -> !onDock(level, p))) out.removeIf(p -> onDock(level, p));
        return dryIfAny(level, out);
    }

    /** Where feet end up in this block: on a slab or carpet in it, or on whatever is below. */
    private static double floor(Level level, BlockPos p) {
        VoxelShape in = level.getBlockState(p).getCollisionShape(level, p), below = level.getBlockState(p.below()).getCollisionShape(level, p.below());
        return !in.isEmpty() ? p.getY() + in.max(Direction.Axis.Y) : p.getY() - 1 + (below.isEmpty() ? 0 : below.max(Direction.Axis.Y));
    }

    /** The places from which a Hand Crank's grip is at hand: in front of a crank on a wall, beside one that stands or hangs. */
    public static Set<BlockPos> crankSpots(Level level, BlockPos crank, Direction facing) {
        for (int dy : new int[]{0, -1, 1, -2}) {
            Set<BlockPos> out = new HashSet<>();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos p = crank.relative(d).above(dy);
                if (d != facing && !facing.getAxis().isVertical() || !canStand(level, p) || p.getY() - floor(level, p) > 0.5 || onDock(level, p)) continue; // the space above a carpet is no place to stand
                out.add(p);
                // for the pathfinder, someone on a slab stands in the block above it
                if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) out.add(p.above());
            }
            if (!out.isEmpty()) return dryIfAny(level, out);
        }
        return Set.of();
    }

    /** They work with wet feet if they must, and under water too, but not when there is another way. */
    private static Set<BlockPos> dryIfAny(Level level, Set<BlockPos> places) {
        if (places.stream().anyMatch(p -> level.getFluidState(p).isEmpty())) places.removeIf(p -> !level.getFluidState(p).isEmpty());
        return places;
    }

    private static boolean onDock(Level level, BlockPos feet) { return level.getBlockState(feet.below()).getBlock() instanceof WindingDockBlock; }

    /** Whether there is a floor to stand on in this block. */
    public static boolean canStand(Level level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockState at = level.getBlockState(p), below = level.getBlockState(p.below());
        return at.getCollisionShape(level, p).isEmpty() && (at.getFluidState().isEmpty() || at.getFluidState().is(FluidTags.WATER)) && !below.getCollisionShape(level, p.below()).isEmpty()
            || !at.getCollisionShape(level, p).isEmpty() && at.getCollisionShape(level, p).max(Direction.Axis.Y) <= 0.5;
    }
}
