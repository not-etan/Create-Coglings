package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.coglings.Coglings;
import net.coglings.Look;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** A small enamel plate with a number or a sign beside the gauge on its chest, to tell one Cogling from the next at a glance. Chosen on the look screen. */
class BadgeLayer extends RenderLayer<Cogling, CoglingModel> {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/badges.png");
    /** The sheet: sixteen plates of 5 x 7 side by side, 8 apart. */
    static final int SHEET_W = 128, SHEET_H = 8, PLATE_W = 5, PLATE_H = 7, STEP = 8;
    /** For its first day, as long as it has no plate of its own: a white one with a red L. */
    static final ResourceLocation LEARNER = Coglings.id("textures/entity/cogling/learner.png");
    /** Model pixels per pixel of the plate. */
    private static final float SIZE = 0.4F;

    BadgeLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    /**
     * Where the plate goes. Every look has its chest built differently, so each was placed by eye.
     * On the chest: how far its middle is to the left of and below the middle of the gauge, and how far it stands off the chest, in model pixels.
     * Lying on top (the fourth number is 1): where its middle is on the body, for the low ones whose chest is behind their head.
     */
    private static float[] place(Look look) {
        String test = System.getProperty("coglings.badge"); // for placing it in pictures
        if (test != null) { String[] q = test.split(","); return new float[] {Float.parseFloat(q[0]), Float.parseFloat(q[1]), Float.parseFloat(q[2]), Float.parseFloat(q[3])}; }
        return switch (look) {
            case PADDLER -> new float[] {-1.8F, -7.86F, -2.5F, 1}; // on the deck: its chest is behind its head
            case COILER -> new float[] {0F, 2.5F, 2.08F, 0};       // below the gauge: its chest is only as wide as the gauge
            default -> new float[] {3F, 0F, 0.05F, 0};
        };
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        boolean fresh = c.badge() == 0 && c.isFresh();
        int n = fresh ? 1 : c.badge();
        if (n <= 0 || n > Cogling.BADGES || c.isInvisible() || getParentModel().covered) return;
        float[] at = getParentModel().made == null ? place(c.look()) : getParentModel().made.sizes.badge();
        ms.pushPose();
        if (at[3] == 0) {
            getParentModel().toGauge(ms);
            ms.translate(at[0] / 16F, at[1] / 16F, -at[2] / 16F);
        } else {
            getParentModel().toBody(ms);
            ms.translate(at[0] / 16F, at[1] / 16F, at[2] / 16F);
            ms.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90)); // face up, its top towards the back: read from the front, looking down
        }
        float size = at.length > 4 ? SIZE * at[4] : SIZE, w = PLATE_W * size / 32F, h = PLATE_H * size / 32F, u0 = (n - 1) * STEP / (float) SHEET_W, u1 = u0 + PLATE_W / (float) (fresh ? 8 : SHEET_W), v1 = PLATE_H / (float) SHEET_H;
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(fresh ? LEARNER : SHEET));
        PoseStack.Pose p = ms.last();
        // seen from the front, its left is on the right: the plate reads the right way round
        corner(v, p, w, -h, u1, 0, light);
        corner(v, p, -w, -h, u0, 0, light);
        corner(v, p, -w, h, u0, v1, light);
        corner(v, p, w, h, u1, v1, light);
        ms.popPose();
    }

    private static void corner(VertexConsumer v, PoseStack.Pose p, float x, float y, float u, float t, int light) {
        org.joml.Vector3f at = p.pose().transformPosition(x, y, 0, new org.joml.Vector3f()), n = p.transformNormal(0, 0, -1, new org.joml.Vector3f());
        v.addVertex(at.x, at.y, at.z, -1, u, t, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
    }
}
