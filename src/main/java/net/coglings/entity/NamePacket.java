package net.coglings.entity;

import net.coglings.Coglings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.StringUtil;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the player has typed so far as a name: a Cogling's on the screen with the looks, or a workplace's on its Job Board. */
public record NamePacket(int menu, String name) implements CustomPacketPayload {
    /** As long as an anvil allows. */
    public static final int LONGEST = 50;
    public static final Type<NamePacket> TYPE = new Type<>(Coglings.id("name"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NamePacket> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, NamePacket::menu, ByteBufCodecs.stringUtf8(LONGEST), NamePacket::name, NamePacket::new);

    @Override public Type<NamePacket> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(TYPE, STREAM_CODEC, NamePacket::handle);
    }

    /** Without anything a name can't have. Empty for no name. */
    public static String clean(String typed) { return StringUtil.filterText(typed).strip(); }

    private static void handle(NamePacket p, IPayloadContext ctx) {
        if (ctx.player().containerMenu instanceof net.coglings.board.JobBoardMenu b && b.containerId == p.menu && !ctx.player().isSpectator()) b.rename(ctx.player(), p.name);
        if (ctx.player().containerMenu instanceof LookMenu m && m.containerId == p.menu && !ctx.player().isSpectator()) m.rename(p.name);
    }
}
