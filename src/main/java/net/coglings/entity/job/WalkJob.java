package net.coglings.entity.job;

import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * Walks a route, from stop to stop. The way is known, so nothing has to be searched for, however long it is: it only ever looks for a way to a place on the line a few steps ahead.
 * At a stop it loads and unloads like a driver does, by tossing, with what its arms can hold. It goes to a Winding Dock like everybody else, wherever one is near its way.
 * Unlike a car it doesn't go on where nobody is: it walks where the world runs anyway, and takes up its round where it left it.
 */
final class WalkJob extends RouteJob {
    /** How far ahead on the line it looks for a way, how close to that place it looks on, and how far from its route it still finds back. */
    private static final int HOP = 10, NEAR = 3, LOST = 48;
    private static final int CHECK = 100, BACK = 200;

    private final Freight freight;
    private final Kegs kegs;
    private final Tour tour;
    private double s, left, usual = 0.13;
    private int dir = 1;
    private boolean under, placed, lost, tired;

    WalkJob(Cogling c, WorkCard card) {
        super(c, card, false);
        freight = new Freight(c, card);
        kegs = new Kegs(c, card);
        tour = new Tour(c);
    }

    @Override protected double place() { return s; }
    @Override protected boolean keepsLoaded() { return false; }

    @Override
    public void save(CompoundTag t) {
        if (!placed) return;
        t.putDouble("S", s);
        t.putDouble("Left", under ? left : 0);
        t.putDouble("Usual", usual);
        t.putInt("Dir", dir);
        t.putBoolean("Ready", ready);
        t.putBoolean("Loading", freight.loading && !under);
        t.putBoolean("Told", told);
        t.putInt("Fails", fails);
    }

    @Override
    public void load(CompoundTag t) {
        if (track == null || !t.contains("S")) return;
        placed = true;
        s = track.wrap(t.getDouble("S"));
        left = t.getDouble("Left");
        under = left > 0.01;
        usual = Math.clamp(t.getDouble("Usual"), 0.03, 0.6);
        dir = t.getInt("Dir") < 0 ? -1 : 1;
        ready = t.getBoolean("Ready");
        freight.loading = t.getBoolean("Loading");
        told = t.getBoolean("Told");
        fails = t.getInt("Fails");
        fresh();
    }

    /** The stops of a route are far apart by nature. What is wrong with a mark only shows when it stands next to it. */
    @Override
    @Nullable
    public WorkPoint trouble() {
        for (WorkPoint p : card.points()) if (!p.isHere(c.level())) return p;
        return null;
    }

    @Override
    public CoglingStatus tick() {
        if (track == null) return CoglingStatus.NOTHING;
        if (c.isPassenger()) { // someone put it there
            placed = false;
            return CoglingStatus.RIDING;
        }
        if (!placed || c.tickCount % 20 == 0) locate();
        if (lost) {
            c.setAt(Component.translatable("create_coglings.goggles.off_route"));
            return CoglingStatus.STUCK;
        }
        return under ? walk() : stop();
    }

    /** Where on the route it is. At a stop, and on its way, it knows; but it may have been carried off, or be new here. */
    private void locate() {
        Vec3 p = c.position();
        if (placed) {
            double off = track.offLine(p, s);
            if (off <= 16) {
                lost = false;
                return;
            }
            double nearest = track.nearest(p), there = track.offLine(p, nearest);
            lost = there > LOST;
            if (!under || lost || there > off - 4) return; // back to where it was, then
            s = nearest;
            left = Math.max(0.5, track.toNextStop(s, dir));
            fresh();
            return;
        }
        s = track.nearest(p);
        lost = track.offLine(p, s) > LOST;
        if (lost) return;
        placed = true;
        // between two stops it sets off like from one: when it may, and with enough winding
        double stop = nearStop();
        if (stop >= 0) s = stop;
        under = false;
        ready = stop < 0;
        freight.reset();
        here = idle = 0;
        hold = null;
        fresh();
    }

    /** The stop it is at, or -1. */
    private double nearStop() {
        for (int d : new int[] {1, -1}) {
            double n = track.toNextStop(track.wrap(s - 0.6 * d), d);
            if (n < 8) return track.wrap(s + (n - 0.6) * d);
        }
        return -1;
    }

    /** A place to stand at this point of the line. Ground is rarely as even as it was, and the line cuts corners. */
    private BlockPos spot(Vec3 at) {
        BlockPos p = BlockPos.containing(at.x, at.y + 0.2, at.z);
        for (int dy : new int[] {0, 1, -1, 2, -2}) if (c.canBeIn(p.above(dy))) return p.above(dy);
        return p;
    }

    private double walkCost() { return CoglingsConfig.WALK_COST.get() * (c.has(Upgrade.GEARS) ? CoglingsConfig.GEARS_COST.get() : 1); }

    // ------------------------------------------------------------------------------------------------ at a stop

    /** Not again for a while, after there was no way back to the stop itself. */
    private int back;

    private CoglingStatus stop() {
        boolean atStop = track.stopAt(s) >= 0;
        if (back > 0) back--;
        else if (atStop && c.position().distanceToSqr(track.at(s)) > 2.5 * 2.5) switch (c.travel().near(spot(track.at(s)), 1.5)) { // back from a dock, or pushed aside
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> back = BACK; // what is in reach from here is done from here
            case ARRIVED -> { }
        }
        boolean busy = false;
        if (tired && c.tension() >= 0.05 * c.maxTension()) idle = 0; // on with the cargo
        tired = c.tension() < 0.05 * c.maxTension(); // tossing things is work, too, and the last of its spring is for the way to a dock
        if (freight.pauses()) busy = true;
        else if (!tired && atStop && (idle < 20 || here % 20 == 0)) busy = kegs.pour(!freight.loading) || freight.move(c, null) || kegs.pour(!freight.loading); // then once a second will do
        int turn = track.turn(s, dir);
        double next = track.toNextStop(s, turn);
        hold = reason(busy, null, false, next / usual, walkCost());
        if (hold == null) {
            dir = turn;
            left = next;
            under = left > 0.01;
            if (under) {
                int from = track.stopAt(s);
                tour.leave(track.stopAt(track.stop(track.wrap(s + left * dir))) + 1, track.stopCount(), dir > 0 && from == 0 || dir < 0 && from == track.stopCount() - 1);
            }
            go();
            freight.loading = false;
            fresh();
            return under ? CoglingStatus.WALKING : CoglingStatus.NOTHING;
        }
        if (here % 20 == 1) tellStop(hold);
        return switch (hold) {
            case BUSY -> CoglingStatus.WORKING;
            case SIGNAL -> CoglingStatus.WATCHING;
            default -> CoglingStatus.RESTING;
        };
    }

    // ------------------------------------------------------------------------------------------------ on its way

    /** The place on the line it walks to just now, and how far from the stop that is. */
    @Nullable private BlockPos goal;
    private double to;
    private int tries, fails, aground, going;
    private double was, best, stuckAt;

    private void fresh() {
        goal = null;
        tries = aground = going = back = 0;
        was = best = left;
    }

    private CoglingStatus walk() {
        double next = track.nearest(c.position(), s, Math.min(left, 6), dir), on = (next - s) * dir;
        if (on < -1e-6 && track.isRound()) on += track.length();
        s = next;
        left -= Math.max(0, on);
        if (c.tickCount % 20 == 0) {
            if (fails > 0 && stuckAt - left > 32) fails = 0;
            tellWay(left);
        }
        if (aground > 0) {
            if (--aground == 0) fresh();
            return CoglingStatus.STUCK;
        }
        if (tour.waits()) {
            c.travel().stop();
            going = 0;
            was = left;
            c.setAt(tour.goggles());
            return CoglingStatus.WATCHING;
        }
        if (goal == null || to > 0 && left - to < NEAR) aim(Math.max(0, left - HOP));
        if (!ticking(goal)) { // the world ends here for now: it goes on when it doesn't
            c.travel().stop();
            going = 0;
            was = left;
            c.setAt(Component.translatable("create_coglings.goggles.world_ends"));
            return CoglingStatus.STANDBY;
        }
        switch (c.travel().near(goal, to == 0 ? 1.5 : 1)) {
            case ARRIVED -> {
                if (to == 0) return arrive();
                goal = null; // the line may be a little off the way it found
            }
            case FAILED -> { return failed(); }
            case MOVING -> { }
        }
        if (++going >= CHECK) { // it should be getting on
            going = 0;
            if (best - left > 8) {
                best = left;
                tries = 0;
            }
            if (was - left < 0.5) return failed();
            usual = Math.clamp(usual + 0.2 * ((was - left) / CHECK - usual), 0.03, 0.6);
            was = left;
        }
        return CoglingStatus.WALKING;
    }

    /** @param rest how far from the stop the next place to walk to is */
    private void aim(double rest) {
        to = rest < NEAR ? 0 : rest; // no last hop of two steps
        goal = spot(track.at(s + (left - to) * dir));
    }

    /** No way to the next place on the line. There may be one to a place further on; if not, it waits, and longer each time. */
    private CoglingStatus failed() {
        going = 0;
        was = left;
        if (++tries <= 3 && to > 0) {
            aim(to - 4);
            return CoglingStatus.WALKING;
        }
        goal = null;
        c.travel().stop();
        aground = patience(fails);
        stuckAt = left;
        c.setAt(Component.translatable("create_coglings.goggles.way_blocked"));
        if (fails++ == 0) tell(Component.translatable("create_coglings.route.stuck", c.getDisplayName(), place(c.position())));
        return CoglingStatus.STUCK;
    }

    private CoglingStatus arrive() {
        s = track.wrap(s + left * dir);
        left = 0;
        under = false;
        here = idle = 0;
        ready = told = false;
        fails = 0;
        hold = null;
        freight.reset();
        fresh();
        c.travel().stop();
        int at = track.stopAt(s);
        tour.arrive(at + 1, track.stopCount(), dir > 0 && at == track.stopCount() - 1 || dir < 0 && at == 0);
        c.award("route");
        c.service().add(Job.ROUTE, 1);
        return CoglingStatus.RESTING;
    }
}
