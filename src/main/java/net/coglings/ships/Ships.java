package net.coglings.ships;

import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.joml.Quaternionf;

/**
 * Moving ships (Sable, which Create: Aeronautics is built on). A ship's blocks sit in a far-away corner of the same level and are only shown at the ship's
 * place, while everything that walks on it keeps ordinary world coordinates. The rule for the whole mod: compare places in the block's own frame, move and turn in the world.
 * Without Sable every method hands back what it was given.
 */
public final class Ships {
    interface Bridge {
        default boolean works() { return false; }
        default Vec3 toLocal(Level level, BlockPos frame, Vec3 world) { return world; }
        default Vec3 toWorld(Level level, BlockPos frame, Vec3 local) { return local; }
        default Vec3 drawn(Level level, BlockPos frame, Vec3 local, float partialTick) { return local; }
        default Vec3 turned(Level level, BlockPos frame, Vec3 direction) { return direction; }
        default Vec3 turnedBack(Level level, BlockPos frame, Vec3 direction) { return direction; }
        @Nullable default UUID of(Level level, BlockPos pos) { return null; }
        @Nullable default UUID under(Entity e) { return null; }
        default boolean isShipSpace(Level level, BlockPos pos) { return false; }
        @Nullable default Vec3 aboard(Level level, UUID ship, Vec3 world) { return null; }
        @Nullable default Vec3 ashore(Level level, UUID ship, Vec3 local) { return null; }
        default double tilt(Level level, UUID ship) { return 0; }
        @Nullable default Quaternionf drawnAs(Level level, UUID ship, float partialTick) { return null; }
        @Nullable default Quaternionf turnedBySable(Entity e, float partialTick) { return null; }
        @Nullable default String name(Level level, UUID ship) { return null; }
        default boolean isAway(ServerLevel level, UUID ship) { return false; }
        @Nullable default Vec3 place(Level level, UUID ship) { return null; }
        default double length(Level level, UUID ship) { return 0; }
        default double beam(Level level, UUID ship) { return 0; }
        default net.minecraft.world.phys.AABB bounds(Level level, UUID ship) { return null; }
        default boolean isShipIn(Level level, net.minecraft.world.phys.AABB box, UUID but) { return false; }
        default boolean keep(ServerLevel level, UUID ship, boolean on) { return false; }
        default java.util.List<net.minecraft.world.level.chunk.LevelChunk> hull(ServerLevel level, UUID ship) { return java.util.List.of(); }
    }

    private static final Bridge BRIDGE = find();

    private Ships() {}

    private static Bridge find() {
        if (ModList.get() == null || !ModList.get().isLoaded("sable")) return new Bridge() {};
        try {
            return SableShips.create();
        } catch (LinkageError | RuntimeException e) {
            Coglings.LOG.warn("This version of Sable is unknown: Coglings won't work on its ships", e);
            return new Bridge() {};
        }
    }

    /** Whether there can be ships at all. */
    public static boolean exist() { return BRIDGE.works(); }
    /** A place in the world as seen from the ship that a block belongs to. */
    public static Vec3 toLocal(Level level, BlockPos frame, Vec3 world) { return BRIDGE.toLocal(level, frame, world); }
    /** Where a place next to a block really is. */
    public static Vec3 toWorld(Level level, BlockPos frame, Vec3 local) { return BRIDGE.toWorld(level, frame, local); }
    public static Vec3 centre(Level level, BlockPos pos) { return toWorld(level, pos, Vec3.atCenterOf(pos)); }
    /** Client only: like toWorld, but where the ship is drawn between two ticks. */
    public static Vec3 drawn(Level level, BlockPos frame, Vec3 local, float partialTick) { return BRIDGE.drawn(level, frame, local, partialTick); }
    /** A direction on the ship as a direction in the world. */
    public static Vec3 turned(Level level, BlockPos frame, Vec3 direction) { return BRIDGE.turned(level, frame, direction); }
    public static Vec3 turnedBack(Level level, BlockPos frame, Vec3 direction) { return BRIDGE.turnedBack(level, frame, direction); }
    /** The ship a block belongs to, or null on solid ground. */
    @Nullable public static UUID of(Level level, BlockPos pos) { return BRIDGE.of(level, pos); }
    /** The ship someone stands or sits on. */
    @Nullable public static UUID under(Entity e) { return BRIDGE.under(e); }
    /** Whether this is a ship's block position, also when that ship is not loaded. */
    public static boolean isShipSpace(Level level, BlockPos pos) { return BRIDGE.isShipSpace(level, pos); }
    /** A world position in a ship's own coordinates; null while the ship is not loaded. */
    @Nullable public static Vec3 aboard(Level level, UUID ship, Vec3 world) { return BRIDGE.aboard(level, ship, world); }
    @Nullable public static Vec3 ashore(Level level, UUID ship, Vec3 local) { return BRIDGE.ashore(level, ship, local); }
    /** How far the deck leans, in degrees. */
    public static double tilt(Level level, UUID ship) { return BRIDGE.tilt(level, ship); }
    /** Client only: how a ship is turned where it is drawn between two ticks. Null while it is not loaded. */
    @Nullable public static Quaternionf drawnAs(Level level, UUID ship, float partialTick) { return BRIDGE.drawnAs(level, ship, partialTick); }
    /** Client only: how far Sable, or a mod that asks it to, turns someone before they are drawn. Null if they are left upright. */
    @Nullable public static Quaternionf turnedBySable(Entity e, float partialTick) { return BRIDGE.turnedBySable(e, partialTick); }
    /** The name its crew painted on it, if any. */
    @Nullable public static String name(Level level, UUID ship) { return BRIDGE.name(level, ship); }
    /** True for a ship that still exists but is not loaded right now. */
    public static boolean isAway(ServerLevel level, UUID ship) { return BRIDGE.isAway(level, ship); }

    /** Where a ship is as a whole: the point it turns about. Null while it is not loaded. */
    @Nullable public static Vec3 place(Level level, UUID ship) { return BRIDGE.place(level, ship); }
    /** Its longer side, in blocks. */
    public static double length(Level level, UUID ship) { return BRIDGE.length(level, ship); }
    /** How wide it is, whichever way it lies. */
    public static double beam(Level level, UUID ship) { return BRIDGE.beam(level, ship); }
    /** The room it takes in the world. Null while it is not loaded. */
    @Nullable public static net.minecraft.world.phys.AABB bounds(Level level, UUID ship) { return BRIDGE.bounds(level, ship); }
    /** Whether some other ship is in there. */
    public static boolean isShipIn(Level level, net.minecraft.world.phys.AABB box, UUID but) { return BRIDGE.isShipIn(level, box, but); }
    /** Keeps a ship, and the ground under it, loaded with nobody around, or no longer. Holds over a restart. False when the ship isn't here to be asked. */
    public static boolean keep(ServerLevel level, UUID ship, boolean on) { return BRIDGE.keep(level, ship, on); }
    /** Before a world is loaded: what is saved about ships has to be known by then. */
    /** The chunks that hold its blocks. */
    public static java.util.List<net.minecraft.world.level.chunk.LevelChunk> hull(ServerLevel level, UUID ship) { return BRIDGE.hull(level, ship); }

    public static void init() {}

    /** The block an entity is in, in the coordinates of the ship it stands on. */
    public static BlockPos blockAt(Entity e) {
        UUID ship = under(e);
        Vec3 local = ship == null ? null : aboard(e.level(), ship, e.position());
        return local == null ? e.blockPosition() : BlockPos.containing(local.x, local.y + 0.05, local.z);
    }

    /** Which way to look for someone who stands square to this direction on the ship. */
    public static float yaw(Level level, BlockPos frame, Vec3 direction) {
        Vec3 d = turned(level, frame, direction);
        return (float) (Math.atan2(d.z, d.x) * 180 / Math.PI) - 90F;
    }
}
