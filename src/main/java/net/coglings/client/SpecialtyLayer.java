package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** One small thing that tells a specialist from the others of its trade: on its left forearm, on its shoulders, or at its left hip. */
class SpecialtyLayer extends RenderLayer<Cogling, CoglingModel> {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/specialties.png");
    /** Where each material begins on the sheet. */
    private static final int STEEL = 0, BRASS = 16, COPPER = 32, ANDESITE = 48, GLUE = 64, GLASS = 80, WOOD = 96;
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    SpecialtyLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    record Fitted(ModelPart shield, ModelPart[] horns, ModelPart[] fins, ModelPart tube, ModelPart funnel, ModelPart pot) {}

    private static ModelPart.Cube box(int of, float x0, float y0, float z0, float x1, float y1, float z1) { return Fit.box(of % 64, of / 64 * 8, 3, 3, 3, x0, y0, z0, x1, y1, z1); }

    static Fitted fit(CoglingModel m) {
        // the shield: on the outside of the left forearm, its middle where the arm is straight
        float[] left = m.bounds(m.arm(false));
        float long_ = left[4] - left[1], mid = left[1] + long_ * 0.66F, r = 2.7F;
        float[] at = m.made == null ? left : m.slice(m.arm(false), mid - 0.8F, mid + 0.8F);
        float out = at[3] + 0.1F, z = (at[2] + at[5]) / 2;
        ModelPart shield = Fit.part(Fit.box(0, 16, 1, 8, 8, out, mid - r, z - r, out + 0.45F, mid + r, z + r, Direction.WEST, Direction.EAST), box(STEEL, out - 0.05F, mid - 0.36F * r, z - r + 0.05F, out + 0.4F, mid + 0.36F * r, z + r - 0.05F), box(STEEL, out - 0.04F, mid - r + 0.05F, z - 0.36F * r, out + 0.41F, mid + r - 0.05F, z + 0.36F * r),
            box(STEEL, out + 0.3F, mid - 0.7F, z - 0.7F, out + 0.85F, mid + 0.7F, z + 0.7F));

        ModelPart[] horns = new ModelPart[2], fins = new ModelPart[2];
        for (int i = 0; i < 2; i++) {
            float d = i == 0 ? -1 : 1;
            float[] a = m.bounds(m.arm(i == 0));
            float up = a[1];
            float[] s = m.made == null ? a : m.slice(m.arm(i == 0), up, up + 1.6F);
            float x = (s[0] + s[3]) / 2 + d * 0.25F, front = s[2] - 0.4F;
            // a horn on the front of each shoulder plate, bent upwards
            horns[i] = Fit.part(box(STEEL, x - 0.6F, up - 0.2F, front - 1.1F, x + 0.6F, up + 1, front + 0.1F), box(STEEL, x - 0.42F, up - 0.75F, front - 2, x + 0.42F, up + 0.25F, front - 0.9F), box(STEEL, x - 0.24F, up - 1.4F, front - 2.55F, x + 0.24F, up - 0.4F, front - 1.75F));
            // two blades on the outside of each forearm
            float y = up + (a[4] - up) * 0.62F;
            float[] w = m.made == null ? a : m.slice(m.arm(i == 0), y - 0.8F, y + 0.8F);
            float from = d < 0 ? w[0] : w[3], c = (w[2] + w[5]) / 2;
            fins[i] = Fit.part(side(BRASS, d, from - 0.1F * d, 0.35F, y - 1, y + 1, c - 0.9F, c + 0.9F), side(STEEL, d, from, 2.3F, y - 0.75F, y + 0.75F, c - 0.17F, c + 0.17F), side(STEEL, d, from, 3.1F, y - 0.35F, y + 0.35F, c - 0.16F, c + 0.16F));
        }

        // at the left hip, with its back to the body: a length of pipe, a funnel, a jar
        ModelPart tube = Fit.part(box(BRASS, 0.15F, -0.75F, -3.4F, 1.65F, 0.75F, 3.4F), box(COPPER, -0.05F, -0.95F, -2.6F, 1.85F, 0.95F, -1.8F), box(COPPER, -0.05F, -0.95F, 1.6F, 1.85F, 0.95F, 2.4F), box(STEEL, 1.4F, -1.3F, -1.1F, 2.1F, -0.6F, 1.1F));
        ModelPart funnel = Fit.part(box(BRASS, 0.3F, -0.6F, -2, 1.5F, 0.6F, -0.6F), box(ANDESITE, 0.15F, -0.9F, -0.7F, 1.95F, 0.9F, 0.5F), box(ANDESITE, 0.05F, -1.3F, 0.4F, 2.45F, 1.3F, 1.4F), box(COPPER, -0.05F, -1.7F, 1.3F, 2.9F, 1.7F, 2));
        ModelPart pot = Fit.part(box(GLUE, 0.25F, -0.4F, -0.9F, 2.05F, 1.7F, 0.9F), box(GLASS, 0.14F, -0.85F, -1.01F, 2.16F, 0, 1.01F), box(BRASS, 0, -1.3F, -1.15F, 2.3F, -0.75F, 1.15F), box(WOOD, 1, -2.6F, -0.2F, 1.4F, -1.2F, 0.2F), box(BRASS, 0, 1.55F, -1.05F, 2.2F, 1.95F, 1.05F));
        tube.xRot = -0.9F;
        funnel.xRot = -1.1F;
        return new Fitted(shield, horns, fins, tube, funnel, pot);
    }

    /** A box that sticks out so far from one side of an arm. */
    private static ModelPart.Cube side(int of, float d, float from, float out, float y0, float y1, float z0, float z1) { return box(of, Math.min(from, from + d * out), y0, z0, Math.max(from, from + d * out), y1, z1); }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        Specialty s = c.specialty();
        if (s == null || c.isInvisible() || m.covered) return;
        draw(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, LivingEntityRenderer.getOverlayCoords(c, 0), m, fitted.computeIfAbsent(m, SpecialtyLayer::fit), s);
    }

    private static void draw(PoseStack ms, VertexConsumer to, int light, int over, CoglingModel m, Fitted f, Specialty s) {
        switch (s) {
            case BULWARK -> { ms.pushPose(); m.toArm(ms, false); f.shield.render(ms, to, light, over); ms.popPose(); }
            case RAM_PLATE, WHIRLIGIG -> { for (int i = 0; i < 2; i++) { ms.pushPose(); m.toArm(ms, i == 0); (s == Specialty.RAM_PLATE ? f.horns : f.fins)[i].render(ms, to, light, over); ms.popPose(); } }
            case LONG_BARREL, WIDE_BARREL, GLUE_POT -> { ms.pushPose(); m.toLeftHip(ms); (s == Specialty.LONG_BARREL ? f.tube : s == Specialty.WIDE_BARREL ? f.funnel : f.pot).render(ms, to, light, over); ms.popPose(); }
        }
    }
}
