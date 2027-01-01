import java.io.IOException;
import java.util.Map;

/** KETTLE: a squat copper and brass boiler with one big porthole, a stove pipe on the lid and stubby boots. */
public class Kettle extends LookKit {
    static final int[] B = ArtGen.BRASS, A = ArtGen.ANDESITE, C = ArtGen.COPPER, I = ArtGen.IRON, P = ArtGen.PAINT, W = ArtGen.WOOD;

    void cut() { solidPlate("body", 46, 55, new int[]{0, 1, 5, 3, 46, 55}, new int[]{1, 0, 3, 1, 46, 59}, new int[]{1, 4, 3, 1, 0, 46}); solidPlate("head", 32, 55, new int[]{0, 1, 6, 4, 32, 55}, new int[]{1, 0, 4, 1, 32, 60}, new int[]{1, 5, 4, 1, 22, 60}); } // gauge and porthole
    void shape() {
        part("right_leg", null, -2.5, 19, 0).c(0, 28, -1, 1.5, -1, 2, 2, 2).c(28, 22, -1.5, 3, -3, 3, 2, 5);
        part("left_leg", null, 2.5, 19, 0).c(0, 28, -1, 1.5, -1, 2, 2, 2).c(28, 22, -1.5, 3, -3, 3, 2, 5);
        // belly: a deep narrow box and a wide shallow one make a round pot; two bands; the gauge is a disc with a smaller dial on it
        part("body", null, 0, 20, 0).c(0, 0, -4, -7, -4, 8, 8, 8).c(32, 0, -5, -6, -3, 10, 6, 6)
            .c(0, 28, -4, -2, -4, 8, 1, 8, 0.3).c(32, 34, -5, -2, -3, 10, 1, 6, 0.15)
            .c(46, 55, -2.5, -6.5, -4.9, 5, 5, 1).c(24, 0, -2, -6, -5.17, 4, 4, 1, -0.2);
        part("needle", "body", 0, -4, -5.02).c(34, 0, -0.5, -1.5, 0, 1, 2, 0);
        // lid
        part("head", "body", 0, -7, 0).c(0, 16, -3, -5, -4, 6, 4, 8, -.04).c(32, 12, -4, -4, -3, 8, 4, 6)
            .c(0, 37, -4, -1, -4, 8, 1, 8, 0.3).c(32, 41, -5, -1, -3, 10, 1, 6, 0.15)
            .c(32, 48, -3, -6, -3, 6, 1, 6).c(32, 55, -3, -5.9, -4.9, 6, 6, 1).c(50, 48, -2, -6.03, -5.5, 4, 1, 3, .05);
        part("cap", "head", 0, -6, 0).c(32, 29, -1.5, -2, -1, 3, 2, 3).c(24, 50, -1.5, -3, -1, 3, 1, 3, 0.2);
        for (int s = -1; s <= 1; s += 2) part(s < 0 ? "right_arm" : "left_arm", "body", s * 6, -5.5, 0).c(0, 57, -1, -1.5, -1.5, 2, 4, 3)
            .c(10, 57, -1, 2.5, -2, 2, 2, 4).c(0, 28, -1, 4.5, 0, 2, 2, 2).c(0, 32, -1, 4.5, -2, 2, 2, 1);
        part("key", "body", 0, -6, 3).c(24, 37, -0.5, -0.5, 0, 1, 1, 2).c(44, 22, -4.5, -2.5, 2, 9, 5, 1);
        part("fine_key", "body", 0, -6, 3).c(24, 37, -0.5, -0.5, 0, 1, 1, 2).c(44, 28, -4.5, -2.5, 2, 9, 5, 1);
    }

    /** calm metal: one tone per row (light above, dark below), lit left edge, shaded right edge, no speckle */
    static void sheet(ArtGen.Img g, int x, int y, int w, int h, int[] m, int top, int bottom) {
        for (int j = 0; j < h; j++) { int t = h == 1 ? top : Math.round(top + (bottom - top) * j / (float) (h - 1)); for (int i = 0; i < w; i++) g.px(x + i, y + j, m[clamp(t + (w > 3 && i == 0 ? 1 : w > 3 && i == w - 1 ? -1 : 0))]); } }
    static int clamp(int t) { return Math.max(0, Math.min(7, t)); }
    static boolean flat(String s) { return s.equals("top") || s.equals("bottom"); }
    static void fill(ArtGen.Img g, int x, int y, int w, int h, int c) { g.rect(x, y, w, h, c); }
    /** cuts the corners of a flat box so that it reads as a disc: big faces lose four corners, edge strips lose both ends */
    static void disc(ArtGen.Img g, int x, int y, int w, int h) { g.clear(x, y); g.clear(x + w - 1, y + h - 1); if (w > 1 && h > 1) { g.clear(x + w - 1, y); g.clear(x, y + h - 1); } }

    void draw() {
        // belly: riveted copper above the band, enamel (dye) below it
        ArtGen.box(skin, 0, 0, 8, 8, 8, (g, s, x, y, w, h) -> { if (flat(s)) { fill(g, x, y, w, h, C[2]); return; }
            sheet(g, x, y, w, 6, C, 4, 2); fill(g, x, y, w, 1, C[1]);
            if (s.equals("back")) { fill(g, x + 2, y + 1, 4, 3, B[3]); fill(g, x + 2, y + 1, 4, 1, B[5]); g.px(x + 2, y + 1, B[7]); g.px(x + 5, y + 3, B[2]); }
            for (int i : new int[]{0, w - 1}) for (int j : new int[]{1, 3}) g.px(x + i, y + j, B[j == 1 ? 5 : 4]); });
        ArtGen.box(paint, 0, 0, 8, 8, 8, (g, s, x, y, w, h) -> { if (s.equals("bottom")) fill(g, x, y, w, h, P[1]); else if (!s.equals("top")) sheet(g, x, y + 6, w, 2, P, 5, 3); });
        ArtGen.box(skin, 32, 0, 10, 6, 6, (g, s, x, y, w, h) -> { if (flat(s)) { fill(g, x, y, w, h, C[4]); return; } sheet(g, x, y, w, 5, C, 4, 2);
            if (w == 10) for (int j = 0; j < 5; j++) { g.px(x, y + j, C[j < 2 ? 3 : 2]); g.px(x + 9, y + j, C[2]); } });
        ArtGen.box(paint, 32, 0, 10, 6, 6, (g, s, x, y, w, h) -> { if (s.equals("bottom")) fill(g, x, y, w, h, P[2]); else if (!s.equals("top")) sheet(g, x, y + 5, w, 1, P, 4, 4); });
        ArtGen.Painter band = (g, s, x, y, w, h) -> { if (flat(s)) { fill(g, x, y, w, h, A[s.equals("top") ? 6 : 1]); return; } for (int i = 0; i < w; i++) g.px(x + i, y, A[i % 3 == 1 ? 7 : 4]); };
        ArtGen.box(skin, 0, 28, 8, 1, 8, band); ArtGen.box(skin, 32, 34, 10, 1, 6, band);
        // gauge
        ArtGen.box(skin, 46, 55, 5, 5, 1, (g, s, x, y, w, h) -> { sheet(g, x, y, w, h, B, 4, 2); if (w == 5 && h == 5) g.frame(x, y, w, h, B, 4, 2); else fill(g, x, y, w, h, B[3]); disc(g, x, y, w, h); });
        ArtGen.box(skin, 24, 0, 4, 4, 1, (g, s, x, y, w, h) -> { fill(g, x, y, w, h, B[2]); if (s.equals("front")) g.art(x, y, Map.of('o', B[3], 'w', 0xf3ead2, 'g', 0x7fae5a, 'r', 0xc9483a, 'k', 0xd8c9a4), "orgo", "rwwg", "wwww", "owwo"); });
        for (int i = 0; i < 2; i++) { skin.px(34 + i, 0, I[0]); skin.px(34 + i, 1, I[1]); }
        // lid: brass dome on a riveted rim, painted plate on top
        ArtGen.Painter dome = (g, s, x, y, w, h) -> { if (flat(s)) { fill(g, x, y, w, h, B[6]); return; } sheet(g, x, y, w, h, B, 6, 4); if (w == 6 && s.length() > 0 && !s.equals("front") && !s.equals("back")) for (int i = 1; i < 5; i++) { g.px(x + i, y + 1, I[1]); g.px(x + i, y + 2, B[7]); } };
        ArtGen.box(skin, 0, 16, 6, 4, 8, dome); ArtGen.box(skin, 32, 12, 8, 4, 6, dome);
        ArtGen.Painter rim = (g, s, x, y, w, h) -> { if (flat(s)) { fill(g, x, y, w, h, B[s.equals("top") ? 5 : 1]); return; } for (int i = 0; i < w; i++) g.px(x + i, y, B[i % 3 == 1 ? 6 : 3]); };
        ArtGen.box(skin, 0, 37, 8, 1, 8, rim); ArtGen.box(skin, 32, 41, 10, 1, 6, rim);
        ArtGen.box(paint, 32, 48, 6, 1, 6, (g, s, x, y, w, h) -> { fill(g, x, y, w, h, P[4]); if (h == 6) g.frame(x, y, w, h, P, 6, 3); });
        ArtGen.box(paint, 50, 48, 4, 1, 3, (g, s, x, y, w, h) -> fill(g, x, y, w, h, P[s.equals("bottom") ? 2 : s.equals("top") ? 6 : 5]));
        // porthole: dark andesite ring, warm glass; the glow sheet lights the glass
        ArtGen.box(skin, 32, 55, 6, 6, 1, (g, s, x, y, w, h) -> { sheet(g, x, y, w, h, A, 4, 1); if (w == 6 && h == 6) { g.frame(x, y, w, h, A, 5, 2); g.px(x + 1, y, A[7]); g.px(x, y + 1, A[7]); g.px(x + 4, y + 5, A[0]); } disc(g, x, y, w, h); });
        int[][] eye = {{0x6b4426, 0xf5a53c, 0xf5a53c, 0x6b4426}, {0xf5a53c, 0xfff6d5, 0xffe08a, 0xf5a53c}, {0xf5a53c, 0xffe08a, 0xffd060, 0xe89030}, {0x55351f, 0xe08a2c, 0xe08a2c, 0x55351f}};
        for (int j = 0; j < 4; j++) for (int i = 0; i < 4; i++) { skin.px(34 + i, 57 + j, eye[j][i]); glow.px(34 + i, 57 + j, eye[j][i]); }
        // stove pipe with a brass collar
        ArtGen.box(skin, 32, 29, 3, 2, 3, (g, s, x, y, w, h) -> { sheet(g, x, y, w, h, I, 5, 4); if (h == 2) { g.px(x, y, I[6]); g.px(x + 2, y + 1, I[3]); } });
        ArtGen.box(skin, 24, 50, 3, 1, 3, (g, s, x, y, w, h) -> { fill(g, x, y, w, h, B[s.equals("bottom") ? 2 : 5]); if (s.equals("top")) { g.frame(x, y, 3, 3, B, 6, 4); g.px(x + 1, y + 1, I[0]); } });
        // arms: painted shoulder, andesite sleeve, brass palm, iron finger and thumb
        ArtGen.box(skin, 0, 57, 2, 4, 3, (g, s, x, y, w, h) -> { sheet(g, x, y, w, h, A, 5, 3); if (h == 4) fill(g, x, y + 2, w, 1, A[1]); });
        ArtGen.box(paint, 0, 57, 2, 4, 3, (g, s, x, y, w, h) -> { if (s.equals("top")) fill(g, x, y, w, h, P[5]); else if (h == 4) sheet(g, x, y, w, 2, P, 5, 3); });
        ArtGen.box(skin, 10, 57, 2, 2, 4, (g, s, x, y, w, h) -> sheet(g, x, y, w, h, B, s.equals("bottom") ? 2 : 5, s.equals("bottom") ? 2 : 4));
        ArtGen.box(skin, 0, 28, 2, 2, 2, (g, s, x, y, w, h) -> sheet(g, x, y, w, h, I, 6, 4)); ArtGen.box(skin, 0, 32, 2, 2, 1, (g, s, x, y, w, h) -> sheet(g, x, y, w, h, I, 6, 4));
        // boots
        ArtGen.box(skin, 28, 22, 3, 2, 5, (g, s, x, y, w, h) -> { if (flat(s)) { fill(g, x, y, w, h, A[s.equals("top") ? 5 : 1]); return; } fill(g, x, y, w, 1, A[5]); fill(g, x, y + 1, w, 1, A[1]); if (s.equals("front")) g.px(x + 1, y, B[6]); });
        // keys: iron shaft, two round loops, front and back a tone apart
        ArtGen.box(skin, 24, 37, 1, 1, 2, (g, s, x, y, w, h) -> sheet(g, x, y, w, h, I, 6, 5));
        String[] bow = {".aa...aa.", "a..a.a..a", "a..aca..a", "b..b.b..b", ".bb...bb."};
        for (int k = 0; k < 2; k++) { int[] m = k == 0 ? B : C; int v = 23 + 6 * k;
            for (int f = 0; f < 2; f++) for (int j = 0; j < 5; j++) for (int i = 0; i < 9; i++) { char c = bow[j].charAt(i); if (c != '.') skin.px(45 + 10 * f + i, v + j, c == 'c' ? (k == 0 ? I[5] : C[7]) : m[(c == 'a' ? 6 : 4) - (f == 0 ? 1 : 0)]); }
            for (int f = 0; f < 2; f++) for (int i : new int[]{1, 2, 6, 7}) skin.px(45 + 9 * f + i, v - 1, m[f == 0 ? 6 : 3]);
            for (int j = 1; j < 4; j++) { skin.px(44, v + j, m[4]); skin.px(54, v + j, m[4]); } }
    }
    public static void main(String[] a) throws IOException { new Kettle().run("kettle"); }
}
