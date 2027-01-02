package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.coglings.entity.Glide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Paper gliders with a package under them, on their way to whoever it is for. Only a picture, as in {@link TossView}. */
final class GlideView {
    private static final int MOST = 32;
    private static final List<Flight> FLIGHTS = new ArrayList<>();
    private static ClientLevel level;
    private static ModelPart glider;

    private static final class Flight {
        private final Glide glide;
        private Vec3 to;
        private int age;

        private Flight(Glide g) {
            glide = g;
            to = g.to();
        }

        private Vec3 at(float t) {
            double far = glide.from().distanceTo(to), high = Math.min(12, 1.5 + 0.18 * far);
            return glide.from().lerp(to, t).add(0, 4 * high * t * (1 - t), 0);
        }
    }

    private GlideView() {}

    static void add(Glide g) { if (Minecraft.getInstance().level != null && FLIGHTS.size() < MOST) FLIGHTS.add(new Flight(g)); }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) FLIGHTS.clear();
        level = mc.level;
        if (FLIGHTS.isEmpty() || mc.isPaused()) return;
        for (Flight f : FLIGHTS) {
            if (mc.level.getEntity(f.glide.reader()) instanceof Entity e) f.to = f.to.lerp(e.position().add(0, 1, 0), 0.2);
            if (f.age % 4 == 0) {
                Vec3 v = f.at(Math.min(1, f.age / (float) f.glide.time()));
                mc.level.addParticle(ParticleTypes.CLOUD, v.x, v.y, v.z, 0, 0, 0);
            }
        }
        FLIGHTS.removeIf(f -> ++f.age >= f.glide.time());
    }

    /** Two wings, a fold between them and a box below, its nose to -z. */
    private static ModelPart model() {
        if (glider == null) glider = Fit.part(Wear.box(Wear.PAPER, -7, -0.3F, -3, -0.4F, 0.3F, 4), Wear.box(Wear.PAPER, 0.4F, -0.3F, -3, 7, 0.3F, 4), Wear.box(Wear.WHITE, -0.5F, -0.5F, -5, 0.5F, 1.2F, 5), Wear.box(Wear.RED, -2.4F, -0.45F, 4, 2.4F, 0.45F, 5.6F), Wear.box(Wear.WOOD, -2, 1.2F, -2, 2, 4.6F, 2));
        return glider;
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || FLIGHTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != level) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 eye = e.getCamera().getPosition();
        PoseStack ms = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer to = buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET));
        for (Flight f : FLIGHTS) {
            float t = Math.min(1, (f.age + pt) / f.glide.time());
            Vec3 at = f.at(t), way = f.at(Math.min(1, t + 0.01F)).subtract(f.at(Math.max(0, t - 0.01F)));
            ms.pushPose();
            ms.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
            ms.mulPose(Axis.YP.rotation((float) Mth.atan2(-way.x, -way.z)));
            ms.mulPose(Axis.XP.rotation((float) Mth.atan2(way.y, way.horizontalDistance())));
            ms.mulPose(Axis.ZP.rotationDegrees(8 * Mth.sin((f.age + pt) * 0.25F)));
            ms.scale(1, -1, 1); // models are drawn upside down
            model().render(ms, to, LevelRenderer.getLightColor(mc.level, BlockPos.containing(at)), OverlayTexture.NO_OVERLAY);
            ms.popPose();
        }
        buf.endLastBatch();
    }
}
