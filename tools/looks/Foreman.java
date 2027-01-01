import java.io.IOException;
import java.util.*;
/** The current look, refined: calmer metal, goggles with pupils, moustache, waistcoat and a bowler. */
public class Foreman extends LookKit {
    static final int[] B = ArtGen.BRASS, A = ArtGen.ANDESITE, C = ArtGen.COPPER, W = ArtGen.WOOD, I = ArtGen.IRON, P = ArtGen.PAINT;
    void cut() { solidPlate("head", 50, 6, new int[]{1, 0, 4, 1, 50, 6}, new int[]{0, 1, 2, 1, 36, 54}, new int[]{4, 1, 2, 1, 44, 54}); } // moustache
    void shape() {
        for (int s = -1; s <= 1; s += 2) { part(s < 0 ? "right_leg" : "left_leg", null, 2 * s, 19, 0).c(56, 0, -1, 0, -1, 2, 3, 2).c(48, 13, -1.5, 3, -2.5, 3, 2, 4); }
        part("body", null, 0, 19, 0).c(0, 12, -4, -7, -3, 8, 7, 6).c(0, 55, -4, -1.4, -3, 8, 1, 6, .3).c(28, 19, -2, -6.2, -3.7, 4, 4, 1);
        part("needle", "body", 0, -4.2, -3.78).c(50, 9, -.5, -1.5, 0, 1, 2, 0);
        part("collar", "body", 0, -7.5, 0).c(0, 25, -4, -.5, -4, 8, 1, 8, .05);
        for (int i = 0; i < 4; i++) part("tooth" + i, "collar", 0, i % 2 == 0 ? 0 : .02, 0, i * 45).c(32, 25, -5.5, -.5, -1, 11, 1, 2);
        part("head", "body", 0, -8, 0).c(0, 0, -4, -5, -3.5, 8, 5, 7).c(30, 0, -3, -6, -2.5, 6, 1, 5).c(30, 6, -4, -4.9, -4.3, 4, 4, 1, -.06).c(40, 6, 0, -4.9, -4.3, 4, 4, 1, -.06).c(50, 6, -3, -1.6, -4.45, 6, 2, 1).c(54, 9, -5, -3.5, -1, 1, 2, 2).c(54, 9, 4, -3.5, -1, 1, 2, 2);
        part("cap", "head", 0, -5, 0).c(0, 45, -4.5, -1, -4, 9, 1, 8).c(38, 40, -3, -4, -2.5, 6, 3, 5, .35);
        for (int s = -1; s <= 1; s += 2) part(s < 0 ? "right_arm" : "left_arm", "body", 5 * s, -5.5, 0).c(28, 12, -1, -1, -1, 2, 5, 2).c(36, 12, -1.5, 3.5, -1.5, 3, 2, 3).c(52, 0, -1.5, 5.5, -.5, 1, 2, 1).c(52, 0, .5, 5.5, -.5, 1, 2, 1);
        part("key", "body", 0, -5, 3).c(40, 19, -.5, -.5, 0, 1, 1, 2).c(32, 28, -4.5, -2.5, 2, 9, 5, 1);
        part("fine_key", "body", 0, -5, 3).c(40, 19, -.5, -.5, 0, 1, 1, 2).c(32, 34, -4.5, -2.5, 2, 9, 5, 1);
    }
    /** plate without speckle: light from above, soft lower third, crisp edges */
    static void calm(ArtGen.Img g, int x, int y, int w, int h, int[] m, int mid) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { int t = mid; if (h > 3) t += j < h / 3 ? 1 : j >= h - h / 3 ? -1 : 0; if (w > 2 && h > 2) { if (j == 0) t++; if (j == h - 1 || i == w - 1) t--; } g.px(x + i, y + j, m[Math.max(0, Math.min(7, t))]); } }
    void draw() {
        ArtGen.box(skin, 0, 0, 8, 5, 7, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, B, s.equals("bottom") ? 2 : 5); if (s.equals("top") || s.equals("bottom")) return; for (int k = 0; k < w; k++) g.px(x + k, y + h - 1, B[3]); g.px(x, y + h - 1, B[6]); g.px(x + w - 1, y + h - 1, B[2]);
            if (s.equals("back")) for (int k = 2; k < 6; k++) { g.px(x + k, y + 1, I[1]); g.px(x + k, y + 2, B[6]); g.px(x + k, y + 3, I[1]); } });
        ArtGen.box(skin, 30, 0, 6, 1, 5, (g, s, x, y, w, h) -> calm(g, x, y, w, h, B, 5));
        for (int e = 0; e < 2; e++) { int E = e; ArtGen.box(skin, 30 + 10 * e, 6, 4, 4, 1, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, B, 5); if (!s.equals("front")) return;
                g.art(x, y, Map.of('l', B[5], 'L', B[3], 'a', B[6], 'b', B[5], 'c', B[4], 'w', 0xfff6d5, 'o', 0xffd27a, 'd', 0xffb347, 'k', 0x3a1d10), "lLLl", E == 0 ? "bowb" : "bwob", E == 0 ? "bdkb" : "bkdb", "cccc"); });
            int gx = 31 + 10 * e, gy = 7; for (int j = 1; j < 3; j++) for (int k = 1; k < 3; k++) if (skin.b.getRGB(gx + k, gy + j) != (0xff000000 | 0x3a1d10)) glow.b.setRGB(gx + k, gy + j, skin.b.getRGB(gx + k, gy + j)); }
        // moustache: two brushed copper wings
        ArtGen.box(skin, 50, 6, 6, 2, 1, (g, s, x, y, w, h) -> { if (s.equals("front") || s.equals("back")) g.art(x, y, Map.of('a', W[4], 'b', W[2], 'c', W[1], 'd', W[0]), ".abba.", "bc..cb"); else if (s.equals("top")) for (int k = 1; k < 5; k++) g.px(x + k, y, W[4]); else if (s.equals("bottom")) for (int k : new int[]{0, 1, 4, 5}) g.px(x + k, y, W[0]); else g.px(x, y + 1, W[2]); });
        ArtGen.box(skin, 54, 9, 1, 2, 2, (g, s, x, y, w, h) -> calm(g, x, y, w, h, A, 4));
        skin.px(50, 9, I[0]); skin.px(50, 10, I[1]); skin.px(51, 9, I[0]); skin.px(51, 10, I[1]);
        // body: planks and andesite frame at the back, a dyed waistcoat around the sides, open at the front
        ArtGen.box(skin, 0, 12, 8, 7, 6, (g, s, x, y, w, h) -> { if (s.equals("top") || s.equals("bottom")) { calm(g, x, y, w, h, A, 3); return; } g.planks(x, y, w, h, 4); g.frame(x, y, w, h, A, 5, 1); if (s.equals("back")) { g.rect(x + 2, y + 1, 4, 2, B[4]); g.px(x + 2, y + 1, B[6]); g.px(x + 5, y + 2, B[2]); g.px(x + 3, y + 1, I[0]); g.px(x + 4, y + 1, I[0]); } });
        ArtGen.box(paint, 0, 12, 8, 7, 6, (g, s, x, y, w, h) -> { if (s.equals("top") || s.equals("bottom")) return; if (s.equals("front")) { for (int j = 0; j < h - 1; j++) for (int k = 0; k < w; k++) { int in = Math.min(k, w - 1 - k), edge = j < 2 ? 2 : j < 5 ? 1 : 2; if (in < edge) g.px(x + k, y + j, P[in == edge - 1 ? 6 : 4]); } g.px(x + 2, y + 5, P[5]); g.px(x + 5, y + 5, P[5]); }
            else if (!s.equals("back")) { calm(g, x, y, w, h - 1, P, 4); for (int k = 1; k < w - 1; k++) g.px(x + k, y + 4, P[2]); } else for (int j = 3; j < h - 1; j++) for (int k = 0; k < w; k++) g.px(x + k, y + j, P[j == 3 ? 5 : 4 - (k == 4 ? 1 : 0)]); });
        ArtGen.box(skin, 0, 55, 8, 1, 6, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, W, s.equals("bottom") ? 1 : 2); if (s.equals("front")) { g.px(x + 3, y, B[6]); g.px(x + 4, y, B[5]); } });
        ArtGen.box(skin, 28, 19, 4, 4, 1, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, B, 4); if (s.equals("front")) g.art(x, y, Map.of('o', B[2], 'O', B[6], 'w', 0xf3ead2, 'g', 0x7fae5a, 'r', 0xc9483a, 'k', 0xd8c9a4), "OOOo", "Orgo", "Owko", "oooo"); });
        ArtGen.box(skin, 0, 25, 8, 1, 8, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, B, s.equals("bottom") ? 2 : 4); if (h == 8) g.frame(x + 1, y + 1, 6, 6, B, 3, 2); });
        ArtGen.box(skin, 32, 25, 11, 1, 2, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, B, s.equals("bottom") ? 2 : 4); if (w > 2) { for (int j = 0; j < h; j++) { g.px(x, y + j, B[6]); g.px(x + w - 1, y + j, B[5]); } } });
        // bowler, dyed, with a brass band
        ArtGen.box(paint, 0, 45, 9, 1, 8, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, P, s.equals("bottom") ? 1 : 4); if (s.equals("top")) g.frame(x, y, w, h, P, 6, 3); });
        ArtGen.box(paint, 38, 40, 6, 3, 5, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, P, s.equals("top") ? 5 : 4); if (s.equals("top")) { g.frame(x, y, w, h, P, 3, 2); g.px(x + 2, y + 1, P[7]); g.px(x + 1, y + 2, P[7]); g.px(x + 2, y + 2, P[7]); } else for (int c : new int[]{0, w - 1}) g.px(x + c, y, P[2]); });
        ArtGen.box(skin, 38, 40, 6, 3, 5, (g, s, x, y, w, h) -> { if (h == 3) for (int k = 0; k < w; k++) { g.px(x + k, y + 2, B[k == 0 ? 6 : 4]); paint.clear(x + k, y + 2); } });
        // shirt sleeves with dyed garters, brass cuffs
        ArtGen.box(skin, 28, 12, 2, 5, 2, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, A, 5); if (h == 5) for (int k = 0; k < w; k++) { g.px(x + k, y + 3, A[2]); g.px(x + k, y + 4, A[4]); } });
        ArtGen.box(paint, 28, 12, 2, 5, 2, (g, s, x, y, w, h) -> { if (h == 5) for (int k = 0; k < w; k++) { g.px(x + k, y, P[5]); g.px(x + k, y + 1, P[4]); } else if (s.equals("top")) calm(g, x, y, w, h, P, 5); });
        ArtGen.box(skin, 36, 12, 3, 2, 3, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, B, s.equals("bottom") ? 2 : 4); if (h == 2) for (int k = 0; k < w; k++) g.px(x + k, y, B[k == 0 ? 7 : 6]); });
        ArtGen.box(skin, 52, 0, 1, 2, 1, (g, s, x, y, w, h) -> calm(g, x, y, w, h, I, 5));
        ArtGen.box(skin, 56, 0, 2, 3, 2, (g, s, x, y, w, h) -> calm(g, x, y, w, h, I, 4));
        ArtGen.box(skin, 48, 13, 3, 2, 4, (g, s, x, y, w, h) -> { calm(g, x, y, w, h, I, s.equals("bottom") ? 1 : 3); if (h == 2) for (int k = 0; k < w; k++) g.px(x + k, y + 1, I[1]); if (s.equals("front")) { g.px(x, y, B[5]); g.px(x + 1, y, B[6]); g.px(x + 2, y, B[4]); } });
        ArtGen.box(skin, 40, 19, 1, 1, 2, (g, s, x, y, w, h) -> calm(g, x, y, w, h, I, 5));
        bow(32, 28, B, I[5]); bow(32, 34, C, 0xff8585);
    }
    void bow(int u, int v, int[] m, int mid) { String[] bow = {".aa...aa.", "a..a.a..a", "a..aca..a", "b..b.b..b", ".bb...bb."};
        for (int f = 0; f < 2; f++) for (int j = 0; j < 5; j++) for (int i = 0; i < 9; i++) { char c = bow[j].charAt(i); if (c != '.') skin.px(u + 1 + 10 * f + i, v + 1 + j, c == 'c' ? mid : m[(c == 'a' ? 6 : 4) - f]); }
        for (int f = 0; f < 2; f++) for (int i : new int[]{1, 2, 6, 7}) skin.px(u + 1 + 9 * f + i, v, m[5 - 2 * f]);
        for (int j = 1; j < 4; j++) { skin.px(u, v + 1 + j, m[4]); skin.px(u + 10, v + 1 + j, m[4]); } }
    public static void main(String[] a) throws IOException { new Foreman().run("foreman"); }
}
