package net.coglings.entity;

import java.util.UUID;
import net.coglings.ships.Ships;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Client-side only: how much room there is above a Cogling, so that its model can duck. Its hitbox fits under one block, the hats don't. */
public final class Headroom {
    private static final double FROM = 0.9, TO = 1.95, TALL = 2.3; // some that are put together from parts are taller
    private static final int AHEAD = 6; // ticks: long enough to be down before it gets there
    private static final int RARELY = 4;
    private float low, lowO;
    /** The height of the ceiling over its feet, in blocks; the last one there was, while it gets up again. */
    private float roof = 2;

    /** Where it stood when the ceiling was last looked at, and what was found. */
    private double x = Double.NaN, y, z, found, limit = TO;

    void tick(Cogling c) {
        lowO = low;
        limit = c.look().isMade() ? TALL : TO;
        // Most of a crew stands still most of the time. Then the ceiling only changes when someone builds, and a look every few ticks is soon enough for that.
        boolean still = c.getX() == x && c.getY() == y && c.getZ() == z && c.getX() == c.xo && c.getZ() == c.zo && !c.isPassenger();
        if (still && (c.tickCount + c.getId()) % RARELY != 0) {
            settle(found);
            return;
        }
        Vec3 at = c.position(), step = new Vec3(c.getX() - c.xo, 0, c.getZ() - c.zo).scale(AHEAD);
        if (step.lengthSqr() > 1) step = step.normalize();
        UUID ship = Ships.under(c);
        x = ship == null ? c.getX() : Double.NaN; // a ship moves under its feet: look every tick
        y = c.getY();
        z = c.getZ();
        if (ship != null) { // the blocks of a ship are somewhere else
            Vec3 there = Ships.aboard(c.level(), ship, at.add(step)), here = Ships.aboard(c.level(), ship, at);
            if (here != null && there != null) {
                at = here;
                step = new Vec3(there.x - here.x, 0, there.z - here.z);
            }
        }
        double r = c.getBbWidth() / 2 - 0.02;
        AABB feet = new AABB(at.x - r, at.y + 0.05, at.z - r, at.x + r, at.y + FROM, at.z + r);
        double over = ceiling(c, feet);
        if (step.lengthSqr() > 1e-4) for (double k = 0.5; k <= 1; k += 0.5) {
            AABB next = feet.move(step.scale(k));
            if (!c.level().noBlockCollision(null, next)) break; // a wall, not a passage
            over = Math.min(over, ceiling(c, next));
        }
        found = over;
        settle(over);
    }

    private void settle(double over) {
        boolean under = over < limit;
        if (under) roof = low < 0.01F || over < roof ? (float) over : Mth.lerp(0.3F, roof, (float) over);
        low = Mth.clamp(low + (under ? 0.25F : -0.2F), 0, 1);
    }

    private double ceiling(Cogling c, AABB feet) {
        double y = feet.minY - 0.05, lowest = limit;
        AABB above = new AABB(feet.minX, y + FROM, feet.minZ, feet.maxX, y + limit, feet.maxZ);
        for (VoxelShape s : c.level().getBlockCollisions(null, above)) for (AABB b : s.toAabbs())
            if (b.intersects(above)) lowest = Math.min(lowest, Math.max(FROM, b.min(Direction.Axis.Y) - y));
        return lowest;
    }

    /** From 0, upright, to 1, as low as it has to be. */
    public float low(float pt) {
        float t = Mth.lerp(pt, lowO, low);
        return t * t * (3 - 2 * t);
    }

    public float roof() { return roof; }
}
