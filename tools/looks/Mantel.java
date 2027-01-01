import java.io.IOException;
import java.util.*;

/** Mantel: a walking mantel clock. The dial is the face and the tension gauge, a pendulum swings behind the window, the roof carries the paint. */
public class Mantel extends LookKit {
    static final int[] BRASS = ArtGen.BRASS, AND = ArtGen.ANDESITE, COPPER = ArtGen.COPPER, WOOD = ArtGen.WOOD, IRON = ArtGen.IRON, PAINT = ArtGen.PAINT;
    /** enamel of the dial and cotton of the gloves */
    static final int[] PALE = {0x7d7160, 0xa3967c, 0xc4b797, 0xddd1b2, 0xeee5ca, 0xf8f2de, 0xfffcf0, 0xffffff};
    static final int GLOW0 = 0xffe9a0, GLOW1 = 0xffc04a, GLOW2 = 0xf58a16;

    void shape() {
        for (int s = -1; s <= 1; s += 2) part(s < 0 ? "right_leg" : "left_leg", null, 2 * s, 19, 0).c(16, 40, -1, 0, -1, 2, 3, 2, -0.02).c(16, 40, -1, 1, -1, 2, 3, 2).c(0, 47, -1.5, 4, -2.5, 3, 1, 4);
        part("body", null, 0, 19, 0).c(32, 0, -4, -7, -3, 8, 7, 6).c(0, 33, -4, -1, -3, 8, 1, 6, 0.4).c(48, 35, -3.5, -7, -4.02, 7, 6, 1).c(0, 52, -2.5, -7.6, -4.7, 5, 2, 1);
        part("pendulum", "body", 0, -6.3, -3.5).c(48, 42, -1.5, 0, 0, 3, 5, 0); sway("pendulum", "z", 0.22, 0.12);
        part("head", "body", 0, -7, 0).c(0, 0, -5, -8, -3, 10, 8, 6).c(40, 15, -4, -8.03, -4.02, 8, 8, 1);
        part("needle", "head", 0, -3.1, -4.12).c(56, 42, -0.5, -2.5, 0, 1, 3, 0);
        part("cap", "head", 0, -8, 0).c(0, 14, -6, -1, -4.5, 12, 1, 8).c(0, 23, -4, -2, -4.5, 8, 1, 8).c(18, 54, -2, -3, -4.5, 4, 1, 8).c(16, 45, -1, -4, -1.5, 2, 1, 2);
        for (int s = -1; s <= 1; s += 2) part(s < 0 ? "right_arm" : "left_arm", "body", 5.05 * s, -6, 0).c(0, 40, -1, -1, -1, 2, 5, 2).c(8, 40, -1, 4, -1, 2, 2, 2, 0.25);
        part("key", "body", 0, -5, 3).c(8, 44, -0.5, -0.5, 0, 1, 1, 2).c(28, 35, -4.5, -2.5, 2, 9, 5, 1);
        part("fine_key", "body", 0, -5, 3).c(8, 44, -0.5, -0.5, 0, 1, 1, 2).c(28, 41, -4.5, -2.5, 2, 9, 5, 1);
    }

    /** upright dark boards: a calm tone per board, a seam every third pixel, sparse grain */
    void boards(ArtGen.Img g, int x, int y, int w, int h, int mid) {
        for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) { int k = i % 3; int t = k == 2 ? mid - 2 : k == 0 ? mid + 1 : mid; if (k == 1 && (j + i) % 5 == 1) t--; g.px(x + i, y + j, WOOD[Math.max(0, t)]); } }
    /** brass corner fittings on a wooden face */
    void corners(ArtGen.Img g, int x, int y, int w, int h) {
        for (int c = 0; c < 4; c++) { int sx = c % 2 == 0 ? 1 : -1, sy = c < 2 ? 1 : -1, cx = sx > 0 ? x : x + w - 1, cy = sy > 0 ? y : y + h - 1; g.px(cx, cy, BRASS[sy > 0 ? 6 : 4]); g.px(cx + sx, cy, BRASS[sy > 0 ? 5 : 3]); g.px(cx, cy + sy, BRASS[sy > 0 ? 4 : 3]); } }
    void metal(ArtGen.Img g, int x, int y, int w, int h, int[] m, int mid) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { int t = mid; if (j == 0) t++; if (h > 1 && j == h - 1) t--; if (w > 2 && i == 0) t++; if (w > 2 && i == w - 1) t--; g.px(x + i, y + j, m[Math.max(0, Math.min(7, t))]); } }

    void draw() {
        Map<Character, Integer> p = new HashMap<>(); for (int i = 0; i < 8; i++) { p.put((char) ('0' + i), BRASS[i]); p.put((char) ('a' + i), PALE[i]); p.put((char) ('A' + i), IRON[i]); p.put((char) ('s' + i), WOOD[i]); }
        p.put('X', GLOW1); p.put('M', 0x2c4a6e); p.put('N', 0x3d6590); p.put('W', GLOW0); p.put('Y', GLOW2);
        // head: the hood of the case, a brass surround in front
        ArtGen.box(skin, 0, 0, 10, 8, 6, (g, s, x, y, w, h) -> {
            if (h == 6) { boards(g, x, y, w, h, s.equals("top") ? 4 : 1); return; }
            boards(g, x, y, w, h, 3);
            if (s.equals("front")) { g.rect(x, y, w, h, BRASS[4]); for (int j = 0; j < h; j++) { g.px(x, y + j, BRASS[j == 0 ? 7 : j < 3 ? 6 : j == h - 1 ? 3 : 5]); g.px(x + w - 1, y + j, BRASS[j == 0 ? 6 : j == h - 1 ? 2 : 4]); } }
            else corners(g, x, y, w, h);
            if (s.equals("back")) { g.rect(x + 3, y + 1, 4, 5, WOOD[4]); g.frame(x + 3, y + 1, 4, 5, WOOD, 6, 1); g.px(x + 6, y + 3, BRASS[6]); g.px(x + 3, y + 2, BRASS[4]); g.px(x + 3, y + 4, BRASS[4]); } });
        // dial: round enamel on brass spandrels, two winding holes for eyes, a trim moustache
        ArtGen.box(skin, 40, 15, 8, 8, 1, (g, s, x, y, w, h) -> {
            if (s.equals("back")) { g.rect(x, y, w, h, BRASS[3]); for (int i : new int[]{0, 7}) { g.px(x + i, y, BRASS[5]); g.px(x + i, y + 7, BRASS[4]); } return; }
            if (!s.equals("front")) { metal(g, x, y, w, h, BRASS, s.equals("bottom") ? 2 : 5); return; }
            g.art(x, y, p, "..fuuf..", ".gfffff.", "fuuffuue", "fXWffXWe", "bYXffYXb", "feyxxyed", ".feeeed.", "..euue.."); });
        int ex = 41, ey = 16; for (int e : new int[]{1, 5}) { glow.px(ex + e, ey + 3, GLOW1); glow.px(ex + e + 1, ey + 3, GLOW0); glow.px(ex + e, ey + 4, GLOW2); glow.px(ex + e + 1, ey + 4, GLOW1); }
        for (int f = 0; f < 2; f++) skin.art(56 + f, 42, p, "M", "N", "5");
        // body: planked case, dark behind the window
        ArtGen.box(skin, 32, 0, 8, 7, 6, (g, s, x, y, w, h) -> { if (h == 6) { boards(g, x, y, w, h, 2); return; } boards(g, x, y, w, h, 3); corners(g, x, y, w, h);
            if (s.equals("back")) { g.rect(x + 2, y + 1, 4, 3, BRASS[3]); g.frame(x + 2, y + 1, 4, 3, BRASS, 5, 2); g.rect(x + 3, y + 2, 2, 1, IRON[0]); } });
        ArtGen.box(skin, 48, 35, 7, 6, 1, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, BRASS, s.equals("bottom") ? 2 : 4);
            if (s.equals("back")) for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) g.px(x + i, y + j, WOOD[j < 2 ? 0 : i % 3 == 0 ? 0 : 1]);
            if (s.equals("front")) { g.art(x, y, p, "6666665", "5.....4", "5.....4", "5.....4", "5.....4", "4333332"); for (int j = 1; j < 5; j++) for (int i = 1; i < 6; i++) g.clear(x + i, y + j); } });
        skin.art(48, 42, p, ".4..4.", ".5..5.", "566665", "455554", ".3..3.");
        // andesite base with brass corners; painted: bow tie, roof, shoulders
        ArtGen.box(skin, 0, 33, 8, 1, 6, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, AND, s.equals("bottom") ? 1 : 4); if (h == 1) { g.px(x, y, BRASS[6]); g.px(x + w - 1, y, BRASS[4]); } });
        ArtGen.box(paint, 0, 52, 5, 2, 1, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, PAINT, 4); if (s.equals("front")) { g.px(x + 1, y, PAINT[4]); g.px(x + 1, y + 1, PAINT[2]); g.px(x + 2, y, PAINT[7]); g.px(x + 2, y + 1, PAINT[5]); g.px(x + 3, y, PAINT[2]); g.px(x + 3, y + 1, PAINT[2]); } });
        int[][] roof = {{0, 14, 12}, {0, 23, 8}, {18, 54, 4}};
        for (int[] t : roof) ArtGen.box(paint, t[0], t[1], t[2], 1, 8, (g, s, x, y, w, h) -> { if (h == 1) { metal(g, x, y, w, h, PAINT, t[2] == 8 ? 3 : 4); if (t[2] == 8 && s.equals("front")) { g.clear(x + 3, y); g.clear(x + 4, y); skin.px(x + 3, y, BRASS[6]); skin.px(x + 4, y, BRASS[5]); } return; } if (s.equals("bottom")) { g.rect(x, y, w, h, PAINT[1]); return; }
            for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) g.px(x + i, y + j, PAINT[j == 1 || j == 6 ? 7 : j == 2 || j == 7 ? 3 : 5]); });
        ArtGen.box(skin, 16, 45, 2, 1, 2, (g, s, x, y, w, h) -> metal(g, x, y, w, h, BRASS, 5));
        // arms: painted shoulder, andesite rod, brass cuff, white glove
        ArtGen.box(skin, 0, 40, 2, 5, 2, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, AND, 4); if (h == 5) { g.px(x, y + 4, BRASS[5]); g.px(x + 1, y + 4, BRASS[4]); g.px(x + 1, y + 2, AND[2]); g.px(x + 1, y + 3, AND[2]); } });
        ArtGen.box(paint, 0, 40, 2, 5, 2, (g, s, x, y, w, h) -> { if (s.equals("bottom")) return; g.rect(x, y, w, 2, PAINT[4]); g.px(x, y, PAINT[6]); if (h == 5) { g.px(x, y + 1, PAINT[3]); g.px(x + 1, y + 1, PAINT[2]); } });
        ArtGen.box(skin, 8, 40, 2, 2, 2, (g, s, x, y, w, h) -> metal(g, x, y, w, h, PALE, s.equals("bottom") ? 2 : 4));
        // legs and shoes
        ArtGen.box(skin, 16, 40, 2, 3, 2, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, AND, 2); if (h == 3) g.px(x, y + 1, AND[4]); });
        ArtGen.box(skin, 0, 47, 3, 1, 4, (g, s, x, y, w, h) -> { metal(g, x, y, w, h, BRASS, s.equals("bottom") ? 1 : 4); if (s.equals("top")) g.px(x + 1, y + 1, BRASS[7]); });
        // keys
        ArtGen.box(skin, 8, 44, 1, 1, 2, (g, s, x, y, w, h) -> g.rect(x, y, w, h, IRON[5]));
        String[] bow = {".55...55.", "5..4.5..4", "5..454..4", "4..3.4..3", ".33...33."};
        for (int k = 0; k < 2; k++) { int[] m = k == 0 ? BRASS : COPPER; int u = 28, v = 35 + 6 * k;
            for (int f = 0; f < 2; f++) for (int j = 0; j < 5; j++) for (int i = 0; i < 9; i++) { char c = bow[j].charAt(i); if (c != '.') skin.px(u + 1 + 10 * f + i, v + 1 + j, m[c - '0' + 1 - f]); }
            for (int i : new int[]{1, 2, 6, 7}) { skin.px(u + 1 + i, v, m[6]); skin.px(u + 10 + i, v, m[2]); } for (int j = 1; j < 4; j++) { skin.px(u, v + 1 + j, m[4]); skin.px(u + 10, v + 1 + j, m[3]); } }
    }
    public static void main(String[] a) throws IOException { new Mantel().run("mantel"); }
}
