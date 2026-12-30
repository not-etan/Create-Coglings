package net.coglings.entity;

import net.coglings.Coglings;
import net.coglings.card.PunchCardMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.StringUtil;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the player has typed so far as a Cogling's name, on the screen with the looks or on a Punch Card. */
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
        var open = ctx.player().containerMenu;
        if (open.containerId != p.menu || ctx.player().isSpectator()) return;
        if (open instanceof LookMenu m) m.rename(p.name);
        else if (open instanceof PunchCardMenu m) m.rename(p.name);
    }
}
