package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Duck and cover: while a creeper is close, a Cogling that is no guard has a cardboard box over itself and looks out of the slot. A nod to Create's cardboard armour.
 * Nothing but a picture: it goes on with its work underneath, and the box keeps nothing from it.
 */
public class BoxLayer extends RenderLayer<Cogling, CoglingModel> {
    private static final float TALL = 1.07F;
    private static final ResourceLocation BOX = Coglings.id("textures/entity/cogling/box.png");
    /** One block, standing on the ground with its middle at the origin. */
    private static final ModelPart CUBE = new ModelPart(List.of(new ModelPart.Cube(0, 0, -8, -16, -8, 16, 16, 16, 0, 0, 0, false, 64, 32, EnumSet.allOf(Direction.class))), Map.of());

    BoxLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    /** How far it is down, from 0 to 1. There is no room for one in a driver's seat, and it would not last long in the water. */
    public static float down(Cogling c, float pt) {
        float down = c.isPassenger() ? 0 : Mth.lerp(pt, c.boxedO, c.boxed) * (1 - Mth.lerp(pt, c.poseO[Cogling.SWIM], c.pose[Cogling.SWIM]));
        return down < 0.02F ? 0 : down;
    }

    private static float ease(Cogling c, float pt) { float up = 1 - down(c, pt); return 1 - up * up; }

    /** Its width in blocks of the model, like everything here. */
    public static float wide(Cogling c, float pt) { return (c.getBbWidth() / c.getScale() + 0.3F) * (0.8F + 0.2F * ease(c, pt)); }

    /** A little taller than a block, and lower under a low ceiling. */
    private static float high(Cogling c, float pt) { return Mth.lerp(c.headroom.low(pt), TALL, Math.min(TALL, c.headroom.roof() / (CoglingRenderer.SCALE * c.getScale()) - 0.03F)); }

    /** Lifted off the ground to walk, so that the feet show. */
    private static float walk(Cogling c, float pt, float amount) { return Math.min(1, 1.5F * amount) * (1 - c.headroom.low(pt)); }

    /** The height of its lower edge: it comes down from above. */
    private static float foot(Cogling c, float pt, float swing, float amount) { return (1 - ease(c, pt)) * 0.9F * TALL + walk(c, pt, amount) * (0.19F + 0.03F * Math.abs(Mth.sin(swing * 0.66F))); }

    /** The height of its lid. */
    public static float lid(Cogling c, float pt, float swing, float amount) { return foot(c, pt, swing, amount) + high(c, pt); }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        if (c.isInvisible() || down(c, pt) == 0) return;
        float wide = wide(c, pt);
        ms.pushPose();
        ms.translate(0, 1.5F - foot(c, pt, swing, amount), 0); // the ground under its feet, in a model that hangs head down
        ms.mulPose(Axis.ZP.rotation(0.05F * walk(c, pt, amount) * Mth.sin(swing * 0.66F)));
        ms.scale(wide, high(c, pt), wide);
        CUBE.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(BOX)), light, OverlayTexture.NO_OVERLAY);
        ms.popPose();
    }
}
