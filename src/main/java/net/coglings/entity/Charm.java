package net.coglings.entity;

import net.coglings.CoglingsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;

/** Client only: the small things a Cogling does for the fun of it, and how it hangs on a chain. Only pictures: none of it changes its work. */
public final class Charm {
    static final byte PAT = 75, TIP = 76, WAVE = 77, TOSS = 78, TEA = 79, FIVE = 80, BALL = 81;

    /** How far it is into each of them, 0 to 1, now and a tick ago. */
    public float pat, patO, tip, tipO, wave, waveO, brolly, brollyO, whirl, whirlO, dizzy, dizzyO, warm, warmO, hang, hangO, tea, teaO, five, fiveO, ball, ballO;
    private static final float CLINK = 0.72F;
    private boolean wet;

    /** What the client draws beside the Cogling itself. */
    public interface Show {
        /** A few little cogs fly up from its head. */
        void puff(Cogling c);
        /** It throws a cog to whoever stands in front of it. */
        void toss(Cogling from);
        /** Its oil can touches that of the one it has tea with. */
        void clink(Cogling c);
        /** Its hand meets that of its pal. */
        void clap(Cogling c);
    }

    public static Show show = new Show() {
        @Override public void puff(Cogling c) {}
        @Override public void toss(Cogling from) {}
        @Override public void clink(Cogling c) {}
        @Override public void clap(Cogling c) {}
    };

    void tick(Cogling c) {
        CoglingStatus s = c.status();
        patO = pat;
        tipO = tip;
        waveO = wave;
        brollyO = brolly;
        whirlO = whirl;
        dizzyO = dizzy;
        warmO = warm;
        hangO = hang;
        teaO = tea;
        fiveO = five;
        ballO = ball;
        pat = Math.max(0, pat - 0.06F);
        tip = Math.max(0, tip - 0.05F);
        wave = Math.max(0, wave - 0.022F);
        tea = Math.max(0, tea - 0.014F);
        five = Math.max(0, five - 0.055F);
        ball = Math.max(0, ball - 0.06F);
        if (fiveO > 0.5F && five <= 0.5F && c.isAddedToLevel()) show.clap(c);
        if (teaO > CLINK && tea <= CLINK && c.isAddedToLevel()) show.clink(c);
        if (five > 0 || tea > 0) c.setYBodyRot(Mth.rotLerp(0.6F, c.yBodyRot, c.getYHeadRot())); // face to face, not only the head
        if (!c.isAddedToLevel()) return; // in screens and Ponder scenes it only shows what it was told to
        if ((c.tickCount + c.getId()) % 10 == 0) wet = CoglingsConfig.CLIENT.isLoaded() && CoglingsConfig.UMBRELLAS.get() && c.isLoitering() && s != CoglingStatus.PAUSED && !c.isPassenger() && !c.isAfloat()
            && c.level().isRainingAt(BlockPos.containing(c.getX(), c.getBoundingBox().maxY, c.getZ()));
        boolean drops = Parasol.isOpen(c);
        brolly = ease(brolly, wet || drops, drops ? 0.45F : 0.2F);
        whirl = ease(whirl, s == CoglingStatus.OVERWOUND, 0.3F);
        dizzy = ease(dizzy, s == CoglingStatus.DIZZY, 0.15F);
        warm = ease(warm, s == CoglingStatus.BY_THE_FIRE, 0.1F);
        hang = ease(hang, s == CoglingStatus.ON_CHAIN, 0.3F);
        if (s == CoglingStatus.DIZZY && c.tickCount % 2 == 0) { // stars go round its head
            double turn = c.tickCount * 0.42, high = c.getBbHeight() * 0.8 + 0.3;
            for (int i = 0; i < 2; i++) c.level().addParticle(ParticleTypes.ELECTRIC_SPARK, c.getX() + 0.38 * Math.cos(turn + i * Math.PI), c.getY() + high + 0.04 * Math.sin(turn * 0.7 + i), c.getZ() + 0.38 * Math.sin(turn + i * Math.PI), 0, 0, 0);
        }
    }

    private static float ease(float now, boolean on, float speed) {
        float next = now + ((on ? 1F : 0F) - now) * speed;
        return next < 0.002F ? 0 : next;
    }

    boolean handle(Cogling c, byte id) {
        switch (id) {
            case PAT -> {
                pat = 1F;
                show.puff(c);
            }
            case TIP -> tip = 1F;
            case WAVE -> wave = 1F;
            case FIVE -> five = 1F;
            case BALL -> ball = 1F;
            case TEA -> {
                tea = 1F;
                c.idle.skipTo(0);
            }
            case TOSS -> {
                c.act = 1F;
                c.idle.skipTo(0); // on its feet for a game
                show.toss(c);
            }
            default -> { return false; }
        }
        return true;
    }

    /** How far up its hat or cap is lifted, 0 to 1. */
    public float lift(float pt) {
        float t = Mth.lerp(pt, tipO, tip);
        return Mth.clamp(Math.min(1 - t, t) * 4, 0, 1);
    }
}
