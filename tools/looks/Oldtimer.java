import java.io.IOException;
import java.util.*;
/** The current shape in weathered copper, with one big monocle lens. */
public class Oldtimer extends Recast {
    static final int[] PATINA = {0x1f4038, 0x2b574c, 0x376f61, 0x458877, 0x56a08c, 0x6cb8a2, 0x8bd0ba, 0xb4e6d4};
    void shape() { ArtGen.shape(); var h = ArtGen.PARTS.get("head"); h.cubes.removeIf(c -> c.u() == 38); h.c(28, 27, 0, -5.4, -4.6, 5, 5, 1); }
    void recast() {
        swap(0, 0, 30, 13, ArtGen.BRASS, ArtGen.COPPER, 0); swap(36, 13, 12, 5, ArtGen.BRASS, PATINA, 0);
        // patina runs down from the seams: longer streaks near the corners
        int[] run = {4, 2, 1, 1, 0, 1, 3, 3, 1, 0, 0, 1, 0, 2, 4, 4, 2, 1, 0, 1, 1, 2, 3, 4, 2, 1, 1, 0, 2, 3};
        for (int x = 0; x < 30; x++) { for (int j = 0; j < run[x]; j++) skin.px(x, 7 + j, PATINA[Math.max(1, 6 - j)]); }
        for (int y = 0; y < 7; y++) for (int x = 7; x < 15; x++) { boolean rim = y == 0 || y == 6 || x == 7 || x == 14; if (rim || (x * 5 + y * 3) % 7 < 2) skin.px(x, y, PATINA[rim ? 5 : 4]); }
        for (int x = 0; x < 30; x++) skin.px(x, 12, ArtGen.COPPER[2]); skin.px(10, 12, ArtGen.IRON[0]); skin.px(11, 12, ArtGen.IRON[0]);
        // monocle: 5x5 brass ring around a pale green glass
        for (int y = 0; y < 5; y++) for (int x = 38; x < 46; x++) if (y < 4) { skin.clear(x, y); glow.clear(x, y); }
        ArtGen.Img g = skin; ArtGen.box(g, 28, 27, 5, 5, 1, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, ArtGen.BRASS, 3); if (s.equals("front")) i.art(x, y, Map.of('B', ArtGen.BRASS[6], 'b', ArtGen.BRASS[3], 'a', 0xe9ffe0, 'c', 0xa9e6a0, 'd', 0x6fbf78, 'k', 0x1d3a26), "BBBBb", "Bacdb", "Bckdb", "Bcddb", "bbbbb"); });
        for (int y = 1; y < 4; y++) for (int x = 1; x < 4; x++) if (!(x == 2 && y == 2)) glow.b.setRGB(29 + x, 28 + y, skin.b.getRGB(29 + x, 28 + y));
        int[][] c = {{0xe9ffe0, 0xa9e6a0, 0x6fbf78}, {0xa9e6a0, 0x1d3a26, 0x6fbf78}, {0x6fbf78, 0x6fbf78, 0x4c9258}}; for (int y = 0; y < 3; y++) for (int x = 0; x < 3; x++) { skin.px(31 + x, 1 + y, c[y][x]); if (x == 1 && y == 1) glow.clear(32, 2); else glow.px(31 + x, 1 + y, c[y][x]); }
    }
    public static void main(String[] a) throws IOException { new Oldtimer().run("oldtimer"); }
}
