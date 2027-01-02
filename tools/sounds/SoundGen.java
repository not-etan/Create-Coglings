import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/**
 * Makes every noise of a Cogling: a small, pleased computer that talks through its nose. What it says are made-up syllables, never words, but each one is clear: how it starts, which vowel it is, how it ends.
 * All of it is calculated. Nothing is recorded or taken from anywhere. make.sh turns the WAV files into what the game reads. Usage: java SoundGen.java outdir
 */
public class SoundGen {
    static final int RATE = 44100;
    static final double TAU = 2 * Math.PI;
    /** Silence after each one: the packing loses the last tenth of a second. */
    static final int TAIL = 6000;
    /** All are equally loud in their files; how loud each one is in the game is said in Noise. */
    static final double LOUD = -11;
    static final int SEED = 74000;
    static Random random;
    static File dir;
    static double[] out;

    interface Curve { double at(double x); }

    /** Three hollows that a sound goes through, and that may move while it does. */
    static class Hollow {
        final double[] a = new double[3], b = new double[3];
        double through(double in, double f1, double f2, double f3, double g1, double g2, double g3, double damp) {
            double y = 0; double[] f = {f1, f2, f3}, g = {g1, g2, g3};
            for (int m = 0; m < 3; m++) {
                double w = 2 * Math.sin(Math.PI * Math.min(7000, f[m]) / RATE);
                a[m] += w * b[m]; b[m] += w * (in - a[m] - damp * b[m]);
                y += g[m] * b[m];
            }
            return y;
        }
    }

    /** Slow wandering between about -1 and 1. */
    static class Drift { double y, z; double next(double speed) { z += speed * (random.nextGaussian() * 3 - z); y += speed * 4 * (z - y); return y / Math.sqrt(speed) * .5; } }

    /** A small computer is pleased: a warble that swoops. Nasal is how much of it comes through the nose: a thin, pinched tone that is strong where a nose is. */
    static void chirp(double at, double s, double loud, Curve height, Curve mouth, double low, double wobble, double croak, double nasal) {
        double angle = 0, turn = random.nextDouble(), smooth = 0, rest = 0; Drift d = new Drift(); Hollow nose = new Hollow();
        for (int i = 0, k = (int) (at * RATE); i < s * RATE && k < out.length; i++, k++) {
            double x = i / (s * RATE), o = Math.max(0, Math.min(1, mouth.at(x))), y = height.at(x);
            turn += 24 * (1 + .25 * d.next(.001)) / RATE;
            double f = low * Math.pow(2, 1.35 * y + wobble * Math.sin(TAU * turn) + .04 * d.y);
            angle += f / RATE;
            double v = Math.sin(TAU * angle + croak * Math.sin(TAU * .5 * angle) + .6 * o * Math.sin(TAU * 2 * angle));
            smooth += .5 * (Math.tanh(1.5 * v) - smooth);
            double pinch = Math.tanh(3.2 * Math.sin(TAU * angle) - 1.9); // open for a short part of each turn only
            rest += .002 * (pinch - rest);
            double n = nose.through(pinch - rest, 1080 + 130 * y, 1720 + 260 * y, 2850, .9, .55, .42, .3);
            out[k] += .8 * loud * ((1 - .62 * nasal) * smooth + 1.05 * nasal * n) * (.15 + .85 * o) * edge(x, s, .014, .035);
        }
    }

    /** Where the hollows of a small head are for each vowel, and how much comes out of the mouth. */
    static double[] vowel(String v) {
        return switch (v) {
            case "oo" -> new double[] {370, 820, 2450, .8};
            case "oh" -> new double[] {520, 960, 2550, .95};
            case "uh" -> new double[] {650, 1280, 2600, .95};
            case "ah" -> new double[] {860, 1400, 2700, 1};
            case "eh" -> new double[] {600, 2050, 2850, .95};
            case "ee" -> new double[] {340, 2600, 3300, .85};
            default -> new double[] {290, 1150, 2300, .45}; // m
        };
    }


    /** Where the hollows are at the moment a consonant lets go. */
    static double[] consonant(String c) {
        return switch (c) {
            case "b" -> new double[] {330, 800, 2250, 0};
            case "d" -> new double[] {350, 2050, 3000, 0};
            case "w" -> new double[] {320, 680, 2200, .28};
            case "y" -> new double[] {290, 2700, 3400, .28};
            case "n" -> new double[] {280, 1650, 2700, .34};
            default -> new double[] {280, 1020, 2250, .34}; // m
        };
    }

    static double edge(double x, double s, double in, double end) { return ease(x * s / in) * ease((1 - x) * s / end); }
    static double ease(double x) { return x <= 0 ? 0 : x >= 1 ? 1 : .5 - .5 * Math.cos(Math.PI * x); }

    /** A smooth way through all these points. */
    static Curve curve(double... p) {
        if (p.length == 1) return x -> p[0];
        return x -> {
            double at = Math.max(0, Math.min(1, x)) * (p.length - 1);
            int i = Math.min(p.length - 2, (int) at);
            double t = at - i, a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(p.length - 1, i + 2)];
            return b + .5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
        };
    }

    /** How it is built: lowest pitch, how far it swings, how nasal, how much of a plain chirp is in it, its warble, its speed and its size. */
    record Chip(double low, double swing, double nasal, double chirp, double warble, double pace, double size) {}
    static final Chip CHIP = new Chip(315, 1.1, 1, .35, .06, 1, 1.18);

    /** Syllables one after another: start:vowel:end, seconds, and the pitch it goes from and to. */
    static void talk(double at, double loud, String babble) {
        Chip c = CHIP;
        double angle = 0, turn = 0, a1 = 300, a2 = 900, a3 = 2400, open = 0, rest = 0, soft = 0;
        Hollow mouth = new Hollow(), nose = new Hollow(); Drift d = new Drift();
        for (String one : babble.split("\\|")) {
            String[] w = one.trim().split(" +"), p = w[0].split(":");
            double s = Double.parseDouble(w[1]) * c.pace, h0 = Double.parseDouble(w[2]), h1 = Double.parseDouble(w[3]);
            double[] from = consonant(p[0]), to = vowel(p[1]), last = p.length > 2 ? consonant(p[2].equals("p") ? "b" : p[2]) : null;
            boolean stop = from[3] == 0, hum = p[0].equals("m") || p[0].equals("n"), shut = last != null && last[3] == 0;
            double before = (stop ? .038 : hum ? .05 : .03) * c.pace, glide = (stop ? .032 : hum ? .03 : .075) * c.pace, whole = before + s + (shut ? .012 : .03);
            for (int i = 0, k = (int) (at * RATE); i < whole * RATE && k < out.length; i++, k++) {
                double t = i / (double) RATE - before, x = Math.max(0, Math.min(1, t / s)), g = ease(t / glide), goal;
                double f1 = from[0] + (to[0] - from[0]) * g, f2 = from[1] + (to[1] - from[1]) * g, f3 = from[2] + (to[2] - from[2]) * g, full = Math.max(.82, to[3]);
                if (t < 0) goal = from[3];
                else if (t > s) goal = 0;
                else goal = from[3] + (full - from[3]) * g;
                if (last != null) { double e = ease((t - s + (shut ? .03 : .09)) / (shut ? .03 : .06)); f1 += (last[0] - f1) * e; f2 += (last[1] - f2) * e; f3 += (last[2] - f3) * e; if (!shut && t <= s) goal += (.36 - goal) * e; }
                double quick = goal > open ? (stop ? .005 : .012) : t < 0 ? .008 : shut ? .004 : .011; // lips let go faster than a throat fades
                open += (goal - open) / (quick * RATE);
                a1 += .01 * (f1 - a1); a2 += .01 * (f2 - a2); a3 += .01 * (f3 - a3);
                turn += 23 / (double) RATE;
                double y = h0 + (h1 - h0) * ease(x * 1.05) - (stop ? .16 * Math.exp(-Math.max(0, t) / .014) : 0);
                double f = c.low * Math.pow(2, c.swing * y + c.warble * ease((t - .05) / .06) * Math.sin(TAU * turn) + .02 * d.next(.001));
                angle += f / RATE;
                double pulse = Math.tanh(5 * Math.sin(TAU * angle) - 3);
                rest += .002 * (pulse - rest);
                double in = pulse - rest, humming = hum && t < .01 || last != null && !shut && t > s - .07 ? 1 : 0;
                double voice = mouth.through(in, a1 * c.size, a2 * c.size, a3 * c.size, 1, 1.7, 1.5, .13);
                double through = nose.through(in, 1150 * c.size, 2350 * c.size, 3300, 1.3, 1, .4, .2);
                double plain = Math.sin(TAU * 2 * angle) + .25 * Math.sin(TAU * 4 * angle);
                soft += .35 * (open - soft);
                out[k] += loud * soft * (.55 * (1 - .35 * c.nasal) * voice + .5 * c.nasal * through + .9 * c.chirp * plain * (.5 + .5 * open));
            }
            at += whole;
        }
    }

    /** What its body does rather than its mouth: the same little computer, softly, and one swoop at a time. */
    static void hush(double at, double s, double from, double to) {
        chirp(at, s, .5, x -> -.15 + .75 * (from + (to - from) * ease(x)), x -> .35, 400, .05, .1, .15);
    }

    static void start(double seconds, long seed) { random = new Random(seed); out = new double[(int) (seconds * RATE)]; }
    /** Takes of one noise. A new one goes to the end, so that the others stay as they are. */
    static void say(String name, double seconds, String... babble) throws Exception {
        for (int i = 0; i < babble.length; i++) { start(seconds, SEED + name.hashCode() + i); talk(.002, 1, babble[i]); end(name + (i + 1)); }
    }

    public static void main(String[] a) throws Exception {
        dir = new File(a[0]);
        dir.mkdirs();
        say("idle", 1.3, "n:oo .1 .35 .45|n:oo .17 .55 .4", "d:oo .1 .35 .4|b:ee .1 .6 .65|d:oo .1 .4 .35|b:ah:m .2 .5 .4", "w:ee:p .17 .4 1", "m:oh .14 .5 .35|y:ah .22 .45 .9",
            "y:oh .14 .4 .55|n:ee:p .13 .7 .8", "d:ah .09 .3 .4|d:ah .09 .35 .45|n:oo:m .2 .6 .45");
        say("new_job", 1.3, "w:ah .13 .35 .75|b:ee:p .24 .8 1.25", "b:ah .1 .45 .55|d:ah .1 .6 .7|w:ee .26 .75 1.3", "y:ah .11 .5 .85|y:ah .11 .6 .95|b:oo .1 .55 .6|d:ee .22 .9 1.3",
            "n:ee .1 .6 .7|b:ah .1 .5 .6|w:ah:p .26 .65 1.25");
        say("puzzled", 1.3, "b:oo .14 .55 .42|w:eh .27 .38 1.05", "d:uh .1 .5 .45|n:uh .12 .48 .4|b:oh .24 .4 .9", "m:oo .24 .5 .35|b:ee:p .17 .55 1.1", "n:eh .13 .45 .35|y:oo:p .24 .45 1.15");
        say("done", 1.4, "b:ah .1 .55 .6|d:ee .1 .75 .8|w:ah .32 .7 1.3", "w:ee .3 .35 1.3|b:oo:p .13 .75 .85", "b:ee .085 .7 .75|d:ee .085 .8 .85|b:ee .085 .72 .8|d:oo .1 .6 .7|w:ee:p .24 .8 1.35",
            "d:oo .09 .5 .6|b:ee .1 .75 .85|y:ah:m .3 .7 1.25");
        say("named", 1.6, "n:oh .15 .4 .8|b:ee .13 .6 .7|y:ah .32 .7 1.35", "y:eh .075 1.1 1|y:eh .075 1 .9|y:eh .075 .95 .85|y:eh .08 .9 .8|w:oh:m .34 .95 .5", "b:ah .1 .5 .6|b:ee .1 .7 .8|n:ah .12 .6 .75|w:ee .34 .8 1.4");
        say("salute", .8, "n:ah .08 .6 .65|w:oh:p .17 .7 1.1", "y:oo:p .15 .7 1.15", "b:ee .09 .8 .85|b:oh .17 .7 .95");
        say("dock", .9, "m:oh:m .26 .65 .3", "n:ah .12 .6 .5|w:oo:m .24 .5 .2");
        say("hurt", .8, "y:ah .1 1.25 1.05|b:oo .15 .75 .4", "w:eh:p .17 1.3 .7", "d:ah .09 1.2 .95|d:oh .15 .85 .45");
        say("death", 1.6, "d:ah .1 1.15 .95|d:oh .13 .8 .6|w:oo:m .45 .5 -.5", "w:eh .16 1.2 .8|b:oh .14 .65 .45|n:oo:m .42 .35 -.5");
        say("run_down", 2.6, "w:ah .28 .75 .6|d:oo .3 .5 .35|b:oh .36 .25 .1|n:oo:m .5 -.05 -.45", "w:oh .26 .7 .55|n:ah .3 .5 .3|b:oo:m .62 .15 -.5");
        say("wound", 1, "m:oh .13 .3 .55|b:ah:p .22 .75 1.1", "n:ee .1 .4 .6|w:ah:p .22 .7 1.15");

        for (int i = 0; i < 5; i++) { start(.2, SEED + 100 + i); double f = .1 + .09 * ((i * 2) % 5); hush(.002, .075, f, f + .22); end("step" + (i + 1)); }
        for (int i = 0; i < 3; i++) { start(.5, SEED + 110 + i); hush(.002, .22 + .04 * i, i == 1 ? .7 : .25, i == 1 ? .3 : .75); end("look" + (i + 1)); }
        for (int i = 0; i < 3; i++) { start(.4, SEED + 120 + i); hush(.002, .2, .2 + .05 * i, .6 + .05 * i); end("wind" + (i + 1)); } // one turn of the key
        for (int i = 0; i < 4; i++) { start(.5, SEED + 140 + i); hush(.002, .17 + .03 * (i % 2), .35 + .1 * i, .8 - .12 * i); end("work" + (i + 1)); }
        for (int i = 0; i < 2; i++) { start(.15, SEED + 150 + i); hush(.002, .05, i == 0 ? .5 : .3, i == 0 ? .6 : .2); end(i == 0 ? "tick" : "tock"); }
        for (int i = 0; i < 3; i++) { start(.4, SEED + 160 + i); hush(.002, .15, .9 - .08 * i, .3 + .06 * i); end("swing" + (i + 1)); } // a blow: one quick swoop down
        for (int i = 0; i < 2; i++) { start(.5, SEED + 170 + i); hush(.002, .26, i == 0 ? .3 : .55, i == 0 ? .6 : .35); end("shift" + (i + 1)); }
    }

    static void end(String name) throws Exception {
        double most = 0, e = 0;
        for (double d : out) most = Math.max(most, Math.abs(d));
        for (int i = 0; i < out.length; i++) { // every syllable counts: the quiet vowels are brought closer to the loud ones, and the gaps stay gaps
            e = Math.max(Math.abs(out[i]) / most, e * (1 - 1 / (.02 * RATE)));
            out[i] *= Math.pow(Math.max(.12, e), -.45);
        }
        save(out, name);
    }

    /** All are brought to the same loudness, measured about as an ear does, and sharp peaks are rounded off. */
    static void save(double[] out, String name) throws Exception {
        double top = 0, hp = 0, lp = 0, most = 0, peak = 0;
        for (double d : out) top = Math.max(top, Math.abs(d));
        int last = out.length - 1;
        while (last > 2000 && Math.abs(out[last]) < .002 * top) last--;
        out = Arrays.copyOf(out, Math.min(out.length, last + 400));
        for (int i = 0; i < 400; i++) out[out.length - 1 - i] *= i / 400.0;
        double[] w = new double[out.length];
        double soft = 0;
        for (int i = 0; i < out.length; i++) {
            hp += .02 * (out[i] - hp); out[i] -= hp;
            soft += .55 * (out[i] - soft); out[i] = .25 * out[i] + .75 * soft; // nothing shrill
            lp += .2 * (out[i] - lp);
            w[i] = out[i] + .8 * (out[i] - lp);
        }
        int win = RATE / 20;
        for (int i = 0; i < out.length; i += win / 2) { double s = 0; for (int k = i; k < Math.min(out.length, i + win); k++) s += w[k] * w[k]; most = Math.max(most, Math.sqrt(s / win)); }
        double g = Math.pow(10, LOUD / 20) / most;
        byte[] b = new byte[2 * (out.length + TAIL)];
        for (int i = 0; i < out.length; i++) {
            double y = out[i] * g;
            y = Math.abs(y) < .5 ? y : Math.signum(y) * (.5 + .45 * Math.tanh((Math.abs(y) - .5) / .45));
            peak = Math.max(peak, Math.abs(y));
            int s = (int) Math.round(32767 * y); b[2 * i] = (byte) s; b[2 * i + 1] = (byte) (s >> 8);
        }
        AudioFormat f = new AudioFormat(RATE, 16, 1, true, false);
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(b), f, out.length + TAIL), AudioFileFormat.Type.WAVE, new File(dir, name + ".wav"));
        System.out.printf("%-14s %.2f s peak %.2f%n", name, out.length / (double) RATE, peak);
    }
}
