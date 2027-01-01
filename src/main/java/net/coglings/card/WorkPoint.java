package net.coglings.card;

import javax.annotation.Nullable;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.coglings.machine.Setting;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * One marked block. The side is the face that was clicked, so furnaces and other sided inventories behave as expected.
 * The ship tells two ships apart that used the same place one after the other. The block helps to find the mark again after its ship was built or taken apart.
 * Machines remember up to two settings, the controls of a ship on a route one for each order they carry out.
 */
public record WorkPoint(BlockPos pos, Direction side, PointMode mode, Optional<UUID> ship, Optional<Block> block, List<Setting> settings, int spot) {
    public static final int MAX_SETTINGS = 8;
    /** The spot that was clicked, for blocks with more than one button: 0 for none, otherwise its place in a grid of 65 steps each way. For a ship's control it says which orders its settings are for, one bit each. */
    private static final int GRID = 65, SPOTS = GRID * GRID * GRID;
    public static final Codec<WorkPoint> CODEC = RecordCodecBuilder.create(i -> i.group(
        BlockPos.CODEC.fieldOf("pos").forGetter(WorkPoint::pos),
        Direction.CODEC.fieldOf("side").forGetter(WorkPoint::side),
        PointMode.CODEC.fieldOf("mode").forGetter(WorkPoint::mode),
        UUIDUtil.CODEC.optionalFieldOf("ship").forGetter(WorkPoint::ship),
        BuiltInRegistries.BLOCK.byNameCodec().lenientOptionalFieldOf("block").forGetter(WorkPoint::block),
        Setting.CODEC.listOf(0, MAX_SETTINGS).optionalFieldOf("settings", List.of()).forGetter(WorkPoint::settings),
        Codec.intRange(0, SPOTS).optionalFieldOf("spot", 0).forGetter(WorkPoint::spot)).apply(i, WorkPoint::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, WorkPoint> MARK = StreamCodec.composite(
        BlockPos.STREAM_CODEC, WorkPoint::pos, Direction.STREAM_CODEC, WorkPoint::side, PointMode.STREAM_CODEC, WorkPoint::mode,
        ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), WorkPoint::ship, ByteBufCodecs.optional(ByteBufCodecs.registry(Registries.BLOCK)), WorkPoint::block,
        ByteBufCodecs.collection(n -> {
            if (n > MAX_SETTINGS) throw new DecoderException("Too many settings on a punch card: " + n);
            return new ArrayList<Setting>(n);
        }, Setting.STREAM_CODEC, MAX_SETTINGS).map(List::copyOf, ArrayList::new), WorkPoint::settings, WorkPoint::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkPoint> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        MARK.encode(buf, p);
        buf.writeVarInt(p.spot);
    }, buf -> MARK.decode(buf).withSpot(Math.clamp(buf.readVarInt(), 0, SPOTS)));

    public WorkPoint {
        settings = List.copyOf(settings);
    }

    public WorkPoint(BlockPos pos, Direction side, PointMode mode, Optional<UUID> ship, Optional<Block> block, List<Setting> settings) { this(pos, side, mode, ship, block, settings, 0); }

    public WorkPoint(BlockPos pos, Direction side, PointMode mode) {
        this(pos, side, mode, Optional.empty(), Optional.empty(), List.of(), 0);
    }

    /** A mark on the block that is there right now. */
    public static WorkPoint at(Level level, BlockPos pos, Direction side, PointMode mode) {
        return new WorkPoint(pos.immutable(), side, mode, Optional.ofNullable(Ships.of(level, pos)), Optional.of(level.getBlockState(pos).getBlock()), List.of(), 0);
    }

    public WorkPoint with(PointMode m) { return new WorkPoint(pos, side, m, ship, block, settings, spot); }
    public WorkPoint with(List<Setting> s) { return new WorkPoint(pos, side, mode, ship, block, s, spot); }
    private WorkPoint withSpot(int at) { return new WorkPoint(pos, side, mode, ship, block, settings, at); }

    /** For a ship on a route: at this setting, the control does this order (see {@link net.coglings.route.Order}). */
    public WorkPoint withOrder(int order, Setting to) {
        List<Setting> l = new ArrayList<>(settings);
        l.add(Integer.bitCount(spot & (1 << order) - 1), to);
        return new WorkPoint(pos, side, mode, ship, block, l, spot | 1 << order);
    }

    @Nullable
    public Setting order(int order) {
        int at = Integer.bitCount(spot & (1 << order) - 1);
        return (spot & 1 << order) == 0 || at >= settings.size() ? null : settings.get(at);
    }

    /** Remembers where on the block it was clicked. */
    public WorkPoint withSpot(@Nullable Vec3 click) {
        Vec3 at = click == null ? null : click.subtract(Vec3.atLowerCornerOf(pos));
        return at == null || !new AABB(0, 0, 0, 1, 1, 1).inflate(0.01).contains(at) ? this : withSpot(pack(at));
    }

    private static int pack(Vec3 at) { return 1 + step(at.x) + GRID * (step(at.y) + GRID * step(at.z)); }
    private static int step(double d) { return Math.clamp(Math.round(d * (GRID - 1)), 0, GRID - 1); }
    private Vec3 within() {
        int n = spot - 1;
        return new Vec3(n % GRID, n / GRID % GRID, n / (GRID * GRID)).scale(1.0 / (GRID - 1));
    }

    /** Where a click goes: the spot the player showed it, or the middle of the marked side. */
    public Vec3 spotOn() { return spot == 0 ? Vec3.atCenterOf(pos).relative(side, 0.5) : Vec3.atLowerCornerOf(pos).add(within()); }

    /** The same mark after its ship was built, taken apart or turned. */
    WorkPoint moved(BlockPos to, Rotation turn, Optional<UUID> on) {
        int at = spot;
        if (at != 0 && settings.isEmpty() && turn != Rotation.NONE) {
            Vec3 v = within().subtract(0.5, 0, 0.5);
            at = pack((switch (turn) {
                case CLOCKWISE_90 -> new Vec3(-v.z, v.y, v.x);
                case CLOCKWISE_180 -> new Vec3(-v.x, v.y, -v.z);
                default -> new Vec3(v.z, v.y, -v.x);
            }).add(0.5, 0, 0.5));
        }
        return new WorkPoint(to, turn.rotate(side), mode, on, block, settings, at);
    }

    /** A lookout that counts while its signal is off. */
    public boolean isInverted() { return mode == PointMode.WATCH && !settings.isEmpty(); }
    public WorkPoint inverted() { return with(List.of(Setting.OFF)); }

    /** The steps in which an amount is set, from none at all. */
    private static final int[] AMOUNTS = {0, 1, 2, 4, 8, 16, 32, 48, 64, 128, 192, 256, 512, 1024, 2048, 4096};

    /** On a Haul card: how many of each item stay in the place things are taken from, or are kept in the place they are brought to. 0 when nobody counts. */
    public int amount() { return (mode == PointMode.TAKE || mode == PointMode.DEPOSIT) && !settings.isEmpty() ? Math.max(0, settings.get(0).value()) : 0; }
    public WorkPoint withAmount(int n) { return with(n <= 0 ? List.of() : List.of(Setting.of(n))); }

    /** One step more or less. */
    public WorkPoint stepped(boolean up) {
        int now = amount(), to = now;
        if (up) { for (int i = AMOUNTS.length - 1; i >= 0; i--) if (AMOUNTS[i] > now) to = AMOUNTS[i]; }
        else for (int n : AMOUNTS) if (n < now) to = n;
        return withAmount(to);
    }

    /** False when the ship this was marked on is not there, or another one took its place. */
    public boolean isHere(Level level) {
        UUID now = Ships.of(level, pos);
        return now == null ? ship.isEmpty() && !Ships.isShipSpace(level, pos) : ship.map(now::equals).orElse(true);
    }
}
