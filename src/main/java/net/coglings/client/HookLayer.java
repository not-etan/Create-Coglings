package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.coglings.Look;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;

/**
 * Wheels and tracks can't climb a ladder, so those who have them fold out climbing hooks: rods that slide in and out of sleeves under the chassis, each with a claw.
 * They take turns like hands do. On the ground nothing of them is to be seen.
 */
class HookLayer extends RenderLayer<Cogling, CoglingModel> {
    private static final int BRASS = 0, COPPER = 32;
    private final ModelPart sleeve = Fit.part(Fit.box(COPPER, 0, 1, 3, 1, -0.75F, -0.6F, -0.75F, 0.75F, 2.2F, 0.75F));
    /** One pixel long, for stretching. */
    private final ModelPart rod = Fit.part(Fit.box(20, 22, 1, 1, 1, -0.45F, 0, -0.45F, 0.45F, 1, 0.45F));
    /** It goes over the rung from above and grips behind it. */
    private final ModelPart claw = Fit.part(Fit.box(BRASS, 0, 3, 1, 1, -1, -0.9F, -0.7F, 1, -0.1F, 0.7F), Fit.box(BRASS, 0, 1, 2, 1, -0.95F, -0.2F, -0.65F, -0.35F, 0.9F, 0.1F), Fit.box(BRASS, 0, 1, 2, 1, 0.35F, -0.2F, -0.65F, 0.95F, 0.9F, 0.1F), Fit.box(BRASS, 0, 3, 1, 1, -0.97F, 0.4F, -0.6F, 0.97F, 0.95F, 1));

    /** Where the sleeves of a look are: how far from the middle, how far above the ground (upright: in front of the middle), and where along the body, front or upper ones first. */
    private record Hooks(float x, float in, float... along) {}

    HookLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    private static Hooks of(Look look) {
        return switch (look) {
            case UNICOG -> new Hooks(3.6F, 1, 17);
            case TRUNDLER -> new Hooks(3, 3.6F, -5.2F, 6);
            case PADDLER -> new Hooks(3.4F, 4, -5.6F, 5.8F);
            case COILER -> new Hooks(5.2F, 2.4F, -4, 4.4F);
            case CRAWLER -> new Hooks(6.1F, 4.4F, -2.8F, 7.4F);
            default -> null;
        };
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        float out = m.climb();
        if (out < 0.01F || c.isInvisible()) return;
        Hooks h = of(c.look());
        if (h == null) return;
        VertexConsumer to = buf.getBuffer(RenderType.entityCutoutNoCull(UpgradeLayer.SHEET));
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        boolean flat = m.climbsFlat();
        float far = flat ? h.in + m.toRungs() : m.toRungs() - h.in;
        ms.pushPose();
        m.toRoot(ms);
        // from here on y goes to the rungs and z down along them, whichever way it climbs
        if (flat) ms.translate(0, (24 - h.in) / 16F, 0);
        else {
            ms.translate(0, 0, -h.in / 16F);
            ms.mulPose(Axis.XP.rotationDegrees(-90));
        }
        for (int i = 0; i < h.along.length; i++) for (int side = -1; side <= 1; side += 2) {
            float[] s = m.stroke(side < 0 ? i + 1 : i); // crosswise, and against the hand on the same side
            float y = Mth.lerp(out, 0.2F, far - 2.2F * s[1]), z = Mth.lerp(out, 2, -CoglingModel.REACH * s[0]);
            ms.pushPose();
            ms.translate(side * h.x / 16F, 0, m.rung(h.along[i]) / 16F);
            sleeve.xRot = rod.xRot = (float) Mth.atan2(z, y);
            rod.yScale = Mth.sqrt(y * y + z * z);
            claw.setPos(0, y, z);
            sleeve.render(ms, to, light, over);
            rod.render(ms, to, light, over);
            claw.render(ms, to, light, over);
            ms.popPose();
        }
        ms.popPose();
    }
}
