package net.coglings.client;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import net.coglings.Look;
import net.coglings.client.model.CoglingModel;
import net.coglings.client.model.Made;
import net.coglings.client.model.Made.Region;
import net.coglings.client.model.Made.Solid;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

/**
 * Where each look wears its things, in pixels of the body's own space: x to its left, y down, z to its back.
 * The pack is a pair of upright cylinders; the key's shaft runs out between them, and the key turns behind them.
 */
public record Fit(Pack pack, Spot strap, Spot pins, float pinSize, Spot pocket, Spot box, float boxHeight, int side) {
    /** The pack: where the cylinders stand (y, z), how far each is from the middle, how thick and how high, how far they lean back, and the height of the belt. On top of a shell there are no straps. */
    record Pack(float y, float z, float x, float r, float h, float lean, float belt, boolean straps) {}
    /** The middle of the upper edge on the side where it touches the body. Turned by yaw, in radians. */
    record Spot(float x, float y, float z, float yaw) {
        Spot(double x, double y, double z) { this((float) x, (float) y, (float) z, 0); }
    }

    /** The crate of the Cargo Frame: the middle of its floor (y, z), its size, and how far above its rim the middle of the load is. */
    record Crate(float y, float z, float w, float h, float d, float load) {}

    static Crate crate(Look look) {
        if (look == Look.SCUTTLER) return new Crate(-3.55F, 5.55F, 8.6F, 3.2F, 3.9F, -1.2F); // a low one on top of its shell
        if (look == Look.PADDLER) return new Crate(-7.75F, 1.7F, 8, 3.2F, 3.9F, -1.2F);
        if (look == Look.CRAWLER) return new Crate(-7.65F, 5.6F, 8.6F, 3.2F, 3.9F, -1.2F);
        Pack p = of(look).pack();
        return new Crate(p.y(), p.z(), 8.2F, 5.8F, 3.3F, 0.9F);
    }

    /** The same crate in its hands, when its back is taken: the middle of its floor, its size, and how far the arms turn inwards and up to hold it. */
    record Held(float y, float z, float w, float h, float d, float yaw, float pitch) {
        Held(float y, float z, float w, float h, float d, float yaw) { this(y, z, w, h, d, yaw, -1.2F); }
    }

    static Held held(Look look) {
        return switch (look) {
            case KETTLE -> new Held(-1.6F, -6.9F, 8, 3.6F, 3.8F, 0.1F);
            case MANTEL -> new Held(-2, -6.3F, 7.5F, 3.6F, 3.8F, 0);
            case UNICOG -> new Held(-4.75F, -6.3F, 7.8F, 3.4F, 3.8F, 0);
            case SCUTTLER -> new Held(-1.3F, -8.8F, 8, 3, 3.6F, 0.2F); // above its eyes
            case TRUNDLER -> new Held(-4, -6.9F, 8, 3.4F, 3.8F, 0.2F);
            case DIVER -> new Held(-0.3F, -6.4F, 8, 3.4F, 3.8F, 0.2F);
            case PADDLER -> new Held(-7.7F, -9.4F, 8, 3, 3.6F, 0.2F, -2.35F); // over its head
            case COILER -> new Held(-1.6F, -11.4F, 8, 3.2F, 3.6F, 0.2F, -1); // under its chin
            case CRAWLER -> new Held(-1, -12.9F, 8, 3.2F, 3.6F, 0.35F);
            default -> new Held(-1.7F, -6.2F, 6.9F, 3.6F, 3.8F, 0);
        };
    }

    /** How far its arms turn inwards around a crate. */
    public static float holdYaw(CoglingModel m) { return held(m).yaw(); }
    /** How far they are lifted for anything they carry. */
    public static float holdPitch(CoglingModel m) { return held(m).pitch(); }

    /** The middle of its right eye. */
    public static org.joml.Vector3f eye(Look look) { return new org.joml.Vector3f(lens(look).x(), lens(look).y(), lens(look).z()); }

    /** A tyre: on which wheel, half its width, from where to where the rubber goes, how far out the lugs are, how many. */
    record Tyre(int wheel, float half, float in, float out, float lug, int lugs) {}

    static List<Tyre> tyres(Look look) {
        return switch (look) {
            case UNICOG -> List.of(new Tyre(0, 2.35F, 3.9F, 4.98F, 5.25F, 12));
            case PADDLER -> List.of(new Tyre(0, 1.7F, 3.35F, 4.25F, 4.5F, 12), new Tyre(1, 1.7F, 3.35F, 4.25F, 4.5F, 12), new Tyre(2, 1.15F, 1, 1.56F, 1.66F, 8));
            case CRAWLER -> java.util.stream.IntStream.range(0, 6).mapToObj(i -> new Tyre(i, 0.75F, 1.6F, 2.3F, 2.5F, 10)).toList();
            default -> List.of();
        };
    }

    /** A belt round rollers of one size: half its width, their radius, how many bars it has, and where they are {down, back}: along the ground to the back, then over the top. */
    record Track(float half, float r, int bars, float[]... at) {
        float side(int i) { return (float) Math.hypot(at[(i + 1) % at.length][0] - at[i][0], at[(i + 1) % at.length][1] - at[i][1]); }
        /** The direction of a side: 0 along the ground to the back, a half turn over the top to the front. */
        float turn(int i) {
            float a = (float) Math.atan2(at[i][0] - at[(i + 1) % at.length][0], at[(i + 1) % at.length][1] - at[i][1]);
            return a < -0.001F ? a + (float) Math.PI * 2 : a;
        }
        float round() {
            float all = 2 * (float) Math.PI * r;
            for (int i = 0; i < at.length; i++) all += side(i);
            return all;
        }
        /** Down, back and turn of a place on it, so far from where the ground side begins. */
        float[] place(float s) {
            for (int i = 0; i < at.length; i++) {
                float long_ = side(i), a = turn(i), sin = (float) Math.sin(a), cos = (float) Math.cos(a);
                if (s < long_) return new float[] {at[i][0] + r * cos - s * sin, at[i][1] + r * sin + s * cos, a};
                s -= long_;
                float bend = (i + 1 < at.length ? turn(i + 1) : 2 * (float) Math.PI) - a;
                if (s < bend * r) {
                    float b = a + s / r;
                    float[] c = at[(i + 1) % at.length];
                    return new float[] {c[0] + r * (float) Math.cos(b), c[1] + r * (float) Math.sin(b), b};
                }
                s -= bend * r;
            }
            return new float[] {at[0][0] + r, at[0][1], 0};
        }
    }

    @javax.annotation.Nullable
    static Track track(Look look) {
        return look == Look.TRUNDLER ? new Track(1.5F, 1.7F, 22, new float[] {0, -5}, new float[] {0, 5}, new float[] {-1.8F, 0}) : look == Look.COILER ? new Track(3.5F, 1, 24, new float[] {0, -7}, new float[] {0, 7}) : null;
    }

    /** The cogs of the Swift Gears for those on wheels: on which wheel, on which side, how far out, how large. */
    record Gear(int wheel, int side, float at, float r) {}

    static List<Gear> gears(Look look) {
        return switch (look) {
            case UNICOG -> List.of(new Gear(0, -1, 3.75F, 2.3F), new Gear(0, 1, 3.75F, 2.3F));
            case TRUNDLER -> List.of(new Gear(1, -1, 0.65F, 1.6F), new Gear(4, 1, 0.65F, 1.6F));
            case PADDLER -> List.of(new Gear(0, -1, 1.8F, 2.4F), new Gear(1, 1, 1.8F, 2.4F));
            case COILER -> List.of(new Gear(1, -1, 0.65F, 1.7F), new Gear(2, -1, 0.65F, 1.7F), new Gear(5, 1, 0.65F, 1.7F), new Gear(6, 1, 0.65F, 1.7F));
            case CRAWLER -> java.util.stream.IntStream.range(0, 6).mapToObj(i -> new Gear(i, i < 3 ? -1 : 1, 0.8F, 1.5F)).toList();
            default -> List.of();
        };
    }

    /** The Farsight Lens in front of the right eye, from the origin of the head, and how large it is. */
    static Spot lens(Look look) {
        return switch (look) { case FOREMAN -> new Spot(-2, -2.9, -4.25); case KETTLE -> new Spot(0, -2.9, -4.9); case MANTEL -> new Spot(-2.1, -4.7, -4); case UNICOG -> new Spot(-2.5, -2.25, -4.6); case SCUTTLER -> new Spot(-2.1, -3.2, -2.8); case TRUNDLER -> new Spot(-2.7, -1.6, -3.6); case DIVER -> new Spot(0, -3, -5.2); case PADDLER -> new Spot(-1.8, -3.1, -4.4); case COILER -> new Spot(-1.9, -4.7, -2.4); case CRAWLER -> new Spot(-1.9, -1.1, -2.9); default -> new Spot(-2, -3, -4.25); };
    }

    static float lensSize(Look look) { return switch (look) { case KETTLE, UNICOG, TRUNDLER -> 2; case DIVER -> 2.2F; case SCUTTLER -> 1.65F; case MANTEL, PADDLER, COILER, CRAWLER -> 1.6F; default -> 1.8F; }; }

    static Fit of(Look look) {
        return switch (look) {
            case KETTLE -> new Fit(new Pack(-0.2F, 6.05F, 2.5F, 1.65F, 6.5F, 0, -3.6F, true), new Spot(-3.3, -5.9, -4), new Spot(3.3, -6.1, -4), 1, new Spot(-2.7, -1.9, -4.35), new Spot(5, -6, 3.1), 3.2F, 1);
            case MANTEL -> new Fit(new Pack(-0.3F, 5.05F, 2.5F, 1.65F, 6.5F, 0, -2.5F, true), new Spot(-3.1, -5.7, -4), new Spot(3.1, -5.8, -4), 1, new Spot(-2.2, -1.9, -4), new Spot(4.6, -6.4, 3), 3.2F, 1);
            case UNICOG -> new Fit(new Pack(-4, 5.6F, 2.5F, 1.65F, 6.4F, 0, -4.2F, true), new Spot(-3.3, -9, -3), new Spot(3.3, -9.1, -3), 1, new Spot(-1.7, -4.7, -5.65), new Spot(4.8, -9, 3), 3.2F, 1);
            case SCUTTLER -> new Fit(new Pack(-3.6F, 5.6F, 2.1F, 1.65F, 5.2F, -0.18F, 0, false), new Spot(-3.4, -3.5, -5), new Spot(6, -2.6, -1.4), 0.95F, new Spot(7.05F, -1, -1.5F, 1.5708F), new Spot(6.1, -4.1, 0.8), 2.5F, 1);
            case TRUNDLER -> new Fit(new Pack(-0.6F, 7.2F, 2.5F, 1.65F, 6.4F, 0, -4.1F, true), new Spot(-3.15, -6.6, -4), new Spot(3.1, -6.7, -4), 1, new Spot(-3, -2.9, -4.2), new Spot(4.7, -7.2, 2.6), 3.2F, 1);
            case DIVER -> new Fit(new Pack(0.4F, 6, 2.5F, 1.65F, 5.2F, 0, -0.8F, true), new Spot(-3.1, -3.9, -3.5), new Spot(3.1, -3.7, -3.5), 0.8F, new Spot(-3, -1.8, -3.9), new Spot(5, -3.8, 2.6), 3, 1);
            case PADDLER -> new Fit(new Pack(-7.8F, 1.7F, 2.1F, 1.65F, 5.2F, 0, 0, false), new Spot(-3, -5, -5), new Spot(3.5, -6.8, -3), 0.9F, new Spot(3.55F, -7.6F, -1.4F, 1.5708F), new Spot(3.6, -7.7, 1.5), 2.2F, 1);
            case COILER -> new Fit(new Pack(-3.4F, 8.7F, 2.3F, 1.65F, 5.2F, 0, 0, false), new Spot(-3, -5, -7), new Spot(3.2, -1.9, -2.6), 0.9F, new Spot(-3.3, -5.7, -7.4), new Spot(3.5, -6.6, -5.6), 2.5F, 1);
            case CRAWLER -> new Fit(new Pack(-7.7F, 5.6F, 2.1F, 1.65F, 5.2F, 0, 0, false), new Spot(-3, -5, -8), new Spot(4, -5.2, -2.3), 0.9F, new Spot(4.05F, -5.8F, 0, 1.5708F), new Spot(4.6, -6.7, 4.6), 2.5F, 1);
            default -> new Fit(new Pack(-0.2F, 5.05F, 2.5F, 1.65F, 6.4F, 0, -2.5F, true), new Spot(-3.15, -6.4, -3), new Spot(3.1, -6.7, -3), 1, new Spot(-2.2, -2.2, -3.4), new Spot(look == Look.OLDTIMER ? -4 : 4, -6.4, 3), 3.2F, look == Look.OLDTIMER ? -1 : 1); // clear of the big monocle
        };
    }

    // ------------------------------------------------------------------------------------------------ for those drawn from parts.json all of this is measured

    /** @param badge where the number plate goes: see {@link BadgeLayer}. @param handY and handZ the space between its hands when it carries something */
    public record Measured(Fit fit, Crate crate, Held held, Spot lens, float lensSize, List<Tyre> tyres, List<Gear> gears, @javax.annotation.Nullable Track track, float[] badge, float handY, float handZ) {
        /** How far back a pack reaches. */
        public float behind() { return fit.pack.z + fit.pack.r; }
    }

    static Fit of(CoglingModel m) { return m.made == null ? of(m.look()) : m.made.sizes.fit; }
    static Crate crate(CoglingModel m) { return m.made == null ? crate(m.look()) : m.made.sizes.crate; }
    static Held held(CoglingModel m) { return m.made == null ? held(m.look()) : m.made.sizes.held; }
    static Spot lens(CoglingModel m) { return m.made == null ? lens(m.look()) : m.made.sizes.lens; }
    static float lensSize(CoglingModel m) { return m.made == null ? lensSize(m.look()) : m.made.sizes.lensSize; }
    static List<Tyre> tyres(CoglingModel m) { return m.made == null ? tyres(m.look()) : m.made.sizes.tyres; }
    static List<Gear> gears(CoglingModel m) { return m.made == null ? gears(m.look()) : m.made.sizes.gears; }
    @javax.annotation.Nullable static Track track(CoglingModel m) { return m.made == null ? track(m.look()) : m.made.sizes.track; }

    public static Measured measure(Made made, float armLength, List<ModelPart> wheels, List<ModelPart> tracks) {
        ModelPart body = made.root.getChild("body"), head = body.getChild("head"), arm = body.getChild("left_arm"), needle = body.getChild("needle");
        float neck = -head.y, half = 0, inner = 99, legsTop = 0, face = 0;
        for (Solid s : made.solids) {
            if (s.region() == Region.TORSO && s.at()[1] < arm.y + 2 && s.at()[4] > arm.y) half = Math.max(half, s.at()[3]);
            if (s.region() == Region.LEFT_ARM) inner = Math.min(inner, s.at()[0]);
            if (s.region() == Region.TORSO) face = Math.min(face, s.at()[2]);
        }
        half = Math.min(half, 4.5F);
        // what stands on its back keeps clear of the back itself, of legs that reach up behind it, and of the head
        float back = made.surface(false, 0, 4.2F, 1 - neck, -0.4F, 3), stand = -0.2F;
        for (Solid s : made.solids) if (s.region() == Region.LEGS && s.at()[5] > back + 0.3F && Math.abs(s.at()[0] + s.at()[3]) < 8 && s.at()[1] < 0) legsTop = Math.min(legsTop, s.at()[1]);
        stand = Math.max(-3, Math.min(stand, legsTop - 0.15F));
        float r = 1.65F, high = Math.clamp(neck + stand - 1.35F, 4.2F, 6.4F), z = back + r + 0.4F;
        Pack pack = new Pack(stand, z, 2.5F, r, high, 0, Math.min(-2.5F, stand - 2.3F), true);
        // on the chest: straps from the shoulders down, pins on the left one, a pocket low on the right
        float top = 1.3F - neck, side = Math.min(3.1F, half - 0.9F);
        Spot strap = new Spot(-side, top, made.surface(true, -side, 0.7F, top, pack.belt + 0.5F, face), 0), pins = new Spot(side, top, made.surface(true, side, 0.8F, top, top + 3.5F, face), 0);
        Spot pocket = new Spot(-2.2F, -2.3F, made.surface(true, -2.2F, 1.2F, -2.4F, -0.2F, face) - 0.05F, 0), box = new Spot(Math.min(4, half), top, made.surface(false, Math.min(4, half), 1, top, top + 3.2F, back), 0);
        Fit fit = new Fit(pack, strap, pins, 1, pocket, box, 3.2F, 1);

        // in its hands
        float handY = arm.y + armLength * 0.36F + 0.4F, handZ = -armLength * 0.93F - 1.5F, wide = Math.clamp(2 * (arm.x + inner(made, arm)) - 1.1F, 5.5F, 9.5F), deep = 3.8F;
        Held held = new Held(handY + 1.7F, Math.min(handZ + 1, face - deep / 2 - 0.5F), wide, 3.6F, deep, 0);

        float[] e = made.eye;
        List<Tyre> tyres = new ArrayList<>();
        List<Gear> gears = new ArrayList<>();
        for (int i = 0; i < wheels.size(); i++) {
            ModelPart w = wheels.get(i);
            float[] all = {0, 0, 0}; // half its width, how far out it is, and the same without its teeth
            for (String n : new String[] {"", "_teeth", "_teeth2"}) measure(w, n, all);
            if (all[0] == 0 || all[0] > all[1] * 0.6F) continue; // a ball, or a ring of pieces
            gears.add(new Gear(i, w.x < 0 ? -1 : 1, all[0] + 0.1F, all[1] * 0.55F));
            if (w.x == 0) gears.add(new Gear(i, -1, all[0] + 0.1F, all[1] * 0.55F));
            if (w.getAllParts().count() > 1) tyres.add(new Tyre(i, all[0] + 0.1F, all[2] - 0.35F, all[1] - 0.02F, all[1] + 0.12F, all[1] > 3 ? 12 : 8)); // one of a single piece is of rubber already
        }
        Track track = null;
        if (!tracks.isEmpty() && made.build != null && made.build.part(net.coglings.Parts.Slot.LEGS).id().equals("treads")) track = new Track(1.5F, 1.9F, 18, new float[] {-0.18F, -3.15F}, new float[] {-0.18F, 3.15F});
        return new Measured(fit, new Crate(pack.y, pack.z, 8.2F, Math.min(5.8F, high - 0.6F), 3.3F, 0.9F), held, new Spot(e[0], e[1], e[2] + 0.05F), Math.clamp(e[3] + 0.4F, 1.4F, 2.4F), tyres, gears, track, plate(made, needle), handY, handZ);
    }

    /** How far the inner side of a left arm is from its middle, below the shoulder. */
    private static float inner(Made made, ModelPart arm) {
        float in = 0;
        for (Solid s : made.solids) if (s.region() == Region.LEFT_ARM && s.at()[4] > arm.y + 4) in = Math.min(in, s.at()[0] - arm.x);
        return in;
    }

    private static void measure(ModelPart wheel, String part, float[] all) {
        ModelPart[] of = {part.isEmpty() ? wheel : null};
        for (String n : new String[] {"wheel", "wheel_right", "wheel_left", "wheel_r1", "wheel_r2", "wheel_l1", "wheel_l2"}) if (!part.isEmpty() && wheel.hasChild(n + part)) of[0] = wheel.getChild(n + part);
        if (of[0] == null) return;
        boolean own = part.isEmpty();
        of[0].visit(new com.mojang.blaze3d.vertex.PoseStack(), (pose, path, i, c) -> {
            if (!path.isEmpty()) return;
            float out = Math.max(Math.max(-c.minY, c.maxY), Math.max(-c.minZ, c.maxZ));
            all[0] = Math.max(all[0], Math.max(-c.minX, c.maxX));
            all[1] = Math.max(all[1], out);
            if (own) all[2] = Math.max(all[2], out);
        });
    }

    /** Half the width and height of a number plate, how much of it may be taken off where there is little room, and how far it keeps from the gauge and from every edge. */
    private static final float PLATE_W = 1, PLATE_H = 1.4F, CLEAR = 0.1F;
    private static final float[] PLATE_SIZES = {1, 0.9F, 0.8F, 0.7F, 0.6F, 0.5F};

    /**
     * The number plate goes where the chest is flat and nothing is in front of it: beside the gauge on the left first, then wherever there is room, a little smaller if need be.
     * It never lies over the gauge or an edge of the body. On a round or ribbed body it is held on one side only, if there is nothing flat.
     */
    private static float[] plate(Made made, ModelPart needle) {
        float gx0 = -2, gx1 = 2, gy0 = -2, gy1 = 2, neck = 99;
        for (Solid s : made.solids) if (s.region() == Region.TORSO) {
            neck = Math.min(neck, s.at()[1] - needle.y);
            if (!s.covers(needle.x, needle.y) || s.at()[3] - s.at()[0] > 6 || s.at()[4] - s.at()[1] > 6 || Math.abs(s.at()[2] - needle.z) > 1) continue; // part of the gauge
            gx0 = Math.min(gx0, s.at()[0] - needle.x);
            gx1 = Math.max(gx1, s.at()[3] - needle.x);
            gy0 = Math.min(gy0, s.at()[1] - needle.y);
            gy1 = Math.max(gy1, s.at()[4] - needle.y);
        }
        float[] best = {3, 0, 0.05F, 0, 0.9F};
        float least = 99;
        for (float size : PLATE_SIZES) for (int i = -18; i <= 18; i++) for (int k = -16; k <= 24; k++) {
            float x = i / 4F, y = k / 4F, w = PLATE_W * size, h = PLATE_H * size;
            if (x + w + CLEAR > gx0 + 0.001F && x - w - CLEAR < gx1 - 0.001F && y + h + CLEAR > gy0 + 0.001F && y - h - CLEAR < gy1 - 0.001F) continue;
            float cost = 9 * (1 - size) + 0.15F * (Math.abs(x - 3) + Math.abs(y)) + (x < 0 ? 0.3F : 0) + Math.max(0, neck + 1.6F - y + h) * 1.5F; // in the shade of the chin, and the neck gear hangs down there
            if (cost >= least) continue;
            float rough = rough(made, needle.x + x, needle.y + y, w, h);
            if (near(made, needle.x + x, needle.y + y, w, h) > needle.z + 2.2F) rough += 3; // far back under the belly nobody sees it
            if (Float.isNaN(rough) || cost + rough >= least) continue;
            least = cost + rough;
            best = new float[] {x, y, needle.z - near(made, needle.x + x, needle.y + y, w, h) + 0.06F, 0, size};
        }
        return best;
    }

    private static boolean overlaps(Solid s, float x, float y, float w, float h) { return s.at()[0] < x + w && s.at()[3] > x - w && s.at()[1] < y + h && s.at()[4] > y - h; }

    /** What stands out farthest behind a plate. */
    private static float near(Made made, float x, float y, float w, float h) {
        float near = 99;
        for (Solid s : made.solids) if (s.region() == Region.TORSO && overlaps(s, x, y, w, h)) near = Math.min(near, s.at()[2] - s.grown());
        return near;
    }

    /** The front of the torso at one point as it is drawn, NaN where there is nothing. */
    private static float front(Made made, float x, float y) {
        float z = Float.NaN;
        for (Solid s : made.solids) if (s.region() == Region.TORSO && s.covers(x, y) && !(z <= s.at()[2] - s.grown())) z = s.at()[2] - s.grown();
        return z;
    }

    /** How badly a plate would lie here: 0 on something flat. NaN if it can't be here at all. */
    private static float rough(Made made, float x, float y, float w, float h) {
        float near = near(made, x, y, w, h);
        if (near == 99) return Float.NaN;
        for (Solid s : made.solids) if (s.region() != Region.TORSO && s.at()[2] - s.grown() < near && overlaps(s, x, y, w + CLEAR, h + CLEAR)) return Float.NaN; // hidden by the legs, or under the chin
        int held = 0, left = 0, right = 0;
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) {
            float z = front(made, x + i / 2F * (w + CLEAR - 0.01F), y + k / 2F * (h + CLEAR - 0.01F));
            if (Float.isNaN(z)) return Float.NaN; // over the edge
            if (z > near + 0.35F) continue;
            held++;
            if (i == -2) left++;
            if (i == 2) right++;
        }
        float eaves = Math.min(near, near(made, x, y - h - 0.5F, w, 0.5F)); // seen from above, whatever stands out over it covers it
        return Math.max(0, near - eaves - 0.3F) * 2 + 4 * (1 - held / 25F) + (left < 3 || right < 3 ? 3 : 0);
    }

    /** A box with a picture of w by h by d pixels, stretched to any size. Without any sides named it has all of them. */
    static ModelPart.Cube box(int u, int v, int w, int h, int d, float x0, float y0, float z0, float x1, float y1, float z1, Direction... sides) {
        float gx = (x1 - x0 - w) / 2, gy = (y1 - y0 - h) / 2, gz = (z1 - z0 - d) / 2;
        return new ModelPart.Cube(u, v, x0 + gx, y0 + gy, z0 + gz, w, h, d, gx, gy, gz, false, 64, 64, sides.length == 0 ? EnumSet.allOf(Direction.class) : EnumSet.copyOf(List.of(sides)));
    }

    /** Something round that stands upright, from height y0 down to y1: two boxes, crosswise. */
    static void round(List<ModelPart.Cube> to, int u, int v, float x, float y0, float y1, float r) {
        float s = r * 0.66F;
        to.add(box(u, v, 1, 3, 3, x - r, y0, -s, x + r, y1, s));
        to.add(box(u, v, 1, 3, 3, x - s, y0 + 0.04F, -r, x + s, y1 - 0.04F, r));
    }

    static ModelPart part(List<ModelPart.Cube> cubes) { return new ModelPart(cubes, Map.of()); }
    static ModelPart part(ModelPart.Cube... cubes) { return part(List.of(cubes)); }
}
