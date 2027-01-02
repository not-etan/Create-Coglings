package net.coglings.entity;

import net.coglings.Build;
import net.coglings.Coglings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The parts and colours the player has put together on the screen with the looks. */
public record BuildPacket(int menu, Build build) implements CustomPacketPayload {
    public static final Type<BuildPacket> TYPE = new Type<>(Coglings.id("build"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildPacket> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, BuildPacket::menu, Build.STREAM_CODEC, BuildPacket::build, BuildPacket::new);

    @Override public Type<BuildPacket> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(TYPE, STREAM_CODEC, BuildPacket::handle);
    }

    private static void handle(BuildPacket p, IPayloadContext ctx) {
        if (ctx.player().containerMenu instanceof LookMenu m && m.containerId == p.menu && !ctx.player().isSpectator()) m.build(p.build);
    }
}
