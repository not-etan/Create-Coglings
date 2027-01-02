package net.coglings.board;

import net.coglings.ModRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** The cards on a Job Board and how many hands each one asks for. A button is two numbers in one: which card, and fewer or more. */
public class JobBoardMenu extends AbstractContainerMenu {
    public static final int ROW = 19, TOP = 17, CARD_X = 8, INV_X = 8, INV_Y = TOP + JobBoardBlockEntity.SLOTS * ROW + 14;
    private final JobBoardBlockEntity board;
    private final ContainerData data;

    /** On the side that only looks. */
    public JobBoardMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof JobBoardBlockEntity b ? b : null, new ItemStackHandler(JobBoardBlockEntity.SLOTS) {
            @Override public int getSlotLimit(int slot) { return 1; }
            @Override public boolean isItemValid(int slot, ItemStack s) { return JobBoardBlockEntity.refusal(s) == null; }
        }, new SimpleContainerData(4 * JobBoardBlockEntity.SLOTS));
    }

    JobBoardMenu(int id, Inventory inv, JobBoardBlockEntity board) {
        this(id, inv, board, board.cards, board.data);
    }

    private JobBoardMenu(int id, Inventory inv, JobBoardBlockEntity board, IItemHandler cards, ContainerData data) {
        super(ModRegistry.JOB_BOARD_MENU.get(), id);
        this.board = board;
        this.data = data;
        for (int i = 0; i < JobBoardBlockEntity.SLOTS; i++) addSlot(new SlotItemHandler(cards, i, CARD_X, TOP + i * ROW + 1));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(inv, 9 + row * 9 + col, INV_X + col * 18, INV_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, INV_X + col * 18, INV_Y + 58));
        addDataSlots(data);
    }

    public int wanted(int slot) { return data.get(slot); }
    public int taken(int slot) { return data.get(JobBoardBlockEntity.SLOTS + slot); }

    public int shift(int slot) { return data.get(2 * JobBoardBlockEntity.SLOTS + slot); }
    /** How many do it in their spare time. */
    public int helpers(int slot) { return data.get(3 * JobBoardBlockEntity.SLOTS + slot); }
    public String name() { return board == null ? "" : board.name(); }

    public void rename(Player p, String typed) {
        if (stillValid(p)) board.rename(typed);
    }

    /** From here on the buttons change the shift of a card. */
    public static final int SHIFTS = 2 * JobBoardBlockEntity.SLOTS;

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (board == null || id < 0 || id >= 3 * JobBoardBlockEntity.SLOTS || !stillValid(p)) return false;
        if (id >= SHIFTS) board.turnShift(id - SHIFTS);
        else board.want(id / 2, id % 2 == 0 ? -1 : 1);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack in = slot.getItem(), was = in.copy();
        int n = JobBoardBlockEntity.SLOTS;
        if (index < n ? !moveItemStackTo(in, n, slots.size(), true) : !moveItemStackTo(in, 0, n, false)) return ItemStack.EMPTY;
        if (in.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return was;
    }

    @Override
    public boolean stillValid(Player p) {
        return board != null && !board.isRemoved() && board.mayUse(p) && p.distanceToSqr(board.getBlockPos().getX() + 0.5, board.getBlockPos().getY() + 0.5, board.getBlockPos().getZ() + 0.5) <= 64;
    }
}
