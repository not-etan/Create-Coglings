package net.coglings.entity.job;

import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Toss;
import net.coglings.machine.Touch;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/** The tide watcher with a life ring: whoever is running out of air is pulled up to the surface. Sneaking says no, and whoever swims down on purpose sneaks anyway. */
public final class Ring {
    private static final int LONG = 160, COST = 100, ROOF = 64, LAND_COST = 150, LAND_REST = 60, FISH_COST = 20, FLOATS = 100;
    private static final double REACH = 4, REACH_LONG = 14, PULL = 0.3, UP = 0.42, LANDS = 8, FISHES = 12, BRINGS = 32;
    /** On whoever has been caught: until when nobody does it again. */
    private static final String LANDED = "create_coglings:landed";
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

    /** Somebody else's animals, on land that is theirs, are their business. */
    public static boolean mayTake(Cogling c, LivingEntity e) { return e instanceof Player || Touch.allowed(e, c.hands(), false); }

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
            if (!mayTake(c, e)) return null;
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

    /** The ring is there before they hit the ground. */
    public static void lands(LivingFallEvent e) {
        LivingEntity v = e.getEntity();
        if (!(v.level() instanceof ServerLevel level) || e.getDistance() < 4 || v.getPersistentData().getLong(LANDED) > level.getGameTime()) return;
        for (Cogling c : level.getEntitiesOfClass(Cogling.class, v.getBoundingBox().inflate(2 * LANDS), c -> c.knows(Talent.SOFT_LANDING) && c.isAwake())) {
            double r = c.knows(Talent.LONG_LINE) ? 2 * LANDS : LANDS;
            if (!isInNeed(c, v) || c.distanceToSqr(v) > r * r || !mayTake(c, v)) continue;
            e.setCanceled(true);
            v.fallDistance = 0;
            v.getPersistentData().putLong(LANDED, level.getGameTime() + LAND_REST);
            Toss.show(c, v.blockPosition(), new ItemStack(net.coglings.Upgrade.LIFE_RING.item()), false);
            c.lookAt(v, 90, 60);
            c.spend(LAND_COST);
            if (c.trade() != null && c.trade().job != null) c.service().add(c.trade().job, 1);
            c.award("job/rescue");
            level.playSound(null, v.blockPosition(), SoundEvents.WOOL_FALL, SoundSource.NEUTRAL, 1, 0.8F);
            level.sendParticles(ParticleTypes.POOF, v.getX(), v.getY() + 0.1, v.getZ(), 12, 0.5, 0.05, 0.5, 0.03);
            return;
        }
    }

    /** What has been floating in the water for a while goes to the nearest player of its crew. What a stream carries along is meant to go where it goes. */
    public static boolean fish(Cogling c) {
        if (!c.knows(Talent.FISH_IT_OUT) || c.tickCount % 10 != 0) return false;
        ServerLevel level = (ServerLevel) c.level();
        double r = c.knows(Talent.LONG_LINE) ? 2 * FISHES : FISHES;
        for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, c.getBoundingBox().inflate(r), i -> i.isAlive() && i.isInWater() && i.getAge() > FLOATS && !i.hasPickUpDelay() && i.getDeltaMovement().horizontalDistanceSqr() < 1e-3 && c.hasLineOfSight(i))) {
            if (!(level.getNearestPlayer(c.getX(), c.getY(), c.getZ(), BRINGS, p -> p instanceof Player q && !q.isSpectator() && c.obeys(q)) instanceof Player p)) return false;
            if (!Touch.allowed(level, i.blockPosition(), net.minecraft.core.Direction.UP, c.hands())) continue;
            Toss.show(c, i.blockPosition(), i.getItem(), true);
            level.sendParticles(ParticleTypes.SPLASH, i.getX(), i.getY() + 0.3, i.getZ(), 10, 0.2, 0.1, 0.2, 0.1);
            i.teleportTo(p.getX(), p.getY() + 0.3, p.getZ());
            i.setDeltaMovement(Vec3.ZERO);
            c.lookAt(p, 90, 60);
            c.swing(p.blockPosition());
            c.spend(FISH_COST);
            if (c.trade() != null && c.trade().job != null) c.mastery().learn(c.trade().job);
            level.playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.NEUTRAL, 0.6F, 1.1F);
            return true;
        }
        return false;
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
