package net.coglings.client;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.coglings.Look;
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
    public static float holdYaw(Look look) { return held(look).yaw(); }
    /** How far they are lifted for anything they carry. */
    public static float holdPitch(Look look) { return held(look).pitch(); }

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
