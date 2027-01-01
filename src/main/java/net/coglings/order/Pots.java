package net.coglings.order;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.order.Cookbook.Bench;
import net.coglings.order.Cookbook.Entry;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Farmer's Delight's Cooking Pot, for those who have it. Everything goes by name, so nothing here needs the other mod to be there. */
public final class Pots {
    private Pots() {}

    /** Ingredients come first, then the finished meal, then what it is served in, then the served meal. */
    public static final int INPUTS = 6, MEAL = 6, DISH = 7, OUT = 8;
    private static final ResourceLocation POT = ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking_pot"), COOKING = ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking");

    static boolean is(@Nullable BlockEntity be) { return be != null && POT.equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())) && inventory(be) != null; }
    @Nullable static RecipeType<?> type() { return BuiltInRegistries.RECIPE_TYPE.getOptional(COOKING).orElse(null); }

    @Nullable
    public static ItemStackHandler inventory(@Nullable BlockEntity be) { return be != null && ask(be, "getInventory") instanceof ItemStackHandler h && h.getSlots() > OUT ? h : null; }

    static boolean isHot(@Nullable BlockEntity be) { return be != null && Boolean.TRUE.equals(ask(be, "isHeated")); }

    /** What goes in, and after that a bowl (or the like) for each portion. */
    @Nullable
    static Entry read(Recipe<?> r, HolderLookup.Provider reg) {
        if (r.getType() != type() || r.getIngredients().size() > INPUTS) return null;
        List<Ingredient> in = new ArrayList<>(r.getIngredients());
        ItemStack out = r.getResultItem(reg).copy();
        if (ask(r, "getOutputContainer") instanceof ItemStack dish && !dish.isEmpty()) for (int i = 0; i < out.getCount(); i++) in.add(Ingredient.of(dish.getItem()));
        return in.isEmpty() ? null : new Entry(Bench.POT, r, in, in.size(), out, 0);
    }

    @Nullable
    private static Object ask(Object who, String what) {
        try { return who.getClass().getMethod(what).invoke(who); }
        catch (ReflectiveOperationException another) { return null; } // a version that does it differently
    }
}
