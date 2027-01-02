package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.coglings.Upgrade;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** What upgrades for anyone show round the middle of a body: a belt with three little lanterns, a riveted band, a pouch at the hip, and a pearl at the end of the key. */
class WaistLayer extends RenderLayer<Cogling, CoglingModel> {
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    WaistLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    private record Fitted(ModelPart belt, ModelPart[] three, ModelPart[] two, ModelPart band, ModelPart pouch, ModelPart clasp, ModelPart holder, ModelPart pearl, ModelPart rim) {}

    /** All round the body between two heights, a little outside of whatever is there. */
    private static List<ModelPart.Cube> round(CoglingModel m, int of, float y0, float y1, float out) {
        List<ModelPart.Cube> l = new ArrayList<>();
        int i = 0;
        for (float[] b : m.around((y0 + y1) / 2)) {
            float o = out + 0.012F * i++; // or two of them flicker where they meet
            l.add(Wear.box(of, b[0] - o, Math.max(y0, b[1] - 0.1F), b[2] - o, b[3] + o, Math.min(y1, b[4] + 0.1F), b[5] + o));
        }
        return l;
    }

    /** How far to the front or the back the body goes there. */
    static float face(CoglingModel m, float x, float y, boolean back) {
        float z = Float.NaN, all = Float.NaN;
        for (float[] b : m.around(y)) {
            float e = b[back ? 5 : 2];
            if (Float.isNaN(all) || (back ? e > all : e < all)) all = e;
            if (b[0] < x + 0.5F && b[3] > x - 0.5F && (Float.isNaN(z) || (back ? e > z : e < z))) z = e;
        }
        return Float.isNaN(z) ? Float.isNaN(all) ? back ? 4 : -4 : all : z;
    }

    private static void hang(List<ModelPart.Cube> to, int of, float x, float half, float y0, float y1, float z, float from, float end) { to.add(Wear.box(of, x - half, y0, z + Math.min(from, end), x + half, y1, z + Math.max(from, end))); }

    /** Hanging from the belt at these places: what they are made of, and their light when it is on and when it is off. */
    private static ModelPart[] lanterns(CoglingModel m, float y, boolean behind, float... at) {
        List<ModelPart.Cube> lanterns = new ArrayList<>(), lit = new ArrayList<>(), unlit = new ArrayList<>();
        float d = behind ? 1 : -1;
        for (float x : at) {
            float z = face(m, x, y, behind) + 0.2F * d, top = y - 0.05F;
            hang(lanterns, Wear.BRASS, x, 0.25F, top - 0.3F, top + 0.5F, z, -0.1F * d, 0.35F * d);
            hang(lanterns, Wear.COPPER, x, 0.7F, top + 0.4F, top + 0.75F, z, 0.1F * d, 1.5F * d);
            hang(lanterns, Wear.COPPER, x, 0.7F, top + 1.85F, top + 2.15F, z, 0.1F * d, 1.5F * d);
            hang(lit, Wear.LAMP, x, 0.5F, top + 0.7F, top + 1.9F, z, 0.3F * d, 1.3F * d);
            hang(unlit, Wear.COAL, x, 0.5F, top + 0.7F, top + 1.9F, z, 0.3F * d, 1.3F * d);
        }
        return new ModelPart[] {Fit.part(lanterns), Fit.part(lit), Fit.part(unlit)};
    }

    private static Fitted fit(CoglingModel m) {
        float y = m.look() == net.coglings.Look.COILER ? -5.2F : m.waist(), half = 99;
        for (float[] b : m.around(y)) half = Math.min(half, b[3]);
        half = Math.clamp(half, 2.5F, 4.4F);
        List<ModelPart.Cube> belt = round(m, Wear.LEATHER, y - 0.5F, y + 0.4F, 0.2F), band = round(m, Wear.DARK, y + 1F, y + 2F, 0.22F);
        boolean behind = m.look().isLow() && m.look() != net.coglings.Look.TRUNDLER; // where its head hides the front, and its back is free
        float aside = (half - 1.1F) * 0.72F;
        ModelPart[] three = lanterns(m, y, behind, 0.3F - aside, 0.3F, 0.3F + aside), two = lanterns(m, y, behind, -2.75F, 2.75F); // the middle one beside the buttons; none where a furnace sits
        float[] w = m.around(y + 1.5F).stream().reduce((a, b) -> a[3] - a[0] > b[3] - b[0] ? a : b).orElse(new float[] {-4, 0, -4, 4, 0, 4});
        for (int i = -1; i < 2; i += 2) for (float side : new float[] {w[2] - 0.3F, w[5] + 0.3F}) band.add(Wear.box(Wear.BRASS, i * (w[3] - 0.9F) - 0.28F, y + 1.22F, side - 0.1F, i * (w[3] - 0.9F) + 0.28F, y + 1.78F, side + 0.1F)); // rivets
        for (int i = -1; i < 2; i += 2) for (float z : new float[] {w[2] + 1, w[5] - 1}) band.add(Wear.box(Wear.BRASS, i * (w[3] + 0.3F) - 0.1F, y + 1.22F, z - 0.28F, i * (w[3] + 0.3F) + 0.1F, y + 1.78F, z + 0.28F));
        ModelPart pouch = Fit.part(Wear.box(Wear.ENDER, 0.05F, 0.1F, -1.25F, 1.25F, 2.6F, 1.25F), Wear.box(Wear.ENDER, 0.05F, -0.25F, -1.4F, 1.45F, 1.1F, 1.4F), Wear.box(Wear.LEATHER, 0, -1, -0.5F, 0.3F, 0, 0.5F));
        ModelPart clasp = Fit.part(Wear.box(Wear.PEARL, 1.35F, 0.6F, -0.42F, 1.7F, 1.4F, 0.42F));
        org.joml.Vector3f k = m.keyAt();
        float end = m.keyEnd();
        ModelPart holder = Fit.part(Wear.box(Wear.BRASS, -0.95F, -0.62F, end - 0.25F, 0.95F, 0.62F, end + 0.2F), Wear.box(Wear.BRASS, -0.62F, -0.95F, end - 0.24F, 0.62F, 0.95F, end + 0.19F));
        ModelPart pearl = Fit.part(Wear.box(Wear.ENDER, -0.75F, -0.48F, end, 0.75F, 0.48F, end + 0.6F), Wear.box(Wear.ENDER, -0.48F, -0.75F, end, 0.48F, 0.75F, end + 0.59F), Wear.box(Wear.PEARL, -0.42F, -0.42F, end, 0.42F, 0.42F, end + 0.85F));
        for (ModelPart p : new ModelPart[] {holder, pearl}) p.setPos(k.x, k.y, k.z);
        return new Fitted(Fit.part(belt), three, two, Fit.part(band), pouch, clasp, holder, pearl,
            Fit.part(Wear.box(Wear.GOLD, 0.05F, 0.75F, -1.5F, 1.55F, 1.2F, 1.5F), Wear.box(Wear.GOLD, 0.05F, -0.4F, -1.5F, 1.5F, -0.1F, 1.5F)));
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        boolean lamps = c.has(Upgrade.LAMPS), casing = c.has(Upgrade.CASING), pouch = c.has(Upgrade.POUCH), tether = c.has(Upgrade.TETHER);
        if (c.isInvisible() || m.covered || !(lamps || casing || pouch || tether)) return;
        Fitted f = fitted.computeIfAbsent(m, WaistLayer::fit);
        VertexConsumer out = buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET));
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        ms.pushPose();
        m.toBody(ms);
        if (casing) f.band.render(ms, out, light, over);
        if (lamps) {
            f.belt.render(ms, out, light, over);
            ModelPart[] l = c.has(Upgrade.FURNACE) ? f.two : f.three;
            l[0].render(ms, out, light, over);
            if (c.lights() > 0) l[1].render(ms, out, LightTexture.FULL_BRIGHT, over);
            else l[2].render(ms, out, light, over);
        }
        if (tether) {
            ms.pushPose();
            if (c.wearsPack() || c.hasFrame()) ms.translate(0, 0, m.keyOut(c.wearsCrate()) / 16);
            f.holder.render(ms, out, light, over);
            f.pearl.render(ms, out, LightTexture.pack(Math.max(7, LightTexture.block(light)), LightTexture.sky(light)), over);
            ms.popPose();
        }
        ms.popPose();
        // at the right hip; where its tool hangs, on the other side, if no specialty is there
        boolean right = c.tool().isEmpty() || m.holdsTool(c);
        if (!pouch || !right && c.specialty() != null) return;
        ms.pushPose();
        if (right) {
            m.toHip(ms);
            ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        } else m.toLeftHip(ms);
        f.pouch.render(ms, out, light, over);
        if (c.has(Upgrade.PRECISION_POUCH)) f.rim.render(ms, out, light, over);
        f.clasp.render(ms, out, LightTexture.pack(Math.max(7, LightTexture.block(light)), LightTexture.sky(light)), over);
        ms.popPose();
    }
}
