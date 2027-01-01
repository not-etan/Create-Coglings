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
        if (!mob.onGround() && Climb.is(currentContext.level(), mob.blockPosition())) return climbNode(mob.blockPosition().getX(), mob.blockPosition().getY(), mob.blockPosition().getZ()); // half way up a ladder, not at its foot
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

    // ------------------------------------------------------------------------------------------------ ladders, scaffolding and poles

    private BlockState at(int x, int y, int z) { return currentContext.getBlockState(new BlockPos(x, y, z)); }

    /** A shaft: something to climb in this block. */
    private boolean isShaft(int x, int y, int z) { return Climb.is(at(x, y, z)); }

    /** Nothing in this block that a body would hit on its way through. Whatever is climbed counts as open, scaffolding too, which is solid only for those above it. */
    private boolean isOpen(int x, int y, int z) {
        BlockState s = at(x, y, z);
        BlockPos p = new BlockPos(x, y, z);
        return Climb.is(s) || s.getCollisionShape(currentContext.level(), p).isEmpty() && s.getFluidState().isEmpty();
    }

    /** In a shaft, on top of one, or over one that begins right below: the places the game would take for thin air. */
    private boolean isClimb(Node n) { return isShaft(n.x, n.y, n.z) || isShaft(n.x, n.y - 1, n.z); }

    @Nullable
    private Node climbNode(int x, int y, int z) {
        Node n = getNode(x, y, z);
        if (n.closed) return null;
        n.type = PathType.WALKABLE;
        n.costMalus = Math.max(n.costMalus, 0.5F); // stairs are still the better way, if they are no longer
        return n;
    }

    /**
     * What the game doesn't know about shafts: up and down inside one, into one from the floor beside it, onto the top of scaffolding,
     * and out of one onto a floor that is a step higher than where the feet are.
     */
    private int climbs(Node[] out, int n, Node from) {
        boolean in = isShaft(from.x, from.y, from.z), over = !in && isShaft(from.x, from.y - 1, from.z);
        if (in && isOpen(from.x, from.y + 1, from.z) && n < out.length && climbNode(from.x, from.y + 1, from.z) instanceof Node up) {
            // up: on into the shaft, or out of its top, where scaffolding is a floor and a ladder leaves it to the next step
            if (isShaft(from.x, from.y + 1, from.z) || Climb.isFloor(at(from.x, from.y, from.z)) || hasFloorBeside(from.x, from.y + 1, from.z)) out[n++] = up;
        }
        if ((in || over) && isShaft(from.x, from.y - 1, from.z) && n < out.length && climbNode(from.x, from.y - 1, from.z) instanceof Node down) out[n++] = down;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int x = from.x + d.getStepX(), z = from.z + d.getStepZ();
            // sideways into a shaft, or over the top of one: a hole in the floor with a ladder in it, the top of a scaffold
            if (n < out.length && isOpen(x, from.y, z) && isOpen(x, from.y + 1, z) && (isShaft(x, from.y, z) || isShaft(x, from.y - 1, z)) && (in || over || isFloorUnder(from)) && climbNode(x, from.y, z) instanceof Node side) out[n++] = side;
        }
        return n;
    }

    /** A real floor right beside the place above a shaft's last block: where the one who climbs out steps to. */
    private boolean hasFloorBeside(int x, int y, int z) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            PathType t = getCachedPathType(x + d.getStepX(), y, z + d.getStepZ());
            if (t == PathType.WALKABLE || t == PathType.WALKABLE_DOOR || t == PathType.DOOR_OPEN) return true;
        }
        return false;
    }

    private boolean isFloorUnder(Node n) { return n.type == PathType.WALKABLE || getCachedPathType(n.x, n.y, n.z) == PathType.WALKABLE; }

    @Override
    public int getNeighbors(Node[] out, Node from) {
        int n = super.getNeighbors(out, from), kept = 0;
        if (swims()) for (int by = -1; by <= 1; by += 2) if (dive(from, by) instanceof Node d) out[n++] = d;
        n = climbs(out, n, from);
        for (int i = 0; i < n; i++) if (fits(from, out[i])) out[kept++] = out[i];
        return kept;
    }

    /** Doors change their shape on the way, and swimmers their height. */
    private boolean isSpecial(Node n) { return n.type == PathType.DOOR_WOOD_CLOSED || n.type == PathType.WALKABLE_DOOR || n.type == PathType.DOOR_OPEN || n.type == PathType.WATER || isClimb(n); }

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
