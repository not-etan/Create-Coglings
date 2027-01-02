package net.coglings.order;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.neoforged.neoforge.common.Tags;

/** What a Cogling can make, by what comes out. Only plain work: nothing with fluids, heat or luck in it. */
public final class Cookbook {
    /** Where something is made, in the order in which they are preferred. */
    public enum Bench {
        TABLE("craft"), PRESS("press"), POT("cook"), BLAST("smelt"), SMOKER("cook"), FURNACE("smelt");

        private final String verb;
        Bench(String verb) { this.verb = verb; }

        public int bit() { return 1 << ordinal(); }
        public boolean isIn(int benches) { return (benches & bit()) != 0; }
        /** Whether it burns fuel. */
        public boolean burns() { return ordinal() >= BLAST.ordinal(); }
        public Component says(int n, Component what) { return Component.translatable("create_coglings.craft." + verb, n, what); }

        RecipeType<?> type() { return switch (this) { case BLAST -> RecipeType.BLASTING; case SMOKER -> RecipeType.SMOKING; case FURNACE -> RecipeType.SMELTING; case PRESS -> AllRecipeTypes.PRESSING.getType(); case TABLE -> RecipeType.CRAFTING; case POT -> Pots.type(); }; }

        @Nullable
        public static Bench at(Level level, BlockPos pos) {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof CraftingTableBlock || state.is(Tags.Blocks.PLAYER_WORKSTATIONS_CRAFTING_TABLES)) return TABLE;
            BlockEntity be = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
            if (be instanceof DepotBlockEntity) return press(level, pos) == null ? null : PRESS;
            if (Pots.is(be)) return POT;
            return !(be instanceof AbstractFurnaceBlockEntity) ? null : be instanceof BlastFurnaceBlockEntity ? BLAST : be instanceof SmokerBlockEntity ? SMOKER : FURNACE;
        }

        @Nullable
        private static MechanicalPressBlockEntity press(Level level, BlockPos depot) { return level.getBlockEntity(depot.above(2)) instanceof MechanicalPressBlockEntity p ? p : null; }

        /** False for a press that stands still, or a pot over no fire. */
        public boolean runs(Level level, BlockPos pos) { return this == POT ? Pots.isHot(level.getBlockEntity(pos)) : this != PRESS || press(level, pos) instanceof MechanicalPressBlockEntity p && p.getSpeed() != 0; }
    }

    /** One recipe. For a table "in" has one place for each field of the grid, some of them empty. */
    public record Entry(Bench bench, Recipe<?> recipe, List<Ingredient> in, int width, ItemStack out, int time) {
        public int height() { return in.size() / width; }
    }

    private static final Map<RecipeManager, Cookbook> BOOKS = Collections.synchronizedMap(new WeakHashMap<>());
    public final List<Entry> all = new ArrayList<>();
    private final Map<Item, List<Entry>> byResult = new HashMap<>();

    public static Cookbook of(Level level) { return BOOKS.computeIfAbsent(level.getRecipeManager(), m -> new Cookbook(m, level.registryAccess())); }

    /** Recipes have come anew. */
    public static void forget() { BOOKS.clear(); }

    private Cookbook(RecipeManager m, HolderLookup.Provider reg) {
        for (RecipeHolder<?> h : m.getRecipes()) {
            Recipe<?> r = h.value();
            try {
                Entry e = read(r, reg);
                if (e != null && !e.out.isEmpty() && e.in.stream().anyMatch(i -> !i.isEmpty()) && e.in.stream().allMatch(i -> i.isEmpty() || !i.hasNoItems())) all.add(e);
            } catch (RuntimeException broken) { /* somebody's recipe that can't be read without a real grid: then it can't be ordered */ }
        }
        all.sort(Comparator.comparing(Entry::bench));
        for (Entry e : all) byResult.computeIfAbsent(e.out.getItem(), k -> new ArrayList<>()).add(e);
    }

    @Nullable
    private static Entry read(Recipe<?> r, HolderLookup.Provider reg) {
        if (r instanceof CraftingRecipe c) {
            List<Ingredient> in = c.getIngredients();
            if (c.isSpecial() || in.isEmpty() || in.size() > 9) return null;
            int w = c instanceof ShapedRecipe s ? s.getWidth() : in.size() <= 3 ? in.size() : 3;
            List<Ingredient> grid = new ArrayList<>(in);
            while (grid.size() % w != 0) grid.add(Ingredient.EMPTY);
            return new Entry(Bench.TABLE, r, grid, w, c.getResultItem(reg).copy(), 0);
        }
        if (r instanceof AbstractCookingRecipe c) for (Bench b : Bench.values()) if (b.burns() && b.type() == c.getType()) return new Entry(b, r, List.of(c.getIngredients().get(0)), 1, c.getResultItem(reg).copy(), Math.max(1, c.getCookingTime()));
        if (r instanceof PressingRecipe p && p.getType() == AllRecipeTypes.PRESSING.getType() && !p.getRollableResults().isEmpty() && p.getRollableResults().get(0).getChance() >= 1) return new Entry(Bench.PRESS, r, List.of(p.getIngredients().get(0)), 1, p.getRollableResults().get(0).getStack().copy(), 0);
        return Pots.read(r, reg);
    }

    public List<Entry> making(ItemStack what) {
        List<Entry> l = new ArrayList<>();
        for (Entry e : byResult.getOrDefault(what.getItem(), List.of())) if (ItemStack.isSameItemSameComponents(e.out, what)) l.add(e);
        return l;
    }
}
