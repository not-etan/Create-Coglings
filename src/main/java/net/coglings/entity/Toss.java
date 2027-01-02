package net.coglings.entity;

import java.util.function.Consumer;
import net.coglings.Coglings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** An item on its way through the air between a Cogling and a block. Only a picture: the item itself is wherever it belongs all the time, so nothing can get lost on the way. */
public record Toss(int who, BlockPos block, ItemStack item, boolean back) implements CustomPacketPayload {
    public static final Type<Toss> TYPE = new Type<>(Coglings.id("toss"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Toss> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, Toss::who, BlockPos.STREAM_CODEC, Toss::block, ItemStack.OPTIONAL_STREAM_CODEC, Toss::item, ByteBufCodecs.BOOL, Toss::back, Toss::new);
    /** Set by the client. */
    public static Consumer<Toss> shown = t -> {};
    public static final int TIME = 12;
    /** How long it is in the air. Up to nine blocks is a toss, after that it is a throw. */
    public static int time(double far) { return TIME + (int) Math.clamp(far - 9, 0, 16); }

    @Override public Type<Toss> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(TYPE, STREAM_CODEC, (t, ctx) -> shown.accept(t));
    }

    /** Nothing flies: its own arms reach that far. */
    static void stretch(Cogling c, BlockPos block) { PacketDistributor.sendToPlayersTrackingEntity(c, new Toss(c.getId(), block.immutable(), ItemStack.EMPTY, false)); }

    /** From the Cogling's hands to the block, or the other way round. */
    public static void show(Cogling c, BlockPos block, ItemStack item, boolean back) {
        PacketDistributor.sendToPlayersTrackingEntity(c, new Toss(c.getId(), block.immutable(), new ItemStack(item.getItem()), back));
    }
}
