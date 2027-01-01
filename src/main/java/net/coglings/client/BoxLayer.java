package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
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
    private static final ResourceLocation BOX = Coglings.id("textures/entity/cogling/box.png");
    /** One block, standing on the ground with its middle at the origin. */
    private static final ModelPart CUBE = new ModelPart(List.of(new ModelPart.Cube(0, 0, -8, -16, -8, 16, 16, 16, 0, 0, 0, false, 64, 32, EnumSet.allOf(Direction.class))), Map.of());

    BoxLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        float down = Mth.lerp(pt, c.boxedO, c.boxed);
        if (down < 0.02F || c.isInvisible() || c.isPassenger()) return; // there is no room for one in a driver's seat
        float ease = 1 - (1 - down) * (1 - down), wide = c.getBbWidth() + 0.3F, high = c.getBbHeight() + 0.12F;
        ms.pushPose();
        ms.translate(0, 1.501F - (1 - ease) * 0.9F * high, 0); // the ground under its feet, in a model that hangs head down; it comes down from above
        ms.scale(wide * (0.8F + 0.2F * ease), high, wide * (0.8F + 0.2F * ease));
        CUBE.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(BOX)), light, OverlayTexture.NO_OVERLAY);
        ms.popPose();
    }
}
