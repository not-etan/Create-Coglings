package net.coglings.entity.job;

import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.common.Tags;

/** A quartermaster with a Scrap Hammer: a chest marked as its place of work is the scrap chest. Worn gear in there is taken apart, and what is left of the metal goes into its other chests. */
final class Scrap {
    private static final int LOOK_EVERY = 40, TIME = 30, BLOW = 10, COST = 200, BOOK_COST = 1000, SPARES = 2;
    private static final double HALF = 0.5, MORE = 2 / 3.0, GOOD = 0.75;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work, stores;
    private final Supply supply;
    @Nullable private WorkPoint chest;
    private int look, hands;

    Scrap(Cogling c, WorkJob job, List<WorkPoint> work, List<WorkPoint> stores, Supply supply) {
        this.c = c;
        this.job = job;
        this.work = work;
        this.stores = stores;
        this.supply = supply;
    }

    void interrupt() {
        chest = null;
        hands = 0;
    }

    /** Whether it has any chest to take things out of. */
    boolean isSet(ServerLevel level) {
        if (!c.is(Specialty.SCRAP_HAMMER)) return false;
        for (WorkPoint p : work) if (!Smithy.isAnvil(level, p.pos()) && c.port(p) != null) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ what it is worth

    /** How many pieces of its material went into it. 0 for what it knows nothing about. */
    private static int pieces(ItemStack s) {
        if (s.getItem() instanceof ArmorItem a) return switch (a.getType()) { case HELMET -> 5; case CHESTPLATE, BODY -> 8; case LEGGINGS -> 7; case BOOTS -> 4; };
        if (s.is(ItemTags.PICKAXES) || s.is(ItemTags.AXES)) return 3;
        if (s.is(ItemTags.SWORDS) || s.is(ItemTags.HOES) || s.is(Tags.Items.TOOLS_SHEAR)) return 2;
        return s.is(ItemTags.SHOVELS) || s.is(Items.SHIELD) ? 1 : 0;
    }

    /** Iron, gold or whatever it is made of. Chains are iron, too. Nothing for wood and stone. */
    private static Item material(ItemStack s) {
        if (s.is(Tags.Items.TOOLS_SHEAR) || s.is(Items.SHIELD)) return Items.IRON_INGOT;
        Ingredient i = s.getItem() instanceof TieredItem t ? t.getTier().getRepairIngredient() : s.getItem() instanceof ArmorItem a ? a.getMaterial().value().repairIngredient().get() : Ingredient.EMPTY;
        for (ItemStack m : i.getItems()) if (m.is(Items.LEATHER) || m.is(Tags.Items.INGOTS) && !m.is(Items.NETHERITE_INGOT) || m.is(Tags.Items.GEMS)) return m.getItem();
        return Items.AIR;
    }

    private static double left(ItemStack s) { return 1 - (double) s.getDamageValue() / s.getMaxDamage(); }

    private static boolean isBow(ItemStack s) { return s.is(Items.BOW) || s.is(Items.CROSSBOW) || s.is(Items.FISHING_ROD); }

    /** Worn and nobody's: whoever has given a thing a name wants to keep it. */
    private boolean isJunk(ItemStack s) {
        if (s.isEmpty() || !s.isDamageableItem() || !s.isDamaged() || s.has(DataComponents.CUSTOM_NAME) || s.is(ItemTags.TRIMMABLE_ARMOR) && s.has(DataComponents.TRIM)) return false;
        if (s.isEnchanted() && !(c.knows(Talent.SAVES_BOOKS) && best(s) != null && (supply.held(BOOK) > 0 || supply.with(BOOK) != null))) return false;
        return pieces(s) > 0 && material(s) != Items.AIR || s.isEnchanted() || c.knows(Talent.HANDLES) && (isBow(s) || s.getItem() instanceof TieredItem);
    }
    private static final Predicate<ItemStack> BOOK = s -> s.is(Items.BOOK);

    /** The enchantment that is worth a book, which is the strongest one. */
    @Nullable
    private static EnchantmentInstance best(ItemStack s) {
        EnchantmentInstance best = null;
        ItemEnchantments all = s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> e : all.keySet()) if (!e.is(EnchantmentTags.CURSE) && (best == null || all.getLevel(e) > best.level)) best = new EnchantmentInstance(e, all.getLevel(e));
        return best;
    }

    // ------------------------------------------------------------------------------------------------ the work

    private int find(@Nullable ItemPort port) {
        if (port != null) for (int k = 0; k < port.slots(); k++) if (isJunk(port.peek(k, 1))) return k;
        return -1;
    }

    /** Null with nothing in the scrap chest. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (!c.is(Specialty.SCRAP_HAMMER) || stores.isEmpty()) return null;
        if (chest == null) {
            if (look-- > 0) return null;
            look = LOOK_EVERY;
            for (WorkPoint p : work) if (chest == null && !Smithy.isAnvil(level, p.pos()) && job.usable(p.pos()) && find(c.port(p)) >= 0) chest = p;
            if (chest == null) return null;
            hands = 0;
        }
        if (c.carried() > c.loadLimit() / 2 || c.isFull()) {
            CoglingStatus s = supply.giveBack(x -> true);
            if (s != null) return s;
            if (c.isFull()) {
                chest = null;
                return CoglingStatus.BLOCKED;
            }
        }
        ItemPort port = c.port(chest);
        int k = find(port);
        if (k < 0) {
            chest = null;
            return CoglingStatus.WORKING;
        }
        if (hands == 0 && port.peek(k, 1).isEnchanted() && supply.held(BOOK) == 0) {
            CoglingStatus s = supply.fetch(BOOK, x -> true, 1, 4);
            if (s != null) return s;
        }
        switch (c.travel().to(chest.pos())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { chest = null; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        ItemStack s = port.peek(k, 1);
        c.setAt(Component.translatable("create_coglings.goggles.scraps", s.getHoverName()));
        if (hands++ % BLOW == 0) {
            c.face(chest.pos());
            c.swing(chest.pos());
            level.playSound(null, c.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.12F, 1.8F);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, s), c.getX(), c.getY() + 0.7, c.getZ(), 6, 0.2, 0.1, 0.2, 0.08);
        }
        if (hands < TIME) return CoglingStatus.WORKING;
        hands = 0;
        s = port.take(k, 1);
        if (s.isEmpty()) return CoglingStatus.WORKING;
        c.spend(COST);
        c.service().add(Job.MAINTAIN, 1);
        boolean plain = !s.isEnchanted();
        if (plain && c.knows(Talent.CREW_FIRST) && left(s) >= GOOD && spares(s) < SPARES) {
            keep(level, s);
            return CoglingStatus.WORKING;
        }
        if (plain && c.knows(Talent.TWO_INTO_ONE) && spares(s) < 1 && other(port, s) instanceof ItemStack two && !two.isEmpty()) {
            ItemStack one = new ItemStack(s.getItem());
            one.setDamageValue(Math.max(0, s.getMaxDamage() - (int) ((left(s) + left(two)) * s.getMaxDamage() + 0.05 * s.getMaxDamage()))); // as in a player's hands
            keep(level, one);
            level.playSound(null, c.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.NEUTRAL, 0.5F, 1.2F);
            return CoglingStatus.WORKING;
        }
        apart(level, s);
        return CoglingStatus.WORKING;
    }

    /** As good ones of a kind as its crew could wish for, in the chests that it hands them out from. */
    private int spares(ItemStack like) {
        int n = 0;
        for (ItemStack s : c.load().getItems()) if (s.is(like.getItem())) n++;
        for (WorkPoint p : stores) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int k = 0; k < port.slots(); k++) {
            ItemStack s = port.peek(k, 1);
            if (s.is(like.getItem()) && left(s) >= 0.5) n++;
        }
        return n;
    }

    private ItemStack other(ItemPort port, ItemStack like) {
        for (int k = 0; k < port.slots(); k++) {
            ItemStack s = port.peek(k, 1);
            if (s.is(like.getItem()) && !s.isEnchanted() && isJunk(s)) return port.take(k, 1);
        }
        return ItemStack.EMPTY;
    }

    private void keep(ServerLevel level, ItemStack s) {
        get(s);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.getX(), c.getY() + 0.9, c.getZ(), 6, 0.3, 0.2, 0.3, 0);
    }

    private void get(ItemStack s) {
        if (s.isEmpty()) return;
        ItemStack over = c.pickUp(s);
        if (!over.isEmpty()) c.spawnAtLocation(over);
    }

    private void apart(ServerLevel level, ItemStack s) {
        EnchantmentInstance e = s.isEnchanted() ? best(s) : null;
        if (e != null && supply.held(BOOK) > 0) {
            supply.use(BOOK, 1);
            get(EnchantedBookItem.createForEnchantment(e));
            c.spend(BOOK_COST);
            level.sendParticles(ParticleTypes.ENCHANT, c.getX(), c.getY() + 1, c.getZ(), 30, 0.4, 0.4, 0.4, 0.2);
            level.playSound(null, c.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 0.6F, 1.2F);
        }
        double share = (c.knows(Talent.EVERY_SCREW) ? MORE : HALF) * left(s);
        Item of = material(s), nugget = of == Items.IRON_INGOT ? Items.IRON_NUGGET : of == Items.GOLD_INGOT ? Items.GOLD_NUGGET : Items.AIR;
        double n = pieces(s) * share;
        if (nugget != Items.AIR) {
            int small = (int) Math.max(1, Math.round(n * 9));
            get(new ItemStack(of, small / 9));
            get(new ItemStack(nugget, small % 9));
        } else if (of != Items.AIR) get(new ItemStack(of, by(n)));
        if (c.knows(Talent.HANDLES)) {
            if (isBow(s)) {
                get(new ItemStack(Items.STRING, by(3 * share)));
                get(new ItemStack(Items.STICK, by(3 * share)));
            } else if (s.getItem() instanceof TieredItem) get(new ItemStack(Items.STICK, by((s.is(ItemTags.SWORDS) ? 1 : 2) * HALF)));
        }
        level.playSound(null, c.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.NEUTRAL, 0.5F, 1.1F);
    }

    /** One more now and then for what is left over of a whole one. */
    private int by(double n) { return (int) n + (c.getRandom().nextDouble() < n - (int) n ? 1 : 0); }
}
