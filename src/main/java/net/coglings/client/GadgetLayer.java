package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.coglings.Upgrade;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.joml.Vector3f;

/** What upgrades for anyone show on a body, next to those of {@link UpgradeLayer}: all of it on the right arm or round the shaft of the key, where no specialty puts anything. */
class GadgetLayer extends RenderLayer<Cogling, CoglingModel> {
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    GadgetLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    /** Made to measure for one body. The magnet is worn like a watch, the coil a little above it, the glowing spring behind the back. */
    private record Fitted(ModelPart magnet, ModelPart coil, ModelPart spring) {}

    private static Fitted fit(CoglingModel m) {
        boolean pincers = m.look().isLow() || m.look() == net.coglings.Look.DIVER;
        float wrist = m.made != null ? 2.5F : UpgradeLayer.wrist(m.look());
        float[] a = m.slice(m.arm(true), wrist - 0.5F, wrist + 0.5F);
        float g = 0.19F, x = a[0] - g, mid = (a[2] + a[5]) / 2, w = pincers ? 1.15F : 1.35F;
        ModelPart magnet = Fit.part(
            Wear.box(Wear.LEATHER, x, wrist - 0.5F, a[2] - g, a[3] + g, wrist + 0.5F, a[5] + g),
            Wear.box(Wear.RED, x - 0.62F, wrist - 1.5F, mid - w + 0.3F, x + 0.02F, wrist - 0.7F, mid + w - 0.3F),
            Wear.box(Wear.RED, x - 0.62F, wrist - 1.1F, mid - w, x + 0.02F, wrist + 0.9F, mid - w + 0.85F), Wear.box(Wear.RED, x - 0.62F, wrist - 1.1F, mid + w - 0.85F, x + 0.02F, wrist + 0.9F, mid + w),
            Wear.box(Wear.STEEL, x - 0.66F, wrist + 0.9F, mid - w - 0.04F, x + 0.02F, wrist + 1.65F, mid - w + 0.89F), Wear.box(Wear.STEEL, x - 0.66F, wrist + 0.9F, mid + w - 0.89F, x + 0.02F, wrist + 1.65F, mid + w + 0.04F),
            Wear.box(Wear.BRASS, x - 0.74F, wrist - 1.58F, mid - 0.32F, x + 0.02F, wrist - 0.62F, mid + 0.32F));
        float[][] layers = {{Wear.BRASS, 0.45F, 0.42F}, {Wear.COPPER, 0.6F, 0.52F}, {Wear.IRON, 0.25F, 0.3F}, {Wear.COPPER, 0.6F, 0.52F}, {Wear.BRASS, 0.45F, 0.42F}}; // what of, how wide, how thick
        ModelPart.Cube[] rings = new ModelPart.Cube[layers.length];
        float y = wrist - 2.75F;
        for (int i = 0; i < rings.length; i++) {
            float end = y + layers[i][1], h = layers[i][2];
            float[] s = m.slice(m.arm(true), y, end);
            rings[i] = Wear.box((int) layers[i][0], s[0] - h, y, s[2] - h, s[3] + h, end, s[5] + h);
            y = end;
        }
        Vector3f k = m.keyAt();
        ModelPart.Cube[] turns = new ModelPart.Cube[6];
        for (int i = 0; i < 3; i++) {
            float z = 0.25F + i * 0.5F, r = 0.95F, s = r * 0.66F;
            turns[2 * i] = Wear.box(i == 1 ? Wear.COPPER : Wear.RED, -r, -s, z, r, s, z + 0.32F);
            turns[2 * i + 1] = Wear.box(i == 1 ? Wear.COPPER : Wear.RED, -s, -r, z + 0.01F, s, r, z + 0.31F);
        }
        ModelPart spring = Fit.part(turns);
        spring.setPos(k.x, k.y, k.z);
        return new Fitted(magnet, Fit.part(rings), spring);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        boolean magnet = c.has(Upgrade.MAGNET), arm = c.has(Upgrade.ARM), hasty = c.has(Upgrade.HASTY);
        if (c.isInvisible() || m.covered || !(magnet || arm || hasty)) return;
        Fitted f = fitted.computeIfAbsent(m, GadgetLayer::fit);
        VertexConsumer out = buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET));
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        ms.pushPose();
        m.toArm(ms, true);
        if (magnet) f.magnet.render(ms, out, light, over);
        if (arm) f.coil.render(ms, out, light, over);
        ms.popPose();
        if (!hasty) return;
        ms.pushPose();
        m.toBody(ms);
        if (c.wearsPack() || c.hasFrame()) ms.translate(0, 0, m.keyOut(c.wearsCrate()) / 16);
        f.spring.render(ms, out, c.wound() > 0.5F ? net.minecraft.client.renderer.LightTexture.pack(Math.max(10, net.minecraft.client.renderer.LightTexture.block(light)), net.minecraft.client.renderer.LightTexture.sky(light)) : light, over); // glows while it is quick
        ms.popPose();
    }
}
