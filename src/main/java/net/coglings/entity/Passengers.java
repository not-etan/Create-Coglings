package net.coglings.entity;

import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.route.Cars;
import net.coglings.mixin.optional.JumpAccess;
import net.coglings.mixin.optional.SeatsAccess;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

/** What is done for passengers, whether they go by boat, by ship or by train. */
public final class Passengers {
    private static final int QUICK = 200;
    /** How long after the last time that it was held back a passenger counts as having let go of the key. */
    private static final int LET_GO = 5, JUST_OUT = 60;
    /** Who has been pulled aboard with the sneak key still down, and when that last would have thrown them out again. On the server's thread only. */
    private static final Map<UUID, Long> CAUGHT = new HashMap<>(), OUT = new HashMap<>();

    private Passengers() {}

    /** On the way, every few seconds. */
    public static void comfort(ServerLevel level, Collection<? extends LivingEntity> aboard) {
        for (LivingEntity e : aboard) if (e.isAlive() && e.getHealth() < e.getMaxHealth()) {
            e.heal(1);
            level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 1, 0.2, 0.1, 0.2, 0);
        }
    }

    /** Just out of their seat. */
    public static void hopsOff(ServerLevel level, LivingEntity e) {
        if (e instanceof Cogling c) c.pace().spring();
        else if (e instanceof Player) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, QUICK, 0, false, false, true));
        else return;
        level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 0.1, e.getZ(), 6, 0.2, 0.05, 0.2, 0.03);
    }

    /** A player who gets in takes the wheel. Not from one that carries passengers: they sit behind it. True if it has the wheel again. */
    static boolean seats(Entity car, Cogling driver) {
        if (!(car.getFirstPassenger() instanceof Player) || driver.isPaused() || driver.isCalledOff() || !driver.is(Specialty.TICKET_PUNCH) && !driver.knows(Talent.ARMORED)) return false;
        List<Entity> all = new ArrayList<>(car.getPassengers());
        if (!(car instanceof SeatsAccess a) || !all.remove(driver)) return false;
        all.addFirst(driver);
        a.coglings$seat(ImmutableList.copyOf(all));
        if (driver.getOwnerUUID() != null) car.getPersistentData().putUUID(Cars.DRIVER, driver.getOwnerUUID());
        return true;
    }

    public static boolean fits(@Nullable Entity car, Entity one) { return car instanceof SeatsAccess a && a.coglings$fits(one); }

    /** Presses jump in their seat. */
    public static boolean jumps(LivingEntity e) { return e instanceof Player && e instanceof JumpAccess a && a.coglings$jumps(); }

    public static boolean isOnFoot(Player p) { return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.getAbilities().flying; }

    /** Wants to be taken along: sneaks, and looks at what comes by. */
    public static boolean beckons(Player p, Vec3 to, double within) {
        if (!isOnFoot(p) || !p.isShiftKeyDown()) return false;
        if (OUT.get(p.getUUID()) instanceof Long out) {
            if (Math.abs(p.level().getGameTime() - out) < JUST_OUT) return false;
            OUT.remove(p.getUUID());
        }
        Vec3 way = to.subtract(p.getEyePosition());
        return way.length() <= within && p.getLookAngle().dot(way.normalize()) > 0.85;
    }

    /** Whoever sneaks would get out again at once: that counts only once they have let go of the key. */
    public static void catches(ServerLevel level, Player p) {
        CAUGHT.put(p.getUUID(), level.getGameTime());
        level.playSound(null, p.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.NEUTRAL, 0.8F, 1.3F);
    }

    public static void gets(EntityMountEvent e) {
        if (!e.isDismounting() || e.getLevel().isClientSide || !(e.getEntityMounting() instanceof Player p)) return;
        Long last = CAUGHT.get(p.getUUID());
        long now = e.getLevel().getGameTime();
        if (last == null) {
            if (p.isShiftKeyDown() && Cars.isCar(e.getEntityBeingMounted())) OUT.put(p.getUUID(), now);
        } else if (p.isShiftKeyDown() && p.isAlive() && !e.getEntityBeingMounted().isRemoved() && now - last <= LET_GO && now >= last) {
            CAUGHT.put(p.getUUID(), now);
            e.setCanceled(true);
        } else {
            CAUGHT.remove(p.getUUID());
            OUT.put(p.getUUID(), now);
        }
    }

    /** Called when they leave the game. */
    public static void forget(UUID who) {
        CAUGHT.remove(who);
        OUT.remove(who);
    }

    /** Who comes running for it. One of these for each vehicle. */
    public static final class Late {
        private static final double THERE = 5;
        private final Map<UUID, Double> far = new HashMap<>();
        private final java.util.Set<UUID> ran = new java.util.HashSet<>();
        private boolean comes;

        /** Asked twice a second while it stands there. */
        public boolean look(ServerLevel level, Vec3 at, double within, Collection<UUID> aboard) {
            comes = false;
            Map<UUID, Double> was = Map.copyOf(far);
            far.clear();
            for (Player p : level.players()) {
                double d = p.position().distanceTo(at);
                if (d > within || !isOnFoot(p) || p.isShiftKeyDown() || aboard.contains(p.getUUID())) continue;
                far.put(p.getUUID(), d);
                if (was.get(p.getUUID()) instanceof Double b && b - d > 1) {
                    ran.add(p.getUUID());
                    comes = true;
                }
                comes |= d < THERE && ran.contains(p.getUUID()); // only has to get in now
            }
            return comes;
        }

        public boolean comes() { return comes; }
        public void forget() {
            far.clear();
            ran.clear();
            comes = false;
        }
    }
}
