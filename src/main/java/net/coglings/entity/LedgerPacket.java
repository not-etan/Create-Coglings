package net.coglings.entity;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.coglings.Coglings;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** "My crew" in the handbook asks for its page again and again while it is open, and for one of the crew to be pointed out. */
public final class LedgerPacket {
    private LedgerPacket() {}

    /** @param who the one to point out, or nobody: only the page */
    public record Ask(Optional<UUID> who) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Coglings.id("ledger_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Ask::who, Ask::new);
        @Override public Type<Ask> type() { return TYPE; }
    }

    /** @param pointed 0 for a page that was only asked for, 1 if the one asked for now glows, 2 if it is asleep and can't */
    public record Page(List<Roster.Line> crew, List<Roster.Place> places, int pointed) implements CustomPacketPayload {
        public static final Type<Page> TYPE = new Type<>(Coglings.id("ledger_page"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Page> STREAM_CODEC = StreamCodec.composite(Roster.Line.LIST, Page::crew, Roster.Place.LIST, Page::places, ByteBufCodecs.VAR_INT, Page::pointed, Page::new);
        @Override public Type<Page> type() { return TYPE; }
    }

    /** Set by the side that has a screen. */
    public static Consumer<Page> arrived = p -> {};
    private static final Map<ServerPlayer, Long> ASKED = new WeakHashMap<>(), POINTED = new WeakHashMap<>();

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToServer(Ask.TYPE, Ask.STREAM_CODEC, LedgerPacket::asked);
        r.playToClient(Page.TYPE, Page.STREAM_CODEC, (p, ctx) -> arrived.accept(p));
    }

    private static void asked(Ask a, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();
        Map<ServerPlayer, Long> times = a.who.isPresent() ? POINTED : ASKED; // a click must not be lost because the screen has just asked by itself
        Long last = times.get(p);
        if (last != null && now >= last && now - last < (a.who.isPresent() ? 3 : 8)) return;
        times.put(p, now);
        int pointed = 0;
        if (a.who.isPresent()) {
            Cogling c = Roster.find(p, a.who.get());
            if (c != null) c.pointOut();
            pointed = c != null ? 1 : 2;
        }
        List<Roster.Line> crew = Roster.crew(p.server, p.getUUID());
        PacketDistributor.sendToPlayer(p, new Page(crew.size() > Roster.MOST ? List.copyOf(crew.subList(0, Roster.MOST)) : crew, Roster.places(p.server, p.getUUID()), pointed));
    }
}
