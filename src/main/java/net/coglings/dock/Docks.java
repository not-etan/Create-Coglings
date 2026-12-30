package net.coglings.dock;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/** The loaded docks of each world, so that no Cogling ever has to search blocks for one. */
public final class Docks {
    private static final Map<Level, Set<BlockPos>> DOCKS = new WeakHashMap<>();

    private Docks() {}

    static void add(Level level, BlockPos pos) { DOCKS.computeIfAbsent(level, l -> new HashSet<>()).add(pos.immutable()); }

    static void remove(Level level, BlockPos pos) {
        Set<BlockPos> s = DOCKS.get(level);
        if (s != null) s.remove(pos);
    }

    @Nullable
    public static WindingDockBlockEntity at(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof WindingDockBlockEntity d ? d : null;
    }

    /** Prefers docks with something in their spring over empty ones. */
    @Nullable
    public static BlockPos nearest(Level level, Vec3 from, int range, Predicate<BlockPos> usable, Predicate<WindingDockBlockEntity> working) {
        Set<BlockPos> all = DOCKS.get(level);
        if (all == null) return null;
        BlockPos best = null;
        double limit = (double) range * range, dist = Double.MAX_VALUE;
        for (BlockPos p : all) {
            double d = Ships.centre(level, p).distanceToSqr(from);
            if (d > limit || d >= dist) continue;
            WindingDockBlockEntity be = at(level, p);
            if (be == null) continue;
            if (!be.canWindAlone()) d += limit;
            if (d >= dist || !working.test(be) || !usable.test(p)) continue;
            best = p;
            dist = d;
        }
        return best;
    }
}
