package net.coglings.entity;

import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Finds the way like any mob, with three differences: cactus is no bush, gates can be opened, and a step only counts if the body really fits through.
 * The game takes everything that is not a full cube for open air, so mobs push against tanks, ladders and blinds for good.
 */
final class Paths extends WalkNodeEvaluator {
    /** Gates that no hand can open. */
    private static final TagKey<Block> SHUT = TagKey.create(Registries.BLOCK, Coglings.id("locked_gates"));
    private static final double HALF = 0.28, HEIGHT = 0.93;
    private static final int PARTS = 4;

    static boolean isShutGate(BlockState s) { return s.getBlock() instanceof FenceGateBlock && !s.getValue(FenceGateBlock.OPEN) && !s.is(SHUT); }

    @Override
    public void prepare(net.minecraft.world.level.PathNavigationRegion region, net.minecraft.world.entity.Mob mob) {
        super.prepare(region, mob);
        setCanOpenDoors(net.coglings.CoglingsConfig.OPEN_GATES.get());
    }

    @Override
    public PathType getPathType(PathfindingContext ctx, int x, int y, int z) {
        PathType t = super.getPathType(ctx, x, y, z);
        if ((t == PathType.OPEN || t == PathType.WALKABLE) && ctx.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof net.minecraft.world.level.block.Portal) return PathType.BLOCKED; // one step, and it would stand in another world without its work
        if (t == PathType.DAMAGE_OTHER || t == PathType.FENCE) {
            BlockState s = ctx.getBlockState(new BlockPos(x, y, z));
            if (s.getBlock() instanceof CactusBlock) return PathType.BLOCKED; // the game files cactus and berry bushes under one type, but only bushes can be walked through
            if (isShutGate(s)) return PathType.DOOR_WOOD_CLOSED;
        }
        return t;
    }

    private boolean swims() { return mob instanceof Cogling c && c.swims(); }

    /** For the game this means that water is a way like any other, not something to sink in. */
    @Override protected boolean isAmphibious() { return swims(); }

    @Override
    public Node getStart() {
        if (swims() && mob.isInWater()) {
            BlockPos p = BlockPos.containing(mob.getX(), mob.getY() + 0.25, mob.getZ());
            if (getCachedPathType(p.getX(), p.getY(), p.getZ()) == PathType.WATER) return getStartNode(p);
        }
        return super.getStart();
    }

    /** Straight up or down through the water. */
    @Nullable
    private Node dive(Node from, int by) {
        if (from.type != PathType.WATER && getCachedPathType(from.x, from.y, from.z) != PathType.WATER || getCachedPathType(from.x, from.y + by, from.z) != PathType.WATER) return null;
        Node n = getNode(from.x, from.y + by, from.z);
        if (n.closed) return null;
        n.type = PathType.WATER;
        return n;
    }

    @Override
    public int getNeighbors(Node[] out, Node from) {
        int n = super.getNeighbors(out, from), kept = 0;
        if (swims()) for (int by = -1; by <= 1; by += 2) if (dive(from, by) instanceof Node d) out[n++] = d;
        for (int i = 0; i < n; i++) if (fits(from, out[i])) out[kept++] = out[i];
        return kept;
    }

    /** Doors change their shape on the way, and swimmers their height. */
    private static boolean isSpecial(Node n) { return n.type == PathType.DOOR_WOOD_CLOSED || n.type == PathType.WALKABLE_DOOR || n.type == PathType.DOOR_OPEN || n.type == PathType.WATER; }

    /** At the height of the floor, or stepping onto what stands there: a slab, a tent, a chair. */
    private boolean fits(Node a, Node b) {
        if (swims() && b.type == PathType.WATER) { // shafts and pipes stand in the water, too
            if (a.type == PathType.WATER ? swept(a, b) : !hits(body(b.x + 0.5, b.y + 0.02, b.z + 0.5))) return true;
            return false;
        }
        if (isSpecial(a) || isSpecial(b)) return true;
        double low = Math.max(getFloorLevel(a.asBlockPos()), getFloorLevel(b.asBlockPos())), high = Math.max(top(a), top(b));
        if (sweep(a, b, low)) return true;
        return high > low && top(b) - b.y < 0.99 && sweep(a, b, high); // on a Fluid Tank, which looks like open air to the game, it would never get down to where the way goes on
    }

    private double top(Node n) {
        BlockPos p = n.asBlockPos();
        VoxelShape v = currentContext.getBlockState(p).getCollisionShape(currentContext.level(), p, CollisionContext.of(mob));
        return v.isEmpty() ? n.y : n.y + v.max(Direction.Axis.Y);
    }

    private static AABB body(double x, double y, double z) { return new AABB(x - HALF, y, z - HALF, x + HALF, y + HEIGHT, z + HALF); }

    private boolean swept(Node a, Node b) {
        for (int i = 1; i <= PARTS; i++) {
            double t = i / (double) PARTS;
            if (hits(body(a.x + 0.5 + (b.x - a.x) * t, a.y + 0.02 + (b.y - a.y) * t, a.z + 0.5 + (b.z - a.z) * t))) return false;
        }
        return true;
    }

    private boolean sweep(Node a, Node b, double floor) {
        floor += 0.01;
        for (int i = 1; i <= PARTS; i++) {
            double t = i / (double) PARTS, x = a.x + 0.5 + (b.x - a.x) * t, z = a.z + 0.5 + (b.z - a.z) * t;
            if (hits(new AABB(x - HALF, floor, z - HALF, x + HALF, floor + HEIGHT, z + HALF))) return false;
        }
        return true;
    }

    private boolean hits(AABB box) {
        // half a block lower: fences and walls are taller than their block
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY - 0.5, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState s = currentContext.getBlockState(p);
            if (s.isAir()) continue;
            VoxelShape v = s.getCollisionShape(currentContext.level(), p, CollisionContext.of(mob));
            if (v.isEmpty()) continue;
            if (v == Shapes.block()) { // most blocks
                if (p.getY() + 1 > box.minY) return true;
                continue;
            }
            AABB in = box.move(-p.getX(), -p.getY(), -p.getZ());
            for (AABB part : v.toAabbs()) if (part.intersects(in)) return true;
        }
        return false;
    }
}
