package net.coglings.entity;

import net.minecraft.world.level.block.state.BlockState;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import java.util.Map;
import java.util.function.Consumer;
import net.coglings.card.HandFed;
import net.coglings.card.WorkPoint;
import net.coglings.machine.Hatch;
import net.coglings.machine.Touch;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import javax.annotation.Nullable;

/**
 * One way in and out of a block. Anything a Mechanical Arm can use is handled by the arm's own rules (so addons that support arms
 * support Coglings too); everything else goes through the standard item capability that nearly every mod's storage offers.
 */
public sealed interface ItemPort {
    int slots();
    ItemStack peek(int slot, int amount);
    ItemStack take(int slot, int amount);
    /** What is in there, also where nothing can be taken out again. */
    default ItemStack look(int slot) { return peek(slot, Integer.MAX_VALUE); }
    /** Returns what did not fit. May return a different item, such as the empty bucket from a fuelled Blaze Burner. */
    ItemStack insert(ItemStack stack, boolean simulate);
    /** The same for real, for machines that take one piece of a pile and give something else back for it: what comes back goes to the receiver. */
    default ItemStack insert(ItemStack stack, Consumer<ItemStack> back) { return insert(stack, false); }
    /** The storage itself, to tell whether two marks lead to the same one. */
    default Object store() { return this; }

    /** Things that look like storage but give nothing back, such as treasure that is rolled for each player. */
    net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> NOT_STORAGE = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, net.coglings.Coglings.id("not_storage"));

    @Nullable
    static IItemHandler handler(Level level, BlockPos pos, Direction side) { return handler(level, pos, side, true); }

    /** The clicked side first, then no side in particular, then all others: some storages only answer to one of them. */
    @Nullable
    static IItemHandler handler(Level level, BlockPos pos, Direction side, boolean anySide) {
        if (Hatch.at(level, pos) instanceof Hatch hatch) return hatch.items(level, anySide);
        if (level.getBlockState(pos).is(NOT_STORAGE)) return null;
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        if (h == null) h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (h == null && anySide) for (Direction d : Direction.values()) if (h == null && d != side) h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, d);
        if (h == null) h = chest(level, pos, side);
        return h != null || !hasRoom(level, pos) ? h : parked(level, pos);
    }

    /** Some furniture only knows the game's own way, the one that hoppers use. */
    @Nullable
    private static IItemHandler chest(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof net.minecraft.world.WorldlyContainerHolder holder) return new SidedInvWrapper(holder.getContainer(state, level, pos), side);
        if (state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock chest && net.minecraft.world.level.block.ChestBlock.getContainer(chest, state, level, pos, true) instanceof Container whole) return new InvWrapper(whole);
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof WorldlyContainer w ? new SidedInvWrapper(w, side) : be instanceof Container c && c.getContainerSize() > 0 ? new InvWrapper(c) : null;
    }

    private static boolean hasRoom(Level level, BlockPos pos) { return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); }

    /** A chest minecart on a marked rail, a chest boat at a marked landing: whichever is there at the moment. */
    @Nullable
    private static IItemHandler parked(Level level, BlockPos pos) {
        for (Entity e : level.getEntities((Entity) null, new AABB(pos), e -> e.isAlive() && !(e instanceof LivingEntity) && !(e instanceof ItemEntity) && e.getDeltaMovement().lengthSqr() < 1e-3)) {
            IItemHandler h = e.getCapability(Capabilities.ItemHandler.ENTITY_AUTOMATION, null);
            if (h != null) return h;
            if (e instanceof WorldlyContainer w) return new SidedInvWrapper(w, Direction.UP);
            if (e instanceof Container c && c.getContainerSize() > 0) return new InvWrapper(c);
        }
        return null;
    }

    /** Pours oil into an engine and the like, one at a time. It can't be asked beforehand, so a refusal is remembered for a while. */
    record Hand(Cogling c, WorkPoint at, HandFed what, Map<BlockPos, Long> refused) implements ItemPort {
        private static final int ASK_AGAIN = 100;

        @Override public int slots() { return 0; }
        @Override public ItemStack peek(int slot, int amount) { return ItemStack.EMPTY; }
        @Override public ItemStack take(int slot, int amount) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insert(ItemStack stack, boolean simulate) {
            if (!simulate) return insert(stack, c::spawnAtLocation);
            boolean fits = !stack.isEmpty() && what.items().contains(stack.getItemHolder()) && refused.getOrDefault(at.pos(), 0L) <= c.level().getGameTime() && what.isDue(c.level().getBlockState(at.pos()));
            return fits ? stack.copyWithCount(stack.getCount() - 1) : stack.copy();
        }

        @Override
        public ItemStack insert(ItemStack stack, Consumer<ItemStack> back) {
            if (insert(stack, true).getCount() == stack.getCount()) return stack.copy();
            FakePlayer hands = c.hands();
            ItemStack one = stack.copyWithCount(1);
            Touch.Used used = Touch.use((ServerLevel) c.level(), at.pos(), at.side(), one.copy(), hands, what.property().isPresent());
            for (int i = 0; i < hands.getInventory().getContainerSize(); i++) {
                ItemStack got = hands.getInventory().removeItemNoUpdate(i);
                if (!got.isEmpty()) back.accept(got);
            }
            if (!used.worked()) {
                refused.put(at.pos().immutable(), c.level().getGameTime() + ASK_AGAIN);
                return stack.copy();
            }
            if (!used.left().isEmpty()) {
                if (stack.getCount() == 1) return used.left(); // half a can is still a can
                back.accept(used.left());
            }
            return stack.copyWithCount(stack.getCount() - 1);
        }
    }

    /** An engine's fuel, for engines that only offer it in their own window. Nothing is taken out again, but for the empty bucket that would be in the way. */
    record Fuel(Container slot) implements ItemPort {
        private static boolean burns(ItemStack s) { return s.getBurnTime(null) > 0; }

        @Override public int slots() { return 1; }
        @Override public ItemStack peek(int at, int amount) { return slot.getItem(0).copyWithCount(Math.min(amount, slot.getItem(0).getCount())); }
        @Override public ItemStack take(int at, int amount) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insert(ItemStack stack, boolean simulate) {
            ItemStack in = slot.getItem(0);
            int there = burns(in) ? in.getCount() : 0, n = Math.min(stack.getCount(), Math.min(stack.getMaxStackSize(), slot.getMaxStackSize()) - there);
            boolean blocked = !in.isEmpty() && !ItemStack.isSameItemSameComponents(in, stack) && !(simulate && there == 0);
            if (n <= 0 || blocked || !burns(stack)) return stack.copy();
            if (!simulate) slot.setItem(0, stack.copyWithCount(there + n));
            return stack.copyWithCount(stack.getCount() - n);
        }

        @Override
        public ItemStack insert(ItemStack stack, Consumer<ItemStack> back) {
            ItemStack in = slot.getItem(0);
            if (!in.isEmpty() && !burns(in) && burns(stack)) {
                slot.setItem(0, ItemStack.EMPTY);
                back.accept(in);
            }
            return insert(stack, false);
        }
    }

    record Storage(IItemHandler handler) implements ItemPort {
        @Override public Object store() { return handler instanceof Hatch.Items h ? h.inner() : handler; }
        @Override public int slots() { return handler.getSlots(); }
        @Override public ItemStack peek(int slot, int amount) { return slot < handler.getSlots() ? handler.extractItem(slot, amount, true) : ItemStack.EMPTY; }
        @Override public ItemStack look(int slot) { return slot < handler.getSlots() ? handler.getStackInSlot(slot) : ItemStack.EMPTY; }
        @Override public ItemStack take(int slot, int amount) { return slot < handler.getSlots() ? handler.extractItem(slot, amount, false) : ItemStack.EMPTY; }
        @Override public ItemStack insert(ItemStack stack, boolean simulate) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(handler, stack.copy(), simulate);
            return rest.getCount() < stack.getCount() ? rest : ItemHandlerHelper.insertItem(handler, stack.copy(), simulate); // some show no empty slot and still take it, in any
        }
    }

    record Arm(ArmInteractionPoint point, ArmBlockEntity proxy) implements ItemPort {
        @Override public int slots() { return point.getSlotCount(proxy); }
        @Override public ItemStack peek(int slot, int amount) { return point.extract(proxy, slot, amount, true); }
        @Override public ItemStack take(int slot, int amount) { return point.extract(proxy, slot, amount, false); }

        /** Given a whole pile, such a machine would throw the empty bottle or battery on the floor. */
        @Override
        public ItemStack insert(ItemStack stack, Consumer<ItemStack> back) {
            if (stack.getCount() > 1) {
                ItemStack rest = point.insert(proxy, stack.copy(), true);
                // a big cannon takes one shell and hands back the spent cartridge, without a word about the other shells
                boolean swaps = !rest.isEmpty() && !ItemStack.isSameItemSameComponents(rest, stack);
                if (swaps || rest.getCount() == stack.getCount() - 1 && ItemStack.isSameItemSameComponents(rest, stack)) {
                    ItemStack one = stack.copyWithCount(1), got = point.insert(proxy, one.copy(), false);
                    if (ItemStack.matches(one, got)) return stack.copy();
                    if (!got.isEmpty()) back.accept(got);
                    return stack.copyWithCount(stack.getCount() - 1);
                }
            }
            return insert(stack, false);
        }

        @Override
        public ItemStack insert(ItemStack stack, boolean simulate) {
            if (stack.getCount() > 1 && point.getLevel().getBlockState(point.getPos()).getBlock() instanceof BlazeBurnerBlock) {
                // one piece of fuel at a time, or the burner throws the empty bucket on the floor
                ItemStack one = stack.copyWithCount(1), rest = point.insert(proxy, one.copy(), simulate);
                return ItemStack.matches(one, rest) || !rest.isEmpty() ? stack.copy() : stack.copyWithCount(stack.getCount() - 1);
            }
            return point.insert(proxy, stack.copy(), simulate);
        }
    }
}
