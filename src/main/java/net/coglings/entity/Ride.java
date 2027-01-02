package net.coglings.entity;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.WorkPoint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Sitting in something that isn't its own seat for work. On trains and other moving contraptions it stays seated, and Create lets it conduct when it has a schedule.
 * Where a player has led it, it stays too, until it gets a new card or a tap with a wrench. Out of a cart or boat that has stopped near its work it climbs by itself.
 */
public final class Ride {
    private static final int STOPPED = 40;
    private final Cogling c;
    private boolean put;
    private int still, afoot;
    private Vec3 last = Vec3.ZERO;
    /** What it was at the wheel of just now. */
    @Nullable private Entity wheel;

    Ride(Cogling c) { this.c = c; }

    static boolean isSeat(Entity vehicle) { return vehicle instanceof SeatEntity || vehicle instanceof AbstractContraptionEntity; }

    void put() { put = true; }
    void free() { put = false; }
    boolean isPut() { return put; }

    /** What it does as a passenger, or null when it is free to work. */
    @Nullable
    CoglingStatus tick() {
        Entity vehicle = c.getVehicle();
        if (vehicle == null) {
            if (put && ++afoot > 20) put = false; // for a moment, while a train is put together, nobody sits anywhere
            still = 0;
            return null;
        }
        afoot = 0;
        if (wheel != vehicle) wheel = null;
        if (vehicle instanceof AbstractContraptionEntity) {
            boolean conducting = vehicle instanceof CarriageContraptionEntity train && train.getCarriage() != null && train.getCarriage().train != null && train.getCarriage().train.runtime.getSchedule() != null;
            return c.handcar().isWinding() ? CoglingStatus.DOCKED : conducting ? CoglingStatus.CONDUCTING : CoglingStatus.RIDING;
        }
        if (vehicle instanceof SeatEntity) return !put || !c.hasJob() || c.workCard().job().usesSeat() ? null : CoglingStatus.RIDING;
        if (isDriver() || rows(vehicle)) {
            wheel = vehicle;
            return null;
        }
        if (wheel == vehicle && Passengers.seats(vehicle, c)) return null;
        wheel = null;
        still = vehicle.position().distanceToSqr(last) < 1e-4 ? still + 1 : 0;
        last = vehicle.position();
        if (still > STOPPED && c.hasJob()) for (WorkPoint p : c.workCard().points()) if (c.inWorkRange(p.pos()) && p.isHere(c.level())) {
            c.stopRiding();
            return null;
        }
        if (still > STOPPED / 4 && c.party().wantsOut()) {
            c.stopRiding();
            return null;
        }
        return CoglingStatus.RIDING;
    }

    /** At the oars of a boat, with a route to row it along. */
    private boolean rows(Entity vehicle) {
        return vehicle.getFirstPassenger() == c && net.coglings.route.Cars.isBoat(vehicle) && c.hasJob() && c.workCard().job() == net.coglings.card.Job.ROUTE && !c.workCard().isWalked();
    }

    // ------------------------------------------------------------------------------------------------ at the wheel of an Automobility car

    private static final double THERE = 4.5;
    private int ticks, stuck, reverse, tries;
    @Nullable private BlockPos goal;
    private Vec3 was = Vec3.ZERO;

    /** A car with the mod's own Mob Controller follows the way its driver has in mind. */
    boolean isDriver() {
        Entity v = c.getVehicle();
        return v != null && CoglingsConfig.DRIVE.get() && v.getFirstPassenger() == c && BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).toString().equals("automobility:automobile");
    }

    /** Drives until the block is a few steps away. It costs twice as much as walking. */
    Travel.Result drive(BlockPos pos) {
        Vec3 here = c.getVehicle().position();
        if (pos.distToCenterSqr(here) < THERE * THERE) {
            goal = null;
            c.getNavigation().stop();
            return Travel.Result.ARRIVED;
        }
        if (!pos.equals(goal)) {
            goal = pos.immutable();
            ticks = stuck = reverse = tries = 0;
            was = here;
        }
        if (reverse > 0) {
            backOut();
        } else if (ticks++ % 20 == 0) {
            stuck = ticks > 1 && here.distanceToSqr(was) < 1 ? stuck + 1 : 0;
            was = here;
            if (c.getNavigation().isDone() && !c.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1)) stuck = 2;
            if (stuck > 1) {
                stuck = ticks = 0;
                reverse = REVERSE;
                tries++;
            }
            if (tries > 6) { // no way through for a car: on foot, then
                goal = null;
                c.stopRiding();
                c.getNavigation().stop();
                return Travel.Result.MOVING;
            }
        }
        Path way = c.getNavigation().getPath();
        if (way != null) while (way.getNextNodeIndex() < way.getNodeCount() - 1 && way.getNextNode().asVec3().distanceToSqr(here) < AHEAD * AHEAD) way.advance(); // what is right under the car gives no direction
        c.spend(CoglingsConfig.DRIVE_COST.get());
        return Travel.Result.MOVING;
    }

    private static final double AHEAD = 5;
    private static final int REVERSE = 28;

    /** The Mob Controller only reverses for a way that leads straight back, and then only in the first 30 of every 80 ticks. In the others it would turn round, so it waits. */
    private void backOut() {
        Entity v = c.getVehicle();
        if (v.level().getGameTime() % 80 > 29) {
            c.getNavigation().stop();
            return;
        }
        if (--reverse == 0) {
            c.getNavigation().stop();
            return;
        }
        Vec3 back = v.position().subtract(Vec3.directionFromRotation(0, v.getYRot()).scale(12));
        BlockPos b = BlockPos.containing(back);
        c.getNavigation().moveTo(new Path(List.of(new Node(b.getX(), b.getY(), b.getZ())), b, false), 1);
    }
}
