package net.coglings.order;

import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Orders from a stock network of Create's, from anywhere. It is told which one by a click on any of its links, tickers or requesters. */
public class OrderPadItem extends Item {
    /** Set by the side that has a screen. */
    public static Runnable open = () -> {};

    public OrderPadItem(Properties p) {
        super(p);
    }

    @Nullable public static UUID network(ItemStack s) { return s.get(ModRegistry.NETWORK.get()); }

    /** The one a player has in their hands. */
    public static ItemStack held(Player p) {
        for (InteractionHand h : InteractionHand.values()) if (p.getItemInHand(h).getItem() instanceof OrderPadItem) return p.getItemInHand(h);
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player p = ctx.getPlayer();
        LogisticallyLinkedBehaviour link = BlockEntityBehaviour.get(ctx.getLevel(), ctx.getClickedPos(), LogisticallyLinkedBehaviour.TYPE);
        if (p == null || link == null) return InteractionResult.PASS;
        if (!ctx.getLevel().isClientSide && link.mayInteractMessage(p)) {
            ctx.getItemInHand().set(ModRegistry.NETWORK.get(), link.freqId);
            p.displayClientMessage(Component.translatable("create_coglings.order.linked").withStyle(ChatFormatting.GREEN), true);
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (network(s) == null) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("create_coglings.order.not_linked").withStyle(ChatFormatting.GOLD), true);
            return InteractionResultHolder.fail(s);
        }
        if (level.isClientSide) open.run();
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override public boolean isFoil(ItemStack s) { return network(s) != null; }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        for (Stocked.Thing t : Stocked.of(s)) tip.add(Component.translatable("create_coglings.order.keeps", t.count(), t.what().getHoverName()).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable(network(s) == null ? "create_coglings.order.unlinked" : "create_coglings.order.is_linked").withStyle(network(s) == null ? ChatFormatting.GRAY : ChatFormatting.GOLD));
    }
}
