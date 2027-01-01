package net.coglings.order;

import com.simibubi.create.content.logistics.BigItemStack;
import java.util.List;
import java.util.function.Consumer;
import net.coglings.Coglings;
import net.coglings.entity.Cogling;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What a steward shows to a guest, and what the guest would like. */
public final class MenuPacket {
    private MenuPacket() {}

    /** Dishes that are there, and those that can be made. */
    public record Menu(int steward, List<BigItemStack> ready, List<ItemStack> fresh) implements CustomPacketPayload {
        public static final Type<Menu> TYPE = new Type<>(Coglings.id("menu"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Menu> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Menu::steward, BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), Menu::ready, ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), Menu::fresh, Menu::new);
        @Override public Type<Menu> type() { return TYPE; }
    }

    public record Choice(int steward, List<BigItemStack> dishes) implements CustomPacketPayload {
        public static final Type<Choice> TYPE = new Type<>(Coglings.id("menu_choice"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choice> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choice::steward, BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(OrderPacket.KINDS)), Choice::dishes, Choice::new);
        @Override public Type<Choice> type() { return TYPE; }
    }

    /** Set by the side that has a screen. */
    public static Consumer<Menu> open = m -> {};

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToClient(Menu.TYPE, Menu.STREAM_CODEC, (m, ctx) -> open.accept(m));
        r.playToServer(Choice.TYPE, Choice.STREAM_CODEC, MenuPacket::chosen);
    }

    private static void chosen(Choice o, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer p && p.level().getEntity(o.steward) instanceof Cogling c && c.steward() != null) c.steward().order(p, o.dishes);
    }
}
