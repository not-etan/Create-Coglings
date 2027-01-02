package net.coglings.ships;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.card.Anchors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/** What kind of vehicle a crew works on. Its crew wears something of it round the neck. */
public enum Craft {
    AIRSHIP, SUBMARINE, SHIP, CAR;

    private static final int LOOK_AGAIN = 400;
    /** What gives a vehicle away. Packs can add to these. */
    private static final TagKey<Block> AIR = tag("airship_parts"), SUB = tag("submarine_parts"), SEA = tag("ship_parts"), WHEELS = tag("car_parts"), PROPELLERS = tag("propellers");
    private record Seen(@Nullable Craft craft, boolean crewed, boolean sure, long until) {}
    private static final Map<ServerLevel, Map<UUID, Seen>> KNOWN = new WeakHashMap<>();

    private static TagKey<Block> tag(String name) { return TagKey.create(Registries.BLOCK, Coglings.id(name)); }

    @Nullable public static Craft byNumber(int i) { return i < 0 || i >= values().length ? null : values()[i]; }

    /** The vehicle that this ship is, if it has a Winding Dock aboard: that makes it one with a crew. Looked up again now and then, since ships are built on. */
    @Nullable
    public static Craft of(ServerLevel level, UUID ship) {
        Map<UUID, Seen> known = KNOWN.computeIfAbsent(level, l -> new HashMap<>());
        long now = level.getGameTime();
        Seen s = known.get(ship);
        if (s == null || now >= s.until || s.until > now + LOOK_AGAIN) {
            known.values().removeIf(o -> now > o.until + 20L * LOOK_AGAIN);
            known.put(ship, s = look(level, ship, s, now));
        }
        return s.crewed ? s.craft : null;
    }

    private static Seen look(ServerLevel level, UUID ship, @Nullable Seen before, long now) {
        boolean crewed = Anchors.isAboard(level, ship);
        long until = now + LOOK_AGAIN;
        if (!crewed) return new Seen(before == null ? null : before.craft, false, before != null && before.sure, now + LOOK_AGAIN / 4);
        Craft sure = has(level, ship, SUB) ? SUBMARINE : has(level, ship, AIR) ? AIRSHIP : has(level, ship, WHEELS) ? CAR : has(level, ship, SEA) ? SHIP : null;
        if (sure != null) return new Seen(sure, true, true, until);
        if (before != null && before.craft != null && !before.sure) return new Seen(before.craft, true, false, until); // no change of clothes each time it lands
        return new Seen(isAfloat(level, ship) ? SHIP : has(level, ship, PROPELLERS) ? AIRSHIP : CAR, true, false, until);
    }

    private static boolean has(ServerLevel level, UUID ship, TagKey<Block> parts) {
        Predicate<BlockState> is = s -> s.is(parts);
        for (LevelChunk c : Ships.hull(level, ship)) for (LevelChunkSection s : c.getSections()) {
            if (s.hasOnlyAir() || !s.getStates().maybeHas(is)) continue;
            boolean[] found = {false}; // the palette also remembers what has been taken away
            s.getStates().count((state, n) -> found[0] |= n > 0 && is.test(state));
            if (found[0]) return true;
        }
        return false;
    }

    private static boolean isAfloat(ServerLevel level, UUID ship) {
        Vec3 at = Ships.place(level, ship);
        if (at == null) return false;
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        for (int i = 0; i < 8; i++, p.move(0, -1, 0)) if (level.isLoaded(p) && level.getFluidState(p).is(FluidTags.WATER)) return true;
        return false;
    }
}
