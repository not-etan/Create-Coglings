package net.coglings.entity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.coglings.Talent;
import net.coglings.Upgrade;
import net.coglings.CoglingsConfig;
import net.coglings.card.Job;
import net.coglings.order.Dishes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/** A Tool Roll: a new tool, or more of the blocks, as soon as the player has used up what was in their hand. It only gives what they gave it to carry. */
final class Squire {
    private static final List<TagKey<Item>> KINDS = List.of(ItemTags.PICKAXES, ItemTags.AXES, ItemTags.SHOVELS, ItemTags.HOES, ItemTags.SWORDS);
    private static final int REACH = 12, LATE = 40, LAST = 3, SNACK_REST = 600, CARE_REST = 200, GRIND = 10, HUNGRY = 14;
    private static final float HURT = 8;
    private final Cogling c;
    private final Hand main = new Hand(), off = new Hand();
    /** What it has handed out so far: only for those it says when there is no more. */
    private final Set<Item> handed = new HashSet<>();
    private long fed, cared;

    /** One hand of the player's, as it was a tick ago. */
    private static final class Hand {
        private ItemStack held = ItemStack.EMPTY;
        private int slot = -1, used;
        /** What it ran out of, and for how long that place may still be filled. */
        private ItemStack lacks = ItemStack.EMPTY;
        private int left;
    }

    Squire(Cogling c) { this.c = c; }

    void forget() {
        main.slot = off.slot = -1;
        main.left = off.left = 0;
        handed.clear();
    }

    /** Every tick while it is with its player. */
    void tick(ServerPlayer p) {
        if (p.hasInfiniteMaterials() || p.distanceToSqr(c) > REACH * REACH) {
            main.slot = off.slot = -1;
            return;
        }
        watch(p, main, p.getInventory().selected);
        if (c.knows(Talent.BOTH_HANDS)) watch(p, off, Inventory.SLOT_OFFHAND);
        if (c.tickCount % 20 != 0) return;
        if (c.tickCount % 40 == 0 && c.knows(Talent.WHETSTONE)) grind();
        if (c.knows(Talent.FIRST_AID)) firstAid(p);
        if (c.knows(Talent.FIELD_REPAIRS)) repair();
    }

    private static int used(ServerPlayer p, Item i) { return p.getStats().getValue(Stats.ITEM_USED.get(i)) + p.getStats().getValue(Stats.ITEM_BROKEN.get(i)); }

    private void watch(ServerPlayer p, Hand h, int slot) {
        ItemStack now = p.getInventory().getItem(slot);
        // thrown away or put somewhere else, it was not used up: the player's own count of what they used tells the two apart
        if (now.isEmpty() && h.slot == slot && !h.held.isEmpty() && used(p, h.held.getItem()) > h.used) {
            h.lacks = h.held;
            h.left = LATE;
        }
        if (h.left > 0) {
            if (!now.isEmpty() || h.slot != slot) h.left = 0;
            else if (give(p, slot, h.lacks)) h.left = 0;
            else if (--h.left == 0 && handed.remove(h.lacks.getItem())) p.displayClientMessage(Component.translatable("create_coglings.cogling.no_more", c.getDisplayName(), h.lacks.getItem().getDescription()).withStyle(ChatFormatting.GOLD), true);
            now = p.getInventory().getItem(slot);
        } else if (isWorn(now) && !p.isUsingItem() && c.knows(Talent.JUST_IN_TIME)) {
            swap(p, slot, now);
            now = p.getInventory().getItem(slot);
        }
        h.slot = slot;
        h.held = now.isEmpty() ? ItemStack.EMPTY : now.copyWithCount(1);
        h.used = now.isEmpty() ? 0 : used(p, now.getItem());
    }

    private static int left(ItemStack s) { return s.isDamageableItem() ? s.getMaxDamage() - s.getDamageValue() : Integer.MAX_VALUE; }
    private static boolean isWorn(ItemStack s) { return s.isDamageableItem() && left(s) <= LAST; }

    /** The place in its arms of the same thing, or else of the same sort of tool. */
    private int find(ItemStack like) {
        for (int i = 0; i < c.load().getContainerSize(); i++) if (c.load().getItem(i).is(like.getItem()) && !isWorn(c.load().getItem(i))) return i;
        for (TagKey<Item> kind : KINDS) if (like.is(kind)) for (int i = 0; i < c.load().getContainerSize(); i++) if (c.load().getItem(i).is(kind) && !isWorn(c.load().getItem(i))) return i;
        return -1;
    }

    private boolean give(ServerPlayer p, int slot, ItemStack like) {
        int i = find(like);
        return i >= 0 && give(p, slot, i);
    }

    private boolean give(ServerPlayer p, int slot, int from) {
        if (!p.getInventory().getItem(slot).isEmpty()) return false;
        ItemStack s = c.load().removeItemNoUpdate(from);
        p.getInventory().setItem(slot, s);
        handed.add(s.getItem());
        over(p, s);
        return true;
    }

    /** One that would break with the next few blows goes into its arms, and a good one into the hand. */
    private void swap(ServerPlayer p, int slot, ItemStack worn) {
        int i = find(worn);
        if (i < 0) return;
        ItemStack s = c.load().getItem(i);
        if (s.getCount() > 1) return;
        c.load().setItem(i, worn);
        p.getInventory().setItem(slot, s);
        handed.add(s.getItem());
        over(p, s);
    }

    private void over(ServerPlayer p, ItemStack shown) {
        c.loadChanged();
        c.toss(p.blockPosition(), shown, false);
        c.mastery().learn(Job.HAUL);
    }

    // ------------------------------------------------------------------------------------------------ food, medicine, and a dent in a mate

    /** The most worn of the tools in its arms, a little at a time, and never better than half new. */
    private void grind() {
        int worst = -1;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (isTool(s) && s.getDamageValue() > s.getMaxDamage() / 2 && (worst < 0 || left(s) < left(c.load().getItem(worst)))) worst = i;
        }
        if (worst < 0 || c.tension() <= 0) return;
        ItemStack s = c.load().getItem(worst);
        s.setDamageValue(s.getDamageValue() - 1);
        c.loadChanged();
        c.spend(GRIND);
        if (c.tickCount % 120 != 0) return;
        Vec3 at = c.position().add(Vec3.directionFromRotation(0, c.yBodyRot).scale(0.4)).add(0, 0.5, 0);
        ((ServerLevel) c.level()).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3, 0.1, 0.05, 0.1, 0.1);
        c.level().playSound(null, c.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.NEUTRAL, 0.12F, 1.8F);
    }

    private static boolean isTool(ItemStack s) {
        if (s.isDamageableItem()) for (TagKey<Item> kind : KINDS) if (s.is(kind)) return true;
        return false;
    }

    private void firstAid(ServerPlayer p) {
        long now = c.level().getGameTime();
        int free = p.getInventory().getFreeSlot();
        if (free < 0) return;
        if (now >= cared && p.getHealth() <= HURT && any(p, free, Squire::isMedicine)) cared = now + CARE_REST;
        int missing = 20 - p.getFoodData().getFoodLevel();
        if (now < fed || missing < 20 - HUNGRY) return;
        int best = -1;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (isFood(s) && (best < 0 || worth(s, missing) > worth(c.load().getItem(best), missing))) best = i;
        }
        if (best < 0) return;
        fed = now + SNACK_REST;
        one(p, free, best);
    }

    private static boolean isFood(ItemStack s) { return s.has(DataComponents.FOOD) && Dishes.is(s) && !isMedicine(s); }
    /** How much it fills, and less if some of that would be wasted. */
    private static int worth(ItemStack s, int missing) {
        int n = s.get(DataComponents.FOOD).nutrition();
        return n <= missing ? n : missing - n;
    }

    private static boolean isMedicine(ItemStack s) {
        if (s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE)) return true;
        if (!s.is(Items.POTION) && !s.is(Items.SPLASH_POTION)) return false;
        for (var e : s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) if (e.is(MobEffects.HEAL) || e.is(MobEffects.REGENERATION)) return true;
        return false;
    }

    private boolean any(ServerPlayer p, int to, Predicate<ItemStack> what) {
        for (int i = 0; i < c.load().getContainerSize(); i++) if (what.test(c.load().getItem(i))) return one(p, to, i);
        return false;
    }

    private boolean one(ServerPlayer p, int to, int from) {
        ItemStack s = c.load().getItem(from).split(1);
        ItemStack shown = s.copy();
        if (!p.getInventory().add(to, s) || !s.isEmpty()) p.drop(s, false);
        over(p, shown);
        return true;
    }

    /** With Andesite Alloy in its arms it mends whoever comes along with it, as their player would. */
    private void repair() {
        int alloy = -1;
        for (int i = 0; i < c.load().getContainerSize(); i++) if (c.load().getItem(i).is(com.simibubi.create.AllItems.ANDESITE_ALLOY.get())) alloy = i;
        if (alloy < 0) return;
        float heals = CoglingsConfig.REPAIR.get().floatValue();
        for (Cogling o : c.party().mates()) if (o.isAlive() && o.getMaxHealth() - o.getHealth() >= Math.min(heals, o.getMaxHealth() / 2) && o.distanceToSqr(c) < 6 * 6 && c.hasLineOfSight(o)) {
            c.load().getItem(alloy).shrink(1);
            c.loadChanged();
            c.act(o.blockPosition());
            o.patch(heals);
            c.mastery().learn(Job.HAUL);
            return;
        }
    }

    /** Full pockets are no reason to fill its arms with gravel: it only takes more of what it has. */
    static boolean takes(Cogling c, ItemStack s) {
        if (!c.is(net.coglings.Specialty.TOOL_ROLL)) return true;
        for (ItemStack has : c.load().getItems()) if (ItemStack.isSameItemSameComponents(has, s)) return true;
        return false;
    }
}
