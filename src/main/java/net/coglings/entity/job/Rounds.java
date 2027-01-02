package net.coglings.entity.job;

import java.util.List;
import javax.annotation.Nullable;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.machine.Touch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** For those who keep a place in order: goes over the blocks of the marked area, a few in each tick and then from the beginning again, so that a big area costs no more than a small one. */
abstract class Rounds {
    private static final int CELLS_PER_TICK = 64;
    protected final Cogling c;
    protected final WorkJob job;
    protected final WorkCard card;
    protected final Supply supply;
    private final List<WorkPoint> work;
    private final int down, up;
    private int cursor;
    private boolean clean;
    /** Once round without finding anything. */
    protected boolean swept;

    Rounds(Cogling c, WorkJob job, WorkCard card, int down, int up) {
        this.c = c;
        this.job = job;
        this.card = card;
        this.down = down;
        this.up = up;
        work = card.points(PointMode.WORK);
        supply = new Supply(c, job, card.points(PointMode.TAKE));
    }

    /** Takes note of what is there. Whether there is something to do with it now. */
    protected abstract boolean see(ServerLevel level, BlockPos p, BlockState s);

    /** It starts from the beginning. */
    protected void again() {}

    /** The next place where something is to be done. */
    @Nullable
    protected BlockPos search(ServerLevel level) {
        int r = card.radius(), side = 2 * r + 1, perPoint = side * side * (down + up + 1), total = perPoint * work.size();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; n < CELLS_PER_TICK; n++) {
            if (cursor >= total) {
                cursor = 0;
                swept = clean;
                clean = true;
                again();
            }
            int i = cursor % perPoint;
            BlockPos centre = work.get(cursor / perPoint).pos();
            cursor++;
            p.set(centre.getX() + i % side - r, centre.getY() - down + i / (side * side), centre.getZ() + i / side % side - r);
            if (!level.isLoaded(p) || !see(level, p, level.getBlockState(p)) || !job.usable(p) || !level.mayInteract(c.hands(), p)) continue;
            clean = swept = false;
            return p.immutable();
        }
        return null;
    }

    /** As if a player had placed it, so land claims have their say. */
    static boolean put(Cogling c, ServerLevel level, BlockPos p, BlockState s) {
        if (!Touch.allowed(level, p, Direction.UP, c.hands())) return false; // not every claim mod listens to what is placed
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, p);
        if (!level.setBlock(p, s, Block.UPDATE_ALL)) return false;
        if (!EventHooks.onBlockPlace(c.hands(), before, Direction.UP)) return true;
        level.restoringBlockSnapshots = true;
        before.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        level.restoringBlockSnapshots = false;
        return false;
    }
}
