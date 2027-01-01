package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.Hat;
import net.coglings.Look;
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

/** The hats. Each is built once, standing on its brim, and put on wherever a look has the top of its head. */
public class HatLayer extends RenderLayer<Cogling, CoglingModel> {
    /** Drawn a little flatter than they are built. */
    static final float HIGH = 0.88F;
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/hats.png");
    static final Map<Hat, ModelPart> HATS = new EnumMap<>(Hat.class);

    static {
        HATS.put(Hat.STRAW, hat(box(0, 0, -5.5F, -1, -5.5F, 11, 1, 11), box(44, 0, -3, -4, -3, 6, 3, 6)));
        HATS.put(Hat.TOP, hat(box(68, 0, -4.5F, -1, -4.5F, 9, 1, 9), box(104, 0, -3, -7, -3, 6, 6, 6)));
        HATS.put(Hat.HARD, hat(box(32, 12, -4.5F, -1, -4.5F, 9, 1, 9), box(0, 12, -4, -4, -4, 8, 3, 8), box(96, 12, -1, -4.6F, -4.2F, 2, 1, 8), box(98, 34, -3.5F, -0.95F, -6, 7, 1, 2)));
        HATS.put(Hat.CAPTAIN, hat(box(0, 46, -4, -1.9F, -4, 8, 2, 8), box(28, 23, -4.5F, -3.8F, -4.5F, 9, 2, 9), box(32, 46, -3.5F, -0.9F, -5.8F, 7, 1, 2)));
        HATS.put(Hat.HELMET, hat(box(64, 23, -5, -1, -5, 10, 1, 10), box(68, 12, -3.5F, -4, -3.5F, 7, 3, 7), box(104, 23, -0.5F, -4.7F, -3, 1, 1, 6)));
        HATS.put(Hat.ENGINEER, hat(box(0, 34, -4, -2, -3.5F, 8, 2, 7), box(30, 34, -4.5F, -3.8F, -4, 9, 2, 8), box(80, 34, -3.5F, -0.9F, -5.4F, 7, 1, 2)));
    }

    HatLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    private static ModelPart hat(ModelPart.Cube... cubes) { return new ModelPart(List.of(cubes), Map.of()); }

    private static ModelPart.Cube box(int u, int v, float x, float y, float z, float w, float h, float d) {
        return new ModelPart.Cube(u, v, x, y, z, w, h, d, 0, 0, 0, false, 128, 64, EnumSet.allOf(Direction.class));
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        ModelPart hat = HATS.get(getParentModel().hat);
        if (hat == null || c.isInvisible()) return;
        Look look = c.look();
        ms.pushPose();
        if (look == Look.SCUTTLER) getParentModel().toBody(ms); // its face is far too low for a hat
        else getParentModel().toHead(ms);
        ms.translate(0, (top(look) - lift(look, getParentModel().hatFold)) / 16F, back(look) / 16F);
        float size = size(look);
        ms.scale(size, size * HIGH * getParentModel().hatFold, size);
        hat.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, LivingEntityRenderer.getOverlayCoords(c, 0));
        ms.popPose();
    }

    public static float tall(Look look, Hat hat) {
        float tall = switch (hat) { case STRAW -> 4; case TOP -> 7; case HARD -> 4.6F; case HELMET -> 4.7F; case CAPTAIN, ENGINEER -> 3.8F; default -> 0; };
        return tall * size(look) * HIGH;
    }

    /** How much higher a folded one stands: its brim gets too thin to cover the top of the head, which would show through it. */
    public static float lift(Look look, float fold) { return (1 - fold) * size(look) * HIGH; }

    /** Where it stands, from the origin of the part it is on. */
    public static float top(Look l) {
        return switch (l) { case FOREMAN -> -4.4F; case UNICOG -> -4.8F; case MANTEL -> -7.3F; case SCUTTLER -> -4.45F; case KETTLE -> -5.4F; case TRUNDLER -> -4.1F; case DIVER -> -5.7F; case PADDLER -> -4.9F; case COILER -> -6.9F; case CRAWLER -> -3.5F; default -> -5.1F; }; // the brim goes round the head, not on top of it
    }

    /** Broad heads need larger ones. A little more than the head itself, or the two would flicker. */
    static float size(Look l) { return switch (l) { case MANTEL -> 1.17F; case UNICOG -> 1.12F; case SCUTTLER, PADDLER -> 0.8F; case COILER, CRAWLER -> 0.85F; case DIVER -> 1.12F; default -> 1.05F; }; }

    /** How far behind the origin its middle is. */
    static float back(Look l) { return switch (l) { case SCUTTLER -> 0.5F; case MANTEL -> -0.5F; case TRUNDLER -> -1.5F; case PADDLER -> -3.2F; case COILER -> -1.2F; case CRAWLER -> -1.6F; default -> 0; }; }
}
