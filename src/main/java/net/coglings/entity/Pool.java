package net.coglings.entity;

import java.util.ArrayList;
import java.util.List;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * Pool day: by day, one that can swim and has no work now and then runs to a bank or a dock nearby, jumps in like a cannonball, drifts on its back for a minute or two and swims back to where it stood.
 * Any work ends it at once. The ring, the spouts and how it lies there are pictures, and those who are in the water for another reason and have nothing to do show them as well: see {@link Swim}.
 */
final class Pool {
    private static final int LOOK = 200, RANGE = 8, MOST = 3, STAY = 1200, AGAIN = 6000, LOST = 60, HIGHEST = 3;
    private enum Stage { NONE, THERE, AIR, AFLOAT, BACK }
    private final Cogling c;
    private Stage stage = Stage.NONE;
    private BlockPos water = BlockPos.ZERO, bank = BlockPos.ZERO, home = BlockPos.ZERO;
    private int left, shy;

    Pool(Cogling c) { this.c = c; }

    /** Wherever it is by now, this is over, and its next time is a while away. */
    private void end(int pause) {
        stage = Stage.NONE;
        shy = c.tickCount + pause;
    }

    private boolean isWeather(Level level) { return CoglingsConfig.POOL_DAY.get() && level.isDay() && !level.isThundering() && c.swims(); }

    /** Null while there is nothing to it. */
    @Nullable CoglingStatus tick() {
        Level level = c.level();
        if (stage == Stage.NONE) {
            if ((c.tickCount + c.getId()) % LOOK != 0 || shy > c.tickCount || !isWeather(level) || !c.isFree() || !c.onGround() || c.isInWater() || Ships.under(c) != null || c.wound() < 0.4F || c.getRandom().nextInt(4) != 0) return null;
            if (level.getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(16, 6, 16), o -> o != c && o.pool().stage != Stage.NONE).size() >= MOST || !find(level)) return null;
            home = c.blockPosition();
            stage = Stage.THERE;
        }
        if (!c.isFree()) { // it has been given something to do
            end(AGAIN);
            return null;
        }
        switch (stage) {
            case THERE -> {
                switch (c.travel().onto(bank)) {
                    case MOVING -> { return CoglingStatus.WALKING; }
                    case FAILED -> {
                        end(AGAIN);
                        return null;
                    }
                    case ARRIVED -> jump();
                }
            }
            case AIR -> {
                if (c.isInWater()) {
                    splash((ServerLevel) level);
                    left = STAY + c.getRandom().nextInt(STAY);
                    stage = Stage.AFLOAT;
                } else if (--left <= 0) stage = Stage.BACK; // it missed
            }
            case AFLOAT -> {
                if (--left <= 0 || !isWeather(level) || !c.isInWater() && c.onGround() || !isPool(level, water)) stage = Stage.BACK;
                else if (c.isAfloat() && water.distToCenterSqr(c.position()) > 0.1) c.getMoveControl().setWantedPosition(water.getX() + 0.5, water.getY(), water.getZ() + 0.5, 0.5);
            }
            case BACK -> {
                if (c.travel().onto(home) == Travel.Result.MOVING) return CoglingStatus.WALKING;
                end(AGAIN + c.getRandom().nextInt(AGAIN));
                return null;
            }
            case NONE -> { }
        }
        return CoglingStatus.AT_THE_POOL;
    }

    private void jump() {
        Vec3 way = Vec3.atBottomCenterOf(water).subtract(c.position());
        c.halt();
        c.setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
        c.setYBodyRot(c.getYRot());
        c.setYHeadRot(c.getYRot());
        c.setOnGround(false); // or the floor would take half of the push
        c.setDeltaMovement(way.x / 7.6, 0.42, way.z / 7.6);
        c.hasImpulse = true;
        c.cannonball();
        left = LOST;
        stage = Stage.AIR;
    }

    private void splash(ServerLevel level) {
        double top = water.getY() + 0.95;
        for (int i = 0; i < 4; i++) level.sendParticles(ParticleTypes.SPLASH, c.getX(), top + 0.2 + 0.3 * i, c.getZ(), 40 - 8 * i, 0.5 - 0.1 * i, 0.1, 0.5 - 0.1 * i, 0); // drops that start in the water are gone at once
        level.sendParticles(ParticleTypes.BUBBLE, c.getX(), top - 0.5, c.getZ(), 20, 0.3, 0.3, 0.3, 0.05);
        c.award("cannonball");
    }

    /** The top of still water, two deep, with room around it. */
    private static boolean isPool(Level level, BlockPos p) {
        if (!isStill(level, p) || !level.getBlockState(p.above()).isAir() || !level.getFluidState(p.below()).is(FluidTags.WATER) || !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) return false;
        for (int i = 0; i < 9; i++) if (!isStill(level, p.offset(i % 3 - 1, 0, i / 3 - 1))) return false;
        return true;
    }

    private static boolean isStill(Level level, BlockPos p) { return level.isLoaded(p) && level.getFluidState(p).is(FluidTags.WATER) && level.getFluidState(p).isSource() && level.getBlockState(p).getCollisionShape(level, p).isEmpty(); }

    private static boolean isClear(Level level, BlockPos p) { return level.getBlockState(p).isAir(); }

    /** A bank two blocks from such water, up to three blocks above it, with nothing in the way of a jump. */
    private boolean find(Level level) {
        List<BlockPos> pools = new ArrayList<>();
        for (BlockPos p : BlockPos.withinManhattan(c.blockPosition(), RANGE, HIGHEST + 1, RANGE)) if (isPool(level, p)) {
            pools.add(p.immutable());
            if (pools.size() >= 24) break;
        }
        for (BlockPos p : pools) {
            if (!level.getEntities(ModRegistry.COGLING.get(), new net.minecraft.world.phys.AABB(p).inflate(1, 1, 1), o -> o != c).isEmpty() || level.getEntities(ModRegistry.COGLING.get(), new net.minecraft.world.phys.AABB(p).inflate(16), o -> o != c && o.pool().stage != Stage.NONE && o.pool().water.distManhattan(p) < 3).size() > 0) continue;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int up = 1; up <= HIGHEST; up++) {
                BlockPos from = p.relative(d, 2).above(up), mid = p.relative(d).above(up);
                if (!Travel.canStand(level, from) || !level.getFluidState(from).isEmpty() || !isClear(level, from.above()) || !isClear(level, from.above(2))) continue;
                boolean open = isClear(level, mid.above(2)) && isClear(level, p.above(up + 2));
                for (int y = 1; y <= up + 1 && open; y++) open = isClear(level, p.above(y)) && isClear(level, p.relative(d).above(y));
                if (!open) continue;
                water = p;
                bank = from;
                return true;
            }
        }
        return false;
    }

    void save(CompoundTag t) { if (stage != Stage.NONE && stage != Stage.THERE) t.put("PoolHome", NbtUtils.writeBlockPos(home)); }

    /** It was in the water when the world was left: then it is time to go home. */
    void load(CompoundTag t) {
        NbtUtils.readBlockPos(t, "PoolHome").ifPresent(p -> {
            home = p;
            stage = Stage.BACK;
        });
    }
}
