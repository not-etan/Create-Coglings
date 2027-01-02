package net.coglings.entity;

import java.util.function.Consumer;
import net.coglings.CoglingsConfig;
import net.coglings.Coglings;
import net.coglings.ModRegistry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;

/** The guide to everything in this mod. Held out to a Cogling, it opens at the page that one needs. */
public class HandbookItem extends Item {
    /** Set by the side that has a screen. */
    public static Runnable open = () -> {};
    public static Consumer<Cogling> ask = c -> {};

    public HandbookItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) open.run();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    /** Whoever gets their first Cogling gets the book with it, once: an advancement is only earned once. */
    public static void given(AdvancementEvent.AdvancementEarnEvent e) {
        if (!e.getAdvancement().id().equals(Coglings.id("root")) || !CoglingsConfig.get(CoglingsConfig.GIVE_HANDBOOK)) return;
        ItemStack book = new ItemStack(ModRegistry.HANDBOOK.get());
        if (!e.getEntity().getInventory().contains(book)) e.getEntity().getInventory().placeItemBackInInventory(book);
    }
}
