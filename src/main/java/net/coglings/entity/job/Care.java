package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Toss;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * The medic: looks after hurt players, pets and villagers in its area. Whoever is badly off gets a potion and whoever is hungry a meal, if its marked inventories hold any.
 * Otherwise it puts on a bandage, which is made of nothing but winding: slow healing, and a wait before the same patient gets the next one, whoever brings it.
 */
public final class Care {
    private enum Cure { POTION, ANTIDOTE, MEAL, BANDAGE, BREW }
    private record Case(LivingEntity who, Cure cure) {}

    private static final int LOOK_EVERY = 10, MISSED = 200, PATIENCE = 400, HANDS = 15, STALLED = 80, BEAT = 50, HUNGRY = 14, NONE_FOR = 200;
    private static final double REACH = 0.8, HURT = 0.8, BAD = 0.5;
    /** On the patient: until when it gets no other bandage. */
    private static final String BANDAGED = "create_coglings:bandaged";
    /** On the patient: until when a nurse warms it, and nobody else has to come. */
    static final String WARMED = "create_coglings:warmed";
    /** On the player: when smelling salts can bring them back again. */
    private static final String SALTS = "create_coglings:salts", BREWED = "create_coglings:brewed";
    private static final Predicate<ItemStack> POTIONS = Care::heals, MEALS = Care::isMeal, BREWS = Care::strengthens, MEDICINE = s -> heals(s) || isMeal(s), SHOTS = s -> heals(s) || strengthens(s), STINGS = s -> heals(s) && has(s, MobEffects.HEAL);
    /** What is in the bag when it sets out. */
    private static final int FLASKS = 2, FLASKS_DEEP = 3, MEALS_ALONG = 8, MEALS_DEEP = 12, SLUNG = 3;
    private static final int ALONG = 10, AROUND = 4, THROWS = 8, THROWS_FAR = 16, FLING = 10, FLING_REST = 40, FLING_COST = 60, FIGHT = 100, BREW_REST = 1200, DAY = 24000, SALTS_COST = 400, AFTERTASTE = 200;
    private static final double DASH = 1.4;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final int radius;
    private final Supply supply;
    private final Approach approach;
    private final Map<UUID, Long> missed = new HashMap<>();
    private final Map<Cure, Long> none = new HashMap<>();
    /** Whom it looks after on the road. Null at its own place, where its marks say that. */
    @Nullable private Player along;
    private boolean calm = true, halfLeft;
    private int rest;
    /** One of the undead that is about to get a flask it won't like. */
    @Nullable private Mob aim;
    @Nullable private Case now;
    private int age, hands, look, stalled;
    private double nearest = Double.MAX_VALUE;

    Care(Cogling c, WorkJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        work = card.points(PointMode.WORK);
        radius = card.radius();
        supply = new Supply(c, job, card.points(PointMode.TAKE));
        approach = new Approach(c);
    }

    void interrupt() {
        if (now != null) Claims.release(c.level(), key(now.who), c.getUUID());
        now = null;
        age = hands = stalled = 0;
        nearest = Double.MAX_VALUE;
        approach.stop();
        supply.forget();
    }

    private static BlockPos key(LivingEntity e) { return new BlockPos(e.getId(), -100001, 0); }

    private static boolean has(ItemStack s, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> what) {
        for (MobEffectInstance e : s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) if (e.is(what)) return true;
        return false;
    }

    private static boolean heals(ItemStack s) {
        if (!s.is(Items.POTION) && !s.is(Items.SPLASH_POTION)) return false;
        boolean any = false;
        for (MobEffectInstance e : s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) {
            if (!e.getEffect().value().isBeneficial()) return false;
            any |= e.is(MobEffects.HEAL) || e.is(MobEffects.REGENERATION);
        }
        return any;
    }

    /** A potion for a fight: strength, speed and the like, and nothing bad in it. */
    private static boolean strengthens(ItemStack s) {
        if (!s.is(Items.POTION) && !s.is(Items.SPLASH_POTION) || heals(s)) return false;
        boolean any = false;
        for (MobEffectInstance e : s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) {
            if (e.is(MobEffects.DAMAGE_BOOST) || e.is(MobEffects.MOVEMENT_SPEED) || e.is(MobEffects.FIRE_RESISTANCE) || e.is(MobEffects.DAMAGE_RESISTANCE)) any = true;
            else if (!e.is(MobEffects.MOVEMENT_SLOWDOWN)) return false; // the turtle master's is slow, and worth it
        }
        return any;
    }

    private static Predicate<ItemStack> takes(Cure c) { return c == Cure.POTION ? POTIONS : c == Cure.BREW ? BREWS : MEALS; }
    private static boolean isHandmade(Cure c) { return c == Cure.BANDAGE || c == Cure.ANTIDOTE; }

    /** Plain food. Whatever does more than fill a stomach is for its owner to eat. */
    private static boolean isMeal(ItemStack s) {
        FoodProperties f = s.get(DataComponents.FOOD);
        return f != null && f.nutrition() > 0 && f.effects().isEmpty() && !s.has(DataComponents.SUSPICIOUS_STEW_EFFECTS);
    }

    static boolean isPatient(LivingEntity e) { return e.isAlive() && isCaredFor(e); }

    private static boolean isCaredFor(LivingEntity e) {
        if (e instanceof Cogling) return false;
        if (e instanceof Player p) return !p.isCreative() && !p.isSpectator();
        return e instanceof AbstractVillager || e instanceof OwnableEntity o && o.getOwnerUUID() != null || e instanceof AbstractHorse h && h.isTamed();
    }

    private static float health(LivingEntity e) { return e.getHealth() / e.getMaxHealth(); }

    private static MobEffectInstance bandage() { return new MobEffectInstance(MobEffects.REGENERATION, (int) Math.round(CoglingsConfig.BANDAGE.get() * 2 * BEAT), 0, false, false, true); }

    /** What it can do for someone, or null if they are well, or have to wait. */
    @Nullable
    private Cure cure(ServerLevel level, LivingEntity e) {
        if (!calm && health(e) >= BAD) return null; // not in the middle of a fight
        boolean mends = e.hasEffect(MobEffects.REGENERATION) || e.getPersistentData().getLong(WARMED) > level.getGameTime();
        if (health(e) < BAD && !mends && !e.isInvertedHealAndHarm() && has(level, Cure.POTION, POTIONS)) return Cure.POTION;
        if (e instanceof Player p && c.knows(Talent.BATTLE_BREW) && fights(p) && e.getPersistentData().getLong(BREWED) <= level.getGameTime() && has(level, Cure.BREW, BREWS)) return Cure.BREW; // quickly, before it's over
        if (health(e) < HURT && !mends && CoglingsConfig.BANDAGE.get() > 0 && level.getGameTime() >= e.getPersistentData().getLong(BANDAGED) && e.canBeAffected(bandage())) return Cure.BANDAGE;
        if (c.knows(Talent.ANTIDOTE) && e.getActiveEffects().stream().anyMatch(Care::isBad)) return Cure.ANTIDOTE;
        if (e instanceof Player p && p.getFoodData().getFoodLevel() < HUNGRY && has(level, Cure.MEAL, MEALS)) return Cure.MEAL;
        return null;
    }

    /** What milk would take away, too. */
    private static boolean isBad(MobEffectInstance i) { return i.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && i.getCures().contains(EffectCures.MILK); }

    private static boolean fights(Player p) {
        return p.getLastHurtMob() instanceof Enemy && p.tickCount - p.getLastHurtMobTimestamp() < FIGHT || p.getLastHurtByMob() instanceof Enemy && p.tickCount - p.getLastHurtByMobTimestamp() < FIGHT;
    }

    private boolean has(ServerLevel level, Cure what, Predicate<ItemStack> is) {
        return supply.held(is) > 0 || along == null && stored(level, what, is);
    }

    private boolean stored(ServerLevel level, Cure what, Predicate<ItemStack> is) {
        if (none.getOrDefault(what, 0L) > level.getGameTime()) return false;
        if (supply.any(is)) return true;
        none.put(what, level.getGameTime() + NONE_FOR);
        return false;
    }

    /** While it fills its spare time with something else: somebody needs it. */
    boolean calls(ServerLevel level) { return worst(level) != null; }

    private void choose(ServerLevel level) {
        Case best = worst(level);
        if (best != null && Claims.claim(level, key(best.who), c.getUUID())) now = best;
    }

    @Nullable
    private Case worst(ServerLevel level) {
        missed.values().removeIf(t -> t < level.getGameTime());
        Case best = null;
        double least = Double.MAX_VALUE;
        for (LivingEntity e : around(level)) {
            double worse = health(e) * 40 + c.distanceTo(e);
            if (worse >= least || missed.containsKey(e.getUUID()) || !Claims.isFree(level, key(e), c.getUUID())) continue;
            Cure x = cure(level, e);
            if (x == null) continue;
            least = worse;
            best = new Case(e, x);
        }
        return best;
    }

    private List<LivingEntity> around(ServerLevel level) {
        if (along != null) return level.getEntitiesOfClass(LivingEntity.class, along.getBoundingBox().inflate(ALONG), Care::isPatient);
        List<LivingEntity> l = new ArrayList<>();
        for (WorkPoint p : work) if (job.usable(p.pos()))
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(Ships.centre(level, p.pos()), 2 * radius + 1, 2 * radius + 1, 2 * radius + 1), Care::isPatient)) if (job.usable(Ships.blockAt(e))) l.add(e);
        if (job instanceof MaintainJob m && m.errand() != null && job.usable(m.errand())) for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(Ships.centre(level, m.errand()), 24, 14, 24), Care::isPatient)) if (!l.contains(e)) l.add(e);
        return l;
    }

    /** Somebody in there who could do with a medic. */
    @Nullable
    static BlockPos hurt(ServerLevel level, AABB in) {
        return level.getEntitiesOfClass(LivingEntity.class, in, e -> isPatient(e) && health(e) < HURT && !e.hasEffect(MobEffects.REGENERATION) && level.getGameTime() >= e.getPersistentData().getLong(BANDAGED)).stream().findFirst().map(Ships::blockAt).orElse(null);
    }

    /** With a bag it looks after its player and those around them on the road as well. During a fight only whoever is badly hurt. Null when nobody needs it. */
    @Nullable
    CoglingStatus along(Player p, boolean calm) {
        along = p;
        this.calm = calm;
        try {
            return tick((ServerLevel) c.level());
        } finally {
            along = null;
            this.calm = true;
        }
    }

    private void giveUp(ServerLevel level) {
        missed.put(now.who.getUUID(), level.getGameTime() + MISSED);
        interrupt();
    }

    /** Null with nothing to do. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (now != null && !(isPatient(now.who) && now.who.level() == level && Claims.claim(level, key(now.who), c.getUUID()))) interrupt();
        if (now != null && hands == 0 && c.tickCount % LOOK_EVERY == 0) { // it may have got better, or worse, on the way
            Cure x = cure(level, now.who);
            if (x == null) interrupt();
            else if (x != now.cure) now = new Case(now.who, x);
        }
        if (now == null && look-- <= 0) {
            look = LOOK_EVERY;
            choose(level);
        }
        if (rest > 0) rest--;
        if (now == null) return along != null ? null : c.is(Specialty.DOCTORS_BAG) ? c.knows(Talent.DEEP_POCKETS) ? pack(MEDICINE, FLASKS_DEEP, MEALS_DEEP) : pack(MEDICINE, FLASKS, MEALS_ALONG) : c.is(Specialty.FLASK_SLING) ? pelts(level) ? CoglingStatus.FIGHTING : pack(SHOTS, SLUNG, 0) : supply.giveBack(s -> true);
        if (++age > PATIENCE) {
            giveUp(level);
            return CoglingStatus.WORKING;
        }
        boolean slings = c.is(Specialty.FLASK_SLING) && (now.cure == Cure.POTION || now.cure == Cure.BREW);
        CoglingStatus s = isHandmade(now.cure) ? null : supply.fetch(takes(now.cure), c.is(Specialty.DOCTORS_BAG) ? MEDICINE : slings ? SHOTS : takes(now.cure), 1, slings && now.cure == Cure.POTION ? SLUNG : 1);
        if (s != null) {
            if (s == CoglingStatus.UNREACHABLE || s == CoglingStatus.STUCK) {
                none.put(now.cure, level.getGameTime() + NONE_FOR);
                interrupt();
                return CoglingStatus.WORKING;
            }
            return s;
        }
        if (slings && mayThrow(level, now.who, now.cure == Cure.BREW)) {
            approach.stop();
            c.travel().stop();
            c.lookAt(now.who, 90, 60);
            stalled = 0;
            if (rest > 0 || ++hands < FLING) return CoglingStatus.WORKING;
            fling(level, now);
            interrupt();
            return CoglingStatus.WORKING;
        }
        switch (approach.to(now.who, REACH)) {
            case MOVING -> {
                hands = 0;
                double d = c.distanceTo(now.who);
                if (d < nearest - 0.3) {
                    nearest = d;
                    stalled = 0;
                } else if (++stalled > STALLED) giveUp(level); // somebody who can't be pushed is in the way: first the others, and from there it may be easier
                if (now != null && c.knows(Talent.ON_THE_DOUBLE) && health(now.who) < BAD) dash(level);
                return CoglingStatus.WALKING;
            }
            case FAILED -> { giveUp(level); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        c.lookAt(now.who, 90, 60);
        if (++hands < HANDS) return CoglingStatus.WORKING;
        treat(level, now);
        interrupt();
        look = LOOK_EVERY;
        return CoglingStatus.WORKING;
    }

    /** With nobody hurt it packs its bag or its sling, so that it has things at hand when it matters. */
    @Nullable
    private CoglingStatus pack(Predicate<ItemStack> keep, int flasks, int meals) {
        ServerLevel level = (ServerLevel) c.level();
        CoglingStatus s = supply.giveBack(x -> !keep.test(x));
        if (s != null) return s;
        if (supply.held(POTIONS) < flasks && stored(level, Cure.POTION, POTIONS)) s = supply.fetch(POTIONS, keep, flasks, flasks);
        else if (supply.held(MEALS) < meals / 2 && stored(level, Cure.MEAL, MEALS)) s = supply.fetch(MEALS, keep, meals / 2, meals);
        else if (c.knows(Talent.BATTLE_BREW) && supply.held(BREWS) == 0 && stored(level, Cure.BREW, BREWS)) return supply.fetch(BREWS, keep, 1, 1);
        if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
            none.put(supply.held(POTIONS) < flasks && none.getOrDefault(Cure.POTION, 0L) <= level.getGameTime() ? Cure.POTION : Cure.MEAL, level.getGameTime() + NONE_FOR);
            return null;
        }
        return s;
    }

    private void bandage(ServerLevel level, LivingEntity e) {
        e.addEffect(bandage(), c);
        e.getPersistentData().putLong(BANDAGED, level.getGameTime() + Math.round(CoglingsConfig.BANDAGE.get() * 2 * BEAT) + CoglingsConfig.BANDAGE_WAIT.get() * 20L);
    }

    // ------------------------------------------------------------------------------------------------ flasks

    /** Near enough, in sight, and nobody beside them whom a healing potion would do good as well. What makes stronger goes only to the one it is for. */
    private boolean mayThrow(ServerLevel level, LivingEntity e, boolean brew) {
        return reaches(e) && (brew || level.getEntities(EntityTypeTest.forClass(Mob.class), e.getBoundingBox().inflate(4, 2, 4), m -> GuardJob.isFoe(c, m) && !m.isInvertedHealAndHarm()).isEmpty());
    }

    private void fling(ServerLevel level, Case now) {
        ItemStack held = ItemStack.EMPTY;
        for (ItemStack s : c.load().getItems()) if (held.isEmpty() && !s.isEmpty() && takes(now.cure).test(s)) held = s;
        if (held.isEmpty()) return;
        ItemStack flask = new ItemStack(Items.SPLASH_POTION);
        flask.set(DataComponents.POTION_CONTENTS, held.get(DataComponents.POTION_CONTENTS));
        if (c.knows(Talent.HALF_FLASKS) && !halfLeft) halfLeft = true;
        else {
            halfLeft = false;
            supply.use(takes(now.cure), 1);
        }
        if (now.cure == Cure.BREW) hand(level, now.who, flask);
        else lob(level, now.who, flask);
        level.playSound(null, c.blockPosition(), SoundEvents.WITCH_THROW, SoundSource.NEUTRAL, 0.6F, 1.3F);
        rest = FLING_REST;
        c.spend(FLING_COST);
        done(level, now.who);
    }

    /** In an arc that ends at their feet: thrown things lose a hundredth of their speed each tick, and fall a twentieth of a block faster. */
    private void lob(ServerLevel level, LivingEntity to, ItemStack flask) {
        ThrownPotion p = new ThrownPotion(level, c);
        p.setItem(flask);
        Vec3 way = to.position().add(0, 0.4, 0).subtract(p.position());
        double t = Math.clamp(way.horizontalDistance() / 0.6, 8, 28), s = (1 - Math.pow(0.99, t)) * 100;
        p.setDeltaMovement(way.x / s, (way.y + 5 * (t - s)) / s, way.z / s);
        level.addFreshEntity(p);
    }

    /** With nobody to look after it spends its flasks on the undead, who get hurt by what heals others. One it keeps. */
    private boolean pelts(ServerLevel level) {
        if (!c.knows(Talent.BITTER_PILL)) return false;
        if (aim != null && (!aim.isAlive() || !reaches(aim))) aim = null;
        if (aim == null && look == LOOK_EVERY) for (Mob m : level.getEntities(EntityTypeTest.forClass(Mob.class), c.getBoundingBox().inflate(reach(), 6, reach()), m -> m.isInvertedHealAndHarm() && GuardJob.isFoe(c, m) && reaches(m))) if (aim == null || c.distanceToSqr(m) < c.distanceToSqr(aim)) aim = m;
        if (aim == null || supply.held(STINGS) < 2 && !(c.knows(Talent.HALF_FLASKS) && !halfLeft && supply.held(STINGS) > 0)) return false;
        c.travel().stop();
        c.lookAt(aim, 90, 60);
        if (rest > 0 || ++hands < FLING) return true;
        hands = 0;
        fling(level, new Case(aim, Cure.POTION));
        aim = null;
        return true;
    }

    private double reach() { return c.knows(Talent.STRONG_ARM) ? THROWS_FAR : THROWS; }
    private boolean reaches(LivingEntity e) { return c.distanceToSqr(e) <= reach() * reach() && c.hasLineOfSight(e); }

    private void dash(ServerLevel level) {
        c.getNavigation().setSpeedModifier(DASH);
        if (c.tickCount % 3 == 0) level.sendParticles(ParticleTypes.CLOUD, c.getX(), c.getY() + 0.1, c.getZ(), 1, 0.1, 0, 0.1, 0.01);
    }

    /** They catch it and drink it up, in the middle of a fight: in a cloud it would do the foes around them good as well. */
    private void hand(ServerLevel level, LivingEntity to, ItemStack flask) {
        Toss.show(c, to.blockPosition(), flask, false);
        for (MobEffectInstance i : flask.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) to.addEffect(new MobEffectInstance(i), c);
        to.getPersistentData().putLong(BREWED, level.getGameTime() + BREW_REST);
        level.playSound(null, to.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.5F, 1.1F);
    }

    /** What a master with a bag can do once a day: whoever would die beside it comes round again. Not for what a player did to them, and not out of the void. */
    public static void saves(LivingDeathEvent e) {
        LivingEntity v = e.getEntity();
        if (!(v.level() instanceof ServerLevel level) || !isCaredFor(v) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || e.getSource().getEntity() instanceof Player) return;
        long now = level.getGameTime();
        if (v.getPersistentData().getLong(SALTS) > now) return;
        for (Cogling c : level.getEntitiesOfClass(Cogling.class, v.getBoundingBox().inflate(8), c -> c.knows(Talent.SMELLING_SALTS) && c.isAwake())) {
            e.setCanceled(true);
            v.getPersistentData().putLong(SALTS, now + DAY);
            v.setHealth(Math.min(v.getMaxHealth(), 4));
            for (MobEffectInstance i : List.copyOf(v.getActiveEffects())) if (isBad(i)) v.removeEffect(i.getEffect());
            v.clearFire();
            v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1), c);
            v.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0), c);
            v.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1), c);
            level.playSound(null, v.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1, 1.4F);
            level.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + v.getBbHeight() + 0.2, v.getZ(), 10, 0.5, 0.4, 0.5, 0);
            if (v instanceof Player p) p.displayClientMessage(Component.translatable("create_coglings.cogling.brought_round", c.getDisplayName()).withStyle(ChatFormatting.GREEN), false);
            c.spend(SALTS_COST);
            c.lookAt(v, 90, 60);
            c.service().add(Job.MAINTAIN, 1);
            return;
        }
    }

    // ------------------------------------------------------------------------------------------------ by hand

    private void treat(ServerLevel level, Case now) {
        LivingEntity e = now.who;
        if (now.cure == Cure.BANDAGE) {
            bandage(level, e);
            int n = 1;
            if (c.knows(Talent.GAUZE)) for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(AROUND, 2, AROUND), o -> o != e && isPatient(o))) if (cure(level, o) == Cure.BANDAGE) {
                bandage(level, o);
                n++;
                level.sendParticles(ParticleTypes.HEART, o.getX(), o.getY() + o.getBbHeight() + 0.2, o.getZ(), 3, 0.25, 0.1, 0.25, 0);
            }
            c.spend(Math.max(0, n * CoglingsConfig.BANDAGE_COST.get() - CoglingsConfig.ACTION_COST.get())); // the movement below takes its part
            level.playSound(null, e.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.NEUTRAL, 0.5F, 1.3F);
        } else if (now.cure == Cure.ANTIDOTE) {
            for (MobEffectInstance i : List.copyOf(e.getActiveEffects())) if (isBad(i)) e.removeEffect(i.getEffect());
            c.spend(Math.max(0, CoglingsConfig.BANDAGE_COST.get() - CoglingsConfig.ACTION_COST.get()));
            level.playSound(null, e.blockPosition(), SoundEvents.HONEY_DRINK, SoundSource.NEUTRAL, 0.5F, 1.2F);
        } else {
            ItemStack one = ItemStack.EMPTY;
            boolean drunk = now.cure == Cure.POTION || now.cure == Cure.BREW;
            for (int i = 0; i < c.load().getContainerSize() && one.isEmpty(); i++) if (!c.load().getItem(i).isEmpty() && takes(now.cure).test(c.load().getItem(i))) one = c.load().getItem(i).split(1);
            c.loadChanged();
            if (one.isEmpty()) return;
            if (drunk) {
                level.playSound(null, e.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.5F, 1);
                if (one.is(Items.SPLASH_POTION)) one = one.transmuteCopy(Items.POTION);
            }
            if (now.cure == Cure.BREW) e.getPersistentData().putLong(BREWED, level.getGameTime() + BREW_REST);
            ItemStack left = one.finishUsingItem(level, e); // the bottle or the bowl
            if (drunk && !(e instanceof Player)) left = new ItemStack(Items.GLASS_BOTTLE); // the game only empties those of players
            if (!left.isEmpty()) {
                ItemStack over = c.pickUp(left);
                if (!over.isEmpty()) c.spawnAtLocation(over);
            }
        }
        level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 3, 0.25, 0.1, 0.25, 0);
        done(level, e);
    }

    private void done(ServerLevel level, LivingEntity e) {
        c.act(Ships.blockAt(e));
        if (!isPatient(e)) { // one of the undead
            c.mastery().learn(Job.MAINTAIN);
            return;
        }
        if (c.knows(Talent.SWEET_AFTERTASTE) && e instanceof Cogling o) o.pace().spring(AFTERTASTE);
        else if (c.knows(Talent.SWEET_AFTERTASTE)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, AFTERTASTE, 0), c);
        c.service().add(Job.MAINTAIN, 1);
        c.award("job/medic");
    }
}
