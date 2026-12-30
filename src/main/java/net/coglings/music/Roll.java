package net.coglings.music;

import java.util.ArrayList;
import java.util.List;

/**
 * Paper on which a piece is written before it goes onto a barrel. A line of music is one word for each beat: a note such as C4 or F#5,
 * several joined with +, "-" to hold on, "." for silence. Bars are divided by "|" and have to be full.
 */
final class Roll {
    private final double beat;
    private final int bar;
    private final List<Barrel.Pin> pins = new ArrayList<>();
    private int end;

    /** Milliseconds of a beat, and beats in a bar. */
    Roll(double beat, int bar) {
        this.beat = beat;
        this.bar = bar;
    }

    Barrel barrel(int silence) { return new Barrel(pins, end + silence); }

    private void pin(double at, double length, int pitch, double force, Voice v) {
        // a barrel is never quite even: a few milliseconds and a little force, the same each time
        int k = pins.size() * 7919 + pitch * 31, wobble = Math.floorMod(k * 0x45D9F3B >>> 8, 1000);
        int start = (int) Math.max(0, Math.round(at * beat) + (at == 0 ? 0 : wobble % 9 - 4)), len = (int) Math.max(30, Math.round(length * beat));
        pins.add(new Barrel.Pin(start, len, pitch, Math.clamp(Math.round(force * (0.95 + 0.1 * wobble / 1000)), 1, 127), v));
        end = Math.max(end, start + len);
    }

    /** From this bar on. Held is how much of its time a note sounds, 1 for all of it. */
    Roll line(Voice v, int from, double force, double held, int shift, String music) {
        String[] bars = music.trim().split("\\s*\\|\\s*");
        List<String> beats = new ArrayList<>();
        for (int i = 0; i < bars.length; i++) {
            String[] w = bars[i].trim().split("\\s+");
            if (w.length != bar) throw new IllegalArgumentException("Bar " + (i + 1) + " has " + w.length + " beats: " + bars[i]);
            beats.addAll(List.of(w));
        }
        for (int i = 0; i < beats.size(); i++) {
            String w = beats.get(i);
            if (w.equals(".") || w.equals("-")) continue;
            int n = 1;
            while (i + n < beats.size() && beats.get(i + n).equals("-")) n++;
            double accent = i % bar == 0 ? 1.08 : i % 2 == 0 ? 1 : 0.92;
            for (String p : w.split("\\+")) pin(from * bar + i, n * held, pitch(p) + shift, force * accent, v);
        }
        return this;
    }

    Roll line(Voice v, int from, double force, String music) { return line(v, from, force, 0.92, 0, music); }

    /** The same bar over and over: x for a strong blow, o for a soft one. */
    Roll beat(Voice v, int from, int bars, double force, int pitch, String pattern) {
        String[] w = pattern.trim().split("\\s+");
        for (int b = 0; b < bars; b++) for (int i = 0; i < w.length; i++)
            if (!w[i].equals(".")) pin((from + b) * bar + i * (double) bar / w.length, 0.3, pitch, force * (w[i].equals("x") ? 1 : 0.6), v);
        return this;
    }

    /** Clockwork, tick and tock in turn. */
    Roll clock(int from, int bars, double force, int every) {
        for (int i = 0; i < bars * bar; i += every) pin(from * bar + i, 0.2, i / every % 2 == 0 ? 72 : 48, force * (i % bar == 0 ? 1.15 : 1), Voice.TICK);
        return this;
    }

    // ------------------------------------------------------------------------------------------------ chords

    /** Chords such as C, Am, G7, evenly spread over their bars: "G | D7 G" is one bar of G and one with two halves. */
    private record Chord(double at, double length, int root, int[] tones) {}

    private List<Chord> chords(int from, String names) {
        List<Chord> l = new ArrayList<>();
        String[] bars = names.trim().split("\\s*\\|\\s*");
        for (int b = 0; b < bars.length; b++) {
            String[] w = bars[b].trim().split("\\s+");
            for (int i = 0; i < w.length; i++) {
                String root = w[i].length() > 1 && "#b".indexOf(w[i].charAt(1)) >= 0 ? w[i].substring(0, 2) : w[i].substring(0, 1), kind = w[i].substring(root.length());
                int[] tones = switch (kind) { case "" -> new int[]{0, 4, 7}; case "m" -> new int[]{0, 3, 7}; case "7" -> new int[]{0, 4, 10}; case "m7" -> new int[]{0, 3, 10}; case "5" -> new int[]{0, 7}; default -> throw new IllegalArgumentException(w[i]); };
                l.add(new Chord((from + b) * bar + i * (double) bar / w.length, (double) bar / w.length, pitch(root + "4") % 12, tones));
            }
        }
        return l;
    }

    /** The note of this name at or above the lowest one allowed. */
    private static int above(int lowest, int tone) { return lowest + Math.floorMod(tone - lowest, 12); }

    /** The bass on some beats of the bar and the chord on others: r root, f fifth, c chord, C a long chord. */
    Roll pump(Voice low, Voice high, int from, double bassForce, double chordForce, String pattern, String names) {
        String[] w = pattern.trim().split("\\s+");
        for (Chord c : chords(from, names)) for (int i = 0; i < c.length; i++) {
            String s = w[(int) (c.at + i) % bar % w.length];
            if (s.equals("r")) pin(c.at + i, 1.5, above(40, c.root), bassForce, low);
            if (s.equals("f")) pin(c.at + i, 1.5, i == 0 ? above(40, c.root) : above(38, c.root + 7), bassForce * 0.92, low);
            if (s.equals("c")) for (int t : c.tones) pin(c.at + i, 0.55, above(55, c.root + t), chordForce, high);
            if (s.equals("C")) for (int t : c.tones) pin(c.at + i, Math.min(c.length - i, 1.9), above(55, c.root + t), chordForce, high);
        }
        return this;
    }

    /** Held for as long as the chord lasts. */
    Roll pad(Voice v, int from, double force, int lowest, String names) {
        for (Chord c : chords(from, names)) for (int t : c.tones) pin(c.at, c.length * 0.97, above(lowest, c.root + t), force, v);
        return this;
    }

    Roll root(int from, double force, String names) {
        for (Chord c : chords(from, names)) pin(c.at, c.length * 0.95, above(39, c.root), force, Voice.BASS);
        return this;
    }

    /** The chord one note after the other: digits count its notes upwards from the lowest one allowed. */
    Roll arp(Voice v, int from, double force, int lowest, String pattern, String names) {
        String[] w = pattern.trim().split("\\s+");
        for (Chord c : chords(from, names)) {
            int[] up = java.util.Arrays.stream(c.tones).map(t -> above(lowest, c.root + t)).sorted().toArray();
            for (int i = 0; i < c.length; i++) {
                String s = w[(int) (c.at + i) % bar % w.length];
                if (s.equals(".")) continue;
                int k = Integer.parseInt(s) - 1;
                pin(c.at + i, 1, up[k % up.length] + 12 * (k / up.length), force * (i % 2 == 0 ? 1 : 0.88), v);
            }
        }
        return this;
    }

    private static int pitch(String s) {
        int step = "C D EF G A B".indexOf(s.charAt(0)), at = 1;
        if (step < 0) throw new IllegalArgumentException("No such note: " + s);
        if (s.charAt(1) == '#') { step++; at++; }
        else if (s.charAt(1) == 'b') { step--; at++; }
        return 12 * (Integer.parseInt(s.substring(at)) + 1) + step;
    }
}
