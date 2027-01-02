package net.coglings.entity;

import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/** A Camp Stove on the back of someone who comes along: whenever its player rests, it cooks the raw food in its arms, piece by piece. Its spring heats the stove, so there is no fuel, and it is no cheaper than walking. */
public final class Stove {
    private static final int TIME = 200, WARM = 4, NEAR = 8, HUNGRY = 14, CHEWS = 600;
    /** Until when somebody is busy with the piece they got. */
    private static final java.util.Map<java.util.UUID, Long> CHEWING = new java.util.HashMap<>();
    private final Cogling c;
    private int timer;
    /** Found nothing raw the last time it looked. */
    private boolean cold;

    Stove(Cogling c) { this.c = c; }

    boolean isLit() { return timer > 0; }
    void forget() { timer = 0; }

    /** Every tick while it is with its player. @param rests whether they have stayed around here for a while */
    void tick(Player p, boolean rests) {
        if (!c.is(Specialty.CAMP_STOVE) || !rests && !c.knows(Talent.SIMMERING)) {
            timer = 0;
            return;
        }
        if (timer == 0) {
            if (cold && c.tickCount % 20 != 0) return;
            cold = raw(0) < 0;
            if (cold) return;
        }
        boolean quick = c.knows(Talent.QUICK_FLAME);
        c.spend(quick ? 2 : 1);
        timer++;
        ServerLevel l = (ServerLevel) c.level();
        burns(c, timer);
        if (timer < (rests ? 1 : 2) * (quick ? TIME * 3 / 5 : TIME)) return; // on the way it takes twice as long
        timer = 0;
        int pieces = c.knows(Talent.BIG_PAN) ? 2 : 1, at = raw(0);
        for (int i = 0; i < pieces && at >= 0; i++, at = raw(at)) cook(l, p, at);
    }

    /** Smoke, and warmth for whoever stands by it. */
    public static void burns(Cogling c, int timer) {
        ServerLevel l = (ServerLevel) c.level();
        if (timer % 10 == 0) {
            Vec3 back = c.position().add(Vec3.directionFromRotation(0, c.yBodyRot).scale(-0.4));
            l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, back.x, back.y + 0.9, back.z, 0, 0, 0.5, 0, 0.08);
            if (timer % 20 == 0) l.sendParticles(ParticleTypes.SMALL_FLAME, back.x, back.y + 0.55, back.z, 1, 0.04, 0.02, 0.04, 0);
            if (timer % 40 == 0) l.playSound(null, c.blockPosition(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.NEUTRAL, 0.35F, 1.1F);
        }
        if (timer % 40 == 0 && c.knows(Talent.WARM_STOVE)) for (Player o : l.getEntitiesOfClass(Player.class, c.getBoundingBox().inflate(WARM), o -> !o.isSpectator() && Cogling.isFriend(l, c.getOwnerUUID(), o)))
            if (o.getHealth() < o.getMaxHealth()) o.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, true)); // a beat of it takes 50 ticks
    }

    /** For a cook who works with it at the pantry: how long so many pieces take. */
    public static int time(Cogling c, int pieces) { return (c.knows(Talent.QUICK_FLAME) ? TIME * 3 / 5 : TIME) * Math.ceilDiv(pieces, c.knows(Talent.BIG_PAN) ? 2 : 1); }

    private static boolean isChewing(Player p) {
        long left = CHEWING.getOrDefault(p.getUUID(), 0L) - p.level().getGameTime();
        return left > 0 && left <= CHEWS;
    }

    /** Somebody hungry nearby gets a piece right away. Returns what is left. */
    public static ItemStack round(Cogling c, ItemStack out, java.util.UUID but) {
        if (c.knows(Talent.PASS_IT_ROUND)) for (Player o : c.level().getEntitiesOfClass(Player.class, c.getBoundingBox().inflate(NEAR), o -> !o.isSpectator() && !o.hasInfiniteMaterials() && !o.getUUID().equals(but) && o.getFoodData().getFoodLevel() <= HUNGRY && !isChewing(o) && Cogling.isFriend(c.level(), c.getOwnerUUID(), o))) {
            if (out.isEmpty()) break;
            ItemStack one = out.copyWithCount(1);
            if (!o.getInventory().add(one)) continue;
            CHEWING.put(o.getUUID(), c.level().getGameTime() + CHEWS);
            c.toss(o.blockPosition(), out.copyWithCount(1), false);
            out.shrink(1);
        }
        return out;
    }

    /** Whoever eats beside a stove with good seasoning feels better for it. */
    public static void eaten(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof Player p) || !(p.level() instanceof ServerLevel l) || !e.getItem().has(DataComponents.FOOD) || p.getHealth() >= p.getMaxHealth()) return;
        for (Cogling c : l.getEntitiesOfClass(Cogling.class, p.getBoundingBox().inflate(NEAR), c -> c.knows(Talent.WELL_SEASONED) && Cogling.isFriend(l, c.getOwnerUUID(), p))) {
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, false, true)); // four beats: two hearts
            l.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.8, p.getZ(), 3, 0.3, 0.2, 0.3, 0);
            c.mastery().learn(Job.HAUL);
            return;
        }
    }

    private ItemStack cooked(ItemStack s) {
        if (s.isEmpty()) return ItemStack.EMPTY;
        SingleRecipeInput in = new SingleRecipeInput(s);
        RecipeHolder<SmokingRecipe> r = c.level().getRecipeManager().getRecipeFor(RecipeType.SMOKING, in, c.level()).orElse(null);
        ItemStack out = r == null ? ItemStack.EMPTY : r.value().assemble(in, c.level().registryAccess());
        return out.has(DataComponents.FOOD) ? out : ItemStack.EMPTY;
    }

    /** The first place from here on with something that can be cooked, or -1. */
    private int raw(int from) {
        for (int i = from; i < c.load().getContainerSize(); i++) if (!cooked(c.load().getItem(i)).isEmpty()) return i;
        return -1;
    }

    private void cook(ServerLevel l, Player p, int at) {
        ItemStack out = cooked(c.load().getItem(at));
        c.load().getItem(at).shrink(1);
        c.loadChanged();
        l.playSound(null, c.blockPosition(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.NEUTRAL, 0.15F, 1.8F);
        c.mastery().learn(Job.HAUL);
        if (c.knows(Talent.PASS_IT_ROUND)) for (Player o : l.getEntitiesOfClass(Player.class, c.getBoundingBox().inflate(NEAR), o -> !o.isSpectator() && !o.hasInfiniteMaterials() && o.getFoodData().getFoodLevel() <= HUNGRY && !isChewing(o) && Cogling.isFriend(l, c.getOwnerUUID(), o))) {
            ItemStack shown = out.copy();
            if (!o.getInventory().add(out)) continue;
            CHEWING.put(o.getUUID(), l.getGameTime() + CHEWS);
            c.toss(o.blockPosition(), shown, false);
            if (out.isEmpty()) return;
        }
        c.carryFor(out); // the raw one has just made room
        if (!out.isEmpty() && !p.getInventory().add(out)) c.spawnAtLocation(out);
    }
}
