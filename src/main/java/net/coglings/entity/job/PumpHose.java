package net.coglings.entity.job;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A Pump PumpHose: fires go out from afar, and what was sprayed doesn't catch fire for a while. */
final class PumpHose {
    private static final double REACH = 12, LONG = 18, JET = 10;
    private static final int COST = 20, EVERY = 10, MINUTE = 1200, CELLS = 96, CHECKS = 3, KEEP = 900;
    private final Cogling c;
    private final WorkJob job;
    private final WorkCard card;
    private final List<WorkPoint> work;
    /** Lava and fireplaces it has looked around already, and until when that is enough. */
    private final Long2LongOpenHashMap seen = new Long2LongOpenHashMap();
    @Nullable private BlockPos dry;
    private int pause, cursor, jet;

    PumpHose(Cogling c, WorkJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        this.card = card;
        work = card.points(PointMode.WORK);
    }

    static double reach(Cogling c) { return c.knows(Talent.LONG_HOSE) ? LONG : REACH; }

    void interrupt() { dry = null; }

    /** Water in an arc from its hands. */
    static void stream(ServerLevel level, Cogling c, Vec3 to) {
        Vec3 from = c.position().add(0, 0.7, 0).add(Vec3.directionFromRotation(0, c.yBodyRot).scale(0.5));
        double far = from.distanceTo(to), high = 0.25 + 0.06 * far;
        int n = (int) Math.ceil(far * 3);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            Vec3 at = from.lerp(to, t).add(0, 4 * high * t * (1 - t), 0);
            level.sendParticles(i % 3 == 0 ? ParticleTypes.SPLASH : ParticleTypes.FALLING_WATER, at.x, at.y, at.z, 1, 0.04, 0.04, 0.04, 0);
        }
        level.sendParticles(ParticleTypes.SPLASH, to.x, to.y, to.z, 20, 0.5, 0.4, 0.5, 0.1);
        level.playSound(null, c.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 0.25F, 1.7F);
    }

    private void spray(ServerLevel level, BlockPos p) {
        boolean much = c.knows(Talent.DRENCH);
        c.travel().stop();
        c.face(p);
        c.act(p);
        c.spend(COST);
        stream(level, c, Ships.centre(level, p));
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -2, -2), p.offset(2, 2, 2))) if (level.getBlockState(q).is(BlockTags.FIRE) && !Rebuild.isHearth(level.getBlockState(q.below())) && level.mayInteract(c.hands(), q)) {
            level.removeBlock(q, false);
            level.sendParticles(ParticleTypes.CLOUD, q.getX() + 0.5, q.getY() + 0.4, q.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.01);
        }
        level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
        Wet.spray(level, p, much ? 5 : 3, much ? 3 * MINUTE : MINUTE);
        pause = EVERY;
    }

    /** Null as soon as the fire there is out. */
    @Nullable
    CoglingStatus douse(ServerLevel level, BlockPos p) {
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        switch (c.travel().across(p, reach(c))) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        spray(level, p);
        c.service().add(Job.MAINTAIN, 1);
        return null;
    }

    /** Nothing burns. What it does besides, or null. */
    @Nullable
    CoglingStatus idle(ServerLevel level) {
        if (pause > 0) pause--;
        if (c.knows(Talent.WATER_JET) && --jet <= 0) {
            jet = 10;
            Mob foe = level.getNearestEntity(level.getEntitiesOfClass(Mob.class, c.getBoundingBox().inflate(JET), m -> GuardJob.isFoe(c, m) && c.hasLineOfSight(m)), net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().ignoreLineOfSight(), c, c.getX(), c.getY(), c.getZ());
            if (foe != null && c.tension() > COST) {
                jet = 20;
                c.travel().stop();
                c.lookAt(foe, 90, 60);
                c.act(foe.blockPosition());
                c.spend(COST);
                stream(level, c, foe.position().add(0, foe.getBbHeight() * 0.6, 0));
                Vec3 way = foe.position().subtract(c.position()).multiply(1, 0, 1).normalize();
                foe.knockback(0.9, -way.x, -way.z);
                foe.hurtMarked = true;
                foe.clearFire();
                if (foe.isSensitiveToWater()) foe.hurt(level.damageSources().drown(), 2);
                c.mastery().learn(Job.MAINTAIN);
                return CoglingStatus.WORKING;
            }
        }
        if (!c.knows(Talent.FIRE_WATCH) || work.isEmpty()) return null;
        if (dry == null) dry = search(level);
        if (dry == null) return null;
        if (pause > 0) return CoglingStatus.WORKING;
        switch (c.travel().across(dry, reach(c))) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { dry = null; return null; }
            case ARRIVED -> { }
        }
        spray(level, dry);
        c.mastery().learn(Job.MAINTAIN);
        dry = null;
        return CoglingStatus.WORKING;
    }

    /** Something that burns well, close to lava or an open fire, and not wet. */
    @Nullable
    private BlockPos search(ServerLevel level) {
        int r = card.radius(), side = 2 * r + 1, high = 13, per = side * side * high, checks = 0;
        long now = level.getGameTime();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; n < CELLS && checks < CHECKS; n++) {
            if (cursor >= per * work.size()) {
                cursor = 0;
                seen.values().removeIf(t -> t <= now);
            }
            int i = cursor % per;
            BlockPos m = work.get(cursor / per).pos();
            cursor++;
            p.set(m.getX() + i % side - r, m.getY() - 4 + i / (side * side), m.getZ() + i / side % side - r);
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (!(s.getFluidState().is(FluidTags.LAVA) && level.getBlockState(p.above()).isAir() || s.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(s)) || seen.get(p.asLong()) > now) continue;
            checks++;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -1, -3), p.offset(3, 3, 3)))
                if (level.getBlockState(q).isFlammable(level, q, Direction.UP) && !Wet.is(level, q) && job.usable(q)) return q.immutable();
            seen.put(p.asLong(), now + KEEP);
        }
        return null;
    }
}
