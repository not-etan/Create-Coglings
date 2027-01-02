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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** What a Rivet Gun can do besides patching mates from afar, which {@link MaintainJob} sees to. */
final class Rivets {
    private static final double REACH = 8, FAR = 14;
    private static final int GOLEMS_EVERY = 40, PINS_EVERY = 10, PINNED = 60, PIN_REST = 60, PIN_COST = 100;
    private static final float PLATE = 4, SHARE = 0.75F, GOLEM = 25;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final int radius;
    private final Supply supply;
    private final Map<Integer, Long> missed = new HashMap<>();
    @Nullable private IronGolem golem;
    private int look, aim;
    private long loaded;

    Rivets(Cogling c, WorkJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        work = card.points(PointMode.WORK);
        radius = card.radius();
        supply = new Supply(c, job, card.points(PointMode.TAKE));
    }

    void interrupt() {
        golem = null;
        aim = 0;
        supply.forget();
    }

    static double reach(Cogling c) { return c.knows(Talent.FAR_SHOT) ? FAR : REACH; }

    boolean hits(LivingEntity e) { return c.is(Specialty.RIVET_GUN) && c.distanceTo(e) <= reach(c) && sees(e); }

    /** Straight at it, or in an arc over a fence or a low wall. */
    private boolean sees(LivingEntity e) {
        if (c.hasLineOfSight(e)) return true;
        net.minecraft.world.phys.Vec3 a = c.getEyePosition(), b = e.getEyePosition();
        double top = Math.max(a.y, b.y) + 1.1;
        net.minecraft.world.phys.Vec3 up = new net.minecraft.world.phys.Vec3(a.x, top, a.z), down = new net.minecraft.world.phys.Vec3(b.x, top, b.z);
        return Hook.isClear(c, a, up) && Hook.isClear(c, up, down) && Hook.isClear(c, down, b);
    }

    private void shoot(LivingEntity at, ItemStack what) {
        ServerLevel level = (ServerLevel) c.level();
        c.toss(Ships.blockAt(at), what, false);
        level.playSound(null, c.blockPosition(), SoundEvents.DISPENSER_LAUNCH, SoundSource.NEUTRAL, 0.5F, 1.6F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.getX(), at.getY() + at.getBbHeight() * 0.6, at.getZ(), 8, 0.2, 0.2, 0.2, 0.1);
    }

    /** One rivet for a mate, and where the one may go that bounces off. */
    void patch(Cogling mate, float health, ItemStack alloy, List<Cogling> mates) {
        if (c.distanceTo(mate) > 2) shoot(mate, alloy);
        fix(mate, health);
        if (!c.knows(Talent.RICOCHET)) return;
        Cogling next = null;
        for (Cogling m : mates) if (m != mate && m != c && m.distanceTo(mate) <= 5 && mate.hasLineOfSight(m) && m.getHealth() < m.getMaxHealth() && (next == null || m.getHealth() < next.getHealth())) next = m;
        if (next == null) return;
        ((ServerLevel) c.level()).sendParticles(ParticleTypes.CRIT, next.getX(), next.getY() + 0.5, next.getZ(), 8, 0.2, 0.2, 0.2, 0.1);
        mate.toss(Ships.blockAt(next), alloy, false);
        fix(next, health);
    }

    private void fix(Cogling m, float health) {
        m.patch(health);
        if (c.knows(Talent.OVERPLATE)) m.overplate(PLATE);
    }

    /** Null with nothing to shoot at. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (!c.is(Specialty.RIVET_GUN)) return null;
        if (c.knows(Talent.PIN_DOWN) && c.tickCount % PINS_EVERY == 0 && level.getGameTime() >= loaded && c.tension() > PIN_COST) pin(level);
        if (!c.knows(Talent.GOLEMS)) return null;
        if (golem != null && !(golem.isAlive() && golem.getHealth() < golem.getMaxHealth())) golem = null;
        if (golem == null) {
            if (--look > 0) return null;
            look = GOLEMS_EVERY;
            missed.values().removeIf(t -> t < level.getGameTime());
            for (WorkPoint p : work) for (IronGolem g : level.getEntitiesOfClass(IronGolem.class, new AABB(p.pos()).inflate(radius, 6, radius), g -> g.isAlive() && g.getHealth() < SHARE * g.getMaxHealth() && !missed.containsKey(g.getId())))
                if (golem == null || c.distanceToSqr(g) < c.distanceToSqr(golem)) golem = g;
            if (golem == null) return supply.giveBack(s -> s.is(Items.IRON_INGOT));
        }
        CoglingStatus s = supply.fetch(i -> i.is(Items.IRON_INGOT), i -> true, 1, 4);
        if (s != null) {
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) return miss(level);
            return s;
        }
        if (!hits(golem)) switch (c.travel().near(Ships.blockAt(golem), Math.max(2, Math.min(reach(c), c.distanceTo(golem)) - 1))) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return miss(level); }
            case ARRIVED -> { }
        }
        c.travel().stop();
        c.lookAt(golem, 90, 60);
        if (++aim < 30) return CoglingStatus.WORKING;
        aim = 0;
        shoot(golem, new ItemStack(Items.IRON_INGOT));
        supply.use(i -> i.is(Items.IRON_INGOT), 1);
        golem.heal(GOLEM);
        golem.playSound(SoundEvents.IRON_GOLEM_REPAIR, 1, 1);
        c.service().add(Job.MAINTAIN, 1);
        return CoglingStatus.WORKING;
    }

    @Nullable
    private CoglingStatus miss(ServerLevel level) {
        if (golem != null) missed.put(golem.getId(), level.getGameTime() + 200);
        golem = null;
        return null;
    }

    /** A monster that goes for one of them is nailed to the floor for a moment. */
    private void pin(ServerLevel level) {
        Mob best = null;
        for (Mob m : level.getEntitiesOfClass(Mob.class, c.getBoundingBox().inflate(reach(c)), m -> GuardJob.isFoe(c, m) && Plight.canStick(m) && !Plight.isStuck(m) && isAfterUs(m) && c.hasLineOfSight(m))) if (best == null || c.distanceToSqr(m) < c.distanceToSqr(best)) best = m;
        if (best == null) return;
        loaded = level.getGameTime() + PIN_REST;
        c.lookAt(best, 90, 60);
        c.spend(PIN_COST);
        shoot(best, new ItemStack(Items.IRON_NUGGET));
        Plight.glue(level, best, PINNED, false, false, false);
        c.mastery().learn(Job.MAINTAIN);
    }

    private boolean isAfterUs(Mob m) {
        LivingEntity t = m.getTarget();
        return t instanceof Cogling o && java.util.Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()) || t instanceof Player p && Cogling.isFriend(c.level(), c.getOwnerUUID(), p);
    }
}
