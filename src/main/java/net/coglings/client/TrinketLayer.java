package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** The small things: a pocket for the second card, the Pocket Jukebox behind one shoulder, and the enamel plate with the pins it has earned. */
class TrinketLayer extends RenderLayer<Cogling, CoglingModel> {
    private static final int PINS = 3, PLAIN_LABEL = 0xFFC9483A;
    private static final float STEP = 1.36F;
    private final Map<CoglingModel, Fitted> fitted = new java.util.WeakHashMap<>();

    TrinketLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    /** Plates for one, two and three pins. A pin is an order of iron, gold or diamond. */
    record Fitted(ModelPart pocket, ModelPart card, ModelPart stripe, ModelPart box, ModelPart horn, ModelPart record, ModelPart label, ModelPart whistle, ModelPart hammer, ModelPart[] plates, ModelPart[] orders, Fit fit, ModelPart cap) {}

    static Fitted fit(CoglingModel m) {
        Fit f = Fit.of(m);
        ModelPart pocket = hang(f.pocket(), Fit.box(24, 40, 3, 3, 1, -1.2F, 0, -0.65F, 1.2F, 2.1F, 0));
        ModelPart card = hang(f.pocket(), Fit.box(32, 40, 4, 4, 1, -0.9F, -1.2F, -0.45F, 0.9F, 1.5F, -0.2F)), stripe = hang(f.pocket(), Fit.box(52, 45, 4, 2, 1, -0.91F, -1.21F, -0.47F, 0.91F, -0.65F, -0.19F));

        float d = f.side(), h = f.boxHeight();
        ModelPart box = hang(f.box(), Fit.box(0, 55, 3, 4, 2, -1, 0, 0, 1, h, 1.8F));
        ModelPart record = hang(f.box(), Fit.box(34, 50, 1, 5, 5, -0.15F, -1.75F, -1.75F, 0.15F, 1.75F, 1.75F, Direction.WEST, Direction.EAST), Fit.box(32, 30, 1, 3, 3, -0.1F, -1.7F, -1, 0.1F, 1.7F, 1), Fit.box(32, 30, 1, 3, 3, -0.11F, -1, -1.7F, 0.11F, 1, 1.7F)), label = hang(f.box(), Fit.box(46, 50, 1, 2, 2, -0.2F, -0.55F, -0.55F, 0.2F, 0.55F, 0.55F), Fit.box(0, 0, 1, 1, 1, -0.3F, -0.15F, -0.15F, 0.3F, 0.15F, 0.15F));
        for (ModelPart p : new ModelPart[] {record, label}) {
            p.x += 1.2F * d;
            p.y += h / 2 + 0.1F;
            p.z += 0.9F;
        }
        List<ModelPart.Cube> bell = new ArrayList<>();
        float[] r = {0.4F, 0.65F, 1.05F, 1.6F}, z = {0.5F, -0.7F, -1.4F, -2, -2.4F}; // small enough not to look like a second head
        for (int i = 0; i < r.length; i++) {
            float s = r[i] * 0.68F;
            bell.add(Fit.box(0, 0, 3, 3, 1, -r[i], -s, z[i + 1], r[i], s, z[i]));
            bell.add(Fit.box(0, 0, 3, 3, 1, -s, -r[i], z[i + 1] + 0.02F, s, r[i], z[i] - 0.02F));
        }
        bell.add(Fit.box(46, 54, 5, 5, 1, -1.25F, -1.25F, z[4] - 0.03F, 1.25F, 1.25F, z[4] + 0.1F));
        ModelPart throat = Fit.part(bell), tube = Fit.part(Fit.box(0, 0, 1, 3, 1, -0.35F, -2.4F, -0.35F, 0.35F, 0.1F, 0.35F));
        throat.setPos(0, -2.4F, 0);
        throat.xRot = -0.4F;
        throat.yRot = -0.55F * d;
        ModelPart horn = new ModelPart(List.of(), Map.of("tube", tube, "bell", throat));
        horn.setPos(f.box().x() + 0.5F * d, f.box().y(), f.box().z() + 0.9F);

        // the whistle on the other shoulder: a short pipe with a slot, under a cap
        ModelPart whistle = Fit.part(Fit.box(0, 0, 2, 3, 2, -0.75F, -1.1F, -0.75F, 0.75F, 0.9F, 0.75F), Fit.box(32, 0, 2, 1, 2, -0.9F, -1.75F, -0.9F, 0.9F, -1.1F, 0.9F), Fit.box(0, 0, 1, 1, 1, -0.45F, -2.15F, -0.45F, 0.45F, -1.75F, 0.45F),
            Fit.box(32, 0, 2, 1, 2, -0.88F, 0.7F, -0.88F, 0.88F, 1.15F, 0.88F), Fit.box(32, 30, 1, 1, 1, -0.5F, -0.75F, -0.79F, 0.5F, -0.2F, -0.7F));
        whistle.setPos(-f.box().x() - 0.55F * d, f.box().y() + h - 1.1F, f.box().z() + 0.9F);

        // the hammer of a Crafting Kit, hanging in a loop beside the chest
        ModelPart hammer = hang(f.pocket(), Fit.box(0, 55, 1, 4, 1, -0.3F, -0.2F, -0.95F, 0.3F, 2.6F, -0.35F), Fit.box(20, 22, 2, 1, 1, -1.15F, -0.95F, -1.15F, 1.15F, 0.1F, -0.15F), Fit.box(24, 40, 1, 1, 1, -0.5F, 0.6F, -1.05F, 0.5F, 1.1F, 0));
        hammer.x = -hammer.x;

        // the board: dark blue enamel in a gilt frame, a crown on top, a point below
        ModelPart[] plates = new ModelPart[PINS];
        for (int i = 0; i < PINS; i++) {
            float end = 1.3F + i * STEP;
            plates[i] = Fit.part(Fit.box(8 * i, 30, 3, 3 + 2 * i, 1, -0.62F, 0, -0.25F, 0.62F, end, 0.05F), Fit.box(56, 34, 1, 1, 1, -0.76F, 0, -0.31F, -0.58F, end, 0.06F), Fit.box(56, 34, 1, 1, 1, 0.58F, 0, -0.31F, 0.76F, end, 0.06F), Fit.box(56, 34, 1, 1, 1, -0.78F, -0.22F, -0.34F, 0.78F, 0.06F, 0.06F), Fit.box(56, 34, 1, 1, 1, -0.2F, -0.62F, -0.32F, 0.2F, -0.2F, 0.02F), Fit.box(56, 34, 1, 1, 1, -0.76F, -0.48F, -0.32F, -0.46F, -0.2F, 0.02F), Fit.box(56, 34, 1, 1, 1, 0.46F, -0.48F, -0.32F, 0.76F, -0.2F, 0.02F), Fit.box(56, 34, 1, 1, 1, -0.72F, end - 0.08F, -0.32F, 0.72F, end + 0.14F, 0.06F), Fit.box(56, 34, 1, 1, 1, -0.36F, end + 0.1F, -0.3F, 0.36F, end + 0.36F, 0.02F), Fit.box(56, 34, 1, 1, 1, -0.14F, end + 0.32F, -0.28F, 0.14F, end + 0.58F, 0));
        }
        // the orders: an iron cross, a gold star, a diamond star with long rays
        ModelPart[] orders = {order(24, 0.46F, 0.4F, 0), order(32, 0.5F, 0.5F, 0), order(40, 0.52F, 0.52F, 0.86F)};
        return new Fitted(pocket, card, stripe, box, horn, record, label, whistle, hammer, plates, orders, f,
            hang(f.box(), Wear.box(Wear.GOLD, -1.12F, -0.2F, -0.12F, 1.12F, 0.3F, 1.92F), Wear.box(Wear.GOLD, -1.12F, h - 0.35F, -0.12F, 1.12F, h + 0.12F, 1.92F)));
    }

    /** Two squares, one of them on its corner, and rays through both. */
    private static ModelPart order(int u, float square, float corner, float ray) {
        List<ModelPart.Cube> flat = new ArrayList<>(List.of(Fit.box(u, 30, 3, 3, 1, -square, -square, -0.42F, square, square, -0.1F)));
        if (ray > 0) {
            flat.add(Fit.box(u, 30, 3, 3, 1, -ray, -0.13F, -0.36F, ray, 0.13F, -0.12F));
            flat.add(Fit.box(u, 30, 3, 3, 1, -0.13F, -ray, -0.35F, 0.13F, ray, -0.13F));
        }
        ModelPart turned = Fit.part(Fit.box(u, 30, 3, 3, 1, -corner, -corner, -0.46F, corner, corner, -0.12F));
        turned.zRot = Mth.PI / 4;
        turned.setInitialPose(turned.storePose());
        return new ModelPart(flat, Map.of("turned", turned));
    }

    private static ModelPart hang(Fit.Spot s, ModelPart.Cube... cubes) {
        ModelPart p = Fit.part(cubes);
        p.setPos(s.x(), s.y(), s.z());
        p.yRot = -s.yaw();
        return p;
    }

    /** The colour of a job on cards. */
    static int color(Job j) {
        return 0xFF000000 | switch (j) {
            case HAUL -> 0xE08A34;
            case CRANK -> 0x9FB2C4;
            case HARVEST -> 0x79B53F;
            case GATHER -> 0x3FB5A5;
            case OPERATE -> 0xD94B3A;
            case MAINTAIN -> 0xF0CC3E;
            case GUARD -> 0x3F62CC;
            case HERD -> 0xEE9CC0;
            case ROUTE -> 0x9360CC;
            case FISH -> 0x8FE0E8;
        };
    }

    static void pocket(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, @Nullable Job card) {
        f.pocket.render(ms, out, light, over);
        if (card == null) return;
        f.card.render(ms, out, light, over);
        f.stripe.render(ms, out, light, over, color(card));
    }

    /** @param beat how far the music is, in ticks; below 0 it is off. @param label the colour of the record's label, 0 without a record */
    static void jukebox(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, float beat, int label) {
        ModelPart bell = f.horn.getChild("bell");
        bell.xScale = bell.yScale = beat < 0 ? 1 : 1.04F + 0.07F * Mth.sin(beat * 0.6F);
        f.box.render(ms, out, light, over);
        f.horn.render(ms, out, light, over);
        if (label == 0) return;
        f.record.xRot = f.label.xRot = beat < 0 ? 0.4F : beat * 0.17F; // 33 turns a minute would be too slow to see
        f.record.render(ms, out, light, over);
        f.label.render(ms, out, light, over, label);
    }

    /** With a pack on its back the jukebox moves to the side of the body. */
    static void besidePack(PoseStack ms, Fitted f) { besidePack(ms, f, 1); }

    static void besidePack(PoseStack ms, Fitted f, int side) {
        if (f.fit.pack().straps()) ms.translate(1.1F * side * f.fit.side() / 16, 0, -1.9F / 16);
    }

    /** On the chest, or on each side of a low one; but the card and the jukebox need the left side. */
    static void pins(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, int[] grades, boolean taken) {
        boolean low = !f.fit.pack().straps();
        if (!low || !taken) plate(ms, out, light, over, f, true, grades);
        if (low) plate(ms, out, light, over, f, false, grades);
    }

    /** The plate with all of its pins, which are on the sheet called gear. @param grades 1 to 3 for each */
    static void plate(PoseStack ms, VertexConsumer out, int light, int over, Fitted f, boolean left, int[] grades) {
        Fit.Spot s = f.fit.pins();
        boolean lies = !f.fit.pack().straps(); // along the shell, like the plate of a locomotive
        float size = f.fit.pinSize();
        ms.pushPose();
        ms.translate((left ? s.x() : -s.x()) / 16, s.y() / 16, s.z() / 16);
        if (lies) {
            ms.mulPose(Axis.YP.rotation(left ? -Mth.HALF_PI : Mth.HALF_PI));
            ms.mulPose(Axis.ZP.rotation(left ? -Mth.HALF_PI : Mth.HALF_PI));
        }
        ms.scale(size, size, 1);
        f.plates[grades.length - 1].render(ms, out, light, over);
        ms.translate(0, 0.65F / 16, 0);
        for (int i = 0; i < grades.length; i++) {
            f.orders[grades[i] - 1].render(ms, out, light, over);
            ms.translate(0, STEP / 16, 0);
        }
        ms.popPose();
    }

    /** Its best pins: the highest first, among equals the one with more work behind it. */
    private static List<Job> best(Cogling c) {
        List<Job> l = new ArrayList<>(PINS);
        for (Job j : Job.values()) if (c.pin(j) > 0) l.add(j);
        if (l.size() > 1) l.sort((a, b) -> c.pin(a) != c.pin(b) ? c.pin(b) - c.pin(a) : Long.compare(c.deeds(b), c.deeds(a)));
        return l.size() > PINS ? l.subList(0, PINS) : l;
    }

    /** The colour that the record has as an item. Those that are one picture get a red one. */
    private static int label(ItemStack record) {
        if (record.isEmpty()) return 0;
        int c = Minecraft.getInstance().getItemColors().getColor(record, 1);
        return c == -1 ? PLAIN_LABEL : 0xFF000000 | c;
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        if (c.isInvisible() || getParentModel().covered) return;
        List<Job> pins = CoglingsConfig.SERVICE_PINS.get() ? best(c) : List.of();
        boolean roster = c.has(Upgrade.ROSTER), music = c.has(Upgrade.JUKEBOX);
        boolean whistle = c.has(Upgrade.WHISTLE), kit = c.has(Upgrade.KIT);
        if (pins.isEmpty() && !roster && !music && !whistle && !kit) return;
        Fitted f = fitted.computeIfAbsent(getParentModel(), TrinketLayer::fit);
        VertexConsumer out = buf.getBuffer(RenderType.entityCutoutNoCull(PackLayer.SHEET));
        int over = LivingEntityRenderer.getOverlayCoords(c, 0);
        ms.pushPose();
        getParentModel().toBody(ms);
        if (roster) {
            if (c.has(Upgrade.PRECISION_ROSTER) && c.nightJob() != null) { // the third card looks out behind the second
                ms.pushPose();
                ms.translate(0.35F / 16 * f.fit.side(), -0.75F / 16, 0.1F / 16);
                f.card.render(ms, out, light, over, 0xFF8E9BD8);
                f.stripe.render(ms, out, light, over, color(c.nightJob()));
                ms.popPose();
            }
            pocket(ms, out, light, over, f, c.otherJob());
        }
        if (kit) f.hammer.render(ms, out, light, over);
        if (whistle) {
            ms.pushPose();
            if (c.wearsPack() || c.hasFrame()) besidePack(ms, f, -1);
            f.whistle.render(ms, out, light, over);
            if (c.has(Upgrade.PRECISION_WHISTLE)) { // one pipe more, for a chord
                ms.translate(f.whistle.x / 16, f.whistle.y / 16, (f.whistle.z + 1.5F) / 16);
                ms.scale(0.75F, 0.75F, 0.75F);
                ms.translate(-f.whistle.x / 16, (-f.whistle.y + 0.3F) / 16, -f.whistle.z / 16);
                f.whistle.render(ms, out, light, over);
            }
            ms.popPose();
        }
        if (music) {
            ms.pushPose();
            if (c.wearsPack() || c.hasFrame()) besidePack(ms, f);
            jukebox(ms, out, light, over, f, c.isPlaying() ? c.tickCount + pt : -1, label(c.record()));
            if (c.has(Upgrade.PRECISION_JUKEBOX)) f.cap.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET)), light, over);
            ms.popPose();
            out = buf.getBuffer(RenderType.entityCutoutNoCull(PackLayer.SHEET));
        }
        if (!pins.isEmpty()) {
            VertexConsumer gear = buf.getBuffer(RenderType.entityCutoutNoCull(CrateLayer.SHEET));
            int[] grades = pins.stream().mapToInt(c::pin).toArray();
            pins(ms, gear, light, over, f, grades, roster || music);
        }
        ms.popPose();
    }
}
