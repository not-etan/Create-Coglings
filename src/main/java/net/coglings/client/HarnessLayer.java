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

/** What upgrades for anyone show low on the back and above it: a toolbox, a water wheel behind that, a rod that reaches over the head; a valve on the left arm and a press on the right; a chimney beside the rod, a little furnace door in front, and a hatch where the toolbox would be. */
class HarnessLayer extends RenderLayer<Cogling, CoglingModel> {
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    HarnessLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    /** How much room the lanterns at the back take, and the toolbox: as far as they reach out, and down. The turning key has two pixels of air behind the back, and goes round as wide as this. */
    private static final float LANTERN = 1.5F, UNDER = 3.2F, BOX = 1.8F, WHEEL = 2, KEY = 4.75F;
    private record Fitted(ModelPart box, ModelPart holder, ModelPart wheel, ModelPart rod, ModelPart tip, ModelPart strap, ModelPart valve, ModelPart chimney, ModelPart[] doors, ModelPart lit, ModelPart unlit, ModelPart glow, ModelPart press, ModelPart hatch, boolean low, float down, ModelPart parasol, ModelPart bellows, ModelPart cat) {}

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

        ModelPart chimney = Fit.part(Wear.box(Wear.COPPER, -1.05F, -0.2F, -0.9F, 1.05F, 2.2F, 0.9F), Wear.box(Wear.BRASS, -1.12F, 0.75F, -0.97F, 1.12F, 1.15F, 0.97F), Wear.box(Wear.COPPER, -0.5F, -4.6F, -0.5F, 0.5F, -0.1F, 0.5F), Wear.box(Wear.BRASS, -0.78F, -5.2F, -0.78F, 0.78F, -4.55F, 0.78F), Wear.box(Wear.COAL, -0.5F, -5.24F, -0.5F, 0.5F, -5.1F, 0.5F));
        chimney.setPos(rod.x, rod.y, rod.z);

        // in the same row: a rolled parasol, bellows with their nozzle up, and a cat of tin
        ModelPart parasol = Fit.part(Wear.box(Wear.BRASS, -0.6F, 0.3F, -0.6F, 0.6F, 1.4F, 0.6F), Wear.box(Wear.WOOD, -0.22F, -1.2F, -0.22F, 0.22F, 2.3F, 0.22F), Wear.box(Wear.WOOD, -0.22F, 2F, -0.22F, 0.22F, 2.45F, 0.9F),
            Wear.box(Wear.RED, -0.85F, -1.6F, -0.85F, 0.85F, -0.9F, 0.85F), Wear.box(Wear.WHITE, -0.72F, -3F, -0.72F, 0.72F, -1.58F, 0.72F), Wear.box(Wear.RED, -0.55F, -4.4F, -0.55F, 0.55F, -2.98F, 0.55F), Wear.box(Wear.LEATHER, -0.8F, -2.5F, -0.8F, 0.8F, -2.15F, 0.8F), Wear.box(Wear.BRASS, -0.2F, -5.2F, -0.2F, 0.2F, -4.35F, 0.2F));
        ModelPart bellows = Fit.part(Wear.box(Wear.WOOD, -1, -2.6F, -0.95F, 1, 1.3F, -0.6F), Wear.box(Wear.WOOD, -1, -2.6F, 0.6F, 1, 1.3F, 0.95F), Wear.box(Wear.LEATHER, -0.85F, -2.3F, -0.62F, 0.85F, 1.1F, 0.62F),
            Wear.box(Wear.BLUE, -0.95F, -1.9F, -0.2F, 0.95F, 1.2F, 0.2F), Wear.box(Wear.BRASS, -0.7F, -3.1F, -0.7F, 0.7F, -2.55F, 0.7F), Wear.box(Wear.BRASS, -0.35F, -4.3F, -0.35F, 0.35F, -3.05F, 0.35F), Wear.box(Wear.WOOD, -0.3F, 1.25F, -0.95F, 0.3F, 2F, -0.6F), Wear.box(Wear.WOOD, -0.3F, 1.25F, 0.6F, 0.3F, 2F, 0.95F));
        ModelPart cat = Fit.part(Wear.box(Wear.BRASS, -0.6F, 0.3F, -0.6F, 0.6F, 1.4F, 0.6F), Wear.box(Wear.ZINC, -0.85F, -1.6F, -0.7F, 0.85F, 0.35F, 0.95F), Wear.box(Wear.ZINC, -0.75F, -2.1F, -0.85F, 0.75F, -1.5F, 0.5F), Wear.box(Wear.ZINC, -1, -3.5F, -1.2F, 1, -2, 0.35F),
            Wear.box(Wear.ZINC, -0.98F, -4.15F, -0.6F, -0.4F, -3.45F, -0.15F), Wear.box(Wear.ZINC, 0.4F, -4.15F, -0.6F, 0.98F, -3.45F, -0.15F), Wear.box(Wear.GOLD, -0.7F, -3.05F, -1.28F, -0.25F, -2.65F, -1.1F), Wear.box(Wear.GOLD, 0.25F, -3.05F, -1.28F, 0.7F, -2.65F, -1.1F), Wear.box(Wear.STEEL, -0.22F, -2.55F, -1.35F, 0.22F, -2.2F, -1.1F),
            Wear.box(Wear.RED, -0.8F, -2.1F, -0.9F, 0.8F, -1.8F, 0.55F), Wear.box(Wear.ZINC, -0.25F, -0.1F, 0.9F, 0.25F, 0.3F, 1.7F), Wear.box(Wear.ZINC, -0.25F, -2, 1.35F, 0.25F, 0, 1.75F));
        for (ModelPart p : new ModelPart[] {parasol, bellows, cat}) p.setPos(rod.x, rod.y, rod.z);

        // the door of a furnace, of iron or brass, with a fire or a glowing wire behind its bars
        boolean behind = m.look().isLow() && m.look() != net.coglings.Look.TRUNDLER; // as the lanterns do
        float waist = m.look() == net.coglings.Look.COILER ? -5.2F : m.waist(), belly = waist + 1.3F, front = behind ? -99 : 99; // it hangs under the gauge
        for (float q : new float[] {-1.5F, 0, 1.5F}) for (float h = -0.3F; h < 2.4F; h += 0.6F) front = behind ? Math.max(front, WaistLayer.face(m, q, waist + h, true)) : Math.min(front, WaistLayer.face(m, q, waist + h, false));
        if (m.made != null && !behind) front = Math.min(front, m.made.surface(true, 0, 1.9F, belly - 1.5F, belly + 1.5F, front)); // the gauge as well
        float sits = front; // as deep as the belly lies behind that: the stove stands on it, and nowhere is there air behind
        for (float q = -1.5F; q < 1.6F; q += 0.75F) for (float h = belly - 1.2F; h < belly + 1.3F; h += 0.6F) {
            float there = WaistLayer.face(m, q, h, behind);
            if (m.made != null) there = m.made.surface(!behind, q, 0.3F, h - 0.25F, h + 0.25F, there);
            sits = behind ? Math.min(sits, there) : Math.max(sits, there);
        }
        float deep = Math.clamp(Math.abs(sits - front) + 1.25F, 0.9F, 6);
        ModelPart[] doors = new ModelPart[2];
        for (int i = 0; i < 2; i++) {
            int of = i == 0 ? Wear.IRON : Wear.BRASS;
            doors[i] = Fit.part(Wear.box(of, -1.9F, -1.5F, -0.5F, 1.9F, -1, 0.2F), Wear.box(of, -1.9F, 1, -0.5F, 1.9F, 1.5F, 0.2F), Wear.box(of, -1.9F, -1.02F, -0.49F, -1.4F, 1.02F, 0.2F), Wear.box(of, 1.4F, -1.02F, -0.49F, 1.9F, 1.02F, 0.2F),
                Wear.box(of, -0.65F, -1.02F, -0.45F, -0.35F, 1.02F, 0), Wear.box(of, 0.35F, -1.02F, -0.45F, 0.65F, 1.02F, 0), Wear.box(Wear.STEEL, 1.5F, -0.3F, -0.75F, 1.8F, 0.3F, -0.45F), Wear.box(of, -1.75F, -1.35F, 0.19F, 1.75F, 1.35F, deep), Wear.box(Wear.LEATHER, -1.2F, -1.9F, 0.3F, -0.6F, -1.4F, 0.7F), Wear.box(Wear.LEATHER, 0.6F, -1.9F, 0.3F, 1.2F, -1.4F, 0.7F));
        }
        ModelPart lit = Fit.part(Wear.box(Wear.LAMP, -1.41F, -1.01F, -0.25F, 1.41F, 1.01F, 0.1F)), unlit = Fit.part(Wear.box(Wear.COAL, -1.41F, -1.01F, -0.2F, 1.41F, 1.01F, 0.1F));
        ModelPart glow = Fit.part(Wear.box(Wear.RED, -1.41F, -0.65F, -0.3F, 1.41F, -0.35F, 0), Wear.box(Wear.RED, -1.41F, 0.35F, -0.3F, 1.41F, 0.65F, 0));
        for (ModelPart p : new ModelPart[] {doors[0], doors[1], lit, unlit, glow}) {
            p.setPos(0, belly, front + (behind ? 0.95F : -0.95F));
            if (behind) p.yRot = Mth.PI;
        }

        // the press: a plate on a screw, on the outside of the right arm
        float[] right = m.bounds(m.arm(true));
        float pat = right[1] + Math.min(3.1F, (right[4] - right[1]) * 0.45F);
        float[] ra = m.slice(m.arm(true), pat - 0.5F, pat + 0.5F);
        float rx = ra[0] - g, rmid = (ra[2] + ra[5]) / 2;
        ModelPart press = Fit.part(Wear.box(Wear.LEATHER, rx, pat - 0.45F, ra[2] - g, ra[3] + g, pat + 0.45F, ra[5] + g), Wear.box(Wear.IRON, rx - 0.9F, pat - 1.55F, rmid - 0.95F, rx + 0.05F, pat - 1.1F, rmid + 0.95F),
            Wear.box(Wear.BRASS, rx - 0.65F, pat - 1.1F, rmid - 0.3F, rx - 0.05F, pat + 0.35F, rmid + 0.3F), Wear.box(Wear.STEEL, rx - 0.85F, pat + 0.35F, rmid - 0.8F, rx + 0.04F, pat + 0.75F, rmid + 0.8F), Wear.box(Wear.IRON, rx - 0.9F, pat + 1.15F, rmid - 0.95F, rx + 0.05F, pat + 1.6F, rmid + 0.95F),
            Wear.box(Wear.IRON, rx - 0.5F, pat - 1.12F, rmid - 0.9F, rx - 0.1F, pat + 1.17F, rmid - 0.62F), Wear.box(Wear.IRON, rx - 0.5F, pat - 1.12F, rmid + 0.62F, rx - 0.1F, pat + 1.17F, rmid + 0.9F));

        ModelPart hatch = Fit.part(Wear.box(Wear.IRON, -1.9F, -1.3F, 0.05F, 1.9F, 1.35F, 0.55F), Wear.box(Wear.BRASS, -1.5F, -0.95F, 0.3F, 1.5F, 1.05F, 0.85F), Wear.box(Wear.STEEL, -1.2F, -1.55F, 0.2F, -0.6F, -1.1F, 0.9F), Wear.box(Wear.STEEL, 0.6F, -1.55F, 0.2F, 1.2F, -1.1F, 0.9F), Wear.box(Wear.STEEL, -0.5F, 0.45F, 0.8F, 0.5F, 0.75F, 1.1F));
        hatch.setPos(0, y, z);
        return new Fitted(box, holder, wheel, rod, tip, strap, valve, chimney, doors, lit, unlit, glow, press, hatch, m.look().isLow() && m.look() != net.coglings.Look.TRUNDLER, down, parasol, bellows, cat);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        boolean box = c.has(Upgrade.TOOLBOX), wheel = c.has(Upgrade.WATER_WHEEL), rod = c.has(Upgrade.ROD), valve = c.has(Upgrade.THROTTLE);
        boolean boiler = c.has(Upgrade.BOILER), furnace = c.has(Upgrade.FURNACE), press = c.has(Upgrade.PRESS), hatch = c.has(Upgrade.SCRAP) && !box, parasol = c.has(Upgrade.PARASOL), bellows = c.has(Upgrade.BELLOWS), cat = c.has(Upgrade.CAT);
        if (c.isInvisible() || m.covered || !(box || wheel || rod || valve || boiler || furnace || press || hatch || parasol || bellows || cat)) return;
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
        if (boiler) {
            ms.pushPose();
            float aside = (c.has(Upgrade.ANTENNA) ? 2 : 0) + (rod ? 2 : 0);
            ms.translate(-Math.signum(f.rod.x) * aside / 16, 0, packed ? -0.9F / 16 : 0);
            f.chimney.render(ms, out, light, over);
            ms.popPose();
        }
        float aside = (c.has(Upgrade.ANTENNA) ? 2 : 0) + (rod ? 2 : 0) + (boiler ? 2.3F : 0);
        for (int i = 0; i < 3; i++) if (i == 0 ? parasol : i == 1 ? bellows : cat) { // side by side, whatever else stands there
            if (i != 0 || c.charm.brolly < 0.3F) { // it is open over its head
                ms.pushPose();
                ms.translate(-Math.signum(f.rod.x) * aside / 16, 0, packed ? -0.9F / 16 : 0);
                (i == 0 ? f.parasol : i == 1 ? f.bellows : f.cat).render(ms, out, light, over);
                ms.popPose();
            }
            aside += i == 0 ? 2 : 2.2F;
        }
        if (furnace) {
            boolean fine = c.has(Upgrade.PRECISION_FURNACE), hot = c.isSmelting();
            ms.pushPose();
            f.doors[fine ? 1 : 0].render(ms, out, light, over);
            if (hot && !fine) f.lit.render(ms, out, LightTexture.FULL_BRIGHT, over);
            else f.unlit.render(ms, out, light, over);
            if (fine) f.glow.render(ms, out, hot ? LightTexture.FULL_BRIGHT : light, over);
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
        if (hatch) {
            ms.pushPose();
            if (under || sunk) ms.translate(0, (sunk ? f.down : UNDER) / 16, 0);
            f.hatch.render(ms, out, light, over);
            ms.popPose();
        }
        if (wheel) {
            if (under || sunk && (box || hatch)) ms.translate(0, 0, (box || hatch ? BOX : LANTERN) / 16);
            f.holder.render(ms, out, light, over);
            f.wheel.xRot = switch (c.level().isClientSide ? Weather.at(c) : Weather.Water.NONE) { case STREAM -> age * 0.3F % Mth.TWO_PI; case RAIN -> age * 0.1F % Mth.TWO_PI; default -> 0.2F; };
            f.wheel.render(ms, out, light, over);
        }
        ms.popPose();
        if (press) {
            ms.pushPose();
            m.toArm(ms, true);
            f.press.render(ms, out, light, over);
            ms.popPose();
        }
        if (!valve) return;
        ms.pushPose();
        m.toArm(ms, false);
        f.strap.render(ms, out, light, over);
        f.valve.xRot = Math.max(0, c.throttled()) * Mth.TWO_PI / 20; // three quarters of a turn from shut to open
        f.valve.render(ms, out, c.throttled() > 0 ? LightTexture.pack(Math.max(8, LightTexture.block(light)), LightTexture.sky(light)) : light, over);
        ms.popPose();
    }
}
