package net.coglings.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.client.model.geom.ModelPart;

/**
 * The paint and the glow of the eyes lie over a Cogling as sheets of their own, empty but for a few boxes.
 * Drawing the whole body once more for each of them was two thirds of the work of drawing a Cogling.
 * This is the body with only those boxes on which a sheet shows anything, moving with the real parts.
 */
public final class Patches {
    /** Whether a sheet has anything at all between these corners, which run from 0 to 1 across it. */
    public interface Sheet {
        boolean shows(float u0, float v0, float u1, float v1);
    }

    /** One part of the body with those of its boxes that show something, and the parts below it that do. */
    private record Shown(ModelPart part, ModelPart.Cube[] cubes, Shown[] children) {}

    private final ModelPart whole;
    @Nullable private final Shown root;
    /** The boxes could not be told apart, so all of them are drawn. */
    private final boolean all;
    private final int boxes, of;

    public Patches(ModelPart root, Sheet sheet) { this(root, sheet, c -> c); }

    /** @param drawn the box to draw in place of each of the body's own; null for those that are not meant */
    public Patches(ModelPart root, Sheet sheet, UnaryOperator<ModelPart.Cube> drawn) {
        whole = root;
        Map<String, List<ModelPart.Cube>> shown = new LinkedHashMap<>();
        int[] count = new int[3];
        Corners corners = new Corners();
        root.visit(new PoseStack(), (pose, path, i, own) -> {
            ModelPart.Cube cube = drawn.apply(own);
            if (cube == null) return;
            corners.clear();
            cube.compile(pose, corners, 0, 0, -1);
            count[1]++;
            count[2] += corners.faces();
            if (corners.faces() > 0 && !corners.showsOn(sheet)) return;
            shown.computeIfAbsent(path, p -> new ArrayList<>()).add(cube);
            count[0]++;
        });
        boxes = count[0];
        of = count[1];
        all = count[2] == 0 && count[1] > 0 && !swapped(root, drawn); // something stands between the boxes and whoever asks for their faces: better the whole body than none of it
        this.root = all || shown.isEmpty() ? null : build(root, "", shown);
    }

    /** Drawing the whole body instead is no use where it is on another sheet. */
    private static boolean swapped(ModelPart root, UnaryOperator<ModelPart.Cube> drawn) {
        boolean[] other = {false};
        root.visit(new PoseStack(), (pose, path, i, cube) -> other[0] |= drawn.apply(cube) != cube);
        return other[0];
    }

    private static Shown build(ModelPart part, String path, Map<String, List<ModelPart.Cube>> shown) {
        String below = path + "/";
        Set<String> names = new LinkedHashSet<>();
        for (String p : shown.keySet())
            if (p.startsWith(below)) {
                int end = p.indexOf('/', below.length());
                names.add(end < 0 ? p.substring(below.length()) : p.substring(below.length(), end));
            }
        List<Shown> children = new ArrayList<>();
        for (String name : names) children.add(build(part.getChild(name), below + name, shown));
        return new Shown(part, shown.getOrDefault(path, List.of()).toArray(ModelPart.Cube[]::new), children.toArray(Shown[]::new));
    }

    public boolean isEmpty() { return !all && root == null; }
    /** How many boxes are drawn, and how many the body has. */
    public int boxes() { return all ? of : boxes; }
    public int of() { return of; }

    /** Like drawing the whole body, parts that are hidden at the moment included, but for the boxes that would not show. */
    public void render(PoseStack ms, VertexConsumer out, int light, int overlay, int color) {
        if (all) whole.render(ms, out, light, overlay, color);
        else if (root != null) draw(root, ms, out, light, overlay, color);
    }

    private static void draw(Shown s, PoseStack ms, VertexConsumer out, int light, int overlay, int color) {
        ModelPart part = s.part;
        if (!part.visible) return;
        ms.pushPose();
        part.translateAndRotate(ms);
        if (!part.skipDraw && s.cubes.length > 0) {
            PoseStack.Pose pose = ms.last();
            for (ModelPart.Cube cube : s.cubes) cube.compile(pose, out, light, overlay, color);
        }
        for (Shown child : s.children) draw(child, ms, out, light, overlay, color);
        ms.popPose();
    }

    /** Takes the faces of one box as they are drawn and keeps only where on the sheet their corners lie. */
    private static final class Corners implements VertexConsumer {
        private float[] uv = new float[48];
        private int n;

        void clear() { n = 0; }
        int faces() { return n / 8; }

        boolean showsOn(Sheet sheet) {
            for (int i = 0; i + 8 <= n; i += 8) {
                float u0 = Math.min(Math.min(uv[i], uv[i + 2]), Math.min(uv[i + 4], uv[i + 6])), u1 = Math.max(Math.max(uv[i], uv[i + 2]), Math.max(uv[i + 4], uv[i + 6]));
                float v0 = Math.min(Math.min(uv[i + 1], uv[i + 3]), Math.min(uv[i + 5], uv[i + 7])), v1 = Math.max(Math.max(uv[i + 1], uv[i + 3]), Math.max(uv[i + 5], uv[i + 7]));
                if (sheet.shows(u0, v0, u1, v1)) return true;
            }
            return false;
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }

        @Override
        public VertexConsumer setUv(float u, float v) {
            if (n + 2 > uv.length) uv = Arrays.copyOf(uv, uv.length * 2);
            uv[n++] = u;
            uv[n++] = v;
            return this;
        }
    }

    /**
     * A sheet from its pixels, row by row, true where there is anything. A face with no width on the sheet still shows the pixels it lies between,
     * and one that reaches past the edge counts as showing, to be on the safe side.
     */
    public static Sheet sheet(boolean[] filled, int width, int height) {
        return (u0, v0, u1, v1) -> {
            if (u0 < 0 || v0 < 0 || u1 > 1 || v1 > 1) return true;
            int x0 = (int) Math.floor(u0 * width + 1e-3), x1 = (int) Math.ceil(u1 * width - 1e-3), y0 = (int) Math.floor(v0 * height + 1e-3), y1 = (int) Math.ceil(v1 * height - 1e-3);
            if (x1 <= x0) { x0--; x1 = x0 + 2; }
            if (y1 <= y0) { y0--; y1 = y0 + 2; }
            x0 = Math.max(x0, 0);
            y0 = Math.max(y0, 0);
            x1 = Math.min(x1, width);
            y1 = Math.min(y1, height);
            for (int y = y0; y < y1; y++)
                for (int x = x0; x < x1; x++) if (filled[y * width + x]) return true;
            return false;
        };
    }

    /** For a sheet that can't be read: everything is drawn, as if there were no telling. */
    public static final Sheet EVERYWHERE = (u0, v0, u1, v1) -> true;
}
