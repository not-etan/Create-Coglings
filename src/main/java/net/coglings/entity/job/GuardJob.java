package net.coglings.entity.job;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * Keeps monsters away from the marked places: walks from one to the next, fights what comes near with whatever it was handed, and patches itself up with andesite alloy from the marked inventories.
 * Any mod's monsters are known by the game's own sign for them. Those that only defend themselves are left alone until they go for someone.
 */
public class GuardJob extends WorkJob {
    /** Monsters by name only, and things that shouldn't be fought. */
    public static final TagKey<EntityType<?>> SPARED = TagKey.create(Registries.ENTITY_TYPE, Coglings.id("guard_never")), FOES = TagKey.create(Registries.ENTITY_TYPE, Coglings.id("guard_always"));
    private static final int LOOK_EVERY = 20, SWING = 20, IGNORE = 300, STAY = 160, UP = 6;
    private static final double REACH = 0.9, CHASE = 8;

    private final Supply supply;
    private final Approach approach;
    private final Map<Integer, Long> ignored = new HashMap<>();
    @Nullable private LivingEntity foe;
    private int swing, look, round, stay, mending;
    private boolean noAlloy;
    /** Someone's whistle: until when it helps out, also away from its own marks. */
    private long helping;
    private static final int HELP = 600;
    private static final double AFAR = 48;

    /** Leaves its place for a while to fight this one. Whoever is in a fight already goes on with that. */
    public void help(LivingEntity e) {
        if (foe != null || !allowed() || !isFoe(e)) return;
        foe = e;
        stay = 0;
        helping = c.level().getGameTime() + HELP;
    }

    private boolean isHelping(LivingEntity e) { return c.level().getGameTime() < helping && c.distanceToSqr(e) < AFAR * AFAR; }

    public GuardJob(Cogling c, WorkCard card) {
        super(c, card);
        supply = new Supply(c, this, card.points(PointMode.TAKE));
        approach = new Approach(c);
        look = c.getId() % LOOK_EVERY;
    }

    @Override
    public void interrupt() {
        super.interrupt();
        letGo();
        supply.forget();
        mending = 0;
    }

    /** Monsters about, or it needs mending itself. */
    @Override
    public boolean calls() {
        if (!allowed() || !c.has(Upgrade.PLATING)) return false;
        if (look-- > 0) return false; // asked every five ticks
        look = LOOK_EVERY / 5;
        watch();
        boolean yes = foe != null;
        foe = null;
        return yes;
    }

    private void letGo() {
        foe = null;
        helping = 0;
        c.setTarget(null);
        approach.stop();
    }

    /** From each mark twice as far as other jobs look. */
    private double radius() { return 2 * card.radius() + 0.5; }

    @Override
    public CoglingStatus tick() {
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        if (!c.has(Upgrade.PLATING)) {
            c.setAt(Upgrade.PLATING.item().getDescription());
            return CoglingStatus.UNFIT;
        }
        if (swing > 0) swing--;
        if (look-- <= 0) {
            look = LOOK_EVERY;
            if (allowed()) watch();
            else letGo();
        }
        if (foe != null) return fight();
        if (c.getHealth() < c.getMaxHealth() * (mending > 0 ? 0.95 : 0.7) && mend() instanceof CoglingStatus s) return s;
        mending = 0;
        return patrol();
    }

    // ------------------------------------------------------------------------------------------------ who

    private void watch() {
        long now = c.level().getGameTime();
        ignored.values().removeIf(t -> t < now);
        if (foe != null && (!isFoe(foe) || !covers(foe, CHASE) && !isHelping(foe))) letGo();
        double best = foe == null ? Double.MAX_VALUE : 0.5 * rank(foe); // sticks to the one it has
        for (WorkPoint p : work) {
            if (!ticking(p.pos()) || !p.isHere(c.level())) continue;
            double r = radius();
            AABB area = p.ship().isPresent() ? AABB.ofSize(Ships.centre(c.level(), p.pos()), 3 * r, 3 * r, 3 * r) : new AABB(p.pos()).inflate(r, UP, r);
            for (Mob m : c.level().getEntities(EntityTypeTest.forClass(Mob.class), area, m -> m != c && isFoe(m) && covers(m, 0))) {
                double d = rank(m);
                if (d >= best || ignored.containsKey(m.getId()) || !sees(m)) continue;
                best = d;
                foe = m;
            }
        }
    }

    /** The nearest first, sooner if it is after someone. In a crowd, though, whoever is within reach and weakest: running after one that was knocked back costs more blows than it saves. */
    private double rank(LivingEntity e) {
        double d = c.distanceToSqr(e);
        return d < 2.2 * 2.2 ? Math.min(d, 0.02 * e.getHealth()) : e instanceof Mob m && threatens(m) ? 0.25 * d : d;
    }

    /** Through a wall nothing is noticed, unless it is already at someone's throat. */
    private boolean sees(Mob m) { return c.hasLineOfSight(m) || threatens(m) && c.distanceToSqr(m) < 24 * 24; }

    private boolean covers(Entity e, double more) {
        double r = radius() + more;
        for (WorkPoint p : work) if (ticking(p.pos()) && new AABB(p.pos()).inflate(r, UP + more, r).contains(Ships.toLocal(c.level(), p.pos(), e.position()))) return true;
        return false;
    }

    private boolean isFoe(LivingEntity e) { return isFoe(c, e); }

    /** Whether a guard among this one's crew would fight it. */
    public static boolean isFoe(Cogling c, LivingEntity e) {
        EntityType<?> type = e.getType();
        if (!e.isAlive() || e.isRemoved() || e.isInvulnerable() || type.is(SPARED) || type.is(Tags.EntityTypes.BOSSES) || c.isAlliedTo(e)) return false;
        if (type.is(FOES)) return true;
        if (!(e instanceof Mob m) || e instanceof OwnableEntity o && o.getOwnerUUID() != null || e.hasCustomName() || m.isLeashed() || m.getVehicle() instanceof AbstractContraptionEntity) return false;
        if (!(e instanceof Enemy) || e instanceof NeutralMob || e instanceof Animal || e instanceof Piglin) return !(e instanceof AbstractGolem) && !(e instanceof AbstractVillager) && threatens(c, m);
        if (e instanceof Slime s && s.isTiny() && !(e instanceof MagmaCube)) return false; // can't hurt anyone
        return !(e instanceof ZombieVillager z && z.isConverting());
    }

    private boolean threatens(Mob m) { return threatens(c, m); }

    private static boolean threatens(Cogling c, Mob m) {
        LivingEntity t = m.getTarget();
        return t instanceof Player p && !p.isCreative() || t instanceof Cogling mate && java.util.Objects.equals(mate.getOwnerUUID(), c.getOwnerUUID());
    }

    /** Creepers would answer a blow by going off. They take no notice of clockwork, so they can be driven away from what it guards. */
    public static void shun(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof Cogling && e.getEntity() instanceof net.minecraft.world.entity.monster.Creeper) e.setCanceled(true);
    }

    // ------------------------------------------------------------------------------------------------ the fight

    private CoglingStatus fight() {
        LivingEntity e = foe;
        if (!isFoe(e)) {
            letGo();
            look = 0;
            return CoglingStatus.FIGHTING;
        }
        c.setTarget(e);
        c.setAt(e.getDisplayName());
        if (c.isPassenger()) c.stopRiding();
        Travel.Result way = approach.to(e, REACH);
        if (way == Travel.Result.FAILED) {
            ignored.put(e.getId(), c.level().getGameTime() + IGNORE);
            letGo();
            return CoglingStatus.UNREACHABLE;
        }
        if (way == Travel.Result.MOVING) {
            if (swing <= 0) look = Math.min(look, 5); // someone else may be nearer by now
            return CoglingStatus.FIGHTING;
        }
        Vec3 to = e.position().subtract(c.position());
        c.faceYaw((float) (Math.atan2(to.z, to.x) * 180 / Math.PI) - 90F);
        c.getLookControl().setLookAt(e, 60, 60);
        if (swing > 0) return CoglingStatus.FIGHTING;
        swing = SWING;
        c.strike(e);
        c.spend(CoglingsConfig.BLOW_COST.get());
        if (!e.isAlive()) {
            c.fought();
            letGo();
            look = 0;
        }
        return CoglingStatus.FIGHTING;
    }

    /** Null when it is whole again, or there is nothing to mend it with. */
    @Nullable
    private CoglingStatus mend() {
        if (noAlloy && c.tickCount % 200 != 0) return null;
        Predicate<ItemStack> alloy = i -> i.is(AllItems.ANDESITE_ALLOY.get());
        CoglingStatus s = supply.fetch(alloy, alloy, 1, 4);
        noAlloy = s == CoglingStatus.STUCK;
        if (s != null) return noAlloy ? null : s;
        mending++;
        c.travel().stop();
        if (mending % 10 == 5) c.swing(c.blockPosition());
        if (mending < 30) return CoglingStatus.WORKING;
        mending = 1;
        supply.use(alloy, 1);
        c.patch(CoglingsConfig.REPAIR.get().floatValue());
        return CoglingStatus.WORKING;
    }

    // ------------------------------------------------------------------------------------------------ on patrol

    private CoglingStatus patrol() {
        c.setAt(net.minecraft.network.chat.Component.empty());
        List<WorkPoint> posts = work;
        WorkPoint p = posts.get(round % posts.size());
        if (!usable(p.pos())) {
            round++;
            return unreachableOr(CoglingStatus.WATCHING);
        }
        if (stay > 0) {
            stay--;
            if (stay % 40 == 0) c.setYHeadRot(c.getYRot() + (c.getRandom().nextFloat() - 0.5F) * 140);
            if (stay == 0 && posts.size() > 1) round++;
            return CoglingStatus.WATCHING;
        }
        switch (c.travel().to(p.pos())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> round++;
            case ARRIVED -> stay = STAY;
        }
        return CoglingStatus.WATCHING;
    }
}
