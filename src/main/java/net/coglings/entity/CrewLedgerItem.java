package net.coglings.entity;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A book with one line for each Cogling its reader owns. It holds nothing itself: the lines are the server's {@link Roster}. */
public class CrewLedgerItem extends Item {
    /** Set by the side that has a screen. */
    public static Runnable open = () -> {};

    public CrewLedgerItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) open.run();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
