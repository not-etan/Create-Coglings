package net.coglings.music;

import java.util.ArrayList;
import java.util.List;

/**
 * Plays a barrel: turns its pins into sound, a little at a time, so that nothing has to be rendered in advance. One organ for one performance.
 * All sounds are made of sums of sines and a bit of noise; 44.1 kHz, one channel.
 */
public final class StreetOrgan {
    public static final int RATE = 44_100;
    private static final int BLOCK = 256, TABLE = 2048;
    private static final double TAU = 2 * Math.PI;
    /** Seconds the room needs to fall silent after the last note. */
    private static final double TAIL = 1.2;

    /** How strong the overtones of each kind of pipe are, starting with the note itself. */
    private static final double[] PIPES = {1, 0.38, 0.34, 0.17, 0.18, 0.10, 0.09, 0.05}, REEDS = {0.8, 0.62, 0.48, 0.42, 0.3, 0.26, 0.2, 0.15, 0.12, 0.1, 0.07, 0.05}, BASSES = {0.8, 0.30, 0.44, 0.12, 0.17, 0.06, 0.07};
    /** One table for each octave, so that no overtone is higher than the sound can hold. */
    private static final float[][] PIPE = tables(PIPES), REED = tables(REEDS), BASS = tables(BASSES);

    private static float[][] tables(double[] parts) {
        float[][] all = new float[10][TABLE + 1];
        for (int o = 0; o < all.length; o++) {
            double highest = 440 * Math.pow(2, ((o + 1) * 12 + 11 - 69) / 12.0), power = 0;
            for (int h = 0; h < parts.length; h++) if (highest * (h + 1) < 15_000) {
                power += parts[h] * parts[h];
                for (int i = 0; i <= TABLE; i++) all[o][i] += (float) (parts[h] * Math.sin(TAU * (h + 1) * i / TABLE + h * h * 0.7));
            }
            for (int i = 0; i <= TABLE; i++) all[o][i] /= (float) Math.sqrt(Math.max(1e-9, power));
        }
        return all;
    }

    private final Barrel barrel;
    private final long end;
    private final double loudness;
    private final List<Tone> sounding = new ArrayList<>();
    private final float[] dry = new float[BLOCK], ready = new float[BLOCK];
    private final Room room = new Room();
    private int next, left;
    private long at;
    private double lowIn, lowOut;

    public StreetOrgan(Barrel barrel) {
        this.barrel = barrel;
        end = (long) (barrel.length() / 1000.0 * RATE + TAIL * RATE);
        loudness = loudness(barrel);
    }

    /** Thin melodies may be played stronger than full ones: the usual sum of what sounds at once decides. */
    private static double loudness(Barrel b) {
        double[] sum = new double[b.length() / 100 + 2];
        for (Barrel.Pin p : b.pins()) {
            double g = gain(p), power = g * g;
            int from = Math.max(0, p.start() / 100), to = Math.min(sum.length - 1, (p.start() + Math.min(p.length(), p.voice() == Voice.COMB ? 500 : p.voice() == Voice.TICK || p.voice() == Voice.DRUM ? 60 : 20_000)) / 100);
            for (int i = from; i <= to; i++) sum[i] += power;
        }
        double[] loud = java.util.Arrays.stream(sum).filter(x -> x > 1e-6).sorted().toArray();
        return loud.length == 0 ? 1 : Math.clamp(0.25 / Math.sqrt(loud[(int) (loud.length * 0.85)]), 0.25, 1.6);
    }

    private static double gain(Barrel.Pin p) {
        double f = Math.pow(p.force() / 100.0, 1.4);
        return f * switch (p.voice()) { case PIPE -> 0.17; case COMB -> 0.26; case REED -> 0.12; case BASS -> 0.20; case TICK -> 0.12; case DRUM -> 0.36; };
    }

    public boolean isOver() { return at - left >= end; }
    /** Samples until it is over. */
    public long remaining() { return Math.max(0, end - (at - left)); }

    /** Fills the array, or as much of it as there is music left. Returns how many samples it wrote, 0 at the end. */
    public int play(short[] out, int from, int count) {
        int done = 0;
        while (done < count && !isOver()) {
            if (left == 0) block();
            int n = (int) Math.min(Math.min(left, count - done), remaining());
            for (int i = 0; i < n; i++) out[from + done + i] = (short) Math.round(ready[BLOCK - left + i] * 32_000);
            left -= n;
            done += n;
        }
        return done;
    }

    /** An organ has only so much wind. Without an end to it, a melody made of nothing but notes would stop the game of everyone who hears it. */
    private static final int MOST_TONES = 96;

    private void block() {
        java.util.Arrays.fill(dry, 0);
        while (next < barrel.pins().size()) {
            Barrel.Pin p = barrel.pins().get(next);
            long start = (long) (p.start() / 1000.0 * RATE);
            if (start >= at + BLOCK) break;
            if (sounding.size() < MOST_TONES) {
                Tone t = Tone.of(p, gain(p) * loudness, next);
                t.wait = (int) Math.max(0, start - at);
                sounding.add(t);
            }
            next++;
        }
        for (int i = sounding.size() - 1; i >= 0; i--) if (!sounding.get(i).add(dry)) {
            sounding.set(i, sounding.get(sounding.size() - 1));
            sounding.remove(sounding.size() - 1);
        }
        for (int i = 0; i < BLOCK; i++) {
            double x = dry[i] + room.add(dry[i]);
            double y = x - lowIn + 0.996 * lowOut; // nothing below what an ear can hear
            lowIn = x;
            lowOut = y;
            ready[i] = (float) soft(y);
        }
        at += BLOCK;
        left = BLOCK;
    }

    /** Straight up to a half, then bent, never beyond one. */
    private static double soft(double x) {
        double a = Math.abs(x);
        return a <= 0.5 ? x : Math.signum(x) * (0.5 + 0.45 * Math.tanh((a - 0.5) / 0.45));
    }

    // ------------------------------------------------------------------------------------------------ single notes

    private abstract static class Tone {
        int wait;
        private int noise;

        /** Adds itself to the block. False when it has died away. */
        final boolean add(float[] out) {
            int from = wait;
            wait = Math.max(0, wait - BLOCK);
            return from >= BLOCK || sound(out, from);
        }

        abstract boolean sound(float[] out, int from);

        /** The same each time it is played. */
        final double noise() {
            noise ^= noise << 13;
            noise ^= noise >>> 17;
            noise ^= noise << 5;
            return noise * 4.6566e-10;
        }

        static Tone of(Barrel.Pin p, double gain, int number) {
            double hz = 440 * Math.pow(2, (p.pitch() - 69) / 12.0);
            int octave = Math.clamp(p.pitch() / 12 - 1, 0, 9), held = p.length() * (RATE / 100) / 10;
            Tone t = switch (p.voice()) {
                case PIPE -> new Pipe(PIPE[octave], hz, 1.0021, held, gain, 0.016, 0.07, 0.35, 0.025);
                case REED -> new Pipe(REED[octave], hz, 1.0045, held, gain, 0.03, 0.06, 0.06, 0.0);
                case BASS -> new Pipe(BASS[octave], hz, 1.0008, held, gain, 0.022, 0.09, 0.22, 0.0);
                case COMB -> new Tine(hz, gain);
                case TICK -> new Knock(p.pitch() >= 60 ? 3300 : 2350, p.pitch() >= 60 ? 5200 : 3900, 0.006, gain, 0.8);
                case DRUM -> p.pitch() >= 60 ? new Knock(1500, 6500, 0.028, gain * 0.35, 2.2) : new Skin(p.pitch(), gain);
            };
            t.noise = number * 0x9E3779B9 | 1;
            return t;
        }
    }

    /** A pipe or a reed: a table read by two ranks, with the breath before it speaks. */
    private static final class Pipe extends Tone {
        private final float[] table;
        private final double stepA, stepB, gain, rise, fall, chiff, tremble, colour;
        private final int held;
        private double a, b = 0.37, level, breath;
        private int t;

        Pipe(float[] table, double hz, double apart, int held, double gain, double rise, double fall, double chiff, double tremble) {
            this.table = table;
            stepA = hz / apart * TABLE / RATE;
            stepB = hz * apart * TABLE / RATE;
            this.gain = gain;
            this.rise = 1 / (rise * RATE);
            this.fall = Math.exp(-1 / (fall * 0.4 * RATE));
            this.chiff = chiff;
            this.tremble = tremble;
            this.held = Math.max((int) (0.03 * RATE), held);
            colour = Math.min(0.6, hz * 5 / RATE);
        }

        @Override
        boolean sound(float[] out, int from) {
            for (int i = from; i < BLOCK; i++, t++) {
                if (t < held) level = Math.min(1, level + rise * (1.15 - 0.6 * level));
                else level *= fall;
                a += stepA;
                b += stepB;
                if (a >= TABLE) a -= TABLE;
                if (b >= TABLE) b -= TABLE;
                double puff = t < 2600 ? chiff * (1 - t / 2600.0) : 0;
                breath += colour * (noise() - breath);
                double wave = 0.62 * read(a) + 0.46 * read(b) + (puff + 0.012) * breath;
                out[i] += (float) (gain * level * (1 + tremble * Math.sin(TAU * 5.3 * t / RATE)) * wave);
            }
            return t < held || level > 1e-4;
        }

        private double read(double at) {
            int i = (int) at;
            double f = at - i;
            return table[i] + f * (table[i + 1] - table[i]);
        }
    }

    /** A steel tooth that was plucked: the note, a clear octave, and the high ring of a bar held at one end, which is gone at once. */
    private static final class Tine extends Tone {
        private final double[] c = new double[4], s = new double[4], cos = new double[4], sin = new double[4], keep = new double[4];
        private final double gain;
        private int t;
        private final int life;

        Tine(double hz, double gain) {
            this.gain = gain;
            double ring = Math.clamp(1.1 * Math.pow(440 / hz, 0.55), 0.22, 1.7);
            double[] part = {1, 2.004, 6.27, 11.6}, much = {1, 0.2, 0.17, 0.07}, time = {ring, ring * 0.55, 0.07, 0.025};
            for (int k = 0; k < 4; k++) {
                double w = TAU * hz * part[k] / RATE;
                cos[k] = Math.cos(w);
                sin[k] = Math.sin(w);
                c[k] = hz * part[k] < 16_000 ? much[k] : 0;
                keep[k] = Math.exp(-1 / (time[k] * RATE));
            }
            life = (int) (ring * 7 * RATE);
        }

        @Override
        boolean sound(float[] out, int from) {
            for (int i = from; i < BLOCK; i++, t++) {
                double sum = 0;
                for (int k = 0; k < 4; k++) {
                    double x = (c[k] * cos[k] - s[k] * sin[k]) * keep[k];
                    s[k] = (c[k] * sin[k] + s[k] * cos[k]) * keep[k];
                    c[k] = x;
                    sum += s[k];
                }
                out[i] += (float) (gain * Math.min(1, t / 60.0) * Math.min(1, (life - t) / 2000.0) * sum);
                if (t >= life) return false;
            }
            return true;
        }
    }

    /** A knock on something small and hard: noise through two narrow filters. */
    private static final class Knock extends Tone {
        private final double gain, keep, r = 0.93, kA, kB;
        private double level = 1, a1, a2, b1, b2;
        private int t;

        Knock(double hzA, double hzB, double time, double gain, double strength) {
            this.gain = gain * strength;
            keep = Math.exp(-1 / (time * RATE));
            kA = 2 * r * Math.cos(TAU * hzA / RATE);
            kB = 2 * r * Math.cos(TAU * hzB / RATE);
        }

        @Override
        boolean sound(float[] out, int from) {
            for (int i = from; i < BLOCK; i++, t++) {
                double x = noise() * level * Math.min(1, t / 20.0) * 0.25;
                double a = x + kA * a1 - r * r * a2, b = x + kB * b1 - r * r * b2;
                a2 = a1;
                a1 = a;
                b2 = b1;
                b1 = b;
                out[i] += (float) (gain * (a + 0.6 * b));
                level *= keep;
            }
            return level > 1e-4;
        }
    }

    /** A skin over a small barrel: a low note that drops, and the stick on it. */
    private static final class Skin extends Tone {
        private final double gain, low;
        private double phase, hit;
        private int t;

        Skin(int pitch, double gain) {
            this.gain = gain;
            low = 58 + 1.2 * Math.clamp(pitch - 36, 0, 24);
        }

        @Override
        boolean sound(float[] out, int from) {
            for (int i = from; i < BLOCK; i++, t++) {
                double s = t / (double) RATE;
                phase += TAU * low * (1 + 1.1 * Math.exp(-s / 0.022)) / RATE;
                hit += 0.18 * (noise() - hit);
                out[i] += (float) (gain * Math.min(1, t / 90.0) * (Math.sin(phase) * Math.exp(-s / 0.085) + 0.35 * hit * Math.exp(-s / 0.012)));
            }
            return t < RATE / 2;
        }
    }

    /** A small workshop with bare walls: four echoes that feed themselves and two that blur them. */
    private static final class Room {
        private static final double WET = 0.085, BACK = 0.74, DAMP = 0.35;
        private final float[][] echo = {new float[1310], new float[1637], new float[1811], new float[1927]}, blur = {new float[221], new float[75]};
        private final int[] e = new int[4], b = new int[2];
        private final double[] dull = new double[4];

        double add(double x) {
            double sum = 0;
            for (int k = 0; k < 4; k++) {
                double y = echo[k][e[k]];
                dull[k] += (1 - DAMP) * (y - dull[k]);
                echo[k][e[k]] = (float) (x + BACK * dull[k] + 1e-20);
                if (++e[k] == echo[k].length) e[k] = 0;
                sum += y;
            }
            for (int k = 0; k < 2; k++) {
                double y = blur[k][b[k]], in = sum + 0.6 * y;
                blur[k][b[k]] = (float) in;
                if (++b[k] == blur[k].length) b[k] = 0;
                sum = y - 0.6 * in;
            }
            return WET * sum;
        }
    }
}
