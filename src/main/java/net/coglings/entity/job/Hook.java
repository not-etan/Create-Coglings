package net.coglings.entity.job;

import com.simibubi.create.AllSoundEvents;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.HookLine;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A hook on a line. Whoever it is thrown to comes flying in an arc and lands beside the one who threw it. Players are only tugged: nobody wants to be carried about by a machine. */
public final class Hook {
    private static final int COST = 400, OUT = 8, IN = 14, AGAIN = 200, BLANKET = 200;
    private static final double REACH = 8, LONG = 16, TUG = 1.15;
    private final Cogling c;
    private final Map<Integer, Long> missed = new HashMap<>();
    @Nullable private LivingEntity who;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    private int time;

    Hook(Cogling c) { this.c = c; }

    double reach() { return c.knows(Talent.LONG_ROPE) ? LONG : REACH; }
    boolean isBusy() { return who != null; }

    void interrupt() {
        if (who != null && time > OUT && who.isAlive() && !(who instanceof Player)) land(who);
        who = null;
    }

    /** From its eyes, or over the edge of the hole that somebody sits in. */
    private boolean sees(Entity e) {
        Vec3 eye = c.getEyePosition(), at = e.position().add(0, e.getBbHeight() * 0.6, 0), over = new Vec3(at.x, eye.y, at.z);
        return isClear(c, eye, at) || at.y < eye.y && isClear(c, eye, over) && isClear(c, over, at);
    }

    static boolean isClear(Cogling c, Vec3 a, Vec3 b) { return c.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c)).getType() == HitResult.Type.MISS; }

    /** Where there is room beside it, not in a fire and not over an edge. */
    @Nullable
    private Vec3 spot() {
        BlockPos at = c.blockPosition(), best = null;
        Level level = c.level();
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2))) {
            if (b.getX() == at.getX() && b.getZ() == at.getZ() || !Travel.canStand(level, b) || !c.canBeIn(b) || !level.getBlockState(b.above()).getCollisionShape(level, b.above()).isEmpty()) continue;
            if (best == null || b.distSqr(at) < best.distSqr(at)) best = b.immutable();
        }
        return best == null ? null : Vec3.atBottomCenterOf(best);
    }

    boolean canPull(LivingEntity e) {
        return who == null && e.isAlive() && !e.isPassenger() && !e.isVehicle() && c.tension() > COST && c.distanceTo(e) <= reach() && missed.getOrDefault(e.getId(), 0L) <= c.level().getGameTime()
            && Ships.under(c) == null && Ships.under(e) == null && sees(e) && (e instanceof Player || spot() != null);
    }

    /** False when there is no room, or no clear way for the line. */
    boolean throwTo(LivingEntity e) {
        if (!canPull(e)) return false;
        who = e;
        time = 0;
        c.travel().stop();
        c.lookAt(e, 90, 60);
        c.act(Ships.blockAt(e));
        c.spend(COST);
        HookLine.show(c, e, OUT, e instanceof Player ? 4 : IN);
        c.level().playSound(null, c.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.NEUTRAL, 0.7F, 0.8F);
        return true;
    }

    /** Null as soon as it is done. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (who == null) return null;
        LivingEntity e = who;
        if (!e.isAlive() || e.level() != level) {
            who = null;
            return null;
        }
        time++;
        c.lookAt(e, 30, 60);
        if (time < OUT) return CoglingStatus.WORKING;
        if (time == OUT) {
            c.playSound(SoundEvents.CHAIN_PLACE, 0.8F, 0.9F);
            if (e instanceof Player) {
                Vec3 way = c.position().subtract(e.position());
                e.setDeltaMovement(way.normalize().scale(TUG).add(0, 0.45, 0));
                e.hurtMarked = true;
                done(level, e);
                return null;
            }
            from = e.position();
            to = spot();
            if (to == null) {
                missed.put(e.getId(), level.getGameTime() + AGAIN);
                who = null;
                return null;
            }
        }
        if (e instanceof Cogling m) m.holdStill();
        double way = Math.min(1, (time - OUT) / (double) IN), high = Math.max(1, to.y - from.y + 1);
        // up first, so that it clears the edge, and then over
        double up = Math.min(1, way * 1.7), over = Math.max(0, (way - 0.35) / 0.65);
        e.setPos(from.x + (to.x - from.x) * over, from.y + high * up + (to.y - from.y - high) * Math.max(0, (way - 0.7) / 0.3), from.z + (to.z - from.z) * over);
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
        if (time < OUT + IN) return CoglingStatus.WORKING;
        land(e);
        done(level, e);
        return null;
    }

    private void land(LivingEntity e) {
        e.setPos(to.x, to.y + 0.02, to.z);
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
    }

    private void done(ServerLevel level, LivingEntity e) {
        who = null;
        if (!(e instanceof Player)) {
            AllSoundEvents.CONTRAPTION_ASSEMBLE.playFrom(e, 0.3F, 1.4F);
            level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.3, e.getZ(), 5, 0.2, 0.2, 0.2, 0.02);
        }
        helped(level, c, e);
        c.service().add(Job.MAINTAIN, 1);
        c.award("rescue");
    }

    /** What those who are pulled out, or put out, get on top. */
    static void helped(ServerLevel level, Cogling c, LivingEntity e) {
        if (c.knows(Talent.BANDAGES) && e.getHealth() < e.getMaxHealth()) {
            if (e instanceof Cogling m) m.patch(5);
            else e.heal(6);
            level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight(), e.getZ(), 3, 0.3, 0.2, 0.3, 0);
        }
        if (c.knows(Talent.WET_BLANKET)) {
            if (e instanceof Cogling m) m.soak(BLANKET);
            else e.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, BLANKET, 0, false, true));
            level.sendParticles(ParticleTypes.FALLING_WATER, e.getX(), e.getY() + e.getBbHeight(), e.getZ(), 12, 0.3, 0.1, 0.3, 0);
        }
    }

    /** Whoever falls close to somebody with a net doesn't hurt themselves. */
    public static void falls(net.neoforged.neoforge.event.entity.living.LivingFallEvent e) {
        LivingEntity who = e.getEntity();
        if (e.getDistance() <= 3 || !(who.level() instanceof ServerLevel level) || who instanceof net.minecraft.world.entity.monster.Enemy) return;
        for (Cogling c : level.getEntitiesOfClass(Cogling.class, who.getBoundingBox().inflate(REACH), c -> c != who && c.knows(Talent.SAFETY_NET) && c.tension() > COST && !c.isPaused() && c.hasLineOfSight(who))) {
            if (who instanceof Cogling m && !java.util.Objects.equals(m.getOwnerUUID(), c.getOwnerUUID())) continue;
            e.setDamageMultiplier(0);
            e.setCanceled(true);
            c.spend(300);
            c.lookAt(who, 90, 60);
            c.act(Ships.blockAt(who));
            HookLine.show(c, who, 2, 6);
            level.playSound(null, who.blockPosition(), SoundEvents.WOOL_FALL, SoundSource.NEUTRAL, 1, 0.9F);
            level.sendParticles(ParticleTypes.CLOUD, who.getX(), who.getY() + 0.1, who.getZ(), 8, 0.4, 0, 0.4, 0.02);
            c.mastery().learn(Job.MAINTAIN);
            return;
        }
    }
}
