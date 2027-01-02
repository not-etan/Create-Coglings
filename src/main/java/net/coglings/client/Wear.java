package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.coglings.Coglings;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;

/**
 * What a specialty shows on a body, made to measure for one model. It sits where nothing else does: at the left hip, on the left forearm or on the shoulders.
 * All of it is put together from boxes of plain materials, so a new one needs no texture of its own.
 */
interface Wear {
    ResourceLocation SHEET = Coglings.id("textures/entity/cogling/specialties.png");
    /** Where each material begins on the sheet. In the order of tools/ArtGen.java, specialtySheet(). */
    int STEEL = 0, BRASS = 1, COPPER = 2, ANDESITE = 3, GLUE = 4, GLASS = 5, WOOD = 6, IRON = 7, LEATHER = 8, ROPE = 9, WICKER = 10, RED = 11, WHITE = 12, PAPER = 13, GOLD = 14, BLUE = 15, LAMP = 16, COAL = 17, GREEN = 18, ZINC = 19, ENDER = 20, PEARL = 21, DARK = 22;

    void draw(PoseStack ms, VertexConsumer to, int light, int over, CoglingModel m);

    /** Before it is drawn, for what turns or swings. */
    default void move(Cogling c, float pt, float age) {}

    /** A box of one material between two corners, in pixels. */
    static ModelPart.Cube box(int of, float x0, float y0, float z0, float x1, float y1, float z1) { return Fit.box(of % 4 * 16, of / 4 * 8, 3, 3, 3, x0, y0, z0, x1, y1, z1); }

    /** At the left hip, with its back to the body: x leads away from it, y down, z to its back. It hangs behind the arm, so that the one neither hides nor goes through the other. */
    static Wear atHip(ModelPart... parts) { return new AtHip(parts); }

    final class AtHip implements Wear {
        private final ModelPart[] parts;
        /** How far behind the middle of the hip, in pixels. Found out with the first body it is on. */
        private float back = -1;

        private AtHip(ModelPart... parts) { this.parts = parts; }

        @Override
        public void draw(PoseStack ms, VertexConsumer to, int light, int over, CoglingModel m) {
            if (back < 0) back = m.behindArm(reach(-1), reach(1));
            ms.pushPose();
            m.toLeftHip(ms);
            ms.translate(0, 0, back / 16);
            for (ModelPart p : parts) p.render(ms, to, light, over);
            ms.popPose();
        }

        /** How far it reaches to the front or to the back, as it hangs. */
        private float reach(int way) {
            float[] most = {0};
            for (ModelPart p : parts) p.visit(new PoseStack(), (pose, path, i, cube) -> {
                for (int k = 0; k < 8; k++) most[0] = Math.max(most[0], way * pose.pose().transformPosition(new org.joml.Vector3f(((k & 1) == 0 ? cube.minX : cube.maxX) / 16, ((k & 2) == 0 ? cube.minY : cube.maxY) / 16, ((k & 4) == 0 ? cube.minZ : cube.maxZ) / 16)).z * 16);
            });
            return most[0];
        }
    }

    /** One on each arm, the right one first. Null for an arm without. */
    static Wear onArms(ModelPart right, ModelPart left) {
        return (ms, to, light, over, m) -> {
            for (int i = 0; i < 2; i++) {
                ModelPart p = i == 0 ? right : left;
                if (p == null) continue;
                ms.pushPose();
                m.toArm(ms, i == 0);
                p.render(ms, to, light, over);
                ms.popPose();
            }
        };
    }
}
