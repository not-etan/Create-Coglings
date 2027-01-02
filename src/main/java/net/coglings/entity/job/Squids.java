package net.coglings.entity.job;

import java.util.List;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.machine.Touch;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.GlowSquid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The herder's swimming friends: it tickles a squid, which lets go of one ink sac and swims off unhurt. The squid remembers when that was. */
final class Squids {
    private static final String TICKLED = "create_coglings:tickled";
    private static final int UP = 3, LOOK_EVERY = 60, PATIENCE = 400, TICKLE = 30, MISSED = 600;
    private static final double REACH = 1.2;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkCard.Area> areas;
    private final Approach approach;
    private final java.util.Map<java.util.UUID, Long> missed = new java.util.HashMap<>();
    @Nullable private Squid squid;
    private int look, age, tickles;

    Squids(Cogling c, WorkJob job, List<WorkCard.Area> areas) {
        this.c = c;
        this.job = job;
        this.areas = areas;
        approach = new Approach(c);
        look = c.getId() % LOOK_EVERY;
    }

    boolean isBusy() { return squid != null; }

    void interrupt() {
        if (squid != null) Claims.release(c.level(), key(squid), c.getUUID());
        squid = null;
        age = tickles = 0;
        approach.stop();
    }

    private static BlockPos key(Squid s) { return new BlockPos(s.getId(), -100000, 0); }

    private boolean isReady(ServerLevel level, Squid s) {
        long last = s.getPersistentData().getLong(TICKLED);
        return s.isAlive() && s.isInWater() && !s.getType().is(HerdJob.SPARED) && !missed.containsKey(s.getUUID()) && (last == 0 || level.getGameTime() - last >= CoglingsConfig.INK_EVERY.get() * 20L) && Claims.isFree(level, key(s), c.getUUID());
    }

    private void search(ServerLevel level) {
        missed.values().removeIf(t -> t < level.getGameTime());
        double least = Double.MAX_VALUE;
        Squid best = null;
        for (WorkCard.Area a : areas) {
            WorkPoint p = a.at();
            if (!job.usable(p.pos()) || p.ship().isPresent()) continue;
            for (Squid s : level.getEntitiesOfClass(Squid.class, a.box(UP, UP), s -> isReady(level, s))) {
                double d = c.distanceToSqr(s);
                if (d < least && Touch.allowed(s, c.hands(), false)) {
                    least = d;
                    best = s;
                }
            }
        }
        if (best != null && Claims.claim(level, key(best), c.getUUID())) squid = best;
    }

    /** Null when there is no squid that could be tickled. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (!CoglingsConfig.INK.get() || !c.swims() || areas.isEmpty()) return null;
        if (squid == null) {
            if (look-- > 0) return null;
            look = LOOK_EVERY;
            search(level);
            if (squid == null) return null;
        }
        if (++age > PATIENCE || !isReady(level, squid)) {
            if (age > PATIENCE) missed.put(squid.getUUID(), level.getGameTime() + MISSED);
            interrupt();
            return CoglingStatus.WORKING;
        }
        Claims.claim(level, key(squid), c.getUUID());
        switch (approach.to(squid, REACH)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                missed.put(squid.getUUID(), level.getGameTime() + MISSED);
                interrupt();
                return CoglingStatus.WORKING;
            }
            case ARRIVED -> { }
        }
        c.lookAt(squid, 90, 60);
        squid.setDeltaMovement(squid.getDeltaMovement().scale(0.5)); // it holds still for that
        if (tickles++ % 10 == 0) c.swing(Ships.blockAt(squid));
        if (tickles < TICKLE) return CoglingStatus.WORKING;
        boolean glows = squid instanceof GlowSquid;
        squid.getPersistentData().putLong(TICKLED, level.getGameTime());
        level.sendParticles(glows ? ParticleTypes.GLOW_SQUID_INK : ParticleTypes.SQUID_INK, squid.getX(), squid.getY() + 0.4, squid.getZ(), 20, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, squid.blockPosition(), glows ? SoundEvents.GLOW_SQUID_SQUIRT : SoundEvents.SQUID_SQUIRT, SoundSource.NEUTRAL, 0.4F, 1.3F);
        ItemStack over = c.pickUp(new ItemStack(glows ? Items.GLOW_INK_SAC : Items.INK_SAC));
        if (!over.isEmpty()) c.spawnAtLocation(over);
        c.act(Ships.blockAt(squid));
        c.service().add(net.coglings.card.Job.HERD, 1);
        c.award("job/tickle");
        interrupt();
        look = 10;
        return CoglingStatus.WORKING;
    }
}
