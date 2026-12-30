package net.coglings.record;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A pressed record. Songs from the game's list show their title by themselves. */
public class RecordItem extends Item {
    public RecordItem(Properties p) { super(p); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        Pressed p = stack.get(Records.MELODY.get());
        if (p == null) return;
        tip.add(Component.translatable("create_coglings.record.organ", p.title()).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("create_coglings.record.where").withStyle(ChatFormatting.DARK_GRAY));
    }
}
