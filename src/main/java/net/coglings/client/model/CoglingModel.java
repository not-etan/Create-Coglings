package net.coglings.client.model;

import net.coglings.machine.Dials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import com.simibubi.create.content.equipment.hats.EntityHats;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import net.coglings.Coglings;
import net.coglings.client.BoxLayer;
import net.coglings.client.CoglingRenderer;
import net.coglings.client.CrateLayer;
import net.coglings.client.Fit;
import net.coglings.client.HatLayer;
import net.coglings.client.PackLayer;
import net.coglings.Look;
import net.coglings.Upgrade;
import net.coglings.entity.CoglingStatus;
import net.coglings.Hat;
import net.coglings.entity.Cogling;
import net.coglings.entity.Handcar;
import net.coglings.entity.Idle;
import net.coglings.entity.Rungs;
import net.coglings.ships.Ships;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import javax.annotation.Nullable;

public class CoglingModel extends HierarchicalModel<Cogling> {
    /** A movement of one part that only some looks have. The angle is k times: distance walked, turns of the key, a step (shifted by phase), or a slow sway (phase = its speed). */
    record Motion(String part, Drive drive, char axis, float k, float phase) {}
    enum Drive { WALK, KEY, SWING, SWAY }
    private record Mover(ModelPart part, Motion how) {}


    private static final float TYRE = 0.25F;
    private final ModelPart root, body, head, cap, needle, key, fineKey, rightArm, leftArm;
    /** Missing in looks that don't walk on two feet. */
    @Nullable private final ModelPart collar, rightLeg, leftLeg;
    private final List<Mover> movers = new ArrayList<>();
    private final List<ModelPart> feet = new ArrayList<>();
    /** Only for looks without feet. The teeth make way for tyres. */
    private final List<ModelPart> wheels = new ArrayList<>(), teeth = new ArrayList<>(), tracks = new ArrayList<>();
    /** The bottles on the back of a Diver. */
    @Nullable private final ModelPart lung;
    private final boolean rolls;
    private final float handY, handZ, armLength, legLength;
    /** The middle of the right eye, from the head's own origin. */
    private final Vector3f eye;
    private final Vector3f hip, keyAt;
    private final float waist, keyEnd;
    private final Look look;
    /** How far the body can sink onto its feet, and the head into the body. */
    /** How much of the way of the grip it rolls, and how many pixels a wheel rolls in one unit of steps. */
    private static final double FOLLOW = 0.7, ARC = 4.71;
    /** Beside a crank: how far it stands askew, and how far its upper body turns to the crank on top of that, in degrees. */
    private final float skew, twist;
    private Vec3 shift = Vec3.ZERO;
    /** Where its feet are drawn, and how far it is turned there from upright: null on the ground, where nothing leans. */
    private Vec3 stands = Vec3.ZERO;
    @Nullable private Quaternionf turn;
    private float aside, rolled, lean;
    private final float crouch, tuck;
    /** How far it leans over and hangs its head: those with a low head far out in front would put it into the floor. */
    private final float droop, bow;
    /** How far the hips go down until it sits on the floor, legs ahead: what is left are its heels. */
    private final float seat;
    private boolean loaded, packed;
    /** How much of its height a hat has left: tall ones fold. */
    public float hatFold = 1;
    /** Far enough under a cardboard box that whatever it carries or wears is out of sight. */
    public boolean covered;
    private final float headTop, capTop;
    private static final float LONGEST = 1.45F;
    private final boolean flat;
    /** Its collar is of cloth and stays as it is when the head turns. */
    private final boolean banded;
    /** How far it reaches forward and back from its middle, without arms and key, and how much closer than its wheels it gets to a pole. */
    private final float front, behind, straddle;
    /** How much further out the key is while a pack is on its back. */
    private final float keyOut;
    /** Where the key is at rest, in pixels: up from the floor, and back from the middle. */
    private final float restY, restZ;

    public static ModelLayerLocation layer(Look look) {
        return new ModelLayerLocation(Coglings.id(look == Look.ORIGINAL ? "cogling" : "cogling_" + look.getSerializedName()), "main");
    }

    /** Null for the looks that have their shapes and sizes written down. */
    @Nullable public final Made made;

    public CoglingModel(Look look, ModelPart root) { this(look, root, null); }

    public CoglingModel(Made made) { this(made.look, made.root, made); }

    private CoglingModel(Look look, ModelPart root, @Nullable Made made) {
        this.made = made;
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        this.look = look;
        skew = look == Look.UNICOG ? 0 : 14;
        twist = switch (look) { case UNICOG -> 36; case TRUNDLER -> 20; default -> 13; };
        float hips = 24 - body.y; // of parts or whole, how far it can go down depends on what it stands on
        crouch = made != null ? root.hasChild("right_leg") ? Math.clamp(hips - 1.9F, 0, 3.2F) : Math.min(1, hips - 3) : switch (look) { case KETTLE -> 1.6F; case MANTEL -> 3.6F; case UNICOG -> 1; case SCUTTLER -> 3; case TRUNDLER -> 1; case DIVER -> 2.4F; case PADDLER, CRAWLER -> 0.8F; case COILER -> 0; default -> 3.2F; };
        tuck = look == Look.TRUNDLER ? 1.8F : look == Look.DIVER ? 1 : look.isLow() ? 0 : made != null ? 1.6F : look == Look.MANTEL || look == Look.KETTLE ? 1.2F : body.hasChild("collar") ? 2 : 3.8F; // further, and collar, cravat or gauge would be in its face
        cap = find("cap");
        collar = getAnyDescendantWithName("collar").or(() -> getAnyDescendantWithName("neckband")).orElse(null);
        banded = getAnyDescendantWithName("neckband").isPresent();
        needle = find("needle");
        key = body.getChild("key");
        fineKey = body.getChild("fine_key");
        keyAt = new Vector3f(key.x, key.y, key.z);
        keyEnd = bounds(key)[5];
        restY = 24 - body.y - key.y;
        restZ = body.z + key.z;
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        droop = switch (look) { case PADDLER, COILER, CRAWLER -> 0.2F; case SCUTTLER -> 0.4F; default -> 1; };
        bow = look == Look.PADDLER ? 0.5F : look == Look.SCUTTLER || look == Look.CRAWLER ? 0.75F : 1;
        armLength = CrankPose.armLength(rightArm);
        rightLeg = getAnyDescendantWithName("right_leg").orElse(null);
        leftLeg = getAnyDescendantWithName("left_leg").orElse(null);
        legLength = rightLeg == null ? 0 : 24 - rightLeg.y;
        seat = rightLeg == null ? 0 : Math.max(0, legLength - Math.max(2, bounds(rightLeg)[5] + 0.12F * bounds(rightLeg)[4]));
        float[] face = {0, 0, 0}; // top and front of the head's own boxes, not those of its cap
        head.visit(new PoseStack(), (pose, path, i, cube) -> {
            if (!path.isEmpty()) return;
            face[0] = Math.min(face[0], cube.minY);
            face[1] = Math.min(face[1], cube.minZ);
        });
        if (look == Look.SCUTTLER) headTop = capTop = HatLayer.top(look); // its head is in front, and its cap a gear that turns
        else {
            float[] high = {face[0]};
            cap.visit(new PoseStack(), (pose, path, i, cube) -> { if (path.isEmpty()) high[0] = Math.min(high[0], cap.y + cube.minY); });
            headTop = face[0];
            capTop = high[0];
        }
        eye = made != null ? new Vector3f(made.eye[0], made.eye[1], made.eye[2]) : look.ordinal() > Look.SCUTTLER.ordinal() ? Fit.eye(look) : new Vector3f(-2, face[0] * 0.5F, face[1]);
        for (String name : new String[] {"right_leg", "left_leg", "leg_fr", "leg_fl", "leg_br", "leg_bl"}) if (root.hasChild(name) && !root.getChild(name).hasChild(name + "_thigh")) feet.add(root.getChild(name));
        for (String name : new String[] {"wheel", "wheel_right", "wheel_left", "wheel_back", "wheel_r1", "wheel_r2", "wheel_r3", "wheel_r4", "wheel_l1", "wheel_l2", "wheel_l3", "wheel_l4", "wheel_bright", "wheel_bleft", "wheel_fright", "wheel_fleft"}) if (root.hasChild(name)) {
            ModelPart w = root.getChild(name);
            wheels.add(w);
            for (String t : new String[] {"_teeth", "_teeth2"}) if (w.hasChild(name + t)) teeth.add(w.getChild(name + t));
        }
        for (String name : new String[] {"track", "track_right", "track_left"}) if (root.hasChild(name)) tracks.add(root.getChild(name));
        lung = body.hasChild("lung") ? body.getChild("lung") : null;
        if (made != null) made.sizes = Fit.measure(made, armLength, wheels, tracks);
        keyOut = made != null ? made.sizes.behind() - 1.8F - key.z : switch (look) { case KETTLE -> 2.7F; case UNICOG -> 2.05F; case SCUTTLER, PADDLER, CRAWLER -> 0; case TRUNDLER -> 2.1F; case DIVER -> 1.95F; case COILER -> 1.85F; default -> 1.9F; };
        boolean turning = false;
        for (Motion m : made != null ? made.motions : CoglingGeometry.motions(look)) {
            movers.add(new Mover(find(m.part), m));
            turning |= m.drive == Drive.WALK;
        }
        rolls = turning;
        waist = switch (look) { case KETTLE -> -3.6F; case UNICOG -> -4.2F; case SCUTTLER -> -0.4F; default -> -2.5F; };
        float[] side = around(waist).stream().reduce((a, b) -> a[0] < b[0] ? a : b).orElse(bounds(body)); // the widest box there
        hip = switch (look) {
            case TRUNDLER -> new Vector3f(-4.2F, -5, 2.5F);
            case PADDLER -> new Vector3f(-3.7F, -7.2F, 1.5F);
            case COILER -> new Vector3f(-4.6F, -5.4F, 1);
            case CRAWLER -> new Vector3f(-4.3F, -5, 5.6F);
            default -> new Vector3f(side[0], waist + 1, (side[2] + side[5]) / 2);
        };
        flat = look.isLow();
        straddle = switch (look) { case CRAWLER, PADDLER -> -2; case TRUNDLER -> -1.5F; default -> 0; };
        float[] long_ = {0, 0};
        Vector3f v = new Vector3f();
        root.visit(new PoseStack(), (pose, path, i, cube) -> {
            if (path.contains("arm") || path.contains("key")) return;
            for (int k = 0; k < 8; k++) {
                float z = 16 * pose.pose().transformPosition((k & 1) == 0 ? cube.minX / 16 : cube.maxX / 16, (k & 2) == 0 ? cube.minY / 16 : cube.maxY / 16, (k & 4) == 0 ? cube.minZ / 16 : cube.maxZ / 16, v).z;
                long_[0] = Math.max(long_[0], -z);
                long_[1] = Math.max(long_[1], z);
            }
        });
        front = long_[0];
        behind = long_[1];
        boolean low = look == Look.SCUTTLER; // its claws are further down and forward
        handY = made != null ? made.sizes.handY() : switch (look) { case TRUNDLER -> -4.6F; case DIVER -> -1.5F; case PADDLER -> -9.4F; case COILER -> -2.6F; case CRAWLER -> -2.9F; default -> low ? -0.6F : -3.4F; };
        handZ = made != null ? made.sizes.handZ() : switch (look) { case TRUNDLER -> -7.9F; case DIVER -> -6.8F; case PADDLER -> -9.6F; case COILER -> -12.3F; case CRAWLER -> -13; default -> low ? -10F : -7.2F; };
    }

    // ------------------------------------------------------------------------------------------------ climbing

    /** A hand moves this far up and down from its middle height: a quarter of a block, so that it is a whole number of rungs from one grip to the next. */
    public static final float REACH = 4 / CoglingRenderer.SCALE;
    /** How far those that go up nose first stay off the rungs: as far as their hooks reach down from under them. Around a pole they sit closer. */
    private static final float STAND = 2.8F;
    private float climb, climbSlide, climbLeft, climbAhead;
    private double climbAt;
    private boolean onPole;

    /** Long and low, or on tracks: it goes up a wall with its nose first, as it goes along the ground. The others hold on upright. */
    public boolean climbsFlat() { return flat; }
    /** From 0 to 1: how far it has left the ground for the rungs. */
    public float climb() { return climb; }

    /** Has to be called before each picture, before anything that reaches for the world. */
    public void stand(Vec3 stands, @Nullable Quaternionf turn) {
        this.stands = stands;
        this.turn = turn;
    }

    /** A place in the world as seen from its feet, if they were on level ground. */
    private Vec3 fromFeet(Vec3 world) {
        Vec3 d = world.subtract(stands);
        return turn == null ? d : new Vec3(turn.transformInverse(d.toVector3f()));
    }

    /** Turns it to what it climbs. Has to be called before each picture, after besideCrank. */
    public void onRungs(Cogling c, float partialTick) {
        climb = c.isAlive() ? c.rungs.on(partialTick) : 0;
        double px = CoglingRenderer.SCALE * c.getScale() / 16;
        rolled += (float) (c.rungs.rolled(partialTick) / px / ARC);
        if (climb == 0) return;
        Rungs.Grip grip = c.rungs.grip(c, stands, partialTick);
        if (grip == null) {
            climb = 0;
            return;
        }
        climbLeft = (float) (grip.left() / px);
        climbAhead = (float) (grip.ahead() / px);
        climbAt = grip.height();
        climbSlide = c.rungs.slide(partialTick);
        onPole = c.rungs.isPole();
        aside += climb * Mth.wrapDegrees(grip.yaw() - Mth.rotLerp(partialTick, c.yBodyRotO, c.yBodyRot));
    }

    /** Where one of its hands, feet or hooks is in its stroke, half a stroke apart for odd ones. First from 1, as far up as it reaches, to -1, holding on while the body goes up; then back up. Second how far it is off the rungs. */
    public float[] stroke(int which) {
        float p = (float) Mth.frac(climbAt + 0.5 * (which & 1)), s = 2 * p - 1;
        float at = p < 0.5F ? 1 - 4 * p : -1 + 2 * s * s * (3 - 2 * s), off = p < 0.5F ? 0 : Mth.sin(s * Mth.PI);
        return new float[] {Mth.lerp(climbSlide, at, (which & 1) == 0 ? 0.5F : -0.3F), off * (1 - climbSlide)};
    }

    /** How far the rungs are from its own ground (nose first) or in front of its middle (upright), in the space of the whole model. */
    public float toRungs() { return flat ? (onPole ? straddle : look == Look.SCUTTLER ? 0 : STAND) : climbAhead + root.z; }

    /** The middle of a stroke, moved a little so that it grips at the height of a rung: they are a quarter of a block apart. Along the body if it goes nose first, otherwise down. */
    public float rung(float middle) {
        float up = (flat ? behind : 24) - middle;
        return middle + up - REACH * (Math.round(up / REACH - 0.5F) + 0.5F);
    }

    /** Hands to the rungs and feet after them, or nose up with the belly to the wall. */
    private void climb(Cogling c, float carry) {
        float t = climb, rise = c.rungs.rise(pt);
        boolean crate = packed && c.hasFrame(); // in its hands: then the feet have to do
        root.x += climbLeft * t;
        if (flat) {
            root.xRot -= Mth.HALF_PI * t;
            root.y += (24 - behind) * t;
            root.z += (24 + toRungs() - climbAhead) * t + 5 * Mth.sin(t * Mth.PI); // a little away from the wall while it turns
        } else root.z += ((crate ? Math.max(front, 9) : front) + (onPole ? 0.2F : 1.3F) - climbAhead) * t;
        float way = 1 - climbSlide;
        body.zRot += 0.05F * t * way * stroke(0)[0];
        head.yRot *= 1 - t;
        head.xRot = Mth.lerp(t, head.xRot, flat ? -0.12F : rise > 0 ? -0.22F * rise : -0.35F * rise);
        for (int i = 0; i < 2; i++) {
            if (crate || carry > 0.5F && (flat || i == 1)) continue; // busy
            float[] s = stroke(i);
            ModelPart arm = i == 0 ? rightArm : leftArm;
            float x = onPole ? 2.9F : 3.4F, side = i == 0 ? -x : x;
            Vector3f at = flat ? new Vector3f(side, 24 + toRungs() - 2.2F * s[1], rung(body.z + arm.z - 4.5F) - REACH * s[0]) : new Vector3f(side, rung(body.y + arm.y + 0.5F) - REACH * s[0], -toRungs() + 2.2F * s[1] - (onPole ? 1.5F : 0));
            CrankPose.reach(arm, CrankPose.inBody(body, at), 0, armLength, LONGEST * Math.max(1, 7 / armLength), t);
        }
        if (carry > 0.01F && !flat && !crate) { // what it carries goes under its left arm
            leftArm.xRot = Mth.lerp(t, leftArm.xRot, -0.75F);
            leftArm.yRot = Mth.lerp(t, leftArm.yRot, 0.1F);
            leftArm.zRot = Mth.lerp(t, leftArm.zRot, -0.45F);
        }
        if (rightLeg != null && leftLeg != null) for (int i = 0; i < 2; i++) { // the left foot goes with the right hand
            float[] s = stroke(i);
            ModelPart leg = i == 0 ? leftLeg : rightLeg;
            leg.y -= t * (1.2F + 1.2F * s[0]);
            leg.z -= t * 0.8F;
            leg.xRot = Mth.lerp(t, leg.xRot, -0.25F - 0.2F * s[0] + 0.45F * s[1]);
        } else for (int i = 0; i < feet.size(); i++) { // crosswise: right front with left back
            float[] s = stroke(i == 1 || i == 2 ? 1 : 0);
            ModelPart leg = feet.get(i);
            leg.xRot -= t * 0.5F * s[0];
            leg.y -= t * 1.4F * s[1];
        }
    }

    private ModelPart find(String name) {
        return getAnyDescendantWithName(name).orElseThrow(() -> new IllegalStateException("Cogling model without " + name));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    private float pt;
    /** What it has on its head in this picture. */
    public Hat hat = Hat.NONE;
    @javax.annotation.Nullable public net.coglings.card.Trade trade;
    /** Something that is no hat but sits there all the same, and the time of year if that shows. */
    public net.minecraft.world.item.ItemStack onHead = net.minecraft.world.item.ItemStack.EMPTY;
    public net.coglings.client.Season festive = net.coglings.client.Season.NONE;
    /** How far its hat is lifted to somebody, 0 to 1. */
    public float hatTip;

    /** The renderer's own partial tick: the game timer stands still while a Ponder scene is open. */
    @Override
    public void prepareMobModel(Cogling c, float swing, float swingAmount, float partialTick) {
        pt = partialTick;
    }

    /** Side-on to a crank: how far it is drawn from where it stands. It follows the grip most of the way, the hand does the rest, like the rod of a locomotive. Has to be called before each picture. */
    public Vec3 besideCrank(Cogling c, float partialTick) {
        shift = Vec3.ZERO;
        aside = rolled = lean = 0;
        float turn = c.siding.turn(partialTick) * Mth.lerp(partialTick, c.crankPoseO, c.crankPose);
        if (turn < 0.01F || !c.isAlive() || c.crank() == null || !(c.level().getBlockEntity(c.crank()) instanceof HandCrankBlockEntity be) || !be.getBlockState().hasProperty(HandCrankBlock.FACING)) return shift;
        Direction out = be.getBlockState().getValue(HandCrankBlock.FACING);
        BlockPos at = be.getBlockPos();
        double px = CoglingRenderer.SCALE * c.getScale() / 16;
        float yaw = Mth.rotLerp(partialTick, c.yBodyRotO, c.yBodyRot), to = -90 * c.siding.side(), all = (skew + twist) * Mth.DEG_TO_RAD, sin = Mth.sin(all), cos = Mth.cos(all);
        Vec3 crank = fromFeet(Ships.drawn(c.level(), at, Vec3.atCenterOf(at), partialTick)), grip = fromFeet(Ships.drawn(c.level(), at, CrankPose.grip(at, out, be.getIndependentAngle(partialTick), turn), partialTick));
        Vec3 there = Vec3.directionFromRotation(0, yaw), ahead = Vec3.directionFromRotation(0, yaw + to);
        // in pixels of the model, u towards the crank and a along it: the near shoulder stays just clear of the bar, and the knob ahead of shoulder and head, so that both hands reach it
        PartPose arm = leftArm.getInitialPose();
        float u = (arm.x + 1.5F) * cos + (1.5F - arm.z) * sin + 0.4F, a = -arm.x * sin - arm.z * cos + 5.5F, wide = look == Look.TRUNDLER || look == Look.UNICOG ? 4.8F : 3.4F, front = switch (look) { case UNICOG -> 4.6F; case TRUNDLER -> 3.3F; case PADDLER -> 10.6F; case COILER -> 10; default -> 10.9F; };
        float tip = u - 7.4F; // as far as the knob comes out: whatever of the face is that close to the crank has to stay behind it
        if (front * sin + wide * cos > tip) a = Math.max(a, Mth.clamp((front * sin - tip) / cos, -wide, wide) * sin + front * cos + 4);
        double swing = grip.subtract(crank).dot(ahead), along = crank.dot(ahead) + FOLLOW * swing - a * px;
        double near = crank.dot(there) + 1 / 16D - u * px;
        shift = ahead.scale(along * turn).add(there.scale(near * turn));
        aside = to * turn * (1 - skew / 90);
        rolled = (float) (along * turn / px / ARC);
        lean = (float) Mth.clamp(swing / 0.5625, -1, 1);
        return shift;
    }

    /** Standing still, for its item. */
    public void rest() {
        root.getAllParts().forEach(ModelPart::resetPose);
        root.getAllParts().forEach(p -> p.visible = true);
        fineKey.visible = false;
        rightArm.zRot = 0.1F;
        leftArm.zRot = -0.1F;
        needle.zRot = 0.7F;
    }

    public Look look() { return look; }
    public float aside() { return aside; }
    /** How far it has rolled along the crank, in the same measure as its steps. */
    public float rolled() { return rolled; }

    @Override
    public void setupAnim(Cogling c, float swing, float swingAmount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        swing += rolled;
        float slump = Mth.lerp(pt, c.slumpO, c.slump), crank = Mth.lerp(pt, c.crankPoseO, c.crankPose), carry = Mth.lerp(pt, c.carryPoseO, c.carryPose), act = Mth.lerp(pt, c.actO, c.act);
        float turn = Mth.lerp(pt, c.keyO, c.key), awake = 1 - slump;

        key.visible = !c.hasMainspring();
        fineKey.visible = c.hasMainspring();
        // conductors and shopkeepers get a cap from Create, which fits over the look's own one
        boolean capped = c.isPassenger() && EntityHats.getHatFor(c) != null;
        onHead = capped || !net.coglings.CoglingsConfig.WORN_ITEMS.get() ? net.minecraft.world.item.ItemStack.EMPTY : c.onHead();
        hat = capped || !onHead.isEmpty() ? Hat.NONE : c.shownHat();
        trade = c.trade();
        // a few days a year those without a hat of their own turn up in season
        festive = capped || !onHead.isEmpty() || c.hat() != Hat.NONE && c.hat() != Hat.AUTO ? net.coglings.client.Season.NONE
            : net.coglings.CoglingsConfig.BUILD_DAY.get() && trade == null && net.coglings.client.Season.isToday(c.buildDay()) ? net.coglings.client.Season.PARTY // its own day comes first, but whoever has work is dressed for that
            : net.coglings.CoglingsConfig.HOLIDAY_HATS.get() ? net.coglings.client.Season.now() : net.coglings.client.Season.NONE;
        if (festive == net.coglings.client.Season.PARTY && !net.coglings.CoglingsConfig.BUILD_DAY.get()) festive = net.coglings.client.Season.NONE;
        if (festive != net.coglings.client.Season.NONE) hat = Hat.NONE;
        cap.visible = HatLayer.keepsCap(this);
        key.zRot = fineKey.zRot = turn;
        if (c.wearsPack() || c.hasFrame()) { // out behind whatever it carries on its back
            float out = keyOut(c.wearsCrate());
            key.z += out;
            fineKey.z += out;
        }

        if (collar != null) {
            if (!banded) collar.yRot = turn * 0.8F;
            collar.visible = net.coglings.client.NeckLayer.craft(c) == null; // makes room for what its crew wears
        }
        needle.zRot = Mth.lerp(Mth.clamp(c.wound(), 0, 1), -1.9F, 1.9F) + awake * 0.05F * Mth.sin(age * 0.9F);

        // short, stiff steps with a little waddle
        float swim = pose(c, Cogling.SWIM) * (1 - slump) * (1 - crank), way = swim * c.swimWay(pt);
        float amount = Math.min(1, swingAmount * 1.6F);
        if (rightLeg != null) amount *= 1 - swim; // legs kick instead of walking
        amount *= 1 - climb;
        if (!rolls) amount *= 1 - 0.9F * Mth.lerp(pt, c.glidesO, c.glides);
        float step = Mth.sin(swing * 1.5F);
        if (rightLeg != null && leftLeg != null) {
            rightLeg.xRot = step * 0.55F * amount;
            leftLeg.xRot = -rightLeg.xRot;
        }
        body.zRot = step * 0.05F * amount;
        if (!rolls) body.y -= Math.abs(Mth.cos(swing * 1.5F)) * 0.6F * amount;
        for (Mover m : movers) {
            Motion h = m.how;
            float angle = h.k * switch (h.drive) {
                case WALK -> swing * 1.5F;
                case KEY -> turn;
                case SWING -> amount * Mth.sin(swing * 1.5F + h.phase);
                case SWAY -> awake * Mth.sin(age * h.phase);
            };
            switch (h.axis) {
                case 'x' -> m.part.xRot += angle;
                case 'y' -> m.part.yRot += angle;
                default -> m.part.zRot += angle;
            }
        }
        float hang = rightArm.getInitialPose().xRot, armSwing = -step * (look == Look.PADDLER ? 0.2F : look == Look.TRUNDLER ? 0.05F : 0.5F) * amount; // clear of paddle wheels and tracks
        rightArm.xRot = hang + armSwing;
        leftArm.xRot = hang - armSwing;
        rightArm.zRot = 0.1F;
        leftArm.zRot = -0.1F;

        head.yRot = headYaw * Mth.DEG_TO_RAD * awake;
        head.xRot = headPitch * Mth.DEG_TO_RAD * awake;
        // the head ticks from side to side while it waits
        head.zRot = awake * (1 - amount) * 0.04F * Math.signum(Mth.sin(age * 0.12F)) * Math.min(1, Math.abs(Mth.sin(age * 0.12F)) * 4);

        // unwound: everything hangs
        body.xRot += slump * 0.32F * droop;
        body.y += slump * 0.4F;
        head.xRot += slump * 0.5F * bow;
        rightArm.xRot -= slump * 0.35F;
        leftArm.xRot -= slump * 0.35F;

        takeOff(c.wearsPack() || c.hasFrame());
        for (ModelPart t : teeth) t.visible = true;
        if (c.has(Upgrade.SOLES)) onTyre();
        hatFold = 1;
        float low = c.headroom.low(pt) * (1 - climb), ceiling = 24 - c.headroom.roof() * 16 / (CoglingRenderer.SCALE * c.getScale()) + 0.5F; // a hair below it
        float box = BoxLayer.down(c, pt), lid = box > 0 ? 25.2F - 16 * BoxLayer.lid(c, pt, swing, amount) : -99; // it has to fit under that as well
        covered = box > 0.5F;
        loaded = c.hasFrame() && !c.shownItem().isEmpty();
        packed = c.wearsPack();
        if (low > 0 || box > 0) duck(over(ceiling, low, lid), Math.max(pose(c, Cogling.SIT), idle(c, Idle.DOWN)));
        if (swim > 0.01F) swim(age, swim, way, c.swimRise(pt), 1 - Math.max(pose(c, Cogling.STEER), pose(c, Cogling.PULL)));
        float lounge = c.lounge(pt), ball = Mth.lerp(pt, c.charm.ballO, c.charm.ball);
        if (lounge > 0.01F) lounge(c, age, lounge);
        if (ball > 0.01F) ball(1 - ball);

        float ready = pose(c, Cogling.READY) * (1 - climb);
        if (holdsTool(c)) rightArm.xRot -= 0.4F; // a blade doesn't drag along the ground
        if (ready > 0.01F) { // the weapon held up in front
            rightArm.xRot = Mth.lerp(ready, rightArm.xRot, -0.75F + 0.04F * Mth.sin(age * 0.1F));
            rightArm.yRot = -0.15F * ready;
        }
        if (carry > 0.01F) {
            rightArm.xRot = Mth.lerp(carry, rightArm.xRot, Fit.holdPitch(this) + step * 0.05F * amount);
            leftArm.xRot = Mth.lerp(carry, leftArm.xRot, Fit.holdPitch(this) - step * 0.05F * amount);
            float in = packed && c.hasFrame() ? Fit.holdYaw(this) : 0.25F; // round the crate
            rightArm.yRot = -in * carry;
            leftArm.yRot = in * carry;
        }
        if (climb > 0) climb(c, carry);
        if (crank > 0.01F && c.isAlive()) { // ragdoll mods copy the arms of a broken one: leave them at their own length
            if (c.crank() != null && c.level().getBlockEntity(c.crank()) instanceof HandCrankBlockEntity be) {
                c.gripIn = be.getBlockPos();
                c.grip = CrankPose.grip(be.getBlockPos(), be.getBlockState().getValue(HandCrankBlock.FACING), be.getIndependentAngle(pt), c.siding.turn(pt));
            }
            else if (c.status() == net.coglings.entity.CoglingStatus.WINDING_LINE && c.getAhead() instanceof Cogling next) {
                c.gripIn = null;
                c.grip = keyOf(next, pt, age);
            }
            if (c.grip != null) {
                Vector3f grip = CrankPose.toModel(fromFeet(c.gripIn == null ? c.grip : Ships.drawn(c.level(), c.gripIn, c.grip, pt)).subtract(shift), Mth.rotLerp(pt, c.yBodyRotO, c.yBodyRot) + aside, CoglingRenderer.SCALE * c.getScale());
                float beside = c.siding.turn(pt);
                if (beside < 0.99F) CrankPose.apply(body, head, rightArm, leftArm, armLength, grip, crank * (1 - beside));
                if (beside > 0.01F) CrankPose.beside(body, head, rightArm, leftArm, armLength, grip, c.siding.side(), skew * Mth.DEG_TO_RAD, twist * Mth.DEG_TO_RAD, lean, crank * beside);
            }
        } else c.grip = null;
        crew(c, 1 - crank, step * amount);
        charm(c, 1 - crank, carry);
        float fish = pose(c, Cogling.FISH) * (1 - crank);
        if (fish > 0.01F) fish(c, age, fish);
        float pull = pose(c, Cogling.PULL);
        stretch(c, pt);
        if (act > 0 && stretch == 0 && pull < 0.01F && climb < 0.5F && !c.isPassenger()) {
            if (c.status() == CoglingStatus.FIGHTING && holdsTool(c)) { // swung back over the shoulder, then down
                float done = 1 - act;
                rightArm.xRot = done < 0.35F ? Mth.lerp(done / 0.35F, rightArm.xRot, -2.6F) : done < 0.65F ? Mth.lerp((done - 0.35F) / 0.3F, -2.6F, -0.75F) : Mth.lerp((done - 0.65F) / 0.35F, -0.75F, rightArm.xRot);
                body.xRot += 0.2F * Mth.sin(Mth.clamp((done - 0.3F) / 0.7F, 0, 1) * Mth.PI);
            } else {
                float reach = Mth.sin(act * Mth.PI);
                rightArm.xRot -= reach * 1.3F;
                body.xRot += reach * 0.15F;
            }
        }
        float leapt = Mth.lerp(pt, c.leaptO, c.leapt);
        if (leapt < 40 && !c.onGround() && leapt > 4) { // arms up while it flies
            float air = Math.min(1, (leapt - 4) / 3);
            rightArm.xRot = Mth.lerp(air, rightArm.xRot, -2.1F);
            if (carry < 0.1F) leftArm.xRot = Mth.lerp(air, leftArm.xRot, -2.1F);
        }
        if (low > 0 || box > 0) press(over(ceiling, low, lid));
        else if (leapt < 8) press(2.2F * (leapt < 5 ? Mth.sin(leapt / 5 * Mth.HALF_PI) : Math.max(0, 1 - (leapt - 5) / 1.5F)));
        if (box > 0) narrow(Math.min(1, 2 * box), 8 * BoxLayer.wide(c, pt) - 0.7F);
    }

    /** How far the long arm is out of its right hand at the moment, in pixels. */
    public float stretch;

    /** Points the right arm at what its long arm works on. */
    private void stretch(Cogling c, float pt) {
        stretch = 0;
        float on = Mth.lerp(pt, c.stretchedO, c.stretched);
        if (on <= 0 || c.stretchedTo == null || !c.isAlive()) return;
        Vector3f to = CrankPose.toModel(fromFeet(Ships.drawn(c.level(), c.stretchedTo, Vec3.atCenterOf(c.stretchedTo), pt)), Mth.rotLerp(pt, c.yBodyRotO, c.yBodyRot), CoglingRenderer.SCALE * c.getScale()).sub(body.x + rightArm.x, body.y + rightArm.y, body.z + rightArm.z);
        float out = Mth.clamp(1.6F * Mth.sin(on * Mth.PI), 0, 1), flat = (float) Math.hypot(to.x, to.z);
        rightArm.xRot = Mth.lerp(out, rightArm.xRot, (float) -Mth.atan2(flat, to.y));
        rightArm.yRot = Mth.lerp(out, rightArm.yRot, (float) Mth.atan2(-to.x, -to.z));
        rightArm.zRot *= 1 - out;
        stretch = Math.max(0, (to.length() - armLength - 3) * out);
    }

    /** How long the springs at its heels are: short while it crouches, long in the air. */
    public float spring(Cogling c, float pt) {
        float t = Mth.lerp(pt, c.leaptO, c.leapt);
        return t > 40 || c.onGround() && t > 7 ? 1 : t < 5 ? 1 - 0.1F * t : Math.min(1.7F, 0.5F + 0.4F * (t - 5));
    }

    /** How far it sticks out of what is above it. */
    private float over(float ceiling, float low, float lid) {
        float top = top();
        return Math.max((ceiling - top) * low, lid - top);
    }

    /** Long and broad ones are squeezed together until they fit into their box. */
    private void narrow(float share, float half) {
        float[] out = {1, 1};
        Vector3f v = new Vector3f();
        root.visit(new PoseStack(), (pose, path, i, cube) -> {
            if (path.contains("fine_key") ? !fineKey.visible : path.contains("key") && !key.visible) return;
            for (int k = 0; k < 8; k++) {
                pose.pose().transformPosition((k & 1) == 0 ? cube.minX / 16 : cube.maxX / 16, (k & 2) == 0 ? cube.minY / 16 : cube.maxY / 16, (k & 4) == 0 ? cube.minZ / 16 : cube.maxZ / 16, v);
                out[0] = Math.max(out[0], 16 * Math.abs(v.x));
                out[1] = Math.max(out[1], 16 * Math.abs(v.z));
            }
        });
        root.xScale = Mth.lerp(share, 1, Math.min(1, half / out[0]));
        root.zScale = Mth.lerp(share, 1, Math.min(1, half / out[1]));
    }

    /** Those that stand upright lie down on the water and kick, with both arms pulling; the long, low ones stay level like a boat. Either way the nose goes where it is heading. */
    public void swim(float age, float swim, float way, float rise, float free) {
        boolean low = look.isLow();
        float lean = low ? Mth.clamp(-rise, -0.9F, 0.9F) * 0.8F * way : Mth.clamp(1.15F - 0.8F * rise, 0, 2.2F) * way, middle = low ? 19 : 15;
        lean *= free;
        root.xRot = lean;
        root.y += middle * (1 - Mth.cos(lean)) + 0.5F * swim * (1 - way) * Mth.sin(age * 0.09F);
        root.z -= middle * Mth.sin(lean);
        head.xRot -= low ? 0.4F * lean : 0.7F * lean; // looking ahead
        float beat = age * 0.45F, kick = swim * (0.16F + 0.24F * way);
        if (rightLeg != null && leftLeg != null) {
            rightLeg.xRot += kick * Mth.sin(beat) + 0.12F * way;
            leftLeg.xRot -= kick * Mth.sin(beat) - 0.12F * way;
        }
        float stroke = age * 0.16F, out = 0.5F - 0.5F * Mth.cos(stroke), arms = swim * free; // out: 0 stretched ahead, 1 pulled back
        float hang = rightArm.getInitialPose().xRot, pull = low ? hang - 0.25F * Mth.sin(stroke) : Mth.lerp(way, -0.45F, Mth.lerp(out, -2.75F, -0.35F)), wide = low ? 0.12F : Mth.lerp(way, 0.65F + 0.2F * Mth.sin(stroke), 0.12F + 0.85F * Math.abs(Mth.sin(stroke)));
        // stretched ahead the arm points up in its own space, where outwards is the other way round
        float flip = low ? 1 : Mth.clamp(Mth.cos(pull) * 3, -1, 1);
        rightArm.xRot = Mth.lerp(arms, rightArm.xRot, pull);
        leftArm.xRot = Mth.lerp(arms, leftArm.xRot, pull);
        rightArm.zRot = Mth.lerp(arms, rightArm.zRot, wide * flip);
        leftArm.zRot = Mth.lerp(arms, leftArm.zRot, -wide * flip);
    }

    /** Where the water is, in the space of the model: the ring lies there. */
    public float waterline(Cogling c) { return 24 - c.waterline() * 16 / (CoglingRenderer.SCALE * c.getScale()); }

    /** On its back across its ring, arms wide and toes up, rocking a little. The low ones lie on it as they are. */
    private void lounge(Cogling c, float age, float lounge) {
        float[] torso = bounds(body);
        boolean low = look.isLow();
        float ring = waterline(c) - 1.2F, middle = low ? 19 : 15, lean = low ? 0 : -1.28F * lounge, deep = low ? body.y + torso[4] - middle : torso[5];
        root.xRot = Mth.lerp(lounge, root.xRot, lean + 0.04F * Mth.sin(age * 0.06F));
        root.y = Mth.lerp(lounge, root.y, ring - deep + 1) + middle * (1 - Mth.cos(root.xRot)) - middle * lounge;
        root.z -= middle * Mth.sin(root.xRot);
        root.zRot += 0.05F * lounge * Mth.sin(age * 0.045F);
        if (low) return;
        head.xRot += 0.35F * lounge;
        float paddle = Mth.sin(age * 0.07F);
        rightArm.xRot = Mth.lerp(lounge, rightArm.xRot, 0);
        leftArm.xRot = Mth.lerp(lounge, leftArm.xRot, 0);
        rightArm.zRot = Mth.lerp(lounge, rightArm.zRot, 1.35F + 0.12F * paddle);
        leftArm.zRot = Mth.lerp(lounge, leftArm.zRot, -1.35F - 0.12F * paddle);
        if (rightLeg == null || leftLeg == null) return;
        rightLeg.xRot = Mth.lerp(lounge, rightLeg.xRot, -0.3F + 0.18F * Mth.sin(age * 0.11F));
        leftLeg.xRot = Mth.lerp(lounge, leftLeg.xRot, -0.3F - 0.18F * Mth.sin(age * 0.11F));
    }

    /** All rolled up, and once over in the air. */
    private void ball(float t) {
        float tuck = Mth.clamp(Math.min(t, 1 - t) * 6, 0, 1), turn = Mth.clamp(t * 1.25F, 0, 1) * Mth.TWO_PI, middle = look.isLow() ? 19 : 15;
        root.xRot = turn;
        root.y += middle * (1 - Mth.cos(turn));
        root.z -= middle * Mth.sin(turn);
        head.xRot += 0.35F * tuck;
        rightArm.xRot = Mth.lerp(tuck, rightArm.xRot, -1.1F);
        leftArm.xRot = Mth.lerp(tuck, leftArm.xRot, -1.1F);
        if (rightLeg == null || leftLeg == null) return;
        rightLeg.xRot = Mth.lerp(tuck, rightLeg.xRot, -1.7F);
        leftLeg.xRot = Mth.lerp(tuck, leftLeg.xRot, -1.7F);
    }

    /** A tyre takes the place of the teeth. That of a Unicog is a little smaller than they are. */
    public void onTyre() {
        if (!tracks.isEmpty()) return;
        for (ModelPart t : teeth) t.visible = false;
        if (look != Look.UNICOG) return;
        wheels.get(0).y += TYRE;
        body.y += TYRE;
    }

    /** What it has on its back of its own makes way for a pack. */
    public void takeOff(boolean pack) { if (lung != null) lung.visible = !pack; }

    /** Under something low: the body sinks onto its feet, then the head is drawn in. */
    public void duck(float over, float sit) {
        if (over <= 0) return;
        float down = Math.min(over, crouch * (1 - sit)), in = Math.min(over - down, tuck);
        body.y += down;
        float spare = made != null ? Math.max(0, 23 - armLength - rightArm.getInitialPose().y - body.getInitialPose().y) : look == Look.TRUNDLER ? 0 : look.ordinal() > Look.SCUTTLER.ordinal() ? 0.5F : 2;
        rightArm.y -= Math.max(0, down - spare); // hands off the floor, or off the tracks
        leftArm.y -= Math.max(0, down - spare);
        head.y += in;
        if (!HatLayer.bare(this)) hatFold = 1 - Math.min(0.6F, (over - down - in) / HatLayer.gives(this));
    }

    /** Where something on its head stands, from the origin of the part that is on: on its own cap, or round the head like a hat. */
    public float stand(boolean onCap) { return onCap ? Math.min(headTop, capTop) : HatLayer.top(this); }

    /** Whatever still sticks out at the end of all poses is pressed down, so nothing ever goes through a ceiling. */
    public void press(float over) {
        if (over <= 0) return;
        root.yScale = 1 - over / (24 - top());
        root.y += 24 * (1 - root.yScale);
    }

    /** The highest point of the body, its hat and its load, without arms and key. */
    public float top() {
        float[] top = {24};
        Vector3f v = new Vector3f();
        root.visit(new PoseStack(), (pose, path, i, cube) -> {
            if (path.contains("arm") || path.contains("key") || !cap.visible && path.contains("cap")) return;
            for (int k = 0; k < 8; k++) top[0] = Math.min(top[0], 16 * pose.pose().transformPosition((k & 1) == 0 ? cube.minX / 16 : cube.maxX / 16, (k & 2) == 0 ? cube.minY / 16 : cube.maxY / 16, (k & 4) == 0 ? cube.minZ / 16 : cube.maxZ / 16, v).y);
        });
        PoseStack ms = new PoseStack();
        if (packed && look.carriesOnTop()) {
            toBody(ms);
            float high = PackLayer.toPeak(ms, this);
            for (int k = 0; k < 4; k++) top[0] = Math.min(top[0], 16 * ms.last().pose().transformPosition((k & 1) == 0 ? -0.2F : 0.2F, high / 16, (k & 2) == 0 ? -0.1F : 0.1F, v).y);
            ms = new PoseStack();
        }
        if (loaded) { // it looks out of the crate
            toLoad(ms, true);
            for (int k = 0; k < 4; k++) top[0] = Math.min(top[0], 16 * ms.last().pose().transformPosition((k & 1) == 0 ? -0.2F : 0.2F, -3.45F / 16, (k & 2) == 0 ? -0.1F : 0.1F, v).y);
            ms = new PoseStack();
        }
        if (HatLayer.bare(this)) return top[0];
        if (look == Look.SCUTTLER) toBody(ms);
        else toHead(ms);
        float peak = HatLayer.peak(this);
        for (int k = 0; k < 4; k++) top[0] = Math.min(top[0], 16 * ms.last().pose().transformPosition((k & 1) == 0 ? -0.2F : 0.2F, peak / 16, (k & 2) == 0 ? -0.2F : 0.2F, v).y);
        return top[0];
    }

    /** The rod held out over the water. To cast, and to pull in, it goes back over the shoulder first. */
    private void fish(Cogling c, float age, float fish) {
        float done = 1 - c.line.fling(pt), arm = -0.85F + 0.03F * Mth.sin(age * 0.07F);
        if (done < 1) arm = done < 0.4F ? Mth.lerp(done / 0.4F, arm, -2.3F) : done < 0.65F ? Mth.lerp((done - 0.4F) / 0.25F, -2.3F, -0.5F) : Mth.lerp((done - 0.65F) / 0.35F, -0.5F, arm);
        rightArm.xRot = Mth.lerp(fish, rightArm.xRot, arm);
        rightArm.yRot = Mth.lerp(fish, rightArm.yRot, -0.12F);
        rightArm.zRot = Mth.lerp(fish, rightArm.zRot, 0);
        leftArm.xRot = Mth.lerp(fish, leftArm.xRot, -0.35F);
        head.xRot += 0.12F * fish;
    }

    /** How far the arms come up in a cart or boat. */
    private static final float HANDS_UP = -1.3F;

    private float pose(Cogling c, int which) { return Mth.lerp(pt, c.poseO[which], c.pose[which]); }

    /** The poses of a crew: sitting, at the wheel, pulling a lever, on the lookout, holding on, saluting. */
    private void crew(Cogling c, float free, float step) {
        float rest = idle(c, Idle.DOWN) * free, sit = Math.max(pose(c, Cogling.SIT), rest), steer = pose(c, Cogling.STEER) * free, pull = pose(c, Cogling.PULL) * free, watch = pose(c, Cogling.WATCH) * free, brace = pose(c, Cogling.BRACE) * free;
        float salute = Mth.lerp(pt, c.saluteO, c.salute);
        if (sit > 0.01F && rightLeg != null && leftLeg != null) {
            float down = seat * sit;
            body.y += down;
            for (ModelPart leg : new ModelPart[] {rightLeg, leftLeg}) {
                leg.y += down;
                leg.z -= 1.5F * sit;
                leg.xRot = Mth.lerp(sit, leg.xRot, -1.45F);
                leg.yRot = Mth.lerp(sit, leg.yRot, leg == rightLeg ? 0.15F : -0.15F);
            }
        }
        if (c.isPassenger() && !look.isLow() && (c.getVehicle() instanceof net.minecraft.world.entity.vehicle.AbstractMinecart || c.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat)) {
            float up = pose(c, Cogling.SIT) * free; // hands on the edge in front of it: hanging down they would go through the sides
            for (ModelPart arm : new ModelPart[] {rightArm, leftArm}) {
                arm.xRot = Mth.lerp(up, arm.xRot, Math.min(arm.xRot, HANDS_UP));
                arm.zRot = Mth.lerp(up, arm.zRot, 0);
            }
        }
        idle(c, rest, free);
        if (brace > 0.01F) {
            body.y += 1.2F * brace;
            body.xRot += 0.35F * brace * droop;
            head.xRot -= 0.25F * brace;
            rightArm.zRot += 0.9F * brace;
            leftArm.zRot -= 0.9F * brace;
            rightArm.xRot = Mth.lerp(brace, rightArm.xRot, -0.5F);
            leftArm.xRot = Mth.lerp(brace, leftArm.xRot, -0.5F);
            if (rightLeg != null && leftLeg != null) {
                rightLeg.x -= 1.2F * brace;
                leftLeg.x += 1.2F * brace;
                rightLeg.zRot += 0.3F * brace;
                leftLeg.zRot -= 0.3F * brace;
            }
        }
        BlockPos at = c.crank();
        if (at != null && c.isAlive() && (steer > 0.01F || pull > 0.01F)) {
            Vec3[] hands = Dials.grips(c.level(), at, pt);
            if (hands != null && hands.length > 1) {
                Vector3f a = toModel(c, at, hands[0]), b = toModel(c, at, hands[1]);
                boolean cross = a.x > b.x; // the right hand is at -x
                CrankPose.hold(body, head, rightArm, leftArm, armLength, cross ? b : a, cross ? a : b, Math.max(steer, pull));
            } else CrankPose.apply(body, head, rightArm, leftArm, armLength, toModel(c, at, hands != null ? hands[0] : handle(c, at)), Math.max(steer, pull));
        }
        float pump = pose(c, Cogling.PUMP) * free;
        if (pump > 0.01F && Handcar.grip(c, pt) instanceof Vec3 grip) CrankPose.apply(body, head, rightArm, leftArm, armLength, CrankPose.toModel(fromFeet(grip), Mth.rotLerp(pt, c.yBodyRotO, c.yBodyRot), CoglingRenderer.SCALE * c.getScale()), pump);
        if (watch > 0.01F) { // hands on the spyglass
            float sway = watch * 0.25F * Mth.sin((c.tickCount + pt) * 0.03F);
            head.yRot += sway;
            Vector3f held = new Vector3f(eye.x, eye.y + 1, eye.z - 3.5F).rotate(new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot)).add(head.x, head.y, head.z);
            CrankPose.reach(rightArm, held, 0, armLength, 1.6F, watch);
        }
        if (salute > 0.01F) {
            float up = Mth.clamp(Math.min(1 - salute, salute) * 5, 0, 1);
            Vector3f brow = new Vector3f(eye.x - 1.5F, eye.y * 1.9F, eye.z - 1).rotate(new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot)).add(head.x, head.y, head.z);
            CrankPose.reach(rightArm, brow, 0, armLength, 1.6F, up * free * (1 - Math.max(watch, Math.max(steer, pull))));
            body.xRot -= 0.06F * up;
        }
    }

    /** For the fun of it: a wiggle when patted, a lifted hat, a wave, the whirl of an overwound spring and the dizziness after, and hands held out to a fire. */
    private void charm(Cogling c, float free, float carry) {
        net.coglings.entity.Charm ch = c.charm;
        float t = c.tickCount + pt, pat = Mth.lerp(pt, ch.patO, ch.pat) * free, wave = Mth.lerp(pt, ch.waveO, ch.wave), whirl = Mth.lerp(pt, ch.whirlO, ch.whirl), dizzy = Mth.lerp(pt, ch.dizzyO, ch.dizzy), warm = Mth.lerp(pt, ch.warmO, ch.warm) * free * (1 - carry);
        hatTip = ch.lift(pt) * free;
        if (pat > 0.01F) {
            float wag = Mth.sin(t * 1.5F) * pat;
            body.zRot += 0.16F * wag;
            head.zRot -= 0.12F * wag;
            head.xRot += 0.18F * pat;
            body.y -= 0.7F * Math.abs(wag);
            rightArm.zRot += 0.45F * pat * (1 - carry);
            leftArm.zRot -= 0.45F * pat * (1 - carry);
        }
        if (hatTip > 0.01F) {
            cap.y -= 1.5F * hatTip;
            head.xRot += 0.22F * hatTip;
            Vector3f brim = new Vector3f(eye.x - 2, eye.y * 2.4F, eye.z).rotate(new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot)).add(head.x, head.y, head.z);
            CrankPose.reach(rightArm, brim, 0, armLength, 1.6F, hatTip * (1 - carry));
        }
        if (wave > 0.01F) {
            float up = Mth.clamp(Math.min(1 - wave, wave) * 6, 0, 1) * free * (1 - carry), to = Mth.sin(t * 0.6F);
            rightArm.xRot = Mth.lerp(up, rightArm.xRot, -2.9F);
            rightArm.yRot = Mth.lerp(up, rightArm.yRot, 0);
            rightArm.zRot = Mth.lerp(up, rightArm.zRot, -0.45F + 0.4F * to);
            body.zRot += 0.05F * to * up;
            body.y -= 0.5F * up * Math.abs(to);
            head.xRot -= 0.12F * up;
        }
        float five = Mth.lerp(pt, ch.fiveO, ch.five);
        if (five > 0.01F) { // back a little, and then up and ahead into the hand of the other one
            float up = bump(1 - five, 0, 0.3F, 0.7F, 1) * free, hit = bump(1 - five, 0.25F, 0.5F, 0.6F, 0.85F);
            rightArm.xRot = Mth.lerp(up, rightArm.xRot, -2.75F + 0.55F * hit);
            rightArm.yRot = Mth.lerp(up, rightArm.yRot, -0.42F * hit);
            rightArm.zRot = Mth.lerp(up, rightArm.zRot, 0.1F);
            body.xRot += (0.14F * hit - 0.05F) * up;
            head.xRot -= 0.12F * up;
        }
        float tea = Mth.lerp(pt, ch.teaO, ch.tea);
        if (tea > 0.01F) { // the can goes up, out to the other one, and then to its mouth with the head back
            float up = Mth.clamp(Math.min(1 - tea, tea) * 7, 0, 1) * free * (1 - carry), out = bump(1 - tea, 0.14F, 0.24F, 0.32F, 0.42F), sip = bump(1 - tea, 0.42F, 0.54F, 0.76F, 0.86F);
            rightArm.xRot = Mth.lerp(up, rightArm.xRot, -0.95F - 0.5F * out);
            rightArm.yRot = Mth.lerp(up, rightArm.yRot, -0.1F);
            rightArm.zRot = Mth.lerp(up, rightArm.zRot, 0);
            head.xRot += up * (0.06F * out - 0.3F * sip);
            Vector3f mouth = new Vector3f(-1, eye.y * 0.4F, eye.z - 4.5F).rotate(new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot)).add(head.x, head.y, head.z);
            CrankPose.reach(rightArm, mouth, 0, armLength, 1.3F, up * sip);
            body.xRot += 0.08F * out * up;
        }
        if (whirl > 0.01F) { // arms flung out, head back
            rightArm.zRot += 1.25F * whirl * (1 - carry);
            leftArm.zRot -= 1.25F * whirl * (1 - carry);
            head.xRot -= 0.3F * whirl;
            body.xRot += 0.18F * whirl * droop;
        }
        if (dizzy > 0.01F) { // its head goes round after the stars
            head.zRot += 0.3F * dizzy * Mth.sin(t * 0.42F);
            head.xRot += 0.22F * dizzy * Mth.cos(t * 0.42F);
            body.zRot += 0.07F * dizzy * Mth.sin(t * 0.42F - 0.6F);
        }
        float hang = Mth.lerp(pt, ch.hangO, ch.hang);
        if (hang > 0.01F) { // by both hands from a chain, legs dangling
            float sway = Mth.sin(t * 0.18F);
            rightArm.xRot = Mth.lerp(hang, rightArm.xRot, -3.05F);
            leftArm.xRot = Mth.lerp(hang, leftArm.xRot, -3.05F);
            rightArm.yRot = Mth.lerp(hang, rightArm.yRot, 0);
            leftArm.yRot = Mth.lerp(hang, leftArm.yRot, 0);
            rightArm.zRot = Mth.lerp(hang, rightArm.zRot, 0.12F);
            leftArm.zRot = Mth.lerp(hang, leftArm.zRot, -0.12F);
            body.xRot += 0.1F * sway * hang;
            head.xRot -= 0.15F * hang;
            if (rightLeg != null && leftLeg != null) for (ModelPart leg : new ModelPart[] {rightLeg, leftLeg}) {
                leg.xRot = Mth.lerp(hang, leg.xRot, 0.25F * sway + (leg == rightLeg ? 0.12F : -0.12F));
                leg.yRot = Mth.lerp(hang, leg.yRot, 0);
            }
        }
        if (warm > 0.01F) {
            float rub = 0.05F * Mth.sin(t * 0.09F);
            rightArm.xRot = Mth.lerp(warm, rightArm.xRot, -1.3F + rub);
            leftArm.xRot = Mth.lerp(warm, leftArm.xRot, -1.3F - rub);
            rightArm.yRot = Mth.lerp(warm, rightArm.yRot, -0.12F);
            leftArm.yRot = Mth.lerp(warm, leftArm.yRot, 0.12F);
        }
    }

    /** Rises from a to b, stays, and falls from c to d. */
    private static float bump(float t, float a, float b, float c, float d) { return Mth.clamp(Math.min((t - a) / (b - a), (d - t) / (d - c)), 0, 1); }

    private float idle(Cogling c, int which) { return Mth.lerp(pt, c.idle.before[which], c.idle.now[which]); }

    /** Nothing to do: it sits down, looks round, polishes its key, stretches, nods off, or dances to a jukebox. */
    private void idle(Cogling c, float down, float free) {
        float look = idle(c, Idle.LOOK) * free, polish = idle(c, Idle.POLISH) * free, stretch = idle(c, Idle.STRETCH) * free * (1 - c.headroom.low(pt)), nod = idle(c, Idle.NOD) * free, dance = idle(c, Idle.DANCE) * free * (1 - c.headroom.low(pt)), t = c.idle.age + pt;
        if (down > 0.01F) {
            if (rightLeg == null || leftLeg == null) body.y += (this.look == Look.COILER ? 0 : made != null ? crouch : !wheels.isEmpty() ? 0.8F : 2.4F) * down; // no knees to bend
            rightArm.xRot = Mth.lerp(down, rightArm.xRot, -0.5F);
            leftArm.xRot = Mth.lerp(down, leftArm.xRot, -0.5F);
        }
        if (look > 0.01F) {
            float side = Mth.sin(t * 0.055F);
            head.yRot += look * 0.75F * Mth.clamp(side * 2.2F, -1, 1);
            head.xRot += look * 0.12F * Mth.sin(t * 0.11F);
        }
        if (polish > 0.01F) { // over the shoulder, with a hand on its own back
            float rub = Mth.sin(t * 0.7F);
            body.yRot += 0.25F * polish;
            head.yRot += 0.65F * polish;
            head.xRot += 0.15F * polish;
            rightArm.xRot = Mth.lerp(polish, rightArm.xRot, 1.05F + 0.12F * rub);
            rightArm.yRot = Mth.lerp(polish, rightArm.yRot, 0.35F);
            rightArm.zRot = Mth.lerp(polish, rightArm.zRot, -0.45F + 0.1F * rub);
        }
        if (stretch > 0.01F) {
            float tremble = 0.03F * Mth.sin(t * 1.9F);
            rightArm.xRot = Mth.lerp(stretch, rightArm.xRot, -2.85F + tremble);
            leftArm.xRot = Mth.lerp(stretch, leftArm.xRot, -2.85F - tremble);
            rightArm.zRot -= 0.75F * stretch; // outwards, now that they point up
            leftArm.zRot += 0.75F * stretch;
            body.xRot -= 0.14F * stretch;
            body.y -= 0.4F * stretch;
            head.xRot -= 0.25F * stretch;
        }
        if (nod > 0.01F) {
            float breath = Mth.sin(t * 0.08F);
            head.xRot += nod * (0.5F + 0.07F * breath) * bow;
            head.zRot += nod * 0.12F;
            body.xRot += nod * (0.12F + 0.02F * breath) * droop;
        }
        if (dance > 0.01F) {
            float beat = c.tickCount + pt, sway = Mth.sin(beat * 0.31F), hop = Math.abs(Mth.sin(beat * 0.31F));
            body.y -= 1.1F * hop * dance;
            body.zRot += 0.14F * sway * dance;
            body.yRot += 0.3F * Mth.sin(beat * 0.155F) * dance;
            head.zRot -= 0.2F * sway * dance;
            head.xRot += 0.1F * hop * dance;
            rightArm.xRot = Mth.lerp(dance, rightArm.xRot, -1.5F - 1.1F * sway);
            leftArm.xRot = Mth.lerp(dance, leftArm.xRot, -1.5F + 1.1F * sway);
            rightArm.zRot += 0.6F * Mth.cos(rightArm.xRot) * dance; // clear of the face on the way up
            leftArm.zRot -= 0.6F * Mth.cos(leftArm.xRot) * dance;
            if (rightLeg != null && leftLeg != null) {
                rightLeg.xRot -= 0.5F * Math.max(0, sway) * dance;
                leftLeg.xRot -= 0.5F * Math.max(0, -sway) * dance;
                rightLeg.y -= 0.8F * Math.max(0, sway) * dance;
                leftLeg.y -= 0.8F * Math.max(0, -sway) * dance;
            }
        }
    }

    private Vector3f toModel(Cogling c, BlockPos frame, Vec3 at) {
        return CrankPose.toModel(fromFeet(Ships.drawn(c.level(), frame, at, pt)), Mth.rotLerp(pt, c.yBodyRotO, c.yBodyRot), CoglingRenderer.SCALE * c.getScale());
    }

    /** The upper part of whatever it is: levers and the like. */
    private static Vec3 handle(Cogling c, BlockPos at) {
        VoxelShape shape = c.level().getBlockState(at).getShape(c.level(), at);
        AABB box = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
        return new Vec3(at.getX() + (box.minX + box.maxX) / 2, at.getY() + Mth.lerp(0.8, box.minY, box.maxY), at.getZ() + (box.minZ + box.maxZ) / 2);
    }

    private static final net.minecraft.world.item.ItemStack JACKHAMMER = net.coglings.ModRegistry.UPGRADES.get(net.coglings.Upgrade.JACKHAMMER).toStack();

    /** Its tool. One with a jackhammer needs no other. */
    public static net.minecraft.world.item.ItemStack held(Cogling c) { return c.tool().isEmpty() && c.specialty() == net.coglings.Specialty.JACKHAMMER ? JACKHAMMER : c.tool(); }

    /** Whether its tool is in its hand. While that hand is busy with something else, the tool hangs at its hip. */
    public boolean holdsTool(Cogling c) {
        return !held(c).isEmpty() && climb < 0.4F && Math.max(Math.max(Mth.lerp(pt, c.carryPoseO, c.carryPose), Mth.lerp(pt, c.crankPoseO, c.crankPose)), Math.max(Math.max(pose(c, Cogling.STEER), pose(c, Cogling.PULL)), Math.max(pose(c, Cogling.WATCH), pose(c, Cogling.BRACE)))) < 0.4F;
    }

    /** How far the spyglass is up. */
    public float spyglass(Cogling c) { return pose(c, Cogling.WATCH); }

    public void toEye(PoseStack ms) {
        root.translateAndRotate(ms);
        body.translateAndRotate(ms);
        head.translateAndRotate(ms);
        ms.translate(eye.x / 16F, eye.y / 16F, eye.z / 16F);
    }

    // ------------------------------------------------------------------------------------------------ where upgrades go

    public Vector3f eyeAt() { return eye; }
    /** Where the key's shaft leaves the body. */
    public Vector3f keyAt() { return keyAt; }
    /** How far back from there it goes. */
    public float keyEnd() { return keyEnd; }
    /** The height of a belt, in pixels. */
    public float waist() { return waist; }
    /** How much further out the key is behind a pack. A crate is flat, with buckles, so it needs more room than two cylinders. */
    public float keyOut(boolean crate) { return crate && !look.carriesOnTop() ? keyOut + 1 : keyOut; }
    /** What others are drawn with. */
    public static java.util.function.Function<Cogling, CoglingModel> of = c -> null;

    /** Where to take hold of someone's key in the world. The hands rock with it. */
    private static Vec3 keyOf(Cogling c, float pt, float age) {
        CoglingModel m = of.apply(c);
        if (m == null) return c.getPosition(pt).add(0, 0.45, 0);
        double px = CoglingRenderer.SCALE * c.getScale() / 16, back = m.restZ + (c.wearsPack() || c.hasFrame() ? m.keyOut + (c.wearsCrate() && !c.look().carriesOnTop() ? 1 : 0) : 0) + 2.2;
        Vec3 behind = Vec3.directionFromRotation(0, Mth.rotLerp(pt, c.yBodyRotO, c.yBodyRot)).scale(-back * px), aside = new Vec3(-behind.z, 0, behind.x).normalize();
        return c.getPosition(pt).add(behind).add(0, (m.restY + 1.3 * Mth.sin(age * 0.5F)) * px, 0).add(aside.scale(1.3 * Mth.cos(age * 0.5F) * px));
    }

    public ModelPart arm(boolean right) { return right ? rightArm : leftArm; }
    /** Everything it stands on, apart from wheels and tracks. */
    public List<ModelPart> feet() { return feet; }
    public List<ModelPart> wheels() { return wheels; }
    public List<ModelPart> tracks() { return tracks; }

    public void toTrack(PoseStack ms, int i) {
        root.translateAndRotate(ms);
        tracks.get(i).translateAndRotate(ms);
    }

    /** The boxes of a part itself, from its own origin: x, y, z from, then to. */
    public float[] bounds(ModelPart p) { return measure(p, Float.NEGATIVE_INFINITY); }

    /** The same for its boxes between two heights; all of them if there are none. */
    public float[] slice(ModelPart p, float from, float to) {
        float[] b = {99, 99, 99, -99, -99, -99};
        p.visit(new PoseStack(), (pose, path, i, cube) -> {
            if (!path.isEmpty() || cube.minY >= to || cube.maxY <= from) return;
            b[0] = Math.min(b[0], cube.minX);
            b[1] = Math.min(b[1], cube.minY);
            b[2] = Math.min(b[2], cube.minZ);
            b[3] = Math.max(b[3], cube.maxX);
            b[4] = Math.max(b[4], cube.maxY);
            b[5] = Math.max(b[5], cube.maxZ);
        });
        return b[0] > b[3] ? bounds(p) : b;
    }

    /** The same for the lowest boxes only. */
    public float[] tip(ModelPart p) { return measure(p, bounds(p)[4] - 0.75F); }

    private static float[] measure(ModelPart p, float reaching) {
        float[] b = {99, 99, 99, -99, -99, -99};
        p.visit(new PoseStack(), (pose, path, i, cube) -> {
            if (!path.isEmpty() || cube.maxY < reaching) return;
            b[0] = Math.min(b[0], cube.minX);
            b[1] = Math.min(b[1], cube.minY);
            b[2] = Math.min(b[2], cube.minZ);
            b[3] = Math.max(b[3], cube.maxX);
            b[4] = Math.max(b[4], cube.maxY);
            b[5] = Math.max(b[5], cube.maxZ);
        });
        return b;
    }


    /** The big boxes of the body at a certain height, for whatever goes round them. */
    public List<float[]> around(float height) {
        List<float[]> l = new ArrayList<>();
        if (made != null) { // the broad ones, and all others as one if they stick out
            float[] all = null;
            for (Made.Solid s : made.solids) {
                float[] b = s.at();
                if (s.region() != Made.Region.TORSO || b[1] >= height + 0.5F || b[4] <= height - 0.5F) continue;
                if (b[3] - b[0] > 5 && b[5] - b[2] > 4) l.add(b.clone());
                if (all == null) all = b.clone();
                for (int a = 0; a < 3; a++) {
                    all[a] = Math.min(all[a], b[a]);
                    all[a + 3] = Math.max(all[a + 3], b[a + 3]);
                }
            }
            if (l.isEmpty() && all != null) l.add(all);
            if (!l.isEmpty()) return l;
        }
        body.visit(new PoseStack(), (pose, path, i, cube) -> {
            if (path.isEmpty() && cube.minY < height && cube.maxY > height && cube.maxX - cube.minX > 7 && cube.maxZ - cube.minZ > 4) l.add(new float[] {cube.minX, cube.minY, cube.minZ, cube.maxX, cube.maxY, cube.maxZ});
        });
        return l;
    }

    public float[] hips() { return bounds(body); }
    /** How far round its needle goes for the speed of the crank it is at. */
    public float pace(Cogling c) {
        return c.crank() != null && c.level().getBlockEntity(c.crank()) instanceof HandCrankBlockEntity be ? Math.min(1, Math.abs(be.getGeneratedSpeed()) / net.coglings.CoglingsConfig.fastestCrank()) : 0;
    }

    public void toRoot(PoseStack ms) { root.translateAndRotate(ms); }

    public void toBody(PoseStack ms) {
        root.translateAndRotate(ms);
        body.translateAndRotate(ms);
    }

    /** The middle of the gauge on its chest, on the chest plate itself: x and y of the needle, z of the body's front. */
    public void toGauge(PoseStack ms) {
        toBody(ms);
        ms.translate(needle.x / 16F, needle.y / 16F, (made != null ? needle.z : bounds(body)[2]) / 16F);
    }

    public void toHead(PoseStack ms) {
        toBody(ms);
        head.translateAndRotate(ms);
    }

    /**
     * For what lies round the neck: turned with the head, but only so much of the way. From the head's own joint if it hangs on the head, otherwise from the body.
     * It gives way at the sides to an arm that goes up past the shoulder.
     */
    public void toNeck(PoseStack ms, boolean onHead, float yaw, float pitch) {
        toBody(ms);
        ms.translate(head.x / 16F, head.y / 16F, head.z / 16F);
        ms.mulPose(new Quaternionf().rotationZYX(head.zRot * pitch, head.yRot * yaw, head.xRot * pitch));
        float up = Mth.clamp(Math.max(Mth.cos(rightArm.xRot) < 0 ? 1 : Math.abs(Mth.sin(rightArm.xRot)), Mth.cos(leftArm.xRot) < 0 ? 1 : Math.abs(Mth.sin(leftArm.xRot))) * 2 - 1, 0, 1);
        ms.scale(1 - 0.09F * up, 1, 1);
        if (!onHead) ms.translate(-head.getInitialPose().x / 16F, -head.getInitialPose().y / 16F, -head.getInitialPose().z / 16F);
    }

    public void toArm(PoseStack ms, boolean right) {
        toBody(ms);
        arm(right).translateAndRotate(ms);
    }

    /** Into the right hand, a little above its lower end. */
    public void toHand(PoseStack ms) {
        toArm(ms, true);
        float[] a = bounds(rightArm);
        ms.translate((a[0] + a[3]) / 32F, (a[4] - 1) / 16F, (a[2] + a[5]) / 32F);
    }

    /** The outside of the right hip. */
    public void toHip(PoseStack ms) {
        toBody(ms);
        ms.translate(hip.x / 16F, hip.y / 16F, hip.z / 16F);
    }

    /** How far to the back something at the left hip has to hang to be clear of the arm, if it reaches so far to its front and its back. Never further than the body goes. */
    public float behindArm(float front, float rear) {
        ModelPart arm = arm(false);
        float[] a = slice(arm, hip.y - arm.y - 1.5F, hip.y - arm.y + 2);
        return Math.max(0, Math.min(arm.z + a[5] + 0.2F + front, Math.max(hip.z, hips()[5] + 0.9F - rear)) - hip.z);
    }

    /** The outside of the left hip: what hangs there has its back to the body at x = 0. */
    public void toLeftHip(PoseStack ms) {
        toBody(ms);
        ms.translate(-hip.x / 16F, hip.y / 16F, hip.z / 16F);
    }

    public void toFoot(PoseStack ms, int i) {
        root.translateAndRotate(ms);
        (feet.isEmpty() ? wheels : feet).get(i).translateAndRotate(ms);
    }

    /** Moves to the space between the hands, or into the crate, which is on its back or in its hands. */
    public void toLoad(PoseStack ms, boolean inCrate) {
        root.translateAndRotate(ms);
        body.translateAndRotate(ms);
        if (inCrate && packed) CrateLayer.toHeld(ms, this);
        else if (inCrate) CrateLayer.toLoad(ms, this);
        else if (climb > 0 && !flat) ms.translate(Mth.lerp(climb, 0, leftArm.x + 2.2F) / 16F, Mth.lerp(climb, handY, leftArm.y + 4.5F) / 16F, Mth.lerp(climb, handZ, -1.5F) / 16F); // under its arm
        else ms.translate(0, handY / 16F, handZ / 16F);
    }
}
