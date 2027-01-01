package net.coglings.entity;

import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Client-side only: a Cogling on a ladder, on scaffolding or on a pole is drawn facing what it climbs, with its hands and feet or its hooks on it.
 * Where it really is doesn't change. Which hand has its turn follows from the height alone, so a hand that holds on stays where it is while the body goes past it.
 */
public final class Rungs {
    /** How far in front of the middle of the block the rungs are, in blocks. Those of a ladder hang on the wall, the near side of a pole is behind the middle. */
    private static final double LADDER = 0.45, FRAME = 0.43, POLE = -0.125, SLIDES = -0.25;
    /** As far as it may really be from the middle of the block and still be drawn on the rungs. */
    private static final double SLACK = 0.5;
    private float now, before, slide, slideO, rise, riseO;
    private double rolled, rolledO, plane = LADDER;
    private boolean pole;
    /** The block it holds on to, and which way it faces there. Aboard a ship both are in the ship's own coordinates. */
    @Nullable private BlockPos at;
    private Direction facing = Direction.SOUTH;
    /** Its height a tick ago, as seen from the ship it is on. */
    private double height;
    @Nullable private UUID ship;

    /** What a picture needs to know: how far it is from where it is drawn to the rungs, to its left and ahead, in blocks; how high it is; which way it faces, in degrees; and which way is up for it. */
    public record Grip(float left, float ahead, double height, float yaw, Quaternionf upright) {}

    void tick(Cogling c) {
        before = now;
        slideO = slide;
        riseO = rise;
        rolledO = rolled;
        boolean off = c.onGround() || c.isPassenger() || c.isAfloat();
        if (off && now == 0) return;
        UUID under = Ships.under(c);
        Vec3 here = under == null ? null : Ships.aboard(c.level(), under, c.position());
        if (here == null) here = c.position();
        BlockPos rung = off ? null : hold(c.level(), here);
        if (rung == null && now == 0) return;
        if (at != null && Ships.isShipSpace(c.level(), at) && Ships.of(c.level(), at) == null) now = before = 0; // that ship is gone, and nobody knows where its ladder would be
        if (rung != null) {
            boolean fresh = now == 0 || at == null || !Objects.equals(under, ship);
            if (fresh || rung.getX() != at.getX() || rung.getZ() != at.getZ()) face(c, rung);
            at = rung;
            double up = fresh ? 0 : here.y - height;
            rolled += up;
            slide += ((pole && up < SLIDES ? 1 : 0) - slide) * 0.3F;
            rise += ((float) Mth.clamp(up / 0.1, -1, 1) - rise) * 0.3F;
        }
        height = here.y;
        ship = under;
        now = Mth.clamp(now + (rung != null ? 0.2F : -0.2F), 0, 1);
    }

    /** What it holds on to: where its feet are, or just below them when it is nearly over the top. */
    @Nullable
    private static BlockPos hold(Level level, Vec3 feet) {
        BlockPos p = BlockPos.containing(feet);
        return Climb.is(level, p) ? p : Climb.is(level, p.below()) ? p.below() : null;
    }

    private void face(Cogling c, BlockPos rung) {
        BlockState s = c.level().getBlockState(rung);
        pole = false;
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            facing = s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
            plane = LADDER;
            return;
        }
        Vec3 ahead = Ships.turnedBack(c.level(), rung, Vec3.directionFromRotation(0, c.yBodyRot));
        facing = Direction.getNearest(ahead.x, 0, ahead.z);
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
    public boolean isPole() { return pole; }

    /** Measured from where its feet are drawn. A ship turns and leans, and its ladders with it, so everything is taken from where the ship itself is drawn. */
    @Nullable
    public Grip grip(Cogling c, Vec3 feet, float pt) {
        if (at == null) return null;
        Vec3 middle = Vec3.atBottomCenterOf(at), foot = Ships.drawn(c.level(), at, middle, pt);
        Vec3 up = Ships.drawn(c.level(), at, middle.add(0, 1, 0), pt).subtract(foot), ahead = Ships.drawn(c.level(), at, middle.add(facing.getStepX(), 0, facing.getStepZ()), pt).subtract(foot);
        Vec3 to = foot.subtract(feet), left = up.cross(ahead);
        Quaternionf upright = new Quaternionf().rotationTo(0, 1, 0, (float) up.x, (float) up.y, (float) up.z);
        Vector3f level = upright.invert(new Quaternionf()).transform(ahead.toVector3f());
        return new Grip((float) Mth.clamp(to.dot(left), -SLACK, SLACK), (float) (plane + Mth.clamp(to.dot(ahead), -SLACK, SLACK)), at.getY() - to.dot(up), (float) Mth.atan2(level.z, level.x) * Mth.RAD_TO_DEG - 90, upright);
    }
}
