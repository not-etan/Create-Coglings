package net.coglings.entity;

import java.util.Objects;
import java.util.UUID;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.dock.Docks;
import net.coglings.ships.Ships;
import net.coglings.dock.WindingDockBlock;
import net.coglings.dock.WindingDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.coglings.Look;
import net.coglings.Upgrade;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Finds a free, working dock when the spring runs low, backs up to it and stays until fully wound. */
final class DockVisit {
    private static final double DISTANCE = 0.42; // from the dock's front to the Cogling's middle, so the key meets the chuck
    private static final double FURTHER = 0.115, CRATE = 0.165; // the key is further out behind a pack
    private final Cogling c;
    private BlockPos dock;
    private boolean docked;
    private static final double LAST = 0.05; // with this little left it stops working while it waits for a dock: just enough for the way there
    private int wait, starved;
    private boolean waiting;

    DockVisit(Cogling c) {
        this.c = c;
    }

    void leave() {
        if (dock != null) Claims.release(c.level(), dock, c.getUUID());
        dock = null;
        docked = false;
        waiting = false;
    }

    /** Null when there is no reason to be at a dock. */
    CoglingStatus tick() {
        if (c.party().isOnTheMove()) { // its player doesn't wait
            leave();
            return null;
        }
        if (dock == null) {
            if (wait-- > 0) return waiting && !c.isCalledOff() && !c.aboard().isHeld() ? CoglingStatus.WAITING : null;
            waiting = false;
            if (!wantsWinding()) {
                if (!wantsFilling()) return null;
                wait = 40;
                dock = store();
                if (dock == null) return null;
            }
            wait = 40;
            if (dock == null) dock = find(true);
            if (dock != null && share() >= CoglingsConfig.LOW_TENSION.get() && c.has(Upgrade.HASTY) && !isOffDuty() && Ships.centre(c.level(), dock).distanceToSqr(c.position()) > NEARBY * NEARBY) dock = null; // at half it only goes when that is no long way
            if (dock == null) {
                BlockPos taken = share() < CoglingsConfig.LOW_TENSION.get() || net.coglings.route.Yards.isExpected(c) ? find(false) : null;
                if (taken != null && Docks.at(c.level(), taken) instanceof WindingDockBlockEntity be) be.ask();
                waiting = share() < LAST && c.hasJob() && !c.isPassenger() && !c.isCalledOff() && couldWind();
                return waiting ? CoglingStatus.WAITING : null;
            }
            starved = 0;
        }
        WindingDockBlockEntity be = Docks.at(c.level(), dock);
        if (be == null || !Claims.claim(c.level(), dock, c.getUUID()) || !be.canWind() && ++starved > 20) {
            c.travel().avoid(dock);
            leave();
            return null;
        }
        if (!docked && c.aboard().isHeld()) { // the deck leans too far to walk: let others have the dock, and work what is in reach
            leave();
            return null;
        }
        if (!docked) {
            switch (c.travel().onto(standing(dock))) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { leave(); return null; }
                case ARRIVED -> docked = true;
            }
            c.tether().note(be);
            c.say(Noise.DOCK);
        }
        Direction out = be.getBlockState().getValue(WindingDockBlock.HORIZONTAL_FACING);
        Vec3 here = c.travel().seenFrom(dock); // on a ship, everything from here on happens in the ship's own coordinates
        double off = 0.5 + DISTANCE + c.tail() + (c.look().carriesOnTop() ? 0 : c.wearsCrate() ? CRATE : c.wearsPack() ? FURTHER : 0) + (c.look() == Look.UNICOG && (c.wearsPack() || c.hasFrame()) ? 0.03 : 0); // clear of its wheel
        Vec3 spot = Vec3.atBottomCenterOf(dock).add(out.getStepX() * off, here.y - dock.getY(), out.getStepZ() * off);
        if (here.distanceToSqr(spot) > 1.5 * 1.5 || c.isPassenger()) { // knocked away
            docked = false;
            return CoglingStatus.WALKING;
        }
        c.setPos(Ships.toWorld(c.level(), dock, here.lerp(spot, 0.3)));
        c.faceYaw(Ships.yaw(c.level(), dock, Vec3.atLowerCornerOf(out.getNormal())));
        int given = be.wind(c.maxTension() - c.tension(), c.windingRate());
        c.setTension(c.tension() + given);
        if (c.tension() >= c.maxTension() || c.knows(Talent.QUICK_SIP) && share() >= 0.75 && c.hasJob()) {
            if (fill(be)) return CoglingStatus.DOCKED;
            c.say(Noise.WOUND);
            leave();
            wait = 40;
        } else if (given < c.windingRate() && (c.hasJob() && share() >= 0.7 || be.isAsked() && share() >= 0.4)) {
            // the dock has run dry: go back to work while it fills up, or let someone else have a turn
            leave();
            wait = 40;
        }
        return CoglingStatus.DOCKED;
    }

    /** Its spring is full: now the pack. False when that is full too, when the dock has no more to spare, or when someone else needs it. */
    private boolean fill(WindingDockBlockEntity be) {
        int room = be.isAsked() ? 0 : c.packs().room();
        if (room <= 0) return false;
        int given = be.windPack(room);
        c.packs().setCharge(c.packs().charge() + given);
        return given == CoglingsConfig.packRate() && given < room;
    }

    /** Off to a dock or at one. */
    boolean isBusy() { return dock != null; }

    /** A mechanic with room in its Winding Pack, and time. */
    private boolean wantsFilling() { return !c.aboard().isHeld() && !c.isPassenger() && !c.isCalledOff() && c.wantsPack() && c.packs().room() > 0; }

    private BlockPos store() {
        UUID ship = Ships.under(c);
        int room = c.packs().room();
        return Docks.nearest(c.level(), c.position(), c.dockRange(), p -> isInReach(p, ship, true) && Claims.isFree(c.level(), p, c.getUUID()) && !isOccupied(p), be -> be.canFill(room));
    }

    private double share() { return c.tension() / (double) c.maxTension(); }

    /** One near both of its jobs if there is any, else one near the job it is at. */
    private BlockPos find(boolean free) {
        BlockPos p = find(free, true);
        return p != null || c.spareCard() == null ? p : find(free, false);
    }

    private BlockPos find(boolean free, boolean forBoth) {
        // someone at a crank may be the one who turns the dock's shaft, so that only counts when there is nothing left to lose
        boolean cranking = c.status() == CoglingStatus.CRANKING && c.tension() > 60 * CoglingsConfig.crankCost(c.crankSpeed(c.workCard()));
        UUID ship = Ships.under(c); // there is no walking between a ship and the ground
        return Docks.nearest(c.level(), c.position(), c.dockRange(),
            p -> isInReach(p, ship, forBoth) && (!free || Claims.isFree(c.level(), p, c.getUUID()) && !isOccupied(p)),
            be -> cranking ? be.canWindAlone() : be.canWind());
    }

    private boolean isInReach(BlockPos p, UUID ship, boolean forBoth) {
        return isAround(p, ship, forBoth) && !c.travel().isAvoided(p) && !c.travel().isAvoided(standing(p));
    }

    private boolean isAround(BlockPos p, UUID ship, boolean forBoth) {
        return Objects.equals(Ships.of(c.level(), p), ship) && ((ServerLevel) c.level()).isPositionEntityTicking(p) && c.keepsWorkInRange(p, forBoth);
    }

    /** Whether there is a dock with something in its spring that is only taken, or in someone's way, right now. */
    private boolean couldWind() {
        UUID ship = Ships.under(c);
        return Docks.nearest(c.level(), c.position(), c.dockRange(), p -> isAround(p, ship, false), WindingDockBlockEntity::canWindAlone) != null; // also one it couldn't get to a moment ago
    }

    /** Someone stands where a Cogling has to be, probably looking at the dock. */
    private boolean isOccupied(BlockPos dock) {
        AABB room = AABB.ofSize(Ships.centre(c.level(), standing(dock)), 0.7, 0.7, 0.7);
        return !c.level().getEntitiesOfClass(LivingEntity.class, room, e -> !(e instanceof Cogling) && !e.isSpectator() && e.isAlive()).isEmpty();
    }

    /** Whether there is one that it could go to right now. */
    boolean isNear() { return !c.aboard().isHeld() && find(true) != null; }

    private boolean wantsWinding() {
        if (c.aboard().isHeld()) return false; // it can't walk there now
        if (c.isPassenger() && (!c.post().isSeated() || c.aboard().isSteep() && share() > 0.04)) return false; // not the moment to leave a seat
        if (c.wantsFull()) return share() < 0.94;
        return share() < (isOffDuty() ? 0.7 : c.knows(Talent.LAST_DROP) ? Math.min(0.05, CoglingsConfig.LOW_TENSION.get()) : c.has(Upgrade.HASTY) ? Math.max(Stride.HALF, CoglingsConfig.LOW_TENSION.get()) : CoglingsConfig.LOW_TENSION.get());
    }

    private static final double NEARBY = 16;

    private boolean isOffDuty() {
        return switch (c.status()) {
            case IDLE, NOTHING, RESTING, STANDBY, AT_EASE, FORBIDDEN, AWAY, OFF_SHIFT -> true; // nothing better to do
            case FOLLOWING, LEFT_BEHIND -> true; // only asked while its player rests, or is gone
            default -> false;
        };
    }

    private BlockPos standing(BlockPos dock) {
        var state = c.level().getBlockState(dock);
        return state.hasProperty(WindingDockBlock.HORIZONTAL_FACING) ? dock.relative(state.getValue(WindingDockBlock.HORIZONTAL_FACING)) : dock;
    }
}
