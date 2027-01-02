package net.coglings.entity.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** A firefighter for people: whoever burns in its area comes before any burning beam. With a hook it also pulls them out of lava. */
final class Rescue {
    private static final int LOOK_EVERY = 5, SPLASH = 50, AGAIN = 40, PAUSE = 8, TIRED = 100, ANSWERS = 48;
    private static final double REACH = 8;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final int radius;
    private final Hook hook;
    private final Map<Integer, Long> missed = new HashMap<>();
    @Nullable private LivingEntity who;
    private int pause;

    Rescue(Cogling c, WorkJob job, WorkCard card, Hook hook) {
        this.c = c;
        this.job = job;
        this.hook = hook;
        work = card.points(PointMode.WORK);
        radius = card.radius();
    }

    void interrupt() {
        who = null;
        hook.interrupt();
    }

    private double reach() { return c.is(Specialty.PUMP_HOSE) ? PumpHose.reach(c) : Math.max(REACH, hook.reach()); }

    private static boolean sitsInIt(LivingEntity e) { return e.isInLava() || e.level().getBlockState(e.blockPosition()).is(BlockTags.FIRE); }

    private static boolean burns(LivingEntity e) { return e.isAlive() && !(e instanceof Enemy) && !e.fireImmune() && !e.isSpectator() && !(e instanceof Player p && p.isCreative()) && (e.isOnFire() || e.isInLava()); }

    /** Who may call from afar. Coglings don't burn. */
    private static boolean isPerson(LivingEntity e) { return e instanceof Player || e instanceof net.minecraft.world.entity.npc.AbstractVillager; }

    /** Null when nobody burns. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (!c.is(Specialty.RESCUE_HOOK) && !c.knows(Talent.SHOWER)) return null;
        if (hook.isBusy()) {
            CoglingStatus s = hook.tick(level);
            if (s != null) return s;
        }
        if (pause > 0) pause--;
        if (who != null && !(burns(who) && who.level() == level)) who = null;
        if (who == null) {
            if (c.tickCount % LOOK_EVERY != 0) return null;
            missed.values().removeIf(t -> t < level.getGameTime());
            for (WorkPoint p : work) if (job.usable(p.pos()))
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(Ships.centre(level, p.pos()), 2 * radius + 1, 2 * radius + 1, 2 * radius + 1), e -> burns(e) && !missed.containsKey(e.getId())))
                    if (who == null || c.distanceToSqr(e) < c.distanceToSqr(who)) who = e;
            if (who == null && c.knows(Talent.ON_CALL))
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(ANSWERS, 24, ANSWERS), e -> isPerson(e) && burns(e) && !missed.containsKey(e.getId())))
                    if (who == null || c.distanceToSqr(e) < c.distanceToSqr(who)) who = e;
            if (who == null) return null;
        }
        boolean deep = sitsInIt(who), hooks = c.is(Specialty.RESCUE_HOOK);
        if (deep && !hooks && who.isInLava()) return miss(level); // water does no good there
        if (c.distanceTo(who) > reach() || !c.hasLineOfSight(who) && !hook.canPull(who)) switch (c.travel().near(Ships.blockAt(who), Math.max(2, Math.min(reach() - 1, c.distanceTo(who) - 1)))) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return miss(level); }
            case ARRIVED -> { }
        }
        if (pause > 0) return CoglingStatus.WORKING;
        pause = PAUSE;
        if (deep && hooks) return hook.throwTo(who) ? CoglingStatus.WORKING : miss(level);
        if (c.tension() < SPLASH || !c.hasLineOfSight(who)) return miss(level);
        c.travel().stop();
        c.lookAt(who, 90, 60);
        c.act(Ships.blockAt(who));
        c.spend(SPLASH);
        PumpHose.stream(level, c, who.position().add(0, who.getBbHeight() * 0.6, 0));
        who.clearFire();
        if (who instanceof Cogling m) m.soak(AGAIN);
        Hook.helped(level, c, who);
        c.service().add(Job.MAINTAIN, 1);
        c.award("rescue");
        who = null;
        return CoglingStatus.WORKING;
    }

    private CoglingStatus miss(ServerLevel level) {
        if (who != null) missed.put(who.getId(), level.getGameTime() + TIRED);
        who = null;
        return CoglingStatus.WORKING;
    }
}
