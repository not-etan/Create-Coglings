package net.coglings.entity;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import javax.annotation.Nullable;
import net.coglings.Channel;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** A Link Antenna: a Redstone Link that is on while its Cogling works. A guard's is on only while it fights. */
public final class Antenna implements IRedstoneLinkable {
    /** It stays on this long after the last stroke of work, or a door would clap at every chest of a hauler. And how often it tells the Links around where it is now. */
    private static final int HOLD = 40, TELL = 20;
    private final Cogling c;
    @Nullable private Channel channel;
    /** The world whose network it is in. */
    @Nullable private Level in;
    private int left, power;

    Antenna(Cogling c) { this.c = c; }

    @Nullable public Channel channel() { return channel; }
    public boolean isSending() { return power > 0; }

    void tune(@Nullable Channel to) {
        leave();
        channel = to;
    }

    void tick() {
        if (!c.has(Upgrade.ANTENNA) || channel == null) {
            leave();
            return;
        }
        if (in != c.level()) {
            leave();
            in = c.level();
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(in, this);
        }
        if (works()) left = HOLD;
        else if (left > 0) left--;
        int now = left > 0 ? 15 : 0;
        if (now == power && (now == 0 || c.tickCount % TELL != 0)) return;
        if (now != power) c.showSending(now > 0);
        power = now;
        Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(in, this);
    }

    private boolean works() {
        if (c.tension() <= 0 || c.isPaused() || c.isAtDock()) return false;
        CoglingStatus s = c.status();
        if (c.shownJob() == Job.GUARD) return s == CoglingStatus.FIGHTING;
        return switch (s) {
            case WORKING, CRANKING, STEERING, FIGHTING, FISHING, CONDUCTING, DRIVING -> true;
            case WALKING, ON_CHAIN, AT_LIFT, IN_LIFT -> c.hasJob();
            default -> false;
        };
    }

    /** Broken, picked up or no longer loaded: nothing may stay switched on by someone who isn't there. */
    void leave() {
        if (in == null) return;
        Level was = in;
        in = null;
        if (power > 0) c.showSending(false);
        power = left = 0;
        Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(was, this);
    }

    @Override public int getTransmittedStrength() { return power; }
    @Override public void setReceivedStrength(int strength) {}
    @Override public boolean isListening() { return false; }
    @Override public boolean isAlive() { return in != null && !c.isRemoved() && c.level() == in; }
    @Override public Couple<Frequency> getNetworkKey() { return channel == null ? Couple.create(Frequency.EMPTY, Frequency.EMPTY) : channel.key(); }
    @Override public BlockPos getLocation() { return c.blockPosition(); }
}
