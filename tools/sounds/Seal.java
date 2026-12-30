import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.Arrays;

/** VLC ends its Ogg files with an empty packet, and Minecraft then refuses the whole sound without a word. This takes it off, and gives every file the same stream number so that it comes out the same each time. */
public class Seal {
    public static void main(String[] a) throws Exception {
        for (File f : new File(a[0]).listFiles((d, n) -> n.endsWith(".ogg"))) {
            ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(f.toPath())).order(ByteOrder.LITTLE_ENDIAN);
            int at = 0, last = -1, end = 0;
            while (at < b.capacity()) {
                if (b.getInt(at) != 0x5367674F) throw new IllegalStateException(f + ": no page at " + at);
                int size = size(b, at);
                if (size > 28) { // more than a header and one packet of nothing
                    last = at;
                    end = at + size;
                }
                at += size;
            }
            b.put(last + 5, (byte) (b.get(last + 5) | 4)); // the end of the stream
            for (at = 0; at < end; at += size(b, at)) {
                b.putInt(at + 14, 1);
                b.putInt(at + 22, 0);
                b.putInt(at + 22, sum(b.array(), at, size(b, at)));
            }
            Files.write(f.toPath(), Arrays.copyOf(b.array(), end));
        }
    }

    private static int size(ByteBuffer b, int at) {
        int n = b.get(at + 26) & 255, size = 27 + n;
        for (int i = 0; i < n; i++) size += b.get(at + 27 + i) & 255;
        return size;
    }

    private static int sum(byte[] b, int from, int n) {
        int crc = 0;
        for (int i = from; i < from + n; i++) {
            crc ^= b[i] << 24;
            for (int k = 0; k < 8; k++) crc = crc < 0 ? crc << 1 ^ 0x04C11DB7 : crc << 1;
        }
        return crc;
    }
}
