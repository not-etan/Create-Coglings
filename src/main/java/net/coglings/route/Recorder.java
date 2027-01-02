package net.coglings.route;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.Job;
import net.coglings.card.PunchCardItem;
import net.coglings.card.Route;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A player goes along a route once, by car, by ship or on foot, and this keeps the way. It is kept here and not on the card, which would otherwise be sent around with every step. */
public final class Recorder {
    private static final Map<UUID, Recorder> ALL = new HashMap<>();
    private static final int EVERY = 4, SHORTEST = 16, BACK_AGAIN = 12, ON_FOOT = 64;
    private static final double STEP = 2, LEAP = 48;

    private final ResourceKey<Level> in;
    private final List<Vec3> way = new ArrayList<>();
    private final List<Integer> stops = new ArrayList<>();
    private double length, sailed;
    /** It has been in or on a vehicle: from then on only the vehicle's way counts, and nobody's way on foot around it. */
    private boolean rode, full;
    /** The vehicle, and where it was, at the last look. */
    @Nullable private UUID carrier;
    private Vec3 seen;

    private Recorder(ServerPlayer p) {
        in = p.level().dimension();
        carrier = carrier(p);
        rode = carrier != null;
        way.add(seen = place(p));
    }

    /** A car on the deck of a ship is still a car. */
    @Nullable
    private static UUID ship(ServerPlayer p) { return Cars.isCar(p.getRootVehicle()) ? null : Ships.under(p); }

    /** Null on foot. */
    @Nullable
    private static UUID carrier(ServerPlayer p) { return ship(p) instanceof UUID ship ? ship : p.isPassenger() ? p.getRootVehicle().getUUID() : null; }

    /** Where the vehicle is, or the player on foot. */
    private static Vec3 place(ServerPlayer p) {
        UUID ship = ship(p);
        Vec3 at = ship == null ? null : Ships.place(p.level(), ship);
        return at != null ? at : p.getRootVehicle().position();
    }

    /** Where whatever is on this way is now. */
    private Vec3 now(ServerPlayer p) { return rode && carrier(p) == null ? seen : place(p); }

    @Nullable private static Recorder of(ServerPlayer p) { return ALL.get(p.getUUID()); }
    public static boolean isOn(ServerPlayer p) { return of(p) != null; }
    /** In blocks; -1 for someone who isn't recording. */
    public static int length(ServerPlayer p) { return of(p) instanceof Recorder r ? (int) r.length : -1; }
    /** Nothing has carried them so far: a way like that is one to walk. */
    public static boolean isOnFoot(ServerPlayer p) { return of(p) instanceof Recorder r && !r.rode; }
    public static int stops(ServerPlayer p) { return of(p) instanceof Recorder r ? r.stops.size() : 0; }

    public static void start(ServerPlayer p) {
        ALL.put(p.getUUID(), new Recorder(p));
        p.displayClientMessage(Component.translatable("create_coglings.route.started").withStyle(ChatFormatting.GREEN), true);
    }

    public static void drop(ServerPlayer p) { ALL.remove(p.getUUID()); }

    public static void mark(ServerPlayer p) {
        Recorder r = of(p);
        if (r == null) return;
        r.add(r.now(p), ship(p) != null);
        int here = r.way.size() - 1;
        if (here == 0 || r.stops.contains(here) || r.stops.size() >= Route.MAX_STOPS - 2) {
            p.displayClientMessage(Component.translatable("create_coglings.route.no_stop_here").withStyle(ChatFormatting.RED), true);
            return;
        }
        r.stops.add(here);
        p.displayClientMessage(Component.translatable("create_coglings.route.stop_added", r.stops.size(), (int) r.length).withStyle(ChatFormatting.GREEN), true);
    }

    /** Null when it was too short to be one. The recording ends either way. */
    @Nullable
    public static Route finish(ServerPlayer p) {
        Recorder r = ALL.remove(p.getUUID());
        if (r == null) return null;
        r.add(r.now(p), ship(p) != null);
        if (r.length < SHORTEST || r.way.size() < 2) return null;
        // a ship needs room to come round, and nobody parks in exactly the same place
        boolean sails = r.sailed > r.length / 2, round = r.length > 64 && r.way.get(r.way.size() - 1).distanceTo(r.way.get(0)) < (sails ? 2 * BACK_AGAIN : BACK_AGAIN);
        List<Integer> stops = r.stops.stream().filter(i -> i < r.way.size() - 1).toList();
        Route route = Track.simplify(r.way, stops, sails ? 4 : 1, sails ? 3 : 1, round); // a climb is there for a reason
        return route.isEmpty() || route.length() < SHORTEST ? null : route;
    }

    private void add(Vec3 at, boolean sails) {
        double d = at.distanceTo(way.get(way.size() - 1));
        if (d < 0.5 || length >= CoglingsConfig.ROUTE_LENGTH.get()) return;
        way.add(at);
        length += d;
        if (sails) sailed += d;
    }

    /** Aboard for the first time: the way there on foot isn't part of it, unless it was the way itself. */
    private void boards(Vec3 at) {
        rode = true;
        if (length > ON_FOOT) return;
        way.clear();
        stops.clear();
        length = 0;
        way.add(at);
        seen = at;
    }

    public static void tick(PlayerTickEvent.Post e) {
        if (ALL.isEmpty() || !(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0) return;
        Recorder r = of(p);
        if (r == null) return;
        if (p.level().dimension() != r.in) {
            stop(p, "left");
            return;
        }
        Vec3 at = place(p);
        UUID in = carrier(p);
        if (in != null && !r.rode) r.boards(at);
        if (in != null || !r.rode) {
            // nothing drives through a teleporter; but the middle of a long ship is far from its gangway
            if (at.distanceTo(r.seen) > LEAP + (in != null && !in.equals(r.carrier) && ship(p) != null ? Ships.length(p.level(), in) : 0)) {
                stop(p, "leapt");
                return;
            }
            r.seen = at;
            r.carrier = in;
            if (at.distanceTo(r.way.get(r.way.size() - 1)) >= STEP) r.add(at, ship(p) != null);
        }
        if (!r.full && r.length >= CoglingsConfig.ROUTE_LENGTH.get()) {
            r.full = true;
            p.sendSystemMessage(Component.translatable("create_coglings.route.full", (int) r.length).withStyle(ChatFormatting.GOLD));
        }
        if (p.tickCount % 20 == 0 && PunchCardItem.read(p.getMainHandItem()).job() == Job.ROUTE && p.getMainHandItem().getItem() instanceof PunchCardItem) {
            boolean full = r.length >= CoglingsConfig.ROUTE_LENGTH.get();
            p.displayClientMessage(full ? Component.translatable("create_coglings.route.longest", (int) r.length).withStyle(ChatFormatting.RED)
                : Component.translatable("create_coglings.route.recording", (int) r.length, r.stops.size()).withColor(0xFF6B5B), true);
        }
    }

    private static void stop(ServerPlayer p, String why) {
        drop(p);
        p.displayClientMessage(Component.translatable("create_coglings.route." + why).withStyle(ChatFormatting.RED), false);
    }

    public static void left(PlayerEvent.PlayerLoggedOutEvent e) {
        ALL.remove(e.getEntity().getUUID());
        net.coglings.entity.Passengers.forget(e.getEntity().getUUID());
    }
    public static void ended(ServerStoppedEvent e) { ALL.clear(); }
}
