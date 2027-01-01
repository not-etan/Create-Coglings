package net.coglings.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side only: a Cogling on a ladder, on scaffolding or on a pole is drawn facing what it climbs, with its hands and feet or its hooks on it.
 * Where it really is doesn't change. Which hand has its turn follows from the height alone, so a hand that holds on stays where it is while the body goes past it.
 */
public final class Rungs {
    /** How far in front of the middle of the block the rungs are, in blocks. Those of a ladder hang on the wall, the near side of a pole is behind the middle. */
    private static final double LADDER = 0.45, FRAME = 0.43, POLE = -0.125, SLIDES = -0.25;
    private float now, before, slide, slideO, rise, riseO, yaw;
    private double rolled, rolledO, plane = LADDER;
    private boolean pole;
    @Nullable private BlockPos column;

    void tick(Cogling c) {
        before = now;
        slideO = slide;
        riseO = rise;
        rolledO = rolled;
        BlockPos at = c.onGround() || c.isPassenger() || c.isAfloat() ? null : hold(c);
        if (at == null && now == 0) return;
        double up = c.getY() - c.yo;
        if (at != null) {
            if (now < 0.01F || !at.atY(0).equals(column)) face(c, at);
            rolled += up;
        }
        now = Mth.clamp(now + (at != null ? 0.2F : -0.2F), 0, 1);
        slide += ((pole && up < SLIDES ? 1 : 0) - slide) * 0.3F;
        rise += ((float) Mth.clamp(up / 0.1, -1, 1) - rise) * 0.3F;
    }

    /** What it holds on to: where its feet are, or just below them when it is nearly over the top. */
    @Nullable
    private static BlockPos hold(Cogling c) {
        BlockPos p = c.blockPosition();
        return Climb.is(c.level(), p) ? p : Climb.is(c.level(), p.below()) ? p.below() : null;
    }

    private void face(Cogling c, BlockPos at) {
        BlockState s = c.level().getBlockState(at);
        column = at.atY(0);
        pole = false;
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            yaw = s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite().toYRot();
            plane = LADDER;
            return;
        }
        yaw = Direction.fromYRot(c.yBodyRot).toYRot();
        pole = !Climb.isFloor(s);
        plane = pole ? POLE : FRAME;
    }

    /** From 0, on its feet or wheels, to 1, hanging on. */
    public float on(float pt) {
        float t = Mth.lerp(pt, before, now);
        return t * t * (3 - 2 * t);
    }

    /** How far it just holds tight and lets itself slide, from 0 to 1. */
    public float slide(float pt) { return Mth.lerp(pt, slideO, slide); }
    /** From -1, on the way down, to 1, on the way up. */
    public float rise(float pt) { return Mth.lerp(pt, riseO, rise); }
    /** All the way it has gone up so far, less all the way down, in blocks. */
    public double rolled(float pt) { return Mth.lerp(pt, rolledO, rolled); }
    public float yaw() { return yaw; }
    public boolean isPole() { return pole; }

    /** From where it is drawn to the rungs: how far to its left, and how far ahead, in blocks. */
    public double[] away(Vec3 feet) {
        if (column == null) return new double[] {0, plane};
        Vec3 ahead = Vec3.directionFromRotation(0, yaw), left = Vec3.directionFromRotation(0, yaw - 90), to = new Vec3(column.getX() + 0.5 - feet.x, 0, column.getZ() + 0.5 - feet.z);
        return new double[] {Mth.clamp(to.dot(left), -0.4, 0.4), plane + Mth.clamp(to.dot(ahead), -0.4, 0.4)};
    }
}
