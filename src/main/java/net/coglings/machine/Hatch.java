package net.coglings.machine;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.itemHatch.ItemHatchBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.entity.Flow;
import net.coglings.entity.ItemPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A hatch hangs on a container and hands on what a player holds, and it refuses the hands of machines. For a card it is a way into the container behind it:
 * the mark, and the place to stand, stay at the hatch, what goes in and out belongs to the block it hangs on. The filter on the hatch counts for Coglings, too.
 * Another mod's hatch only needs a line in one of the two tags, as long as its state faces the container.
 */
public record Hatch(BlockPos behind, Direction side, boolean items, boolean fluids, @Nullable FilteringBehaviour filter) {
    public static final TagKey<Block> ITEMS = TagKey.create(Registries.BLOCK, Coglings.id("item_hatches")), FLUIDS = TagKey.create(Registries.BLOCK, Coglings.id("fluid_hatches"));

    @Nullable
    public static Hatch at(Level level, BlockPos pos) { return at(level, pos, level.getBlockState(pos)); }

    @Nullable
    public static Hatch at(Level level, BlockPos pos, BlockState state) {
        boolean items = state.is(ITEMS), fluids = state.is(FLUIDS);
        if (!items && !fluids) return null;
        Direction to = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING) : null;
        if (to == null) return null;
        FilteringBehaviour filter = null; // not asked for by its type: the Experience Hatch has one of its own
        if (level.getBlockEntity(pos) instanceof SmartBlockEntity be) for (var b : be.getAllBehaviours()) if (b instanceof FilteringBehaviour f) filter = f;
        return new Hatch(pos.relative(to), to.getOpposite(), items, fluids, filter);
    }

    /** Where the storage of a marked block really is, the same for both halves of a large chest. */
    public static BlockPos place(Level level, BlockPos pos) {
        BlockPos p = at(level, pos) instanceof Hatch h ? h.behind : pos;
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof ChestBlock) || s.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return p;
        BlockPos half = p.relative(ChestBlock.getConnectedDirection(s));
        return p.compareTo(half) < 0 ? p : half;
    }

    /** Its container has been taken away. */
    public static boolean isBare(Level level, BlockPos pos) { return at(level, pos) instanceof Hatch h && level.getBlockState(h.behind).isAir(); }

    private boolean isOnHatch(Level level) { return at(level, behind) != null; }

    /** The container's items, as far as the hatch lets them through. */
    @Nullable
    public IItemHandler items(Level level, boolean anySide) {
        IItemHandler h = items && !isOnHatch(level) ? ItemPort.handler(level, behind, side, anySide) : null;
        return h == null ? null : new Items(h, filter);
    }

    /** The same for a fluid. "out" looks for a side that gives something. */
    @Nullable
    public IFluidHandler fluids(Level level, boolean out) {
        IFluidHandler h = !fluids || isOnHatch(level) ? null : out ? Flow.source(level, behind, side) : Flow.fluids(level, behind, side);
        return h == null ? null : new Fluids(h, filter == null ? f -> true : Experience.of(filter) instanceof Predicate<FluidStack> own ? own : f -> filter.getFilter().isEmpty() || filter.test(f));
    }

    /** It opens and closes the way it does for a player. */
    public static void swing(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof ItemHatchBlock) || s.getValue(ItemHatchBlock.OPEN)) return;
        level.setBlockAndUpdate(pos, s.setValue(ItemHatchBlock.OPEN, true));
        level.scheduleTick(pos, s.getBlock(), 10);
        AllSoundEvents.ITEM_HATCH.playOnServer(level, pos);
    }

    public record Items(IItemHandler inner, @Nullable FilteringBehaviour filter) implements IItemHandler {
        private boolean passes(ItemStack s) { return !s.isEmpty() && (filter == null || filter.getFilter().isEmpty() || filter.test(s)); }

        @Override public int getSlots() { return inner.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return inner.getStackInSlot(slot); }
        @Override public int getSlotLimit(int slot) { return inner.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack s) { return passes(s) && inner.isItemValid(slot, s); }

        @Override
        public ItemStack insertItem(int slot, ItemStack s, boolean simulate) {
            return passes(s) && (s.getItem().canFitInsideContainerItems() || PackageItem.isPackage(s)) ? inner.insertItem(slot, s, simulate) : s;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack seen = inner.extractItem(slot, amount, true);
            return !passes(seen) ? ItemStack.EMPTY : simulate ? seen : inner.extractItem(slot, amount, false);
        }
    }

    public record Fluids(IFluidHandler inner, Predicate<FluidStack> passes) implements IFluidHandler {
        private boolean passes(FluidStack f) { return !f.isEmpty() && passes.test(f); }

        @Override public int getTanks() { return inner.getTanks(); }
        @Override public FluidStack getFluidInTank(int tank) { return passes(inner.getFluidInTank(tank)) ? inner.getFluidInTank(tank) : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return inner.getTankCapacity(tank); }
        @Override public boolean isFluidValid(int tank, FluidStack f) { return passes(f) && inner.isFluidValid(tank, f); }
        @Override public int fill(FluidStack f, FluidAction action) { return passes(f) ? inner.fill(f, action) : 0; }
        @Override public FluidStack drain(FluidStack f, FluidAction action) { return passes(f) ? inner.drain(f, action) : FluidStack.EMPTY; }
        @Override public FluidStack drain(int most, FluidAction action) { return passes(inner.drain(most, FluidAction.SIMULATE)) ? inner.drain(most, action) : FluidStack.EMPTY; }
    }
}
