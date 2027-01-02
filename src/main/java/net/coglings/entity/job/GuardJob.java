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
import net.coglings.Specialty;
import net.coglings.Talent;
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
    private static final int LOOK_EVERY = 20, IGNORE = 300, STAY = 160, UP = 6;
    private static final double REACH = 0.9, CHASE = 8;

    private final Supply supply;
    private final Approach approach;
    private final Moves moves;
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
        moves = new Moves(c);
        look = c.getId() % LOOK_EVERY;
    }

    @Override
    public void interrupt() {
        super.interrupt();
        letGo();
        moves.stop();
        supply.forget();
        mending = 0;
    }

    /** Monsters about, or it needs mending itself. */
    @Override
    public boolean calls() {
        if (!allowed() || !c.has(Upgrade.PLATING)) return false;
        if (foe != null && isHelping(foe) && isFoe(foe)) return true; // somebody has whistled
        if (look-- > 0) return false; // asked every five ticks
        look = LOOK_EVERY / 5;
        watch();
        boolean yes = foe != null;
        foe = null;
        return yes;
    }

    // ------------------------------------------------------------------------------------------------ as a bodyguard

    private static final int BODYGUARDS = 2;
    private static final double AROUND = 10, LEASH = 14;

    /** In a party its marks don't count: it looks out for its player and the others that come along, and for nobody else. True while there is someone to fight. Asked every tick. */
    public boolean watchOver(Player p, List<Cogling> party) {
        if (!c.has(Upgrade.PLATING) || !CoglingsConfig.allows(net.coglings.card.Job.GUARD) || c.isPassenger()) return false;
        if (moves.isSpinning()) return true;
        if (swing > 0) swing--;
        if (c.tickCount % LOOK_EVERY == 0) {
            moves.challenge();
            moves.look(p.getBoundingBox().inflate(AROUND, UP, AROUND));
        }
        if (foe != null && (foe.distanceToSqr(p) > LEASH * LEASH || c.distanceToSqr(p) > LEASH * LEASH)) letGo(); // never far from its player
        if (foe == null && look-- <= 0) {
            look = LOOK_EVERY / 2;
            if (c.distanceToSqr(p) < AROUND * AROUND && party.stream().filter(o -> o != c && o.workJob() instanceof GuardJob g && g.foe != null).count() < BODYGUARDS) foe = attacker(p, party);
        }
        return foe != null;
    }

    public CoglingStatus defend() { return isSpinning() ? spin() : fight(); }

    public Moves moves() { return moves; }

    public boolean isSpinning() { return moves.isSpinning(); }

    private CoglingStatus spin() {
        int dizzy = moves.spin();
        if (dizzy > 0) {
            swing = dizzy;
            look = 0; // who is left?
        }
        return CoglingStatus.FIGHTING;
    }

    @Nullable
    private LivingEntity attacker(Player p, List<Cogling> party) {
        long now = c.level().getGameTime();
        ignored.values().removeIf(t -> t < now);
        LivingEntity best = null;
        boolean struck = p.tickCount - p.getLastHurtMobTimestamp() < 100;
        for (Mob m : c.level().getEntities(EntityTypeTest.forClass(Mob.class), p.getBoundingBox().inflate(AROUND, UP, AROUND), m -> isFoe(m) && !ignored.containsKey(m.getId()))) {
            boolean after = m.getTarget() == p && !p.isCreative() || m.getTarget() instanceof Cogling o && party.contains(o) || struck && p.getLastHurtMob() == m;
            if (after && (best == null || c.distanceToSqr(m) < c.distanceToSqr(best)) && java.util.Objects.equals(Ships.under(m), Ships.under(c))) best = m;
        }
        return best;
    }

    private void letGo() {
        foe = null;
        helping = 0;
        c.setTarget(null);
        approach.stop();
    }

    /** From each mark twice as far as other jobs look, and with a lens half as far again. */
    private double radius() { return 2 * card.radius() * CoglingsConfig.sight(c.has(Upgrade.LENS)) + 0.5; }

    @Override
    public CoglingStatus tick() {
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        if (!c.has(Upgrade.PLATING)) {
            c.setAt(Upgrade.PLATING.needed());
            return CoglingStatus.UNFIT;
        }
        if (isSpinning()) return spin();
        if (swing > 0) swing--;
        if (look-- <= 0) {
            look = LOOK_EVERY;
            if (allowed()) {
                watch();
                moves.challenge();
                if (foe == null && c.knows(Talent.RESCUE)) rescue();
            } else letGo();
        }
        if (foe != null) return fight();
        if (isGunner() && supply.held(this::isAmmo) == 0 && (!noAmmo || c.tickCount % 200 == 0)) { // potatoes, before the next one comes
            CoglingStatus s = supply.fetch(this::isAmmo, this::isAmmo, 1, ROUNDS);
            noAmmo = s == CoglingStatus.STUCK;
            if (s != null && !noAmmo) return s;
        }
        if (c.getHealth() < c.getMaxHealth() * (mending > 0 ? 0.95 : 0.7) && mend() instanceof CoglingStatus s) return s;
        mending = 0;
        return patrol();
    }

    // ------------------------------------------------------------------------------------------------ who

    private void watch() {
        long now = c.level().getGameTime();
        ignored.values().removeIf(t -> t < now);
        if (foe != null && (!isFoe(foe) || !covers(foe, CHASE) && !isHelping(foe) && !inSights(foe))) letGo();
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
            moves.look(area);
        }
        if (isSharp()) for (Mob m : c.level().getEntities(EntityTypeTest.forClass(Mob.class), c.getBoundingBox().inflate(range(), 16, range()), m -> m != c && isFoe(m) && inSights(m))) { // from its post it sees far more than its own marks
            double d = rank(m);
            if (d >= best || ignored.containsKey(m.getId())) continue;
            best = d;
            foe = m;
        }
    }

    private static final double CALLS = 24;

    /** Somebody of its crew is being hurt not far away: that is reason enough to leave its post for a while. */
    private void rescue() {
        for (Mob m : c.level().getEntities(EntityTypeTest.forClass(Mob.class), c.getBoundingBox().inflate(CALLS, 10, CALLS), this::isFoe))
            if (threatens(m) && m.getTarget() instanceof LivingEntity t && t.getLastHurtByMob() == m && !ignored.containsKey(m.getId())) {
                help(m);
                return;
            }
    }

    /** The nearest first, sooner if it is after someone. In a crowd, though, whoever is within reach and weakest: running after one that was knocked back costs more blows than it saves. */
    private double rank(LivingEntity e) {
        double d = c.distanceToSqr(e);
        if (c.is(Specialty.RAM_PLATE) && Moves.isArcher(e)) return 0.1 * d;
        if (isGunner() && c.is(Specialty.GLUE_POT) && !Plight.canStick(e)) d = 4 * d + 50; // somebody else first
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

    static boolean threatens(Cogling c, Mob m) {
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
        if (isGunner() && supply.held(this::isAmmo) > 0 && shoot(e) instanceof CoglingStatus s) return s;
        if (moves.slips(e)) return CoglingStatus.FIGHTING;
        Travel.Result way = approach.to(e, REACH);
        if (way == Travel.Result.FAILED) {
            ignored.put(e.getId(), c.level().getGameTime() + IGNORE);
            letGo();
            return CoglingStatus.UNREACHABLE;
        }
        if (way == Travel.Result.MOVING) {
            moves.hurry(e);
            if (swing <= 0) look = Math.min(look, 5); // someone else may be nearer by now
            return CoglingStatus.FIGHTING;
        }
        Vec3 to = e.position().subtract(c.position());
        c.faceYaw((float) (Math.atan2(to.z, to.x) * 180 / Math.PI) - 90F);
        c.getLookControl().setLookAt(e, 60, 60);
        if (moves.crash(e)) swing = moves.pause(); // at the end of a run it doesn't wait
        else {
            if (swing > 0) return CoglingStatus.FIGHTING;
            if (moves.whirl()) return CoglingStatus.FIGHTING;
            swing = moves.pause();
            if (!moves.slam()) c.strike(e, moves.payBack());
        }
        c.spend(CoglingsConfig.BLOW_COST.get());
        if (!e.isAlive()) {
            letGo();
            look = 0;
        }
        return CoglingStatus.FIGHTING;
    }

    // ------------------------------------------------------------------------------------------------ with a Potato Cannon

    private static final double RANGE = 10, RANGE_WIDE = 7, RANGE_LONG = 24, RANGE_SCOPE = 32, AIMED = 1.3;
    private static final int ROUNDS = 16, SLOWER = 3, FEWEST = 30, CAREFUL = 60, WIDE = 45, PASSES = 40, CROWD = 3;
    private boolean noAmmo;
    /** With Spud Saver every other shot is free, and this one is. */
    private boolean free;

    private boolean isGunner() { return CoglingsConfig.POTATO.get() && AllItems.POTATO_CANNON.isIn(c.tool()); }
    /** It stays at its post and picks them off from there. */
    private boolean isSharp() { return c.is(Specialty.LONG_BARREL) && isGunner(); }
    private double range() { return (c.is(Specialty.LONG_BARREL) ? c.knows(Talent.LONG_SCOPE) ? RANGE_SCOPE : RANGE_LONG : c.is(Specialty.WIDE_BARREL) ? RANGE_WIDE : RANGE) * (c.has(Upgrade.LENS) ? AIMED : 1); }
    private boolean inSights(LivingEntity e) { return isSharp() && c.distanceToSqr(e) < range() * range() && c.hasLineOfSight(e); }

    /** Whatever Create's cannon takes, which data packs can add to. */
    private boolean isAmmo(ItemStack s) {
        return !s.isEmpty() && com.simibubi.create.api.equipment.potatoCannon.PotatoCannonProjectileType.getTypeForItem(c.level().registryAccess(), s.getItem()).isPresent();
    }

    /** A shot from where it stands, if the way is clear of everyone else. Null when it has to go closer and use the cannon as a club. */
    @Nullable
    private CoglingStatus shoot(LivingEntity e) {
        boolean sharp = isSharp(), wide = c.is(Specialty.WIDE_BARREL);
        Vec3 from = c.getEyePosition(), at = e.getBoundingBox().getCenter();
        if (from.distanceToSqr(at) > range() * range() || !c.hasLineOfSight(e)) {
            if (sharp) return pass(e);
            Travel.Result way = approach.to(e, range() - (wide ? 2 : 3));
            if (way == Travel.Result.FAILED) return null;
            if (way == Travel.Result.MOVING) return CoglingStatus.FIGHTING;
        }
        boolean blasts = wide && c.knows(Talent.BLAST_BACK);
        if (from.distanceToSqr(at) < (sharp ? 5 * 5 : wide ? 0 : 2 * 2)) return null; // too close for that, but a wide barrel is made for it
        if (!isClear(from, e)) return sharp ? pass(e) : null;
        c.travel().stop();
        c.faceTo(at);
        c.getLookControl().setLookAt(e, 60, 60);
        if (swing > 0) return CoglingStatus.FIGHTING;
        List<LivingEntity> all = wide ? group(from, e) : List.of(e);
        int n = 0, pause = 0;
        for (LivingEntity one : all) {
            int reload = fire(from, one, sharp);
            if (reload == 0) break;
            pause = Math.max(pause, reload);
            n++;
        }
        if (n == 0) return null;
        if (blasts) for (LivingEntity one : all) if (one.distanceToSqr(c) < 3 * 3) {
            one.knockback(1.2, c.getX() - one.getX(), c.getZ() - one.getZ());
            Plight.stun(one);
        }
        if (wide && c.level() instanceof net.minecraft.server.level.ServerLevel s) s.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, from.x, from.y - 0.1, from.z, 6, 0.1, 0.1, 0.1, 0.05);
        c.tool().hurtAndBreak(1, c, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        c.swing(e.blockPosition().above());
        c.spend(CoglingsConfig.BLOW_COST.get() * (sharp || c.is(Specialty.GLUE_POT) ? 2 : n));
        c.mastery().learn(net.coglings.card.Job.GUARD);
        swing = Math.max(sharp ? CAREFUL : wide ? WIDE : FEWEST, SLOWER * pause);
        if (n >= CROWD && c.knows(Talent.QUICK_HANDS)) swing /= 2;
        return CoglingStatus.FIGHTING;
    }

    /** Somebody else first: it doesn't leave its post for this one. */
    private CoglingStatus pass(LivingEntity e) {
        ignored.put(e.getId(), c.level().getGameTime() + PASSES);
        letGo();
        look = 0;
        return CoglingStatus.FIGHTING;
    }

    private boolean isClear(Vec3 from, LivingEntity e) {
        Vec3 at = e.getBoundingBox().getCenter();
        var first = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(c.level(), c, from, at, new AABB(from, at).inflate(1), x -> x instanceof LivingEntity && x.isAlive() && !x.isSpectator() && x != e && !(c.is(Specialty.WIDE_BARREL) && x instanceof LivingEntity l && isFoe(l)), 0.4F);
        return first == null; // or someone stands in the line of fire
    }

    /** The first one and those near the same line: a potato for each. */
    private List<LivingEntity> group(Vec3 from, LivingEntity first) {
        int most = c.knows(Talent.FULL_LOAD) ? 6 : 4;
        Vec3 ahead = first.getBoundingBox().getCenter().subtract(from).normalize();
        List<LivingEntity> all = new java.util.ArrayList<>(List.of(first));
        c.level().getEntities(EntityTypeTest.forClass(Mob.class), c.getBoundingBox().inflate(range(), 3, range()), m -> m != first && isFoe(m)).stream()
            .filter(m -> m.getBoundingBox().getCenter().subtract(from) instanceof Vec3 v && v.length() < range() && v.normalize().dot(ahead) > 0.5 && c.hasLineOfSight(m) && isClear(from, m))
            .sorted(java.util.Comparator.comparingDouble(c::distanceToSqr)).limit(most - 1).forEach(all::add);
        return all;
    }

    /** One potato on its way. Returns how long the cannon takes to load again, or 0 without any. */
    private int fire(Vec3 from, LivingEntity e, boolean sharp) {
        ItemStack round = ItemStack.EMPTY;
        for (ItemStack s : c.load().getItems()) if (isAmmo(s)) { round = s.copyWithCount(1); break; }
        if (round.isEmpty()) return 0;
        var type = com.simibubi.create.api.equipment.potatoCannon.PotatoCannonProjectileType.getTypeForItem(c.level().registryAccess(), round.getItem()).get().value();
        var shot = com.simibubi.create.AllEntityTypes.POTATO_PROJECTILE.create(c.level());
        if (shot == null) return 0;
        Vec3 to = e.getBoundingBox().getCenter().subtract(from);
        double speed = (sharp ? 4 : 2) * type.velocityMultiplier();
        if (sharp) { // it will have moved on by then, and the potato will have dropped
            double t = to.length() / speed;
            to = to.add(e.getX() - e.xo, 0, e.getZ() - e.zo).add(new Vec3(e.getX() - e.xo, 0, e.getZ() - e.zo).scale(t)).add(0, 0.025 * type.gravityMultiplier() * t * t, 0);
        } else to = to.add(0, 0.02 * to.length(), 0); // a little over it: potatoes fall
        Vec3 aim = to.normalize();
        shot.setItem(round);
        shot.setEnchantmentEffectsFromCannon(c.tool());
        shot.setPos(from.x + 0.5 * aim.x, from.y - 0.1, from.z + 0.5 * aim.z);
        shot.setDeltaMovement(aim.scale(speed));
        shot.setOwner(c);
        int bits = 0;
        if (sharp) bits = Blows.SHARP | bit(Talent.SKEWER, Blows.SKEWER) | bit(Talent.OPENING_SHOT, Blows.OPENING) | bit(Talent.CLEAR_SHOT, Blows.CLEAR);
        else if (c.is(Specialty.GLUE_POT)) bits = Blows.GLUE | bit(Talent.SPLASH, Blows.SPLASH) | bit(Talent.THICK_GLUE, Blows.THICK) | bit(Talent.EASY_TARGET, Blows.EASY) | bit(Talent.GUMMED_UP, Blows.GUMS) | bit(Talent.GROUNDED, Blows.GROUNDS);
        else if (c.is(Specialty.WIDE_BARREL)) bits = bit(Talent.POINT_BLANK, Blows.CLOSE);
        Blows.mark(shot, bits);
        c.level().addFreshEntity(shot);
        com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity.playLaunchSound(c.level(), from, type.soundPitch() * (sharp ? 0.7F : 1));
        free = !free && c.knows(Talent.SPUD_SAVER);
        ItemStack same = round;
        if (!free) supply.use(s -> ItemStack.isSameItemSameComponents(s, same), 1);
        return type.reloadTicks();
    }

    private int bit(Talent t, int bit) { return c.knows(t) ? bit : 0; }

    /** Null when it is whole again, or there is nothing to mend it with. */
    @Nullable
    private CoglingStatus mend() {
        boolean alone = c.knows(Talent.TINKERER);
        if (noAlloy && !alone && c.tickCount % 200 != 0) return null;
        Predicate<ItemStack> alloy = i -> i.is(AllItems.ANDESITE_ALLOY.get());
        if (!alone) {
            CoglingStatus s = supply.fetch(alloy, alloy, 1, 4);
            noAlloy = s == CoglingStatus.STUCK;
            if (s != null) return noAlloy ? null : s;
        }
        mending++;
        c.travel().stop();
        if (mending % 10 == 5) c.swing(c.blockPosition());
        if (mending < 30) return CoglingStatus.WORKING;
        mending = 1;
        if (alone) c.spend(CoglingsConfig.BLOW_COST.get());
        else supply.use(alloy, 1);
        c.patch((alone ? 0.5F : 1) * CoglingsConfig.REPAIR.get().floatValue());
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
            case MOVING -> {
                c.belt().light();
                return CoglingStatus.WALKING;
            }
            case FAILED -> round++;
            case ARRIVED -> stay = STAY;
        }
        return CoglingStatus.WATCHING;
    }
}
