package net.coglings.entity.job;

import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The tide watcher with a life ring: whoever is running out of air is pulled up to the surface. Sneaking says no, and whoever swims down on purpose sneaks anyway. */
public final class Ring {
    private static final int LONG = 160, COST = 100, ROOF = 64;
    private static final double REACH = 4, REACH_LONG = 14, PULL = 0.3, UP = 0.42;
    private final Cogling c;
    private int pulling;

    Ring(Cogling c) { this.c = c; }

    boolean pulls() { return pulling > 0; }
    void let() { pulling = 0; }

    /** Players, and for a master everybody else who isn't at home in the water. */
    boolean wants(LivingEntity e) { return isInNeed(c, e) && !e.isPassenger() && Breath.gasps(e); }

    static boolean isInNeed(Cogling c, LivingEntity e) {
        if (!e.isAlive() || e.isSpectator()) return false;
        if (e instanceof Player p) return !p.isCreative();
        return c.knows(Talent.EVERY_SOUL) && !(e instanceof Enemy) && !(e instanceof WaterAnimal) && !(e instanceof Cogling) && !e.canBreatheUnderwater();
    }

    private static float air(LivingEntity e) { return (float) e.getAirSupply() / e.getMaxAirSupply(); }

    /** Nothing but water over them, and then air. */
    private static boolean isOpen(ServerLevel level, LivingEntity e) {
        BlockPos.MutableBlockPos p = BlockPos.containing(e.getEyePosition()).mutable();
        for (int i = 0; i < ROOF; i++, p.move(0, 1, 0)) {
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return false;
            if (level.getFluidState(p).isEmpty()) return true;
        }
        return false;
    }

    /** Null when there is nothing it can do for them. */
    @javax.annotation.Nullable
    CoglingStatus tick(ServerLevel level, LivingEntity e, Approach approach) {
        if (e.isShiftKeyDown() || pulling == 0 && !isOpen(level, e) || pulling > LONG) return null;
        if (pulling == 0) {
            double r = c.knows(Talent.LONG_LINE) ? REACH_LONG : REACH;
            boolean near = c.distanceToSqr(e) <= r * r && c.hasLineOfSight(e);
            if (!near) return approach.to(e, 2) == net.coglings.entity.Travel.Result.FAILED ? null : CoglingStatus.WALKING;
            c.lookAt(e, 90, 60);
            if (air(e) > PULL) return approach.to(e, 2) == net.coglings.entity.Travel.Result.MOVING ? CoglingStatus.WALKING : CoglingStatus.WORKING; // it stays beside them
            level.playSound(null, e.blockPosition(), SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.5F, 0.8F);
            c.swing(e.blockPosition());
        }
        pulling++;
        approach.stop();
        c.travel().stop();
        c.lookAt(e, 90, 60);
        if (e.isEyeInFluid(FluidTags.WATER)) {
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(v.x * 0.5, UP, v.z * 0.5);
            e.hurtMarked = true;
            e.setAirSupply(Math.min(e.getMaxAirSupply(), e.getAirSupply() + 3));
            if (pulling % 3 == 0) level.sendParticles(ParticleTypes.BUBBLE, e.getX(), e.getY(), e.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
            return CoglingStatus.WORKING;
        }
        pulling = 0;
        saved(c, e, COST);
        return CoglingStatus.WORKING;
    }

    /** What comes after every rescue, here and overboard. */
    public static void saved(Cogling c, LivingEntity e, int cost) {
        ServerLevel level = (ServerLevel) c.level();
        e.setAirSupply(e.getMaxAirSupply());
        e.fallDistance = 0;
        if (c.knows(Talent.WARM_TOWEL)) {
            e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1), c);
            e.clearFire();
        }
        level.playSound(null, e.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.NEUTRAL, 0.6F, 1.1F);
        level.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + 0.8, e.getZ(), 20, 0.4, 0.2, 0.4, 0.1);
        c.spend(cost);
        if (c.trade() != null && c.trade().job != null) c.service().add(c.trade().job, 1);
        c.award("job/rescue");
    }
}
