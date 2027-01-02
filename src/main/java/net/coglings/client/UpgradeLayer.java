package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Look;
import net.coglings.Upgrade;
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
import net.minecraft.util.Mth;

/** The upgrades that can be seen on the outside. They are fitted to the size of whatever body wears them, so every look has them. */
class UpgradeLayer extends RenderLayer<Cogling, CoglingModel> {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/upgrades.png");
    private static final int BRASS = 0, COPPER = 32;
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    UpgradeLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    /** One set of parts, made to measure. The first of each pair is for the right side. Glass, plates and soles are on the sheet called gear. */
    record Fitted(ModelPart lens, ModelPart glass, ModelPart strap, ModelPart dial, ModelPart needle, ModelPart[] gears, ModelPart[] wheels, ModelPart[] pads, @Nullable ModelPart skirts, ModelPart[] soles, ModelPart[] cleats, ModelPart[] seals, List<Fit.Gear> on, List<Fit.Tyre> tyres, @Nullable Track track) {}

    /** Bars that go round with a belt, and the tread that is pulled over it: rubber, lugs and what holds them. */
    record Track(Fit.Track way, ModelPart bar, ModelPart rubber, ModelPart clamp) {}

    /** How far down the arm something is worn like a watch. */
    static float wrist(Look look) { return look.isLow() || look == Look.DIVER ? 1.55F : switch (look) { case UNICOG -> 3.1F; case KETTLE -> 1.8F; default -> 2.5F; }; }

    static Fitted fit(CoglingModel m) {
        Look look = m.look();
        // the lens: a short brass tube with the glass in front
        Fit.Spot e = Fit.lens(m);
        float r = Fit.lensSize(m), s = r * 0.68F;
        ModelPart lens = Fit.part(Fit.box(BRASS, 0, 3, 3, 1, -r, -s, -0.9F, r, s, 0.2F), Fit.box(BRASS, 0, 3, 3, 1, -s, -r, -0.88F, s, r, 0.2F), Fit.box(COPPER, 0, 3, 3, 1, -r * 0.82F, -s * 0.82F, -1.4F, r * 0.82F, s * 0.82F, -0.9F), Fit.box(COPPER, 0, 3, 3, 1, -s * 0.82F, -r * 0.82F, -1.38F, s * 0.82F, r * 0.82F, -0.9F), Fit.box(COPPER, 0, 1, 1, 1, -r - 0.45F, -0.4F, -0.7F, -r + 0.1F, 0.4F, 0));
        ModelPart glass = Fit.part(Fit.box(43, 8, 6, 6, 1, -r * 0.84F, -r * 0.84F, -1.43F, r * 0.84F, r * 0.84F, -1.4F, Direction.NORTH));
        for (ModelPart p : new ModelPart[] {lens, glass}) p.setPos(e.x(), e.y(), e.z());

        // the speedometer: worn like a watch, above the right wrist
        boolean pincers = look.isLow() || look == Look.DIVER;
        float wrist = wrist(look), thick = look == Look.KETTLE ? 1.65F : 1.15F, wide = pincers ? 1.2F : 1.4F;
        ModelPart strap = Fit.part(Fit.box(48, 24, 1, 3, 3, -1.15F, wrist - 0.5F, -thick, 1.15F, wrist + 0.5F, thick));
        float out = 0; // how much thicker its arm is there
        if (m.made != null) {
            float[] a = m.slice(m.arm(true), wrist - 0.5F, wrist + 0.5F);
            strap = Fit.part(Fit.box(48, 24, 1, 3, 3, a[0] - 0.19F, wrist - 0.5F, a[2] - 0.19F, a[3] + 0.19F, wrist + 0.5F, a[5] + 0.19F));
            out = a[0] + 1;
        }
        ModelPart dial = Fit.part(Fit.box(0, 16, 1, 4, 4, -1.75F, -wide, -wide, -1.1F, wide, wide)), needle = Fit.part(Fit.box(20, 16, 1, 1, 1, -1.85F, -wide * 0.72F, -0.18F, -1.7F, 0.2F, 0.18F));
        dial.setPos(out, wrist, 0);
        needle.setPos(out, wrist + 0.1F, 0);

        // plates over the shoulders; a shell gets a skirt of them along each side
        ModelPart[] pads = new ModelPart[2];
        float half = look == Look.UNICOG || pincers ? 1.5F : 1, deep = look == Look.KETTLE ? 1.5F : half;
        for (int i = 0; i < 2; i++) {
            float up = m.bounds(m.arm(i == 0))[1], d = i == 0 ? -1 : 1;
            if (m.made != null) {
                float[] a = m.slice(m.arm(i == 0), up, up + 1.6F);
                half = Math.max(-a[0], a[3]);
                deep = Math.max(-a[2], a[5]);
            }
            float more = m.made == null ? 0 : 0.04F; // or they flicker against pauldrons of the same size
            float in = -d * (half + 0.1F + more), far = d * (half + 0.75F + more), mid = d * (half + 0.4F + more);
            pads[i] = Fit.part(Fit.box(0, 14, 4, 2, 4, Math.min(in, mid), up - 0.5F - more, -deep - 0.4F - more, Math.max(in, mid), up + 0.9F + more, deep + 0.4F + more), Fit.box(0, 14, 4, 2, 4, Math.min(d * 0.2F, far), up + 0.8F, -deep - 0.2F - more, Math.max(d * 0.2F, far), up + 1.8F + more, deep + 0.2F + more));
        }
        ModelPart skirts = look == Look.SCUTTLER ? Fit.part(Fit.box(16, 14, 1, 3, 11, -7.4F, -1.9F, -3.15F, -6.9F, 1.1F, 7.9F), Fit.box(16, 14, 1, 3, 11, 6.9F, -1.9F, -3.15F, 7.4F, 1.1F, 7.9F)) : null;

        // rubber round the shoulder joints, held by a copper ring
        ModelPart[] seals = new ModelPart[2];
        for (int i = 0; i < 2; i++) {
            float[] a = m.bounds(m.arm(i == 0));
            if (m.made != null) {
                float up = a[1];
                a = m.slice(m.arm(i == 0), up + 1.6F, up + 3.05F);
                a[1] = up;
            }
            float y = a[1] + 1.95F, g = 0.32F, h = 0.17F;
            seals[i] = Fit.part(Fit.box(42, 16, 3, 1, 4, a[0] - g, y, a[2] - g, a[3] + g, y + 0.75F, a[5] + g), Fit.box(COPPER, 0, 3, 1, 3, a[0] - h, y - 0.35F, a[2] - h, a[3] + h, y + 1.1F, a[5] + h));
        }

        // cogs at the ankles, on the knees of a Scuttler, on the axles of those with wheels
        boolean rolls = m.feet().isEmpty();
        List<Fit.Gear> on = Fit.gears(m);
        List<Fit.Tyre> tyres = Fit.tyres(m);
        ModelPart[] gears = new ModelPart[rolls ? on.size() : m.feet().size()], wheels = new ModelPart[gears.length];
        for (int i = 0; i < gears.length; i++) {
            float d = rolls ? on.get(i).side() : i % 2 == 0 ? -1 : 1, at = rolls ? on.get(i).at() : look == Look.SCUTTLER ? 3.6F : 1.5F;
            gears[i] = cog(d * at, d * (at + (rolls ? 0.3F : 0.55F)), rolls ? on.get(i).r() : 1.35F);
            wheels[i] = flywheel(d * at, d * (at + (rolls ? 0.3F : 0.55F)), rolls ? on.get(i).r() : 1.5F);
            if (!rolls && m.made != null) { // just above the boot
                float[] f = m.bounds(m.feet().get(i));
                float y = f[4] - 1.9F;
                f = m.slice(m.feet().get(i), y - 0.5F, y + 0.5F);
                gears[i] = cog(d < 0 ? f[0] : f[3], d < 0 ? f[0] - 0.55F : f[3] + 0.55F, 1.35F);
                gears[i].setPos(0, y, (f[2] + f[5]) / 2);
                wheels[i] = flywheel(d < 0 ? f[0] : f[3], d < 0 ? f[0] - 0.55F : f[3] + 0.55F, 1.5F);
                wheels[i].setPos(0, y, (f[2] + f[5]) / 2);
                continue;
            }
            for (ModelPart p : new ModelPart[] {gears[i], wheels[i]}) p.setPos(0, rolls ? 0 : look == Look.SCUTTLER ? -1 : 3.1F, rolls || look == Look.SCUTTLER ? 0 : -0.3F);
        }

        // soles that stick, with two claws at the toes; tyres for wheels
        ModelPart[] soles = new ModelPart[rolls ? tyres.size() : m.feet().size()], cleats = new ModelPart[soles.length];
        for (int i = 0; i < soles.length; i++) {
            if (rolls) {
                Fit.Tyre t = tyres.get(i);
                Map<String, ModelPart> tread = new java.util.HashMap<>(), clamps = new java.util.HashMap<>();
                float step = 360F / t.lugs(), long_ = t.out() * (float) Math.tan(Math.PI / t.lugs()) + 0.04F, w = t.half(), lug = long_ * 0.62F, rim = Math.min(0.45F, long_ * 0.5F);
                for (int k = 0; k < t.lugs(); k++) { // rubber with lugs, pulled over the whole wheel
                    float broad = w - 0.02F * (k % 2);
                    tread.put("t" + k, around(k * step, Fit.box(12, 40, 4, 1, 3, -broad, -t.out(), -long_, broad, -t.in(), long_), Fit.box(0, 40, 4, 1, 2, -w - 0.12F, -t.lug(), -lug, w + 0.12F, -t.out() + 0.3F, lug)));
                    if (k % (t.lugs() / 4) == 0 && k / (t.lugs() / 4) < 4 && w > 1.2F) clamps.put("c" + k, around(k * step + step / 2, Fit.box(COPPER, 0, 1, 2, 1, -w - 0.22F, -t.out() + 0.1F, -rim, -w + 0.15F, -t.in() + 0.2F, rim), Fit.box(COPPER, 0, 1, 2, 1, w - 0.15F, -t.out() + 0.1F, -rim, w + 0.22F, -t.in() + 0.2F, rim))); // that hold it
                }
                soles[i] = new ModelPart(List.of(), tread);
                cleats[i] = new ModelPart(List.of(), clamps);
            } else {
                float[] f = m.tip(m.feet().get(i));
                float in = 0.22F, low = f[4], x = (f[0] + f[3]) / 2, w = (f[3] - f[0]) * 0.28F, claw = look == Look.SCUTTLER ? 0.22F : 0.35F;
                soles[i] = Fit.part(Fit.box(42, 16, 3, 1, 4, f[0] - in, low - 0.65F, f[2] - in, f[3] + in, low + 0.02F, f[5] + in));
                cleats[i] = Fit.part(Fit.box(COPPER, 0, 1, 1, 1, x - w - claw, low - 0.6F, f[2] - 0.75F, x - w + claw, low + 0.03F, f[2]), Fit.box(COPPER, 0, 1, 1, 1, x + w - claw, low - 0.6F, f[2] - 0.75F, x + w + claw, low + 0.03F, f[2]));
            }
        }
        Fit.Track way = Fit.track(m);
        Track track = null;
        if (way != null) {
            float w = way.half(), z = way.round() / way.bars() / 2 + 0.12F;
            track = new Track(way, Fit.part(Fit.box(26, 40, 4, 1, 2, -w + 0.2F, -0.2F, -0.35F, w - 0.2F, 0.3F, 0.35F)),
                Fit.part(Fit.box(12, 40, 4, 1, 3, -w - 0.15F, -0.3F, -z, w + 0.15F, 0.17F, z), Fit.box(0, 40, 4, 1, 2, -w - 0.25F, -0.2F, -0.45F, w + 0.25F, 0.34F, 0.45F)),
                Fit.part(Fit.box(COPPER, 0, 1, 2, 1, -w - 0.32F, -0.45F, -0.4F, -w + 0.1F, 0.05F, 0.4F), Fit.box(COPPER, 0, 1, 2, 1, w - 0.1F, -0.45F, -0.4F, w + 0.32F, 0.05F, 0.4F)));
        }
        return new Fitted(lens, glass, strap, dial, needle, gears, wheels, pads, skirts, soles, cleats, seals, on, tyres, track);
    }

    /** Boxes at the top of a wheel, turned round its axle by so many degrees. */
    private static ModelPart around(float degrees, ModelPart.Cube... cubes) {
        ModelPart p = Fit.part(cubes);
        p.xRot = degrees * (float) Math.PI / 180;
        p.setInitialPose(p.storePose());
        return p;
    }

    /** A heavy rim on four spokes, without teeth. */
    private static ModelPart flywheel(float from, float to, float r) {
        float a = Math.min(from, to), b = Math.max(from, to), in = r * 0.66F, t = r * 0.14F, hub = to > from ? 0.12F : -0.12F, o = r * 0.34F, mid = (a + b) / 2;
        Map<String, ModelPart> rim = new java.util.HashMap<>();
        for (int k = 0; k < 8; k++) rim.put("r" + k, around(k * 45, Fit.box(BRASS, 0, 1, 1, 3, a + 0.01F * (k % 2), -r, -r * 0.42F, b - 0.01F * (k % 2), -in, r * 0.42F)));
        return new ModelPart(List.of(Fit.box(COPPER, 0, 1, 3, 1, Math.min(mid, a + 0.1F), -in - 0.05F, -t, Math.max(mid, b - 0.1F), in + 0.05F, t), Fit.box(COPPER, 0, 1, 1, 3, Math.min(mid, a + 0.11F), -t, -in - 0.05F, Math.max(mid, b - 0.11F), t, in + 0.05F),
            Fit.box(20, 22, 1, 1, 1, Math.min(a, a + hub), -o, -o, Math.max(b, b + hub), o, o)), rim);
    }

    /** Eight teeth: two crossed bars, and the same again turned by an eighth. It lies flat against the side it is on. */
    private static ModelPart cog(float from, float to, float r) {
        float a = Math.min(from, to), b = Math.max(from, to), t = r * 0.27F, hub = to > from ? 0.15F : -0.15F, o = r * 0.68F;
        ModelPart turned = Fit.part(Fit.box(BRASS, 0, 1, 4, 1, a + 0.01F, -r, -t, b - 0.01F, r, t), Fit.box(BRASS, 0, 1, 1, 4, a + 0.01F, -t, -r, b - 0.01F, t, r));
        turned.xRot = (float) Math.PI / 4;
        turned.setInitialPose(turned.storePose());
        return new ModelPart(List.of(Fit.box(BRASS, 0, 1, 4, 1, a, -r, -t, b, r, t), Fit.box(BRASS, 0, 1, 1, 4, a, -t, -r, b, t, r), Fit.box(COPPER, 0, 1, 3, 3, a + 0.02F, -o, -o, b - 0.02F, o, o), Fit.box(20, 22, 1, 1, 1, Math.min(a - 0.03F, a + hub), -r * 0.3F, -r * 0.3F, Math.max(b + 0.03F, b + hub), r * 0.3F, r * 0.3F)), Map.of("turned", turned));
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        swing += m.rolled();
        if (c.isInvisible() || c.upgrades() == 0 && m.tracks().isEmpty()) return;
        Fitted f = fitted.computeIfAbsent(m, UpgradeLayer::fit);
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        belts(ms, () -> buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), () -> buf.getBuffer(RenderType.entityCutoutNoCull(CrateLayer.SHEET)), light, over, m, f, c.has(Upgrade.SOLES), swing);
        for (Upgrade u : Upgrade.list(c.upgrades())) {
            if (m.covered && u != Upgrade.SOLES && u != Upgrade.GEARS && u != Upgrade.FLYWHEEL) continue; // only its feet show
            if (u == Upgrade.SPEEDOMETER) {
                float crank = Mth.lerp(pt, c.crankPoseO, c.crankPose);
                f.needle.xRot = -1.9F + 3.8F * crank * m.pace(c) + crank * 0.05F * Mth.sin(age * 1.3F);
            } else if (u == Upgrade.GEARS && !m.feet().isEmpty()) for (int i = 0; i < f.gears.length; i++) f.gears[i].xRot = swing * 1.5F + i * 0.39F; // those on a wheel turn with it
            else if (u == Upgrade.FLYWHEEL && !m.feet().isEmpty()) for (ModelPart w : f.wheels) w.xRot = swing * 1.5F;
            draw(ms, () -> buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), () -> buf.getBuffer(RenderType.entityCutoutNoCull(CrateLayer.SHEET)), light, over, m, f, u.base() != null ? u.base() : u); // what it is made of shows too
        }
    }

    /** What goes round with a belt, along the ground to the back and over the top to the front again. */
    static void belts(PoseStack ms, java.util.function.Supplier<VertexConsumer> metal, java.util.function.Supplier<VertexConsumer> gear, int light, int over, CoglingModel m, Fitted f, boolean soles, float swing) {
        if (f.track == null) return;
        Fit.Track t = f.track.way;
        float all = t.round(), step = all / t.bars();
        for (int pass = 0; pass < (soles ? 2 : 1); pass++) {
            VertexConsumer out = pass == 0 ? gear.get() : metal.get();
            for (int side = 0; side < m.tracks().size(); side++) for (int i = 0; i < t.bars(); i++) {
                if (pass == 1 && i % 4 != 0) continue;
                float[] on = t.place(Mth.positiveModulo(i * step + swing * 4.71F, all));
                ModelPart p = pass == 1 ? f.track.clamp : soles ? f.track.rubber : f.track.bar;
                p.setPos(0, on[0], on[1]);
                p.xRot = on[2];
                int at = side;
                draw(ms, out, light, over, q -> m.toTrack(q, at), p);
            }
        }
    }

    /** One upgrade, from the space of the whole model. Two sheets: brass and copper, and gear. */
    static void draw(PoseStack ms, java.util.function.Supplier<VertexConsumer> metal, java.util.function.Supplier<VertexConsumer> gear, int light, int over, CoglingModel m, Fitted f, Upgrade u) {
        switch (u) {
            case LENS -> { draw(ms, metal.get(), light, over, m::toHead, f.lens); draw(ms, gear.get(), light, over, m::toHead, f.glass); }
            case SPEEDOMETER -> draw(ms, metal.get(), light, over, p -> m.toArm(p, true), f.strap, f.dial, f.needle);
            case GEARS, FLYWHEEL -> { ModelPart[] on = u == Upgrade.GEARS ? f.gears : f.wheels; for (int i = 0; i < on.length; i++) { int foot = i; draw(ms, metal.get(), light, over, p -> m.toFoot(p, m.feet().isEmpty() ? f.on.get(foot).wheel() : foot), on[i]); } }
            case SEALS -> { for (int i = 0; i < 2; i++) { int side = i; draw(ms, gear.get(), light, over, p -> m.toArm(p, side == 0), f.seals[i]); } }
            case PLATING -> {
                for (int i = 0; i < 2; i++) { int side = i; draw(ms, gear.get(), light, over, p -> m.toArm(p, side == 0), f.pads[i]); }
                if (f.skirts != null) draw(ms, gear.get(), light, over, m::toBody, f.skirts);
            }
            case SOLES -> { for (int i = 0; i < f.soles.length; i++) { int foot = i; draw(ms, gear.get(), light, over, p -> m.toFoot(p, m.feet().isEmpty() ? f.tyres.get(foot).wheel() : foot), f.soles[i]); draw(ms, metal.get(), light, over, p -> m.toFoot(p, m.feet().isEmpty() ? f.tyres.get(foot).wheel() : foot), f.cleats[i]); } }
            default -> {} // the spring is a part of the body itself, packs and trinkets have layers of their own
        }
    }

    private static void draw(PoseStack ms, VertexConsumer out, int light, int over, java.util.function.Consumer<PoseStack> to, ModelPart... parts) {
        ms.pushPose();
        to.accept(ms);
        for (ModelPart p : parts) p.render(ms, out, light, over);
        ms.popPose();
    }
}
