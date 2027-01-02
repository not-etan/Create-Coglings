package net.coglings.entity.job;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.pathfinder.Path;

/**
 * The Hand Bell. Its own animals know it: a shepherd rings, and those that have strayed walk back in by themselves, so a pasture needs no fence.
 * Whoever has no way in, behind a gate that is shut, is left alone: that is work for a wrangler, whose strays come to the bell from all around and follow it in a line.
 */
final class Bell {
    private static final int HEARD = 24, HEARD_LOUD = 36, RING_EVERY = 200, AT_ONCE = 8, WALK = 300, NO_WAY = 6000, STEP = 20;
    private static final float KIND = 2;
    private final Cogling c;
    /** On their way home, and until when it waits for them. */
    private final Map<Animal, Long> coming = new HashMap<>();
    private final Map<Animal, BlockPos> ways = new HashMap<>();
    private final Map<UUID, Long> shy = new HashMap<>();
    private long next;

    Bell(Cogling c) { this.c = c; }

    boolean isOn() { return c.is(Specialty.HAND_BELL); }
    int heard() { return c.knows(Talent.LOUD_BELL) ? HEARD_LOUD : HEARD; }

    /** EVENING_BELL: as long as it is day, whoever is not too far off may stay out. */
    boolean letsRoam(ServerLevel level, double far) {
        long time = level.getDayTime() % 24000;
        return c.knows(Talent.EVENING_BELL) && time < 11_500 && !level.isThundering() && far < HEARD;
    }

    /** How far it is to the nearest edge of the area. */
    static double outside(WorkCard.Area at, Animal a) {
        double dx = Math.max(0, Math.max(at.min().getX() - a.getX(), a.getX() - at.max().getX() - 1)), dz = Math.max(0, Math.max(at.min().getZ() - a.getZ(), a.getZ() - at.max().getZ() - 1));
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Only the sound, and what it does to those who hear it. */
    void ring(ServerLevel level, Collection<Animal> hear) {
        c.swing(c.blockPosition().relative(c.getDirection()));
        level.playSound(null, c.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.5F, 1.7F);
        level.sendParticles(ParticleTypes.NOTE, c.getX(), c.getY() + 1, c.getZ(), 1, 0.2, 0.1, 0.2, 0.5);
        c.spend(CoglingsConfig.ACTION_COST.get());
        c.award("step/bell");
        for (Animal a : hear) {
            a.getLookControl().setLookAt(c);
            if (!c.knows(Talent.KIND_BELL) || a.getHealth() >= a.getMaxHealth()) continue;
            a.heal(KIND);
            level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + a.getBbHeight(), a.getZ(), 1, 0.2, 0.1, 0.2, 0);
        }
    }

    /** With what it knows about its strays: rings if that is of use to somebody. */
    void call(ServerLevel level, List<WorkCard.Area> areas, List<Animal> out) {
        long now = level.getGameTime();
        shy.values().removeIf(t -> t < now);
        if (!isOn() || now < next) return;
        int called = 0;
        out.sort(Comparator.comparingDouble(c::distanceToSqr));
        for (Animal a : out) {
            if (called >= AT_ONCE || coming.containsKey(a) || shy.containsKey(a.getUUID()) || a.isLeashed() || a.isPassenger() || !Claims.isFree(level, HerdJob.key(a), c.getUUID())) continue;
            BlockPos home = null;
            double far = heard();
            for (WorkCard.Area at : areas) if (at.at().ship().isEmpty() && outside(at, a) <= far) {
                far = outside(at, a);
                home = at.middle();
            }
            if (home == null || letsRoam(level, far)) continue;
            Path way = a.getNavigation().createPath(home, 1);
            if (way == null || !way.canReach()) {
                shy.put(a.getUUID(), now + NO_WAY);
                continue;
            }
            a.getNavigation().moveTo(way, 1.15);
            coming.put(a, now + WALK);
            ways.put(a, home);
            called++;
        }
        if (called == 0) return;
        next = now + RING_EVERY;
        ring(level, out);
        c.service().add(Job.HERD, 1);
    }

    /** They mean to come, and forget it at the next flower unless somebody keeps at it. */
    void tick(ServerLevel level) {
        if (coming.isEmpty()) return;
        long now = level.getGameTime();
        coming.entrySet().removeIf(e -> {
            Animal a = e.getKey();
            BlockPos home = ways.get(a);
            boolean over = !a.isAlive() || a.level() != level || now > e.getValue() || a.isLeashed() || a.isPassenger() || home.distSqr(a.blockPosition()) < 2 * 2;
            if (over) {
                ways.remove(a);
                return true;
            }
            a.goalSelector.disableControlFlag(Goal.Flag.MOVE); // it gets it back by itself soon after
            if (now % STEP == 0 && a.getNavigation().isDone()) a.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.15);
            return false;
        });
    }
}
