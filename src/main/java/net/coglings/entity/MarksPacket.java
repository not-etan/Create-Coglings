package net.coglings.entity;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.coglings.Coglings;
import net.coglings.card.WorkCard;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Someone looks at a Cogling through goggles and wants to see where it works. */
public final class MarksPacket {
    private MarksPacket() {}

    public record Ask(int id) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Coglings.id("marks_ask"));
        public static final StreamCodec<ByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Ask::id, Ask::new);
        @Override public Type<Ask> type() { return TYPE; }
    }

    public record Marks(int id, WorkCard card) implements CustomPacketPayload {
        public static final Type<Marks> TYPE = new Type<>(Coglings.id("marks"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Marks> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Marks::id, WorkCard.STREAM_CODEC, Marks::card, Marks::new);
        @Override public Type<Marks> type() { return TYPE; }
    }

    /** Set by the side that has a screen. */
    public static Consumer<Marks> arrived = m -> {};

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToServer(Ask.TYPE, Ask.STREAM_CODEC, MarksPacket::asked);
        r.playToClient(Marks.TYPE, Marks.STREAM_CODEC, (m, ctx) -> arrived.accept(m));
    }

    private static void asked(Ask a, IPayloadContext ctx) {
        // as near as one has to be to see what goggles show, and a little more
        if (ctx.player() instanceof ServerPlayer p && p.level().getEntity(a.id) instanceof Cogling c && p.distanceToSqr(c) < 16 * 16 && c.hasJob())
            PacketDistributor.sendToPlayer(p, new Marks(a.id, c.workCard().withFilter(ItemStack.EMPTY)));
    }
}
