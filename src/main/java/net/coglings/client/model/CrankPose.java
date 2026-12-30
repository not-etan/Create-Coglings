package net.coglings.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Keeps a Cogling's hands on the grip of the Hand Crank it is turning, wherever the grip is at that moment. */
public final class CrankPose {
    /** Create's handle: the grip sits 7 pixels off the axis; 4 pixels in front of the block's middle is where hands hold it. */
    private static final double RADIUS = 7 / 16D, OUT = 4 / 16D;
    /** Side-on: how much closer to the end of the handle, and to its bar, the hand is. */
    private static final double END = 2.3 / 16, IN = 2 / 16D;
    /** How far the arms can slide in and out, and half the space between the hands. */
    private static final float SHORT = 0.75F, LONG = 1.45F, OVERHEAD = 1.05F, APART = 2.2F;

    private CrankPose() {}

    /** From the shoulder to the middle of the fingers, in pixels. */
    static float armLength(ModelPart arm) {
        float[] end = {0};
        arm.visit(new PoseStack(), (pose, path, i, cube) -> end[0] = Math.max(end[0], cube.maxY));
        return end[0] - 1;
    }

    /** Where the grip is in the world. Create turns the handle around the positive axis, starting to the left of where the crank points. */
    public static Vec3 grip(BlockPos pos, Direction facing, float degrees) {
        Vec3 axis = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, facing.getAxis()).getNormal());
        Vec3 start = Vec3.atLowerCornerOf((facing.getAxis().isVertical() ? Direction.WEST : facing.getCounterClockWise()).getNormal());
        double a = Math.toRadians(degrees);
        return Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(OUT)).add(start.scale(Math.cos(a) * RADIUS)).add(axis.cross(start).scale(Math.sin(a) * RADIUS));
    }

    /** @param aside from 0 to 1: how much the hand moves to the end of the handle while that is on the left or right. At the top and bottom it stays at the knob, or it would go into the floor. */
    public static Vec3 grip(BlockPos pos, Direction facing, float degrees, float aside) {
        Vec3 knob = grip(pos, facing, degrees), out = Vec3.atLowerCornerOf(facing.getNormal()), arm = knob.subtract(Vec3.atCenterOf(pos)).subtract(out.scale(OUT));
        double level = Math.sqrt(arm.x * arm.x + arm.z * arm.z) / RADIUS;
        return knob.add(arm.scale(aside * level * END / RADIUS)).subtract(out.scale(aside * IN));
    }

    /** From the world to the model's pixels, undoing what the entity renderer does. */
    public static Vector3f toModel(Vec3 world, Vec3 feet, float bodyYaw, float scale) {
        Vector3f v = world.subtract(feet).toVector3f().rotateY((bodyYaw - 180) * Mth.DEG_TO_RAD);
        return new Vector3f(-v.x / scale, -v.y / scale + 1.501F, v.z / scale).mul(16);
    }

    /** Leans the body after the grip, then points both arms at it. The arms' length is from the shoulder to the middle of the fingers. */
    public static void apply(ModelPart body, ModelPart head, ModelPart right, ModelPart left, float armLength, Vector3f grip, float amount) {
        float reach = LONG * Math.max(1, 7 / armLength) + OVERHEAD * Mth.clamp((body.y + right.y - grip.y) / 8F - 1.1F, 0, 1); // a crank high on the wall: the arms slide out further
        float side = Mth.clamp((grip.x - body.x) / 8F, -1.3F, 1.3F), low = Mth.clamp((grip.y - body.y - right.y) / 8F, -1.3F, 1.3F);
        body.x += amount * side * 0.9F;
        body.y += amount * low * 0.7F;
        body.zRot += amount * side * 0.2F;
        body.xRot += amount * (0.16F + low * 0.14F + Mth.clamp((body.z - grip.z - 10) / 40F, 0, 0.25F)); // deeper after a grip that swings away
        head.zRot -= amount * side * 0.12F;
        head.xRot += amount * (low * 0.12F - 0.1F);
        head.yRot -= amount * side * 0.25F;
        Vector3f at = new Vector3f(grip).sub(body.x, body.y, body.z).rotate(new Quaternionf().rotationZYX(body.zRot, body.yRot, body.xRot).invert());
        reach(right, at, -APART, armLength, reach, amount);
        reach(left, at, APART, armLength, reach, amount);
    }

    /** Both hands on a handle that is ahead of it and to one side, while it rolls along: the near one at the end of the handle, the other one further out on the knob. @param side 1 when the crank is on its right @param lean from -1 to 1, how far ahead the grip is */
    static void beside(ModelPart body, ModelPart head, ModelPart right, ModelPart left, float armLength, Vector3f grip, int side, float skew, float twist, float lean, float amount) {
        body.yRot += amount * side * twist;
        body.xRot += amount * (0.06F + 0.07F * lean);
        head.yRot += amount * side * 0.2F; // an eye on its work
        head.xRot -= amount * 0.05F * lean;
        Vector3f knob = new Vector3f(side * Mth.cos(skew), 0, Mth.sin(skew)).mul(2.6F).add(grip);
        float longest = 1.2F * LONG * Math.max(1, 7.5F / armLength);
        reach(side > 0 ? right : left, inBody(body, grip), 0, armLength, longest, amount);
        reach(side > 0 ? left : right, inBody(body, knob), 0, armLength, longest, amount);
    }

    /** One hand on each side of a wheel, leaning into the turn. */
    static void hold(ModelPart body, ModelPart head, ModelPart right, ModelPart left, float armLength, Vector3f rightGrip, Vector3f leftGrip, float amount) {
        float tilt = Mth.clamp((rightGrip.y - leftGrip.y) / 10F, -1, 1), side = Mth.clamp(((rightGrip.x + leftGrip.x) / 2 - body.x) / 8F, -1, 1);
        body.x += amount * side * 0.8F;
        body.zRot += amount * (side * 0.15F - tilt * 0.12F);
        body.xRot += amount * 0.12F;
        head.zRot += amount * tilt * 0.08F;
        reach(right, inBody(body, rightGrip), 0, armLength, LONG * Math.max(1, 7 / armLength), amount);
        reach(left, inBody(body, leftGrip), 0, armLength, LONG * Math.max(1, 7 / armLength), amount);
    }

    static Vector3f inBody(ModelPart body, Vector3f at) {
        return new Vector3f(at).sub(body.x, body.y, body.z).rotate(new Quaternionf().rotationZYX(body.zRot, body.yRot, body.xRot).invert());
    }

    static void reach(ModelPart arm, Vector3f at, float beside, float length, float longest, float amount) {
        float x = at.x + beside - arm.x, y = at.y - arm.y, z = Math.min(at.z - arm.z, -0.5F), far = Mth.sqrt(x * x + y * y + z * z);
        arm.xRot = Mth.lerp(amount, arm.xRot, -(float) Math.acos(y / far));
        arm.yRot = Mth.lerp(amount, arm.yRot, (float) Mth.atan2(-x, -z));
        arm.zRot = Mth.lerp(amount, arm.zRot, 0);
        arm.yScale = Mth.lerp(amount, arm.yScale, Mth.clamp(far / length, SHORT, longest)); // a grip further away is followed with stretched arms until it comes round again
    }
}
