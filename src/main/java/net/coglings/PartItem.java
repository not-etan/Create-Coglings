package net.coglings;

import com.simibubi.create.AllSoundEvents;
import java.util.List;
import net.coglings.entity.CrewBell;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** An upgrade for Coglings. Its tooltip says what it does with the numbers from the config. */
class PartItem extends Item {
    final Upgrade upgrade;

    PartItem(Upgrade upgrade) {
        super(new Properties().stacksTo(16));
        this.upgrade = upgrade;
    }

    /** A whistle can be blown by a player as well: everyone takes a break, or lines up when they sneak. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (upgrade != Upgrade.WHISTLE) return super.use(level, player, hand);
        player.getCooldowns().addCooldown(this, 20);
        if (level instanceof ServerLevel s && player instanceof ServerPlayer p && !p.isFakePlayer()) {
            AllSoundEvents.WHISTLE_HIGH.playOnServer(s, p.blockPosition(), 0.8F, p.isShiftKeyDown() ? 1.5F : 1.25F);
            CrewBell.whistle(s, p);
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(upgrade.effect().withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable(upgrade.isEquipment() && Upgrade.hasEquipmentSlot() ? "create_coglings.part.slot.equipment" : "create_coglings.part.slot", Upgrade.slots()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
