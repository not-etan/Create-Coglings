package net.coglings.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.entity.job.GuardJob;
import net.coglings.entity.job.Plight;
import net.coglings.ships.Ships;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** One of the crew with Storm Boots. That it stands fast however the deck lies is in {@link Aboard}; here is what it does for the ship in bad weather, and against those that come aboard uninvited. */
public final class Storm {
    /** From what tilt on a deck counts as rough going. How long what it does for others lasts: it looks again every second. */
    private static final double ROUGH = 8, CREW = 48, BIRDS = 32, NEAR = 3.5;
    private static final int WHILE = 30, COST = 60, SONG = 80;
    /** Ships that phantoms keep away from, and until when. On the server's thread only. */
    private static final Map<UUID, Long> SCARED = new HashMap<>();
    private final Cogling c;

    Storm(Cogling c) { this.c = c; }

    /** Once a second. */
    void look() {
        if (!c.is(Specialty.STORM_BOOTS) || !c.isAwake() || !(c.aboard().ship() instanceof UUID ship) || !(c.aboard().isHeld() || ship.equals(Ships.under(c)))) return;
        ServerLevel level = (ServerLevel) c.level();
        long until = level.getGameTime() + WHILE;
        boolean rough = level.isRaining() || Ships.tilt(level, ship) > ROUGH, sings = rough && c.knows(Talent.SHANTY), holds = c.knows(Talent.HOLD_FAST);
        if (rough && c.knows(Talent.SEA_LEGS)) c.pace().keep();
        if (sings || holds) for (Cogling o : level.getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(CREW), o -> o != c && Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()) && ship.equals(o.aboard().ship()))) {
            if (sings) o.pace().keep();
            if (holds) o.aboard().heldBy(until);
        }
        if (sings && c.tickCount % SONG < 20) level.sendParticles(ParticleTypes.NOTE, c.getX(), c.getY() + c.getBbHeight() + 0.3, c.getZ(), 1, 0.3, 0.1, 0.3, 0);
        if (c.knows(Talent.BIRD_SCARER)) {
            SCARED.put(ship, until);
            for (Phantom p : level.getEntitiesOfClass(Phantom.class, c.getBoundingBox().inflate(BIRDS), p -> p.getTarget() != null && ship.equals(Ships.under(p.getTarget())))) {
                p.setTarget(null);
                p.setDeltaMovement(p.position().subtract(c.position()).normalize().scale(0.8).add(0, 0.5, 0));
                c.swing(p.blockPosition());
                level.playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1, 1.2F);
            }
        }
        if (c.knows(Talent.REPEL_BOARDERS) && Ships.place(level, ship) instanceof Vec3 mid) repel(c, c.getBoundingBox().inflate(NEAR, 2, NEAR), mid, COST, ship);
    }

    /** One of those that don't belong here goes over the side, away from the middle. @param ship only if it stands on that; null for a train */
    static void repel(Cogling c, AABB area, Vec3 mid, int cost, @Nullable UUID ship) {
        ServerLevel level = (ServerLevel) c.level();
        List<Mob> all = level.getEntitiesOfClass(Mob.class, area, m -> GuardJob.isFoe(c, m) && !Plight.isStunned(m) && (ship == null || ship.equals(Ships.under(m))));
        Mob m = all.stream().min(java.util.Comparator.comparingDouble(c::distanceToSqr)).orElse(null);
        if (m == null) return;
        Vec3 away = m.position().subtract(mid).multiply(1, 0, 1);
        if (away.lengthSqr() < 0.01) away = m.position().subtract(c.position()).multiply(1, 0, 1);
        m.setDeltaMovement(away.normalize().scale(1.3).add(0, 0.55, 0));
        m.hurtMarked = true;
        Plight.stun(m);
        c.face(m.blockPosition());
        c.swing(m.blockPosition());
        c.spend(cost);
        level.playSound(null, m.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.NEUTRAL, 0.5F, 1.4F);
        level.sendParticles(ParticleTypes.CRIT, m.getX(), m.getY() + 0.8, m.getZ(), 8, 0.3, 0.3, 0.3, 0.3);
    }

    /** A phantom picks somebody: not aboard of these. */
    public static void picks(LivingChangeTargetEvent e) {
        if (SCARED.isEmpty() || !(e.getEntity() instanceof Phantom) || !(e.getNewAboutToBeSetTarget() instanceof LivingEntity v) || v.level().isClientSide || !(Ships.under(v) instanceof UUID ship)) return;
        Long until = SCARED.get(ship);
        if (until == null) return;
        long left = until - v.level().getGameTime();
        if (left > 0 && left <= WHILE) e.setCanceled(true);
        else SCARED.remove(ship);
    }
}
