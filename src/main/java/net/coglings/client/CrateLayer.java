package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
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

/** The Sorting Rack: a case of the same size with eight pigeonholes to the back. The Cargo Frame: an open crate on its back, on the same straps as the tanks, with the load looking out. While it is empty, a cloth is tied over it. */
public class CrateLayer extends RenderLayer<Cogling, CoglingModel> {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/gear.png");
    /** How large the load is drawn, so that a block fits into the crate. */
    static final float LOAD = 0.42F;
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    CrateLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    /** The belt is on the sheet of the packs. */
    record Fitted(ModelPart belt, ModelPart crate, ModelPart cloth, ModelPart held, ModelPart heldCloth, ModelPart[] rack, ModelPart[] heldRack, ModelPart bands, ModelPart heldBands) {}

    static Fitted fit(CoglingModel m) {
        Fit.Crate c = Fit.crate(m);
        Fit.Held a = Fit.held(m);
        ModelPart[] back = build(c.w(), c.h(), c.d(), true), hands = build(a.w(), a.h(), a.d(), false);
        ModelPart[] rack = rack(c.w(), c.h(), c.d()), inHands = rack(a.w(), a.h(), a.d());
        for (ModelPart p : rack) p.setPos(0, c.y(), c.z());
        for (ModelPart p : inHands) p.setPos(0, a.y(), a.z());
        for (ModelPart p : back) p.setPos(0, c.y(), c.z());
        for (ModelPart p : hands) p.setPos(0, a.y(), a.z());
        ModelPart bands = bands(c.w(), c.h(), c.d()), heldBands = bands(a.w(), a.h(), a.d());
        bands.setPos(0, c.y(), c.z());
        heldBands.setPos(0, a.y(), a.z());
        return new Fitted(PackLayer.fit(m, true).belt(), back[0], back[1], hands[0], hands[1], rack, inHands, bands, heldBands);
    }

    /** What makes a crate a Precision one: two bands of brass around it, and corners of gold. */
    private static ModelPart bands(float w, float h, float d) {
        List<ModelPart.Cube> l = new ArrayList<>();
        float x = w / 2 + 0.14F, z = d / 2 + 0.14F;
        for (float y : new float[] {-h * 0.82F, -h * 0.3F}) for (int s = -1; s <= 1; s += 2) {
            l.add(Wear.box(Wear.BRASS, -x, y, Math.min(s * z, s * (z - 0.3F)), x, y + 0.55F, Math.max(s * z, s * (z - 0.3F))));
            l.add(Wear.box(Wear.BRASS, Math.min(s * x, s * (x - 0.3F)), y + 0.01F, -z + 0.01F, Math.max(s * x, s * (x - 0.3F)), y + 0.54F, z - 0.01F));
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) l.add(Wear.box(Wear.GOLD, s * (x - 0.35F) - 0.5F, -h - 0.4F, t * (z - 0.35F) - 0.5F, s * (x - 0.35F) + 0.5F, -h + 0.5F, t * (z - 0.35F) + 0.5F));
        return Fit.part(l);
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

    /** The case, which is on the sheet of the specialties, and what is in its pigeonholes while it carries something. */
    private static ModelPart[] rack(float w, float h, float d) {
        List<ModelPart.Cube> box = new ArrayList<>(), full = new ArrayList<>();
        float x = w / 2, z = d / 2, deep = Math.min(0.9F, d * 0.3F), edge = 0.32F;
        box.add(Wear.box(Wear.WOOD, -x, -h, -z, x, 0, z - deep));
        box.add(Wear.box(Wear.COAL, -x + 0.1F, -h + 0.1F, z - deep - 0.05F, x - 0.1F, -0.1F, z - deep + 0.03F));
        for (int i = 0; i <= 4; i++) {
            float at = Mth.lerp(i / 4F, -x + edge / 2, x - edge / 2), t = i % 4 == 0 ? edge / 2 : 0.13F;
            box.add(Wear.box(i % 4 == 0 ? Wear.BRASS : Wear.WOOD, at - t, -h, z - deep, at + t, 0, z - (i % 4 == 0 ? 0 : 0.06F)));
        }
        for (int i = 0; i <= 2; i++) {
            float at = Mth.lerp(i / 2F, -h + edge / 2, -edge / 2), t = i == 1 ? 0.15F : edge / 2 + 0.02F;
            box.add(Wear.box(i == 1 ? Wear.WOOD : Wear.BRASS, -x - (i == 1 ? 0 : 0.03F), at - t, z - deep, x + (i == 1 ? 0 : 0.03F), at + t, z - (i == 1 ? 0.03F : -0.03F)));
        }
        int[] of = {Wear.PAPER, Wear.RED, Wear.GREEN, Wear.BLUE, Wear.GOLD, Wear.ROPE, Wear.STEEL, Wear.COPPER};
        for (int i = 0; i < 8; i++) {
            float cw = (w - edge) / 4, ch = (h - edge) / 2, x0 = -x + edge / 2 + cw * (i % 4), y1 = -edge / 2 - ch * (i / 4), in = 0.24F;
            full.add(Wear.box(of[(i * 5) % 8], x0 + in, y1 - ch * (i % 3 == 0 ? 0.55F : 0.75F), z - deep, x0 + cw - in, y1 - 0.14F, z - 0.25F));
        }
        return new ModelPart[] {Fit.part(box), Fit.part(full)};
    }

    /** From the body to the middle of the load, for the crate in its hands. */
    public static void toHeld(PoseStack ms, CoglingModel m) {
        Fit.Held a = Fit.held(m);
        ms.translate(0, (a.y() - a.h() + 0.4F) / 16, a.z() / 16);
    }

    static void drawHeld(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, boolean empty) {
        f.held.render(ms, out, light, over);
        if (empty) f.heldCloth.render(ms, out, light, over);
    }

    /** From the body to the middle of the load. */
    public static void toLoad(PoseStack ms, CoglingModel m) {
        Fit.Crate c = Fit.crate(m);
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
        Fitted f = fitted.computeIfAbsent(m, CrateLayer::fit);
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        boolean rack = c.has(net.coglings.Upgrade.RACK), fine = c.has(net.coglings.Upgrade.PRECISION_FRAME);
        ms.pushPose();
        m.toBody(ms);
        if (!c.wearsCrate()) { // its back is taken
            Fit.Held a = Fit.held(m);
            float size = Math.min(1, carry * 1.3F);
            ms.translate(0, a.y() / 16, a.z() / 16);
            ms.scale(size, size, size);
            ms.translate(0, -a.y() / 16, -a.z() / 16);
            if (rack) for (int i = 0; i < (c.shownItem().isEmpty() ? 1 : 2); i++) f.heldRack[i].render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET)), light, over);
            else drawHeld(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, over, f, c.shownItem().isEmpty());
            if (fine) f.heldBands.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET)), light, over);
            ms.popPose();
            return;
        }
        f.belt.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(PackLayer.SHEET)), light, over);
        if (rack) for (int i = 0; i < (c.shownItem().isEmpty() ? 1 : 2); i++) f.rack[i].render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET)), light, over);
        else draw(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, over, f, c.shownItem().isEmpty());
        if (fine) f.bands.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET)), light, over);
        ms.popPose();
    }
}
