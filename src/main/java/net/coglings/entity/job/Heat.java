package net.coglings.entity.job;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.AllTags.AllItemTags;
import com.simibubi.create.api.registry.CreateDataMaps;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/** What a Thermometer tells a stoker: whether a Blaze Burner has anything to heat, and whether that takes a Blaze Cake. */
final class Heat {
    private static final int ALL = 2;
    private static WeakReference<RecipeManager> read = new WeakReference<>(null);
    private static List<ProcessingRecipe<?, ?>> hot = List.of();

    private Heat() {}

    /** All recipes for a heated basin. Put together once, and again after the data packs were reloaded. */
    private static List<ProcessingRecipe<?, ?>> recipes(Level level) {
        RecipeManager now = level.getRecipeManager();
        if (read.get() == now) return hot;
        List<ProcessingRecipe<?, ?>> l = new ArrayList<>();
        for (AllRecipeTypes t : new AllRecipeTypes[] {AllRecipeTypes.MIXING, AllRecipeTypes.COMPACTING}) {
            RecipeType<?> type = t.getType();
            for (RecipeHolder<?> h : now.getRecipes()) if (h.value().getType() == type && h.value() instanceof ProcessingRecipe<?, ?> r && r.getRequiredHeat() != HeatCondition.NONE) l.add(r);
        }
        read = new WeakReference<>(now);
        return hot = l;
    }

    /** Whether this burner could use this fuel now. Anything that isn't a burner under a basin or a boiler is none of its business. */
    static boolean wants(Cogling c, List<WorkPoint> burners, WorkPoint p, ItemStack fuel) {
        Level level = c.level();
        if (!isBurner(level, p.pos())) return true;
        boolean special = fuel.getItemHolder().getData(CreateDataMaps.SUPERHEATED_BLAZE_BURNER_FUELS) != null || AllItemTags.BLAZE_BURNER_FUEL_SPECIAL.matches(fuel);
        if (level.getBlockEntity(p.pos().above()) instanceof BasinBlockEntity basin) return basin(level, basin, special);
        if (!(level.getBlockEntity(p.pos().above()) instanceof FluidTankBlockEntity)) return true;
        return special ? c.knows(Talent.HOT_SPOT) && isShort(level, burners, p) : !c.knows(Talent.STEAM_SENSE) || boiler(level, burners, p);
    }

    static boolean isBurner(Level level, BlockPos pos) { return level.getBlockEntity(pos) instanceof BlazeBurnerBlockEntity; }

    private static boolean basin(Level level, BasinBlockEntity basin, boolean special) {
        for (ProcessingRecipe<?, ?> r : recipes(level)) {
            if ((r.getRequiredHeat() == HeatCondition.SUPERHEATED) != special || !makes(basin, r)) continue;
            int there = there(basin, r);
            if (special ? there == ALL : there > 0) return true; // a cake is too dear to light it ahead of time
        }
        return false;
    }

    private static boolean makes(BasinBlockEntity basin, ProcessingRecipe<?, ?> r) {
        if (basin.getFilter() == null || basin.getFilter().getFilter().isEmpty()) return true;
        for (ItemStack s : r.getRollableResultsAsItemStacks()) if (basin.getFilter().test(s)) return true;
        for (var f : r.getFluidResults()) if (basin.getFilter().test(f)) return true;
        return false;
    }

    /** How much of what it takes lies in the basin: 0 nothing, 1 something, ALL. */
    private static int there(BasinBlockEntity basin, ProcessingRecipe<?, ?> r) {
        var items = basin.getInputInventory();
        int[] left = new int[items.getSlots()];
        for (int i = 0; i < left.length; i++) left[i] = items.getStackInSlot(i).getCount();
        int found = 0, all = 0;
        for (Ingredient in : r.getIngredients()) {
            all++;
            for (int i = 0; i < left.length; i++) if (left[i] > 0 && in.test(items.getStackInSlot(i))) {
                left[i]--;
                found++;
                break;
            }
        }
        var tank = basin.inputTank.getCapability();
        for (SizedFluidIngredient in : r.getFluidIngredients()) {
            all++;
            for (int i = 0; i < tank.getTanks(); i++) if (in.test(tank.getFluidInTank(i))) {
                found++;
                break;
            }
        }
        return found == 0 ? 0 : found == all ? ALL : 1;
    }

    /** All the burners on the card are lit under this boiler, and it still has more engines than that is enough for. */
    private static boolean isShort(Level level, List<WorkPoint> burners, WorkPoint p) {
        if (!(level.getBlockEntity(p.pos().above()) instanceof FluidTankBlockEntity t) || t.getControllerBE() == null) return false;
        FluidTankBlockEntity whole = t.getControllerBE();
        int heat = 0;
        for (WorkPoint b : burners) {
            BlockPos over = b.pos().above();
            if (!level.isLoaded(over) || !isBurner(level, b.pos()) || !(level.getBlockEntity(over) instanceof FluidTankBlockEntity o) || o.getControllerBE() != whole) continue;
            BlazeBurnerBlock.HeatLevel h = BlazeBurnerBlock.getHeatLevelOf(level.getBlockState(b.pos()));
            if (!h.isAtLeast(BlazeBurnerBlock.HeatLevel.FADING)) return false;
            heat += h == BlazeBurnerBlock.HeatLevel.SEETHING ? 2 : 1;
        }
        return heat < whole.boiler.attachedEngines;
    }

    /** One burner for each engine, those that come first on the card. */
    private static boolean boiler(Level level, List<WorkPoint> burners, WorkPoint p) {
        if (!(level.getBlockEntity(p.pos().above()) instanceof FluidTankBlockEntity t) || t.getControllerBE() == null) return true;
        FluidTankBlockEntity whole = t.getControllerBE();
        int before = 0;
        for (WorkPoint b : burners) {
            if (b.equals(p)) break;
            BlockPos over = b.pos().above();
            if (level.isLoaded(over) && level.getBlockEntity(b.pos()) instanceof BlazeBurnerBlockEntity && level.getBlockEntity(over) instanceof FluidTankBlockEntity o && o.getControllerBE() == whole) before++;
        }
        return before < whole.boiler.attachedEngines;
    }
}
