package net.coglings.entity.job;

import com.simibubi.create.AllParticleTypes;
import com.simibubi.create.content.fluids.particle.FluidParticleData;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.ships.Ships;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** What is seen and heard of a hose: a jet of whatever flows, in an arc from its nozzle to the tank, or from there. */
final class Hose {
    private static final double SHORT = 2.5;

    private Hose() {}

    /** Every tick while something flows; most of them show nothing. */
    static void show(Cogling c, WorkPoint p, boolean filling, int beat) {
        ServerLevel l = (ServerLevel) c.level();
        Vec3 there = Ships.centre(l, p.pos()), here = c.position().add(0, 0.7, 0);
        if (beat % 15 == 0) {
            c.act(p.pos());
            l.playSound(null, there.x, there.y, there.z, filling ? SoundEvents.BUCKET_FILL : SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.4F, 1.1F);
        }
        FluidStack f = c.packs().tank().getFluid();
        if (beat % 2 != 0 || f.isEmpty() || here.distanceTo(there) < SHORT) return;
        ParticleOptions drop = new FluidParticleData(AllParticleTypes.FLUID_PARTICLE.get(), f);
        Vec3 from = filling ? there : here, to = filling ? here : there;
        double high = 0.12 * from.distanceTo(to);
        for (int i = 0; i < 6; i++) {
            double t = (i + (beat / 2 % 3) / 3.0) / 6;
            Vec3 v = from.lerp(to, t).add(0, 4 * high * t * (1 - t), 0);
            l.sendParticles(drop, v.x, v.y, v.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }
}
