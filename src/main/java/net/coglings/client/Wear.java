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

    /** At the left hip, with its back to the body: x leads away from it, y down, z to its back. */
    static Wear atHip(ModelPart... parts) { return (ms, to, light, over, m) -> { ms.pushPose(); m.toLeftHip(ms); for (ModelPart p : parts) p.render(ms, to, light, over); ms.popPose(); }; }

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
