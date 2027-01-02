package net.coglings.entity;

import java.util.function.Consumer;
import net.coglings.Coglings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A line that is thrown to somebody, for everybody to see. Who hangs on it is moved by the server. */
public record HookLine(int from, int to, int out, int in) implements CustomPacketPayload {
    public static final Type<HookLine> TYPE = new Type<>(Coglings.id("hook_line"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HookLine> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, HookLine::from, ByteBufCodecs.VAR_INT, HookLine::to, ByteBufCodecs.VAR_INT, HookLine::out, ByteBufCodecs.VAR_INT, HookLine::in, HookLine::new);
    /** Set by the client. */
    public static Consumer<HookLine> shown = l -> {};

    @Override public Type<HookLine> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent e) { e.registrar("1").playToClient(TYPE, STREAM_CODEC, (l, ctx) -> shown.accept(l)); }

    /** @param out how long it flies, and then how long it pulls */
    public static void show(Cogling from, Entity to, int out, int in) { PacketDistributor.sendToPlayersTrackingEntity(from, new HookLine(from.getId(), to.getId(), out, in)); }
}
