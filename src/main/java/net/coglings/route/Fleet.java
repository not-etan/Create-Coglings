package net.coglings.route;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.card.Job;
import net.coglings.card.PunchCardItem;
import net.coglings.entity.Cogling;
import net.coglings.entity.job.Fares;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Everything of one dimension that is under way with a Cogling at the wheel.
 * <p>
 * A car is a real one wherever the world runs anyway, so where a player could see it, and at its stops. Everywhere else it is only a note in here: where it is on its way, and what it was
 * like when it was last real. Moving a note along once a second costs nothing, and no part of the world has to be loaded for it. Create's trains do it in much the same way.
 * A car is always one or the other, never both: every time it becomes a note, the car and everyone in it get a new number, and a copy with an old number, which can only come from a part of the
 * world that was saved before, is not let in.
 * <p>
 * A ship is made of blocks and really flies. It is kept loaded while it is under way, and let go as soon as nobody reports from its helm any more.
 */
public final class Fleet extends SavedData {
    private static final String NAME = "create_coglings_fleet", NUMBER = "create_coglings:trip";
    private static final TicketType<ChunkPos> NEAR = TicketType.create("create_coglings_route", java.util.Comparator.comparingLong(ChunkPos::toLong), 60);
    /** A stop with everything around it that a driver may want to use; just enough so that a car isn't put away before this has made a note of it; and the way ahead of a ship. */
    private static final int STOP = 3, HOLD = 0, AHEAD = 2;
    private static final int SILENCE = 600, WAKE = 600, NO_ROOM = 20;

    /** A car as a note. */
    private static final class Trip {
        final UUID id;
        @Nullable UUID owner;
        CompoundTag car;
        double s, left, speed;
        int dir, tension, most;
        /** At a stop, until its owner is there and it is time to look again; or with a spring that has run down on the way. */
        boolean waits, down, came;
        /** Goes on without its owner. */
        boolean away;
        /** It has a Ticket Punch: it comes as soon as somebody waits at another stop. */
        double calls;
        /** When it looks again, and when it became a note. */
        long wake, since;
        final Set<UUID> all = new HashSet<>();
        String name = "";
        @Nullable Track track;
        int refused;

        Trip(UUID id) { this.id = id; }

        /** From the card of whoever drives. Null when that can't be read any more. */
        @Nullable
        Track track(ServerLevel level) {
            if (track == null && driver(car) instanceof CompoundTag x) {
                var card = PunchCardItem.read(ItemStack.parseOptional(level.registryAccess(), x.getCompound("Card")));
                if (card.job() == Job.ROUTE && !card.route().isEmpty()) track = new Track(card.route());
            }
            return track;
        }

        /** Its spring has run down: a pack on its back winds it again, once, for the way to a dock. */
        boolean windsItself() {
            int turns = driver(car) instanceof CompoundTag x ? net.coglings.entity.Packs.wound(x, most, 20 * CoglingsConfig.DRIVE_COST.get()) : 0;
            if (turns <= 0) return false;
            tension = turns;
            return true;
        }

        Component name(ServerLevel level) {
            Component c = name.isEmpty() ? null : Component.Serializer.fromJson(name, level.registryAccess());
            return c != null ? c : net.coglings.ModRegistry.COGLING.get().getDescription();
        }
    }

    /** A real car with a driver at work. */
    private static final class Live {
        final Entity car;
        final Driver driver;
        long until;
        Live(Entity car, Driver driver) { this.car = car; this.driver = driver; }
    }

    /** What the note needs to know, from whoever is at the wheel. */
    public interface Driver {
        Cogling who();
        /** Standing at a stop with something to do there, so that everything around has to be there, too. */
        boolean isStopped();
        /** Above 0 when it only stands and waits: how long nobody needs to look after it. */
        int nap();
        double s();
        /** To the next stop; 0 at one. */
        double left();
        int dir();
        double speed();
        Track track();
    }

    /** A ship that is kept loaded, or one that lies at a stop until its owner is back. */
    private static final class Vessel {
        @Nullable UUID owner;
        BlockPos place = BlockPos.ZERO;
        boolean kept, under, away;
        /** Asked for since the world was opened. */
        boolean held;
        int tries;
        String name = "";
        long seen, waking, wake;
        @Nullable CompoundTag log;
        /** With a Ticket Punch: where the stops are at which somebody may be waiting for it. Not saved, it looks again by itself after a while. */
        @Nullable Track stops;
        double calls;
    }

    private final Map<UUID, Trip> trips = new HashMap<>();
    private final Map<UUID, Integer> numbers = new HashMap<>();
    private final Map<UUID, Vessel> ships = new HashMap<>();
    private final Map<UUID, Live> live = new HashMap<>();
    /** Cars that have turned up since the world was last saved. On disk they are still notes: after a crash those count. */
    private final Map<UUID, Trip> landed = new HashMap<>();
    /** Where cars stood at work when the world was last saved. Loaded once more when it is opened again, so that they go on. */
    private final Set<ChunkPos> stood = new HashSet<>();
    private long standBy;
    /** Only this file is being written, not the whole world. */
    private boolean alone;

    private static final SavedData.Factory<Fleet> KIND = new SavedData.Factory<>(Fleet::new, Fleet::load);

    public static Fleet of(ServerLevel level) { return level.getDataStorage().computeIfAbsent(KIND, NAME); }

    // ------------------------------------------------------------------------------------------------ who may go

    /** @param away the card says to go on without them */
    private static boolean isHere(MinecraftServer server, @Nullable UUID owner, boolean away) {
        CoglingsConfig.Away rule = CoglingsConfig.AWAY.get();
        return rule == CoglingsConfig.Away.ALWAYS || away && rule == CoglingsConfig.Away.CARD || owner == null || server.getPlayerList().getPlayer(owner) != null;
    }

    /** Whether a vehicle of this player may set off now. Those that wait outside a yard don't count, or nobody could come out of it. */
    public static boolean mayGo(ServerLevel level, @Nullable UUID owner, UUID vehicle, boolean ship, boolean away) {
        if (!isHere(level.getServer(), owner, away)) return false;
        int most = (ship ? CoglingsConfig.MOST_SHIPS : CoglingsConfig.MOST_CARS).get();
        if (most == 0 || owner == null) return true;
        int n = 0;
        for (ServerLevel l : level.getServer().getAllLevels()) {
            Fleet f = of(l);
            if (ship) { for (var e : f.ships.entrySet()) if (e.getValue().under && l.getGameTime() - e.getValue().seen <= SILENCE && owner.equals(e.getValue().owner) && !e.getKey().equals(vehicle) && !Yards.isQueued(e.getKey())) n++; }
            else {
                for (Trip t : f.trips.values()) if (!t.waits && !t.down && owner.equals(t.owner) && !t.id.equals(vehicle)) n++;
                for (Live v : f.live.values()) if (v.driver.left() > 0 && owner.equals(v.driver.who().getOwnerUUID()) && !v.car.getUUID().equals(vehicle) && !Yards.isQueued(v.car.getUUID())) n++;
            }
        }
        return n < most;
    }

    private static void tell(ServerLevel level, @Nullable UUID owner, Component text) {
        ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (p != null) p.sendSystemMessage(text);
    }

    /** For someone who wants to know where theirs are: name, and place, of each one that is on its way unseen; or only of those that need help. */
    public static List<Component> unseen(MinecraftServer server, UUID owner, boolean helpless) {
        List<Component> l = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            Fleet f = of(level);
            Component where = Component.literal(level.dimension().location().getPath().replace('_', ' '));
            for (Trip t : f.trips.values()) if (owner.equals(t.owner) && t.track(level) != null && (!helpless || t.down || t.refused > NO_ROOM)) {
                BlockPos at = BlockPos.containing(t.track.at(t.s));
                l.add(away(Component.translatable("create_coglings.route." + (t.down ? "unseen_down" : t.refused > NO_ROOM ? "unseen_no_room" : t.waits ? "unseen_waiting" : "unseen"), t.name(level), at.getX(), at.getZ(), where), t.away));
            }
            if (!helpless) for (Vessel v : f.ships.values()) if (owner.equals(v.owner))
                l.add(away(Component.translatable("create_coglings.route." + (v.under ? "unseen" : "unseen_waiting"), v.name.isBlank() ? Component.translatable("create_coglings.route.a_ship") : Component.literal(v.name), v.place.getX(), v.place.getZ(), where), v.away));
        }
        return l;
    }

    private static Component away(net.minecraft.network.chat.MutableComponent c, boolean away) {
        return away && CoglingsConfig.AWAY.get() == CoglingsConfig.Away.CARD ? c.append(" ").append(Component.translatable("create_coglings.route.runs_away").withStyle(ChatFormatting.GRAY)) : c;
    }

    /** Whoever comes back hears about those that can't get on without them. */
    public static void greets(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) for (Component c : unseen(p.server, p.getUUID(), true)) p.sendSystemMessage(c.copy().withStyle(ChatFormatting.GOLD));
    }

    /** /coglings routes: everyone may ask about their own. */
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("coglings").then(Commands.literal("routes").executes(x -> {
            ServerPlayer p = x.getSource().getPlayerOrException();
            List<Component> all = unseen(p.server, p.getUUID(), false);
            if (all.isEmpty()) all = List.of(Component.translatable("create_coglings.route.all_seen"));
            for (Component c : all) x.getSource().sendSuccess(() -> c, false);
            return 1;
        })));
    }

    /** Before the world is closed: no tick will come any more that could tell that nobody is near. */
    public static void closes(ServerStoppingEvent e) {
        for (ServerLevel level : e.getServer().getAllLevels()) {
            Fleet f = of(level);
            for (Live l : List.copyOf(f.live.values())) if (!l.car.isRemoved() && l.car.level() == level) f.put(level, l);
        }
    }

    // ------------------------------------------------------------------------------------------------ real cars

    /** Whether someone else is at work with this car, even if they have just got out. */
    public static boolean isTaken(ServerLevel level, Entity car, Cogling by) {
        Live l = of(level).live.get(car.getUUID());
        return l != null && l.driver.who() != by && l.driver.who().isAlive();
    }

    /** Every tick from the driver's seat. */
    public static void drives(ServerLevel level, Entity car, Driver driver) {
        Fleet f = of(level);
        Live l = f.live.get(car.getUUID());
        if (l == null || l.driver != driver || l.car != car) {
            f.live.put(car.getUUID(), l = new Live(car, driver));
            level.getChunkSource().addRegionTicket(NEAR, car.chunkPosition(), HOLD, car.chunkPosition());
        }
        l.until = level.getGameTime() + 40;
    }

    public static void tick(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel level) of(level).tick(level);
    }

    private void tick(ServerLevel level) {
        if (live.isEmpty() && trips.isEmpty() && ships.isEmpty() && stood.isEmpty()) return;
        if (!level.tickRateManager().runsNormally()) return; // with the game frozen the clock stands still, and a full second would never be over
        long now = level.getGameTime();
        if (!stood.isEmpty()) standBy(level, now);
        if (!live.isEmpty()) {
            for (Live l : List.copyOf(live.values())) {
                if (l.car.isRemoved() || l.car.level() != level || now > l.until) {
                    live.remove(l.car.getUUID(), l);
                    continue;
                }
                ChunkPos at = l.car.chunkPosition();
                boolean stays = l.driver.isStopped() || !CoglingsConfig.AS_DATA.get() && l.driver.nap() == 0;
                if ((now + l.car.getId()) % 20 == 0) {
                    level.getChunkSource().addRegionTicket(NEAR, at, stays ? STOP : HOLD, at);
                    if (stays && !l.driver.isStopped()) { // it really drives all the way: the next part of it has to be there in time
                        ChunkPos next = new ChunkPos(BlockPos.containing(l.driver.track().at(l.driver.s() + 32 * l.driver.dir())));
                        level.getChunkSource().addRegionTicket(NEAR, next, AHEAD, next);
                    }
                }
                if (!level.isPositionEntityTicking(l.car.blockPosition())) put(level, l);
            }
            if (!live.isEmpty()) level.resetEmptyTime(); // without players a dimension stops after a while, even where it is always loaded
        }
        for (Trip t : List.copyOf(trips.values())) if ((now + (t.id.hashCode() & 31)) % 20 == 0) move(level, t);
        if (now % 20 == 0 && !ships.isEmpty()) watch(level, now);
    }

    /** For half a minute after the world was opened. Whoever is at work there reports by then. */
    private void standBy(ServerLevel level, long now) {
        if (standBy == 0) standBy = now + WAKE;
        if (now > standBy) stood.clear();
        else if ((standBy - now) % 20 == 0) {
            for (ChunkPos at : stood) level.getChunkSource().addRegionTicket(NEAR, at, STOP, at);
            level.resetEmptyTime();
        }
    }

    /** The world stops here for want of a player: from now on it is a note. */
    private void put(ServerLevel level, Live l) {
        Entity car = l.car;
        Cogling who = l.driver.who();
        if (car.getFirstPassenger() != who || hasPlayer(car) || l.driver.track().offLine(car.position(), l.driver.s()) > 48) return;
        Trip t = new Trip(car.getUUID());
        int n = 1 + car.getSelfAndPassengers().mapToInt(e -> Math.max(numbers.getOrDefault(e.getUUID(), 0), e.getPersistentData().getInt(NUMBER))).max().orElse(0); // in another dimension it may have got further
        car.getSelfAndPassengers().forEach(e -> {
            t.all.add(e.getUUID());
            e.getPersistentData().putInt(NUMBER, n);
        });
        Cars.steer(car, false, false, 0, false);
        CompoundTag tag = new CompoundTag();
        if (!car.save(tag)) return;
        t.car = tag;
        t.owner = who.getOwnerUUID();
        t.s = l.driver.s();
        t.left = l.driver.left();
        t.dir = l.driver.dir();
        t.speed = Math.max(0.1, l.driver.speed());
        t.tension = who.tension();
        t.most = who.maxTension();
        t.waits = l.driver.nap() > 0 || l.driver.isStopped();
        t.away = who.workCard().runsAway();
        t.calls = Fares.reach(who);
        t.since = level.getGameTime();
        t.wake = t.since + l.driver.nap();
        t.name = who.hasCustomName() ? Component.Serializer.toJson(who.getCustomName(), level.registryAccess()) : "";
        t.track = l.driver.track();
        for (UUID id : t.all) numbers.put(id, n);
        trips.put(t.id, t);
        landed.remove(t.id);
        live.remove(car.getUUID());
        for (Entity e : car.getSelfAndPassengers().toList().reversed()) e.discard();
        write(level);
    }

    private static boolean hasPlayer(Entity car) {
        for (Entity e : car.getIndirectPassengers()) if (e instanceof Player) return true;
        return false;
    }

    /** At once: the part of the world it was in may be saved any time now, without it. Only this one small file, not all that the game has to save. */
    private void write(ServerLevel level) {
        setDirty();
        File dir = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT)).resolve("data").toFile();
        if (!dir.isDirectory() && !dir.mkdirs()) return; // then it is saved with everything else
        alone = true;
        try {
            save(new File(dir, NAME + ".dat"), level.registryAccess());
        } finally {
            alone = false;
        }
        if (!landed.isEmpty()) setDirty(); // those are written as notes, which they no longer are once the world is saved
    }

    // ------------------------------------------------------------------------------------------------ notes

    private void move(ServerLevel level, Trip t) {
        Track track = t.track(level);
        if (track == null || !CoglingsConfig.DRIVE.get() || !CoglingsConfig.allows(Job.ROUTE)) return;
        if (!CoglingsConfig.AS_DATA.get() && !t.waits && !t.down) { // the config was changed: real from here on
            arrive(level, t);
            return;
        }
        if (t.waits) {
            if (isTicking(level, t) ? level.getGameTime() - t.since > 60 : (level.getGameTime() >= t.wake || t.calls > 0 && Fares.called(level, track, t.s, t.calls) >= 0) && isHere(level.getServer(), t.owner, t.away)) arrive(level, t);
            return;
        }
        if (t.down) {
            if (isTicking(level, t)) arrive(level, t);
            return;
        }
        setDirty();
        t.tension -= 20 * CoglingsConfig.DRIVE_COST.get();
        if (t.tension <= 0 && !t.windsItself()) {
            t.tension = 0;
            t.down = true;
            BlockPos at = BlockPos.containing(track.at(t.s));
            tell(level, t.owner, Component.translatable("create_coglings.route.ran_down", t.name(level), at.getX(), at.getY(), at.getZ()));
            return;
        }
        double step = Math.min(20 * t.speed, t.left);
        t.s = track.wrap(t.s + step * t.dir);
        t.left -= step;
        if (t.left <= 0.01) {
            t.left = 0;
            t.waits = t.came = true;
            if (isHere(level.getServer(), t.owner, t.away)) arrive(level, t);
        } else if (level.getGameTime() - t.since > 60 && isTicking(level, t)) appear(level, t); // not to and fro at the edge of the part that runs
    }

    private static boolean isTicking(ServerLevel level, Trip t) { return level.isPositionEntityTicking(BlockPos.containing(t.track.at(t.s))); }

    /** Has the place loaded and turns up as soon as it is. */
    private void arrive(ServerLevel level, Trip t) {
        if (t.refused > NO_ROOM && level.getGameTime() % 1200 > 200) return; // something stands in its place: from time to time will do
        ChunkPos at = new ChunkPos(BlockPos.containing(t.track.at(t.s)));
        level.getChunkSource().addRegionTicket(NEAR, at, STOP, at);
        level.resetEmptyTime();
        if (isTicking(level, t)) appear(level, t);
    }

    private void appear(ServerLevel level, Trip t) {
        Vec3 at = room(level, t);
        if (at == null) {
            if (++t.refused == NO_ROOM + 1) {
                BlockPos p = BlockPos.containing(t.track.at(t.s));
                tell(level, t.owner, Component.translatable("create_coglings.route.no_room", t.name(level), p.getX(), p.getY(), p.getZ()));
            }
            return;
        }
        float yaw = t.track.yaw(t.s, t.dir);
        CompoundTag tag = t.car.copy();
        if (driver(tag) instanceof CompoundTag c) {
            CompoundTag trip = c.getCompound("Progress");
            c.putInt("Tension", t.tension);
            if (t.came) for (String k : new String[] {"Ready", "Loading", "Told"}) trip.remove(k); // a new stop
            trip.putDouble("S", t.s);
            trip.putInt("Dir", t.dir);
            trip.putDouble("Left", t.left);
            trip.putUUID("Car", t.id);
            c.put("Progress", trip);
        }
        place(tag, at, yaw);
        tag.put("Motion", doubles(Vec3.ZERO));
        if (t.left <= 0.01) for (String k : new String[] {"engineSpeed", "horizontalSpeed", "boostSpeed", "verticalSpeed"}) if (tag.contains(k)) tag.putFloat(k, 0); // it has come to a stop
        Entity car = EntityType.loadEntityRecursive(tag, level, x -> {
            x.moveTo(at.x, at.y, at.z, yaw, 0);
            return x;
        });
        trips.remove(t.id);
        if (car == null || !level.tryAddFreshEntityWithPassengers(car)) {
            t.refused++;
            trips.put(t.id, t);
            return;
        }
        t.refused = 0;
        level.resetEmptyTime();
        landed.put(t.id, t); // on disk it stays a note until the world around it is saved, too: after a crash in between, the note counts
        setDirty();
    }

    /** The one at the wheel. Others may ride along, Coglings among them. */
    @Nullable
    private static CompoundTag driver(CompoundTag car) {
        ListTag l = car.getList("Passengers", Tag.TAG_COMPOUND);
        return !l.isEmpty() && l.getCompound(0).getString("id").equals(Coglings.ID + ":cogling") ? l.getCompound(0) : null;
    }

    private static void place(CompoundTag t, Vec3 at, float yaw) {
        t.put("Pos", doubles(at));
        ListTag r = new ListTag();
        r.add(FloatTag.valueOf(yaw));
        r.add(FloatTag.valueOf(0));
        t.put("Rotation", r);
        t.putFloat("FallDistance", 0);
        for (Tag p : t.getList("Passengers", Tag.TAG_COMPOUND)) place((CompoundTag) p, at, yaw);
    }

    private static ListTag doubles(Vec3 v) {
        ListTag l = new ListTag();
        l.add(DoubleTag.valueOf(v.x));
        l.add(DoubleTag.valueOf(v.y));
        l.add(DoubleTag.valueOf(v.z));
        return l;
    }

    /** On the ground at its place on the line, or a little way back, behind whoever stands there. */
    @Nullable
    private static Vec3 room(ServerLevel level, Trip t) {
        for (double back = 0; back <= 15; back += 3) {
            double s = t.track.wrap(t.s - back * t.dir);
            Vec3 p = t.track.at(s);
            if (!level.isPositionEntityTicking(BlockPos.containing(p))) continue;
            for (double y = 2; y >= -6; y -= 0.5) {
                AABB box = AABB.ofSize(p.add(0, y + 0.8, 0), 1.6, 1.4, 1.6);
                if (level.noCollision(box) && (!level.noCollision(box.move(0, -0.55, 0)) || level.containsAnyLiquid(box.move(0, -0.55, 0)))) { // a boat's ground is water
                    if (!level.getEntities((Entity) null, box, Cars::isCar).isEmpty()) break;
                    return new Vec3(p.x, p.y + y + 0.05, p.z);
                }
            }
        }
        return null;
    }

    /** What the world has kept from before is not let in again. */
    public static void joins(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level)) return;
        Fleet f = of(level);
        if (f.numbers.isEmpty()) return;
        Entity x = e.getEntity();
        Integer n = f.numbers.get(x.getUUID());
        if (n == null) return;
        boolean noted = false;
        for (Trip t : f.trips.values()) noted |= t.all.contains(x.getUUID());
        if (noted || x.getPersistentData().getInt(NUMBER) < n) e.setCanceled(true);
    }

    // ------------------------------------------------------------------------------------------------ ships

    /** From the helm, once a second: this one is to stay loaded. "Under" means on its way; at a stop it is only kept until it leaves again. */
    public static void sails(ServerLevel level, UUID ship, @Nullable UUID owner, boolean away, boolean under, @Nullable Vec3 ahead) {
        Fleet f = of(level);
        Vessel v = f.ships.computeIfAbsent(ship, k -> new Vessel());
        Vec3 at = Ships.place(level, ship);
        if (at == null) return;
        if (!v.kept || !v.held) v.held = v.kept = Ships.keep(level, ship, true);
        v.owner = owner;
        v.away = away;
        v.under = under;
        v.seen = level.getGameTime();
        v.waking = v.tries = 0;
        v.place = BlockPos.containing(at);
        if (Ships.name(level, ship) instanceof String name) v.name = name;
        f.setDirty();
        if (ahead != null) { // loaded in good time and in the background, or the whole server waits for it
            ChunkPos next = new ChunkPos(BlockPos.containing(ahead));
            level.getChunkSource().addRegionTicket(NEAR, next, AHEAD, next);
        }
    }

    /** What the pilot of this ship has written down for the next one. */
    /** For the next seconds. */
    public static void keep(ServerLevel level, ChunkPos at, int around) { level.getChunkSource().addRegionTicket(NEAR, at, around, at); }

    @Nullable public static CompoundTag log(ServerLevel level, UUID ship) { return of(level).ships.get(ship) instanceof Vessel v ? v.log : null; }
    public static void log(ServerLevel level, UUID ship, CompoundTag t) { if (of(level).ships.get(ship) instanceof Vessel v) v.log = t; }

    /** It lies at a stop, and nobody has to keep it there: it is loaded again when its owner is back. */
    public static void rests(ServerLevel level, UUID ship, @Nullable UUID owner, boolean away, int nap, @Nullable Track stops, double calls) {
        Fleet f = of(level);
        Vessel v = f.ships.computeIfAbsent(ship, k -> new Vessel());
        Vec3 at = Ships.place(level, ship);
        if (at != null) v.place = BlockPos.containing(at);
        v.owner = owner;
        v.away = away;
        v.under = false;
        v.seen = level.getGameTime();
        v.wake = v.seen + nap;
        v.stops = stops;
        v.calls = calls;
        v.waking = v.tries = 0;
        if (Ships.name(level, ship) instanceof String name) v.name = name;
        f.setDirty();
        if (v.kept && Ships.keep(level, ship, false)) v.kept = false;
    }


    private void watch(ServerLevel level, long now) {
        boolean run = false;
        for (Iterator<Map.Entry<UUID, Vessel>> i = ships.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<UUID, Vessel> e = i.next();
            Vessel v = e.getValue();
            boolean here = Ships.place(level, e.getKey()) != null;
            if (v.kept && here) {
                run = true;
                if (v.waking != 0) { // give its pilot a moment
                    v.waking = 0;
                    v.seen = now;
                }
                if (now - v.seen <= SILENCE) continue;
                v.under = false;
                if (Ships.keep(level, e.getKey(), false)) { // nobody at the helm any more
                    i.remove();
                    setDirty();
                }
                continue;
            }
            if (v.held && !here && now - v.seen > SILENCE && !Ships.isAway(level, e.getKey())) { // taken apart, or put down on the ground: it will not come back under this name
                i.remove();
                setDirty();
                continue;
            }
            if (now - v.seen <= 40 || now < v.wake && !(v.stops != null && Fares.called(level, v.stops, v.stops.nearest(Vec3.atCenterOf(v.place)), v.calls) >= 0) || !mayGo(level, v.owner, e.getKey(), true, v.away)) continue;
            // Its owner is back, or the world was closed while it was under way: Sable knows its own ticket again only once the ship is there.
            // With the place loaded the ship is, too, and its pilot reports.
            if (v.waking == 0) v.waking = now;
            if (now - v.waking > WAKE) {
                if (v.kept && ++v.tries < 5) { // it still has a ticket to give back
                    v.waking = 0;
                    v.wake = now + 6000;
                } else i.remove();
                setDirty();
                continue;
            }
            ChunkPos at = new ChunkPos(v.place);
            level.getChunkSource().addRegionTicket(NEAR, at, STOP + 1, at);
            run = true;
        }
        if (run) level.resetEmptyTime();
    }

    // ------------------------------------------------------------------------------------------------ saving

    private static Fleet load(CompoundTag t, HolderLookup.Provider reg) {
        Fleet f = new Fleet();
        for (Tag x : t.getList("Trips", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Trip p = new Trip(c.getUUID("Id"));
            p.owner = c.hasUUID("Owner") ? c.getUUID("Owner") : null;
            p.car = c.getCompound("Car");
            p.s = c.getDouble("S");
            p.left = c.getDouble("Left");
            p.speed = c.getDouble("Speed");
            p.dir = c.getInt("Dir") < 0 ? -1 : 1;
            p.tension = c.getInt("Tension");
            p.most = c.getInt("Most");
            p.waits = c.getBoolean("Waits");
            p.down = c.getBoolean("Down");
            p.came = c.getBoolean("Came");
            p.away = c.getBoolean("Away");
            p.calls = c.getDouble("Calls");
            p.wake = c.getLong("Wake");
            p.name = c.getString("Name");
            collect(p.car, p.all);
            f.trips.put(p.id, p);
        }
        for (Tag x : t.getList("Numbers", Tag.TAG_COMPOUND)) f.numbers.put(((CompoundTag) x).getUUID("Id"), ((CompoundTag) x).getInt("N"));
        for (Tag x : t.getList("Ships", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Vessel v = new Vessel();
            v.owner = c.hasUUID("Owner") ? c.getUUID("Owner") : null;
            v.place = BlockPos.of(c.getLong("Place"));
            v.kept = c.getBoolean("Kept");
            v.under = c.getBoolean("Under");
            v.away = c.getBoolean("Away");
            v.seen = c.getLong("Seen");
            v.wake = c.getLong("Wake");
            v.log = c.contains("Log") ? c.getCompound("Log") : null;
            v.name = c.getString("Name");
            f.ships.put(c.getUUID("Id"), v);
        }
        for (long at : t.getLongArray("Stood")) f.stood.add(new ChunkPos(at));
        return f;
    }

    private static void collect(CompoundTag e, Set<UUID> into) {
        if (e.hasUUID("UUID")) into.add(e.getUUID("UUID"));
        for (Tag p : e.getList("Passengers", Tag.TAG_COMPOUND)) collect((CompoundTag) p, into);
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
        ListTag l = new ListTag();
        List<Trip> notes = new ArrayList<>(trips.values());
        if (alone) notes.addAll(landed.values());
        else landed.clear(); // everything is saved now, and the cars themselves with it
        for (Trip p : notes) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", p.id);
            if (p.owner != null) c.putUUID("Owner", p.owner);
            c.put("Car", p.car);
            c.putDouble("S", p.s);
            c.putDouble("Left", p.left);
            c.putDouble("Speed", p.speed);
            c.putInt("Dir", p.dir);
            c.putInt("Tension", p.tension);
            c.putInt("Most", p.most);
            c.putBoolean("Waits", p.waits);
            c.putBoolean("Down", p.down);
            c.putBoolean("Came", p.came);
            c.putBoolean("Away", p.away);
            if (p.calls > 0) c.putDouble("Calls", p.calls);
            c.putLong("Wake", p.wake);
            c.putString("Name", p.name);
            l.add(c);
        }
        t.put("Trips", l);
        Set<ChunkPos> at = new HashSet<>(stood);
        for (Live v : live.values()) if (!v.car.isRemoved() && (v.driver.isStopped() || !CoglingsConfig.AS_DATA.get())) at.add(v.car.chunkPosition());
        t.putLongArray("Stood", at.stream().mapToLong(ChunkPos::toLong).toArray());
        ListTag n = new ListTag();
        numbers.forEach((id, k) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", id);
            c.putInt("N", k);
            n.add(c);
        });
        t.put("Numbers", n);
        ListTag s = new ListTag();
        ships.forEach((id, v) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", id);
            if (v.owner != null) c.putUUID("Owner", v.owner);
            c.putLong("Place", v.place.asLong());
            c.putBoolean("Kept", v.kept);
            c.putBoolean("Under", v.under);
            c.putBoolean("Away", v.away);
            c.putLong("Seen", v.seen);
            c.putLong("Wake", v.wake);
            c.putString("Name", v.name);
            if (v.log != null) c.put("Log", v.log);
            s.add(c);
        });
        t.put("Ships", s);
        return t;
    }
}
