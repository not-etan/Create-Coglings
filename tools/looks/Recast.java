import java.io.IOException;
/** The current shape in other metals. Subclasses say which ramp replaces which, per area of the sheet. */
abstract class Recast extends LookKit {
    void shape() { ArtGen.shape(); }
    void draw() { ArtGen.Img[] s = ArtGen.entity(); skin = s[0]; paint = s[1]; glow = s[2]; recast(); }
    abstract void recast();
    void swap(int x, int y, int w, int h, int[] from, int[] to, int shift) { for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) for (int k = 0; k < 8; k++) if (skin.b.getRGB(i, j) == (0xff000000 | from[k])) { skin.px(i, j, to[Math.max(0, Math.min(7, k + shift))]); break; } }
}
