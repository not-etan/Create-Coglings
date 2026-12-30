package net.coglings.card;

import net.coglings.Coglings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** An item dragged from a recipe viewer onto the card's filter slot. Everything else on the card goes through vanilla's own packets. */
public record FilterPacket(int menu, ItemStack filter) implements CustomPacketPayload {
    public static final Type<FilterPacket> TYPE = new Type<>(Coglings.id("filter"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FilterPacket> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, FilterPacket::menu, ItemStack.OPTIONAL_STREAM_CODEC, FilterPacket::filter, FilterPacket::new);
    static final int MAX_SIZE = 8192;

    @Override public Type<FilterPacket> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(TYPE, STREAM_CODEC, FilterPacket::handle);
    }

    private static void handle(FilterPacket p, IPayloadContext ctx) {
        if (!(ctx.player().containerMenu instanceof PunchCardMenu m) || m.containerId != p.menu || !m.stillValid(ctx.player())) return;
        ItemStack s = p.filter;
        // nobody has held this item, so it could carry anything
        if (!s.isEmpty() && s.saveOptional(ctx.player().registryAccess()).sizeInBytes() > MAX_SIZE) s = new ItemStack(s.getItem());
        m.setFilter(s);
    }
}
