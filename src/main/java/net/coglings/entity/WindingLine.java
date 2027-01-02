package net.coglings.entity;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Look;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A party that is being wound: one behind the other, each with its hands on the key of the one in front. The player turns the key of the last one.
 * Where there is no room for a straight line it bends. Whoever finds no place in it is wound where it stands.
 */
final class WindingLine {
    private static final int LINGER = 14, GATHER = 50;
    private static final int[] BENDS = {0, 25, -25, 50, -50, 80, -80};
    private static final double[] STEPS = {0, 0.5, -0.5, 1, -1};
    private record Place(Cogling who, Vec3 fromFirst, float yaw, @Nullable Cogling ahead) {}
    private final Cogling first;
    private final List<Cogling> members;
    private final List<Place> places = new ArrayList<>();
    private final long begun;
    private long last;

    private WindingLine(List<Cogling> all) {
        members = List.copyOf(all);
        first = all.get(0);
        begun = last = first.level().getGameTime();
    }

    List<Cogling> members() { return members; }
    void turned() { last = first.level().getGameTime(); }
    boolean isOver() { return !first.isAlive() || first.level().getGameTime() > last + LINGER; }

    /** From the one whose key is turned away from the player. Whoever is nearest to the end of the line comes next. */
    static WindingLine of(List<Cogling> all, Player p) {
        WindingLine l = new WindingLine(all);
        List<Cogling> left = new ArrayList<>(all.stream().filter(o -> o != l.first && !o.isPaused()).toList());
        Vec3 start = l.first.position(), at = start, way = start.subtract(p.position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, p.getYRot()) : way.normalize();
        List<Vec3> taken = new ArrayList<>(List.of(start, p.position()));
        Cogling end = l.first;
        while (!left.isEmpty()) {
            Vec3 from = at;
            Cogling next = left.stream().min(java.util.Comparator.comparingDouble(o -> o.distanceToSqr(from))).get();
            left.remove(next);
            Vec3 to = place(next, from, way, hands(end) + key(next), taken);
            if (to == null) continue;
            way = to.subtract(from).multiply(1, 0, 1).normalize();
            l.places.add(new Place(end, at.subtract(start), yaw(way), next));
            taken.add(to);
            at = to;
            end = next;
        }
        l.places.add(new Place(end, at.subtract(start), yaw(way), null));
        return l;
    }

    private static float yaw(Vec3 way) { return (float) (Math.atan2(way.z, way.x) * 180 / Math.PI) - 90F; }

    /** From the middle of its body to where its hands meet a key in front of it. */
    private static double hands(Cogling c) { return c.look().frontal(); }

    /** From the middle of its body to the middle of its own key. */
    private static double key(Cogling c) { return 0.3 + c.look().tail() + (c.look().carriesOnTop() ? 0 : c.wearsCrate() ? 0.165 : c.wearsPack() ? 0.115 : 0); }

    @Nullable
    private static Vec3 place(Cogling c, Vec3 from, Vec3 way, double far, List<Vec3> taken) {
        for (double up : STEPS) for (int bend : BENDS) {
            Vec3 to = from.add(way.yRot((float) Math.toRadians(bend)).scale(far)).add(0, up, 0);
            if (taken.stream().anyMatch(t -> t != from && t.distanceToSqr(to) < 0.55 * 0.55)) continue;
            AABB box = c.getBoundingBox().move(to.subtract(c.position())).deflate(0.05, 0.02, 0.05);
            if (c.level().noCollision(c, box) && !c.level().noCollision(c, box.move(0, -0.3, 0))) return to;
        }
        return null;
    }

    /** Null for someone without a place: it goes on with what it does. */
    @Nullable
    CoglingStatus tick(Cogling c) {
        Place p = null;
        for (Place q : places) if (q.who == c) p = q;
        if (p == null) return null;
        Vec3 to = first.position().add(p.fromFirst), off = to.subtract(c.position());
        double far = off.horizontalDistance();
        if (c != first && far > 0.35) {
            if (first.level().getGameTime() > begun + GATHER) { // it can't get there
                c.setAhead(null);
                return CoglingStatus.WINDING_LINE;
            }
            c.setAhead(null);
            c.travel().stop();
            c.getNavigation().stop();
            c.getMoveControl().setWantedPosition(to.x, to.y, to.z, 1.3);
            return CoglingStatus.WALKING;
        }
        c.travel().stop();
        c.getNavigation().stop();
        if (c != first && far > 0.01) c.setPos(c.getX() + off.x * 0.3, c.getY(), c.getZ() + off.z * 0.3);
        c.faceYaw(p.yaw);
        c.setAhead(p.ahead != null && p.ahead.isAlive() && p.ahead.getAhead() != c && p.ahead.distanceToSqr(c) < 1.6 * 1.6 ? p.ahead : null);
        return CoglingStatus.WINDING_LINE;
    }
}
