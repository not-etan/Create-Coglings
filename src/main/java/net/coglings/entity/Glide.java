package net.coglings.entity;

import java.util.function.Consumer;
import net.coglings.Coglings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A paper glider on its way with a package. Only a picture, like {@link Toss}: the package stays in the arms of its Postie until the glider has landed. */
public record Glide(Vec3 from, Vec3 to, int reader, int time) implements CustomPacketPayload {
    public static final Type<Glide> TYPE = new Type<>(Coglings.id("glide"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> PLACE = StreamCodec.composite(ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, Glide> STREAM_CODEC = StreamCodec.composite(PLACE, Glide::from, PLACE, Glide::to, ByteBufCodecs.VAR_INT, Glide::reader, ByteBufCodecs.VAR_INT, Glide::time, Glide::new);
    private static final double SEEN = 96;
    /** Set by the client. */
    public static Consumer<Glide> shown = g -> {};

    @Override public Type<Glide> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent e) { e.registrar("1").playToClient(TYPE, STREAM_CODEC, (g, ctx) -> shown.accept(g)); }

    /** @param reader the player it follows to where they stand by then, or null for a place */
    public static void show(ServerLevel level, Vec3 from, Vec3 to, @javax.annotation.Nullable ServerPlayer reader, int time) {
        Glide g = new Glide(from, to, reader == null ? -1 : reader.getId(), time);
        for (ServerPlayer p : level.players()) if (p == reader || p.distanceToSqr(from) < SEEN * SEEN || p.distanceToSqr(to) < SEEN * SEEN) PacketDistributor.sendToPlayer(p, g);
    }
}
