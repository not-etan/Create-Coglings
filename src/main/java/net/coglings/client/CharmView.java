package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import java.util.ArrayList;
import java.util.List;
import net.coglings.entity.Charm;
import net.coglings.entity.Cogling;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Little cogs in the air: a puff of them over a Cogling that was patted, and the one that two of them throw to each other. Only a picture. */
final class CharmView implements Charm.Show {
    private static final int MOST = 96, PUFF = 16, FLIGHT = 14;
    private static final List<Cog> COGS = new ArrayList<>();
    private static ClientLevel level;
    private static ItemStack cog = ItemStack.EMPTY;

    private static final class Cog {
        /** Where it started and where it is going, or how fast it flies off if it is going nowhere. */
        private final Vec3 from, to;
        private final int seed, time;
        /** Who catches it. */
        private final int catcher;
        private int age;

        private Cog(Vec3 from, Vec3 to, int catcher, int seed, int time) {
            this.from = from;
            this.to = to;
            this.catcher = catcher;
            this.seed = seed;
            this.time = time;
        }
    }

    private static Vec3 hands(Cogling c) { return c.position().add(Vec3.directionFromRotation(0, c.yBodyRot).scale(0.4)).add(0, c.getBbHeight() * 0.55, 0); }

    @Override
    public void puff(Cogling c) {
        if (COGS.size() > MOST - 5) return;
        Vec3 top = c.position().add(0, c.getBbHeight() + 0.1, 0);
        for (int i = 0; i < 5; i++) {
            double turn = i * Math.PI * 0.4 + c.tickCount;
            COGS.add(new Cog(top, new Vec3(0.035 * Math.cos(turn), 0.05 + 0.012 * (i % 3), 0.035 * Math.sin(turn)), -1, c.getId() * 7 + i * 131 + c.tickCount, PUFF));
        }
    }

    @Override
    public void toss(Cogling from) {
        if (COGS.size() >= MOST) return;
        Vec3 ahead = Vec3.directionFromRotation(0, from.getYRot());
        Cogling to = null;
        double best = 0.5; // whoever it faces most squarely
        for (Cogling o : from.level().getEntitiesOfClass(Cogling.class, from.getBoundingBox().inflate(7, 2, 7), o -> o != from)) {
            double facing = o.position().subtract(from.position()).normalize().dot(ahead);
            if (facing > best) {
                best = facing;
                to = o;
            }
        }
        if (to != null) COGS.add(new Cog(hands(from), hands(to), to.getId(), from.getId() * 31 + from.tickCount, FLIGHT));
    }

    @Override
    public void clink(Cogling c) {
        Vec3 ahead = Vec3.directionFromRotation(0, c.yBodyRot).scale(0.55);
        c.level().addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, c.getX() + ahead.x, c.getY() + c.getBbHeight() * 0.65, c.getZ() + ahead.z, 0, 0.02, 0);
    }

    @Override
    public void clap(Cogling c) {
        Vec3 ahead = Vec3.directionFromRotation(0, c.yBodyRot).scale(0.45);
        for (int i = 0; i < 3; i++) c.level().addParticle(net.minecraft.core.particles.ParticleTypes.WAX_OFF, c.getX() + ahead.x, c.getY() + c.getBbHeight() * 0.85, c.getZ() + ahead.z, (c.getRandom().nextDouble() - 0.5) * 4, c.getRandom().nextDouble() * 4, (c.getRandom().nextDouble() - 0.5) * 4);
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) COGS.clear();
        level = mc.level;
        if (COGS.isEmpty() || mc.isPaused()) return;
        COGS.removeIf(f -> {
            if (++f.age < f.time) return false;
            if (f.catcher >= 0 && level.getEntity(f.catcher) instanceof Cogling c) {
                c.act = 1F; // caught
                c.idle.skipTo(0);
            }
            return true;
        });
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || COGS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != level) return;
        if (cog.isEmpty()) cog = AllBlocks.COGWHEEL.asStack();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 eye = e.getCamera().getPosition();
        PoseStack ms = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        for (Cog f : COGS) {
            float t = Math.min(1, (f.age + pt) / f.time), size;
            Vec3 at;
            if (f.catcher >= 0) { // from hand to hand, in a bow
                at = f.from.lerp(f.to, t).add(0, 4 * (0.3 + 0.12 * f.from.distanceTo(f.to)) * t * (1 - t), 0);
                size = 0.3F;
            } else { // up and away, and smaller all the time
                double ticks = f.age + pt;
                at = f.from.add(f.to.x * ticks, f.to.y * ticks - 0.0012 * ticks * ticks, f.to.z * ticks);
                size = 0.16F * (1 - t * t);
            }
            ms.pushPose();
            ms.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
            ms.mulPose(Axis.YP.rotationDegrees(Math.floorMod(f.seed, 360) + t * 200));
            ms.mulPose(Axis.XP.rotationDegrees(90 + Mth.sin(t * 6) * 25));
            ms.mulPose(Axis.ZP.rotationDegrees(t * 540));
            ms.scale(size, size, size);
            mc.getItemRenderer().renderStatic(cog, ItemDisplayContext.FIXED, LevelRenderer.getLightColor(mc.level, BlockPos.containing(at)), OverlayTexture.NO_OVERLAY, ms, buf, mc.level, f.seed);
            ms.popPose();
        }
        buf.endLastBatch(); // as in TossView: only what was drawn last
    }
}
