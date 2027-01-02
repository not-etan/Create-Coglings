package net.coglings.route;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Takes a ship along a track with nothing but three switches: ahead or stop, left or straight or right, up or level or down. No two ships answer alike, and most go on turning and
 * gliding long after the helm was let go, so it measures how much and lets go in time. It looks at the ship a few times a second and does a little arithmetic, no more.
 */
public final class Helm {
    private static final double ON = 12, OFF = 4, HIGH = 3, LEVEL = 1;
    /** What the ship should be doing now. */
    public boolean ahead;
    public int turn, climb;
    /** Where on the track it is, and which way it goes. */
    public double s;
    public int dir = 1;

    /** How long it goes on turning, and gliding, in seconds; how fast it turns, in degrees a second; how fast it has ever been, in blocks a second; how long it goes on rising. */
    private double coastTurn = 1, glide = 6, rate = 12, top = 4, coastClimb = 1.5;
    private Vec3 was;
    private double wasYaw, wasRate, wasSpeed, wasRise, sinceTurn, sinceGo, sinceClimb;
    /** What it saw at the last look. */
    public double speed, spin, off, left;
    private boolean closing;
    private double bestLeft, stuckFor;
    /** 0 to 3: how often it has tried to get free. */
    public int stuck;
    private double backing;
    private boolean arrived;
    /** Whether this ship knows how to. */
    public boolean rises, sinks;
    /** Turns only by the water that runs past its rudder: so many degrees for each block it goes, however fast. Slowing down for a turn would gain it nothing. */
    public boolean rudder;
    private double bend = 2;
    /** Out: "ahead" means backwards now. A ship with a rudder can't turn where it lies, so it backs off from whatever its bow ran into, with the helm the other way, as often as the turn takes. */
    public boolean astern;
    private double back, still;
    private int legs;
    /** Stays where it is until its height is right; and it has tried that for long enough. */
    private boolean waiting, asHighAsItGets;
    private double lagFor, upTo;

    /** Towards what the ship lay at, a quay say, and no more than a direction; null if it lay free. Going back the way it came it turns away from that, or its bow would run into it. */
    @Nullable private Vec3 quay;
    private boolean leaves;
    /** 0: turns as it likes; 1 or -1: must go on that way round. */
    private int round;
    /** Turns where it lies, without going ahead, as there is no room for a circle. And for how long it hasn't come round any further. */
    private boolean onTheSpot;
    private double held;

    /** From a stop to the next one. */
    public void depart(Track t, @Nullable Vec3 quay) {
        this.quay = quay;
        leaves = true;
        round = 0;
        onTheSpot = false;
        goal = -1;
        resume(t);
    }

    /** Begins, or goes on, towards the stop it was going to. */
    public void resume(Track t) {
        if (goal < 0) {
            dir = t.turn(s, dir);
            ends = t.toNextStop(s, dir);
            goal = t.wrap(s + dir * ends);
        }
        arrived = closing = waiting = asHighAsItGets = false;
        stuck = legs = 0;
        stuckFor = backing = lagFor = back = still = 0;
        bestLeft = Double.MAX_VALUE;
        approaches = 0;
        left = ends;
    }

    /** From how far off the next stop, at the speed it has, it begins to make for it. */
    public double near = 48;

    /** Straight on past the stop it was going to, to the one after it. */
    public void passes(Track t) {
        double more = t.toNextStop(goal, dir);
        goal = t.wrap(goal + dir * more);
        ends += more;
        left = ends;
        closing = false;
        approaches = 0;
        bestLeft = Double.MAX_VALUE;
        stuckFor = 0;
    }

    /** The next stop, how far it is to there along the track, and how often it has come close. */
    private double goal = -1, ends;
    private int approaches;

    public boolean hasArrived() { return arrived; }
    /** It can't get on. */
    public boolean isAground() { return stuck > 3; }
    public double goal() { return goal; }

    /** The switches have only now got to where they should be: from here on it can be seen what they do. */
    public void answered(boolean turning, boolean going, boolean climbing) {
        if (turning) sinceTurn = 0;
        if (going) sinceGo = 0;
        if (climbing) sinceClimb = 0;
    }

    /** After a pause the ship is somewhere else, or was held by someone: what was seen before tells nothing. */
    public void lost() {
        was = null;
        astern = false;
        back = still = 0;
    }

    /** All in blocks, seconds and degrees. The yaw is where the bow points. */
    public void look(Track t, Vec3 at, double yaw, double length, double dt) {
        if (was == null) {
            was = at;
            wasYaw = yaw;
            wasRate = wasSpeed = wasRise = 0;
            return;
        }
        Vec3 v = at.subtract(was).scale(1 / dt);
        double r = Mth.wrapDegrees(yaw - wasYaw) / dt, gs = v.horizontalDistance();
        learn(r, gs, v.y, dt);
        was = at;
        wasYaw = yaw;
        wasRate = r;
        wasSpeed = gs;
        wasRise = v.y;
        speed = gs;
        spin = r;
        if (rudder) rate = Math.clamp(bend * Math.max(gs, top / 2), 0.5, 180);
        if (arrived) return;

        double pass = Math.min(48, Math.max(6, Math.max(length / 2, Math.max(1.5 * gs, 0.5 * gs / Math.max(0.05, Math.toRadians(rate))))));
        double next = t.nearest(at, s, Math.min(ends, pass + 2 * gs * dt + 4), dir);
        double on = (next - s) * dir;
        ends = Math.max(0, ends - (on < -1e-6 && t.isRound() ? on + t.length() : on));
        s = next;
        off = t.offLine(at, s);
        Vec3 stop = t.at(goal);
        double dist = Math.hypot(stop.x - at.x, stop.z - at.z);
        left = ends > pass ? ends : dist;

        // where to, and how far off that the bow is
        double ahead = Math.max(8, Math.max(length, gs * (coastTurn + 1.5)));
        Vec3 aim = t.at(ends <= ahead ? goal : s + ahead * dir);
        double ux = aim.x - at.x, uz = aim.z - at.z, ul = Math.max(0.01, Math.hypot(ux, uz));
        ux /= ul;
        uz /= ul;
        double slip = -v.x * uz + v.z * ux, k = Math.max(gs, 4);
        double wx = ux * k + uz * slip * 0.8, wz = uz * k - ux * slip * 0.8;
        double error = Mth.wrapDegrees(Math.toDegrees(Math.atan2(wz, wx)) - 90 - yaw), soon = Mth.wrapDegrees(error - Math.clamp(r * coastTurn, -90, 90));
        if (leaves) {
            leaves = false;
            if (quay != null && Math.abs(error) > 110) {
                double side = -quay.x * Math.cos(Math.toRadians(yaw)) - quay.z * Math.sin(Math.toRadians(yaw)); // more than 0: to the right
                round = Math.abs(side) > 0.2 ? side > 0 ? -1 : 1 : error > 0 ? 1 : -1;
                onTheSpot = !rudder;
                held = 0;
            }
        }
        if (round != 0 && (Math.abs(error) < 90 || stuck > 0)) round = 0;
        if (onTheSpot && (Math.abs(error) < 45 || (held = Math.abs(r) < 2 ? held + dt : 0) > 6)) onTheSpot = false;
        int now = turn;
        if (round != 0) now = round;
        else if (now == 0) { if (Math.abs(soon) > ON) now = soon > 0 ? 1 : -1; }
        else if (soon * now < OFF) now = 0;
        // a stop within its turning circle: it would go round it for good, so it first gets away from it
        if (rudder && now != 0 && ends <= ahead && dist > length / 3 && dist < 2 * Math.toDegrees(1 / bend) * Math.sin(Math.toRadians(Math.min(90, Math.abs(error))))) now = 0;

        // how fast
        double arrive = Math.max(4, length / 3);
        double cap = Math.max((Math.abs(error) > 45 ? 0.12 : 0.25) * top, 0.7 * Math.toRadians(rate) * ahead / (2 * Math.max(0.05, Math.sin(Math.toRadians(Math.min(90, Math.abs(error)))))));
        double towards = v.x * ux + v.z * uz, needs = glide * Math.max(0, towards);
        if (rudder) cap = Double.MAX_VALUE;
        near = (1.3 * glide + 1) * gs + arrive + 4;
        boolean go = this.ahead;
        if (gs > cap * 1.1) go = false;
        else if (gs < cap * 0.8) go = true;
        if (ends <= ahead + pass) {
            if (dist < arrive || dist - arrive / 2 < needs) go = false;
            else if (dist - arrive / 2 < 1.3 * needs && !this.ahead) go = false;
            if (dist < 3 * arrive && towards < 0) closing = true;
            if (closing) { // past it, or as near as it gets: come to rest and see
                go = false;
                now = 0;
                if (gs < 0.7) {
                    if (dist <= (approaches++ < 3 ? 1.2 : 3) * arrive) arrived = true;
                    closing = false;
                }
            }
            if (gs < 0.7 && dist < arrive) arrived = true;
        }
        double needsHeight = height(t, at, stop, Math.max(6, arrive), needs, v.y, dt);
        if (waiting) {
            go = false;
            if (gs < 2) now = 0;
            backing = 0;
        } else if (needsHeight >= 0 && needsHeight < 1.2 * needs) go = false; // slows down for a place where it goes straight up
        if (arrived && waiting) arrived = false;

        if (onTheSpot) go = false;

        // held up by something?
        if (go || backing > 0) {
            if (left < bestLeft - 2) {
                bestLeft = left;
                stuckFor = 0;
            } else stuckFor += dt;
            if (stuckFor > Math.max(15, 3 * coastTurn + 180 / Math.max(3, rate))) {
                stuck++;
                stuckFor = 0;
                bestLeft = Double.MAX_VALUE;
                backing = 8;
            }
            if (backing > 0) { // lets go for a moment, then pulls away to the other side; or comes round first, if its bow is up against something
                backing -= dt;
                boolean comesRound = !rudder && stuck % 2 == 1 && Math.abs(error) > 60;
                go = backing < 4 && !comesRound;
                now = comesRound ? error > 0 ? 1 : -1 : backing < 4 ? soon > 0 ? -1 : 1 : 0;
            }
        }
        boolean aft = astern;
        astern = false;
        if (rudder && !arrived) {
            if (back > 0) back = (back -= dt) < 5 && (Math.abs(error) < 30 || gs < 0.3) ? 0 : back; // round far enough, or up against something behind it
            else if (!go || gs >= 0.4 || sinceGo < 2) still = 0;
            else if ((still += dt) > 2) {
                back = 9;
                still = 0;
                if (++legs > 12) stuck = 4;
            }
            if (back > 0) {
                go = astern = true;
                now = round != 0 ? -round : error > 0 ? -1 : 1;
                stuckFor = 0;
            }
        }
        if (arrived) {
            go = false;
            now = 0;
            s = goal;
        }
        double up = t.at(s + Math.min(ends, waiting ? upTo : ahead / 2) * dir).y - (at.y + v.y * coastClimb);
        int c = climb;
        if (c == 0) { if (Math.abs(up) > HIGH) c = up > 0 ? 1 : -1; }
        else if (up * c < LEVEL) c = 0;
        if (now != turn) sinceTurn = -1e6;
        if (go != this.ahead || aft != astern) sinceGo = -1e6;
        if (c != climb) sinceClimb = -1e6;
        turn = now;
        this.ahead = go;
        climb = c;
    }

    /**
     * Ships climb slowly, and some ways lead straight up: whoever is too low, or too high, waits until that has changed, or it would fly into what the way leads over.
     * @return how far it is to a place where the way is steep, or -1
     */
    private double height(Track t, Vec3 at, Vec3 stop, double near, double needs, double rise, double dt) {
        if (asHighAsItGets || !rises && !sinks) {
            waiting = false;
            return -1;
        }
        double from = t.toSteep(s, dir, Math.min(ends, needs + 16));
        boolean steep = from >= 0 && from <= near;
        double lag = t.at(s).y - at.y;
        upTo = arrived ? ends : steep ? Math.min(ends, from + t.restOfLeg(s + from * dir, dir)) : 0;
        double most = arrived ? stop.y - at.y : steep ? t.at(s + upTo * dir).y - at.y : lag;
        waiting = (most > 0 ? rises : sinks) && (arrived ? Math.abs(most) > HIGH + 0.5 : steep || Math.abs(lag) > (waiting ? 3 : 7));
        if (!waiting || rise * Math.signum(most) > 0.15) lagFor = 0;
        else if ((lagFor += dt) > 45) asHighAsItGets = true;
        return from;
    }

    /** Only what the ship does with its switches at rest tells how it answers. */
    private void learn(double r, double gs, double rise, double dt) {
        sinceTurn += dt;
        sinceGo += dt;
        sinceClimb += dt;
        if (turn == 0 && sinceTurn > 1.5 * dt && Math.abs(wasRate) > 3) { // in the first moment the helm still has its say
            double d = (Math.abs(wasRate) - Math.abs(r)) / dt;
            if (d > 0.2) coastTurn = 0.8 * coastTurn + 0.2 * Math.clamp(Math.abs(wasRate) / d, 0.2, 8);
        }
        if (turn != 0 && sinceTurn > 0) {
            rate = Math.max(rate * 0.98, Math.abs(r));
            if (sinceTurn > 2 * coastTurn) rate = 0.9 * rate + 0.1 * Math.abs(r);
            rate = Math.clamp(rate, 0.5, 180);
            if (sinceTurn > coastTurn + 1 && gs > 1 && !astern) bend = Math.clamp(0.9 * bend + 0.1 * Math.abs(r) / gs, 0.2, 20);
        }
        if (!ahead && sinceGo > 0.2 && wasSpeed > 1.5) {
            double d = (wasSpeed - gs) / dt;
            if (d > 0.02) glide = 0.9 * glide + 0.1 * Math.clamp(wasSpeed / d, 0.5, 15);
        }
        if (ahead && !astern && sinceGo > 0) top = Math.max(top * 0.999, gs);
        if (climb == 0 && sinceClimb > 0.2 && Math.abs(wasRise) > 0.5) {
            double d = (Math.abs(wasRise) - Math.abs(rise)) / dt;
            if (d > 0.02) coastClimb = 0.9 * coastClimb + 0.1 * Math.clamp(Math.abs(wasRise) / d, 0.2, 10);
        }
    }

    public void save(CompoundTag t) {
        t.putDouble("S", s);
        t.putInt("Dir", dir);
        if (goal >= 0) { // also when it is there, but was told to wait: it still has to make this stop
            t.putDouble("Goal", goal);
            t.putDouble("Ends", arrived ? 0 : ends);
        }
        if (rudder) t.putDouble("Bend", bend);
        double[] d = {coastTurn, glide, rate, top, coastClimb};
        for (int i = 0; i < d.length; i++) t.putDouble("Learned" + i, d[i]);
    }

    public void load(CompoundTag t) {
        s = t.getDouble("S");
        dir = t.getInt("Dir") < 0 ? -1 : 1;
        goal = t.contains("Goal") ? t.getDouble("Goal") : -1;
        ends = t.getDouble("Ends");
        if (t.contains("Bend")) bend = Math.clamp(t.getDouble("Bend"), 0.2, 20);
        if (!t.contains("Learned4")) return;
        coastTurn = Math.clamp(t.getDouble("Learned0"), 0.2, 8);
        glide = Math.clamp(t.getDouble("Learned1"), 0.5, 15);
        rate = Math.clamp(t.getDouble("Learned2"), 0.5, 180);
        top = Math.clamp(t.getDouble("Learned3"), 0.5, 200);
        coastClimb = Math.clamp(t.getDouble("Learned4"), 0.2, 10);
    }

    /** The fastest it has gone, in blocks a second. */
    public double top() { return top; }

    @Override public String toString() { return String.format(java.util.Locale.ROOT, "coastTurn %.1f glide %.1f rate %.0f top %.1f", coastTurn, glide, rate, top); }
}
