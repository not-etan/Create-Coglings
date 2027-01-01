package net.coglings.entity.job;

import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.WorkCard;
import net.coglings.entity.Cogling;
import net.coglings.route.Fleet;
import net.coglings.route.Track;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Goes along the route on its card, from stop to stop. What is the same by car, by ship and on foot: the stops, and when to leave them. */
abstract class RouteJob extends WorkJob {
    /** How long it stays awake at a stop where it only waits for something, with nobody around, and how long it then sleeps until it looks again. */
    private static final int AWAKE = 200, NAP = 1200;
    @Nullable protected final Track track;
    /** Ticks since it came to this stop, and since there was last something to do. */
    protected int here, idle;
    /** Why it is still at this stop. */
    @Nullable protected Hold hold;
    /** It has been here for as long as the card says. */
    protected boolean ready;
    /** Its owner knows why it doesn't leave. */
    protected boolean told;

    RouteJob(Cogling c, WorkCard card, boolean flat) {
        super(c, card);
        track = card.route().isEmpty() ? null : new Track(card.route(), flat);
    }

    protected ServerLevel level() { return (ServerLevel) c.level(); }
    @Override public boolean wantsFull() { return hold == Hold.WINDING; }

    /** What keeps it at this stop; null when it can go. */
    enum Hold { BUSY, TIME, SIGNAL, WINDING, OWNER, CONTROLS }

    /** @param busy it has something to do here; @param vehicle its own id, or null on foot; @param ticks how long it takes to the next stop, as far as it knows; @param cost of each of them */
    @Nullable
    protected Hold reason(boolean busy, @Nullable java.util.UUID vehicle, boolean ship, double ticks, double cost) {
        here++;
        idle = busy ? 0 : idle + 1;
        if (busy) return Hold.BUSY;
        if (!ready && here < card.interval() * 20) return Hold.TIME;
        ready = true;
        int signal = signal();
        if (signal == UNKNOWN || signal >= 0 && !says(lookout, signal)) return Hold.SIGNAL; // one out of its range is about another stop
        // better here than somewhere on the way; what a pack on its back can wind counts as well. A dock takes nobody in who is almost full
        double needs = Math.clamp(1.15 * ticks * cost - c.packs().turns(), 0.06 * c.maxTension(), 0.9 * c.maxTension());
        if (c.tension() < needs) {
            if (!told) tell(Component.translatable("create_coglings.route.needs_winding", c.getDisplayName(), stopName(), place(c.position())));
            told = true;
            if (!ship && vehicle != null && here % 20 == 0) Fleet.keep(level(), c.chunkPosition(), 4); // with nobody around, only the places next to it work, and the dock may be a bit further off
            return Hold.WINDING;
        }
        if (vehicle != null && !Fleet.mayGo(level(), c.getOwnerUUID(), vehicle, ship, card.runsAway())) return Hold.OWNER; // on foot it is one of the crew: it works where the world runs, whoever is there
        told = false;
        return null;
    }

    private static final int UNKNOWN = -2;

    /** With nobody around, the signal may be further off than what is kept loaded for a stop. It still counts, so it is loaded as well. */
    private int signal() {
        if (lookout == null || !c.inWorkRange(lookout.pos()) || !lookout.isHere(level())) return -1;
        if (lookout.ship().isPresent() || ticking(lookout.pos())) return sight(lookout);
        if (!keepsLoaded()) return -1;
        if (here % 20 == 0 || idle < 2) Fleet.keep(level(), new net.minecraft.world.level.ChunkPos(lookout.pos()), 1);
        return level().isLoaded(lookout.pos()) ? net.coglings.machine.Signals.read(level(), lookout.pos(), lookout.side()) : UNKNOWN;
    }

    /** A vehicle keeps what it needs at a stop loaded. Whoever walks doesn't. */
    protected boolean keepsLoaded() { return true; }

    /** It leaves this stop. */
    protected void go() {
        here = idle = 0;
        ready = false;
    }

    /** 0, or for how long nobody has to keep this place loaded for it. */
    protected int nap(@Nullable Hold h) { return h == null || h == Hold.BUSY || h == Hold.TIME || idle < AWAKE ? 0 : h == Hold.OWNER ? NAP / 6 : NAP; }

    protected abstract double place();

    protected Component stopName() {
        int n = track.stopAt(place());
        return n < 0 ? Component.translatable("create_coglings.route.between") : Component.translatable("create_coglings.route.stop", n + 1, track.stopCount());
    }

    /** The more often it got stuck in one place, the longer it waits before it tries again. */
    protected static int patience(int fails) { return 1200 * new int[] {1, 2, 5, 10}[Math.min(fails, 3)]; }

    protected static String place(Vec3 at) { return BlockPos.containing(at).toShortString(); }

    protected void tell(Component text) {
        ServerPlayer p = c.getOwnerUUID() == null ? null : level().getServer().getPlayerList().getPlayer(c.getOwnerUUID());
        if (p != null) p.sendSystemMessage(text);
    }

    /** For goggles; only sent on when it changes, so in round numbers. */
    protected void tellWay(double left) {
        int blocks = left < 50 ? (int) left / 10 * 10 + 10 : (int) Math.round(left / 50) * 50;
        c.setAt(Component.translatable("create_coglings.goggles.on_the_way", blocks));
    }

    protected void tellStop(Hold h) {
        c.setAt(Component.translatable("create_coglings.goggles.at_stop." + h.name().toLowerCase(java.util.Locale.ROOT), stopName()));
    }

    protected static boolean mayDrive() { return CoglingsConfig.DRIVE.get(); }
}
