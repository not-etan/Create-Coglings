package net.coglings.entity;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * A long way on foot that a Chain Conveyor also goes: the Cogling walks under the nearest wheel, takes hold of the chain where a player with a wrench would,
 * hangs on from wheel to wheel at the speed of the chain, and lets go over the wheel closest to where it is going. Hanging costs its spring nothing.
 */
public final class ChainRide {
    /** A ride is worth looking for from this many blocks (marks are at most 48 apart, 96 with a Surveyor's range), and a wheel counts as near within this many of either end. */
    private static final int WORTH = 24, NEAR = 12;
    /** How far below a wheel the floor may be for it to get on or off there. */
    private static final int REACH = 5;
    private static final int MOST_WHEELS = 64, LOOK_AGAIN = 200, HELD = 20, STALLED = 100;
    /** A chain slower than this is no help: at 32 RPM it moves at two thirds of a Cogling's walk. */
    private static final float SLOWEST = 32;
    private final Cogling c;
    /** The wheels it passes, first to last, and the place under the first one where it takes hold. */
    @Nullable private List<BlockPos> wheels;
    @Nullable private BlockPos under;
    private boolean on, landing;
    private int leg, held, stalled;
    private float along;
    @Nullable private BlockPos lookedFor;
    private long lookedAt;

    ChainRide(Cogling c) { this.c = c; }

    public boolean isOn() { return on; }
    /** Where it walks first, if it has a ride in mind. */
    @Nullable BlockPos boarding() { return on || wheels == null ? null : under; }

    void forget() {
        wheels = null;
        under = null;
    }

    @Nullable private static ChainConveyorBlockEntity wheel(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ChainConveyorBlockEntity be && !be.isRemoved() ? be : null;
    }

    /** Standing room below a wheel, with nothing but air up to it. */
    @Nullable private static BlockPos below(Level level, BlockPos wheel) {
        for (int down = 1; down <= REACH; down++) {
            BlockPos p = wheel.below(down);
            if (Travel.canStand(level, p) && level.getBlockState(p).getFluidState().isEmpty()) return down == 1 ? null : p; // right under it there is no room to hang
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return null;
        }
        return null;
    }

    /** At the start of a new walk: is there a chain that goes most of the way? */
    void plan(BlockPos target) {
        forget();
        Level level = c.level();
        if (on || !CoglingsConfig.CHAINS.get() || Ships.under(c) != null || c.isPassenger()) return;
        BlockPos here = c.blockPosition();
        double all = Math.sqrt(here.distSqr(target));
        if (all < WORTH) return;
        if (target.equals(lookedFor) && level.getGameTime() - lookedAt < LOOK_AGAIN) return; // nothing there a moment ago
        lookedFor = target.immutable();
        lookedAt = level.getGameTime();
        List<ChainConveyorBlockEntity> near = new ArrayList<>();
        for (int cx = here.getX() - NEAR >> 4; cx <= here.getX() + NEAR >> 4; cx++) for (int cz = here.getZ() - NEAR >> 4; cz <= here.getZ() + NEAR >> 4; cz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            for (BlockEntity be : chunk.getBlockEntities().values()) if (be instanceof ChainConveyorBlockEntity w && Math.abs(w.getSpeed()) >= SLOWEST && !w.connections.isEmpty() && w.getBlockPos().closerThan(here, NEAR) && below(level, w.getBlockPos()) != null) near.add(w);
        }
        if (near.isEmpty()) return;
        near.sort((a, b) -> Double.compare(a.getBlockPos().distSqr(here), b.getBlockPos().distSqr(here)));
        ChainConveyorBlockEntity first = near.get(0);
        // everything the chain reaches from there, and of that the wheel with standing room below that is closest to where it is going
        Map<BlockPos, BlockPos> from = new HashMap<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        from.put(first.getBlockPos(), first.getBlockPos());
        open.add(first.getBlockPos());
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        while (!open.isEmpty() && from.size() <= MOST_WHEELS) {
            BlockPos at = open.poll();
            ChainConveyorBlockEntity w = wheel(level, at);
            if (w == null) continue;
            double left = Math.sqrt(at.distSqr(target));
            if (left < least && !at.equals(first.getBlockPos()) && below(level, at) != null) {
                least = left;
                best = at;
            }
            for (BlockPos to : w.connections) {
                BlockPos next = at.offset(to);
                if (!from.containsKey(next) && wheel(level, next) != null) {
                    from.put(next, at);
                    open.add(next);
                }
            }
        }
        if (best == null || least > NEAR * 2 || Math.sqrt(first.getBlockPos().distSqr(here)) + least > all * 0.5) return; // not much of a short cut
        List<BlockPos> way = new ArrayList<>();
        for (BlockPos at = best; ; at = from.get(at)) {
            way.add(0, at);
            if (at.equals(first.getBlockPos())) break;
        }
        wheels = way;
        under = below(level, first.getBlockPos());
    }

    /** Close enough to the place under the first wheel: up it goes. */
    boolean grab() {
        if (wheels == null || under == null || on) return false;
        Vec3 off = c.position().subtract(Vec3.atBottomCenterOf(under));
        if (off.x * off.x + off.z * off.z > 1.5 * 1.5 || Math.abs(off.y) > 1.5) return false;
        ChainConveyorBlockEntity w = wheel(c.level(), wheels.get(0));
        if (w == null || Math.abs(w.getSpeed()) < SLOWEST || !w.connections.contains(wheels.get(1).subtract(wheels.get(0)))) {
            forget();
            return false;
        }
        c.getNavigation().stop();
        on = true;
        c.award("step/ride"); // for a quest
        leg = 0;
        along = 0;
        stalled = 0;
        held = HELD;
        return true;
    }

    /** One tick further along the chain. False once it has let go. */
    boolean ride() {
        if (!on || wheels == null) return false;
        held = HELD;
        ChainConveyorBlockEntity w = wheel(c.level(), wheels.get(leg));
        BlockPos to = wheels.get(leg + 1).subtract(wheels.get(leg));
        if (w == null || !w.connections.contains(to)) { // the chain is gone
            letGo();
            return false;
        }
        float speed = Math.abs(w.getSpeed()) / 360F;
        if (speed == 0 && ++stalled > STALLED) { // it doesn't hang about on a chain that stands still
            letGo();
            return false;
        }
        along += speed;
        w.prepareStats();
        ChainConveyorBlockEntity.ConnectionStats stats = w.connectionStats.get(to);
        if (stats == null) {
            letGo();
            return false;
        }
        if (along >= stats.chainLength()) {
            along -= stats.chainLength();
            if (++leg >= wheels.size() - 1) {
                letGo();
                return false;
            }
            return ride(); // round the wheel and on to the next chain
        }
        Vec3 hand = w.getPackagePosition(along, to), at = hand.subtract(0, c.getBbHeight() + 0.05, 0), now = c.position();
        Vec3 step = at.subtract(now);
        if (step.lengthSqr() > 0.6 * 0.6) at = now.add(step.normalize().scale(0.6)); // up to the chain, and round a wheel, no faster than this
        c.setPos(at.x, at.y, at.z);
        c.setDeltaMovement(Vec3.ZERO);
        c.fallDistance = 0;
        Vec3 way = stats.end().subtract(stats.start());
        c.setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
        c.setYBodyRot(c.getYRot());
        c.setYHeadRot(c.getYRot());
        return true;
    }

    void letGo() {
        if (on) landing = true;
        on = false;
        forget();
    }

    /** Every tick, whatever else it does: nobody is left hanging because it stopped asking for the way, and dropping off a chain doesn't hurt. */
    void tick() {
        if (on && --held < 0) letGo();
        if (landing) {
            c.fallDistance = 0;
            if (c.onGround() || c.isInWater() || c.isPassenger()) landing = false;
        }
    }
}
