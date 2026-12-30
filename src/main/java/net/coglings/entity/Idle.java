package net.coglings.entity;

import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.JukeboxBlock;

/** Client only: what it does with its time when there is nothing to do. Every client makes that up by itself, from the status and the number of the Cogling. */
public final class Idle {
    public static final int DOWN = 0, LOOK = 1, POLISH = 2, STRETCH = 3, NOD = 4, DANCE = 5;
    private static final int WAIT = 200, TURN = 150, DONE = 115, EARSHOT = 5;
    /** How far it is into each of them, 0 to 1, now and a tick ago. */
    public final float[] now = new float[6], before = new float[6];
    /** Ticks since the present one began. */
    public int age;
    private int since, last = -1;
    @Nullable private BlockPos music;

    void hear(BlockPos pos, boolean on) { music = on ? pos.immutable() : null; }

    void tick(Cogling c, boolean calm) {
        boolean down = false;
        int does = -1;
        since = calm && CoglingsConfig.IDLE_POSES.get() ? since + 1 : 0;
        if (music != null && c.tickCount % 20 == 0 && !(c.level().getBlockState(music).getBlock() instanceof JukeboxBlock && Ships.centre(c.level(), music).closerThan(c.position(), EARSHOT))) music = null;
        int t = since - WAIT - c.getId() * 37 % WAIT;
        if (since > 0 && music != null) does = DANCE;
        else if (t >= 0) {
            int turn = t / TURN, pick = Math.floorMod(Mth.murmurHash3Mixer(c.getId() * 31 + turn), 8);
            down = turn >= 2 && turn % 8 != 0;
            if (t % TURN < DONE) does = turn % 8 == 0 ? STRETCH : pick < 2 ? LOOK : down ? pick < 5 ? NOD : -1 : pick < 5 ? POLISH : pick == 5 ? STRETCH : -1;
        }
        age = does == last ? age + 1 : 0;
        last = does;
        for (int i = 0; i < now.length; i++) {
            before[i] = now[i];
            now[i] += ((i == does || i == DOWN && down ? 1F : 0F) - now[i]) * (since == 0 ? 0.35F : i == NOD ? 0.05F : 0.12F);
            if (now[i] < 0.002F) now[i] = 0;
        }
    }

    /** The same every time, for pictures and tests. */
    public void skipTo(int ticks) { since = ticks; }
}
