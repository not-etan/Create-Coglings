package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.coglings.entity.Cogling;
import net.coglings.entity.Toss;
import net.coglings.ships.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

/** Items on their way through the air between a Cogling and a block. Only a picture: the server has moved them already. */
final class TossView {
    private static final int MOST = 64;
    private static final List<Flight> FLIGHTS = new ArrayList<>();
    private static ClientLevel level;

    private static final class Flight {
        private final Toss toss;
        private final int seed, time;
        private int age;
        /** Where the hands were last, in case the Cogling is gone before the item lands. */
        private Vec3 hands;

        /** How high it goes over the straight line, or 0 for an ordinary throw. */
        private double lob;

        private Flight(Toss toss, Vec3 hands) {
            this.toss = toss;
            this.hands = hands;
            time = Toss.time(Math.sqrt(Ships.centre(Minecraft.getInstance().level, toss.block()).distanceToSqr(hands)));
            seed = toss.who() * 31 + (int) toss.block().asLong();
        }
    }

    private TossView() {}

    static void add(Toss t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && t.item().isEmpty() && mc.level.getEntity(t.who()) instanceof Cogling c) c.stretch(t.block());
        if (mc.level != null && FLIGHTS.size() < MOST && !t.item().isEmpty() && mc.level.getEntity(t.who()) instanceof Cogling c) {
            Flight f = new Flight(t, hands(c, 1));
            if (c.has(net.coglings.Upgrade.PRECISION_ARM) && !t.back() && !c.travel().sees(t.block())) f.lob = net.coglings.entity.Lob.high(mc.level, c, Ships.toLocal(mc.level, t.block(), c.getEyePosition()), t.block());
            FLIGHTS.add(f);
        }
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) FLIGHTS.clear();
        level = mc.level;
        if (!FLIGHTS.isEmpty() && !mc.isPaused()) FLIGHTS.removeIf(f -> ++f.age >= f.time && land(f));
    }

    private static boolean land(Flight f) {
        Vec3 at = f.toss.back() ? f.hands : Ships.centre(level, f.toss.block());
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.12F, 0.7F, false);
        return true;
    }

    static Vec3 hands(Cogling c, float pt) {
        Vec3 to = Vec3.directionFromRotation(0, Mth.rotLerp(pt, c.yBodyRotO, c.yBodyRot)).scale(0.45).add(0, 0.6, 0);
        Quaternionf lean = c.isPassenger() ? null : c.lean.upright(c, pt);
        return c.getPosition(pt).add(lean == null ? to : new Vec3(lean.transform(to.toVector3f())));
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || FLIGHTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != level) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 eye = e.getCamera().getPosition();
        PoseStack ms = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        for (Flight f : FLIGHTS) {
            BlockPos block = f.toss.block();
            if (mc.level.getEntity(f.toss.who()) instanceof Cogling c) f.hands = hands(c, pt);
            Vec3 there = Ships.drawn(mc.level, block, Vec3.atCenterOf(block), pt);
            float t = Math.min(1, (f.age + pt) / f.time), way = f.toss.back() ? 1 - t : t;
            double high = Math.max(f.lob, 0.35 + 0.18 * f.hands.distanceTo(there));
            Vec3 at = f.hands.lerp(there, way).add(0, 4 * high * way * (1 - way), 0);
            ms.pushPose();
            ms.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
            ms.mulPose(Axis.YP.rotationDegrees(f.seed % 360 + t * 540));
            ms.mulPose(Axis.XP.rotationDegrees(t * 360));
            ms.scale(0.45F, 0.45F, 0.45F);
            mc.getItemRenderer().renderStatic(f.toss.item(), ItemDisplayContext.FIXED, LevelRenderer.getLightColor(mc.level, BlockPos.containing(at)), OverlayTexture.NO_OVERLAY, ms, buf, mc.level, f.seed);
            ms.popPose();
        }
        // Only what was drawn last. Ending every batch here, as this used to, also drew what the game keeps back for later in the picture: see-through things
        // held by mobs and the shine of enchantments would come before the chests and signs behind them. The game draws the rest itself at the right moment.
        buf.endLastBatch();
    }
}
