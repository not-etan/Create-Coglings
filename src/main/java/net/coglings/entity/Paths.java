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
        final BlockState[] states = new BlockState[SIZE];
        /** What a body bumps into there; null until someone asks. */
        final VoxelShape[] shapes = new VoxelShape[SIZE];
        /** What is known about climbing there, as KNOWS_SHAFT and the like. */
        final byte[] climbs = new byte[SIZE];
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
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private static final int KNOWS_SHAFT = 1, SHAFT = 2, KNOWS_OPEN = 4, OPEN = 8;

    @Override
    public void prepare(net.minecraft.world.level.PathNavigationRegion region, net.minecraft.world.entity.Mob mob) {
        super.prepare(region, mob);
        setCanOpenDoors(net.coglings.CoglingsConfig.OPEN_GATES.get());
        seen = SEEN.get();
        seen.begin();
        stamp = seen.stamp;
        searcher = Thread.currentThread();
        collision = CollisionContext.of(mob);
        heels = mob instanceof Cogling c && c.has(net.coglings.Upgrade.HEELS) && !c.isInWater() ? net.coglings.CoglingsConfig.HEELS_HEIGHT.get() : 0;
        rails = mob instanceof Cogling c && c.has(net.coglings.Upgrade.ROLLERS) && !c.party().isIn() && Rollers.isNear(mob.level(), mob.blockPosition(), 32);
    }

    @Override
    public void done() {
        seen = null;
        searcher = null;
        collision = null;
        super.done();
    }

    /** This search's own table, or null. Should another mod ever run searches side by side or on other threads, the table is not this search's own: then the world is asked, as before. */
    @Nullable
    private Seen mine() {
        Seen s = seen;
        return s != null && s.stamp == stamp && Thread.currentThread() == searcher ? s : null;
    }

    /** Where this block is in the table, after a look at the world if the table didn't know it yet. */
    private int slot(Seen s, int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        int i = (int) it.unimi.dsi.fastutil.HashCommon.mix(key) & (Seen.SIZE - 1);
        if (s.stamps[i] != s.stamp || s.keys[i] != key) {
            s.keys[i] = key;
            s.stamps[i] = s.stamp;
            s.states[i] = currentContext.getBlockState(cursor.set(x, y, z));
            s.shapes[i] = null;
            s.climbs[i] = 0;
        }
        return i;
    }

    /** What stands in this block. */
    private BlockState at(int x, int y, int z) {
        Seen s = mine();
        return s == null ? currentContext.getBlockState(cursor.set(x, y, z)) : s.states[slot(s, x, y, z)];
    }

    /** The shape that the body can bump into in this block; the empty shape for air. */
    private VoxelShape shape(int x, int y, int z) {
        Seen s = mine();
        if (s == null) return bumps(at(x, y, z), x, y, z, collision != null ? collision : CollisionContext.of(mob));
        int i = slot(s, x, y, z);
        VoxelShape v = s.shapes[i];
        if (v == null) s.shapes[i] = v = bumps(s.states[i], x, y, z, collision);
        return v;
    }

    private VoxelShape bumps(BlockState state, int x, int y, int z, CollisionContext how) {
        return state.isAir() ? Shapes.empty() : state.getCollisionShape(currentContext.level(), cursor.set(x, y, z), how);
    }

    @Override
    public PathType getPathType(PathfindingContext ctx, int x, int y, int z) {
        PathType t = super.getPathType(ctx, x, y, z);
        if ((t == PathType.OPEN || t == PathType.WALKABLE) && ctx.getBlockState(cursor.set(x, y, z)).getBlock() instanceof net.minecraft.world.level.block.Portal) return PathType.BLOCKED; // one step, and it would stand in another world without its work
        if (t == PathType.DAMAGE_OTHER || t == PathType.FENCE) {
            BlockState s = ctx.getBlockState(cursor.set(x, y, z));
            if (s.getBlock() instanceof CactusBlock) return PathType.BLOCKED; // the game files cactus and berry bushes under one type, but only bushes can be walked through
            if (isShutGate(s)) return PathType.DOOR_WOOD_CLOSED;
        }
        return t;
    }

    /** Where the search begins, when that is not where it stands. */
    @Nullable BlockPos from;
    /** With Rail Rollers, and rails around: then each step beside them counts as two. */
    private boolean rails;

    private boolean swims() { return mob instanceof Cogling c && c.swims(); }

    /** For the game this means that water is a way like any other, not something to sink in. */
    @Override protected boolean isAmphibious() { return swims(); }

    @Override
    public Node getStart() {
        if (from != null) return getStartNode(from);
        if (!mob.onGround()) { // half way up a ladder, not at its foot
            BlockPos in = mob instanceof Cogling c ? Climb.blockOf(c) : mob.blockPosition();
            if (Climb.is(currentContext.level(), in)) return climbNode(in.getX(), in.getY(), in.getZ());
        }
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

    /** A shaft: something to climb in this block. Asked about every block around every step of a search, so the answer is kept with the block. */
    private boolean isShaft(int x, int y, int z) {
        Seen s = mine();
        if (s == null) return Climb.is(at(x, y, z));
        int i = slot(s, x, y, z), known = s.climbs[i];
        if ((known & KNOWS_SHAFT) == 0) s.climbs[i] = (byte) (known |= Climb.is(s.states[i]) ? KNOWS_SHAFT | SHAFT : KNOWS_SHAFT);
        return (known & SHAFT) != 0;
    }

    /** Nothing in this block that a body would hit on its way through. Whatever is climbed counts as open, scaffolding too, which is solid only for those above it. */
    private boolean isOpen(int x, int y, int z) {
        Seen s = mine();
        if (s == null) return opens(at(x, y, z), x, y, z);
        int i = slot(s, x, y, z), known = s.climbs[i];
        if ((known & KNOWS_OPEN) == 0) s.climbs[i] = (byte) (known |= opens(s.states[i], x, y, z) ? KNOWS_OPEN | OPEN : KNOWS_OPEN);
        return (known & OPEN) != 0;
    }

    private boolean opens(BlockState s, int x, int y, int z) {
        return Climb.is(s) || s.getCollisionShape(currentContext.level(), cursor.set(x, y, z)).isEmpty() && s.getFluidState().isEmpty();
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
            if (n < out.length && (isShaft(x, from.y, z) || isShaft(x, from.y - 1, z)) && isOpen(x, from.y, z) && isOpen(x, from.y + 1, z) && (in || over || isFloorUnder(from)) && climbNode(x, from.y, z) instanceof Node side) out[n++] = side;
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
        if (rails) for (int i = 0; i < kept; i++) if (!at(out[i].x, out[i].y, out[i].z).is(net.minecraft.tags.BlockTags.RAILS)) out[i].costMalus = Math.max(out[i].costMalus, 1);
        return heels > 0 && isFloorUnder(from) && !isClimb(from) ? leaps(out, kept, from) : kept;
    }

    // ------------------------------------------------------------------------------------------------ leaps

    /** How many blocks up it gets with Spring Heels, or 0 without them. */
    private int heels;
    private static final float EFFORT = 1;

    /** Up onto a ledge that is too high for a step, and over a fence or a thin wall. Everything lower is left to the game. */
    private int leaps(Node[] out, int n, Node from) {
        int free = 1; // blocks of air over its head, as far as it could need them
        while (free <= heels + 1 && shape(from.x, from.y + free, from.z).isEmpty()) free++;
        if (free < 3 || !shape(from.x, from.y, from.z).isEmpty() && top(from) - from.y > 0.5) return n;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int x = from.x + d.getStepX(), z = from.z + d.getStepZ(), up = 0;
            while (up <= heels && !shape(x, from.y + up, z).isEmpty()) up++; // what stands in its way
            if (up == 0 || up > heels) continue;
            double edge = hurdle(x, from.y, z, up) - from.y;
            if (edge > heels || edge + 1 > free) continue;
            if (edge <= up && up >= 2 && n < out.length && lands(x, from.y + up, z) instanceof Node ledge) {
                out[n++] = ledge;
                continue;
            }
            int over = (int) Math.ceil(edge), bx = x + d.getStepX(), bz = z + d.getStepZ();
            if (edge <= 1 || !isFree(x, from.y + up, z, over + 1 - up) || !isFree(bx, from.y + 1, bz, over)) continue;
            for (int y = from.y + 1; y >= from.y - 3; y--) {
                if (lands(bx, y, bz) instanceof Node beyond) {
                    if (n < out.length) out[n++] = beyond;
                    break;
                }
                if (!shape(bx, y, bz).isEmpty()) break;
            }
        }
        return n;
    }

    private boolean isFree(int x, int y, int z, int blocks) {
        for (int i = 0; i < blocks; i++) if (!shape(x, y + i, z).isEmpty()) return false;
        return true;
    }

    /** A floor to come down on. */
    @Nullable
    private Node lands(int x, int y, int z) {
        if (getCachedPathType(x, y, z) != PathType.WALKABLE || !shape(x, y, z).isEmpty() || hitsBody(x + 0.5, y + 0.02, z + 0.5)) return null;
        Node n = getNode(x, y, z);
        if (n.closed) return null;
        n.type = PathType.WALKABLE;
        n.costMalus = Math.max(n.costMalus, EFFORT); // a gate beside it is still the better way
        return n;
    }

    /** The height of the upper edge of what stands here, a fence being taller than its block. */
    private double hurdle(int x, int y, int z, int blocks) {
        double high = y;
        for (int i = 0; i < blocks; i++) high = Math.max(high, y + i + shape(x, y + i, z).max(Direction.Axis.Y));
        return high;
    }

    /** The same for the one who leaps, when the search is long over. */
    static double hurdle(net.minecraft.world.level.BlockGetter level, BlockPos foot) {
        double high = foot.getY();
        for (BlockPos p = foot; p.getY() < foot.getY() + 4; p = p.above()) {
            VoxelShape v = level.getBlockState(p).getCollisionShape(level, p);
            if (v.isEmpty()) break;
            high = Math.max(high, p.getY() + v.max(Direction.Axis.Y));
        }
        return high;
    }

    /** Doors change their shape on the way, and swimmers their height. */
    private boolean isSpecial(Node n) { return n.type == PathType.DOOR_WOOD_CLOSED || n.type == PathType.WALKABLE_DOOR || n.type == PathType.DOOR_OPEN || n.type == PathType.WATER || isClimb(n); }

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
