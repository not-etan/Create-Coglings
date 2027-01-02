package net.coglings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.data.Couple;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** The two items that Redstone Links of one network share. A Link Antenna and a Throttle Valve learn them from the first Link it is held against. */
public record Channel(ItemStack first, ItemStack second) {
    public static final Codec<Channel> CODEC = RecordCodecBuilder.create(i -> i.group(ItemStack.OPTIONAL_CODEC.fieldOf("first").forGetter(Channel::first), ItemStack.OPTIONAL_CODEC.fieldOf("second").forGetter(Channel::second)).apply(i, Channel::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Channel> STREAM_CODEC = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, Channel::first, ItemStack.OPTIONAL_STREAM_CODEC, Channel::second, Channel::new);

    public Couple<Frequency> key() { return Couple.create(Frequency.of(first), Frequency.of(second)); }

    /** What is in the two slots of the Link, for a tooltip. */
    public Component names() {
        List<Component> l = new ArrayList<>();
        for (ItemStack s : List.of(first, second)) if (!s.isEmpty()) l.add(s.getHoverName());
        return l.isEmpty() ? Component.translatable("create_coglings.antenna.blank") : ComponentUtils.formatList(l, x -> x);
    }

    @Override public boolean equals(Object o) { return o instanceof Channel c && ItemStack.matches(first, c.first) && ItemStack.matches(second, c.second); }
    @Override public int hashCode() { return 31 * ItemStack.hashItemAndComponents(first) + ItemStack.hashItemAndComponents(second); }

    /** Before Create has a look: it would put the upgrade itself into the slot of the Link. */
    public static void onClick(PlayerInteractEvent.RightClickBlock e) {
        ItemStack held = e.getItemStack();
        if (!(Upgrade.of(held) instanceof Upgrade u) || !u.isTuned() || e.getEntity().isSpectator() || !(BlockEntityBehaviour.get(e.getLevel(), e.getPos(), LinkBehaviour.TYPE) instanceof LinkBehaviour link)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (e.getLevel().isClientSide) return;
        Couple<Frequency> key = link.getNetworkKey();
        Channel now = new Channel(key.getFirst().getStack().copyWithCount(key.getFirst().getStack().isEmpty() ? 0 : 1), key.getSecond().getStack().copyWithCount(key.getSecond().getStack().isEmpty() ? 0 : 1));
        held.set(ModRegistry.CHANNEL.get(), now);
        e.getLevel().playSound(null, e.getPos(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.3F, 0.8F);
        e.getEntity().displayClientMessage(Component.translatable("create_coglings.antenna.tuned", now.names()).withStyle(ChatFormatting.GREEN), true);
    }
}
