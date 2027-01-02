package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.StonecutterRecipe;

/** The Mason's Chisel: everything that comes out of one whole block in a stonecutter, and for a carpenter what is made of nothing but planks. */
final class Cuts {
    /** So many of one thing make so many of another. */
    record Cut(Ingredient of, int in, int out, boolean wood, boolean back, Item makes) {}

    @Nullable private static RecipeManager madeOf;
    private static final Map<Item, List<Cut>> CUTS = new HashMap<>();

    private Cuts() {}

    private static synchronized Map<Item, List<Cut>> all(ServerLevel level) {
        RecipeManager recipes = level.getRecipeManager();
        int size = recipes.getRecipes().size();
        if (madeOf == recipes && made == size) return CUTS;
        madeOf = recipes;
        made = size;
        CUTS.clear();
        for (RecipeHolder<StonecutterRecipe> h : recipes.getAllRecipesFor(RecipeType.STONECUTTING)) {
            ItemStack out = h.value().getResultItem(level.registryAccess());
            if (out.isEmpty() || h.value().getIngredients().isEmpty()) continue;
            Ingredient in = h.value().getIngredients().get(0);
            CUTS.computeIfAbsent(out.getItem(), k -> new ArrayList<>()).add(new Cut(in, 1, out.getCount(), false, false, out.getItem()));
            if (out.is(ItemTags.SLABS) || out.is(ItemTags.STAIRS) || out.is(ItemTags.WALLS)) for (ItemStack whole : in.getItems()) if (!whole.is(ItemTags.SLABS) && !whole.is(ItemTags.STAIRS) && !whole.is(ItemTags.WALLS) && isOwn(whole, out)) CUTS.computeIfAbsent(whole.getItem(), k -> new ArrayList<>()).add(new Cut(Ingredient.of(out.getItem()), out.getCount(), 1, false, true, whole.getItem()));
        }
        for (RecipeHolder<CraftingRecipe> h : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack out = h.value().getResultItem(level.registryAccess());
            if (out.isEmpty() || h.value().isSpecial() || !(out.getItem() instanceof net.minecraft.world.item.BlockItem)) continue;
            Ingredient in = null;
            int n = 0;
            for (Ingredient i : h.value().getIngredients()) {
                if (i.isEmpty()) continue;
                ItemStack[] of = i.getItems();
                if (of.length != 1 || !of[0].is(ItemTags.PLANKS) || in != null && !in.getItems()[0].is(of[0].getItem())) {
                    n = -1;
                    break;
                }
                in = i;
                n++;
            }
            if (n > 0) CUTS.computeIfAbsent(out.getItem(), k -> new ArrayList<>()).add(new Cut(in, n, out.getCount(), true, false, out.getItem()));
        }
        return CUTS;
    }

    private static int made;

    /** Cobblestone comes back from cobblestone stairs, and not stone from stone brick stairs: only what has the same name goes back. */
    private static boolean isOwn(ItemStack whole, ItemStack shape) {
        String a = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(whole.getItem()).getPath(), b = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(shape.getItem()).getPath();
        String stem = a.endsWith("s") ? a.substring(0, a.length() - 1) : a.endsWith("_block") ? a.substring(0, a.length() - 6) : a;
        return b.equals(stem + "_slab") || b.equals(stem + "_stairs") || b.equals(stem + "_wall");
    }

    /** What this could be cut from, with what there is. */
    @Nullable
    static Cut of(Cogling c, ServerLevel level, Item what, Supply supply) {
        if (!c.is(Specialty.MASON_CHISEL)) return null;
        for (Cut k : all(level).getOrDefault(what, List.of())) {
            if (k.wood && !c.knows(Talent.CARPENTER) || k.back && !c.knows(Talent.SECOND_CUT)) continue;
            if (supply.held(k.of) >= k.in || supply.most(k.of) >= k.in) return k;
        }
        if (c.knows(Talent.SECOND_CUT)) for (Cut k : all(level).getOrDefault(what, List.of())) if (!k.back && !k.wood) for (ItemStack whole : k.of.getItems()) // first back into a whole block, then into what it needs
            for (Cut b : all(level).getOrDefault(whole.getItem(), List.of())) if (b.back && !b.of.test(new ItemStack(what)) && (supply.held(b.of) >= b.in || supply.most(b.of) >= b.in)) return b;
        return null;
    }

    /** The stairs that go with a whole block, if it can cut those. */
    @Nullable
    static Item stairs(Cogling c, ServerLevel level, Item block) {
        if (!c.is(Specialty.MASON_CHISEL)) return null;
        ItemStack one = new ItemStack(block);
        for (Map.Entry<Item, List<Cut>> e : all(level).entrySet()) if (new ItemStack(e.getKey()).is(ItemTags.STAIRS)) for (Cut k : e.getValue()) if (!k.back && (!k.wood || c.knows(Talent.CARPENTER)) && k.of.test(one) && (k.wood || isOwn(one, new ItemStack(e.getKey())))) return e.getKey();
        return null;
    }
}
