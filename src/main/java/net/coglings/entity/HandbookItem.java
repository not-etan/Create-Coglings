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

    private static final String GIVEN = "create_coglings:handbook";

    /** Whoever gets their first Cogling gets the book with it. */
    public static void given(AdvancementEvent.AdvancementEarnEvent e) {
        if (!e.getAdvancement().id().equals(Coglings.id("root"))) return;
        give(e.getEntity());
    }

    /** One book for each player, whichever way they come by their first Cogling. Not into the hand: with that empty they wind it. */
    static void give(Player p) {
        var kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (kept.getBoolean(GIVEN) || !CoglingsConfig.get(CoglingsConfig.GIVE_HANDBOOK)) return;
        kept.putBoolean(GIVEN, true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        ItemStack book = new ItemStack(ModRegistry.HANDBOOK.get());
        var bag = p.getInventory();
        for (int i = 0; i < bag.items.size(); i++)
            if (i != bag.selected && bag.items.get(i).isEmpty()) {
                bag.setItem(i, book);
                return;
            }
        bag.placeItemBackInInventory(book);
    }
}
