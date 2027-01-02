package net.coglings.entity;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import javax.annotation.Nullable;
import net.coglings.Channel;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Something a Cogling wears that belongs to a network of Redstone Links and comes along wherever it goes. */
abstract class Radio implements IRedstoneLinkable {
    protected final Cogling c;
    @Nullable private Channel channel;
    /** The world whose network it is in. */
    @Nullable private Level in;

    Radio(Cogling c) { this.c = c; }

    @Nullable public Channel channel() { return channel; }

    void tune(@Nullable Channel to) {
        leave();
        channel = to;
    }

    protected abstract boolean isWorn();

    /** Every tick. False when there is nothing to do with Links. */
    protected boolean join() {
        if (channel == null || !isWorn()) {
            leave();
            return false;
        }
        if (in != c.level()) {
            leave();
            in = c.level();
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(in, this);
        }
        return true;
    }

    /** The Links around hear of it: what it says, and where it is now. */
    protected void tell() { Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(in, this); }

    /** What it was before it was in any network. */
    protected void silence() {}

    /** Broken, picked up or no longer loaded: nothing may stay switched on by someone who isn't there. */
    void leave() {
        if (in == null) return;
        Level was = in;
        in = null;
        silence();
        Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(was, this);
    }

    @Override public boolean isAlive() { return in != null && !c.isRemoved() && c.level() == in; }
    @Override public Couple<Frequency> getNetworkKey() { return channel == null ? Couple.create(Frequency.EMPTY, Frequency.EMPTY) : channel.key(); }
    @Override public BlockPos getLocation() { return c.blockPosition(); }
}
