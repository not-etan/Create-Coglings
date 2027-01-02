package net.coglings.entity;

import java.util.Objects;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Upgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;

/** Winding out of the sky and the river: what a Little Water Wheel and a Lightning Rod do. */
public final class Weather {
    /** What the wheel is turned by. */
    public enum Water { NONE, RAIN, STREAM }
    private static final int EACH = 20;
    /** One that has run down gets up once it has as much as this, or it would do nothing but stop and start. */
    private static final int ENOUGH = 1200;
    private final Cogling c;
    private int kept;

    Weather(Cogling c) { this.c = c; }

    /** Once a second, on the server, also for one that stands still. */
    void tick() {
        if (c.tickCount % EACH != 0 || !c.has(Upgrade.WATER_WHEEL)) return;
        Water w = at(c);
        if (w == Water.NONE || c.tension() >= c.maxTension()) return;
        int got = EACH * (w == Water.STREAM ? CoglingsConfig.WHEEL_STREAM : CoglingsConfig.WHEEL_RAIN).get();
        if (got > 0) c.award("step/water_wheel");
        if (c.tension() > 0) {
            kept = 0;
            c.rewind(got);
        } else if ((kept += got) >= ENOUGH) {
            c.rewind(kept);
            kept = 0;
            c.say(Noise.WOUND);
        }
    }

    /** Available on both sides: the wheel is seen turning. A stream is one at its feet or right beside them. */
    public static Water at(Cogling c) {
        Level l = c.level();
        BlockPos p = c.blockPosition();
        if (runs(l, p)) return Water.STREAM;
        for (Direction d : Direction.Plane.HORIZONTAL) if (runs(l, p.relative(d)) || runs(l, p.relative(d).below())) return Water.STREAM;
        return l.isRainingAt(BlockPos.containing(c.getX(), c.getBoundingBox().maxY, c.getZ())) ? Water.RAIN : Water.NONE;
    }

    private static boolean runs(Level l, BlockPos p) {
        if (!l.isLoaded(p)) return false;
        FluidState f = l.getFluidState(p);
        return f.is(FluidTags.WATER) && (!f.isSource() || l.getBlockState(p).is(Blocks.BUBBLE_COLUMN));
    }

    // ------------------------------------------------------------------------------------------------ lightning

    /** A bolt from the sky comes down on whoever wears a rod, and does no harm there. One that was called by somebody, and one that a real Lightning Rod has caught, go where they were going. */
    public static void onBolt(EntityJoinLevelEvent e) {
        if (!(e.getEntity() instanceof LightningBolt bolt) || !(e.getLevel() instanceof ServerLevel l) || e.loadedFromDisk() || bolt.getCause() != null) return;
        int far = CoglingsConfig.ROD_RANGE.get();
        if (far == 0 || l.getBlockState(BlockPos.containing(bolt.position().subtract(0, 1.0E-6, 0))).is(Blocks.LIGHTNING_ROD)) return;
        Cogling best = null;
        for (Cogling c : l.getEntities(ModRegistry.COGLING.get(), bolt.getBoundingBox().inflate(far, 384, far), c -> c.isAlive() && c.has(Upgrade.ROD) && l.canSeeSky(c.blockPosition().above())))
            if (flat(c, bolt) <= far * far && (best == null || flat(c, bolt) < flat(best, bolt))) best = c;
        if (best == null) return;
        bolt.setVisualOnly(true);
        Vec3 top = best.position().add(0, best.getBbHeight(), 0);
        bolt.moveTo(top.x, top.y, top.z);
        best.weather().strike(l);
    }

    private static double flat(Cogling c, LightningBolt b) { return c.position().subtract(b.position()).horizontalDistanceSqr(); }

    /** Hit all the same, by a trident for example: that winds it as well, and doesn't hurt. */
    public static void onStruck(EntityStruckByLightningEvent e) {
        if (!(e.getEntity() instanceof Cogling c) || !c.has(Upgrade.ROD)) return;
        e.setCanceled(true);
        if (c.level() instanceof ServerLevel l && e.getLightning().tickCount < 2) c.weather().strike(l);
    }

    /** It and all its mates nearby are fully wound. */
    private void strike(ServerLevel l) {
        int r = CoglingsConfig.ROD_CREW.get(), crew = 0;
        for (Cogling o : l.getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(r), o -> o.isAlive() && (o == c || Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()) && o.distanceToSqr(c) <= r * r))) {
            if (o.tension() >= o.maxTension()) continue;
            o.rewind(o.maxTension());
            crew++;
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.getX(), o.getY(0.6), o.getZ(), 14, 0.3, 0.3, 0.3, 0.05);
            o.showTurn();
        }
        l.playSound(null, c.blockPosition(), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.NEUTRAL, 1, 0.7F);
        c.say(Noise.WOUND);
        if (crew > 0) c.award("step/lightning");
    }
}
