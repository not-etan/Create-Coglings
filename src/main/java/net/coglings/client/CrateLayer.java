package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.Look;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The Cargo Frame: an open crate on its back, on the same straps as the tanks, with the load looking out. While it is empty, a cloth is tied over it. */
public class CrateLayer extends RenderLayer<Cogling, CoglingModel> {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/gear.png");
    /** How large the load is drawn, so that a block fits into the crate. */
    static final float LOAD = 0.42F;
    private final Map<Look, Fitted> fitted = new EnumMap<>(Look.class);

    CrateLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    /** The belt is on the sheet of the packs. */
    record Fitted(ModelPart belt, ModelPart crate, ModelPart cloth, ModelPart held, ModelPart heldCloth) {}

    static Fitted fit(CoglingModel m, Look look) {
        Fit.Crate c = Fit.crate(look);
        Fit.Held a = Fit.held(look);
        ModelPart[] back = build(c.w(), c.h(), c.d(), true), hands = build(a.w(), a.h(), a.d(), false);
        for (ModelPart p : back) p.setPos(0, c.y(), c.z());
        for (ModelPart p : hands) p.setPos(0, a.y(), a.z());
        return new Fitted(PackLayer.fit(m, look, true).belt(), back[0], back[1], hands[0], hands[1]);
    }

    /** The crate and its cloth, standing on the middle of its floor. Straps for the back, handles for the hands. */
    private static ModelPart[] build(float w, float h, float d, boolean straps) {
        List<ModelPart.Cube> crate = new ArrayList<>(), cloth = new ArrayList<>();
        float x = w / 2, z = d / 2, wall = 0.45F;
        crate.add(Fit.box(26, 0, 8, 1, 3, -x, -0.7F, -z, x, 0, z));
        for (int s = -1; s <= 1; s += 2) {
            crate.add(Fit.box(0, 0, 8, 6, 1, -x + 0.05F, -h, s < 0 ? -z : z - wall, x - 0.05F, -0.3F, s < 0 ? -z + wall : z));
            crate.add(Fit.box(18, 0, 1, 6, 3, s < 0 ? -x : x - wall, -h + 0.02F, -z + 0.05F, s < 0 ? -x + wall : x, -0.3F, z - 0.05F));
            for (int t = -1; t <= 1; t += 2) crate.add(Fit.box(48, 0, 1, 6, 1, s * (x - 0.3F) - 0.45F, -h - 0.3F, t * (z - 0.3F) - 0.45F, s * (x - 0.3F) + 0.45F, 0.15F, t * (z - 0.3F) + 0.45F)); // the corners
            if (straps) crate.add(Fit.box(52, 0, 1, 6, 1, s * x * 0.5F - 0.5F, -h - 0.08F, z - 0.1F, s * x * 0.5F + 0.5F, 0.05F, z + 0.18F)); // with buckles
            else crate.add(Fit.box(48, 0, 1, 6, 1, s < 0 ? -x - 0.35F : x - 0.1F, -h * 0.72F, -1.1F, s < 0 ? -x + 0.1F : x + 0.35F, -h * 0.72F + 0.6F, 1.1F)); // handles
        }
        cloth.add(Fit.box(0, 9, 8, 1, 3, -x + 0.2F, -h - 0.35F, -z + 0.2F, x - 0.2F, -h + 0.25F, z - 0.2F));
        cloth.add(Fit.box(0, 9, 8, 1, 3, -x + 1.1F, -h - 0.8F, -z + 0.8F, x - 1.1F, -h - 0.3F, z - 0.8F));
        return new ModelPart[] {Fit.part(crate), Fit.part(cloth)};
    }

    /** From the body to the middle of the load, for the crate in its hands. */
    public static void toHeld(PoseStack ms, Look look) {
        Fit.Held a = Fit.held(look);
        ms.translate(0, (a.y() - a.h() + 0.4F) / 16, a.z() / 16);
    }

    static void drawHeld(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, boolean empty) {
        f.held.render(ms, out, light, over);
        if (empty) f.heldCloth.render(ms, out, light, over);
    }

    /** From the body to the middle of the load. */
    public static void toLoad(PoseStack ms, Look look) {
        Fit.Crate c = Fit.crate(look);
        ms.translate(0, (c.y() - c.h() - c.load()) / 16, c.z() / 16);
    }

    static void draw(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, boolean empty) {
        f.crate.render(ms, out, light, over);
        if (empty) f.cloth.render(ms, out, light, over);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        if (c.isInvisible() || !c.hasFrame() || getParentModel().covered) return;
        float carry = Mth.lerp(pt, c.carryPoseO, c.carryPose);
        if (!c.wearsCrate() && carry < 0.05F) return;
        CoglingModel m = getParentModel();
        Fitted f = fitted.computeIfAbsent(c.look(), l -> fit(m, l));
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        ms.pushPose();
        m.toBody(ms);
        if (!c.wearsCrate()) { // its back is taken
            Fit.Held a = Fit.held(c.look());
            float size = Math.min(1, carry * 1.3F);
            ms.translate(0, a.y() / 16, a.z() / 16);
            ms.scale(size, size, size);
            ms.translate(0, -a.y() / 16, -a.z() / 16);
            drawHeld(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, over, f, c.shownItem().isEmpty());
            ms.popPose();
            return;
        }
        f.belt.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(PackLayer.SHEET)), light, over);
        draw(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, over, f, c.shownItem().isEmpty());
        ms.popPose();
    }
}
