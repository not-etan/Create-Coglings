package net.coglings.card;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

/** The loaded docks by their own id. That id moves along when a ship is built, taken apart or carried by a contraption, which no block position does. */
public final class Anchors {
    /** A block entity that can hold marks in place. */
    public interface Holder {
        UUID anchorId();
        Direction anchorFacing();
    }

    private static final int RANGE = 64;
    private static final Map<Level, Map<UUID, Set<BlockPos>>> HOLDERS = new WeakHashMap<>();

    private Anchors() {}

    public static void add(Level level, UUID id, BlockPos pos) {
        HOLDERS.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(id, i -> new HashSet<>()).add(pos.immutable());
    }

    public static void remove(Level level, UUID id, BlockPos pos) {
        Map<UUID, Set<BlockPos>> all = HOLDERS.get(level);
        Set<BlockPos> s = all == null ? null : all.get(id);
        if (s != null && s.remove(pos) && s.isEmpty()) all.remove(id);
    }

    /** Whether another block that is there right now has the same id. */
    public static boolean isElsewhere(Level level, UUID id, BlockPos pos) {
        Map<UUID, Set<BlockPos>> all = HOLDERS.get(level);
        Set<BlockPos> places = all == null ? null : all.get(id);
        return places != null && places.stream().anyMatch(p -> !p.equals(pos) && at(level, id, p) != null);
    }

    @Nullable
    private static Anchor at(Level level, UUID id, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof Holder h && h.anchorId().equals(id) ? new Anchor(id, pos, h.anchorFacing(), Optional.ofNullable(Ships.of(level, pos))) : null;
    }

    public static boolean isAboard(Level level, UUID ship) {
        Map<UUID, Set<BlockPos>> all = HOLDERS.get(level);
        if (all != null) for (Set<BlockPos> places : all.values()) for (BlockPos p : places) if (ship.equals(Ships.of(level, p)) && level.isLoaded(p) && level.getBlockEntity(p) instanceof Holder) return true;
        return false;
    }

    /** Where the dock with this id is, if it is loaded anywhere. */
    @Nullable
    public static BlockPos find(Level level, UUID id) {
        Map<UUID, Set<BlockPos>> all = HOLDERS.get(level);
        if (all != null) for (BlockPos p : all.getOrDefault(id, Set.of())) if (at(level, id, p) != null) return p;
        return null;
    }

    /** Where this anchor is now, or null while it is not loaded. */
    @Nullable
    static Anchor now(Level level, Anchor a) {
        Map<UUID, Set<BlockPos>> all = HOLDERS.get(level);
        Set<BlockPos> places = all == null ? null : all.get(a.id());
        if (places == null) return null;
        if (places.contains(a.pos())) { // a copied structure can bring a second one with the same id: the one that never moved is the right one
            Anchor same = at(level, a.id(), a.pos());
            if (same != null && same.ship().equals(a.ship())) return same;
        }
        for (BlockPos p : places) {
            Anchor found = at(level, a.id(), p);
            if (found != null) return found;
        }
        return null;
    }

    @Nullable
    static Anchor nearest(Level level, BlockPos pos, Optional<UUID> ship) {
        Map<UUID, Set<BlockPos>> all = HOLDERS.get(level);
        if (all == null) return null;
        Anchor best = null;
        double dist = RANGE * RANGE;
        for (Map.Entry<UUID, Set<BlockPos>> e : all.entrySet()) for (BlockPos p : e.getValue()) {
            double d = p.distSqr(pos);
            if (d >= dist) continue;
            Anchor a = at(level, e.getKey(), p);
            if (a == null || !a.ship().equals(ship)) continue;
            best = a;
            dist = d;
        }
        return best;
    }

    static Rotation between(Direction from, Direction to) {
        if (from.getAxis().isVertical() || to.getAxis().isVertical()) return Rotation.NONE;
        for (Rotation r : Rotation.values()) if (r.rotate(from) == to) return r;
        return Rotation.NONE;
    }
}
