package net.coglings.entity.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.entity.Cogling;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The nurse with a hot water bottle: it goes to nobody, but whoever rests beside it slowly gets well. */
final class Ward {
    private static final int SECOND = 20, BEAT = 80, MOST = 6, COST = 40, GLOW = 6000, GLOW_REST = 12000, FED = 14;
    private static final double NEAR = 4, WIDE = 8;
    private static final String GLOWED = "create_coglings:glowed";
    private final Cogling c;
    /** Who is there: where, seen from the nurse, since when, and when they got something last. */
    private static final class Guest { Vec3 at; long since, got, sipped; boolean ill; }
    private final Map<UUID, Guest> guests = new HashMap<>();
    private boolean busy;

    Ward(Cogling c) { this.c = c; }

    void interrupt() {
        guests.clear();
        busy = false;
    }

    /** Whether somebody is getting better at the moment. */
    boolean tick(ServerLevel level) {
        if (c.tickCount % SECOND != 0) return busy;
        long now = level.getGameTime();
        double r = c.knows(Talent.WARM_ROOM) ? WIDE : NEAR;
        List<LivingEntity> there = level.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(r, 2, r), Care::isPatient);
        guests.keySet().removeIf(id -> there.stream().noneMatch(e -> e.getUUID().equals(id)));
        busy = false;
        int n = 0;
        if (c.knows(Talent.WARM_GEARS) && c.tickCount % BEAT == 0) for (Cogling o : level.getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(r, 2, r), o -> o.isAlive() && o.getHealth() < o.getMaxHealth() && Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()))) {
            busy = true;
            o.patch(1);
            c.spend(COST);
            c.mastery().learn(Job.MAINTAIN);
            level.sendParticles(ParticleTypes.CLOUD, o.getX(), o.getY() + 0.6, o.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
        }
        for (LivingEntity e : there) {
            Vec3 at = e.position().subtract(c.position()); // both may be on a ship
            Guest g = guests.computeIfAbsent(e.getUUID(), x -> new Guest());
            boolean settled = isSettled(e);
            if (g.at == null || !settled && g.at.distanceToSqr(at) > 1) {
                g.at = at;
                g.since = now;
            }
            if (e.getLastDamageSource() != null) g.since = now; // forgotten after two seconds
            if (e instanceof Player p && c.knows(Talent.HOT_COCOA) && p.getFoodData().getFoodLevel() < FED && now - g.since >= BEAT && now - g.sipped >= (settled && c.knows(Talent.DEEP_REST) ? BEAT / 2 : BEAT)) {
                g.sipped = now;
                p.getFoodData().eat(1, 0.5F);
                c.spend(COST);
                busy = true;
                level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.4F, 1);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.2, p.getZ(), 3, 0.3, 0.3, 0.3, 0);
            }
            if (e.getHealth() >= e.getMaxHealth()) {
                if (g.ill) well(level, e, now);
                g.ill = false;
                continue;
            }
            g.ill = true;
            if (now - g.since < BEAT - SECOND && !(settled && now > g.since) || n >= MOST || e.getPersistentData().getLong(Care.WARMED) > now && g.got == 0) continue; // another nurse has them
            n++;
            busy = true;
            e.getPersistentData().putLong(Care.WARMED, now + BEAT + SECOND + 1);
            if (now - g.got < (settled && c.knows(Talent.DEEP_REST) ? BEAT / 2 : BEAT)) continue;
            g.got = now;
            e.heal(2);
            c.spend(COST);
            c.mastery().learn(Job.MAINTAIN);
            level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 1, 0.2, 0.1, 0.2, 0);
            level.sendParticles(ParticleTypes.CLOUD, c.getX(), c.getY() + 0.5, c.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
        }
        for (Guest g : guests.values()) if (now - g.got > 2 * BEAT) g.got = 0;
        return busy;
    }

    /** Lying, sitting, or told to sit: nobody rests better. */
    private static boolean isSettled(LivingEntity e) { return e.isSleeping() || e.isPassenger() || e instanceof TamableAnimal a && a.isInSittingPose(); }

    private void well(ServerLevel level, LivingEntity e, long now) {
        c.service().add(Job.MAINTAIN, 1);
        c.award("job/medic");
        level.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.6F, 1.5F);
        if (!c.knows(Talent.GOLDEN_GLOW) || e.getPersistentData().getLong(GLOWED) > now) return;
        e.getPersistentData().putLong(GLOWED, now + GLOW_REST);
        e.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, GLOW, 0), c);
        level.sendParticles(ParticleTypes.WAX_ON, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 10, 0.4, 0.4, 0.4, 0.4);
    }
}
