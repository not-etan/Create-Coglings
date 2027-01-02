package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.Upgrade;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.fluids.FluidStack;

/** The Tank Pack and the Winding Pack: two tanks or two big springs on its back with the key between them, held by straps and a belt. Low, long ones have them on top. */
public class PackLayer extends RenderLayer<Cogling, CoglingModel> {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/upgrades.png");
    private static final float CAP = 0.95F, HOOP = 0.6F;
    /** How thick the wire of the spring is, and the plate on top of it. */
    private static final float WIRE = 0.5F, PLATE = 0.4F;
    private static final int PIECES = 8;
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    PackLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    /** Made to measure for one look. Fluid is shown in "glass", from x0 y0 z0 to x1 y1 z1; measured from where the pack stands. */
    record Fitted(Fit.Pack pack, ModelPart belt, ModelPart tank, ModelPart battery, Spring spring, List<float[]> glass) {}

    /** A coil under a plate, the same on both sides: a few straight pieces of wire for each turn. It stands from "low" up to "high" when it is loose, and is pressed together as it is wound. */
    record Spring(ModelPart[] wire, ModelPart plate, float x, float low, float high, int turns) {
        void render(PoseStack ms, VertexConsumer out, int light, int over, float share) {
            float loose = low - high - PLATE - WIRE, tight = turns * WIRE, tall = Mth.lerp(Mth.clamp(share, 0, 1), loose, Math.min(loose, tight));
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i <= turns * wire.length; i++) {
                    ModelPart w = wire[i % wire.length];
                    w.setPos(side * x, low - tall * i / (turns * wire.length), 0);
                    w.render(ms, out, light, over);
                }
                plate.setPos(side * x, low - tall - WIRE, 0);
                plate.render(ms, out, light, over);
            }
        }
    }

    static Fitted fit(CoglingModel m) { return fit(m, false); }

    /** @param crate the shaft is made longer for a crate */
    static Fitted fit(CoglingModel m, boolean crate) {
        Fit f = Fit.of(m);
        Fit.Pack r = f.pack();
        List<ModelPart.Cube> belt = new ArrayList<>(), tank = new ArrayList<>(), battery = new ArrayList<>(), both = new ArrayList<>();
        float x = r.x(), in = r.r() - 0.22F, s = in * 0.86F, low = -CAP, high = -r.h() + CAP, front = -r.r() - 0.25F;
        if (r.straps()) {
            List<float[]> round = m.around(r.belt());
            float top = 99, back = -99, e = m.made == null ? 0 : 0.06F; // a little more on mixed ones, or it flickers against what stands out from their chests as far as a belt
            for (float[] c : round) {
                belt.add(Fit.box(0, 48, 8, 1, 6, c[0] - 0.2F - e, r.belt() - 0.5F - e, c[2] - 0.2F - e, c[3] + 0.2F + e, r.belt() + 0.5F + e, c[5] + 0.2F + e));
                top = Math.min(top, c[1]);
                back = Math.max(back, c[5]);
            }
            belt.add(Fit.box(0, 0, 2, 2, 3, -0.7F, m.keyAt().y - 0.7F, back - 0.1F, 0.7F, m.keyAt().y + 0.7F, m.keyAt().z + m.keyOut(crate) + 0.3F)); // a sleeve for the longer shaft
            for (Fit.Spot p : new Fit.Spot[] {f.strap(), f.pins()}) belt.add(Fit.box(48, 24, 1, 3, 1, p.x() - 0.6F, top, p.z() - 0.22F - e, p.x() + 0.6F, r.belt() + 0.45F, p.z() + 0.1F + e)); // the pins sit on the left one
            both.add(Fit.box(48, 24, 1, 3, 1, -x - 1, -r.h() + 0.5F, back - r.z() - 0.05F, x + 1, -0.5F, front + 0.35F + e)); // the board they are fastened to
        } else {
            if (!m.look().carriesOnTop()) belt.add(Fit.box(0, 0, 2, 2, 3, -0.62F, m.keyAt().y - 0.62F, m.keyAt().z - 0.3F, 0.62F, m.keyAt().y + 0.62F, m.keyAt().z + m.keyOut(crate) + 0.3F));
            both.add(Fit.box(20, 22, 1, 1, 1, -x - r.r() - 0.3F, -0.5F, -r.r() - 0.2F, x + r.r() + 0.3F, 0.35F, r.r() + 0.2F)); // a tray
        }

        List<float[]> glass = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            float at = side * x;
            for (int end = 0; end < 2; end++) {
                float a = end == 0 ? -r.h() : low, b = a + CAP;
                Fit.round(tank, 32, 24, at, a, b, r.r());
                Fit.round(battery, 40, 24, at, a, b, r.r());
            }
            battery.add(Fit.box(14, 40, 1, 2, 2, at - 0.55F, -r.h() - 0.4F, -0.55F, at + 0.55F, -r.h(), 0.55F)); // the nuts on the rods
            tank.add(Fit.box(0, 0, 1, 1, 1, at - 0.45F, -r.h() - 0.4F, -0.45F, at + 0.45F, -r.h(), 0.45F)); // the valves
            for (int i = 0; i < 4; i++) { // bars round the glass
                float bx = at + (i % 2 == 0 ? -in : in - 0.22F), bz = i < 2 ? -in : in - 0.35F;
                tank.add(Fit.box(32, 0, 1, 8, 1, bx, high, bz, bx + 0.22F, low, bz + 0.22F));
            }
            float mid = (low + high) / 2;
            Fit.round(tank, 48, 24, at, mid - HOOP / 2, mid + HOOP / 2, in + 0.06F);
            tank.add(Fit.box(20, 40, 1, 1, 1, at - s * 0.6F, high + 0.3F, in - 0.12F, at - s * 0.2F, mid - HOOP, in - 0.05F)); // light on the glass
            glass.add(new float[] {at - s, high, -s, at + s, low, in - 0.14F});
            battery.add(Fit.box(32, 30, 1, 3, 3, at - 0.45F, high, -0.45F, at + 0.45F, low, 0.45F)); // the rod the spring sits on
            for (int i = 0; i < 4; i++) { // and what guides the plate
                float bx = at + (i % 2 == 0 ? -in : in - 0.24F), bz = i < 2 ? -in : in - 0.24F;
                battery.add(Fit.box(0, 0, 1, 8, 1, bx, high, bz, bx + 0.24F, low, bz + 0.24F));
            }
        }
        both.add(Fit.box(0, 0, 1, 1, 1, -x + r.r() - 0.3F, -r.h() + 0.15F, -0.35F, x - r.r() + 0.3F, -r.h() + 0.8F, 0.35F)); // the pipe from one to the other
        tank.addAll(both);
        battery.addAll(both);

        ModelPart[] wire = new ModelPart[PIECES];
        float mid = in - 0.45F, half = mid * (float) Math.tan(Math.PI / PIECES) + 0.14F;
        for (int i = 0; i < PIECES; i++) {
            wire[i] = Fit.part(Fit.box(56, 24, 1, 3, 3, -half, -WIRE, mid - 0.27F, half, 0, mid + 0.27F));
            wire[i].yRot = Mth.TWO_PI * i / PIECES;
        }
        List<ModelPart.Cube> plate = new ArrayList<>();
        Fit.round(plate, 40, 24, 0, -PLATE, 0, in);
        Spring spring = new Spring(wire, Fit.part(plate), x, low, high, Math.max(2, Math.round((low - high - PLATE) / 0.95F)));
        return new Fitted(r, Fit.part(belt), Fit.part(tank), Fit.part(battery), spring, glass);
    }

    /** To where the pack stands, leaning as it does. */
    static void toPack(PoseStack ms, Fitted f) {
        ms.translate(0, f.pack.y() / 16, f.pack.z() / 16);
        ms.mulPose(Axis.XP.rotation(f.pack.lean()));
    }

    /** To where the pack stands on the body; returns how high it reaches from there. */
    public static float toPeak(PoseStack ms, CoglingModel m) {
        Fit.Pack p = Fit.of(m).pack();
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
        if (!tank) f.spring.render(ms, out, light, over, charge);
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
        if (!tank && !c.has(Upgrade.BATTERY) || c.isInvisible() || getParentModel().covered) return;
        CoglingModel m = getParentModel();
        Fitted f = fitted.computeIfAbsent(m, PackLayer::fit);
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
