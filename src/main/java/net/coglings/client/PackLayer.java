package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.Look;
import net.coglings.Upgrade;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.fluids.FluidStack;

/** The Tank Pack and the Battery Pack: two cylinders on its back with the key between them, held by straps and a belt. Low, long ones have them on top. */
public class PackLayer extends RenderLayer<Cogling, CoglingModel> {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/upgrades.png");
    private static final float CAP = 0.95F, HOOP = 0.6F;
    private static final int LAMPS = 6;
    private final Map<Look, Fitted> fitted = new EnumMap<>(Look.class);

    PackLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    /** Made to measure for one look. The lamps go in pairs from the bottom up. Each is there twice: off and on. Fluid is shown in "glass", from x0 y0 z0 to x1 y1 z1; measured from where the pack stands. */
    record Fitted(Fit.Pack pack, ModelPart belt, ModelPart tank, ModelPart battery, ModelPart[] dark, ModelPart[] lit, List<float[]> glass) {}

    static Fitted fit(CoglingModel m, Look look) { return fit(m, look, false); }

    /** @param crate the shaft is made longer for a crate */
    static Fitted fit(CoglingModel m, Look look, boolean crate) {
        Fit f = Fit.of(look);
        Fit.Pack r = f.pack();
        List<ModelPart.Cube> belt = new ArrayList<>(), tank = new ArrayList<>(), battery = new ArrayList<>(), both = new ArrayList<>();
        float x = r.x(), in = r.r() - 0.22F, s = in * 0.86F, low = -CAP, high = -r.h() + CAP, front = -r.r() - 0.25F;
        if (r.straps()) {
            List<float[]> round = m.around(r.belt());
            float top = 99, back = -99;
            for (float[] c : round) {
                belt.add(Fit.box(0, 48, 8, 1, 6, c[0] - 0.2F, r.belt() - 0.5F, c[2] - 0.2F, c[3] + 0.2F, r.belt() + 0.5F, c[5] + 0.2F));
                top = Math.min(top, c[1]);
                back = Math.max(back, c[5]);
            }
            belt.add(Fit.box(0, 0, 2, 2, 3, -0.7F, m.keyAt().y - 0.7F, back - 0.1F, 0.7F, m.keyAt().y + 0.7F, m.keyAt().z + m.keyOut(crate) + 0.3F)); // a sleeve for the longer shaft
            for (Fit.Spot p : new Fit.Spot[] {f.strap(), f.pins()}) belt.add(Fit.box(48, 24, 1, 3, 1, p.x() - 0.6F, top, p.z() - 0.22F, p.x() + 0.6F, r.belt() + 0.45F, p.z() + 0.1F)); // the pins sit on the left one
            both.add(Fit.box(48, 24, 1, 3, 1, -x - 1, -r.h() + 0.5F, back - r.z() - 0.05F, x + 1, -0.5F, front + 0.35F)); // the board they are fastened to
        } else {
            if (!look.carriesOnTop()) belt.add(Fit.box(0, 0, 2, 2, 3, -0.6F, m.keyAt().y - 0.6F, m.keyAt().z - 0.3F, 0.6F, m.keyAt().y + 0.6F, m.keyAt().z + m.keyOut(crate) + 0.3F));
            both.add(Fit.box(20, 22, 1, 1, 1, -x - r.r() - 0.3F, -0.5F, -r.r() - 0.2F, x + r.r() + 0.3F, 0.35F, r.r() + 0.2F)); // a tray
        }

        List<float[]> glass = new ArrayList<>();
        ModelPart[] dark = new ModelPart[LAMPS], lit = new ModelPart[LAMPS];
        for (int side = -1; side <= 1; side += 2) {
            float at = side * x;
            for (int end = 0; end < 2; end++) {
                float a = end == 0 ? -r.h() : low, b = a + CAP;
                Fit.round(tank, 32, 24, at, a, b, r.r());
                Fit.round(battery, 40, 24, at, a, b, r.r());
            }
            battery.add(Fit.box(side < 0 ? 14 : 8, 40, 1, 2, 2, at - 0.55F, -r.h() - 0.4F, -0.55F, at + 0.55F, -r.h(), 0.55F)); // the poles
            tank.add(Fit.box(0, 0, 1, 1, 1, at - 0.45F, -r.h() - 0.4F, -0.45F, at + 0.45F, -r.h(), 0.45F)); // the valves
            for (int i = 0; i < 4; i++) { // bars round the glass
                float bx = at + (i % 2 == 0 ? -in : in - 0.22F), bz = i < 2 ? -in : in - 0.35F;
                tank.add(Fit.box(32, 0, 1, 8, 1, bx, high, bz, bx + 0.22F, low, bz + 0.22F));
            }
            float mid = (low + high) / 2;
            Fit.round(tank, 48, 24, at, mid - HOOP / 2, mid + HOOP / 2, in + 0.06F);
            tank.add(Fit.box(20, 40, 1, 1, 1, at - s * 0.6F, high + 0.3F, in - 0.12F, at - s * 0.2F, mid - HOOP, in - 0.05F)); // light on the glass
            glass.add(new float[] {at - s, high, -s, at + s, low, in - 0.14F});
            battery.add(Fit.box(32, 30, 1, 3, 3, at - s, high, -s, at + s, low, s));
            float step = (low - high) / (LAMPS / 2F);
            for (int i = 0; i < LAMPS / 2; i++) {
                List<ModelPart.Cube> off = new ArrayList<>(), on = new ArrayList<>();
                Fit.round(off, 56, 30, at, low - (i + 1) * step + 0.14F, low - i * step - 0.14F, in);
                Fit.round(on, 56, 24, at, low - (i + 1) * step + 0.14F, low - i * step - 0.14F, in + 0.05F);
                int n = 2 * i + (side + 1) / 2;
                dark[n] = Fit.part(off);
                lit[n] = Fit.part(on);
            }
        }
        both.add(Fit.box(0, 0, 1, 1, 1, -x + r.r() - 0.3F, -r.h() + 0.15F, -0.35F, x - r.r() + 0.3F, -r.h() + 0.8F, 0.35F)); // the pipe from one to the other
        tank.addAll(both);
        battery.addAll(both);

        return new Fitted(r, Fit.part(belt), Fit.part(tank), Fit.part(battery), dark, lit, glass);
    }

    /** To where the pack stands, leaning as it does. */
    static void toPack(PoseStack ms, Fitted f) {
        ms.translate(0, f.pack.y() / 16, f.pack.z() / 16);
        ms.mulPose(Axis.XP.rotation(f.pack.lean()));
    }

    /** To where the pack stands on the body; returns how high it reaches from there. */
    public static float toPeak(PoseStack ms, Look look) {
        Fit.Pack p = Fit.of(look).pack();
        ms.translate(0, p.y() / 16, p.z() / 16);
        ms.mulPose(Axis.XP.rotation(p.lean()));
        return -p.h() - 0.4F;
    }

    /** Everything but the fluid. */
    static void draw(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, boolean tank, float charge) {
        f.belt.render(ms, out, light, over);
        ms.pushPose();
        toPack(ms, f);
        (tank ? f.tank : f.battery).render(ms, out, light, over);
        int full = tank || charge <= 0 ? 0 : Mth.ceil(charge * LAMPS - 0.1F);
        if (!tank) for (int i = 0; i < LAMPS; i++) (i < full ? f.lit : f.dark)[i].render(ms, out, i < full ? LightTexture.FULL_BRIGHT : light, over);
        ms.popPose();
    }

    /** The part of a glass that is full. */
    static float[] level(float[] g, float share, boolean floats) {
        float d = (g[4] - g[1]) * (1 - Mth.clamp(share, 0.08F, 1));
        return floats ? new float[] {g[0], g[1], g[2], g[3], g[4] - d, g[5]} : new float[] {g[0], g[1] + d, g[2], g[3], g[4], g[5]};
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        boolean tank = c.has(Upgrade.TANK);
        if (!tank && !c.has(Upgrade.BATTERY) || c.isInvisible()) return;
        CoglingModel m = getParentModel();
        Fitted f = fitted.computeIfAbsent(c.look(), l -> fit(m, l));
        ms.pushPose();
        m.toBody(ms);
        draw(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, LivingEntityRenderer.getOverlayCoords(c, 0), f, tank, c.batteryShare());
        FluidStack fluid = tank ? c.shownFluid() : FluidStack.EMPTY;
        if (!fluid.isEmpty()) { // last, because it is drawn into a buffer of its own
            boolean floats = fluid.getFluidType().isLighterThanAir();
            toPack(ms, f);
            for (float[] g : f.glass) pour(ms, buf, light, fluid, level(g, c.tankShare(), floats));
        }
        ms.popPose();
    }

    private static void pour(PoseStack ms, MultiBufferSource buf, int light, FluidStack fluid, float[] b) {
        ms.pushPose();
        ms.scale(-1, -1, 1);
        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(fluid, -b[3] / 16, -b[4] / 16, b[2] / 16, -b[0] / 16, -b[1] / 16, b[5] / 16, buf, ms, light, false, false);
        ms.popPose();
    }
}
