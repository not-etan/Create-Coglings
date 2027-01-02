package net.coglings.route;

import java.util.ArrayList;
import java.util.List;
import net.coglings.card.Route;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A route as a line: every place on it is a number of blocks from its beginning. On a round trip that number starts over at the end; any other way is taken there and back. */
public final class Track {
    private final List<Vec3> at;
    private final double[] far;
    private final double[] stops;
    private final boolean round;

    public Track(Route r) { this(r, false); }

    /** @param flat for a ship that can neither rise nor sink: all at one height */
    public Track(Route r, boolean flat) {
        double level = r.path().get(0).getY();
        at = r.path().stream().map(Vec3::atBottomCenterOf).map(p -> flat ? new Vec3(p.x, level, p.z) : p).toList();
        round = r.round();
        far = new double[at.size()];
        for (int i = 1; i < far.length; i++) far[i] = far[i - 1] + at.get(i).distanceTo(at.get(i - 1));
        List<Double> s = new ArrayList<>();
        s.add(0.0);
        for (int i : r.stops()) if (i > 0 && (i < r.last() || !round)) s.add(far[i]);
        if (!round) s.add(length());
        stops = s.stream().mapToDouble(d -> d).distinct().sorted().toArray();
    }

    private Track(List<Vec3> at, double[] far, double[] stops, boolean round) {
        this.at = at;
        this.far = far;
        this.stops = stops;
        this.round = round;
    }

    /**
     * The same way, but for one stop that lies somewhere else this time: the line swings over to it and back again. Every place keeps its number, so whoever is on the way just goes on.
     * @param flat how far before and after the stop the line runs past it as it used to, @param swing and over how many blocks it gets there
     */
    public Track shifted(double stop, Vec3 by, double flat, double swing) {
        java.util.TreeSet<Double> knots = new java.util.TreeSet<>();
        for (double f : far) knots.add(f);
        for (double d = 0; d <= 6; d++) for (int side : new int[] {-1, 1}) {
            double s = stop + side * (flat + swing * d / 6);
            if (round || s > 0 && s < length()) knots.add(wrap(s));
        }
        double[] f = knots.stream().mapToDouble(d -> d).toArray();
        List<Vec3> l = new ArrayList<>();
        for (int i = 0; i < f.length; i++) {
            double d = Math.abs(f[i] - stop);
            if (round) d = Math.min(d, length() - d);
            double w = Math.clamp(1 - (d - flat) / swing, 0, 1);
            l.add((i == f.length - 1 ? at.get(at.size() - 1) : at(f[i])).add(by.scale(w * w * (3 - 2 * w))));
        }
        return new Track(l, f, stops, round);
    }

    public double length() { return far[far.length - 1]; }
    public boolean isRound() { return round; }
    public int stopCount() { return stops.length; }
    public double[] stops() { return stops; }

    /** Exactly where the stop is that lies here, or the place itself when there is none. */
    public double stop(double s) {
        int i = stopAt(wrap(s));
        return i < 0 ? wrap(s) : stops[i];
    }

    /** Which stop this is, counted from 0, or -1. */
    public int stopAt(double s) {
        for (int i = 0; i < stops.length; i++) if (Math.abs(stops[i] - s) < 0.5) return i;
        return round && Math.abs(length() - s) < 0.5 ? 0 : -1;
    }

    /** On a round trip any number is a place; otherwise the line ends at its ends. */
    public double wrap(double s) { return round ? Mth.positiveModulo(s, length()) : Math.clamp(s, 0, length()); }

    private int leg(double s) {
        int lo = 1, hi = far.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (far[mid] < s) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    public Vec3 at(double s) {
        s = wrap(s);
        int i = leg(s);
        double len = far[i] - far[i - 1];
        return len < 1e-6 ? at.get(i) : at.get(i - 1).lerp(at.get(i), (s - far[i - 1]) / len);
    }

    /** Which way the line goes there, as a yaw, for someone who follows it in this direction (1 or -1). */
    public float yaw(double s, int dir) {
        Vec3 d = at(s + 2 * dir).subtract(at(s - 2 * dir));
        return d.horizontalDistanceSqr() < 1e-6 ? 0 : (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
    }

    /** How far it is to the next stop from here. Standing at one, that is the one after it. */
    public double toNextStop(double s, int dir) {
        double best = Double.MAX_VALUE;
        for (double stop : stops) {
            double d = (stop - s) * dir;
            if (round) d = Mth.positiveModulo(d, length());
            if (d > 0.5 && d < best) best = d;
        }
        return best == Double.MAX_VALUE ? round ? length() : 0 : best;
    }

    /** At the end of a way that is no round trip it goes back. */
    public int turn(double s, int dir) { return round ? dir : s >= length() - 0.5 ? -1 : s <= 0.5 ? 1 : dir; }

    /** The place on the line that is nearest to a point, among those up to this far ahead. Height counts for little: ground is rarely as even as it was. */
    public double nearest(Vec3 p, double from, double ahead, int dir) {
        double best = Double.MAX_VALUE, s = from;
        ahead = Math.min(ahead, round ? length() / 2 : dir > 0 ? length() - from : from);
        double left = ahead, pos = from;
        for (int n = 0; left > 0 && n < far.length + 1; n++) {
            double w = wrap(pos);
            int i = leg(dir > 0 ? w + 1e-6 : w);
            if (round && w >= length() - 1e-6) { w = 0; i = 1; }
            double end = dir > 0 ? far[i] : far[i - 1], len = Math.min(left, Math.abs(end - w));
            if (len < 1e-6) {
                pos += 1e-3 * dir;
                left -= 1e-3;
                continue;
            }
            double q = onLeg(p, w, w + len * dir);
            double d = off(p, at(q));
            if (d < best) { best = d; s = q; }
            pos = w + len * dir;
            left -= len;
        }
        return best == Double.MAX_VALUE ? from : wrap(s);
    }

    public double nearest(Vec3 p) {
        double best = Double.MAX_VALUE, s = 0;
        for (int i = 1; i < far.length; i++) {
            double q = onLeg(p, far[i - 1], far[i]), d = off(p, at(Math.min(q, length() - 1e-6)));
            if (d < best) { best = d; s = q; }
        }
        return wrap(s);
    }

    private static final double UP = 0.1;

    /** Measured in the same way as the distance, so straight up it is the height alone that counts. */
    private double onLeg(Vec3 p, double a, double b) {
        Vec3 from = at(round && a >= length() ? length() - 1e-9 : a), to = at(round && b >= length() ? length() - 1e-9 : b), d = to.subtract(from);
        double l = d.x * d.x + d.z * d.z + UP * d.y * d.y;
        return l < 1e-9 ? a : a + (b - a) * Math.clamp(((p.x - from.x) * d.x + (p.z - from.z) * d.z + UP * (p.y - from.y) * d.y) / l, 0, 1);
    }

    /** Squared. */
    private static double off(Vec3 p, Vec3 q) { return Mth.square(p.x - q.x) + Mth.square(p.z - q.z) + UP * Mth.square(p.y - q.y); }

    /** How far it is to where the way leads almost straight up or down, or -1 if it doesn't within this distance. */
    public double toSteep(double s, int dir, double within) {
        for (double done = 0; done <= within; ) {
            double w = wrap(s + done * dir);
            if (!round && (dir > 0 ? w >= length() - 1e-6 : w <= 1e-6)) return -1;
            int i = dir > 0 ? leg(Math.min(w + 1e-6, length())) : round && w < 1e-6 ? far.length - 1 : leg(w);
            Vec3 d = at.get(i).subtract(at.get(i - 1));
            double end = dir > 0 ? far[i] - w : (round && w < 1e-6 ? length() : w) - far[i - 1];
            if (Math.abs(d.y) > 2 * d.horizontalDistance() && Math.abs(d.y) * end / (far[i] - far[i - 1]) > 5.5) return done; // only what is left of it
            done += Math.max(end, 1e-3);
        }
        return -1;
    }

    public double offLine(Vec3 p, double s) { return Math.sqrt(off(p, at(s))); }

    /** How far it is to the end of the straight piece of line that begins, or goes on, here. */
    public double restOfLeg(double s, int dir) {
        double w = wrap(s);
        if (dir > 0) return far[leg(Math.min(w + 1e-6, length()))] - w;
        return round && w < 1e-6 ? length() - far[far.length - 2] : w - far[leg(w) - 1];
    }

    // ------------------------------------------------------------------------------------------------ writing one

    /** What is needed of a recorded way: places that are off the straight line between their neighbours by more than a little, and the stops. Height can count for more than the rest. */
    public static Route simplify(List<Vec3> way, List<Integer> stops, double off, double height, boolean round) {
        List<Integer> kept;
        do {
            boolean[] keep = new boolean[way.size()];
            keep[0] = keep[way.size() - 1] = true;
            for (int i : stops) keep[i] = true;
            int from = 0;
            for (int i = 1; i < way.size(); i++) if (keep[i]) {
                thin(way, from, i, off, height, keep);
                from = i;
            }
            kept = new ArrayList<>();
            for (int i = 0; i < keep.length; i++) if (keep[i]) kept.add(i);
            off *= 1.4;
        } while (kept.size() > Route.MAX_POINTS - (round ? 1 : 0)); // a round trip needs one more to come back to
        List<BlockPos> path = new ArrayList<>();
        List<Integer> marks = new ArrayList<>();
        for (int i : kept) {
            BlockPos p = BlockPos.containing(way.get(i));
            if (path.isEmpty() || !path.get(path.size() - 1).equals(p)) path.add(p);
            if (stops.contains(i) && path.size() > 1 && marks.size() < Route.MAX_STOPS) marks.add(path.size() - 1);
        }
        if (round && path.size() > 2 && !path.get(0).equals(path.get(path.size() - 1))) path.add(path.get(0));
        marks.remove(Integer.valueOf(path.size() - 1)); // both ends are stops anyway
        return new Route(path, marks, round);
    }

    private static void thin(List<Vec3> way, int a, int b, double off, double height, boolean[] keep) {
        java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
        todo.push(new int[] {a, b});
        while (!todo.isEmpty()) {
            int[] r = todo.pop();
            Vec3 from = way.get(r[0]), d = way.get(r[1]).subtract(from).multiply(1, height, 1);
            double most = 0, l = d.lengthSqr();
            int at = -1;
            for (int i = r[0] + 1; i < r[1]; i++) {
                Vec3 p = way.get(i).subtract(from).multiply(1, height, 1);
                double t = l < 1e-9 ? 0 : Math.clamp(p.dot(d) / l, 0, 1), o = p.subtract(d.scale(t)).length();
                if (o > most) { most = o; at = i; }
            }
            if (at < 0 || most <= off) continue;
            keep[at] = true;
            todo.push(new int[] {r[0], at});
            todo.push(new int[] {at, r[1]});
        }
    }
}
