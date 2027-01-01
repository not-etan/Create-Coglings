package net.coglings.card;

import io.netty.buffer.ByteBuf;
import net.coglings.Coglings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One notch of the mouse wheel over a marked block. */
public record AmountPacket(BlockPos pos, boolean up) implements CustomPacketPayload {
    public static final Type<AmountPacket> TYPE = new Type<>(Coglings.id("amount"));
    public static final StreamCodec<ByteBuf, AmountPacket> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, AmountPacket::pos, ByteBufCodecs.BOOL, AmountPacket::up, AmountPacket::new);

    @Override public Type<AmountPacket> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(TYPE, STREAM_CODEC, (p, ctx) -> PunchCardItem.amount(ctx.player(), p.pos, p.up));
    }
}
