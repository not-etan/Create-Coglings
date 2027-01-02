package net.coglings.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A throw with a high arc, over whatever stands in between. Worked out the same way on both sides, so that the item is seen to fly where there is room for it. */
public final class Lob {
    private static final double[] HIGH = {2.5, 5, 8, 12};
    private static final int PARTS = 12;

    private Lob() {}

    /** How high over the straight line it has to go, or 0 when there is no such way. */
    public static double high(Level level, Entity who, Vec3 from, BlockPos to) {
        Vec3 end = Vec3.atCenterOf(to);
        for (double h : HIGH) if (isFree(level, who, from, end, to, h)) return h;
        return 0;
    }

    private static boolean isFree(Level level, Entity who, Vec3 from, Vec3 end, BlockPos to, double high) {
        Vec3 was = from;
        for (int i = 1; i <= PARTS; i++) {
            Vec3 at = place(from, end, i / (double) PARTS, high);
            BlockHitResult hit = level.clip(new ClipContext(was, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
            if (hit.getType() != HitResult.Type.MISS) return hit.getBlockPos().equals(to);
            was = at;
        }
        return true;
    }

    /** Where it is after this share of the way. */
    public static Vec3 place(Vec3 from, Vec3 to, double way, double high) { return from.lerp(to, way).add(0, 4 * high * way * (1 - way), 0); }
}
