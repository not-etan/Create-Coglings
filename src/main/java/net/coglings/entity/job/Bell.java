package net.coglings.entity.job;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** The tide watcher with a diving bell: it stays with a diver, and everybody close to it can breathe. The air comes from what {@link Breath} has filled in. */
final class Bell {
    private static final int BEAT = 10, LAST = 10, DRAWS = 5, DRAW_COST = 10;
    private static final double NEAR = 6, WIDE = 10, BESIDE = 2.5;
    private final Cogling c;
    private final Breath breath;
    /** Those it has given air to since they went under. */
    private final Set<UUID> divers = new HashSet<>();
    private int half;

    Bell(Cogling c, Breath breath) {
        this.c = c;
        this.breath = breath;
    }

    private double reach() { return c.knows(Talent.BIG_BELL) ? WIDE : NEAR; }

    CoglingStatus stay(ServerLevel level, LivingEntity who, Approach approach) {
        if (c.tickCount % BEAT == 0) ring(level);
        return switch (approach.to(who, BESIDE)) { case ARRIVED -> CoglingStatus.WORKING; case MOVING, FAILED -> CoglingStatus.WALKING; };
    }

    /** Half a unit for each of them, twice a second. What is left at the end is one last full breath. */
    private void ring(ServerLevel level) {
        double r = reach();
        List<Player> all = level.getEntitiesOfClass(Player.class, c.getBoundingBox().inflate(r), p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && p.isEyeInFluid(FluidTags.WATER) && p.distanceToSqr(c) <= r * r);
        divers.removeIf(id -> level.getPlayerByUUID(id) instanceof Player p && !p.isInWater());
        if (all.isEmpty() || breath.air <= 0) return;
        for (Player p : all) {
            p.setAirSupply(p.getMaxAirSupply());
            if (c.knows(Talent.CLEAR_WATER)) p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 100, 0, true, false, true), c);
            if (!divers.add(p.getUUID())) continue;
            c.service().add(Job.MAINTAIN, 1);
            c.award("job/air");
            level.playSound(null, p.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.NEUTRAL, 0.6F, 1.2F);
        }
        c.mastery().learn(Job.MAINTAIN);
        half += all.size();
        breath.air = Math.max(0, breath.air - half / 2);
        half %= 2;
        if (breath.air <= LAST) {
            breath.air = 0;
            level.playSound(null, c.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.NEUTRAL, 1, 0.6F);
        }
        for (int i = 0; i < 16; i++) { // how far it reaches
            double a = (i + c.tickCount % 20 / 20.0) * Math.PI / 8;
            level.sendParticles(ParticleTypes.BUBBLE, c.getX() + r * Math.cos(a), c.getY() + 0.6, c.getZ() + r * Math.sin(a), 1, 0.1, 0.3, 0.1, 0.01);
        }
    }

    void along(ServerLevel level, int most) {
        if (c.isEyeInFluid(FluidTags.WATER)) ring(level);
        else if (!c.isInWater() && breath.air < most && c.tickCount % (2 * BEAT) == 0) {
            breath.air = Math.min(most, breath.air + DRAWS);
            c.spend(DRAW_COST);
        }
    }
}
