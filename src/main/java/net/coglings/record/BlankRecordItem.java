package net.coglings.record;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Right-click to choose what is pressed onto it. */
public class BlankRecordItem extends Item {
    public BlankRecordItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(held);
        if (!level.isClientSide) RecordMenu.open(player);
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }
}
