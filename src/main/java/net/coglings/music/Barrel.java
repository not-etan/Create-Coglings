package net.coglings.music;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** The pins of a barrel organ: all notes of a piece, sorted by when they start. No game types in here, so that it can be played and tested without the game. */
public final class Barrel {
    /** Times in milliseconds, pitch as in MIDI (60 = middle C), force 1 to 127. */
    public record Pin(int start, int length, int pitch, int force, Voice voice) {}

    public static final int MOST_PINS = 12_000, LONGEST = 600_000, MOST_BYTES = 120_000;
    private static final int LONGEST_NOTE = 20_000;

    private final List<Pin> pins;
    private final int length;

    public Barrel(List<Pin> pins, int length) {
        List<Pin> l = new ArrayList<>(pins);
        l.sort(Comparator.comparingInt(Pin::start));
        this.pins = List.copyOf(l);
        this.length = length;
    }

    public List<Pin> pins() { return pins; }
    /** Milliseconds, with the silence at the end. */
    public int length() { return length; }

    /** One of a melody's voices as another mod keeps it, before it is known who plays it. */
    public record Line(String name, List<Pin> notes) {}

    /**
     * Any melody, set for our organ: the highest line for the pipes, the next one for the comb, low notes for the bass, drums for the drum.
     * Too long or too full ones are cut off, everything out of range is left out.
     */
    public static Barrel arrange(List<Line> lines) {
        List<Line> order = new ArrayList<>(lines);
        order.removeIf(l -> l.notes.isEmpty());
        order.sort(Comparator.comparingDouble(l -> -l.notes.stream().mapToInt(Pin::pitch).average().orElse(0)));
        List<Pin> all = new ArrayList<>();
        int tuned = 0;
        for (Line l : order) {
            String n = l.name.toLowerCase(java.util.Locale.ROOT);
            boolean drums = n.contains("drum") || n.contains("percussion");
            Voice usual = drums ? Voice.DRUM : tuned == 0 ? Voice.PIPE : tuned == 1 ? Voice.COMB : Voice.REED;
            if (!drums) tuned++;
            for (Pin p : l.notes) {
                if (p.start < 0 || p.start >= LONGEST || p.pitch < 12 || p.pitch > 120 || p.force <= 0) continue;
                Voice v = drums ? p.pitch >= 42 ? Voice.TICK : Voice.DRUM : p.pitch < 48 ? Voice.BASS : usual;
                all.add(new Pin(p.start, Math.clamp(p.length, 30, LONGEST_NOTE), p.pitch, Math.min(127, p.force), v));
            }
        }
        all.sort(Comparator.comparingInt(Pin::start));
        if (all.size() > MOST_PINS) all = new ArrayList<>(all.subList(0, MOST_PINS));
        int first = all.isEmpty() ? 0 : all.get(0).start, end = 0;
        List<Pin> moved = new ArrayList<>(all.size() + 64);
        int at = -1, top = -1;
        for (int i = 0; i < all.size(); i++) {
            Pin p = all.get(i);
            Pin q = new Pin(p.start - first, p.length, p.pitch, p.force, p.voice);
            moved.add(q);
            end = Math.max(end, q.start + q.length);
            // the comb rings along with the top of the tune, once for all notes that start together
            if (q.voice == Voice.PIPE && (at < 0 || q.start - at > 40)) {
                top = q.pitch;
                at = q.start;
                for (int k = i + 1; k < all.size() && all.get(k).start - first - at <= 40; k++) if (all.get(k).voice == Voice.PIPE) top = Math.max(top, all.get(k).pitch);
                if (tuned == 1) moved.add(new Pin(at, 300, top <= 84 ? top + 12 : top, Math.max(1, p.force / 3), Voice.COMB));
            }
        }
        return new Barrel(moved, Math.min(LONGEST, end) + 1500);
    }

    // ------------------------------------------------------------------------------------------------ on its way to a client

    public byte[] pack() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (var out = new DeflaterOutputStream(bytes)) {
            number(out, length);
            number(out, pins.size());
            int at = 0;
            for (Pin p : pins) {
                number(out, p.start - at);
                number(out, p.length);
                out.write(p.pitch);
                out.write(p.force);
                out.write(p.voice.ordinal());
                at = p.start;
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        return bytes.toByteArray();
    }

    /** What came over the network could be anything. */
    public static Barrel unpack(byte[] bytes) throws IOException {
        try (var in = new InflaterInputStream(new ByteArrayInputStream(bytes))) {
            int length = number(in), n = number(in);
            if (length < 0 || length > LONGEST + 60_000 || n < 0 || n > 2 * MOST_PINS + 64) throw new IOException("Not a melody");
            List<Pin> pins = new ArrayList<>(n);
            int at = 0;
            for (int i = 0; i < n; i++) {
                at += number(in);
                int len = number(in), pitch = in.read(), force = in.read(), voice = in.read();
                if (voice < 0 || at < 0 || at > LONGEST + 60_000) throw new IOException("Not a melody");
                pins.add(new Pin(at, Math.clamp(len, 1, LONGEST_NOTE), pitch, force, Voice.byId(voice)));
            }
            return new Barrel(pins, length);
        }
    }

    private static void number(java.io.OutputStream out, int v) throws IOException {
        for (; (v & ~127) != 0; v >>>= 7) out.write(v & 127 | 128);
        out.write(v);
    }

    private static int number(java.io.InputStream in) throws IOException {
        int v = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int b = in.read();
            if (b < 0) throw new IOException("Cut off");
            v |= (b & 127) << shift;
            if ((b & 128) == 0) return v;
        }
        throw new IOException("Not a number");
    }
}
