package net.coglings.record;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.compat.Melodies;
import net.coglings.music.Barrel;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What server and clients tell each other about music: the list to choose from, and the notes of a melody when somebody is about to hear it. */
public final class Tunes {
    private Tunes() {}

    /** Set by the client. */
    public static Consumer<Notes> arrived = n -> {};
    private static final double EARSHOT = 96;
    private static final int ASKS = 12, WHILE = 100;

    /** A part of the list for the screen that is open. */
    record Choices(int menu, List<RecordMenu.Choice> part) implements CustomPacketPayload {
        static final Type<Choices> TYPE = new Type<>(Coglings.id("record_choices"));
        static final StreamCodec<RegistryFriendlyByteBuf, Choices> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choices::menu, RecordMenu.Choice.STREAM_CODEC.apply(ByteBufCodecs.list(RecordMenu.AT_ONCE)), Choices::part, Choices::new);
        @Override public Type<Choices> type() { return TYPE; }
    }

    /** For a melody by its name, or for whatever lies in the jukebox at a place. */
    public record Ask(Optional<ResourceLocation> id, Optional<BlockPos> at) implements CustomPacketPayload {
        static final Type<Ask> TYPE = new Type<>(Coglings.id("ask_melody"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Ask::id, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Ask::at, Ask::new);
        @Override public Type<Ask> type() { return TYPE; }
    }

    /** The answer, with the question. No notes at all: there is no such melody any more. */
    public record Notes(Ask to, Optional<Pressed> melody, byte[] notes) implements CustomPacketPayload {
        static final Type<Notes> TYPE = new Type<>(Coglings.id("melody"));
        static final StreamCodec<RegistryFriendlyByteBuf, Notes> STREAM_CODEC = StreamCodec.composite(Ask.STREAM_CODEC, Notes::to, ByteBufCodecs.optional(Pressed.STREAM_CODEC), Notes::melody, ByteBufCodecs.byteArray(Barrel.MOST_BYTES), Notes::notes, Notes::new);
        @Override public Type<Notes> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToClient(Choices.TYPE, Choices.STREAM_CODEC, (c, ctx) -> { if (ctx.player().containerMenu instanceof RecordMenu m && m.containerId == c.menu) m.choices.addAll(c.part); });
        r.playToClient(Notes.TYPE, Notes.STREAM_CODEC, (n, ctx) -> arrived.accept(n));
        r.playToServer(Ask.TYPE, Ask.STREAM_CODEC, Tunes::asked);
    }

    private static final Map<Player, Deque<Long>> ASKED = new WeakHashMap<>();

    /** Clients keep what they were told, so nobody has to ask often. Who does anyway gets no answer. */
    private static boolean isPatient(Player p) {
        long now = p.level().getGameTime();
        Deque<Long> times = ASKED.computeIfAbsent(p, q -> new ArrayDeque<>());
        while (!times.isEmpty() && (now - times.peekFirst() > WHILE || now < times.peekFirst())) times.removeFirst();
        if (times.size() >= ASKS) return false;
        times.addLast(now);
        return true;
    }

    private static void asked(Ask a, IPayloadContext ctx) {
        Player p = ctx.player();
        if (!isPatient(p)) return;
        Pressed m = a.id.map(id -> new Pressed(id, "")).orElseGet(() -> a.at.map(at -> inJukebox(p, at)).orElse(null));
        byte[] notes = m == null ? null : Melodies.packed(m.id());
        ctx.reply(notes == null || notes.length > Barrel.MOST_BYTES ? new Notes(a, Optional.empty(), new byte[0]) : new Notes(a, Optional.of(m), notes));
    }

    /** Also in what other mods have for jukeboxes, as long as it lets others see its items. */
    @Nullable
    private static Pressed inJukebox(Player p, BlockPos at) {
        if (!p.level().isLoaded(at) || Ships.centre(p.level(), at).distanceToSqr(p.position()) > EARSHOT * EARSHOT) return null;
        if (p.level().getBlockEntity(at) instanceof JukeboxBlockEntity j) return j.getTheItem().get(Records.MELODY.get());
        var items = p.level().getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        for (int i = 0; items != null && i < Math.min(64, items.getSlots()); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (s.has(Records.MELODY.get())) return s.get(Records.MELODY.get());
        }
        return null;
    }
}
