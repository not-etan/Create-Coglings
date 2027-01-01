import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.Random;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/** Makes every noise of a Cogling from nothing but sums of sines and filtered hiss, as WAV files. Nothing is recorded or taken from anywhere. make.sh turns them into what the game reads. */
public class SoundGen {
    static final int RATE = 44100;
    static final double TAU = 2 * Math.PI;
    /** Silence after each one: the packing loses the last tenth of a second. */
    static final int TAIL = 6000;
    static Random random;
    static double[] out;

    interface Curve { double at(double x); }

    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]);
        dir.mkdirs();
        for (int i = 0; i < 3; i++) { // one turn of the key: the pawl drops over three teeth
            start(0.17, 10 + i);
            double[] at = {0.002, 0.034 + 0.003 * i, 0.07 - 0.003 * i};
            for (int k = 0; k < 3; k++) tooth(at[k], 1 + 0.05 * k + 0.02 * i, k == 2 ? 1 : 0.6);
            knock(at[2], 210, 0.016, 0.5);
            save(dir, "wind" + (i + 1), new double[] {0.95, 0.95, 0.85}[i]);
        }
        start(0.4, 20); // wound up: a latch falls in, softly
        tooth(0.002, 0.7, 0.3);
        thunk(0.05, 1, 1);
        save(dir, "wound", 0.95);

        for (int i = 0; i < 2; i++) { // tick, tock: wood and card rather than glass
            start(0.06, 30 + i);
            double f = i == 0 ? 1 : 0.8;
            knock(0.001, 1250 * f, 0.0035, 0.8);
            knock(0.001, 520 * f, 0.006, 0.7);
            hiss(0.001, 0.002, 2200 * f, 0.6);
            save(dir, i == 0 ? "tick" : "tock", i == 0 ? 0.68 : 0.63);
        }

        // The voice is a toy: a finger slides along a ribbon and a hand squeezes a rubber mouth. Short noises, no words, and a few takes of each.
        start(1.55, 40); // the spring runs out: a long slide down, the shaking gets slower, the teeth further and further apart, and one last tick
        toy(0, 1.05, 0.9, x -> curve(587, 622, 554, 440, 311, 208, 123).at(x) * (1 + 0.03 * Math.sin(TAU * (8 * x - 3 * x * x))), curve(0.2, 1, 0.8, 0.6, 0.4, 0.2, 0));
        for (double t = 0.01, gap = 0.024; t < 1.1; t += gap, gap *= 1.13) tooth(t, 1 - 0.35 * t, 0.25 * (1 - 0.5 * t));
        tooth(1.38, 0.6, 0.5);
        save(dir, "run_down", 0.18);

        for (int i = 0; i < 3; i++) { // a card goes in, ka-chunk
            start(0.85, 50 + i);
            hiss(0, 0.05, 1800, 0.12);
            tooth(0.06, 0.8, 0.4);
            thunk(0.175, 0.85, 0.7);
            if (i == 0) toy(0.35, 0.2, 1, curve(294, 466, 587), curve(0, 0.8, 1, 0)); // wup!
            else if (i == 1) { // wah-wah!
                toy(0.34, 0.12, 0.85, curve(370, 392, 392), curve(0, 1, 0));
                toy(0.48, 0.24, 1, curve(440, 523, 523, 494), curve(0, 1, 0.8, 0.1));
            } else toy(0.34, 0.38, 1, curve(262, 277, 523, 554, 494), curve(0, 0.1, 0.9, 1, 0)); // mwaah!
            save(dir, "new_job" + (i + 1), new double[] {0.26, 0.22, 0.22}[i]);
        }

        for (int i = 0; i < 4; i++) { // can't do it
            start(0.55, 60 + i);
            if (i == 0) toy(0.005, 0.46, 1, curve(262, 247, 262, 349, 554, 587), x -> x < 0.52 ? 0.55 - 0.5 * Math.cos(TAU * 17 * x * 0.46) : curve(0.9, 1, 0.5).at((x - 0.52) / 0.48)); // wuwuwuwah?
            else if (i == 1) toy(0.005, 0.3, 1, curve(311, 294, 392, 554), curve(0, 0.6, 1, 0.5)); // mwah?
            else if (i == 2) toy(0.005, 0.36, 1, curve(349, 330, 330, 415, 523), curve(0, 0.05, 0.1, 0.9, 0.1)); // mm-wip?
            else { // wah... wah?
                toy(0.005, 0.11, 0.8, curve(349, 330), curve(0, 0.9, 0));
                toy(0.18, 0.26, 1, curve(330, 392, 622), curve(0, 1, 0.6));
            }
            save(dir, "puzzled" + (i + 1), new double[] {0.50, 0.50, 0.50, 0.49}[i]);
        }

        for (int i = 0; i < 3; i++) { // all done
            start(0.78, 200 + i);
            if (i == 0) { // wah wah waaah!
                toy(0.005, 0.11, 0.85, curve(330, 349), curve(0, 1, 0));
                toy(0.13, 0.11, 0.9, curve(415, 440), curve(0, 1, 0));
                toy(0.255, 0.42, 1, curve(494, 587, 587, 587, 554), curve(0, 1, 0.9, 0.7, 0));
            } else if (i == 1) { // all the way up the ribbon, and a hop: mwooOOIP! wah
                toy(0.005, 0.36, 1, curve(247, 294, 440, 784), curve(0, 0.3, 0.6, 1));
                toy(0.43, 0.2, 0.9, curve(554, 587, 494), curve(0, 1, 0));
            } else { // wow-wow-wow, without a stop
                toy(0.005, 0.62, 1, curve(392, 440, 415, 494, 466, 587, 554), x -> 0.5 - 0.5 * Math.cos(TAU * 3 * x));
            }
            save(dir, "done" + (i + 1), new double[] {0.45, 0.47, 0.45}[i]);
        }

        start(0.45, 100); // mwah
        toy(0.005, 0.26, 0.8, curve(294, 330, 277), curve(0, 0.7, 0));
        save(dir, "idle1", 0.33);
        start(1.05, 101); // a bit of a tune, one finger, never lifted
        toy(0.005, 0.95, 0.8, curve(330, 330, 440, 440, 392, 392, 494, 440, 330, 330), x -> 0.45 - 0.4 * Math.cos(TAU * 4 * x));
        save(dir, "idle2", 0.33);
        start(0.5, 102); // wip! A hiccup, and it pretends that it was nothing
        toy(0.005, 0.085, 1, curve(392, 784), curve(0.2, 1, 0.3));
        toy(0.3, 0.13, 0.35, curve(294, 262), curve(0, 0.35, 0));
        save(dir, "idle3", 0.28);
        start(0.6, 103); // wubwubwub
        toy(0.005, 0.46, 0.8, curve(220, 247, 233, 208), x -> 0.4 - 0.4 * Math.cos(TAU * 5 * x));
        save(dir, "idle4", 0.57);

        for (int i = 0; i < 2; i++) { // it has a name
            start(1, 110 + i);
            if (i == 0) { // wah? Wah-waaah!
                toy(0.005, 0.24, 0.9, curve(330, 392, 622), curve(0, 1, 0.4));
                toy(0.31, 0.1, 0.9, curve(494, 494), curve(0, 1, 0));
                toy(0.43, 0.46, 1, curve(494, 659, 659, 659, 587), curve(0, 1, 1, 0.6, 0));
            } else { // it laughs: wa-ha-ha-ha, and slides off
                for (int k = 0; k < 4; k++) toy(0.005 + 0.115 * k, 0.085, 0.9, curve(587 - 35 * k, 523 - 35 * k), curve(0.1, 1, 0.1));
                toy(0.475, 0.36, 1, curve(440, 392, 523, 698), curve(0, 0.8, 1, 0.3));
            }
            save(dir, "named" + (i + 1), new double[] {0.53, 0.59}[i]);
        }
    }

    /** An electric hum that follows the finger, and a rubber head around it. Squeezing opens its mouth, and that is the whole trick: a shut mouth keeps all but the lowest of it in. */
    static void toy(double at, double seconds, double loud, Curve hertz, Curve mouth) {
        int n = (int) (seconds * RATE), from = (int) (at * RATE);
        double phase = 0, a1 = 0, a2 = 0, b1 = 0, b2 = 0, c1 = 0, c2 = 0, low = 0, width = 0.304, squeeze = Math.max(0, mouth.at(0));
        for (int i = 0; i < n && from + i < out.length; i++) {
            double x = i / (double) n, t = i / (double) RATE, rest = seconds - t, s = 0;
            double shaken = Math.min(1, Math.max(0, (t - 0.16) / 0.15)) * 0.45 * Math.sin(TAU * 6.2 * t); // the hand shakes the neck when it stays somewhere
            double f = hertz.at(x) * Math.pow(2, (shaken - 1.5 * Math.exp(-t / 0.015)) / 12);
            phase += TAU * f / RATE;
            for (int k = 1; k * f < 6000; k++) s += Math.sin(Math.PI * k * width) / Math.pow(k, 0.965) * Math.cos(k * phase) * Math.min(1, (6000 - k * f) / 1500);
            squeeze += 0.004 * (Math.max(0, Math.min(1, mouth.at(x))) - squeeze); // rubber is slow
            // three ways through the head: the mouth, whose note climbs as it opens, and two of the hollow behind it
            double m = 2 * Math.sin(Math.PI * (380 + 950 * squeeze) / RATE);
            a1 += m * a2; a2 += m * (s - a1 - 0.38 * a2);
            double h = 2 * Math.sin(Math.PI * (1500 + 500 * squeeze) / RATE);
            b1 += h * b2; b2 += h * (s - b1 - 0.3 * b2);
            double g = 2 * Math.sin(Math.PI * 3100 / RATE);
            c1 += g * c2; c2 += g * (s - c1 - 0.35 * c2);
            double y = (0.55 + 0.45 * squeeze) * a1 + squeeze * (0.51 * b2 + 0.28 * c2);
            low += 0.028 * (y - low); // a speaker as small as a coin has no bass
            out[from + i] += loud * (y - 0.8 * low) * rise(Math.min(1, t / 0.008), 1) * rise(Math.min(1, rest / 0.03), 1);
        }
    }

    /** A smooth way through all these points. */
    static Curve curve(double... p) {
        return x -> {
            double at = Math.max(0, Math.min(1, x)) * (p.length - 1);
            int i = Math.min(p.length - 2, (int) at);
            double t = at - i, a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(p.length - 1, i + 2)];
            return b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
        };
    }

    /** Something heavy falls into its place. */
    static void thunk(double at, double pitch, double loud) {
        knock(at, 128 * pitch, 0.035, loud);
        knock(at, 231 * pitch, 0.022, 0.6 * loud);
        knock(at, 437 * pitch, 0.011, 0.35 * loud);
        hiss(at, 0.008, 800, 0.5 * loud);
    }

    static void start(double seconds, long seed) {
        random = new Random(seed);
        out = new double[(int) (seconds * RATE)];
    }

    static double rise(double x, double share) { return x >= share ? 1 : 0.5 - 0.5 * Math.cos(Math.PI * x / share); }
    static double fall(double x, double share) { return rise(1 - x, share); }

    /** Something hard is struck and rings at one frequency; the time is how long until it has dropped to a third. */
    static void knock(double at, double hertz, double ring, double loud) {
        double phase = random.nextDouble() * 0.3;
        for (int i = (int) (at * RATE), n = 0; i < out.length && n < ring * 9 * RATE; i++, n++) {
            double t = n / (double) RATE;
            out[i] += loud * Math.min(1, t / 0.0006) * Math.exp(-t / ring) * Math.sin(TAU * hertz * t + phase);
        }
    }

    /** A breath of noise around one frequency. */
    static void hiss(double at, double ring, double hertz, double loud) {
        double low = 0, band = 0, f = 2 * Math.sin(Math.PI * hertz / RATE);
        for (int i = (int) (at * RATE), n = 0; i < out.length && n < ring * 9 * RATE; i++, n++) {
            double t = n / (double) RATE;
            low += f * band;
            band += f * (random.nextGaussian() - low - 0.9 * band);
            out[i] += loud * Math.min(1, t / 0.0006) * Math.exp(-t / ring) * band;
        }
    }

    /** One tooth of a ratchet: a dull click. */
    static void tooth(double at, double pitch, double loud) {
        double p = pitch * (0.98 + 0.04 * random.nextDouble());
        knock(at, 1180 * p, 0.0035, 0.7 * loud);
        knock(at, 540 * p, 0.006, 0.6 * loud);
        hiss(at, 0.0025, 2300 * p, 0.7 * loud);
    }

    static void save(File dir, String name, double peak) throws Exception {
        double most = 0, power = 0;
        int fade = RATE / 200;
        for (int i = 0; i < fade; i++) out[out.length - 1 - i] *= i / (double) fade;
        for (double d : out) most = Math.max(most, Math.abs(d));
        if (out.length > RATE / 2) { // one sharp peak should not make all the rest quiet
            double gain = 1, limit = 0.5 * most;
            double[] near = new double[out.length];
            int ahead = RATE / 250;
            for (int i = 0; i < out.length; i += 22) {
                double top = 0;
                for (int k = Math.max(0, i - ahead); k < Math.min(out.length, i + 2 * ahead); k++) top = Math.max(top, Math.abs(out[k]));
                for (int k = i; k < Math.min(out.length, i + 22); k++) near[k] = Math.min(1, limit / Math.max(1e-9, top));
            }
            most = 0;
            for (int i = 0; i < out.length; i++) {
                gain += (near[i] - gain) * (near[i] < gain ? 0.02 : 0.001);
                out[i] *= gain;
                most = Math.max(most, Math.abs(out[i]));
            }
        }
        byte[] b = new byte[2 * (out.length + TAIL)];
        for (int i = 0; i < out.length; i++) {
            int s = (int) Math.round(32767 * peak * out[i] / most);
            power += (double) s * s;
            b[2 * i] = (byte) s;
            b[2 * i + 1] = (byte) (s >> 8);
        }
        AudioFormat f = new AudioFormat(RATE, 16, 1, true, false);
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(b), f, out.length + TAIL), AudioFileFormat.Type.WAVE, new File(dir, name + ".wav"));
        System.out.printf("%-16s %.2f s  peak %.2f  rms %.1f dB%n", name, out.length / (double) RATE, peak, 10 * Math.log10(power / out.length) - 20 * Math.log10(32768));
    }
}
