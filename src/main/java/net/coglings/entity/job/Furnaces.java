package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.mixin.FurnaceAccessor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * With Fire Tongs a stoker looks after its furnaces all by itself: ore and coal go in, and what comes out goes to a chest.
 * Nothing of it is saved. Whatever it has in its arms after a restart is brought back to a chest, and it looks at the furnaces again.
 */
final class Furnaces {
    /** What it smelts without being told to. Anything else has to be on the card's filter. */
    static final TagKey<Item> SMELTED = TagKey.create(Registries.ITEM, Coglings.id("smelted_by_stokers")), FUEL = TagKey.create(Registries.ITEM, Coglings.id("burned_by_stokers"));
    private static final int INPUT = 0, FIRE = 1, RESULT = 2, FEW = 4, LOG_TIME = 300, CLOSE = 12;
    private final HaulJob job;
    private final Cogling c;
    private final List<WorkPoint> sources, furnaces, stores;
    private enum Phase { IDLE, FETCH, FEED, EMPTY, STORE }
    private Phase phase = Phase.IDLE;
    @Nullable private WorkPoint furnace;
    private ItemStack ore = ItemStack.EMPTY, fuel = ItemStack.EMPTY;
    private int next, rest, wait;
    private boolean cold;

    Furnaces(HaulJob job, Cogling c, List<WorkPoint> sources, List<WorkPoint> deposits) {
        this.job = job;
        this.c = c;
        this.sources = sources;
        furnaces = deposits;
        stores = new ArrayList<>(deposits);
        stores.addAll(sources);
    }

    @Nullable private AbstractFurnaceBlockEntity at(WorkPoint p) { return c.level().isLoaded(p.pos()) && c.level().getBlockEntity(p.pos()) instanceof AbstractFurnaceBlockEntity f ? f : null; }

    boolean isOn() { return c.is(Specialty.FIRE_TONGS) && !job.card.sorts() && furnaces.stream().anyMatch(p -> at(p) != null); }

    /** Not for the plain way of hauling: a furnace gets what it needs from here, and a chest is for what comes out of one. */
    boolean keeps(WorkPoint p) { return isOn() && (at(p) != null || c.port(p) instanceof ItemPort port && port.slots() > 4); }

    void interrupt() {
        if (furnace != null) Claims.release(c.level(), furnace.pos(), c.getUUID());
        furnace = null;
        phase = Phase.IDLE;
        rest = 0;
    }

    /** Null when there is nothing for it to do here, and the rest of the card has its turn. */
    @Nullable
    CoglingStatus tick(boolean allowed) {
        if (phase == Phase.IDLE && !isOn()) return null;
        if (phase == Phase.IDLE && c.isCarrying()) {
            for (ItemStack s : c.load().getItems()) if (!s.isEmpty() && job.choose(s, false) != null) return null; // for a burner
            phase = Phase.STORE;
        }
        if (furnace != null && (!job.usable(furnace.pos()) || at(furnace) == null || !Claims.claim(c.level(), furnace.pos(), c.getUUID()))) {
            furnace = null;
            phase = c.isCarrying() ? Phase.STORE : Phase.IDLE;
        }
        return switch (phase) {
            case IDLE -> allowed && rest-- <= 0 ? look() : cold ? CoglingStatus.BLOCKED : null;
            case FETCH -> fetch();
            case FEED, EMPTY -> serve();
            case STORE -> store();
        };
    }

    // ------------------------------------------------------------------------------------------------ what is next

    @Nullable
    private CoglingStatus look() {
        cold = false;
        count();
        boolean logs = false;
        for (int i = 0; i < furnaces.size(); i++) {
            int k = (next + i) % furnaces.size();
            WorkPoint p = furnaces.get(k);
            AbstractFurnaceBlockEntity f = job.usable(p.pos()) ? at(p) : null;
            if (f == null || !Claims.isFree(c.level(), p.pos(), c.getUUID())) continue;
            ItemStack in = f.getItem(INPUT), out = f.getItem(RESULT);
            boolean empty = out.getCount() >= (c.knows(Talent.HOT_HANDS) ? FEW : 4 * FEW) || !out.isEmpty() && in.isEmpty() || out.getCount() >= out.getMaxStackSize() && !out.isEmpty();
            boolean feed = in.getCount() <= FEW && choose(f) || isCold(f) && !in.isEmpty() && burns(f, in, in.getCount());
            if (!feed && isCold(f)) {
                if (!in.isEmpty()) cold = true;
                if (!logs && in.isEmpty() && out.isEmpty() && c.knows(Talent.CHARCOAL) && stock.stream().noneMatch(s -> s.is(FUEL)) && charcoal(f)) feed = logs = true;
            }
            if (!feed && !empty) continue;
            if (!Claims.claim(c.level(), p.pos(), c.getUUID())) continue;
            furnace = p;
            next = k + 1;
            phase = feed ? Phase.FETCH : Phase.EMPTY;
            cold = false;
            c.setAt(Component.empty());
            return feed ? fetch() : serve();
        }
        rest = 20;
        if (cold) c.setAt(Component.translatable("create_coglings.goggles.nothing_burns"));
        return cold ? CoglingStatus.BLOCKED : null;
    }

    private static boolean isCold(AbstractFurnaceBlockEntity f) { return f.getItem(FIRE).isEmpty() && !f.getBlockState().getValue(AbstractFurnaceBlock.LIT); }

    private static RecipeType<? extends AbstractCookingRecipe> kind(AbstractFurnaceBlockEntity f) { return f instanceof BlastFurnaceBlockEntity ? RecipeType.BLASTING : f instanceof SmokerBlockEntity ? RecipeType.SMOKING : RecipeType.SMELTING; }

    @Nullable
    private RecipeHolder<? extends AbstractCookingRecipe> recipe(AbstractFurnaceBlockEntity f, ItemStack s) { return c.level().getRecipeManager().getRecipeFor(kind(f), new SingleRecipeInput(s), c.level()).orElse(null); }

    private boolean isListed(ItemStack s) { return !job.card.filter().isEmpty() && CardFilter.of(job.card).test(c.level(), s); }

    /** Tools and armor that are nearly used up, and that nobody has put any work into. */
    private boolean isScrap(ItemStack s) {
        return c.knows(Talent.SCRAPS) && s.isDamageableItem() && !s.isEnchanted() && !s.has(DataComponents.CUSTOM_NAME) && !s.has(DataComponents.TRIM) && 4 * s.getDamageValue() >= 3 * s.getMaxDamage();
    }

    /** What its chests have for a fire, each kind once and with all there is of it. Read once for all furnaces, because a vault has many slots. */
    private final List<ItemStack> stock = new ArrayList<>();

    private void count() {
        stock.clear();
        List<Object> seen = new ArrayList<>();
        for (WorkPoint p : sources) {
            ItemPort port = job.usable(p.pos()) ? c.port(p) : null;
            if (port == null || seen.contains(port.store())) continue;
            seen.add(port.store());
            for (int i = 0; i < port.slots(); i++) {
                ItemStack s = port.look(i);
                if (s.isEmpty() || !isScrap(s) && !s.is(SMELTED) && !s.is(FUEL) && !s.is(ItemTags.LOGS_THAT_BURN) && !isListed(s)) continue;
                ItemStack same = find(s);
                if (same.isEmpty()) stock.add(s.copy());
                else same.grow(s.getCount());
            }
        }
    }

    private ItemStack find(ItemStack what) {
        for (ItemStack s : stock) if (ItemStack.isSameItemSameComponents(s, what)) return s;
        return ItemStack.EMPTY;
    }

    /** Something to smelt in there, and the fuel that it takes. */
    private boolean choose(AbstractFurnaceBlockEntity f) {
        ItemStack in = f.getItem(INPUT), out = f.getItem(RESULT);
        for (ItemStack s : stock) {
            if (!in.isEmpty() && !ItemStack.isSameItemSameComponents(in, s) || !s.is(SMELTED) && !isListed(s) && !isScrap(s) || !(recipe(f, s) instanceof RecipeHolder<? extends AbstractCookingRecipe> r)) continue;
            ItemStack made = r.value().getResultItem(c.level().registryAccess());
            if (isFood(s) && !isFood(made) || !out.isEmpty() && !ItemStack.isSameItemSameComponents(out, made) && !in.isEmpty()) continue;
            int n = Math.min(Math.min(s.getMaxStackSize() - in.getCount(), batch()), s.getCount());
            if (!burns(f, s, in.getCount() + n)) {
                cold = true;
                return false;
            }
            ore = s.copyWithCount(n);
            return true;
        }
        return false;
    }

    private static boolean isFood(ItemStack s) { return s.has(DataComponents.FOOD); }

    private int batch() { return Math.min(64, Math.max(16, c.loadLimit()) * (c.knows(Talent.BIG_BATCH) ? 2 : 1)); }

    /** Whether there is fire for so many: what lies in there already, and what has to come along. */
    private boolean burns(AbstractFurnaceBlockEntity f, ItemStack what, int n) {
        ore = fuel = ItemStack.EMPTY;
        RecipeHolder<? extends AbstractCookingRecipe> r = recipe(f, what);
        int time = (r == null ? 200 : r.value().getCookingTime()) * n;
        ItemStack there = f.getItem(FIRE);
        if (!there.isEmpty()) {
            int each = there.getBurnTime(kind(f));
            if (each <= 0) return false;
            int more = Math.min(Math.min((time + each - 1) / each, there.getMaxStackSize()) - there.getCount(), find(there).getCount());
            if (more > 0) fuel = there.copyWithCount(more);
            return true;
        }
        ItemStack best = ItemStack.EMPTY;
        for (ItemStack s : stock) {
            int burning = (s.is(FUEL) || isListed(s) && !s.is(SMELTED)) && !s.hasCraftingRemainingItem() ? s.getBurnTime(kind(f)) : 0;
            if (burning > 0 && !ItemStack.isSameItemSameComponents(s, what) && (best.isEmpty() || burning < best.getBurnTime(kind(f)))) best = s;
        }
        if (best.isEmpty()) return !isCold(f);
        int each = best.getBurnTime(kind(f));
        fuel = best.copyWithCount(Math.min(Math.min((time + each - 1) / each, best.getMaxStackSize()), best.getCount()));
        return true;
    }

    /** With nothing else left to burn: logs, over a fire of logs. */
    private boolean charcoal(AbstractFurnaceBlockEntity f) {
        if (kind(f) != RecipeType.SMELTING) return false;
        for (ItemStack s : stock) {
            if (!s.is(ItemTags.LOGS_THAT_BURN) || !(recipe(f, s) instanceof RecipeHolder<? extends AbstractCookingRecipe> r) || !r.value().getResultItem(c.level().registryAccess()).is(ItemTags.COALS)) continue;
            int n = Math.min(s.getCount() * 3 / 5, 12);
            if (n < 3) continue;
            ore = s.copyWithCount(n);
            fuel = s.copyWithCount((n * 200 + LOG_TIME - 1) / LOG_TIME);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ doing it

    private CoglingStatus fetch() {
        WorkPoint at = null;
        for (WorkPoint p : sources) if (at == null && job.usable(p.pos()) && c.port(p) instanceof ItemPort port && (!ore.isEmpty() && WorkJob.count(port, ore, 1) > 0 || !fuel.isEmpty() && WorkJob.count(port, fuel, 1) > 0)) at = p;
        if (at == null || ore.isEmpty() && fuel.isEmpty()) {
            phase = Phase.FEED;
            return CoglingStatus.WORKING;
        }
        switch (job.reach(at)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return giveUp(); }
            case ARRIVED -> { }
        }
        ItemPort port = c.port(at);
        ItemStack shown = ore.isEmpty() ? fuel : ore;
        ore = ore.copyWithCount(ore.getCount() - take(port, ore));
        fuel = fuel.copyWithCount(fuel.getCount() - take(port, fuel));
        job.handle(at, shown, true);
        return CoglingStatus.WORKING;
    }

    /** More than its arms would hold otherwise: with tongs it takes ore and coal in one go. */
    private int take(ItemPort port, ItemStack what) {
        int got = 0;
        for (int i = 0; i < port.slots() && got < what.getCount(); i++) if (ItemStack.isSameItemSameComponents(port.look(i), what)) {
            ItemStack s = port.take(i, what.getCount() - got);
            if (s.isEmpty()) continue;
            got += s.getCount();
            hold(s);
        }
        return got;
    }

    private void hold(ItemStack s) {
        ItemStack over = c.load().addItem(s);
        if (!over.isEmpty()) c.spawnAtLocation(over);
        c.loadChanged();
    }

    private CoglingStatus serve() {
        switch (job.reach(furnace)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return giveUp(); }
            case ARRIVED -> { }
        }
        AbstractFurnaceBlockEntity f = at(furnace);
        int moved = 0;
        ItemStack shown = ItemStack.EMPTY;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < c.load().getContainerSize(); i++) { // ore first, or logs for charcoal would all end up in the fire
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty() || pass == 0 && recipe(f, s) == null || pass == 1 && s.getBurnTime(kind(f)) <= 0) continue;
            int slot = pass == 0 ? INPUT : FIRE, most = pass == 0 && s.is(ItemTags.LOGS_THAT_BURN) && s.getCount() == c.carried() ? Math.max(1, s.getCount() * 3 / 5) : s.getCount();
            ItemStack there = f.getItem(slot);
            if (!there.isEmpty() && !ItemStack.isSameItemSameComponents(there, s)) continue;
            int n = Math.min(Math.min(most, s.getCount()), s.getMaxStackSize() - there.getCount());
            if (n <= 0) continue;
            shown = s.copyWithCount(1);
            f.setItem(slot, s.copyWithCount(there.getCount() + n));
            s.shrink(n);
            moved += n;
        }
        ItemStack out = f.getItem(RESULT);
        if (!out.isEmpty()) {
            ItemStack got = f.removeItem(RESULT, Math.min(out.getMaxStackSize(), out.getCount()));
            moved += got.getCount();
            shown = got.copyWithCount(1);
            hold(got);
            if (!got.isEmpty()) c.award("step/smelter");
        }
        if (c.knows(Talent.SPARKS) && c.level() instanceof ServerLevel level && level.hasNearbyAlivePlayer(furnace.pos().getX() + 0.5, furnace.pos().getY(), furnace.pos().getZ() + 0.5, CLOSE)) { // for nobody it would only be gone
            f.getRecipesToAwardAndPopExperience(level, c.position());
            ((FurnaceAccessor) f).coglings$made().clear();
        }
        c.loadChanged();
        if (moved > 0) {
            f.setChanged();
            job.handle(furnace, shown, false);
            c.service().add(Job.HAUL, moved);
        }
        Claims.release(c.level(), furnace.pos(), c.getUUID());
        furnace = null;
        phase = c.isCarrying() ? Phase.STORE : Phase.IDLE;
        return CoglingStatus.WORKING;
    }

    private CoglingStatus giveUp() {
        if (furnace != null) Claims.release(c.level(), furnace.pos(), c.getUUID());
        furnace = null;
        rest = 20;
        phase = c.isCarrying() ? Phase.STORE : Phase.IDLE;
        return CoglingStatus.WORKING;
    }

    /** A chest that is marked for it comes first, and then the one the ore is from. */
    private CoglingStatus store() {
        if (!c.isCarrying()) {
            phase = Phase.IDLE;
            return CoglingStatus.WORKING;
        }
        if (wait-- > 0) return job.unreachableOr(CoglingStatus.BLOCKED);
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty()) for (WorkPoint p : c.knows(Talent.CHARCOAL) && s.is(FUEL) ? sources : stores) { // charcoal is for the next fire
            if (at(p) != null || !job.usable(p.pos()) || !(c.port(p) instanceof ItemPort port) || port.slots() <= FEW || !WorkJob.accepts(port, s)) continue;
            switch (job.reach(p)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { continue; }
                case ARRIVED -> { }
            }
            ItemStack shown = s.copy();
            for (int i = 0; i < c.load().getContainerSize(); i++) if (!c.load().getItem(i).isEmpty()) c.load().setItem(i, port.insert(c.load().getItem(i), false));
            c.loadChanged();
            job.handle(p, shown, false);
            c.setAt(Component.empty());
            return CoglingStatus.WORKING;
        }
        wait = 20;
        c.setAt(Component.translatable("create_coglings.goggles.no_room", c.shownItem().getHoverName()));
        return job.unreachableOr(CoglingStatus.BLOCKED);
    }
}
