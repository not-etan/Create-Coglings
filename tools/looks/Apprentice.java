import java.io.IOException;
/** The current shape in plain andesite and iron: the cheap, early-looking one. */
public class Apprentice extends Recast {
    static final int[] LIGHT = {0x4b4f4d, 0x626764, 0x787e7a, 0x8d948f, 0xa3aaa4, 0xb7beb7, 0xc9cfc8, 0xdde1da};
    void recast() {
        swap(0, 0, 30, 13, ArtGen.BRASS, LIGHT, -1); swap(36, 13, 12, 5, ArtGen.BRASS, ArtGen.IRON, 1); swap(0, 26, 32, 12, ArtGen.BRASS, ArtGen.WOOD, 1); swap(46, 0, 14, 4, ArtGen.ANDESITE, ArtGen.BRASS, 0);
        // seams and rivets on the bare head
        for (int f = 0; f < 4; f++) { int x = f == 0 ? 0 : f == 1 ? 7 : f == 2 ? 15 : 22, w = f % 2 == 0 ? 7 : 8; skin.px(x, 8, LIGHT[1]); skin.px(x + w - 1, 8, LIGHT[1]); }
        for (int j = 7; j < 12; j++) { skin.px(3, j, LIGHT[2]); skin.px(18, j, LIGHT[2]); }
        // cool blue-white lamps instead of warm ones
        int[] c = {0xbfe9ee, 0x9fdbe6, 0x5fb3c8, 0xdff6f6, 0xf6ffff, 0x86cfdf, 0x5fb3c8, 0x86cfdf, 0x3f8ea6};
        for (int e = 0; e < 2; e++) for (int j = 0; j < 3; j++) for (int i = 0; i < 3; i++) { skin.px(31 + 8 * e + i, 1 + j, c[j * 3 + i]); glow.px(31 + 8 * e + i, 1 + j, c[j * 3 + i]); }
    }
    public static void main(String[] a) throws IOException { new Apprentice().run("apprentice"); }
}
