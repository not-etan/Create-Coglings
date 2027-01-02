package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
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

/** What upgrades for anyone show on a body, next to those of {@link UpgradeLayer}: on the right arm, round the shaft of the key, at the heels and behind a shoulder, where no specialty puts anything. */
class GadgetLayer extends RenderLayer<Cogling, CoglingModel> {
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    GadgetLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    /** Made to measure for one body. The magnet is worn like a watch, the coil a little above it, the glowing spring behind the back. */
    private record Fitted(ModelPart magnet, ModelPart coil, ModelPart spring, ModelPart steel, ModelPart[] heels, ModelPart rod, ModelPart tip, ModelPart[] collars, float hand, float[] palm, ModelPart[] rollers, ModelPart fineMagnet, ModelPart fineCoil, ModelPart buckler) {}
    private static final float TURN = 0.62F;
    /** One crossing of the long arm, folded out, and how wide its bars are. */
    private static final float STEP = 3.1F, BAR = 0.3F;
    private static final ModelPart LONG_BAR = Fit.part(Wear.box(Wear.BRASS, -BAR, -STEP * 0.72F, -0.16F, BAR, STEP * 0.72F, 0.16F)), PIN = Fit.part(Wear.box(Wear.COPPER, -0.3F, -0.3F, -0.42F, 0.3F, 0.3F, 0.42F)),
        GRIP = Fit.part(Wear.box(Wear.BRASS, -0.95F, -0.3F, -0.7F, 0.95F, 0.5F, 0.7F), Wear.box(Wear.BRASS, -0.95F, 0.4F, -0.35F, -0.45F, 1.9F, 0.35F), Wear.box(Wear.BRASS, 0.45F, 0.4F, -0.35F, 0.95F, 1.9F, 0.35F), Wear.box(Wear.COPPER, -0.5F, -0.75F, -0.5F, 0.5F, -0.2F, 0.5F));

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
        ModelPart.Cube[] plain = new ModelPart.Cube[6]; // a simple one: the same in steel
        for (int i = 0; i < 3; i++) {
            float z = 0.25F + i * 0.5F, r = 0.95F, s = r * 0.66F;
            plain[2 * i] = Wear.box(i == 1 ? Wear.IRON : Wear.STEEL, -r, -s, z, r, s, z + 0.32F);
            plain[2 * i + 1] = Wear.box(i == 1 ? Wear.IRON : Wear.STEEL, -s, -r, z + 0.01F, s, r, z + 0.31F);
        }
        ModelPart steel = Fit.part(plain);
        steel.setPos(k.x, k.y, k.z);
        // springs behind the heels; on those with wheels, round the axles
        boolean rolls = m.feet().isEmpty();
        java.util.List<Fit.Gear> on = Fit.gears(m);
        ModelPart[] heels = new ModelPart[rolls ? on.size() : m.feet().size()];
        for (int i = 0; i < heels.length; i++) {
            ModelPart.Cube[] coil = new ModelPart.Cube[9];
            if (rolls) {
                float d = on.get(i).side(), from = on.get(i).at(), r = Math.min(1.1F, on.get(i).r() * 0.8F), s = r * 0.62F;
                for (int n = 0; n < 3; n++) {
                    float near = d * (from + 0.1F + n * 0.42F), end = near + d * 0.26F, lo = Math.min(near, end), hi = Math.max(near, end), rr = r - n * 0.14F, ss = s - n * 0.1F;
                    int of = n == 1 ? Wear.COPPER : Wear.STEEL;
                    coil[3 * n] = Wear.box(of, lo, -rr, -ss, hi, rr, ss);
                    coil[3 * n + 1] = Wear.box(of, lo + 0.01F, -ss, -rr, hi - 0.01F, ss, rr);
                    coil[3 * n + 2] = Wear.box(Wear.IRON, Math.min(from * d, end), -0.3F, -0.3F, Math.max(from * d, end), 0.3F, 0.3F);
                }
                heels[i] = Fit.part(coil);
                continue;
            }
            float[] f = m.tip(m.feet().get(i));
            float x0 = (f[0] + f[3]) / 2, r = Math.min(0.95F, (f[3] - f[0]) / 2), s = r * 0.62F;
            coil = new ModelPart.Cube[8];
            for (int n = 0; n < 3; n++) {
                float y0 = 0.35F + n * TURN;
                coil[2 * n] = Wear.box(n == 1 ? Wear.COPPER : Wear.STEEL, x0 - r, y0, -s, x0 + r, y0 + 0.34F, s);
                coil[2 * n + 1] = Wear.box(n == 1 ? Wear.COPPER : Wear.STEEL, x0 - s, y0 + 0.01F, -r, x0 + s, y0 + 0.33F, r);
            }
            coil[6] = Wear.box(Wear.IRON, x0 - s, 0, -r - 0.25F, x0 + s, 0.4F, r); // held by the heel
            coil[7] = Wear.box(Wear.IRON, x0 - r, 0.3F + 3 * TURN, -s, x0 + r, 0.5F + 3 * TURN, s);
            heels[i] = Fit.part(coil);
            heels[i].setPos(0, f[4] - 0.55F - 3 * TURN, f[5] + r + 0.05F);
        }

        // the antenna: behind the right shoulder, where a whistle leaves room for it
        Fit.Spot b = Fit.of(m).box();
        float side = -Fit.of(m).side();
        ModelPart rod = Fit.part(Wear.box(Wear.BRASS, -0.6F, 0.3F, -0.6F, 0.6F, 1.5F, 0.6F), Wear.box(Wear.COPPER, -0.2F, -4.4F, -0.2F, 0.2F, 0.4F, 0.2F), Wear.box(Wear.COPPER, -1.1F, -2.3F, -0.16F, 1.1F, -1.95F, 0.16F), Wear.box(Wear.COPPER, -0.75F, -3.4F, -0.15F, 0.75F, -3.05F, 0.15F));
        ModelPart tip = Fit.part(Wear.box(Wear.RED, -0.42F, -5.1F, -0.42F, 0.42F, -4.3F, 0.42F));
        for (ModelPart p : new ModelPart[] {rod, tip}) p.setPos(-b.x() + 0.5F * side, b.y() + 0.4F, b.z() + 2.7F);

        // the long arms, folded up: a collar above each hand
        ModelPart[] collars = new ModelPart[2];
        float hand = 0;
        float[] palm = new float[2];
        for (int i = 0; i < 2; i++) {
            float[] all = m.bounds(m.arm(i == 0));
            float low = all[4] - 1.5F;
            float[] c = m.slice(m.arm(i == 0), low - 0.5F, low + 0.5F);
            float h = 0.3F;
            collars[i] = Fit.part(Wear.box(Wear.BRASS, c[0] - h, low - 0.5F, c[2] - h, c[3] + h, low + 0.1F, c[5] + h), Wear.box(Wear.COPPER, c[0] - h * 0.5F, low + 0.1F, c[2] - h * 0.5F, c[3] + h * 0.5F, low + 0.4F, c[5] + h * 0.5F),
                Wear.box(Wear.IRON, (c[0] + c[3]) / 2 - 0.45F, low - 0.85F, c[2] - h - 0.25F, (c[0] + c[3]) / 2 + 0.45F, low + 0.35F, c[2] - h + 0.1F));
            if (i != 0) continue;
            hand = all[4] - 0.4F;
            palm = new float[] {(all[0] + all[3]) / 2, (all[2] + all[5]) / 2};
        }

        // wheels for a rail: a pair at the outside of each foot, or a rim beside each wheel of those who have some
        ModelPart[] rollers = new ModelPart[heels.length];
        for (int i = 0; i < rollers.length; i++) {
            List<ModelPart.Cube> l = new java.util.ArrayList<>();
            if (rolls) {
                float d = on.get(i).side(), from = on.get(i).at() * d, r = Math.min(1.9F, on.get(i).r());
                disc(l, Wear.STEEL, from, from + 0.3F * d, 0, 0, r);
                disc(l, Wear.BRASS, from, from + 0.55F * d, 0, 0, r * 0.45F);
            } else {
                float[] f = m.tip(m.feet().get(i));
                float d = m.feet().get(i).getInitialPose().x + (f[0] + f[3]) / 2 > 0 ? 1 : -1, edge = d > 0 ? f[3] : f[0], r = Math.clamp((f[5] - f[2]) * 0.24F, 0.7F, 1.05F), y0 = f[4] - r;
                l.add(Wear.box(Wear.IRON, Math.min(edge - 0.3F * d, edge + 0.25F * d), y0 - 0.3F, f[2] + r, Math.max(edge - 0.3F * d, edge + 0.25F * d), y0 + 0.3F, f[5] - r));
                for (float z : new float[] {f[2] + r + 0.1F, f[5] - r - 0.1F}) {
                    disc(l, Wear.STEEL, edge + 0.2F * d, edge + 0.75F * d, y0, z, r);
                    disc(l, Wear.BRASS, edge + 0.2F * d, edge + 0.95F * d, y0, z, r * 0.45F);
                }
            }
            rollers[i] = new ModelPart(l, Map.of());
        }

        // the better ones: a magnet in brass with glowing tips, and a coil of gold
        ModelPart fineMagnet = Fit.part(
            Wear.box(Wear.LEATHER, x, wrist - 0.5F, a[2] - g, a[3] + g, wrist + 0.5F, a[5] + g),
            Wear.box(Wear.BRASS, x - 0.72F, wrist - 1.7F, mid - w + 0.3F, x + 0.02F, wrist - 0.7F, mid + w - 0.3F),
            Wear.box(Wear.BRASS, x - 0.72F, wrist - 1.2F, mid - w - 0.1F, x + 0.02F, wrist + 0.9F, mid - w + 0.85F), Wear.box(Wear.BRASS, x - 0.72F, wrist - 1.2F, mid + w - 0.85F, x + 0.02F, wrist + 0.9F, mid + w + 0.1F),
            Wear.box(Wear.PEARL, x - 0.76F, wrist + 0.9F, mid - w - 0.14F, x + 0.02F, wrist + 1.7F, mid - w + 0.89F), Wear.box(Wear.PEARL, x - 0.76F, wrist + 0.9F, mid + w - 0.89F, x + 0.02F, wrist + 1.7F, mid + w + 0.14F),
            Wear.box(Wear.COPPER, x - 0.9F, wrist - 1.78F, mid - 0.4F, x + 0.02F, wrist - 0.62F, mid + 0.4F));
        ModelPart.Cube[] fine = new ModelPart.Cube[layers.length + 1];
        y = wrist - 2.75F;
        for (int i = 0; i < layers.length; i++) {
            float end = y + layers[i][1], h = layers[i][2] + 0.06F;
            float[] s = m.slice(m.arm(true), y, end);
            fine[i] = Wear.box(i % 2 == 0 ? i == 2 ? Wear.PEARL : Wear.COPPER : Wear.GOLD, s[0] - h, y, s[2] - h, s[3] + h, end, s[5] + h);
            if (i == 2) fine[layers.length] = Wear.box(Wear.BRASS, s[0] - 1, y - 0.5F, mid - 0.3F, s[0] - h + 0.1F, end + 0.5F, mid + 0.3F);
            y = end;
        }

        // the shield: round, on the outside of the forearm, over whatever else is there
        List<ModelPart.Cube> round = new java.util.ArrayList<>();
        float sy = wrist - 0.9F;
        float[] fore = m.slice(m.arm(true), sy - 0.5F, sy + 0.5F);
        round.add(Wear.box(Wear.LEATHER, fore[0] - 0.24F, sy - 0.4F, fore[2] - 0.24F, fore[3] + 0.24F, sy + 0.4F, fore[5] + 0.24F));
        float out = fore[0] - 0.2F;
        disc(round, Wear.IRON, out, out - 0.35F, sy, (fore[2] + fore[5]) / 2, 2.35F);
        disc(round, Wear.WOOD, out, out - 0.5F, sy, (fore[2] + fore[5]) / 2, 1.95F);
        disc(round, Wear.BRASS, out, out - 0.95F, sy, (fore[2] + fore[5]) / 2, 0.7F);
        return new Fitted(magnet, Fit.part(rings), spring, steel, heels, rod, tip, collars, hand, palm, rollers, fineMagnet, Fit.part(fine), new ModelPart(round, Map.of()));
    }

    /** Round, standing upright, seen from the side. */
    private static void disc(List<ModelPart.Cube> to, int of, float x0, float x1, float y, float z, float r) {
        float s = r * 0.62F, lo = Math.min(x0, x1), hi = Math.max(x0, x1);
        to.add(Wear.box(of, lo, y - r, z - s, hi, y + r, z + s));
        to.add(Wear.box(of, lo + 0.01F, y - s, z - r, hi - 0.01F, y + s, z + r));
        float q = r * 0.83F;
        to.add(Wear.box(of, lo + 0.005F, y - q, z - q, hi - 0.005F, y + q, z + q));
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        boolean magnet = c.has(Upgrade.MAGNET), arm = c.has(Upgrade.ARM), hasty = c.has(Upgrade.HASTY), steel = Upgrade.SPRING.isItselfIn(c.upgrades()), heels = c.has(Upgrade.HEELS), antenna = c.has(Upgrade.ANTENNA), far = c.has(Upgrade.EXTENDO), rollers = c.has(Upgrade.ROLLERS), shield = c.has(Upgrade.SHIELD);
        if (c.isInvisible() || m.covered && !heels && !rollers || !(magnet || arm || hasty || steel || heels || antenna || far || rollers || shield)) return;
        Fitted f = fitted.computeIfAbsent(m, GadgetLayer::fit);
        VertexConsumer out = buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET));
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        if (heels) for (int i = 0; i < f.heels.length; i++) {
            ms.pushPose();
            m.toFoot(ms, m.feet().isEmpty() ? Fit.gears(m).get(i).wheel() : i);
            f.heels[i].yScale = m.feet().isEmpty() ? 1 : m.spring(c, pt);
            f.heels[i].render(ms, out, light, over);
            ms.popPose();
        }
        if (rollers) for (int i = 0; i < f.rollers.length; i++) {
            ms.pushPose();
            m.toFoot(ms, m.feet().isEmpty() ? Fit.gears(m).get(i).wheel() : i);
            f.rollers[i].render(ms, out, light, over);
            ms.popPose();
        }
        if (m.covered) return; // only its feet show
        if (far) for (int i = 0; i < 2; i++) {
            ms.pushPose();
            m.toArm(ms, i == 0);
            f.collars[i].render(ms, out, light, over);
            if (i == 0 && m.stretch > 0.5F) lattice(ms, out, light, over, f, m.stretch);
            ms.popPose();
        }
        if (antenna) {
            ms.pushPose();
            m.toBody(ms);
            if (c.wearsPack() || c.hasFrame()) ms.translate(0, 0, -0.9F / 16);
            f.rod.render(ms, out, light, over);
            f.tip.render(ms, out, c.isSending() ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : light, over);
            ms.popPose();
        }
        ms.pushPose();
        m.toArm(ms, true);
        if (magnet) (c.has(Upgrade.PRECISION_MAGNET) ? f.fineMagnet : f.magnet).render(ms, out, light, over);
        if (arm) (c.has(Upgrade.PRECISION_ARM) ? f.fineCoil : f.coil).render(ms, out, light, over);
        if (shield) {
            ms.translate((magnet || c.has(Upgrade.PRESS) ? -0.8F : arm ? -0.5F : 0) / 16, 0, 0);
            f.buckler.render(ms, out, light, over);
        }
        ms.popPose();
        if (!hasty && !steel) return;
        ms.pushPose();
        m.toBody(ms);
        if (c.wearsPack() || c.hasFrame()) ms.translate(0, 0, m.keyOut(c.wearsCrate()) / 16);
        if (steel) f.steel.render(ms, out, light, over);
        else f.spring.render(ms, out, c.wound() > 0.5F ? net.minecraft.client.renderer.LightTexture.pack(Math.max(10, net.minecraft.client.renderer.LightTexture.block(light)), net.minecraft.client.renderer.LightTexture.sky(light)) : light, over); // glows while it is quick
        ms.popPose();
    }

    /** Folding tongs with a small hand at the end, from its own hand on. The further out, the flatter they are. */
    private static void lattice(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, float long_) {
        int n = net.minecraft.util.Mth.ceil(long_ / STEP);
        ms.pushPose(); // turned by an eighth, so that the tongs show from the side as well as from above
        ms.translate(f.palm[0] / 16, 0, f.palm[1] / 16);
        ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(45));
        float step = long_ / n, lean = (float) Math.acos(net.minecraft.util.Mth.clamp(step / (2 * STEP * 0.72F - 0.2F), 0.1F, 0.97F));
        for (int i = 0; i < n; i++) for (int k = 0; k < 2; k++) {
            LONG_BAR.setPos(0, f.hand + step * (i + 0.5F), k == 0 ? -0.17F : 0.17F);
            LONG_BAR.zRot = k == 0 ? lean : -lean;
            LONG_BAR.render(ms, out, light, over);
            PIN.setPos(0, f.hand + step * (i + 0.5F), 0);
            if (k == 0) PIN.render(ms, out, light, over);
        }
        GRIP.setPos(0, f.hand + long_, 0);
        GRIP.render(ms, out, light, over);
        ms.popPose();
    }
}
