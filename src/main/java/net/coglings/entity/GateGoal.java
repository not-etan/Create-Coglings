package net.coglings.entity;

import net.coglings.CoglingsConfig;
import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.LongStream;
import net.coglings.machine.Touch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

/** Opens the gates on its way and closes them behind itself at once, because there may be animals behind them. */
class GateGoal extends Goal {
    private final Cogling c;
    @Nullable private BlockPos gate, refused;
    private int open, refusedUntil;
    /** Gates that somebody stood in when it went on. They are shut as soon as they are clear. */
    private final Set<BlockPos> left = new HashSet<>();

    GateGoal(Cogling c) { this.c = c; }

    @Override
    public boolean canUse() {
        if (!left.isEmpty()) left.removeIf(this::shut);
        if (!CoglingsConfig.OPEN_GATES.get()) return false;
        gate = ahead();
        if (gate == null) return false;
        if (c.level() instanceof ServerLevel s && !Touch.allowed(s, gate, Direction.UP, c.hands())) { // someone else's land
            refused = gate;
            refusedUntil = c.tickCount + 600;
            gate = null;
        }
        return gate != null;
    }

    /** A shut gate that it is about to walk into. */
    @Nullable
    private BlockPos ahead() {
        Path path = c.getNavigation().getPath();
        if (path == null || path.isDone()) return null;
        for (int i = path.getNextNodeIndex(); i < Math.min(path.getNextNodeIndex() + 2, path.getNodeCount()); i++) {
            BlockPos p = path.getNode(i).asBlockPos();
            if (Paths.isShutGate(c.level().getBlockState(p)) && distance(p) < 1.6 && !(p.equals(refused) && c.tickCount < refusedUntil)) return p;
        }
        return null;
    }

    /** True when there is nothing more to do about it. */
    private boolean shut(BlockPos p) {
        if (!c.level().isLoaded(p) || distance(p) > 32 || !isOpen(p)) return true;
        if (isInUse(p)) return false;
        set(p, false);
        return true;
    }

    /** Or a gate would stay open for good when the world is closed while someone is on their way through. */
    void save(CompoundTag t) {
        LongStream all = LongStream.concat(left.stream().mapToLong(BlockPos::asLong), gate == null ? LongStream.empty() : LongStream.of(gate.asLong()));
        long[] l = all.toArray();
        if (l.length > 0) t.putLongArray("Gates", l);
    }

    void load(CompoundTag t) { for (long p : t.getLongArray("Gates")) left.add(BlockPos.of(p)); }

    private double distance(BlockPos p) { return Math.sqrt(p.distToCenterSqr(c.travel().seenFrom(p))); }

    @Override public boolean canContinueToUse() { return gate != null && isOpen(gate) && (open < 10 || open < 100 && distance(gate) < 1.3 || open < 1200 && isInUse(gate) && (open % 10 != 0 || ahead() == null)); }

    /** An animal on its rope still has to come through. */
    private boolean awaits(BlockPos p) { return c.led() instanceof net.minecraft.world.entity.animal.Animal a && c.distanceToSqr(a) > Math.pow(distance(p) - 0.3, 2); }

    /** Someone else stands in it: an animal, or a crewmate. It is closed when they are through. An egg on the ground is in nobody's way. */
    private boolean isInUse(BlockPos p) { return awaits(p) || !c.level().getEntitiesOfClass(LivingEntity.class, new AABB(p), e -> e != c && e.isAlive()).isEmpty(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void tick() { open++; }

    private boolean isOpen(BlockPos p) {
        BlockState s = c.level().getBlockState(p);
        return s.getBlock() instanceof FenceGateBlock && s.getValue(FenceGateBlock.OPEN);
    }

    @Override
    public void start() {
        open = 0;
        left.remove(gate);
        set(gate, true);
    }

    @Override
    public void stop() {
        if (gate != null && !shut(gate)) left.add(gate);
        gate = null;
    }

    private void set(BlockPos gate, boolean open) {
        BlockState s = c.level().getBlockState(gate);
        if (s.getValue(FenceGateBlock.OPEN) == open) return;
        c.level().setBlock(gate, s.setValue(FenceGateBlock.OPEN, open), 10);
        FenceGateBlock b = (FenceGateBlock) s.getBlock();
        c.level().playSound(null, gate, open ? b.openSound : b.closeSound, SoundSource.BLOCKS, 0.6F, 1.1F);
        c.level().gameEvent(c, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, gate);
    }
}
