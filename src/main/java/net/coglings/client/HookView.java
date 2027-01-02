package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.coglings.entity.Cogling;
import net.coglings.entity.HookLine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Draws the line of a {@link HookLine}: it flies out with a hook at its end, and is tight while it pulls. */
final class HookView {
    private static final int MOST = 32, PIECES = 8;
    private static final List<Thrown> ALL = new ArrayList<>();
    private static ClientLevel level;
    private static ModelPart rope, hook;

    private static final class Thrown {
        private final HookLine line;
        private int age;
        private Thrown(HookLine l) { line = l; }
    }

    private HookView() {}

    static void add(HookLine l) { if (Minecraft.getInstance().level != null && ALL.size() < MOST) ALL.add(new Thrown(l)); }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) ALL.clear();
        level = mc.level;
        if (!ALL.isEmpty() && !mc.isPaused()) ALL.removeIf(t -> ++t.age >= t.line.out() + t.line.in());
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || ALL.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != level) return;
        if (rope == null) {
            rope = Fit.part(Wear.box(Wear.ROPE, -0.4F, -0.4F, 0, 0.4F, 0.4F, 16));
            hook = Fit.part(Wear.box(Wear.STEEL, -0.5F, -0.5F, -1, 0.5F, 0.5F, 3), Wear.box(Wear.STEEL, -0.5F, -2, 2, 0.5F, 2, 3));
        }
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 eye = e.getCamera().getPosition();
        PoseStack ms = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer to = buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET));
        for (Thrown t : ALL) {
            if (!(mc.level.getEntity(t.line.from()) instanceof Cogling c) || !(mc.level.getEntity(t.line.to()) instanceof net.minecraft.world.entity.Entity who)) continue;
            Vec3 a = TossView.hands(c, pt), b = who.getPosition(pt).add(0, who.getBbHeight() * 0.6, 0);
            float out = Math.min(1, (t.age + pt) / t.line.out());
            double slack = (1 - out) * 1.5 + (out < 1 ? 0.3 : 0); // it hangs in a bow until it is tight
            Vec3 last = a;
            for (int i = 1; i <= PIECES; i++) {
                double at = out * i / PIECES;
                Vec3 next = a.lerp(b, at).add(0, 4 * slack * at * (1 - at), 0);
                draw(ms, to, mc.level, eye, last, next, rope, last.distanceTo(next));
                if (i == PIECES && out < 1) draw(ms, to, mc.level, eye, next, next.add(next.subtract(last)), hook, 1);
                last = next;
            }
        }
        buf.endLastBatch();
    }

    private static void draw(PoseStack ms, VertexConsumer to, ClientLevel level, Vec3 eye, Vec3 a, Vec3 b, ModelPart what, double length) {
        Vec3 way = b.subtract(a);
        if (way.lengthSqr() < 1.0E-5) return;
        ms.pushPose();
        ms.translate(a.x - eye.x, a.y - eye.y, a.z - eye.z);
        ms.mulPose(Axis.YP.rotation((float) Mth.atan2(way.x, way.z)));
        ms.mulPose(Axis.XP.rotation((float) -Mth.atan2(way.y, way.horizontalDistance())));
        ms.scale(1, 1, (float) length);
        what.render(ms, to, LevelRenderer.getLightColor(level, BlockPos.containing(a)), OverlayTexture.NO_OVERLAY);
        ms.popPose();
    }
}
