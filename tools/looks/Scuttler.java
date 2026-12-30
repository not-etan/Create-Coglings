import java.io.IOException;
import java.util.Map;

/** Scuttler: a low clockwork beetle on four legs. Painted wing cases, a cog for a crest, brass pincers, lamp eyes on stalks. */
public class Scuttler extends LookKit {
    static final int[] B = ArtGen.BRASS, A = ArtGen.ANDESITE, C = ArtGen.COPPER, W = ArtGen.WOOD, I = ArtGen.IRON, P = ArtGen.PAINT;

    int texH() { return 128; } // its shell needs more room

    void shape() {
        // four legs: hip rod, brass knee, shin and foot; diagonal pairs step together
        leg("leg_fr", -1, -2.5, -8, 0); leg("leg_bl", 1, 4.8, -14, 0); leg("leg_fl", 1, -2.5, 8, 3.14); leg("leg_br", -1, 4.8, 14, 3.14);
        // chassis, neck plate, two tiers of wing case, gear housing at the back
        part("body", null, 0, 14.6, -2).c(0, 89, -5, 1.4, -4, 10, 4, 12).c(0, 105, -5, -3.6, -5, 10, 5, 2, -0.05)
            .c(0, 64, -7, -1.6, -3, 14, 3, 11).c(0, 78, -6, -3.6, -2, 12, 2, 9).c(24, 105, -5, -4.6, -1.5, 10, 1, 5).c(20, 41, -3, -2.6, 6.6, 6, 5, 2).c(48, 6, -2, -5, -5.7, 4, 4, 1);
        part("needle", "body", 0, -3, -5.75).c(58, 6, -0.5, -1.5, 0, 1, 2, 0);
        // cog around the winding stem
        part("hub", "body", 0, -0.1, 8.2).c(20, 56, -2, -2, 0, 4, 4, 1, -0.1).c(30, 56, -3, -1, 0, 6, 2, 1, -0.2).c(44, 56, -1, -3, 0, 2, 6, 1, -0.22); spin("hub", "key", "z", -0.5);
        part("key", "body", 0, -0.1, 7).c(0, 60, -0.5, -0.5, 0, 1, 1, 2).c(0, 48, -4.5, -2.5, 2, 9, 5, 1);
        part("fine_key", "body", 0, -0.1, 7).c(0, 60, -0.5, -0.5, 0, 1, 1, 2).c(0, 54, -4.5, -2.5, 2, 9, 5, 1);
        // crest cog, half sunk in a slot of the shell
        part("cap", "body", 0, -3.8, 0.5).c(20, 48, -1, -2, -2, 2, 4, 4).c(32, 48, -1, -3, -1, 2, 6, 2, -0.12).c(40, 48, -1, -1, -3, 2, 2, 6, -0.14); spin("cap", "key", "x", 0.5);
        // head: low, with two lamps on stalks
        part("head", "body", 0, 4, -4).c(38, 0, -3, -1, -3, 6, 3, 3).c(38, 6, -3.6, -4.7, -2.8, 3, 3, 2).c(38, 6, 0.6, -4.7, -2.8, 3, 3, 2).c(44, 31, -3.6, -4.9, -2.9, 3, 1, 3, 0.1).c(44, 31, 0.6, -4.9, -2.9, 3, 1, 3, 0.1).c(58, 8, -2.6, -1.85, -2.4, 1, 1, 1).c(58, 8, 1.6, -1.85, -2.4, 1, 1, 1);
        arm("right_arm", -1); arm("left_arm", 1);
    }
    void leg(String n, int s, double z, double ry, double ph) {
        part(n, null, s * 4.5, 18, z, ry).c(52, 18, s < 0 ? -2.5 : -0.5, -1.2, -1, 3, 2, 2, -0.3).c(52, 24, s * 2.5 - 1, -2, -1, 2, 2, 2, 0.15).c(32, 24, s * 2.5 - 1, -0.1, -1, 2, 3, 2, -0.15).c(40, 24, s * 2.9 - 0.5, 2.85, -0.5, 1, 3, 1, 0.12);
        swing(n, "x", 0.45, ph);
    }
    void arm(String n, int s) {
        part(n, "body", s * 6, -2.6, -4.5).c(32, 18, -1, -1, -1, 2, 4, 2, -0.06).c(40, 18, -1.5, -1.6, -1.5, 3, 2, 3)
            .c(32, 11, s < 0 ? -2 : -1, 2.6, -1.5, 3, 2, 3).c(46, 11, s < 0 ? -2 : 1, 4.6, -1.5, 1, 3, 3).c(56, 11, s < 0 ? -1.2 : 0.2, 6.5, -1, 1, 1, 2).c(56, 14, s < 0 ? 0 : -1, 4.6, -1, 1, 2, 2);
    }

    /** calm metal: one tone, lit top and left edge, shaded bottom and right edge */
    static void metal(ArtGen.Img g, int x, int y, int w, int h, int[] m, int mid) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { int t = mid; if (h > 1 && j == 0) t++; if (h > 2 && j == h - 1) t--; if (w > 2 && i == 0 && j < h - 1) t++; if (w > 2 && i == w - 1 && j > 0) t--; g.px(x + i, y + j, m[Math.max(0, Math.min(7, t))]); }
    }
    static void box(ArtGen.Img g, int u, int v, int w, int h, int d, ArtGen.Painter p) { ArtGen.box(g, u, v, w, h, d, p); }
    static boolean flat(String s) { return s.equals("top") || s.equals("bottom"); }

    void draw() {
        // lower wing case: painted, with a riveted brass rim
        box(skin, 0, 64, 14, 3, 11, (g, s, x, y, w, h) -> { if (s.equals("bottom")) { metal(g, x, y, w, h, A, 1); return; } if (s.equals("top")) return;
            for (int i = 0; i < w; i++) g.px(x + i, y + 2, B[i % 4 == (w == 14 ? 1 : 3) ? 7 : 4]); });
        box(paint, 0, 64, 14, 3, 11, (g, s, x, y, w, h) -> { if (s.equals("bottom")) return;
            if (s.equals("top")) { g.rect(x, y, w, h, P[3]); g.frame(x, y, w, h, P, 5, 5); return; }
            for (int i = 0; i < w; i++) { g.px(x + i, y, P[5]); g.px(x + i, y + 1, P[3]); } seams(g, s, x, y, w, 2); });
        // second tier, with the wing cases parting in the middle
        box(skin, 0, 78, 12, 2, 9, (g, s, x, y, w, h) -> { if (s.equals("bottom")) metal(g, x, y, w, h, A, 1); });
        box(paint, 0, 78, 12, 2, 9, (g, s, x, y, w, h) -> { if (s.equals("bottom")) return;
            if (s.equals("top")) { g.rect(x, y, w, h, P[4]); g.frame(x, y, w, h, P, 6, 5); for (int j = 0; j < h; j++) { g.px(x + w / 2 - 1, y + j, P[1]); g.px(x + w / 2, y + j, P[1]); } return; }
            for (int i = 0; i < w; i++) { g.px(x + i, y, P[5]); g.px(x + i, y + 1, P[3]); } seams(g, s, x, y, w, 2); });
        // crown plate with the brass-lined slot of the crest cog
        box(skin, 24, 105, 10, 1, 5, (g, s, x, y, w, h) -> { if (s.equals("bottom")) metal(g, x, y, w, h, A, 1); if (s.equals("top")) for (int j = 0; j < h; j++) { g.px(x + 3, y + j, B[6]); g.px(x + 6, y + j, B[4]); g.px(x + 4, y + j, I[0]); g.px(x + 5, y + j, I[0]); } });
        box(paint, 24, 105, 10, 1, 5, (g, s, x, y, w, h) -> { if (s.equals("bottom")) return;
            if (s.equals("top")) { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) if (i < 3 || i > 6) g.px(x + i, y + j, P[j == h - 1 || i == 0 ? 7 : j == 0 || i == w - 1 ? 5 : 6]); return; }
            for (int i = 0; i < w; i++) g.px(x + i, y, P[5]); });
        // chassis: planks in an andesite frame
        box(skin, 0, 89, 10, 4, 12, (g, s, x, y, w, h) -> { if (flat(s)) { metal(g, x, y, w, h, A, 2); return; }
            for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) g.px(x + i, y + j, W[i % 2 == 1 ? 3 : 5]); g.frame(x, y, w, h, A, 4, 1); g.px(x, y + h - 1, A[2]); });
        // neck plate that carries the gauge
        box(skin, 0, 105, 10, 5, 2, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, A, s.equals("bottom") ? 1 : 4); if (s.equals("front")) { for (int e : new int[]{0, 9}) { g.px(x + e, y, A[7]); g.px(x + e, y + 4, A[1]); } } });
        box(skin, 48, 6, 4, 4, 1, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, B, 4); if (s.equals("front")) g.art(x, y, Map.of('o', B[3], 'O', B[6], 'w', 0xf3ead2, 'g', 0x7fae5a, 'r', 0xc9483a, 'k', 0xd8c9a4), "OOOo", "Orgo", "Owko", "oooo"); });
        for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) skin.px(58 + i, 6 + j, I[j]);
        // gear housing and hub cog
        box(skin, 20, 41, 6, 5, 2, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, A, s.equals("bottom") ? 1 : 3); if (s.equals("back")) for (int[] c : new int[][]{{0, 0}, {5, 0}, {0, 4}, {5, 4}}) g.px(x + c[0], y + c[1], B[6]); });
        box(skin, 20, 56, 4, 4, 1, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, A, 2); if (h == 4 && w == 4) { g.frame(x + 1, y + 1, 2, 2, I, 2, 0); g.px(x + 1, y + 2, I[1]); } });
        box(skin, 30, 56, 6, 2, 1, (g, s, x, y, w, h) -> metal(g, x, y, w, h, A, 3)); box(skin, 44, 56, 2, 6, 1, (g, s, x, y, w, h) -> metal(g, x, y, w, h, A, 3));
        // crest cog
        box(skin, 20, 48, 2, 4, 4, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, B, w == 4 ? 4 : 3); if (w == 4 && h == 4) { g.rect(x + 1, y + 1, 2, 2, I[1]); g.px(x + 1, y + 1, I[5]); } });
        box(skin, 32, 48, 2, 6, 2, (g, s, x, y, w, h) -> metal(g, x, y, w, h, B, h == 2 ? 6 : 5)); box(skin, 40, 48, 2, 2, 6, (g, s, x, y, w, h) -> metal(g, x, y, w, h, B, 5));
        // head: brass face with a small grille
        box(skin, 38, 0, 6, 3, 3, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, A, s.equals("bottom") ? 1 : 4); if (flat(s)) return; for (int i = 0; i < w; i++) g.px(x + i, y + 2, B[i == 0 || i == w - 1 ? 3 : 4]);
            if (s.equals("front")) { int[] r = {B[4], B[6], I[0], I[0], B[6], B[4]}; for (int i = 0; i < 6; i++) g.px(x + i, y + 2, r[i]); g.px(x, y + 1, B[5]); g.px(x + 5, y + 1, B[5]); } });
        int[][] eye = {{0xffc14f, 0xffd27a, 0xf29a34}, {0xffe9a8, 0xfff6d5, 0xffb347}, {0xf29a34, 0xffb347, 0xc96f22}};
        box(skin, 38, 6, 3, 3, 2, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, A, s.equals("bottom") ? 1 : 4); if (s.equals("front")) for (int j = 0; j < 3; j++) for (int i = 0; i < 3; i++) { g.px(x + i, y + j, eye[j][i]); glow.px(x + i, y + j, eye[j][i]); } });
        box(paint, 44, 31, 3, 1, 3, (g, s, x, y, w, h) -> metal(g, x, y, w, h, P, s.equals("bottom") ? 1 : s.equals("top") ? 5 : 4));
        box(skin, 58, 8, 1, 1, 1, (g, s, x, y, w, h) -> g.rect(x, y, w, h, I[4]));
        // arms and pincers
        box(skin, 32, 18, 2, 4, 2, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, A, 3); if (h == 4) g.rect(x, y + 3, w, 1, A[1]); });
        box(paint, 40, 18, 3, 2, 3, (g, s, x, y, w, h) -> metal(g, x, y, w, h, P, s.equals("bottom") ? 1 : s.equals("top") ? 5 : 4));
        box(skin, 32, 11, 3, 2, 3, (g, s, x, y, w, h) -> { if (flat(s)) { metal(g, x, y, w, h, B, s.equals("bottom") ? 2 : 4); return; } g.rect(x, y, w, 1, B[5]); g.rect(x, y + 1, w, 1, B[2]); g.px(x, y, B[6]); });
        box(skin, 46, 11, 1, 3, 3, (g, s, x, y, w, h) -> { if (flat(s)) { g.rect(x, y, w, h, B[2]); return; } g.rect(x, y, w, h, B[5]); g.rect(x, y + 2, w, 1, B[4]); if (w == 3) g.px(x + 1, y, B[7]); });
        box(skin, 56, 14, 1, 2, 2, (g, s, x, y, w, h) -> { g.rect(x, y, w, h, B[flat(s) ? 2 : 5]); if (!flat(s)) g.rect(x, y + 1, w, 1, B[4]); });
        box(skin, 56, 11, 1, 1, 2, (g, s, x, y, w, h) -> g.rect(x, y, w, h, B[s.equals("bottom") ? 2 : 4]));
        // legs
        box(skin, 52, 18, 3, 2, 2, (g, s, x, y, w, h) -> metal(g, x, y, w, h, I, 4)); box(skin, 52, 24, 2, 2, 2, (g, s, x, y, w, h) -> metal(g, x, y, w, h, B, s.equals("bottom") ? 2 : 4));
        box(skin, 32, 24, 2, 3, 2, (g, s, x, y, w, h) -> metal(g, x, y, w, h, A, 3)); box(skin, 40, 24, 1, 3, 1, (g, s, x, y, w, h) -> { for (int j = 0; j < h; j++) g.rect(x, y + j, w, 1, I[h == 1 ? 2 : 5 - j]); });
        // keys
        box(skin, 0, 60, 1, 1, 2, (g, s, x, y, w, h) -> g.rect(x, y, w, h, I[5]));
        key(48, B); key(54, C);
    }
    /** plate joints: a dark gap with a lit edge behind it; the wing cases also part in the middle */
    static void seams(ArtGen.Img g, String s, int x, int y, int w, int n) {
        for (int j = 0; j < n; j++) { if (s.equals("front") || s.equals("back")) { g.px(x + w / 2 - 1, y + j, P[1]); g.px(x + w / 2, y + j, P[1]); } else g.px(x + w / 2, y + j, P[1]); }
    }
    void key(int v, int[] m) {
        String[] bow = {".aa...aa.", "a..a.a..a", "a..aca..a", "b..b.b..b", ".bb...bb."};
        for (int f = 0; f < 2; f++) for (int j = 0; j < 5; j++) for (int i = 0; i < 9; i++) { char c = bow[j].charAt(i); if (c != '.') skin.px(1 + 10 * f + i, v + 1 + j, c == 'c' ? I[5] : m[(c == 'a' ? 6 : 4) - f]); }
        for (int f = 0; f < 2; f++) for (int i : new int[]{1, 2, 6, 7}) skin.px(1 + 9 * f + i, v, m[5 - 2 * f]);
        for (int j = 1; j < 4; j++) { skin.px(0, v + 1 + j, m[4]); skin.px(10, v + 1 + j, m[4]); }
    }
    public static void main(String[] a) throws IOException { new Scuttler().run("scuttler"); }
}
