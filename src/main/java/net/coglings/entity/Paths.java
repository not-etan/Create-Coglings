package net.coglings.entity;

import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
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

    /**
     * What stands in each block, remembered for the length of one search. Every step is tried against the blocks around it, and neighbouring steps ask about
     * the same blocks over and over: asking the world each time was a third of the whole search. One table per thread, since a search never starts inside another.
     */
    private static final class Seen {
        static final int SIZE = 1 << 14;
        final long[] keys = new long[SIZE];
        final int[] stamps = new int[SIZE];
        final VoxelShape[] shapes = new VoxelShape[SIZE];
        int stamp;

        /** Whatever is in the table from earlier searches no longer counts. */
        void begin() {
            if (++stamp == 0) {
                java.util.Arrays.fill(stamps, 0);
                stamp = 1;
            }
        }
    }

    private static final ThreadLocal<Seen> SEEN = ThreadLocal.withInitial(Seen::new);
    @Nullable private Seen seen;
    private int stamp;
    @Nullable private Thread searcher;
    @Nullable private CollisionContext collision;
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

    @Override
    public void prepare(net.minecraft.world.level.PathNavigationRegion region, net.minecraft.world.entity.Mob mob) {
        super.prepare(region, mob);
        setCanOpenDoors(net.coglings.CoglingsConfig.OPEN_GATES.get());
        seen = SEEN.get();
        seen.begin();
        stamp = seen.stamp;
        searcher = Thread.currentThread();
        collision = CollisionContext.of(mob);
    }

    @Override
    public void done() {
        seen = null;
        searcher = null;
        collision = null;
        super.done();
    }

    /** The shape that the body can bump into in this block; the empty shape for air. */
    private VoxelShape shape(int x, int y, int z) {
        Seen s = seen;
        // Should another mod ever run searches side by side or on other threads, the table is not this search's own: then the world is asked, as before.
        if (s == null || s.stamp != stamp || Thread.currentThread() != searcher) return look(x, y, z, collision != null ? collision : CollisionContext.of(mob));
        long key = BlockPos.asLong(x, y, z);
        int i = (int) it.unimi.dsi.fastutil.HashCommon.mix(key) & (Seen.SIZE - 1);
        if (s.stamps[i] == s.stamp && s.keys[i] == key) return s.shapes[i];
        VoxelShape v = look(x, y, z, collision);
        s.keys[i] = key;
        s.stamps[i] = s.stamp;
        s.shapes[i] = v;
        return v;
    }

    private VoxelShape look(int x, int y, int z, CollisionContext how) {
        BlockState state = currentContext.getBlockState(at.set(x, y, z));
        return state.isAir() ? Shapes.empty() : state.getCollisionShape(currentContext.level(), at, how);
    }

    @Override
    public PathType getPathType(PathfindingContext ctx, int x, int y, int z) {
        PathType t = super.getPathType(ctx, x, y, z);
        if ((t == PathType.OPEN || t == PathType.WALKABLE) && ctx.getBlockState(at.set(x, y, z)).getBlock() instanceof net.minecraft.world.level.block.Portal) return PathType.BLOCKED; // one step, and it would stand in another world without its work
        if (t == PathType.DAMAGE_OTHER || t == PathType.FENCE) {
            BlockState s = ctx.getBlockState(at.set(x, y, z));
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
            if (a.type == PathType.WATER ? swept(a, b) : !hitsBody(b.x + 0.5, b.y + 0.02, b.z + 0.5)) return true;
            return false;
        }
        if (isSpecial(a) || isSpecial(b)) return true;
        double low = Math.max(getFloorLevel(a.asBlockPos()), getFloorLevel(b.asBlockPos())), high = Math.max(top(a), top(b));
        if (sweep(a, b, low)) return true;
        return high > low && top(b) - b.y < 0.99 && sweep(a, b, high); // on a Fluid Tank, which looks like open air to the game, it would never get down to where the way goes on
    }

    private double top(Node n) {
        VoxelShape v = shape(n.x, n.y, n.z);
        return v.isEmpty() ? n.y : n.y + v.max(Direction.Axis.Y);
    }

    /** Whether a body with its feet at this point bumps into something. */
    private boolean hitsBody(double x, double y, double z) { return hits(x - HALF, y, z - HALF, x + HALF, y + HEIGHT, z + HALF); }

    private boolean swept(Node a, Node b) {
        for (int i = 1; i <= PARTS; i++) {
            double t = i / (double) PARTS;
            if (hitsBody(a.x + 0.5 + (b.x - a.x) * t, a.y + 0.02 + (b.y - a.y) * t, a.z + 0.5 + (b.z - a.z) * t)) return false;
        }
        return true;
    }

    private boolean sweep(Node a, Node b, double floor) {
        floor += 0.01;
        for (int i = 1; i <= PARTS; i++) {
            double t = i / (double) PARTS, x = a.x + 0.5 + (b.x - a.x) * t, z = a.z + 0.5 + (b.z - a.z) * t;
            if (hits(x - HALF, floor, z - HALF, x + HALF, floor + HEIGHT, z + HALF)) return false;
        }
        return true;
    }

    private boolean hits(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        // half a block lower: fences and walls are taller than their block
        int x0 = Mth.floor(minX), y0 = Mth.floor(minY - 0.5), z0 = Mth.floor(minZ), x1 = Mth.floor(maxX), y1 = Mth.floor(maxY), z1 = Mth.floor(maxZ);
        for (int z = z0; z <= z1; z++)
            for (int y = y0; y <= y1; y++)
                for (int x = x0; x <= x1; x++) {
                    VoxelShape v = shape(x, y, z);
                    if (v.isEmpty()) continue;
                    if (v == Shapes.block()) { // most blocks
                        if (y + 1 > minY) return true;
                        continue;
                    }
                    for (AABB part : v.toAabbs()) if (part.intersects(minX - x, minY - y, minZ - z, maxX - x, maxY - y, maxZ - z)) return true;
                }
        return false;
    }
}
