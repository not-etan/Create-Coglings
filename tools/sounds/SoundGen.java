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
    /** How much of a machine the voice is. 0: a plain reed. 1: it buzzes a bit and rings in a tin body. 2: more of both, and its pitch moves in little jumps of a semitone or more instead of sliding. */
    static final int ROBOT = Integer.getInteger("robot", 0);

    interface Curve { double at(double x); }

    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]);
        dir.mkdirs();
        for (int i = 0; i < 3; i++) { // one turn of the key: the pawl drops over three teeth
            start(0.17, 10 + i);
            double[] at = {0.002, 0.034 + 0.003 * i, 0.07 - 0.003 * i};
            for (int k = 0; k < 3; k++) tooth(at[k], 1 + 0.05 * k + 0.02 * i, k == 2 ? 1 : 0.6);
            knock(at[2], 330, 0.022, 0.35);
            save(dir, "wind" + (i + 1), 0.6);
        }
        start(0.4, 20); // wound up: a latch falls in, softly
        tooth(0.002, 0.7, 0.25);
        for (double[] m : new double[][] {{165, 0.075, 1}, {262, 0.06, 0.6}, {498, 0.04, 0.3}, {1130, 0.018, 0.15}}) knock(0.05, m[0], m[1], m[2]);
        hiss(0.05, 0.012, 900, 0.25);
        save(dir, "wound", 0.65);

        for (int i = 0; i < 2; i++) { // tick, tock
            start(0.06, 30 + i);
            double f = i == 0 ? 1 : 0.8;
            knock(0.001, 2450 * f, 0.006, 1);
            knock(0.001, 3980 * f, 0.004, 0.5);
            knock(0.001, 960 * f, 0.009, 0.45);
            hiss(0.001, 0.0015, 4000, 0.35);
            save(dir, i == 0 ? "tick" : "tock", 0.5);
        }

        start(1.75, 40); // the spring runs out: a whirr that droops, the teeth further and further apart, and one last tick
        double len = 1.15;
        Curve droop = x -> Math.pow(0.17, Math.pow(x, 1.25));
        voice(0, len, x -> 620 * droop.at(x) * (1 + 0.02 * Math.sin(TAU * 7 * x * len)), x -> 0.55 * rise(x, 0.05) * Math.pow(1 - x, 0.8), 0.35);
        for (double t = 0.01; t < len - 0.05; ) {
            tooth(t, 0.6 + 0.4 * droop.at(t / len), 0.32 * (1 - 0.6 * t / len));
            t += 1 / (46 * droop.at(t / len));
        }
        knock(1.5, 1500, 0.009, 0.5);
        knock(1.5, 620, 0.016, 0.5);
        hiss(1.5, 0.002, 3000, 0.2);
        save(dir, "run_down", 0.55);

        start(0.85, 50); // a card goes in, ka-chunk, and two notes: got it
        hiss(0, 0.05, 2600, 0.12);
        tooth(0.06, 0.8, 0.5);
        knock(0.06, 610, 0.02, 0.4);
        for (double[] m : new double[][] {{140, 0.06, 0.9}, {372, 0.045, 0.5}, {815, 0.03, 0.3}, {1720, 0.02, 0.15}}) knock(0.175, m[0], m[1], m[2]);
        hiss(0.175, 0.012, 1500, 0.3);
        note(0.37, 0.11, 784, 0.55);
        note(0.51, 0.22, 1175, 0.6);
        save(dir, "new_job", 0.62);

        for (int i = 0; i < 3; i++) { // brrp?
            start(0.42, 60 + i);
            double low = new double[] {392, 415, 370}[i], high = new double[] {740, 830, 660}[i], roll = 27 + 2 * i, l = 0.36 + 0.02 * (i - 1);
            voice(0.005, l, x -> x < 0.5 ? low * (1 - 0.06 * Math.sin(Math.PI * x * 2)) : low * Math.pow(high / low, Math.pow((x - 0.5) * 2, 1.4)),
                x -> { double r = Math.max(0, 1 - Math.max(0, x - 0.5) * 5); return rise(x, 0.06) * fall(x, 0.1) * (1 - 0.85 * r * Math.pow(0.5 + 0.5 * Math.cos(TAU * roll * x * l + Math.PI), 1.5)); }, 0.75);
            save(dir, "puzzled" + (i + 1), 0.5);
        }

        start(0.85, 200); // all done, brrrp-pa-dee: the same rolled start as the question, then up a major chord, and it stays there
        double purr = 0.2, cheer = 0.44;
        voice(0.005, purr, x -> 523 * (1 + 0.05 * x), x -> 0.85 * rise(x, 0.08) * fall(x, 0.12) * (1 - 0.85 * Math.pow(0.5 + 0.5 * Math.cos(TAU * 27 * x * purr + Math.PI), 1.5)), 0.75);
        voice(0.22, 0.09, x -> 659 * (1 - 0.08 * Math.exp(-x * 7)), x -> 0.8 * rise(x, 0.08) * fall(x, 0.3), 0.6);
        voice(0.325, cheer, x -> 1047 * (1 - 0.16 * Math.exp(-x * 22)) * (1 + 0.012 * Math.sin(TAU * 6.5 * x * cheer) * x), x -> rise(x, 0.03) * Math.pow(1 - x, 0.9), 0.5);
        save(dir, "done", 0.5);

        start(0.85, 100); // to itself: a wheel spins up and down again
        Curve spin = x -> Math.sin(Math.PI * Math.pow(x, 0.8));
        voice(0, 0.8, x -> 190 + 210 * spin.at(x), x -> 0.5 * spin.at(x), 0.4);
        for (double t = 0.03; t < 0.75; t += 1 / (14 + 26 * spin.at(t / 0.8))) tooth(t, 0.8, 0.16 * spin.at(t / 0.8));
        save(dir, "idle1", 0.4);
        start(0.8, 101); // hm-hmm
        voice(0.01, 0.2, x -> 330 * (1 - 0.03 * x), x -> 0.7 * rise(x, 0.2) * fall(x, 0.35), 0.12);
        voice(0.27, 0.46, x -> 415 + 6 * Math.sin(TAU * 5.5 * x * 0.46), x -> 0.8 * rise(x, 0.12) * fall(x, 0.6), 0.12);
        save(dir, "idle2", 0.4);
        start(0.6, 102); // a small spring lets go
        voice(0, 0.5, x -> 300 + 130 * Math.sin(TAU * 11 * x * 0.5) * (1 - x), x -> 0.7 * rise(x, 0.02) * Math.pow(1 - x, 2), 0.3);
        tooth(0.002, 0.8, 0.3);
        save(dir, "idle3", 0.4);
        start(0.75, 103); // and a question to nobody
        note(0.01, 0.1, 587, 0.5);
        note(0.15, 0.1, 494, 0.45);
        note(0.31, 0.24, 659, 0.5);
        save(dir, "idle4", 0.35);

        start(0.95, 110); // it has a name
        double[] tune = {1047, 1319, 1047, 1319, 1047, 1319, 1568};
        for (int i = 0; i < 6; i++) note(0.01 + 0.066 * i, 0.075, tune[i], 0.45 + 0.02 * i);
        voice(0.42, 0.42, x -> 1568 * (1 + 0.012 * Math.sin(TAU * 7 * x * 0.42)), x -> 0.62 * rise(x, 0.04) * Math.pow(1 - x, 1.3), 0.15);
        save(dir, "named", 0.5);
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

    /** One tooth of a ratchet. */
    static void tooth(double at, double pitch, double loud) {
        double p = pitch * (0.98 + 0.04 * random.nextDouble());
        knock(at, 1980 * p, 0.007, 0.7 * loud);
        knock(at, 3270 * p, 0.005, 0.4 * loud);
        knock(at, 870 * p, 0.009, 0.4 * loud);
        hiss(at, 0.002, 3500, 0.3 * loud);
    }

    /** The voice: a small reed. Bright 0 is nearly a whistle, 1 nearly a kazoo. */
    static void voice(double at, double seconds, Curve hertz, Curve loud, double bright) {
        double phase = 0, step = 0.028 / seconds;
        int n = (int) (seconds * RATE), from = (int) (at * RATE), pipe = (int) (0.0011 * RATE);
        double[] v = new double[n + (ROBOT > 0 ? RATE / 50 : 0)]; // the tin rings on a moment
        for (int i = 0; i < n; i++) {
            double x = i / (double) n, s = 0;
            double f = ROBOT > 1 ? semitone(hertz.at(Math.min(1, (Math.floor(x / step) + 0.5) * step))) : hertz.at(x);
            phase += TAU * f / RATE;
            for (int k = 1; k <= 9 && k * f < 9000; k++) s += Math.pow(bright * 0.8 + 0.12 * ROBOT, k - 1) * (k % 2 == 1 ? 1 : ROBOT > 0 ? 0.3 : 0.7) * Math.sin(k * phase);
            v[i] = loud.at(x) * s * 0.7;
            if (ROBOT > 0) v[i] *= 1 - (0.2 + 0.15 * ROBOT) * (0.5 - 0.5 * Math.cos(TAU * 52 * i / RATE));
        }
        if (ROBOT > 0) for (int i = pipe; i < v.length; i++) v[i] += (0.36 + 0.06 * ROBOT) * v[i - pipe];
        for (int i = 0; i < v.length && from + i < out.length; i++) out[from + i] += v[i] * (i < n ? 1 : (v.length - i) / (double) (v.length - n));
    }

    /** The nearest note of a piano. */
    static double semitone(double hertz) { return 440 * Math.pow(2, Math.round(12 * Math.log(hertz / 440) / Math.log(2)) / 12.0); }

    /** One note of it, with a little run-up. */
    static void note(double at, double seconds, double hertz, double loud) {
        voice(at, seconds, x -> hertz * (1 - 0.12 * Math.exp(-x * seconds / 0.012)), x -> loud * rise(x, Math.min(0.5, 0.008 / seconds)) * Math.pow(fall(x, 0.75), 1.2), 0.3);
    }

    static void save(File dir, String name, double peak) throws Exception {
        double most = 0, power = 0;
        int fade = RATE / 200;
        for (int i = 0; i < fade; i++) out[out.length - 1 - i] *= i / (double) fade;
        for (double d : out) most = Math.max(most, Math.abs(d));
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
