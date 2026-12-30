package net.coglings.entity;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.card.PointMode;
import net.coglings.card.WorkPoint;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** The seat a Cogling works from. A ship can lean as far as it likes, whoever sits stays where they are. */
public final class Post {
    private final Cogling c;
    @Nullable private BlockPos seat;
    private int wait;

    Post(Cogling c) {
        this.c = c;
    }

    public boolean isSeated() { return seat != null && c.getVehicle() instanceof SeatEntity; }

    /** Null as soon as there is nothing to do about seats: it sits, or has to work on foot. */
    @Nullable
    CoglingStatus tick() {
        Level level = c.level();
        List<WorkPoint> seats = c.workCard().job().usesSeat() ? c.workCard().points(PointMode.POST) : List.of();
        if (c.getVehicle() instanceof SeatEntity s) {
            BlockPos on = s.blockPosition();
            if (!c.ride().isPut() && seats.stream().noneMatch(p -> p.pos().equals(on))) { // a new card without this seat
                c.stopRiding();
                leave();
                return null;
            }
            seat = on;
            Claims.claim(level, seat, c.getUUID());
            return null;
        }
        if (seats.isEmpty() || c.isPassenger() || c.isUp()) return null;
        if (c.aboard().isHeld()) { // no walking now
            leave();
            return null;
        }
        if (seat != null && !isFree(seat)) leave();
        if (seat == null) {
            if (wait-- > 0) return null;
            wait = 20;
            for (WorkPoint p : seats) if (!c.travel().isAvoided(p.pos()) && c.inWorkRange(p.pos()) && p.isHere(level) && isFree(p.pos()) && Claims.claim(level, p.pos(), c.getUUID())) {
                seat = p.pos();
                break;
            }
            if (seat == null) return null;
        }
        Claims.claim(level, seat, c.getUUID());
        switch (c.travel().onto(seat)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { leave(); return null; }
            case ARRIVED -> SeatBlock.sitDown(level, seat, c);
        }
        return null;
    }

    private static final int NEAR = 8;

    /** Off duty: on a ship it runs for the nearest free seat and holds on there, or crouches where it is. On the ground it just takes a break. */
    CoglingStatus rest() {
        Level level = c.level();
        boolean aboard = Ships.under(c) != null;
        if (c.isPassenger()) return aboard ? CoglingStatus.BRACED : CoglingStatus.AT_EASE;
        if (!aboard) {
            c.getNavigation().stop();
            return CoglingStatus.AT_EASE;
        }
        if (c.aboard().isHeld()) {
            leave();
            return CoglingStatus.BRACED;
        }
        if (seat != null && !isFree(seat)) leave();
        if (seat == null && wait-- <= 0) {
            wait = 40;
            BlockPos here = Ships.blockAt(c);
            double best = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.betweenClosed(here.offset(-NEAR, -2, -NEAR), here.offset(NEAR, 2, NEAR))) {
                if (p.distSqr(here) >= best || !level.isLoaded(p) || !(level.getBlockState(p).getBlock() instanceof SeatBlock) || c.travel().isAvoided(p) || !isFree(p)) continue;
                best = p.distSqr(here);
                seat = p.immutable();
            }
        }
        if (seat == null || !Claims.claim(level, seat, c.getUUID())) return CoglingStatus.BRACED;
        switch (c.travel().onto(seat)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> leave();
            case ARRIVED -> SeatBlock.sitDown(level, seat, c);
        }
        return CoglingStatus.BRACED;
    }

    private boolean isFree(BlockPos pos) {
        Level level = c.level();
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof SeatBlock && !SeatBlock.isSeatOccupied(level, pos) && Claims.isFree(level, pos, c.getUUID());
    }

    /** Lets others have the seat. Does not stand up. */
    void leave() {
        if (seat != null) Claims.release(c.level(), seat, c.getUUID());
        seat = null;
    }
}
