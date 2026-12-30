import java.io.File;
import java.io.FileInputStream;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import net.minecraft.client.sounds.JOrbisAudioStream;

/** Reads the packed noises the way the game does and compares them with what they were made from. */
public class Check {
    public static void main(String[] a) throws Exception {
        boolean bad = false;
        for (File w : new File(a[0]).listFiles((d, n) -> n.endsWith(".wav"))) {
            byte[] b = Files.readAllBytes(w.toPath());
            double[] was = new double[(b.length - 44) / 2];
            for (int i = 0; i < was.length; i++) was[i] = (short) (b[44 + 2 * i] & 255 | b[45 + 2 * i] << 8);
            File f = new File(a[1], w.getName().replace(".wav", ".ogg"));
            String is;
            boolean ok = false;
            try (JOrbisAudioStream in = new JOrbisAudioStream(new FileInputStream(f))) {
                ShortBuffer s = in.readAll().order(ByteOrder.nativeOrder()).asShortBuffer();
                double xy = 0, xx = 1, yy = 1;
                for (int i = 0; i < Math.min(was.length, s.remaining()); i++) { double x = was[i], y = s.get(i); xy += x * y; xx += x * x; yy += y * y; }
                double like = xy / Math.sqrt(xx * yy);
                ok = in.getFormat().getChannels() == 1 && in.getFormat().getSampleRate() == 44100 && like > 0.95 && s.remaining() >= was.length - 6000; // the silence at the end may go
                is = s.remaining() + " of " + was.length + " samples, like the original " + Math.round(1000 * like) / 1000.0;
            } catch (java.io.IOException e) {
                is = e.toString();
            }
            bad |= !ok;
            System.out.printf("%-20s %6d bytes, %s %s%n", f.getName(), f.length(), is, ok ? "" : "<-- WRONG");
        }
        if (bad) System.exit(1);
    }
}
