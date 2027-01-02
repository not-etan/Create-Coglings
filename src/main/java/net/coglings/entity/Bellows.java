package net.coglings.entity;

import java.util.List;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.coglings.card.Trade;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;

/** Breeze Bellows: a gust that blows away every monster that comes too close, to it or to whoever stands beside it. It doesn't hurt them. */
final class Bellows {
    private static final int LOOK = 4, REST = 80;
    private static final double PUSH = 1.25;
    private final Cogling c;
    private int rest;

    Bellows(Cogling c) { this.c = c; }

    /** Every tick while it is awake, on the server. */
    void tick() {
        if (rest > 0) { rest--; return; }
        if ((c.tickCount + c.getId()) % LOOK != 0 || !c.has(Upgrade.BELLOWS) || c.isPassenger()) return;
        int cost = CoglingsConfig.BELLOWS_COST.get();
        if (c.tension() <= cost || !(c.level() instanceof ServerLevel l)) return;
        double r = CoglingsConfig.BELLOWS_RANGE.get();
        boolean strikes = strikes();
        List<Mob> near = l.getEntitiesOfClass(Mob.class, c.getBoundingBox().inflate(r, 1.5, r), m -> (strikes ? m instanceof Creeper k && k.getSwellDir() > 0 : isUnwelcome(m)) && m.distanceToSqr(c) <= r * r && c.hasLineOfSight(m));
        if (near.isEmpty()) return;
        for (Mob m : near) {
            double dx = c.getX() - m.getX(), dz = c.getZ() - m.getZ();
            if (dx * dx + dz * dz < 0.01) dx = 0.1;
            m.knockback(PUSH, dx, dz);
            m.hasImpulse = true;
        }
        rest = REST;
        c.spend(cost);
        l.sendParticles(ParticleTypes.GUST, c.getX(), c.getY(0.6), c.getZ(), 1, 0, 0, 0, 0);
        for (int i = 0; i < 12; i++) {
            double a = i * Mth.TWO_PI / 12;
            l.sendParticles(ParticleTypes.CLOUD, c.getX() + 0.5 * Math.cos(a), c.getY() + 0.3, c.getZ() + 0.5 * Math.sin(a), 0, Math.cos(a), 0.05, Math.sin(a), 0.35);
        }
        l.playSound(null, c.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.NEUTRAL, 0.5F, 1.3F);
    }

    /** A Guard with a sword wants them right where they are, or it would only run after them. But not a creeper that is about to burst. */
    private boolean strikes() { return c.shownJob() == Job.GUARD && c.trade() != Trade.SPUDSLINGER; }

    /** One that means no harm is left alone. */
    private static boolean isUnwelcome(Mob m) { return m.isAlive() && m instanceof Enemy && !(m instanceof NeutralMob && m.getTarget() == null); }
}
