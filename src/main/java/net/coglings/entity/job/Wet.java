package net.coglings.entity.job;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;

/** Blocks that a firefighter has sprayed. Fire neither spreads to them nor eats them for a while. Not saved: after a restart nobody misses it. */
public final class Wet {
    private static final int MOST = 20000;
    private static final Map<ServerLevel, Long2LongOpenHashMap> ALL = new WeakHashMap<>();

    private Wet() {}

    /** For the game's fire, which asks for every block around it. */
    public static boolean is(LevelReader level, BlockPos p) {
        if (ALL.isEmpty() || !(level instanceof ServerLevel s)) return false;
        Long2LongOpenHashMap m = ALL.get(s);
        return m != null && m.get(p.asLong()) > s.getGameTime();
    }

    /** All around this place that isn't air. */
    static void spray(ServerLevel level, BlockPos middle, int r, int ticks) {
        Long2LongOpenHashMap m = ALL.computeIfAbsent(level, l -> new Long2LongOpenHashMap());
        long now = level.getGameTime();
        if (m.size() > MOST / 2) m.values().removeIf(t -> t <= now);
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (p.distSqr(middle) > r * r + 1 || !level.isLoaded(p) || level.getBlockState(p).isAir() || m.size() >= MOST) continue;
            m.put(p.asLong(), now + ticks);
            if (level.random.nextInt(6) == 0 && level.getBlockState(p.below()).isAir()) level.sendParticles(ParticleTypes.DRIPPING_WATER, p.getX() + 0.5, p.getY() - 0.05, p.getZ() + 0.5, 1, 0.3, 0, 0.3, 0);
        }
    }
}
