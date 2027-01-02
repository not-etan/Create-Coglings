package net.coglings.entity.job;

import com.simibubi.create.AllItems;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/** The mechanic of a party: while its player stands still it winds the others from its Winding Pack, itself last of all, and hammers out dents with the andesite alloy in its arms. */
public final class Tending {
    private static final int TURNS = 50, BLOW = 40, LOOK_EVERY = 10, GIVE_UP = 200;
    private static final double CLOSE = 1.7, LOW = 0.5, FULL_AGAIN = 0.95;
    private final Cogling c;
    @Nullable private Cogling mate;
    private boolean winds;
    private int look, swing, way;
    private long shy;

    public Tending(Cogling c) { this.c = c; }

    public void stop() {
        mate = null;
        swing = way = 0;
    }

    /** With its hands on someone. */
    public boolean isBusy() { return mate != null; }

    /** Null when nobody needs it. */
    @Nullable
    public CoglingStatus tick(List<Cogling> party) {
        if (mate != null && !stillNeeds(mate)) stop();
        if (mate == null) {
            if (look-- > 0 || c.level().getGameTime() < shy) return null;
            look = LOOK_EVERY;
            choose(party);
            if (mate == null) return null;
        }
        BlockPos at = Ships.blockAt(mate);
        if (mate != c && c.distanceToSqr(mate) > CLOSE * CLOSE) switch (++way > GIVE_UP ? Travel.Result.FAILED : c.travel().upTo(at)) {
            case MOVING -> {
                swing = 0;
                return CoglingStatus.WALKING;
            }
            case FAILED -> {
                shy = c.level().getGameTime() + GIVE_UP;
                stop();
                return null;
            }
            case ARRIVED -> { } // as near as it gets
        }
        way = 0;
        c.travel().stop();
        if (mate != c) c.face(at);
        if (++swing % 10 == 5) c.swing(at);
        if (winds) {
            int turn = Math.min(Math.min(c.packs().spare(), mate.maxTension() - mate.tension()), Math.max(1, mate.maxTension() / (2 * TURNS)));
            c.packs().setCharge(c.packs().charge() - turn);
            mate.rewind(turn);
            mate.turnKey();
        } else if (swing >= BLOW) {
            swing = 0;
            takeAlloy();
            mate.patch(CoglingsConfig.REPAIR.get().floatValue());
        }
        return CoglingStatus.WORKING;
    }

    private void choose(List<Cogling> party) {
        double least = Double.MAX_VALUE;
        for (Cogling m : party) {
            boolean low = canWind() && m.wound() < LOW, dented = hasAlloy() && isDented(m);
            if (!low && !dented || m.isAtDock() || m.isPassenger() || m.distanceToSqr(c) > 10 * 10) continue;
            double cost = (low ? 100 * m.wound() : 200) + (m == c ? 150 : 0);
            if (cost >= least) continue;
            least = cost;
            mate = m;
            winds = low;
        }
    }

    private boolean stillNeeds(Cogling m) {
        return m.isAlive() && !m.isPassenger() && !m.isAtDock() && m.distanceToSqr(c) < 12 * 12 && (winds ? canWind() && m.wound() < (swing > 0 ? FULL_AGAIN : LOW) : hasAlloy() && isDented(m));
    }

    private boolean canWind() { return c.packs().spare() > 0; }
    private static boolean isDented(Cogling m) { return m.getHealth() <= m.getMaxHealth() - Math.min(CoglingsConfig.REPAIR.get(), m.getMaxHealth() / 2); }
    private boolean hasAlloy() { return c.load().getItems().stream().anyMatch(s -> s.is(AllItems.ANDESITE_ALLOY.get())); }

    private void takeAlloy() {
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (!s.is(AllItems.ANDESITE_ALLOY.get())) continue;
            s.shrink(1);
            if (s.isEmpty()) c.load().setItem(i, ItemStack.EMPTY);
            c.loadChanged();
            return;
        }
    }
}
