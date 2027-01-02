package net.coglings.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Build;
import net.coglings.Look;
import net.coglings.Parts;
import net.coglings.Parts.Joint;
import net.coglings.Parts.Part;
import net.coglings.Parts.Slot;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** A body from parts.json: one from a part for each slot, or a complete one. It knows where its boxes are, so that whatever it wears can be made to measure. */
public final class Made {
    /** Between the side of a torso and an arm. */
    private static final float GAP = 0.45F;
    /** How far the legs of those with more than two swing. */
    private static final float STRIDE = 0.3F, CREEP = 0.17F;

    /** Which part of the body a box belongs to. */
    public enum Region { TORSO, HEAD, CAP, LEGS, RIGHT_ARM, LEFT_ARM }
    /** A box at rest, upright, seen from the origin of the body: x, y, z from, then to. */
    public record Solid(Region region, float[] at, boolean collar, float grown) {
        /** Where its upper side is drawn: some are drawn a little larger than they are. */
        float top() { return at[1] - grown; }
        public boolean covers(float x, float y) { return at[0] < x && at[3] > x && at[1] < y && at[4] > y; }
    }

    public final Look look;
    /** Where it wears things. */
    public net.coglings.client.Fit.Measured sizes;
    @Nullable public final Build build;
    public final ModelPart root;
    public final List<Solid> solids = new ArrayList<>();
    /** On the head: how far up a hat stands, its size, how far back; the middle of the right eye and half its width. */
    public final float[] hat, eye;
    final List<CoglingModel.Motion> motions = new ArrayList<>();
    /** Each box as it is on the sheets of paint and eyes, where nothing comes in several metals. */
    private final Map<ModelPart.Cube, ModelPart.Cube> flat = new IdentityHashMap<>();
    private final Map<ModelPart.Cube, Float> grown = new java.util.IdentityHashMap<>();
    private final Map<ModelPart.Cube, Slot> slots = new IdentityHashMap<>();

    /** Each box of parts.json in every metal, then as it is on the sheets of paint and eyes. All mixes share them, so one more mix costs little. */
    private static final Map<Parts.Box, ModelPart.Cube[]> CUBES = new IdentityHashMap<>();

    /** One that is still being put together. */
    private static final class Knot {
        final List<ModelPart.Cube> cubes = new ArrayList<>();
        final Map<String, Knot> children = new LinkedHashMap<>();
        PartPose pose = PartPose.ZERO;

        ModelPart finish() {
            Map<String, ModelPart> c = new LinkedHashMap<>();
            children.forEach((n, k) -> c.put(n, k.finish()));
            ModelPart p = new ModelPart(List.copyOf(cubes), c);
            p.setInitialPose(pose);
            p.loadPose(pose);
            return p;
        }
    }

    private final Knot whole = new Knot();
    private final Map<String, Knot> knots = new LinkedHashMap<>();

    /** A complete one. */
    public Made(Look look) {
        this.look = look;
        build = null;
        Part p = Parts.whole(look.getSerializedName());
        for (Joint j : p.joints()) tie(j, j.at()[0], j.at()[1], j.at()[2], null, Build.Metal.DRAWN);
        hat = p.hat();
        eye = p.eye();
        root = finish();
    }

    public Made(Build b) {
        look = Look.MIXED;
        build = b;
        Part legs = b.part(Slot.LEGS), torso = b.part(Slot.TORSO), head = b.part(Slot.HEAD), arms = b.part(Slot.ARMS);
        for (Joint j : legs.joints()) tie(j, j.at()[0], j.at()[1], j.at()[2], Slot.LEGS, b.metal(Slot.LEGS));
        for (Joint j : torso.joints()) tie(j, j.at()[0], j.name().equals("body") ? 24 - legs.fit(0) - torso.lift() : j.at()[1], j.at()[2], Slot.TORSO, b.metal(Slot.TORSO));
        for (Joint j : head.joints()) {
            boolean own = j.name().equals("head");
            tie(j, own ? 0 : j.at()[0], own ? torso.lift() - torso.fit(0) - head.fit(0) : j.at()[1], own ? 0 : j.at()[2], Slot.HEAD, b.metal(Slot.HEAD));
        }
        for (Joint j : arms.joints()) tie(j, (j.name().startsWith("right") ? -1 : 1) * (torso.fit(1) + GAP + arms.fit(0)), torso.lift() - torso.fit(2), j.at()[2], Slot.ARMS, b.metal(Slot.ARMS));
        float[] key = torso.joint("key").at();
        for (Joint j : Parts.whole("fine").joints()) tie(j, key[0], key[1], key[2], Slot.TORSO, Build.Metal.DRAWN);
        hat = head.hat();
        eye = head.eye();
        root = finish();
    }

    private void tie(Joint j, float x, float y, float z, @Nullable Slot slot, Build.Metal metal) {
        Knot k = new Knot();
        k.pose = PartPose.offsetAndRotation(x, y, z, j.turn()[0] * Mth.DEG_TO_RAD, j.turn()[1] * Mth.DEG_TO_RAD, j.turn()[2] * Mth.DEG_TO_RAD);
        boolean key = j.name().endsWith("key");
        int sheets = Build.Metal.ALL.size();
        for (Parts.Box b : j.boxes()) {
            ModelPart.Cube[] all = CUBES.computeIfAbsent(b, n -> new ModelPart.Cube[sheets + 1]);
            int m = metal.ordinal();
            if (all[m] == null) all[m] = cube(b, b.v() + m * Parts.HEIGHT, sheets * Parts.HEIGHT);
            if (all[sheets] == null) all[sheets] = cube(b, b.v(), Parts.HEIGHT);
            ModelPart.Cube c = all[m];
            k.cubes.add(c);
            grown.put(c, b.gy());
            flat.put(c, all[sheets]);
            if (slot != null) slots.put(c, slot);
        }
        for (Parts.Spin s : j.spins()) motions.add(new CoglingModel.Motion(j.name(), s.key() ? CoglingModel.Drive.KEY : CoglingModel.Drive.WALK, s.axis(), s.k(), 0));
        (j.parent() == null ? whole : knots.get(j.parent())).children.put(j.name(), k);
        knots.put(j.name(), k);
    }

    private static ModelPart.Cube cube(Parts.Box b, int v, int height) {
        return new ModelPart.Cube(b.u(), v, b.x(), b.y(), b.z(), b.w(), b.h(), b.d(), b.gx(), b.gy(), b.gz(), false, Parts.WIDTH, height, EnumSet.allOf(Direction.class));
    }

    private ModelPart finish() {
        // four legs and more: half of them step while the others stand
        List<String> many = whole.children.keySet().stream().filter(n -> n.startsWith("leg_")).toList();
        for (int i = 0; i < many.size(); i++) {
            String n = many.get(i);
            boolean bent = knots.containsKey(n + "_thigh"), left = n.charAt(4) == 'l' || n.endsWith("l"); // bent ones reach out to the side and go to and fro
            int along = (int) many.subList(0, i).stream().filter(m -> (m.charAt(4) == 'l' || m.endsWith("l")) == left).count();
            motions.add(new CoglingModel.Motion(n, CoglingModel.Drive.SWING, bent ? 'y' : 'x', bent ? left ? -CREEP : CREEP : STRIDE, (along + (left ? 1 : 0)) % 2 * Mth.PI));
        }
        ModelPart r = whole.finish();
        ModelPart body = r.getChild("body");
        Vector3f v = new Vector3f();
        r.visit(new PoseStack(), (pose, path, i, cube) -> {
            if (path.contains("key") || path.contains("needle")) return;
            float[] at = {99, 99, 99, -99, -99, -99};
            for (int k = 0; k < 8; k++) {
                pose.pose().transformPosition((k & 1) == 0 ? cube.minX / 16 : cube.maxX / 16, (k & 2) == 0 ? cube.minY / 16 : cube.maxY / 16, (k & 4) == 0 ? cube.minZ / 16 : cube.maxZ / 16, v);
                float[] p = {16 * v.x - body.x, 16 * v.y - body.y, 16 * v.z - body.z};
                for (int a = 0; a < 3; a++) {
                    at[a] = Math.min(at[a], p[a]);
                    at[a + 3] = Math.max(at[a + 3], p[a]);
                }
            }
            solids.add(new Solid(path.contains("/cap") ? Region.CAP : path.contains("/head") ? Region.HEAD : path.contains("right_arm") ? Region.RIGHT_ARM : path.contains("left_arm") ? Region.LEFT_ARM : path.startsWith("/body") ? Region.TORSO : Region.LEGS, at, path.contains("/collar") || path.contains("/neckband"), grown.getOrDefault(cube, 0F)));
        });
        return r;
    }

    /** The box as the sheets of paint and eyes have it; null if it is in another slot. Without a slot every box is meant. */
    @Nullable public ModelPart.Cube flat(ModelPart.Cube c, @Nullable Slot only) { return only == null || slots.get(c) == only ? flat.get(c) : null; }

    /** The edge of what is in a window of the torso, looking from the front (the smallest z) or from behind (the largest); what there is if nothing is. */
    public float surface(boolean front, float x, float wide, float top, float low, float otherwise) {
        float z = Float.NaN;
        for (Solid s : solids) {
            if (s.region != Region.TORSO || s.at[0] >= x + wide || s.at[3] <= x - wide || s.at[1] >= low || s.at[4] <= top) continue;
            float e = s.at[front ? 2 : 5];
            z = Float.isNaN(z) ? e : front ? Math.min(z, e) : Math.max(z, e);
        }
        return Float.isNaN(z) ? otherwise : z;
    }

    /**
     * The room round the top of the torso, without a collar of its own: half the width, how far to the front and the back, how much the corners can be cut, and where it starts.
     * At least as wide as the heads that sit on it.
     */
    public float[] neck(float high) {
        Part torso = build == null ? null : build.part(Slot.TORSO);
        float rest = torso == null ? root.getChild("body").getChild("head").y : torso.lift() - torso.fit(0), top = rest, side = 4.75F, front = 4.35F, back = 4.05F, cut = 2.4F;
        List<Solid> near = solids.stream().filter(s -> s.region == Region.TORSO && !s.collar && s.at[1] < rest + high - 0.1F && s.at[4] > rest + 0.1F).toList();
        for (Solid s : near) {
            side = Math.max(side, Math.max(-s.at[0], s.at[3]));
            front = Math.max(front, -s.at[2]);
            back = Math.max(back, s.at[5]);
            if (s.at[3] - s.at[0] > 7.2F) top = Math.min(top, Math.max(s.top(), top - 0.3F) - 0.25F); // not in one plane with its shoulders
        }
        for (int i = 0; i < 4; i++) for (Solid s : near) if (Math.abs(s.top() - top) < 0.12F) top = s.top() - 0.15F; // nor with anything else
        side += 0.25F;
        front += 0.25F;
        back += 0.25F;
        for (Solid s : near) cut = Math.min(cut, side - Math.max(-s.at[0], s.at[3]) + Math.min(front + s.at[2], back - s.at[5]) - 0.2F);
        return new float[] {side, front, back, Math.max(0.3F, cut), top};
    }

    /** The front of the torso at one point, NaN where there is nothing. */
    public float front(float x, float y) {
        float z = Float.NaN;
        for (Solid s : solids) if (s.region == Region.TORSO && s.covers(x, y) && !(z <= s.at[2])) z = s.at[2];
        return z;
    }
}
