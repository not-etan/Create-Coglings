package net.coglings.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.coglings.CoglingsConfig;
import net.coglings.entity.Cogling;
import net.coglings.entity.Noise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Plays what Coglings have to say, and sees to it that a room full of them stays bearable. */
public final class Noises implements Noise.Ear {
    /** So many may tick at once, and so many be heard walking: the nearest ones. */
    private static final int TICKERS = 3, WALKERS = 3;
    /** Called for each noise that is really played; for tests. */
    public static java.util.function.BiConsumer<Cogling, Noise> played = (c, n) -> {};

    private final Map<Noise, Integer> last = new EnumMap<>(Noise.class);
    private final List<Cogling> low = new ArrayList<>(), walking = new ArrayList<>(), stepped = new ArrayList<>();
    private int now;

    private Noises() {}

    static Noises init() {
        Noises n = new Noises();
        Noise.ear = n;
        return n;
    }

    private static double distance(Cogling c) { return Math.sqrt(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(c.position())); }

    /** Between 0.9 and 1.12, the same for this one every time. */
    private static float voice(Cogling c) {
        long id = c.getUUID().getLeastSignificantBits();
        return (float) Math.pow(2, (Math.floorMod(Mth.murmurHash3Mixer((int) (id ^ id >>> 32)), 101) / 100.0 - 0.48) * 0.32);
    }

    @Override
    public void hear(Cogling c, Noise n) {
        Minecraft mc = Minecraft.getInstance();
        float volume = n.volume * CoglingsConfig.NOISES.get() / 100F;
        if (volume <= 0 || mc.level == null || mc.level != c.level() || c.isSilent() || distance(c) > n.reach) return;
        if (n.gap > 0) {
            if (now < last.getOrDefault(n, -n.gap) + n.gap) return; // somebody else has just said so
            last.put(n, now);
        }
        played.accept(c, n);
        float pitch = voice(c) * switch (n) {
            case WIND, DOCK_WIND -> 0.8F + 0.6F * c.wound(); // the tighter the spring, the higher
            case TICK, TOCK -> 1F;
            case STEP, WORK, SWING, BLOW -> 0.92F + 0.16F * c.getRandom().nextFloat(); // what is heard most should never be twice the same
            default -> 0.97F + 0.06F * c.getRandom().nextFloat();
        };
        if (n == Noise.DEATH) mc.getSoundManager().play(new SimpleSoundInstance(n.sound(), SoundSource.NEUTRAL, volume, pitch, RandomSource.create(c.getRandom().nextLong()), c.getX(), c.getY(), c.getZ())); // it is gone before it has finished
        else mc.getSoundManager().play(new EntityBoundSoundInstance(n.sound(), SoundSource.NEUTRAL, volume, pitch, c, c.getRandom().nextLong()));
    }

    @Override public void ticks(Cogling c) { low.add(c); }
    @Override public void walks(Cogling c, boolean step) {
        walking.add(c);
        if (step) stepped.add(c);
    }

    void tick() {
        now++;
        if (!stepped.isEmpty() && CoglingsConfig.FOOTSTEPS.get()) {
            walking.removeIf(c -> distance(c) > Noise.STEP.reach);
            walking.sort(Comparator.comparingDouble(Noises::distance));
            for (int i = 0; i < Math.min(WALKERS, walking.size()); i++) if (stepped.contains(walking.get(i))) hear(walking.get(i), Noise.STEP);
        }
        walking.clear();
        stepped.clear();
        if (low.isEmpty()) return;
        if (CoglingsConfig.TICKING.get()) {
            low.removeIf(c -> distance(c) > Noise.TICK.reach);
            low.sort(Comparator.comparingDouble(Noises::distance));
            for (int i = 0; i < Math.min(TICKERS, low.size()); i++) low.get(i).murmur.beat(low.get(i));
        }
        low.clear();
    }
}
