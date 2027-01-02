package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Talent;
import net.coglings.Upgrade;
import net.coglings.entity.job.GuardJob;
import net.coglings.entity.job.MaintainJob;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * The Signal Whistle on a Cogling's shoulder. It calls guards when monsters are about, and a mechanic when it has run down or is badly dented.
 * Those who come are its owner's, and on the same ship or the same ground. A guard only calls when it can't manage alone.
 */
final class Whistle {
    private static final int LOOK = 20, ALARM_AGAIN = 200, CALL_AGAIN = 600, SEES = 10, SHOUT = 24, MOST_GUARDS = 3, CROWD = 3;
    private final Cogling c;
    private long nextAlarm, nextCall;
    /** What its last alarm was about, and where. */
    private long alarmed = Long.MIN_VALUE / 2;
    private net.minecraft.world.phys.Vec3 there = net.minecraft.world.phys.Vec3.ZERO;
    private static final int WAITS = 40, SAME = 12;

    Whistle(Cogling c) { this.c = c; }

    /** Every tick, also when it has run down: there is always some steam left for this. */
    void tick() {
        boolean whistles = c.has(Upgrade.WHISTLE) && CoglingsConfig.WHISTLE_RANGE.get() > 0;
        if (!whistles && !c.knows(Talent.ALARM) || (c.tickCount + c.getId()) % LOOK != 0 || c.isPaused() || !c.hasJob() && !c.party().isIn()) return; // coming along is work as well
        long now = c.level().getGameTime();
        if (now >= nextAlarm) {
            LivingEntity foe = foe();
            if (foe != null) {
                if (isKnown(foe, now)) {
                    nextAlarm = now + WAITS;
                    return;
                }
                nextAlarm = now + ALARM_AGAIN;
                alarmed = now;
                there = foe.position();
                alarm(foe);
                return;
            }
        }
        if (whistles && now >= nextCall && (c.needsKey() || c.getHealth() < 0.5F * c.getMaxHealth())) {
            nextCall = now + CALL_AGAIN;
            call();
        }
    }

    /** What there is to be afraid of. */
    @Nullable
    private LivingEntity foe() {
        List<Mob> l = c.level().getEntities(EntityTypeTest.forClass(Mob.class), c.getBoundingBox().inflate(SEES, 4, SEES), m -> m != c && GuardJob.isFoe(c, m) && c.hasLineOfSight(m));
        if (l.isEmpty()) return null;
        if (c.fights() && l.size() < CROWD && c.getHealth() > 0.6F * c.getMaxHealth()) return null;
        return l.stream().min(Comparator.comparingDouble(c::distanceToSqr)).get();
    }

    /** A mate has whistled for the same reason already. One whistle is enough. */
    private boolean isKnown(LivingEntity foe, long now) {
        return !crew(o -> now - o.whistle().alarmed < ALARM_AGAIN && o.whistle().there.distanceToSqr(foe.position()) < SAME * SAME).isEmpty();
    }

    private void alarm(LivingEntity foe) {
        blow(true);
        crew(o -> o.fights() && !o.isPassenger() && (!o.party().isIn() || c.party().isWith(o))) // a bodyguard stays with its player
            .stream().limit(MOST_GUARDS).forEach(o -> o.help(foe));
        tell("alarm", foe.getDisplayName());
    }

    private void call() {
        blow(false);
        if (!crew(o -> c.party().isWith(o) && o.isMechanic()).isEmpty()) return; // it sees to everyone who came along, once their player stands still
        for (Cogling o : crew(o -> o.isBusyMending() != null)) {
            o.isBusyMending().call(c);
            return; // one is enough
        }
        tell(c.needsKey() ? "no_winding" : "dented", null);
    }

    /** Its owner's other Coglings in earshot that can come, the nearest first. */
    private List<? extends Cogling> crew(java.util.function.Predicate<Cogling> who) {
        int r = Math.max(c.has(Upgrade.WHISTLE) ? CoglingsConfig.WHISTLE_RANGE.get() : 0, c.knows(Talent.ALARM) ? SHOUT : 0);
        var ship = Ships.under(c);
        return c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(r), o -> o != c && o.isAlive() && o.tension() > 0 && !o.isPaused() && !o.isCalledOff() && Objects.equals(o.getOwnerUUID(), c.getOwnerUUID())
            && o.distanceToSqr(c) <= r * r && Objects.equals(Ships.under(o), ship) && who.test(o)).stream().sorted(Comparator.comparing((Cogling o) -> !c.party().isWith(o)).thenComparingDouble(o -> o.distanceToSqr(c))).toList(); // those who came along with it first
    }

    private void tell(String what, @Nullable Component arg) {
        if (c.level() instanceof ServerLevel s && c.getOwner() instanceof ServerPlayer p && p.level() == s && p.distanceToSqr(c) < 128 * 128)
            p.displayClientMessage(Component.translatable("create_coglings.whistle." + what, c.getDisplayName(), c.getBlockX(), c.getBlockY(), c.getBlockZ(), arg == null ? Component.empty() : arg).withStyle(ChatFormatting.GOLD), true);
    }

    private void blow(boolean alarm) {
        AllSoundEvents.WHISTLE_HIGH.playFrom(c, 0.7F, alarm ? 1.5F : 1.1F);
        if (c.level() instanceof ServerLevel s) s.sendParticles(ParticleTypes.CLOUD, c.getX(), c.getY() + 0.95, c.getZ(), 4, 0.06, 0.1, 0.06, 0.02);
        if (c.has(Upgrade.WHISTLE)) c.award("whistle");
    }
}
