package net.coglings.entity.job;

import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Travel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Scaffolding that a builder puts up for itself, which is in nobody's plan: a column beside a spot that is too high to toss anything to,
 * just tall enough to reach it from the top. When all the work is done the columns come down again and the scaffolding goes back where it came from.
 * It only goes up. A spot far out over nothing stays out of reach.
 */
final class Scaffold {
    private static final Predicate<ItemStack> IS = s -> s.is(Items.SCAFFOLDING);
    private static final int TALLEST = 48, DEEPEST = 40, ARMFUL = 16, PAUSE = 4;
    private final Cogling c;
    private final Supply supply;
    /** Every piece it has put up, in that order, so the last one comes down first. The Cogling keeps the list itself: it is still owed after a new card, or a ride in somebody's pocket. */
    private final List<BlockPos> mine;
    @Nullable private BlockPos goal, base;
    private int need, pause;
    private boolean climbs, gaveUp, lacking;

    Scaffold(Cogling c, Supply supply) {
        this.c = c;
        this.supply = supply;
        mine = c.scaffolds();
    }

    boolean isRaising() { return goal != null; }
    /** True once after a column was wanted and there was no scaffolding for it. */
    boolean wasLacking() {
        boolean was = lacking;
        lacking = false;
        return was;
    }
    boolean has() { return !mine.isEmpty(); }
    /** True once after a column could not be finished. */
    boolean hasGivenUp() {
        boolean was = gaveUp;
        gaveUp = false;
        return was;
    }

    void interrupt() {
        goal = base = null;
        climbs = false;
    }

    void save(CompoundTag t) {}

    /** Where the list was kept at first. */
    void load(CompoundTag t) {
        for (long l : t.getLongArray("Scaffolds")) if (!mine.contains(BlockPos.of(l))) mine.add(BlockPos.of(l));
    }

    /** How far from a spot a Cogling may stand, in steps along the three directions, for its way to count as having arrived. The same number that Travel.near gives the search. */
    private static int steps() { return Math.max(1, CoglingsConfig.TOSS.get() - 2); }

    /**
     * Looks for the place of a column from which this spot can be reached: beside it, on the highest floor there is, and not where the plan wants something.
     * False when there is none, or no scaffolding to be had.
     */
    boolean begin(ServerLevel level, BlockPos spot, Predicate<BlockPos> taken) {
        interrupt();
        BlockPos best = null;
        int least = Integer.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int side = Math.abs(dx) + Math.abs(dz);
            if (side == 0 || side > 3) continue;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(spot.getX() + dx, spot.getY() + 1, spot.getZ() + dz);
            if (!isFree(level, p) || taken.test(p)) continue;
            int floor = Integer.MIN_VALUE;
            for (int n = 0; n < DEEPEST; n++) { // down through the air to whatever it can stand on, which may be the top of a column from before
                p.move(Direction.DOWN);
                if (taken.test(p)) break;
                if (isFree(level, p)) continue;
                if (Travel.canStand(level, p.above())) floor = p.getY() + 1;
                break;
            }
            if (floor == Integer.MIN_VALUE) continue;
            int pieces = spot.getY() - floor - (steps() - side); // standing on so many, the spot is as near as it has to be
            if (pieces < 1 || pieces > TALLEST) continue;
            int cost = pieces * 8 + side;
            if (cost < least && level.mayInteract(c.hands(), p.above())) {
                least = cost;
                best = new BlockPos(p.getX(), floor, p.getZ());
                need = pieces;
            }
        }
        if (best == null) return false;
        if (supply.held(IS) == 0 && supply.with(IS) == null) { // a column would do it, if only there were something to make it of
            lacking = true;
            return false;
        }
        goal = spot.immutable();
        base = best;
        return true;
    }

    private static boolean isFree(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.canBeReplaced() && s.getFluidState().isEmpty() && s.getCollisionShape(level, p).isEmpty();
    }

    /** One tick of putting the column up. Null when it stands, or can't be finished. */
    @Nullable
    CoglingStatus raise(ServerLevel level) {
        if (need <= 0) return finish(false);
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        BlockPos next = base;
        if (!isFree(level, next) || !isFree(level, next.above())) return finish(true);
        CoglingStatus s = supply.fetch(IS, c.roomFor(new ItemStack(Items.SCAFFOLDING)) > 0 ? x -> true : IS, 1, Math.min(need, ARMFUL));
        if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
            lacking = true;
            return finish(true);
        }
        if (s != null) return s;
        if (!climbs) switch (c.travel().near(next, CoglingsConfig.TOSS.get() - 1)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { // too tall to go on from the ground: from here on it stands on the column itself
                c.travel().forgive(next);
                climbs = true;
                return CoglingStatus.WORKING;
            }
            case ARRIVED -> { }
        } else switch (c.travel().onto(next)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return finish(true); }
            case ARRIVED -> { }
        }
        if (!place(level, next)) return finish(true);
        if (climbs || c.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(next))) c.setPos(c.getX(), next.getY() + 1, c.getZ()); // up it goes with the piece under its feet
        else c.toss(next, new ItemStack(Items.SCAFFOLDING), false);
        base = next.above();
        need--;
        pause = PAUSE;
        return CoglingStatus.WORKING;
    }

    @Nullable
    private CoglingStatus finish(boolean failed) {
        if (!failed && goal != null) c.travel().forgive(goal); // there is a way to it now
        gaveUp = failed;
        interrupt();
        return null;
    }

    /** As if a player had placed it, so land claims have their say. */
    private boolean place(ServerLevel level, BlockPos p) {
        if (!level.mayInteract(c.hands(), p)) return false;
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, p);
        level.setBlock(p, Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0), Block.UPDATE_ALL);
        if (EventHooks.onBlockPlace(c.hands(), before, Direction.UP)) {
            level.restoringBlockSnapshots = true;
            before.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            level.restoringBlockSnapshots = false;
            return false;
        }
        level.scheduleTick(p, Blocks.SCAFFOLDING, 1);
        supply.use(IS, 1);
        mine.add(p.immutable());
        SoundType sound = SoundType.SCAFFOLDING;
        level.playSound(null, p, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        return true;
    }

    /** With nothing left to build: takes the last piece down, from the foot of its column. Null when all of it is down. */
    @Nullable
    CoglingStatus strike(ServerLevel level) {
        while (!mine.isEmpty() && (!level.isLoaded(mine.getLast()) || !level.getBlockState(mine.getLast()).is(Blocks.SCAFFOLDING))) mine.removeLast(); // somebody else took it down
        if (mine.isEmpty()) return null;
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        BlockPos top = mine.getLast(), foot = top;
        while (mine.contains(foot.below())) foot = foot.below();
        if (c.roomFor(new ItemStack(Items.SCAFFOLDING)) < 1) { // arms full: the rest comes down after these are put away
            CoglingStatus s = supply.giveBack(x -> true);
            return s != null ? s : CoglingStatus.STUCK;
        }
        switch (c.travel().to(foot)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { mine.removeLast(); return CoglingStatus.UNREACHABLE; } // that one stays up
            case ARRIVED -> { }
        }
        if (!level.mayInteract(c.hands(), top)) {
            mine.removeLast();
            return CoglingStatus.WORKING;
        }
        SoundType sound = SoundType.SCAFFOLDING;
        level.playSound(null, top, sound.getBreakSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        BlockPos highest = top; // another builder may have gone on from the top of this column: what stands on it comes down first, or it would fall
        while (level.getBlockState(highest.above()).is(Blocks.SCAFFOLDING) && level.mayInteract(c.hands(), highest.above())) highest = highest.above();
        level.removeBlock(highest, false);
        if (highest.equals(top)) mine.removeLast();
        top = highest;
        ItemStack piece = new ItemStack(Items.SCAFFOLDING), over = c.pickUp(piece);
        if (!over.isEmpty()) c.spawnAtLocation(over);
        c.toss(top, piece, true);
        pause = PAUSE;
        return CoglingStatus.WORKING;
    }
}
