package net.coglings.client.music;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import javax.sound.sampled.AudioFormat;
import net.coglings.Coglings;
import net.coglings.music.StreetOrgan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** The band of the mod Ribbits, for as long as that mod is there: its five players come in one after the other. Their music is read from its own files while it plays. */
final class RibbitBand implements AudioStream {
    /** When they come in, in quarters of the round that each of them plays over and over. */
    private static final String[] PLAYERS = {"bongo", "bass", "guitar", "maraca", "flute"};
    private static final int ROUNDS = 3, RATE = StreetOrgan.RATE;
    private static final double LOUDER = 3.2, COMES_IN = 1.5, FADES = 5;

    private final List<Player> players = new ArrayList<>();
    private long at, end = Long.MAX_VALUE;

    static AudioStream open() {
        RibbitBand b = new RibbitBand();
        for (int i = 0; i < PLAYERS.length; i++) try {
            ResourceLocation file = file(ResourceLocation.fromNamespaceAndPath("ribbits", "music.ribbit." + PLAYERS[i]));
            if (file != null) b.players.add(new Player(file, i / 4.0));
        } catch (IOException | RuntimeException e) {
            Coglings.LOG.warn("The ribbit with the {} can't play", PLAYERS[i], e);
        }
        return b.players.isEmpty() ? OrganSound.SILENCE : b;
    }

    @Nullable
    private static ResourceLocation file(ResourceLocation sound) {
        WeighedSoundEvents e = Minecraft.getInstance().getSoundManager().getSoundEvent(sound);
        return e == null ? null : e.getSound(RandomSource.create()).getPath();
    }

    @Override public AudioFormat getFormat() { return OrganSound.FORMAT; }

    @Override
    public ByteBuffer read(int bytes) throws IOException {
        short[] s = new short[bytes / 2];
        int n = 0;
        for (; n < s.length && at < end; n++, at++) {
            double sum = 0;
            for (Player p : players) sum += p.next(at);
            if (end == Long.MAX_VALUE && players.get(0).round > 0) end = players.get(0).round * ROUNDS;
            double x = LOUDER * sum * (end == Long.MAX_VALUE ? 1 : Math.min(1, (end - at) / (FADES * RATE))), a = Math.abs(x);
            s[n] = (short) Math.round(32_000 * (a <= 0.5 ? x : Math.signum(x) * (0.5 + 0.45 * Math.tanh((a - 0.5) / 0.45))));
        }
        return n == 0 ? null : OrganSound.samples(s, n);
    }

    @Override
    public void close() throws IOException {
        for (Player p : players) p.file.close();
    }

    private static final class Player {
        private final ResourceLocation where;
        private final double comes;
        private JOrbisAudioStream file;
        private float[] ready = new float[8192];
        private int have, used, channels, channel;
        private float sum;
        private double step, between = 1;
        private float before, after;
        private long played;
        /** Samples in one round; 0 until the first one is over. */
        private long round;

        Player(ResourceLocation where, double comes) throws IOException {
            this.where = where;
            this.comes = comes;
            open();
        }

        private void open() throws IOException {
            file = new JOrbisAudioStream(Minecraft.getInstance().getResourceManager().open(where));
            channels = Math.max(1, file.getFormat().getChannels());
            step = file.getFormat().getSampleRate() / RATE;
        }

        /** They all play from the start, so that they are together; whoever hasn't come in yet is only not heard. */
        double next(long at) throws IOException {
            while (between >= 1) {
                before = after;
                after = sample();
                between--;
            }
            double x = before + between * (after - before);
            between += step;
            played++;
            long from = (long) (comes * (round > 0 ? round : ROUND_GUESS));
            return at < from ? 0 : x * Math.min(1, (at - from) / (COMES_IN * RATE) + (comes == 0 ? 0.5 : 0));
        }

        /** 44.3 seconds, until it is known exactly. */
        private static final long ROUND_GUESS = 1_953_983;

        private float sample() throws IOException {
            if (used == have) {
                have = used = 0;
                while (have == 0) if (!file.readChunk(this::take) && have == 0) {
                    if (played == 0) throw new IOException("No sound in " + where);
                    if (round == 0) round = played;
                    file.close();
                    open();
                }
            }
            return ready[used++];
        }

        private void take(float x) {
            sum += x;
            if (++channel < channels) return;
            if (have == ready.length) ready = java.util.Arrays.copyOf(ready, 2 * have);
            ready[have++] = sum / channels;
            channel = 0;
            sum = 0;
        }
    }
}
