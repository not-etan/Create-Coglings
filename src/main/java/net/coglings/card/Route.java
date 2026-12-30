package net.coglings.card;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * A way that a vehicle was taken along once: places in the world, each a straight line from the one before, and which of them are stops.
 * A round trip ends where it began; any other way is driven there and back.
 */
public record Route(List<BlockPos> path, List<Integer> stops, boolean round) {
    public static final int MAX_POINTS = 512, MAX_STOPS = 32;
    public static final Route NONE = new Route(List.of(), List.of(), false);
    public static final Codec<Route> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.LONG.xmap(BlockPos::of, BlockPos::asLong).listOf(0, MAX_POINTS).fieldOf("path").forGetter(Route::path),
        Codec.intRange(0, MAX_POINTS).listOf(0, MAX_STOPS).fieldOf("stops").forGetter(Route::stops),
        Codec.BOOL.optionalFieldOf("round", false).forGetter(Route::round)).apply(i, Route::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Route> STREAM_CODEC = StreamCodec.of((buf, r) -> {
        buf.writeCollection(r.path, (b, p) -> b.writeLong(p.asLong()));
        buf.writeCollection(r.stops, (b, n) -> b.writeVarInt(n));
        buf.writeBoolean(r.round);
    }, buf -> new Route(buf.readCollection(n -> list(n, MAX_POINTS), b -> BlockPos.of(b.readLong())), buf.readCollection(n -> list(n, MAX_STOPS), b -> b.readVarInt()), buf.readBoolean()));

    private static <T> List<T> list(int n, int max) {
        if (n > max) throw new DecoderException("Too many places on a route: " + n);
        return new ArrayList<>(n);
    }

    public Route {
        path = List.copyOf(path);
        int size = path.size();
        stops = stops.stream().filter(s -> s < size).distinct().sorted().toList();
    }

    public boolean isEmpty() { return path.size() < 2; }
    public int last() { return path.size() - 1; }
    public Vec3 at(int i) { return Vec3.atBottomCenterOf(path.get(i)); }
    public boolean isStop(int i) { return stops.contains(i); }
    /** Which stop this is, counted from 1. */
    public int stopNumber(int i) { return stops.indexOf(i) + 1; }

    /** One way, in blocks. */
    public int length() {
        double d = 0;
        for (int i = 1; i < path.size(); i++) d += Math.sqrt(path.get(i).distSqr(path.get(i - 1)));
        return (int) Math.round(d);
    }

    /** "1240 blocks, 3 stops, round trip". Both ends of a way there and back are stops, too. */
    public MutableComponent summary() { return Component.translatable("create_coglings.route." + (round ? "summary_round" : "summary_back"), length(), stops.size() + (round ? 1 : 2)); }

    /** The place after this one. Going back, the way is taken from its end; a round trip starts over. */
    public int next(int i, boolean back) {
        if (round) return i >= last() ? 1 : i + 1; // its end is its beginning
        return back ? i - 1 : i + 1;
    }
}
