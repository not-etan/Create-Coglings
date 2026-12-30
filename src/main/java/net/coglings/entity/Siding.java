package net.coglings.entity;

import net.coglings.ships.Ships;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Client-side only: one on wheels or tracks is drawn side-on to the crank it turns and rolls to and fro with the grip. Where it really stands doesn't change.
 * It needs the block behind it for that; without room on either side it turns the crank from the front, like those with legs.
 */
public final class Siding {
    /** 1 with the crank on its right, -1 on its left, 0 from the front. */
    private int side;
    private float turn, turnO;

    void tick(Cogling c) {
        turnO = turn;
        BlockPos crank = c.look().rolls() && c.status() == CoglingStatus.CRANKING ? c.crank() : null;
        if (crank != null && (turn < 0.01F || c.tickCount % 10 == 0)) {
            int next = choose(c, crank);
            if (next == side || turn < 0.01F) side = next;
            else crank = null; // back to the front first
        }
        float want = crank != null && side != 0 ? 1 : 0;
        turn = Mth.abs(want - turn) < 0.01F ? want : turn + (want - turn) * 0.2F;
    }

    private int choose(Cogling c, BlockPos crank) {
        BlockState s = c.level().getBlockState(crank);
        if (!(s.getBlock() instanceof HandCrankBlock) || s.getValue(HandCrankBlock.FACING).getAxis().isVertical()) return 0;
        Direction out = s.getValue(HandCrankBlock.FACING);
        BlockPos stand = crank.relative(out);
        // the feet may be a block lower than a crank on a wall
        if (Ships.under(c) == null) stand = new BlockPos(stand.getX(), Mth.floor(c.getY() + 0.1), stand.getZ());
        if (Ships.centre(c.level(), crank).subtract(c.position()).horizontalDistance() > 1) return 0; // it works from somewhere else
        int first = side != 0 ? side : 1;
        return room(c, stand.relative(behind(out, first))) ? first : room(c, stand.relative(behind(out, -first))) ? -first : 0;
    }

    private static Direction behind(Direction out, int side) { return side > 0 ? out.getCounterClockWise() : out.getClockWise(); }

    /** Free, with a floor, and nobody else there. */
    private static boolean room(Cogling c, BlockPos p) {
        Level l = c.level();
        return l.getBlockState(p).getCollisionShape(l, p).isEmpty() && !l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty()
            && l.getEntitiesOfClass(Cogling.class, AABB.ofSize(Ships.centre(l, p), 0.8, 0.9, 0.8), o -> o != c).isEmpty();
    }

    public int side() { return side; }

    /** From 0, facing the crank, to 1, side-on. */
    public float turn(float pt) { return Mth.lerp(pt, turnO, turn); }
}
