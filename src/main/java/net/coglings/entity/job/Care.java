package net.coglings.entity.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.AABB;

/**
 * The medic: looks after hurt players, pets and villagers in its area. Whoever is badly off gets a potion and whoever is hungry a meal, if its marked inventories hold any.
 * Otherwise it puts on a bandage, which is made of nothing but winding: slow healing, and a wait before the same patient gets the next one, whoever brings it.
 */
final class Care {
    private enum Cure { POTION, MEAL, BANDAGE }
    private record Case(LivingEntity who, Cure cure) {}

    private static final int LOOK_EVERY = 10, MISSED = 200, PATIENCE = 400, HANDS = 15, STALLED = 80, BEAT = 50, HUNGRY = 14, NONE_FOR = 200;
    private static final double REACH = 0.8, HURT = 0.8, BAD = 0.5;
    /** On the patient: until when it gets no other bandage. */
    private static final String BANDAGED = "create_coglings:bandaged";
    private static final Predicate<ItemStack> POTIONS = Care::heals, MEALS = Care::isMeal;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final int radius;
    private final Supply supply;
    private final Approach approach;
    private final Map<UUID, Long> missed = new HashMap<>();
    private final Map<Cure, Long> none = new HashMap<>();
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

    private static boolean heals(ItemStack s) {
        if (!s.is(Items.POTION)) return false;
        boolean any = false;
        for (MobEffectInstance e : s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) {
            if (!e.getEffect().value().isBeneficial()) return false;
            any |= e.is(MobEffects.HEAL) || e.is(MobEffects.REGENERATION);
        }
        return any;
    }

    /** Plain food. Whatever does more than fill a stomach is for its owner to eat. */
    private static boolean isMeal(ItemStack s) {
        FoodProperties f = s.get(DataComponents.FOOD);
        return f != null && f.nutrition() > 0 && f.effects().isEmpty() && !s.has(DataComponents.SUSPICIOUS_STEW_EFFECTS);
    }

    static boolean isPatient(LivingEntity e) {
        if (!e.isAlive() || e instanceof Cogling) return false;
        if (e instanceof Player p) return !p.isCreative() && !p.isSpectator();
        return e instanceof AbstractVillager || e instanceof OwnableEntity o && o.getOwnerUUID() != null || e instanceof AbstractHorse h && h.isTamed();
    }

    private static float health(LivingEntity e) { return e.getHealth() / e.getMaxHealth(); }

    private static MobEffectInstance bandage() { return new MobEffectInstance(MobEffects.REGENERATION, (int) Math.round(CoglingsConfig.BANDAGE.get() * 2 * BEAT), 0, false, false, true); }

    /** What it can do for someone, or null if they are well, or have to wait. */
    @Nullable
    private Cure cure(ServerLevel level, LivingEntity e) {
        boolean mends = e.hasEffect(MobEffects.REGENERATION);
        if (health(e) < BAD && !mends && !e.isInvertedHealAndHarm() && has(level, Cure.POTION, POTIONS)) return Cure.POTION;
        if (health(e) < HURT && !mends && CoglingsConfig.BANDAGE.get() > 0 && level.getGameTime() >= e.getPersistentData().getLong(BANDAGED) && e.canBeAffected(bandage())) return Cure.BANDAGE;
        return e instanceof Player p && p.getFoodData().getFoodLevel() < HUNGRY && has(level, Cure.MEAL, MEALS) ? Cure.MEAL : null;
    }

    private boolean has(ServerLevel level, Cure what, Predicate<ItemStack> is) {
        if (supply.held(is) > 0) return true;
        if (none.getOrDefault(what, 0L) > level.getGameTime()) return false;
        if (supply.with(is) != null) return true;
        none.put(what, level.getGameTime() + NONE_FOR);
        return false;
    }

    private void choose(ServerLevel level) {
        missed.values().removeIf(t -> t < level.getGameTime());
        Case best = null;
        double least = Double.MAX_VALUE;
        for (WorkPoint p : work) {
            if (!job.usable(p.pos())) continue;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(Ships.centre(level, p.pos()), 2 * radius + 1, 2 * radius + 1, 2 * radius + 1), Care::isPatient)) {
                double worse = health(e) * 40 + c.distanceTo(e);
                if (worse >= least || missed.containsKey(e.getUUID()) || !Claims.isFree(level, key(e), c.getUUID()) || !job.usable(Ships.blockAt(e))) continue;
                Cure x = cure(level, e);
                if (x == null) continue;
                least = worse;
                best = new Case(e, x);
            }
        }
        if (best != null && Claims.claim(level, key(best.who), c.getUUID())) now = best;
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
        if (now == null) return supply.giveBack(s -> true);
        if (++age > PATIENCE) {
            giveUp(level);
            return CoglingStatus.WORKING;
        }
        CoglingStatus s = now.cure == Cure.BANDAGE ? null : supply.fetch(now.cure == Cure.POTION ? POTIONS : MEALS, 1);
        if (s != null) {
            if (s == CoglingStatus.UNREACHABLE || s == CoglingStatus.STUCK) {
                none.put(now.cure, level.getGameTime() + NONE_FOR);
                interrupt();
                return CoglingStatus.WORKING;
            }
            return s;
        }
        switch (approach.to(now.who, REACH)) {
            case MOVING -> {
                hands = 0;
                double d = c.distanceTo(now.who);
                if (d < nearest - 0.3) {
                    nearest = d;
                    stalled = 0;
                } else if (++stalled > STALLED) giveUp(level); // somebody who can't be pushed is in the way: first the others, and from there it may be easier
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

    private void treat(ServerLevel level, Case now) {
        LivingEntity e = now.who;
        if (now.cure == Cure.BANDAGE) {
            e.addEffect(bandage(), c);
            e.getPersistentData().putLong(BANDAGED, level.getGameTime() + Math.round(CoglingsConfig.BANDAGE.get() * 2 * BEAT) + CoglingsConfig.BANDAGE_WAIT.get() * 20L);
            c.spend(Math.max(0, CoglingsConfig.BANDAGE_COST.get() - CoglingsConfig.ACTION_COST.get())); // the movement below takes its part
            level.playSound(null, e.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.NEUTRAL, 0.5F, 1.3F);
        } else {
            ItemStack one = ItemStack.EMPTY;
            Predicate<ItemStack> is = now.cure == Cure.POTION ? POTIONS : MEALS;
            for (int i = 0; i < c.load().getContainerSize() && one.isEmpty(); i++) if (!c.load().getItem(i).isEmpty() && is.test(c.load().getItem(i))) one = c.load().getItem(i).split(1);
            c.loadChanged();
            if (one.isEmpty()) return;
            if (now.cure == Cure.POTION) level.playSound(null, e.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.5F, 1);
            ItemStack left = one.finishUsingItem(level, e); // the bottle or the bowl
            if (now.cure == Cure.POTION && !(e instanceof Player)) left = new ItemStack(Items.GLASS_BOTTLE); // the game only empties those of players
            if (!left.isEmpty()) {
                ItemStack over = c.pickUp(left);
                if (!over.isEmpty()) c.spawnAtLocation(over);
            }
        }
        level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 3, 0.25, 0.1, 0.25, 0);
        c.act(Ships.blockAt(e));
        c.service().add(Job.MAINTAIN, 1);
        c.award("job/medic");
    }
}
