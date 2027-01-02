package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.coglings.Upgrade;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.coglings.entity.Weather;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;

/** What upgrades for anyone show low on the back and above it: a toolbox, a water wheel behind that, a rod that reaches over the head; and a valve on the left arm. */
class HarnessLayer extends RenderLayer<Cogling, CoglingModel> {
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    HarnessLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    /** How much room the lanterns at the back take, and the toolbox: as far as they reach out, and down. The turning key has two pixels of air behind the back, and goes round as wide as this. */
    private static final float LANTERN = 1.5F, UNDER = 3.2F, BOX = 1.8F, WHEEL = 2, KEY = 4.75F;
    private record Fitted(ModelPart box, ModelPart holder, ModelPart wheel, ModelPart rod, ModelPart tip, ModelPart strap, ModelPart valve, boolean low, float down) {}

    private static Fitted fit(CoglingModel m) {
        float y = (m.look() == net.coglings.Look.COILER ? -5.2F : m.waist()) + 0.3F, z = Math.max(WaistLayer.face(m, -1.5F, y, true), Math.max(WaistLayer.face(m, 1.5F, y, true), WaistLayer.face(m, 0, y + 1, true)));
        ModelPart box = Fit.part(
            Wear.box(Wear.RED, -2.7F, -1.2F, 0.05F, 2.7F, 1.35F, 1.5F), Wear.box(Wear.DARK, -2.8F, -0.45F, 0.02F, 2.8F, -0.15F, 1.58F),
            Wear.box(Wear.BRASS, -2.82F, -1.3F, 0, -2.1F, 1.45F, 1.6F), Wear.box(Wear.BRASS, 2.1F, -1.3F, 0, 2.82F, 1.45F, 1.6F),
            Wear.box(Wear.STEEL, -0.45F, -0.75F, 1.4F, 0.45F, 0.15F, 1.75F), Wear.box(Wear.STEEL, -1.1F, -1.75F, 0.6F, 1.1F, -1.4F, 0.95F), Wear.box(Wear.STEEL, -1.1F, -1.7F, 0.61F, -0.75F, -1.15F, 0.94F), Wear.box(Wear.STEEL, 0.75F, -1.7F, 0.61F, 1.1F, -1.15F, 0.94F));
        box.setPos(0, y, z);
        float down = Math.max(0, Fit.crate(m).y() + 1.9F - y); // under a pack

        // the wheel: eight boards between two hoops, on an axle with an arm at each end
        ModelPart.Cube[] made = new ModelPart.Cube[1];
        Map<String, ModelPart> boards = new java.util.HashMap<>();
        for (int i = 0; i < 4; i++) {
            ModelPart b = Fit.part(Wear.box(Wear.WOOD, -1.45F, -WHEEL, -0.16F, 1.45F, WHEEL, 0.16F), Wear.box(Wear.COPPER, -1.2F + 0.01F * i, -WHEEL * 0.72F, -0.58F, -0.9F - 0.01F * i, WHEEL * 0.72F, 0.58F), Wear.box(Wear.COPPER, 0.9F + 0.01F * i, -WHEEL * 0.72F, -0.58F, 1.2F - 0.01F * i, WHEEL * 0.72F, 0.58F));
            b.xRot = i * Mth.PI / 4;
            boards.put("b" + i, b);
        }
        made[0] = Wear.box(Wear.BRASS, -2.15F, -0.3F, -0.3F, 2.15F, 0.3F, 0.3F);
        ModelPart wheel = new ModelPart(java.util.List.of(made), boards);
        float far = WHEEL + 0.7F, low = m.keyAt().y + KEY + WHEEL;
        if (low > y + 5) low = m.keyAt().y - KEY - WHEEL; // over the key, where there is no room under it
        float from = Math.min(y, low), to = Math.max(y, low);
        ModelPart.Cube[] arms = new ModelPart.Cube[4];
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? -2.05F : 1.7F;
            arms[2 * i] = Wear.box(Wear.IRON, x, from - 0.35F, -0.1F, x + 0.35F, to + 0.35F, 0.3F);
            arms[2 * i + 1] = Wear.box(Wear.IRON, x + 0.01F, low - 0.34F, 0.2F, x + 0.34F, low + 0.34F, far + 0.4F);
        }
        ModelPart holder = Fit.part(arms);
        holder.setPos(0, 0, z);
        wheel.setPos(0, low, z + far);

        // the rod: as the block, thin with a thick end
        Fit.Spot b = Fit.of(m).box();
        float side = -Fit.of(m).side();
        ModelPart rod = Fit.part(Wear.box(Wear.BRASS, -0.6F, 0.3F, -0.6F, 0.6F, 1.4F, 0.6F), Wear.box(Wear.COPPER, -0.32F, -6.2F, -0.32F, 0.32F, 0.4F, 0.32F)), tip = Fit.part(Wear.box(Wear.COPPER, -0.75F, -7.6F, -0.75F, 0.75F, -6.1F, 0.75F));
        for (ModelPart p : new ModelPart[] {rod, tip}) p.setPos(-b.x() + 0.5F * side, b.y() + 0.4F, b.z() + 2.7F);

        // the valve: a red handwheel on the outside of the left arm, under the shoulder
        float[] all = m.bounds(m.arm(false));
        float at = all[1] + Math.min(3.1F, (all[4] - all[1]) * 0.45F);
        float[] a = m.slice(m.arm(false), at - 0.5F, at + 0.5F);
        float g = 0.2F, x = a[3] + g, mid = (a[2] + a[5]) / 2, r = 1.45F, s = r * 0.66F;
        ModelPart strap = Fit.part(Wear.box(Wear.LEATHER, a[0] - g, at - 0.45F, a[2] - g, x, at + 0.45F, a[5] + g), Wear.box(Wear.BRASS, x - 0.05F, at - 0.45F, mid - 0.45F, x + 0.5F, at + 0.45F, mid + 0.45F));
        ModelPart valve = Fit.part(Wear.box(Wear.RED, 0.3F, -r, -s, 0.62F, -r + 0.42F, s), Wear.box(Wear.RED, 0.3F, r - 0.42F, -s, 0.62F, r, s), Wear.box(Wear.RED, 0.31F, -s, -r, 0.61F, s, -r + 0.42F), Wear.box(Wear.RED, 0.31F, -s, r - 0.42F, 0.61F, s, r),
            Wear.box(Wear.RED, 0.33F, -r + 0.2F, -0.2F, 0.59F, r - 0.2F, 0.2F), Wear.box(Wear.RED, 0.34F, -0.2F, -r + 0.2F, 0.58F, 0.2F, r - 0.2F), Wear.box(Wear.STEEL, 0.25F, -0.32F, -0.32F, 0.75F, 0.32F, 0.32F));
        valve.setPos(x + 0.15F, at, mid);
        return new Fitted(box, holder, wheel, rod, tip, strap, valve, m.look().isLow() && m.look() != net.coglings.Look.TRUNDLER, down);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        boolean box = c.has(Upgrade.TOOLBOX), wheel = c.has(Upgrade.WATER_WHEEL), rod = c.has(Upgrade.ROD), valve = c.has(Upgrade.THROTTLE);
        if (c.isInvisible() || m.covered || !(box || wheel || rod || valve)) return;
        Fitted f = fitted.computeIfAbsent(m, HarnessLayer::fit);
        VertexConsumer out = buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET));
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        boolean packed = c.wearsPack() || c.hasFrame();
        ms.pushPose();
        m.toBody(ms);
        if (rod) {
            ms.pushPose();
            if (c.has(Upgrade.ANTENNA)) ms.translate(-Math.signum(f.rod.x) * 1.7F / 16, 0, 0); // side by side
            if (packed) ms.translate(0, 0, -0.9F / 16);
            f.rod.render(ms, out, light, over);
            f.tip.render(ms, out, light, over);
            ms.popPose();
        }
        boolean under = f.low && c.has(Upgrade.LAMPS); // the lanterns hang there
        boolean sunk = packed && !f.low;
        if (box) {
            ms.pushPose();
            if (under || sunk) ms.translate(0, (sunk ? f.down : UNDER) / 16, 0);
            f.box.render(ms, out, light, over);
            ms.popPose();
        }
        if (wheel) {
            if (under || sunk && box) ms.translate(0, 0, (box ? BOX : LANTERN) / 16);
            f.holder.render(ms, out, light, over);
            f.wheel.xRot = switch (c.level().isClientSide ? Weather.at(c) : Weather.Water.NONE) { case STREAM -> age * 0.3F % Mth.TWO_PI; case RAIN -> age * 0.1F % Mth.TWO_PI; default -> 0.2F; };
            f.wheel.render(ms, out, light, over);
        }
        ms.popPose();
        if (!valve) return;
        ms.pushPose();
        m.toArm(ms, false);
        f.strap.render(ms, out, light, over);
        f.valve.xRot = Math.max(0, c.throttled()) * Mth.TWO_PI / 20; // three quarters of a turn from shut to open
        f.valve.render(ms, out, c.throttled() > 0 ? LightTexture.pack(Math.max(8, LightTexture.block(light)), LightTexture.sky(light)) : light, over);
        ms.popPose();
    }
}
