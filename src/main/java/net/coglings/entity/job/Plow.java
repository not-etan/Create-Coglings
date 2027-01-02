package net.coglings.entity.job;

import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.coglings.machine.Touch;
import net.coglings.route.Cars;
import net.coglings.route.Track;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.items.IItemHandler;

/** A plow in front of a car or a boat: animals step aside, ice breaks, and it doesn't have to stop. Players, villagers, Coglings and other vehicles it waits for, like everybody else. */
public final class Plow {
    /** What driving costs with it, as a share of what it costs without. And the winding for each block that it takes away. */
    private static final double HEAVY = 1.5;
    private static final int PER_BLOCK = 10, AGAIN = 40, LAY = 20;
    private static final double RAMS = 0.18, RAM_NEAR = 3.4;
    private static final float HURTS = 4, SHELTER = 0.5F;
    private static final String HIT = Coglings.ID + ":plowed";
    private final Cogling c;

    Plow(Cogling c) { this.c = c; }

    boolean on() { return c.is(Specialty.PLOW); }
    double cost() { return CoglingsConfig.DRIVE_COST.get() * (on() ? HEAVY : 1); }
    private boolean isWide() { return c.knows(Talent.WIDE_BLADE); }

    /** Whoever this one may be pushed aside by it. */
    private static boolean isPushable(Entity e) {
        return e instanceof Mob m && !(m instanceof Cogling) && !(m instanceof AbstractVillager) && !(m instanceof AbstractGolem) && !m.isLeashed() && !m.isPassenger() && !m.isVehicle() && !m.isNoAi()
            && m.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1;
    }

    /** Somebody on the road. True if they are out of the way, or soon will be. @param along which way the road goes @param h how fast it drives */
    boolean clears(ServerLevel level, Entity v, Entity e, Vec3 along, double h) {
        if (!on() || !isPushable(e)) return false;
        Mob m = (Mob) e;
        Vec3 off = m.position().subtract(v.position()), right = new Vec3(-along.z, 0, along.x);
        boolean foe = GuardJob.isFoe(c, m), rams = foe && c.knows(Talent.BULL_BAR) && h > RAMS;
        if (rams && off.horizontalDistance() > RAM_NEAR) return true; // it drives right into them
        double side = off.dot(right) >= 0 ? 1 : -1;
        if (!foe && !hasFloor(level, m, right.scale(side)) && !hasFloor(level, m, right.scale(side = -side))) return false; // off a bridge nobody is pushed
        if (!foe && !Touch.allowed(m, c.hands(), false)) return false;
        if (rams) {
            long now = level.getGameTime();
            if (m.getPersistentData().getLong(HIT) > now) return true;
            m.getPersistentData().putLong(HIT, now + AGAIN);
            m.hurt(c.damageSources().mobAttack(c), HURTS);
            m.setDeltaMovement(along.scale(0.5).add(right.scale(0.7 * side)).add(0, 0.55, 0));
            Plight.stun(m);
            level.playSound(null, m.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.35F, 1.5F);
            level.sendParticles(ParticleTypes.CRIT, m.getX(), m.getY() + 0.6, m.getZ(), 10, 0.3, 0.3, 0.3, 0.3);
        } else {
            if (m.onGround() || m.isInWater()) level.playSound(null, m.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 0.3F, 0.8F);
            double x = m.getDeltaMovement().y;
            m.setDeltaMovement(right.scale(0.5 * side).add(0, m.onGround() || m.isInWater() ? 0.25 : x, 0));
        }
        m.hurtMarked = true;
        return true;
    }

    private static boolean hasFloor(ServerLevel level, Mob m, Vec3 side) {
        AABB there = m.getBoundingBox().move(side.scale(1.8));
        return level.noCollision(m, there.move(0, 0.3, 0)) && (!level.noCollision(m, there.move(0, -1.2, 0)) || level.containsAnyLiquid(there.move(0, -1, 0)));
    }

    /** A few times a second on the way: what lies in front of it. */
    void sweeps(ServerLevel level, Entity v, Track track, double s, int dir, double h, Freight freight, @Nullable IItemHandler hold) {
        if (!on() || h < 0.01 && c.tickCount % 20 != 0) return;
        int wide = isWide() ? 2 : 1;
        boolean boat = Cars.isBoat(v), clears = c.knows(Talent.CLEAR_WAY);
        if (boat || clears) for (int d = 1; d <= 5; d++) {
            Vec3 at = d < 3 ? v.position().add(Vec3.directionFromRotation(0, v.getYRot()).scale(d)) : track.at(s + d * dir), on = Vec3.directionFromRotation(0, track.yaw(s + d * dir, dir));
            for (double side = -wide; side <= wide; side += 0.9) {
                double x = at.x - on.z * side, z = at.z + on.x * side;
                if (boat) for (int dy = 0; dy >= -1; dy--) breaks(level, BlockPos.containing(x, v.getY() + 0.1 + dy, z));
                if (clears) for (int dy = boat ? 1 : 0; dy <= 2; dy++) clears(level, BlockPos.containing(x, (boat ? v.getY() : at.y) + 0.1 + dy, z));
            }
        }
        if (!c.knows(Talent.ROAD_SWEEPER)) return;
        Vec3 nose = v.position().add(Vec3.directionFromRotation(0, v.getYRot()));
        for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(nose, 1, 1, 1).inflate(wide + 0.5, 1, wide + 0.5), i -> i.isAlive() && !i.hasPickUpDelay() && i.getAge() > LAY)) {
            ItemStack had = i.getItem(), left = freight.sweep(hold, had.copy());
            if (left.getCount() >= had.getCount() || !level.mayInteract(c.hands(), i.blockPosition())) continue;
            level.sendParticles(ParticleTypes.POOF, i.getX(), i.getY() + 0.2, i.getZ(), 2, 0.1, 0.1, 0.1, 0.01);
            level.playSound(null, i.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.25F, 1.2F);
            if (left.isEmpty()) i.discard();
            else i.setItem(left);
        }
    }

    private void breaks(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return;
        BlockState was = level.getBlockState(p);
        if (!was.is(Blocks.ICE) && !was.is(Blocks.FROSTED_ICE) || !may(level, p, was)) return;
        level.setBlockAndUpdate(p, Blocks.WATER.defaultBlockState()); // not as if it was dug up: that leaves no water without anything under it
        level.levelEvent(2001, p, Block.getId(was));
        c.spend(PER_BLOCK);
    }

    private void clears(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return;
        BlockState was = level.getBlockState(p);
        if (was.isAir() || !isGrowth(was) || !may(level, p, was)) return;
        level.destroyBlock(p, true, c);
        c.spend(PER_BLOCK);
    }

    /** What the weather and the years leave on a road. Nothing that somebody has put there. */
    private static boolean isGrowth(BlockState s) {
        if (s.is(BlockTags.LEAVES)) return s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT);
        return s.is(Blocks.SNOW) || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN) || s.is(Blocks.DEAD_BUSH) || s.is(Blocks.VINE) || s.is(Blocks.COBWEB);
    }

    private boolean may(ServerLevel level, BlockPos p, BlockState was) {
        return level.mayInteract(c.hands(), p) && Touch.allowed(level, p, Direction.UP, c.hands()) && !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, p, was, c.hands())).isCanceled();
    }

    /** Whoever rides with a master sits behind its steel. */
    public static void shelters(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide || !v.isPassenger() || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Entity car = v.getRootVehicle();
        if (!Cars.isCar(car) || !(car.getFirstPassenger() instanceof Cogling c) || !c.knows(Talent.ARMORED)) return;
        e.setAmount(e.getAmount() * SHELTER);
        ((ServerLevel) v.level()).sendParticles(ParticleTypes.WAX_OFF, v.getX(), v.getY() + 1, v.getZ(), 4, 0.3, 0.4, 0.3, 0.5);
    }
}
