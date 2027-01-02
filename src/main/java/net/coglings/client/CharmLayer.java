package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.coglings.Look;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A tiny oil can in its hand at the tea break; and a little umbrella on a stick that comes up out of its head, or its hat, when it stands about in the rain. Its cloth takes the paint of the Cogling. */
public class CharmLayer extends RenderLayer<Cogling, CoglingModel> {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/umbrella.png");
    private static final int RED = 0xC2463A;
    private static final ModelPart STICK = part(box(48, 0, -0.5F, -6, -0.5F, 1, 6, 1), box(52, 0, -0.5F, -9, -0.5F, 1, 1, 1));
    /** In the corner of the same sheet: the can with its lid and its spout. What is up for the can is ahead of the arm that holds it. */
    private static final ModelPart CAN = part(box(0, 22, -1.5F, 1.1F, -1.5F, 3, 3, 3), box(12, 22, -0.5F, 2.1F, -2.5F, 1, 1, 1), box(18, 22, -0.5F, 3.1F, -4, 1, 1, 2));
    /** Three rings, each smaller and higher than the one below. */
    private static final ModelPart CLOTH = part(box(0, 0, -6, -6, -6, 12, 1, 12), box(0, 13, -4, -7, -4, 8, 1, 8), box(32, 13, -2, -8, -2, 4, 1, 4));

    public CharmLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    private static ModelPart part(ModelPart.Cube... cubes) { return new ModelPart(List.of(cubes), Map.of()); }

    private static ModelPart.Cube box(int u, int v, float x, float y, float z, float w, float h, float d) {
        return new ModelPart.Cube(u, v, x, y, z, w, h, d, 0, 0, 0, false, 64, 32, EnumSet.allOf(Direction.class));
    }

    /** How far the umbrella stands out over its head or hat. */
    static float tall(Cogling c, float pt) { return 9 * Mth.clamp(2 * Mth.lerp(pt, c.charm.brollyO, c.charm.brolly), 0, 1); }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        float up = Mth.lerp(pt, c.charm.brollyO, c.charm.brolly);
        CoglingModel model = getParentModel();
        float tea = Mth.lerp(pt, c.charm.teaO, c.charm.tea);
        if (tea > 0.01F && !c.isInvisible() && !model.covered && c.shownItem().isEmpty()) {
            float there = Mth.clamp(Math.min(1 - tea, tea) * 12, 0, 1);
            ms.pushPose();
            model.toHand(ms);
            ms.scale(1.2F * there, 1.2F * there, 1.2F * there);
            CAN.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, LivingEntityRenderer.getOverlayCoords(c, 0));
            ms.popPose();
        }
        if (up < 0.01F || c.isInvisible() || model.covered) return;
        Look look = c.look();
        ms.pushPose();
        if (look == Look.SCUTTLER) model.toBody(ms);
        else model.toHead(ms);
        ms.translate(0, HatLayer.peak(model) / 16F, HatLayer.back(model) / 16F);
        VertexConsumer to = buf.getBuffer(RenderType.entityCutoutNoCull(SHEET));
        int overlay = LivingEntityRenderer.getOverlayCoords(c, 0);
        float out = Mth.clamp(up * 2, 0, 1), open = Mth.clamp(up * 2 - 1, 0, 1); // first the stick comes up, then it opens
        ms.scale(1, out, 1);
        STICK.render(ms, to, light, overlay);
        ms.scale(0.25F + 0.75F * open, 1, 0.25F + 0.75F * open);
        CLOTH.render(ms, to, light, overlay, 0xFF000000 | (c.paint() == Cogling.COPPER ? RED : c.paint()));
        ms.popPose();
    }
}
