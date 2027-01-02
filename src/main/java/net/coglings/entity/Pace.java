package net.coglings.entity;

import net.coglings.Talent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ParticleTypes;

/** A spring in its step for a while: after a good throw, with the mail, or with an empty tank. Whatever it comes from, there is only one, so nothing adds up. */
public final class Pace {
    /** How much faster, how long after a throw, and how long a reason that is looked at once a second lasts. */
    private static final double QUICK = 1.25;
    private static final int SPRING = 100, WHILE = 25;
    private final Cogling c;
    private long until = -1;

    Pace(Cogling c) { this.c = c; }

    /** How many times as fast it walks for now. */
    double now() { return until >= 0 ? QUICK : 1; }

    /** After a throw, or a catch. */
    public void spring() { spring(SPRING); }
    /** After somebody has called it to hurry. */
    public void spring(int ticks) {
        quicken(ticks);
        ((ServerLevel) c.level()).sendParticles(ParticleTypes.CLOUD, c.getX(), c.getY() + 0.1, c.getZ(), 3, 0.15, 0, 0.15, 0.01);
        c.level().playSound(null, c.blockPosition(), SoundEvents.SLIME_JUMP_SMALL, SoundSource.NEUTRAL, 0.15F, 1.7F);
    }

    /** Somebody has done it good: it is quick for so long. */
    public void spurt(int ticks) { quicken(ticks); }

    /** For as long as the reason lasts, asked once a second. */
    public void keep() { quicken(WHILE); }

    private void quicken(int ticks) {
        boolean was = until >= 0;
        until = Math.max(until, c.level().getGameTime() + ticks);
        if (!was) c.fitPace();
    }

    /** Every tick, on the server. */
    void tick() {
        if (c.tickCount % 20 == 0 && (c.knows(Talent.EXPRESS) && carriesMail() || c.knows(Talent.HOT_SERVICE) && c.isCarrying() || c.knows(Talent.LIGHT_WAY_BACK) && !c.isCarrying() && c.packs().tank().isEmpty())) quicken(WHILE);
        if (until < 0 || c.level().getGameTime() < until) return;
        until = -1;
        c.fitPace();
    }

    private boolean carriesMail() {
        for (int i = 0; i < c.load().getContainerSize(); i++) if (com.simibubi.create.content.logistics.box.PackageItem.isPackage(c.load().getItem(i))) return true;
        return false;
    }

    /** Whoever walks with it, once a second. */
    public static void share(Cogling c, LivingEntity with) {
        if (c.knows(Talent.GOOD_PACE)) with.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, true, false, true));
    }
}
