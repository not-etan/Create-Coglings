package net.coglings.ships;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinhelpers.camera.camera_rotation.EntitySubLevelRotationHelper;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import net.coglings.Coglings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/** Only loaded when Sable is there. Mostly its small public library; Sable itself is asked for one thing, ships by their id. */
final class SableShips implements Ships.Bridge {
    private static final SableCompanion SABLE = SableCompanion.INSTANCE;
    private boolean containers = true, turns = true;

    static Ships.Bridge create() {
        SableShips s = new SableShips();
        try {
            Kept.init();
        } catch (LinkageError e) { s.unknown(e); }
        return s;
    }

    /** Apart, so that a version without tickets costs no more than the routes. */
    private static final class Kept {
        static final SubLevelLoadingTicketType<Unit> ROUTE = SubLevelLoadingTicketType.create(Coglings.id("route"), Unit.CODEC);
        static void init() {}
        static void set(ServerSubLevelContainer c, ServerSubLevel s, boolean on) {
            if (on) c.addForceLoadTicket(s, ROUTE, Unit.INSTANCE);
            else c.removeForceLoadTicket(s, ROUTE, Unit.INSTANCE);
        }
    }

    @Override public boolean works() { return true; }
    @Override public boolean keep(ServerLevel level, UUID ship, boolean on) {
        if (containers) try {
            ServerSubLevelContainer c = SubLevelContainer.getContainer(level);
            if (c == null || !(c.getSubLevel(ship) instanceof ServerSubLevel s)) return false;
            Kept.set(c, s, on);
            return true;
        } catch (LinkageError e) { unknown(e); }
        return false;
    }

    @Override public Vec3 place(Level level, UUID ship) {
        Pose3dc p = pose(level, ship);
        return p == null ? null : new Vec3(p.position().x(), p.position().y(), p.position().z());
    }

    @Override public double length(Level level, UUID ship) {
        SubLevelAccess s = find(level, ship);
        return s == null ? 0 : Math.max(s.boundingBox().maxX() - s.boundingBox().minX(), s.boundingBox().maxZ() - s.boundingBox().minZ());
    }

    @Override public double beam(Level level, UUID ship) {
        if (!(find(level, ship) instanceof dev.ryanhcode.sable.sublevel.SubLevel s)) return length(level, ship);
        var b = s.getPlot().getBoundingBox();
        return Math.min(b.maxX() - b.minX(), b.maxZ() - b.minZ()) + 1;
    }

    @Override public net.minecraft.world.phys.AABB bounds(Level level, UUID ship) {
        SubLevelAccess s = find(level, ship);
        return s == null ? null : new net.minecraft.world.phys.AABB(s.boundingBox().minX(), s.boundingBox().minY(), s.boundingBox().minZ(), s.boundingBox().maxX(), s.boundingBox().maxY(), s.boundingBox().maxZ());
    }

    @Override public boolean isShipIn(Level level, net.minecraft.world.phys.AABB box, UUID but) {
        for (SubLevelAccess s : SABLE.getAllIntersecting(level, new dev.ryanhcode.sable.companion.math.BoundingBox3d(box))) if (!s.getUniqueId().equals(but)) return true;
        return false;
    }

    @Override public Vec3 toLocal(Level level, BlockPos frame, Vec3 world) {
        SubLevelAccess s = SABLE.getContaining(level, frame);
        return s == null ? world : s.logicalPose().transformPositionInverse(world);
    }

    @Override public Vec3 toWorld(Level level, BlockPos frame, Vec3 local) {
        SubLevelAccess s = SABLE.getContaining(level, frame);
        return s == null ? local : s.logicalPose().transformPosition(local);
    }

    @Override public java.util.List<net.minecraft.world.level.chunk.LevelChunk> hull(ServerLevel level, UUID ship) {
        if (containers) try {
            ServerSubLevelContainer c = SubLevelContainer.getContainer(level);
            if (c == null || !(c.getSubLevel(ship) instanceof ServerSubLevel s)) return java.util.List.of();
            java.util.List<net.minecraft.world.level.chunk.LevelChunk> l = new java.util.ArrayList<>();
            for (var h : s.getPlot().getLoadedChunks()) if (h.getChunk() != null) l.add(h.getChunk());
            return l;
        } catch (LinkageError e) { unknown(e); }
        return java.util.List.of();
    }

    @Override public Vec3 drawn(Level level, BlockPos frame, Vec3 local, float pt) {
        SubLevelAccess s = SABLE.getContaining(level, frame);
        if (s == null) return local;
        return (s instanceof ClientSubLevelAccess c ? c.renderPose(pt) : s.logicalPose()).transformPosition(local);
    }

    @Override public Vec3 turned(Level level, BlockPos frame, Vec3 d) {
        SubLevelAccess s = SABLE.getContaining(level, frame);
        return s == null ? d : vec(s.logicalPose().transformNormal(new Vector3d(d.x, d.y, d.z), new Vector3d()));
    }

    @Override public Vec3 turnedBack(Level level, BlockPos frame, Vec3 d) {
        SubLevelAccess s = SABLE.getContaining(level, frame);
        return s == null ? d : vec(s.logicalPose().transformNormalInverse(new Vector3d(d.x, d.y, d.z), new Vector3d()));
    }

    private static Vec3 vec(Vector3d v) { return new Vec3(v.x, v.y, v.z); }

    @Override public UUID of(Level level, BlockPos pos) {
        SubLevelAccess s = SABLE.getContaining(level, pos);
        return s == null ? null : s.getUniqueId();
    }

    @Override public UUID under(Entity e) {
        SubLevelAccess s = SABLE.getTrackingOrVehicleSubLevel(e);
        return s == null ? null : s.getUniqueId();
    }

    @Override public boolean isShipSpace(Level level, BlockPos pos) { return SABLE.isInPlotGrid(level, pos); }

    @Override public Vec3 aboard(Level level, UUID ship, Vec3 world) {
        Pose3dc p = pose(level, ship);
        return p == null ? null : p.transformPositionInverse(world);
    }

    @Override public Vec3 ashore(Level level, UUID ship, Vec3 local) {
        Pose3dc p = pose(level, ship);
        return p == null ? null : p.transformPosition(local);
    }

    @Override public double tilt(Level level, UUID ship) {
        Pose3dc p = pose(level, ship);
        return p == null ? 0 : Math.toDegrees(Math.acos(Math.clamp(p.transformNormal(new Vector3d(0, 1, 0), new Vector3d()).y, -1, 1)));
    }

    @Override public Quaternionf drawnAs(Level level, UUID ship, float pt) {
        SubLevelAccess s = find(level, ship);
        return s == null ? null : new Quaternionf((s instanceof ClientSubLevelAccess c ? c.renderPose(pt) : s.logicalPose()).orientation());
    }

    /** Apart, because there is no such class on a server. */
    private static final class Drawn {
        static Quaterniond turn(Entity e, float pt) {
            return EntitySubLevelRotationHelper.getEntityOrientation(e, s -> ((ClientSubLevel) s).renderPose(), pt, EntitySubLevelRotationHelper.Type.ENTITY);
        }
    }

    @Override public Quaternionf turnedBySable(Entity e, float pt) {
        if (turns) try {
            Quaterniond q = Drawn.turn(e, pt);
            return q == null ? null : new Quaternionf(q);
        } catch (LinkageError x) {
            turns = false;
            Coglings.LOG.warn("This version of Sable doesn't say how it turns who is aboard: hands may miss what they hold on a leaning ship", x);
        }
        return null;
    }

    @Override public boolean isAway(ServerLevel level, UUID ship) {
        if (containers) try {
            ServerSubLevelContainer c = SubLevelContainer.getContainer(level);
            return c != null && c.getSubLevel(ship) == null && c.getHoldingChunkMap() != null && c.getHoldingChunkMap().getHoldingSubLevel(ship) != null;
        } catch (LinkageError e) { unknown(e); }
        return false;
    }

    @Override public String name(Level level, UUID ship) {
        SubLevelAccess s = find(level, ship);
        return s == null ? null : s.getName();
    }

    private Pose3dc pose(Level level, UUID ship) {
        SubLevelAccess s = find(level, ship);
        return s == null ? null : s.logicalPose();
    }

    private SubLevelAccess find(Level level, UUID ship) {
        if (containers) try {
            SubLevelContainer c = SubLevelContainer.getContainer(level);
            return c == null ? null : c.getSubLevel(ship);
        } catch (LinkageError e) { unknown(e); }
        return null;
    }

    /** These two calls go past Sable's stable library, so a later version may lack them. */
    private void unknown(LinkageError e) {
        containers = false;
        Coglings.LOG.warn("This version of Sable can't be asked for ships by id: Coglings won't hold on while their ship is unloaded", e);
    }
}
