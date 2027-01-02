package net.coglings.entity;

import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Server side: when a Cogling has something to say about its work. Someone who is always busy, or always stuck, should not say it all the time. */
final class Chatter {
    /** So long something has to be wrong before it asks. Full chests often have room again a moment later. */
    private static final int STUMPED = 40, FULL = 200;
    /** The pause after a question doubles each time up to the longest, and is short again after a while without trouble. */
    private static final int AGAIN = 600, SELDOM = 6000, CALM = 1200;
    /** A happy noise only for a stretch of work this long, once there has been nothing to do for so long, and not again for a while. */
    private static final int STRETCH = 600, QUIET = 200, NEXT_CHEER = 2400;
    private static final int NEXT_SHIFT = 2400;

    private final Cogling c;
    private int stumped, pause = AGAIN, nextAsk, trouble = -CALM;
    private boolean asked;
    private int began = -1, worked, quiet, nextCheer, nextShift;
    private boolean renamed;
    @Nullable private Component oldName;

    Chatter(Cogling c) {
        this.c = c;
    }

    /** A new card: what was wrong with the old one doesn't count any more. */
    void fresh() {
        stumped = 0;
        pause = AGAIN;
        nextAsk = c.tickCount + STUMPED;
        asked = false;
        began = -1;
    }

    /** It turns to its other card. Most of the time it only has a quick look at the first one, every half a minute, and that is not worth a noise each time. */
    void shift() {
        if (c.tickCount < nextShift) return;
        c.say(Noise.SHIFT);
        nextShift = c.tickCount + NEXT_SHIFT;
    }

    /** It is told when whoever types the name is done with it. */
    void renamed(@Nullable Component old) {
        if (!renamed) oldName = old;
        renamed = true;
    }

    void tick() {
        CoglingStatus s = c.status();
        if (s == CoglingStatus.NOTHING && c.lacksRoom()) s = CoglingStatus.BLOCKED;
        ask(s);
        cheer(s);
        if (renamed && c.tickCount % 5 == 0 && !isBeingNamed()) {
            renamed = false;
            if (c.getCustomName() != null && !Objects.equals(c.getCustomName(), oldName)) c.say(Noise.NAMED);
        }
    }

    private boolean isBeingNamed() {
        for (Player p : c.level().players()) if (p.containerMenu instanceof LookMenu m && m.isFor(c)) return true;
        return false;
    }

    private static boolean isTrouble(CoglingStatus s) {
        return switch (s) { case BLOCKED, UNREACHABLE, STUCK, GONE, UNFIT, FORBIDDEN, DRY, NO_ROD -> true; default -> false; };
    }

    private void ask(CoglingStatus s) {
        int now = c.tickCount;
        if (isTrouble(s)) {
            trouble = now;
            boolean full = s == CoglingStatus.BLOCKED;
            if (++stumped < (full ? FULL : STUMPED) || now < nextAsk || full && asked) return; // some chests are meant to be full: that is worth one question, not one every few minutes
            c.say(Noise.PUZZLED);
            asked = true;
            nextAsk = now + pause;
            pause = Math.min(2 * pause, SELDOM);
        } else {
            if (s != CoglingStatus.WALKING && s != CoglingStatus.DOCKED) { // on its way it may only be trying again
                stumped = 0;
                asked = false;
            }
            if (now - trouble > CALM) pause = AGAIN;
        }
    }

    private void cheer(CoglingStatus s) {
        int now = c.tickCount;
        switch (s) {
            case WORKING -> {
                if (began < 0) began = now;
                worked = now;
                quiet = 0;
            }
            case NOTHING, RESTING, WATCHING -> {
                if (began < 0 || ++quiet < QUIET) return;
                if (worked - began >= STRETCH && now >= nextCheer && comesToAnEnd()) {
                    c.say(Noise.DONE);
                    nextCheer = now + NEXT_CHEER;
                }
                began = -1;
                quiet = 0;
            }
            case PAUSED, UNWOUND, AT_EASE, OFF_SHIFT, AT_THE_POOL, BRACED, IDLE -> began = -1;
            default -> {}
        }
    }

    /** A machine, a watch or a route is never done. */
    private boolean comesToAnEnd() {
        return switch (c.workCard().job()) { case HAUL, HARVEST, GATHER, MAINTAIN, HERD -> true; default -> false; };
    }
}
