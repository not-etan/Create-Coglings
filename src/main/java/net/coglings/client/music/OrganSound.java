package net.coglings.client.music;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import javax.sound.sampled.AudioFormat;
import net.coglings.music.Barrel;
import net.coglings.music.StreetOrgan;
import net.minecraft.client.sounds.AudioStream;

/** The street organ as the game wants to have its sounds: a second at a time, whenever it asks for more. */
final class OrganSound implements AudioStream {
    static final AudioFormat FORMAT = new AudioFormat(StreetOrgan.RATE, 16, 1, true, false);
    private final StreetOrgan organ;

    OrganSound(Barrel barrel) { organ = new StreetOrgan(barrel); }

    @Override public AudioFormat getFormat() { return FORMAT; }

    @Override
    public ByteBuffer read(int bytes) {
        short[] s = new short[bytes / 2];
        int n = organ.play(s, 0, s.length);
        return n == 0 ? null : samples(s, n);
    }

    /** What was read last keeps its memory until the sound card has taken it, so it is a new one each time. */
    static ByteBuffer samples(short[] s, int n) {
        TuneSounds.played += n;
        ByteBuffer b = ByteBuffer.allocateDirect(2 * n).order(ByteOrder.nativeOrder());
        ShortBuffer view = b.asShortBuffer();
        view.put(s, 0, n);
        return b;
    }

    @Override public void close() {}

    /** Nothing at all: the sound is over at once. */
    static final AudioStream SILENCE = new AudioStream() {
        @Override public AudioFormat getFormat() { return FORMAT; }
        @Override public ByteBuffer read(int bytes) { return null; }
        @Override public void close() {}
    };
}
