package net.coglings.rack;

import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import net.coglings.Coglings;
import net.coglings.ModRegistry;
import net.coglings.card.PunchCardItem;
import net.createmod.catnip.lang.Lang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Eight Punch Cards, each in its pocket. Both sides know them, so looking at the rack reads the names off it. */
public class CardRackBlockEntity extends SmartBlockEntity implements IHaveHoveringInformation, net.minecraft.world.Clearable {
    private final ItemStackHandler cards = new ItemStackHandler(CardRackBlock.SLOTS) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack s) { return s.getItem() instanceof PunchCardItem; }
        @Override protected void onContentsChanged(int slot) { changed(); }
    };

    public CardRackBlockEntity(BlockPos pos, BlockState state) { super(ModRegistry.CARD_RACK_BE.get(), pos, state); }

    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** Hoppers and funnels may fill and empty it. */
    public ItemStackHandler items() { return cards; }

    public ItemStack card(int slot) { return cards.getStackInSlot(slot); }

    /** The pocket asked for when it is free, otherwise the first free one, or -1. */
    int free(int wish) {
        if (cards.getStackInSlot(wish).isEmpty()) return wish;
        for (int i = 0; i < CardRackBlock.SLOTS; i++) if (cards.getStackInSlot(i).isEmpty()) return i;
        return -1;
    }

    void put(int slot, ItemStack card) { cards.setStackInSlot(slot, card); }

    ItemStack take(int slot) {
        ItemStack card = cards.getStackInSlot(slot);
        cards.setStackInSlot(slot, ItemStack.EMPTY);
        return card;
    }

    private void changed() {
        if (level == null || level.isClientSide) return;
        setChanged();
        BlockState s = getBlockState(), now = s;
        if (!(s.getBlock() instanceof CardRackBlock)) return;
        for (int i = 0; i < CardRackBlock.SLOTS; i++) now = now.setValue(CardRackBlock.CARD[i], !cards.getStackInSlot(i).isEmpty());
        if (now != s) level.setBlockAndUpdate(worldPosition, now);
        level.updateNeighbourForOutputSignal(worldPosition, s.getBlock());
        sendData();
    }

    void scatter() {
        if (level == null) return;
        for (int i = 0; i < CardRackBlock.SLOTS; i++) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), cards.getStackInSlot(i));
    }

    /** Moved with a ship or by a command: the copy has the cards, so nothing falls out of this one. */
    @Override
    public void clearContent() { for (int i = 0; i < CardRackBlock.SLOTS; i++) cards.setStackInSlot(i, ItemStack.EMPTY); }

    @Override
    protected void write(CompoundTag t, HolderLookup.Provider reg, boolean clientPacket) {
        super.write(t, reg, clientPacket);
        t.put("Cards", cards.serializeNBT(reg));
    }

    @Override
    protected void read(CompoundTag t, HolderLookup.Provider reg, boolean clientPacket) {
        super.read(t, reg, clientPacket);
        cards.deserializeNBT(reg, t.getCompound("Cards"));
        if (cards.getSlots() != CardRackBlock.SLOTS) cards.setSize(CardRackBlock.SLOTS);
    }

    /** No goggles needed: the labels are on the cards. */
    @Override
    public boolean addToTooltip(List<Component> tip, boolean sneaking) {
        Lang.builder(Coglings.ID).translate("rack.title").style(ChatFormatting.WHITE).forGoggles(tip);
        boolean any = false;
        for (int i = 0; i < CardRackBlock.SLOTS; i++) {
            ItemStack card = cards.getStackInSlot(i);
            if (card.isEmpty()) continue;
            any = true;
            Lang.builder(Coglings.ID).add(Component.literal((i + 1) + "  ").withStyle(ChatFormatting.DARK_GRAY)).add(PunchCardItem.label(card)).forGoggles(tip, 1);
        }
        if (!any) Lang.builder(Coglings.ID).translate("rack.empty").style(ChatFormatting.GRAY).forGoggles(tip, 1);
        return true;
    }
}
