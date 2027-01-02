import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Single source of truth for the Cogling's shape and every texture in the mod.
 * Run: java tools/ArtGen.java   (from the project folder)
 * Writes the block, item and screen textures. All pictures are drawn by this code. The Cogling itself (shape and sheets of every look)
 * is written by tools/looks/LookExport.java, which build.sh runs; this file holds the original look.
 */
public class ArtGen {
    // ---------------------------------------------------------------- shape
    record Cube(int u, int v, float x, float y, float z, int w, int h, int d, float grow) {}
    static class Part { String name, parent; float px, py, pz, rx, ry, rz; List<Cube> cubes = new ArrayList<>();
        Part c(int u, int v, double x, double y, double z, int w, int h, int d) { return c(u, v, x, y, z, w, h, d, 0); }
        Part c(int u, int v, double x, double y, double z, int w, int h, int d, double g) { cubes.add(new Cube(u, v, (float) x, (float) y, (float) z, w, h, d, (float) g)); return this; } }
    static final LinkedHashMap<String, Part> PARTS = new LinkedHashMap<>();
    static Part part(String n, String parent, double x, double y, double z, double ryDeg) { Part p = new Part(); p.name = n; p.parent = parent; p.px = (float) x; p.py = (float) y; p.pz = (float) z; p.ry = (float) ryDeg; PARTS.put(n, p); return p; }

    static void shape() {
        part("right_leg", null, -2, 19, 0, 0).c(52, 13, -1, 0, -1, 2, 3, 2).c(28, 20, -1.5, 3, -2.5, 3, 2, 4);
        part("left_leg", null, 2, 19, 0, 0).c(52, 13, -1, 0, -1, 2, 3, 2).c(28, 20, -1.5, 3, -2.5, 3, 2, 4);
        part("body", null, 0, 19, 0, 0).c(0, 13, -4, -7, -3, 8, 7, 6).c(0, 49, -4, -2, -3, 8, 1, 6, 0.35).c(30, 4, -2, -6.5, -3.6, 4, 4, 1);
        part("needle", "body", 0, -4.5, -3.65, 0).c(40, 4, -0.5, -1.5, 0, 1, 2, 0);
        part("collar", "body", 0, -7.5, 0, 0).c(0, 26, -4, -0.5, -4, 8, 1, 8, 0.05); // a hair larger than the teeth, or the two flicker
        for (int i = 0; i < 4; i++) part("tooth" + i, "collar", 0, i % 2 == 0 ? 0 : 0.02, 0, i * 45).c(0, 35, -5.5, -0.5, -1, 11, 1, 2);
        part("head", "body", 0, -8, 0, 0).c(0, 0, -4, -6, -3.5, 8, 6, 7).c(30, 0, -3.5, -4.5, -4.25, 3, 3, 1).c(38, 0, 0.5, -4.5, -4.25, 3, 3, 1)
            .c(46, 0, -5, -4, -1, 1, 2, 2).c(46, 0, 4, -4, -1, 1, 2, 2);
        part("cap", "head", 0, -6, 0, 0).c(0, 56, -3, -1, -2.5, 6, 1, 5).c(52, 0, -1, -2, -1, 2, 1, 2);
        part("right_arm", "body", -5, -5.5, 0, 0).c(28, 13, -1, -1, -1, 2, 5, 2).c(36, 13, -1.5, 4, -1.5, 3, 2, 3).c(48, 13, -1.5, 6, -0.5, 1, 2, 1).c(48, 13, 0.5, 6, -0.5, 1, 2, 1);
        part("left_arm", "body", 5, -5.5, 0, 0).c(28, 13, -1, -1, -1, 2, 5, 2).c(36, 13, -1.5, 4, -1.5, 3, 2, 3).c(48, 13, -1.5, 6, -0.5, 1, 2, 1).c(48, 13, 0.5, 6, -0.5, 1, 2, 1);
        part("key", "body", 0, -5, 3, 0).c(42, 20, -0.5, -0.5, 0, 1, 1, 2).c(42, 23, -4.5, -2.5, 2, 9, 5, 1);
        part("fine_key", "body", 0, -5, 3, 0).c(42, 20, -0.5, -0.5, 0, 1, 1, 2).c(42, 29, -4.5, -2.5, 2, 9, 5, 1);
    }

    // ---------------------------------------------------------------- paint
    static final int[] BRASS = {0x602f24, 0x76462d, 0x995a3d, 0xb57849, 0xd3a155, 0xfbcc68, 0xffeb94, 0xfff9c7};
    static final int[] ANDESITE = {0x3c3f3e, 0x505351, 0x60635f, 0x707570, 0x828784, 0x8f9691, 0x9aa49d, 0xb4bdb4};
    static final int[] COPPER = {0x4f2418, 0x6d3421, 0x904931, 0xa75a40, 0xc15a36, 0xe07850, 0xf49a7c, 0xfbc3b6};
    static final int[] WOOD = {0x2a1a0d, 0x3a2411, 0x46301a, 0x553a1f, 0x614b2e, 0x70522e, 0x82613a, 0x957145};
    static final int[] IRON = {0x1f2024, 0x2c2e33, 0x3a3c42, 0x484a4f, 0x5a5d62, 0x6e7177, 0x868a90, 0xa9adb3};
    static final int[] PAINT = {0x4a4a4a, 0x6a6a6a, 0x8a8a8a, 0xa6a6a6, 0xc0c0c0, 0xdcdcdc, 0xf2f2f2, 0xffffff}; // tinted by the dye colour in game

    static class Img { final BufferedImage b; final Random r; Img(int w, int h, long seed) { b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); r = new Random(seed); }
        void px(int x, int y, int rgb) { if (x >= 0 && y >= 0 && x < b.getWidth() && y < b.getHeight()) b.setRGB(x, y, 0xff000000 | rgb); }
        void clear(int x, int y) { b.setRGB(x, y, 0); }
        void rect(int x, int y, int w, int h, int rgb) { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) px(x + i, y + j, rgb); }
        /** metal plate: lit top and left edge, shaded bottom and right edge, faint streaks inside. mid = ramp index of the middle tone */
        void plate(int x, int y, int w, int h, int[] m, int mid) {
            for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
                int t = mid; if (h > 3) t += j < h / 3 ? 1 : j >= h - h / 3 ? -1 : 0;
                if (w > 2 && h > 2) { if (j == 0 || i == 0) t++; if (j == h - 1 || i == w - 1) t--; }
                if (r.nextInt(6) == 0) t += r.nextBoolean() ? 1 : -1;
                px(x + i, y + j, m[Math.max(0, Math.min(7, t))]);
            } }
        void planks(int x, int y, int w, int h, int mid) {
            for (int i = 0; i < w; i++) { boolean seam = i % 3 == 2; int run = 0, t = mid;
                for (int j = 0; j < h; j++) { if (run-- <= 0) { t = mid + r.nextInt(3) - 1; run = 1 + r.nextInt(3); } px(x + i, y + j, WOOD[Math.max(0, Math.min(7, seam ? mid - 2 : t))]); } } }
        void frame(int x, int y, int w, int h, int[] m, int hi, int lo) { for (int i = 0; i < w; i++) { px(x + i, y, m[hi]); px(x + i, y + h - 1, m[lo]); } for (int j = 1; j < h - 1; j++) { px(x, y + j, m[hi - 1]); px(x + w - 1, y + j, m[lo + 1]); } }
        void art(int x, int y, Map<Character, Integer> pal, String... rows) { for (int j = 0; j < rows.length; j++) for (int i = 0; i < rows[j].length(); i++) { Integer c = pal.get(rows[j].charAt(i)); if (c != null) px(x + i, y + j, c); } }
        void save(String f) throws IOException { File o = new File(RES + "textures/" + f + ".png"); o.getParentFile().mkdirs(); ImageIO.write(b, "png", o); }
    }
    interface Painter { void face(Img g, String side, int x, int y, int w, int h); }
    /** calls the painter once per face with that face's rectangle in vanilla box UV layout */
    static void box(Img g, int u, int v, int w, int h, int d, Painter p) {
        p.face(g, "top", u + d, v, w, d); p.face(g, "bottom", u + d + w, v, w, d);
        p.face(g, "right", u, v + d, d, h); p.face(g, "front", u + d, v + d, w, h); p.face(g, "left", u + d + w, v + d, d, h); p.face(g, "back", u + 2 * d + w, v + d, w, h);
    }

    static Img[] entity() {
        Img g = new Img(64, 64, 11), paint = new Img(64, 64, 12), glow = new Img(64, 64, 13);
        // head: riveted brass shell
        box(g, 0, 0, 8, 6, 7, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, BRASS, s.equals("bottom") ? 2 : 5);
            if (s.equals("top") || s.equals("bottom")) return;
            for (int k = 0; k < w; k++) i.px(x + k, y + h - 1, BRASS[3]);                 // rolled rim
            i.px(x, y, BRASS[7]); i.px(x + w - 1, y, BRASS[6]); i.px(x, y + h - 2, BRASS[2]); i.px(x + w - 1, y + h - 2, BRASS[2]);
            if (s.equals("front")) { i.px(x + 3, y + h - 1, IRON[0]); i.px(x + 4, y + h - 1, IRON[0]); i.px(x + 3, y + 1, BRASS[3]); i.px(x + 4, y + 1, BRASS[3]); } // mouth grille
            if (s.equals("back")) for (int k = 2; k < 6; k++) { i.px(x + k, y + 2, IRON[1]); i.px(x + k, y + 3, BRASS[6]); } });
        for (int e = 0; e < 2; e++) box(g, 30 + 8 * e, 0, 3, 3, 1, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, ANDESITE, 3); if (s.equals("front")) {
            i.art(x, y, Map.of('a', ANDESITE[6], 'b', ANDESITE[3], 'c', 0xffb648, 'd', 0xff8a2a), "aab", "acb", "bbb"); i.px(x + 1, y + 1, 0xffc65c); } });
        // eyes: glass with a warm filament; the glow sheet lights the same pixels at night
        for (int e = 0; e < 2; e++) { int x = 31 + 8 * e, y = 1; int[][] c = {{0xffd27a, 0xffc14f, 0xf29a34}, {0xffe9a8, 0xfff6d5, 0xffb347}, {0xf29a34, 0xffb347, 0xc96f22}};
            for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) { g.px(x + k, y + j, c[j][k]); glow.px(x + k, y + j, c[j][k]); } }
        box(g, 46, 0, 1, 2, 2, (i, s, x, y, w, h) -> i.plate(x, y, w, h, ANDESITE, 4));
        box(g, 52, 0, 2, 1, 2, (i, s, x, y, w, h) -> i.plate(x, y, w, h, BRASS, 5));
        // body: planked barrel in an andesite frame, like a casing
        box(g, 0, 13, 8, 7, 6, (i, s, x, y, w, h) -> { if (s.equals("top") || s.equals("bottom")) { i.plate(x, y, w, h, ANDESITE, 3); return; }
            i.planks(x, y, w, h, 4); i.frame(x, y, w, h, ANDESITE, 5, 1); i.px(x, y, ANDESITE[7]); i.px(x + w - 1, y, ANDESITE[4]);
            if (s.equals("back")) { i.rect(x + 3, y + 1, 2, 2, BRASS[4]); i.px(x + 3, y + 1, IRON[0]); i.px(x + 4, y + 2, BRASS[2]); } });
        // gauge
        box(g, 30, 4, 4, 4, 1, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, BRASS, 4); if (s.equals("front")) i.art(x, y, Map.of('o', BRASS[2], 'O', BRASS[6], 'w', 0xf3ead2, 'g', 0x7fae5a, 'r', 0xc9483a, 'k', 0xd8c9a4), "OOOo", "Orgo", "Owko", "oooo"); });
        g.px(40, 4, IRON[0]); g.px(40, 5, IRON[1]); g.px(41, 4, IRON[0]); g.px(41, 5, IRON[1]);
        // cog collar
        box(g, 0, 26, 8, 1, 8, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, BRASS, s.equals("bottom") ? 2 : 4); if (h == 8) { i.frame(x, y, w, h, BRASS, 6, 2); i.frame(x + 1, y + 1, 6, 6, BRASS, 3, 2); } });
        box(g, 0, 35, 11, 1, 2, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, BRASS, s.equals("bottom") ? 2 : 4); if (h == 2) for (int j = 0; j < 2; j++) { i.px(x, y + j, BRASS[6]); i.px(x + w - 1, y + j, BRASS[6]); } });
        // painted parts: neutral here, copper by default, any dye in game
        Painter band = (i, s, x, y, w, h) -> i.plate(x, y, w, h, PAINT, s.equals("bottom") ? 2 : 4);
        box(paint, 0, 49, 8, 1, 6, band); box(paint, 0, 56, 6, 1, 5, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, PAINT, 4); if (h == 5) { i.frame(x, y, w, h, PAINT, 6, 2); i.px(x + 1, y + 1, PAINT[7]); } });
        box(g, 28, 13, 2, 5, 2, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, ANDESITE, 4); if (h == 5) for (int k = 0; k < w; k++) { i.px(x + k, y + 2, ANDESITE[1]); i.px(x + k, y + 3, ANDESITE[6]); } });
        box(paint, 28, 13, 2, 5, 2, (i, s, x, y, w, h) -> { if (h == 5) { i.rect(x, y, w, 2, PAINT[4]); i.px(x, y, PAINT[6]); i.px(x + 1, y + 1, PAINT[2]); } else if (s.equals("top")) i.plate(x, y, w, h, PAINT, 5); });
        box(g, 36, 13, 3, 2, 3, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, BRASS, s.equals("bottom") ? 2 : 4); });
        box(g, 48, 13, 1, 2, 1, (i, s, x, y, w, h) -> i.plate(x, y, w, h, IRON, 5));
        box(g, 52, 13, 2, 3, 2, (i, s, x, y, w, h) -> i.plate(x, y, w, h, IRON, 4));
        box(g, 28, 20, 3, 2, 4, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, ANDESITE, s.equals("bottom") ? 1 : 4); if (h == 2) for (int k = 0; k < w; k++) i.px(x + k, y + 1, ANDESITE[1]); if (s.equals("front")) i.px(x + 1, y, BRASS[6]); });
        box(g, 42, 20, 1, 1, 2, (i, s, x, y, w, h) -> i.plate(x, y, w, h, IRON, 5));
        String[] bow = {".aa...aa.", "a..a.a..a", "a..aca..a", "b..b.b..b", ".bb...bb."};
        for (int k = 0; k < 2; k++) { int[] m = k == 0 ? BRASS : COPPER; int v = 24 + 6 * k;
            for (int f = 0; f < 2; f++) for (int j = 0; j < 5; j++) for (int i = 0; i < 9; i++) { char c = bow[j].charAt(i); if (c != '.') g.px(43 + 10 * f + i, v + j, c == 'c' ? (k == 0 ? IRON[5] : 0xff8585) : m[(c == 'a' ? 6 : 4) - f]); }
            for (int f = 0; f < 2; f++) for (int i : new int[]{1, 2, 6, 7}) g.px(43 + 9 * f + i, v - 1, m[5 - 2 * f]);
            for (int j = 1; j < 4; j++) { g.px(42, v + j, m[4]); g.px(52, v + j, m[4]); } }
        return new Img[]{g, paint, glow};
    }
    /** item sheet: the skin with copper paint baked in, stitched into the item atlas */
    static Img itemSheet(Img g, Img paint) { int H = g.b.getHeight(); Img it = new Img(64, H, 1); for (int y = 0; y < H; y++) for (int x = 0; x < 64; x++) { int p = paint.b.getRGB(x, y); if ((p & 0xff000000) != 0) it.px(x, y, mul(p, 0xd9724c)); else it.b.setRGB(x, y, g.b.getRGB(x, y)); } return it; }
    static int mul(int a, int b) { int r = 0; for (int s = 0; s < 24; s += 8) r |= ((a >> s & 255) * (b >> s & 255) / 255) << s; return r; }

    static void block() throws IOException {
        // sides: planks in an andesite frame with a firebox grate
        for (int lit = 0; lit < 2; lit++) { Img g = new Img(16, 16, 21); g.planks(0, 0, 16, 16, 4); g.frame(0, 0, 16, 16, ANDESITE, 5, 1);
            g.rect(3, 6, 10, 7, IRON[2]); g.frame(3, 6, 10, 7, IRON, 6, 1); int[][] f = {{0xffe28a, 0xffb347, 0xf07a22, 0xc24a17}, {0x26201e, 0x1c1817, 0x171413, 0x120f0f}};
            for (int j = 0; j < 5; j++) for (int i = 0; i < 8; i++) g.px(4 + i, 7 + j, i % 2 == 1 ? IRON[3 - (j > 2 ? 1 : 0)] : f[1 - lit][Math.max(0, Math.min(3, 3 - j + g.r.nextInt(2)))]);
            g.px(3, 6, BRASS[6]); g.px(12, 6, BRASS[5]); g.px(3, 12, BRASS[4]); g.px(12, 12, BRASS[3]); g.save(lit == 1 ? "block/winding_dock_side_lit" : "block/winding_dock_side"); }
        // front: dark socket plate in a brass ring
        { Img g = new Img(16, 16, 22); g.planks(0, 0, 16, 16, 4); g.frame(0, 0, 16, 16, ANDESITE, 5, 1);
          for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double d = Math.hypot(x - 7.5, y - 7.5); if (d < 5.1) g.px(x, y, d < 2.2 ? IRON[0] : d < 3.7 ? IRON[2] : BRASS[Math.max(1, Math.min(7, 4 + (int) Math.round((15 - x - y) / 4.0)))]); }
          for (int[] c : new int[][]{{1, 1}, {14, 1}, {1, 14}, {14, 14}}) g.px(c[0], c[1], BRASS[5]); g.save("block/winding_dock_front"); }
        // back: shaft opening
        { Img g = new Img(16, 16, 23); g.planks(0, 0, 16, 16, 4); g.frame(0, 0, 16, 16, ANDESITE, 5, 1); g.rect(4, 4, 8, 8, ANDESITE[2]); g.frame(4, 4, 8, 8, ANDESITE, 6, 1); g.rect(5, 5, 6, 6, 0x0c0b0b); g.save("block/winding_dock_back"); }
        // copper roof
        { Img g = new Img(16, 16, 24); g.plate(0, 0, 16, 16, COPPER, 4); g.frame(0, 0, 16, 16, COPPER, 6, 2); for (int i = 1; i < 15; i++) { g.px(i, 5, COPPER[2]); g.px(i, 10, COPPER[2]); g.px(i, 6, COPPER[6]); g.px(i, 11, COPPER[6]); } for (int[] c : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}, {2, 8}, {13, 8}}) g.px(c[0], c[1], COPPER[7]); g.save("block/winding_dock_roof"); }
        // andesite trim (base, rims)
        { Img g = new Img(16, 16, 25); for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) g.px(x, y, ANDESITE[3 + (g.r.nextInt(5) == 0 ? 1 : 0) - (g.r.nextInt(7) == 0 ? 1 : 0)]); g.frame(0, 0, 16, 16, ANDESITE, 6, 1); for (int x = 0; x < 16; x++) { g.px(x, 14, ANDESITE[2]); g.px(x, 13, ANDESITE[6]); g.px(x, 15, ANDESITE[1]); } g.save("block/winding_dock_trim"); }
        // iron (chimney, chuck)
        { Img g = new Img(16, 16, 26); g.plate(0, 0, 16, 16, IRON, 4); g.rect(5, 5, 6, 6, 0x0c0b0b); g.save("block/winding_dock_iron"); }
        { Img g = new Img(16, 16, 27); g.plate(0, 0, 16, 16, BRASS, 4); g.frame(0, 0, 16, 16, BRASS, 6, 2); g.save("block/winding_dock_brass"); }
    }

    /** The Job Board: cork in a wooden frame on two legs, and the six cards that can hang on it. */
    /** the cubby: a small wooden house with a round-topped door, a cushion inside, and two eyes in the dark when somebody is in */
    static void cubby() throws IOException {
        { Img g = new Img(16, 16, 51); g.planks(0, 0, 16, 16, 4); g.frame(0, 0, 16, 16, WOOD, 6, 1); g.save("block/cubby_side"); }
        { Img g = new Img(16, 16, 52); g.planks(0, 0, 16, 16, 5); g.frame(0, 0, 16, 16, WOOD, 7, 2); for (int[] c : new int[][]{{0, 0}, {15, 0}, {0, 15}, {15, 15}}) g.px(c[0], c[1], BRASS[5]); g.frame(2, 2, 12, 12, WOOD, 3, 5); g.save("block/cubby_top"); }
        for (int k = 0; k < 2; k++) { Img g = new Img(16, 16, 53); g.planks(0, 0, 16, 16, 4); g.frame(0, 0, 16, 16, WOOD, 6, 1);
            g.rect(6, 1, 4, 2, BRASS[3]); g.rect(6, 1, 4, 1, BRASS[5]); g.px(9, 2, BRASS[2]);                       // the name plate
            for (int y = 4; y < 15; y++) for (int x = 3; x < 13; x++) { boolean corner = y == 4 && (x == 3 || x == 12); if (!corner) g.px(x, y, y < 7 ? 0x120b06 : y < 11 ? 0x1a100a : 0x24160d); }
            for (int y = 4; y < 15; y++) { g.px(2, y, WOOD[1]); g.px(13, y, WOOD[6]); } for (int x = 3; x < 13; x++) g.px(x, 3, WOOD[1]); g.px(3, 4, WOOD[1]); g.px(12, 4, WOOD[2]);
            g.rect(3, 13, 10, 2, 0x9a3b30); for (int x = 3; x < 13; x++) g.px(x, 13, 0xb8503f); g.px(3, 14, 0x7c2d25); g.px(12, 14, 0x7c2d25); // the cushion
            if (k == 1) { g.rect(5, 8, 2, 2, 0xffd84a); g.rect(9, 8, 2, 2, 0xffd84a); g.px(5, 8, 0xfff3a8); g.px(9, 8, 0xfff3a8); g.px(6, 9, 0xe0a92c); g.px(10, 9, 0xe0a92c);  // two eyes
                for (int x = 4; x < 12; x++) g.px(x, 11, 0x5a2e22); for (int x = 4; x < 12; x++) g.px(x, 12, 0x6f3a28); g.px(7, 11, BRASS[3]); g.px(8, 11, BRASS[3]); }  // and the top of a copper chest
            g.save(k == 0 ? "block/cubby_front" : "block/cubby_front_occupied"); }
    }
    static void board() throws IOException {
        int[] cork = {0x7a5a36, 0x8a6840, 0x9a764a, 0xa88454, 0xb6925f, 0xc29f6c, 0xcfad7b, 0xdabb8b};
        { Img g = new Img(16, 16, 31); g.planks(0, 0, 16, 16, 4);
          for (int y = 1; y < 10; y++) for (int x = 1; x < 15; x++) g.px(x, y, cork[3 + (g.r.nextInt(4) == 0 ? 1 : 0) - (g.r.nextInt(5) == 0 ? 1 : 0)]);
          g.frame(0, 0, 16, 11, WOOD, 6, 1); for (int x = 1; x < 15; x++) { g.px(x, 1, cork[1]); } for (int y = 1; y < 10; y++) g.px(1, y, cork[1]);
          for (int[] c : new int[][]{{0, 0}, {15, 0}, {0, 10}, {15, 10}}) g.px(c[0], c[1], BRASS[5]);
          g.px(5, 3, cork[1]); g.px(10, 7, cork[1]); g.px(12, 3, cork[6]); g.px(3, 8, cork[6]); // where pins have been
          g.save("block/job_board_front"); }
        { Img g = new Img(16, 16, 32); g.planks(0, 0, 16, 16, 4); g.frame(0, 0, 16, 11, WOOD, 6, 1); g.save("block/job_board_wood"); }
        { Img g = new Img(16, 16, 33); int[] holes = {0b1001, 0b0110, 0b0011, 0b1000, 0b0101, 0b0010}, pins = {0xc15a36, BRASS[5], 0x5b8fd6, 0x6fc04a, BRASS[5], 0xc15a36};
          for (int k = 0; k < 6; k++) { int u = k % 3 * 5, v = k / 3 * 8;
              g.rect(u, v, 3, 4, 0xf4e6c2); g.px(u + 2, v, 0xe3cf9f); g.px(u + 2, v + 1, 0xe3cf9f); g.px(u + 2, v + 2, 0xe3cf9f); for (int x = 0; x < 3; x++) g.px(u + x, v + 3, 0xc9ae78);
              for (int b = 0; b < 4; b++) if ((holes[k] >> b & 1) != 0) g.px(u + b % 2, v + 1 + b / 2, 0x3b2c1c);
              g.px(u + 1, v, pins[k]); }
          g.save("block/job_board_card"); }
    }

    /** The Brass Pole: a round bar, lit from one side, with a collar where it meets the floor. And its picture in the hand. */
    static void pole() throws IOException {
        Img g = new Img(16, 16, 41);
        int[][] lit = {{6, 5}, {5, 4}, {5, 4}, {6, 5}}; // the four sides, each two wide; the world shades them as well
        for (int s = 0; s < 4; s++) for (int y = 0; y < 16; y++) { g.px(2 * s, y, BRASS[lit[s][0] - (y % 8 == 7 ? 1 : 0)]); g.px(2 * s + 1, y, BRASS[lit[s][1] - (y % 8 == 7 ? 1 : 0)]); }
        g.rect(8, 0, 2, 2, BRASS[5]); g.px(9, 1, BRASS[3]);
        for (int x = 10; x < 13; x++) { g.px(x, 0, BRASS[x == 10 ? 6 : x == 11 ? 4 : 2]); for (int y = 2; y < 5; y++) g.px(x, y, BRASS[x == 11 && y == 3 ? 2 : 4]); }
        g.save("block/brass_pole");
        Img i = new Img(16, 16, 42);
        for (int y = 1; y < 15; y++) { i.px(7, y, BRASS[6]); i.px(8, y, BRASS[4]); i.px(9, y, BRASS[2]); if (y % 5 == 0) { i.px(7, y, BRASS[5]); i.px(8, y, BRASS[3]); i.px(9, y, BRASS[1]); } }
        for (int x = 6; x < 11; x++) { i.px(x, 15, BRASS[x < 8 ? 5 : x < 10 ? 3 : 1]); i.px(x, 0, BRASS[x < 8 ? 6 : x < 10 ? 4 : 2]); }
        i.save("item/brass_pole");
    }

    static void items() throws IOException {
        { Map<Character, Integer> q = new HashMap<>(); for (int i = 0; i < 8; i++) { q.put((char) ('0' + i), BRASS[i]); q.put((char) ('a' + i), WOOD[i]); }
          q.put('P', 0xf4e6c2); q.put('Q', 0xe3cf9f); q.put('R', 0xc9ae78); q.put('T', 0x3b2c1c); q.put('L', 0x6e3b2a); q.put('M', 0x8a4a33); q.put('N', 0xa55c3f); q.put('O', 0x4f2a1f); q.put('G', 0x6fc04a); q.put('X', 0xe0523a);
          Img g = new Img(16, 16, 2); g.art(0, 0, q, // order pad: a list on a brass board, with an aerial
            "..........5.....", "..........5.....", ".OOOO54445OOOO..", ".O665455545566O.", ".OPPPPPPPPPPPQO.", ".OPGGPTTTTTPPQO.", ".OPGGPPPPPPPPQO.", ".OPPPPPPPPPPPQO.", ".OPXXPTTTTPPPQO.", ".OPXXPPPPPPPPQO.", ".OPPPPPPPPPPPQO.", ".OP44PTTTTTPPQO.", ".OP44PPPPPPPPQO.", ".OQQQQQQQQQQRRO.", ".OO3333333333OO.", "..OOOOOOOOOOOO..");
          g.save("item/order_pad"); }
        Map<Character, Integer> p = new HashMap<>(); for (int i = 0; i < 8; i++) { p.put((char) ('0' + i), BRASS[i]); p.put((char) ('a' + i), WOOD[i]); p.put((char) ('A' + i), IRON[i]); p.put((char) ('s' + i), ANDESITE[i]); }
        p.put('P', 0xf4e6c2); p.put('Q', 0xe3cf9f); p.put('R', 0xc9ae78); p.put('S', 0x8d6f45); p.put('T', 0x3b2c1c); p.put('U', 0xfff6dd); p.put('X', 0xc15a36);
        Img g = new Img(16, 16, 1); g.art(0, 0, p, // punch card: stiff paper with rows of holes and a clipped corner
            "................", "....SSSSSSSS....", "...SUUUUUUUPS...", "...SUPPPPPPPQS..", "...SPXXXXXPPQS..", "...SPPPPPPPPQS..", "...SPTPTTPTPQS..", "...SPPPPPPPPQS..", "...SPTTPTPPPQS..", "...SPPPPPPPPQS..", "...SPPTPTTTPQS..", "...SPPPPPPPPQS..", "...SPTPTPPTPQS..", "...SQQQQQQQQRS..", "....SSSSSSSSS...", "................"); g.save("item/punch_card");
        g = new Img(16, 16, 1); g.art(0, 0, p, // the same card once it carries instructions: brass clip
            "......0000......", "....SS4664SS....", "...SUU2442UPS...", "...SUPPPPPPPQS..", "...SPXXXXXPPQS..", "...SPPPPPPPPQS..", "...SPTPTTPTPQS..", "...SPPPPPPPPQS..", "...SPTTPTPPPQS..", "...SPPPPPPPPQS..", "...SPPTPTTTPQS..", "...SPPPPPPPPQS..", "...SPTPTPPTPQS..", "...SQQQQQQQQRS..", "....SSSSSSSSS...", "................"); g.save("item/punch_card_written");
        g = new Img(16, 16, 1); g.art(0, 0, p, // precision mainspring: coiled brass ribbon with a tail
            "................", ".....000000.....", "...0076666500...", "..076544445650..", "..0641111114650.", ".0651.0000.1450.", ".0641076650.150.", ".054105DE40.140.", ".054104DE30.140.", ".0541.03330.140.", ".04410.000.1430.", "..03410...01430.", "..0034411113300.", "....00333333000.", "......0000..0450", "..............00"); g.save("item/precision_mainspring");
        g = new Img(16, 16, 1); g.art(0, 0, p, // cargo frame: slatted basket with shoulder straps
            "................", "...tt......tt...", "..tyt......tyt..", "..txt......txt..", ".thhhhhhhhhhhht.", ".xaaaaaaaaaaaax.", ".xhgghgghgghggx.", ".wcccccccccccfw.", ".wgffgffgffgffw.", ".wcccccccccccfw.", ".vgffgffgffgffv.", ".vbbbbbbbbbbbbv.", "..tttttttttttt..", "...ss......ss...", "................", "................"); g.save("item/cargo_frame");
    }

    /** a disc from r0 to r1, lit from the top left */
    static void disc(Img g, double cx, double cy, double r0, double r1, int[] m, int mid, int teeth) {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - cx, dy = y + .5 - cy, d = Math.hypot(dx, dy), out = teeth == 0 ? r1 : r1 - (Math.cos(teeth * Math.atan2(dy, dx)) > -.1 ? 0 : 1.5);
            if (d < r0 || d >= out) continue; int t = mid - (int) Math.round((dx + dy) / r1 * 1.7); g.px(x, y, m[d > out - 1 || r0 > 0 && d < r0 + .6 ? Math.max(0, Math.min(2, t - mid + 1)) : Math.max(1, Math.min(7, t))]); } }

    static final int[] LEATHER = {0x33190b, 0x55301a, 0x7a4a26, 0x99643a, 0xb8854f};

    /** the two packs as items: a lying barrel with a window and a lying spring between two caps, both on a belt with a buckle */
    static void packItems() throws IOException {
        for (int k = 0; k < 2; k++) { Img g = new Img(16, 16, 47 + k); int[] m = k == 0 ? COPPER : BRASS, row = {0, 6, 7, 6, 5, 4, 4, 3, 2, 0};
            for (int[] b : new int[][] {{5, 1}, {6, 0}, {9, 0}, {10, 1}, {4, 2}, {11, 2}, {3, 3}, {12, 3}, {4, 3}, {11, 3}, {5, 2}, {10, 2}}) g.px(b[0], b[1], LEATHER[b[0] < 8 ? 3 : 1]); g.rect(7, 0, 2, 2, BRASS[5]); g.px(7, 0, BRASS[7]); g.px(8, 1, BRASS[2]);
            for (int y = 0; y < 10; y++) for (int x = 1; x < 15; x++) { boolean cap = x < 3 || x > 12, edge = y == 0 || y == 9, strap = x == 3 || x == 12; if (edge && (x == 1 || x == 14)) continue; if (k == 0 && !cap && !strap && (edge || y == 1 || y == 8)) { g.px(x, 4 + y, edge ? m[0] : m[y == 1 ? 6 : 2]); continue; }
                if (cap) g.px(x, 4 + y, edge || x == 1 || x == 14 ? m[edge ? 0 : 1 + (x == 1 ? 1 : 0)] : m[row[y]]); else if (strap) g.px(x, 4 + y, edge ? LEATHER[0] : LEATHER[y < 4 ? 4 : y < 7 ? 3 : 2]);
                else if (k == 0) g.px(x, 4 + y, y < 4 ? y + x == 9 || y + x == 10 ? 0xe4f6fa : 0x8fb7c4 : y == 4 ? 0x8fc0f8 : y == 7 ? 0x2f58b8 : 0x3f76e4);
                else { int c = (x + y / 2) % 3, wire = new int[] {0x5a5d62, 0xc9cdd2, 0xf3f5f7, 0xe3e6ea, 0xc9cdd2, 0xb4b8be, 0x9a9ea4, 0x868a90, 0x5a5d62, 0x3a3c42}[y]; // the wire goes round at a slant
                    if (edge ? c == 1 : c > 0) g.px(x, 4 + y, c == 1 ? wire : (wire >> 16) * 39 / 50 << 16 | (wire >> 8 & 255) * 39 / 50 << 8 | (wire & 255) * 39 / 50); else if (y > 1 && y < 8) g.px(x, 4 + y, IRON[y < 5 ? 1 : 0]); } }
            if (k == 1) for (int y = 0; y < 3; y++) { g.px(0, 8 + y, IRON[6 - y]); g.px(15, 8 + y, IRON[6 - y]); } else for (int y = 0; y < 2; y++) { g.px(1, 8 + y, 0x3f76e4); g.px(14, 8 + y, 0x2f58b8); }
            g.save(k == 0 ? "item/tank_pack" : "item/battery_pack"); }
    }

    /** a second card's clipboard, the gramophone, records: one without a label, one with room for it, and the label alone, which is tinted in the game */
    static void gadgets() throws IOException {
        Map<Character, Integer> p = new HashMap<>(); for (int i = 0; i < 8; i++) { p.put((char) ('0' + i), BRASS[i]); p.put((char) ('a' + i), WOOD[i]); p.put((char) ('A' + i), IRON[i]); }
        p.put('P', 0xf4e6c2); p.put('Q', 0xe3cf9f); p.put('R', 0xc9ae78); p.put('S', 0x8d6f45); p.put('T', 0x3b2c1c); p.put('U', 0xfff6dd); p.put('X', 0xc15a36); p.put('Y', 0x5f8f34); p.put('Z', 0x79b53f); p.put('r', COPPER[4]); p.put('s', COPPER[2]); p.put('t', COPPER[1]); p.put('u', 0x1a0d0a);
        Img g = new Img(16, 16, 61); g.art(0, 0, p,
            "......0000......", "..aaa076640aaa..", ".ahgg065540ggfa.", ".ahgggSSSSSSSfa.", ".ahSSSSSSSZZSfa.", ".agSUUUUUSZZSfa.", ".agSXXXXXSPPSfa.", ".agSXXXXXSTPSea.", ".agSPPPPPSPPSea.", ".afSPTTPTSTPSea.",
            ".afSPPPPPSPPSea.", ".afSPTPTTSTPSea.", ".aeSPPPPPSSSSda.", ".aeSPTTPTSeeeda.", ".aeSSSSSSSdddda.", "..aaaaaaaaaaaa.."); g.save("item/duty_roster");
        g = new Img(16, 16, 62); g.art(0, 0, p,
            "...0000.........", "..077650........", ".07sst660000....", ".07tuus66554300.", "07stuus665543320", "06stuus55000.220", ".06tust5400..220", ".06ssss40..0220.", "..056650...0320.", "...0000...02430.",
            "..aaaaaaaaaaaaaa", "..a766666555554a", "..aggBBBgggffeea", "..afBArABffeedda", "..aeBBBBBeeeddca", "..aaaaaaaaaaaaaa"); g.save("item/pocket_jukebox");
        for (int k = 0; k < 2; k++) { g = new Img(16, 16, 63); // light runs across a record in two wedges
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 8, dy = y + .5 - 8, d = Math.hypot(dx, dy); if (d >= 7.3) continue; double a = Math.abs(Math.sin(Math.atan2(dy, dx) - Math.PI / 4)); boolean wedge = Math.abs(dx - dy) < d * .55 && dx * dy > 0;
                g.px(x, y, d > 6.4 ? dx + dy < 0 ? 0x3a3642 : 0x121015 : d < 1 ? 0x0a090b : d < 2.9 ? k == 0 ? (dx + dy < 0 ? 0x322e38 : 0x26232b) : 0x141217 : wedge ? d > 4.8 ? 0x55505f : 0x403c49 : d > 4 && d < 5.1 ? 0x1b181f : 0x28252e); }
            g.save(k == 0 ? "item/blank_record" : "item/record"); }
        g = new Img(16, 16, 64); for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 8, dy = y + .5 - 8, d = Math.hypot(dx, dy); if (d < 2.95 && d > 1) g.px(x, y, dx + dy < -2 ? 0xffffff : dx + dy > 2 ? 0xb4b4b4 : 0xdedede); } g.save("item/record_label");
    }

    static void packs(Img sheet) {
        // the packs as they are worn: ends of copper and of brass, a strap, the wire of a spring, a dark rod, dark brass, glass, two poles
        for (int k = 0; k < 2; k++) { int[] m = k == 0 ? COPPER : BRASS; box(sheet, 32 + 8 * k, 24, 1, 3, 3, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, m, s.equals("bottom") ? 2 : 4); if (w == 3 && h == 3 && y > 26) i.art(x, y, Map.of('6', m[6], '5', m[5], '4', m[4], '3', m[3], '2', m[2], 'o', IRON[1]), "654", "5o3", "432"); }); }
        box(sheet, 48, 24, 1, 3, 3, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, LEATHER[s.equals("bottom") ? 1 : (j + k) % 2 == 0 ? 3 : 2]); });
        { int[] m = {0x2a1c10, 0x3a2714, 0x4a331a, 0x5c4222}; box(sheet, 56, 30, 1, 3, 3, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) i.rect(x, y + j, w, 1, m[s.equals("top") ? 3 - j / 2 : s.equals("bottom") ? 0 : 3 - j]); }); } // dark brass
        int[] steel = {0x6e7177, 0x868a90, 0xa9adb3, 0xc9cdd2, 0xe9ecef};
        box(sheet, 56, 24, 1, 3, 3, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) i.rect(x, y + j, w, 1, steel[s.equals("top") ? 3 : s.equals("bottom") ? 0 : j == 0 ? 4 : j == 1 ? 2 : 0]); });
        sheet.rect(32, 30, 24, 9, IRON[1]); for (int x = 32; x < 56; x += 3) sheet.rect(x, 30, 1, 9, IRON[2]); sheet.rect(0, 40, 4, 5, 0x1c2328); sheet.rect(20, 40, 4, 2, 0xd6f3fa);
        for (int k = 0; k < 2; k++) { int[] m = k == 0 ? COPPER : IRON; box(sheet, 8 + 6 * k, 40, 1, 2, 2, (i, s, x, y, w, h) -> { i.rect(x, y, w, h, m[5]); i.px(x, y, m[7]); i.px(x + w - 1, y + h - 1, m[3]); }); }
        // the belt that holds them
        box(sheet, 0, 48, 8, 1, 6, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, LEATHER[h > 1 ? 1 : k % 2 == 0 ? 2 : 3]); });
    }

    /** what else it can wear: the pocket for a second card, a little gramophone, pins of three metals on a ribbon that is tinted for each job */
    static void trinkets(Img g) {
        box(g, 24, 40, 3, 3, 1, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, LEATHER[s.equals("front") ? j == 0 ? 4 : 3 - (k == 2 ? 1 : 0) : 2]); if (s.equals("front")) i.px(x + 1, y + 1, BRASS[6]); });
        box(g, 32, 40, 4, 4, 1, (i, s, x, y, w, h) -> { i.rect(x, y, w, h, 0xf4e6c2); if (w == 4 && h == 4) { i.rect(x, y + 3, 4, 1, 0xe3cf9f); i.px(x + 1, y + 1, 0x3b2c1c); i.px(x + 2, y + 1, 0x3b2c1c); } });
        int[] ice = {0x1f6f78, 0x2b8d96, 0x3aa9b0, 0x4cc4c8, 0x66dcdc, 0x8cf0ec, 0xb8fbf6, 0xf0ffff};
        for (int k = 0; k < 3; k++) { int[] m = k == 0 ? COPPER : k == 1 ? BRASS : ice; box(g, k == 2 ? 42 : 42 + 10 * k, k == 2 ? 45 : 40, 4, 4, 1, (i, s, x, y, w, h) -> { i.rect(x, y, w, h, m[3]); if (w == 4 && h == 4) { i.art(x, y, Map.of('7', m[7], '6', m[6], '5', m[5], '4', m[4], '3', m[3], '2', m[2]), "4664", "6754", "5543", "3433"); for (int c = 0; c < 4; c++) i.clear(x + c % 2 * 3, y + c / 2 * 3); } }); }
        box(g, 52, 45, 4, 2, 1, (i, s, x, y, w, h) -> { i.rect(x, y, w, h, 0xe8e8e8); if (w == 4 && h == 2) for (int j = 0; j < 2; j++) { i.px(x + 1, y + j, 0xffffff); i.px(x + 3, y + j, 0xb8b8b8); } });
        // the box of the gramophone, a record without a label, a label to be tinted, and what one sees looking into the horn
        box(g, 0, 55, 3, 4, 2, (i, s, x, y, w, h) -> { i.planks(x, y, w, h, 4); if (h == 4) { for (int k = 0; k < w; k++) { i.px(x + k, y, BRASS[5]); i.px(x + k, y + 3, BRASS[3]); } } });
        box(g, 34, 50, 1, 5, 5, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) { boolean face = w == 5 && h == 5 && y > 54; if (face && (k % 4 == 0 && j % 4 == 0)) i.clear(x + k, y + j); else i.px(x + k, y + j, !face || k % 4 == 0 || j % 4 == 0 ? 0x1c1a20 : k + j == 3 ? 0x5a5666 : k + j == 5 ? 0x3a3642 : 0x2b2830); } });
        box(g, 46, 50, 1, 2, 2, (i, s, x, y, w, h) -> { i.rect(x, y, w, h, 0xe6e6e6); i.px(x, y, 0xffffff); i.px(x + w - 1, y + h - 1, 0xb4b4b4); });
        box(g, 46, 54, 5, 5, 1, (i, s, x, y, w, h) -> { i.rect(x, y, w, h, BRASS[4]); if (h == 5 && w == 5) i.art(x, y, Map.of('7', BRASS[7], '6', BRASS[6], '5', BRASS[5], '4', COPPER[4], '3', COPPER[3], '2', COPPER[1], '0', 0x1a0d0a), "77665", "74345", "63025", "64245", "55555"); });
    }

    /** the five upgrades that came later */
    static void upgrades() throws IOException {
        Img g = new Img(16, 16, 41); // crank speedometer: a dial on a leather strap
        for (int y = 0; y < 16; y++) if (y < 2 || y > 13) for (int x = 4; x < 12; x++) g.px(x, y, x == 4 || x == 11 || y == 0 || y == 15 ? WOOD[0] : WOOD[y < 2 ? 6 : 4]);
        disc(g, 8, 8, 0, 7.2, BRASS, 4, 0); for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 8, dy = y + .5 - 8, d = Math.hypot(dx, dy), a = Math.atan2(dy, dx); if (d < 4.9) g.px(x, y, d > 3.9 && dy < 1.6 ? (a < -2.1 || a > 2 ? 0x7fae5a : a < -1 ? 0xe2b13c : 0xc9483a) : dy > 2.6 ? 0xd8c9a4 : 0xf6ead0); }
        for (int i = 0; i < 4; i++) g.px(8 + i, 7 - i, 0xa02a20); g.rect(7, 7, 2, 2, IRON[2]); g.px(7, 7, IRON[6]); g.save("item/crank_speedometer");

        g = new Img(16, 16, 42); // farsight lens: a big glass, a small one swung aside
        disc(g, 12.3, 12.3, 1.6, 3.7, COPPER, 4, 0); g.rect(11, 11, 3, 3, 0x6fb6cf); g.px(11, 11, 0xd6f3fa); g.px(13, 13, 0x3f7f9c);
        disc(g, 6.8, 6.8, 4.2, 6.8, BRASS, 4, 0); for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 6.8, dy = y + .5 - 6.8; if (Math.hypot(dx, dy) < 4.2) g.px(x, y, dx + dy < -3.6 ? 0xd6f3fa : dx + dy < -2.2 ? 0x8fcfe2 : dx + dy > 3 ? 0x3f7f9c : 0x6fb6cf); }
        g.px(8, 4, 0xffffff); g.px(9, 5, 0xd6f3fa); g.px(5, 9, 0xb0e2ef); g.px(10, 10, BRASS[7]); g.px(11, 10, BRASS[1]); g.save("item/farsight_lens");

        g = new Img(16, 16, 43); // quickstep gears: two that mesh
        disc(g, 11.7, 4.4, 0, 4.3, BRASS, 4, 7); disc(g, 5.9, 9.9, 0, 6.1, COPPER, 4, 9); g.rect(11, 4, 2, 2, IRON[0]); g.px(11, 4, IRON[4]); disc(g, 5.9, 9.9, 0, 2.2, IRON, 4, 0); g.px(5, 9, IRON[7]); g.save("item/quickstep_gears");

        Map<Character, Integer> p = new HashMap<>(); for (int i = 0; i < 8; i++) { p.put((char) ('0' + i), BRASS[i]); p.put((char) ('A' + i), IRON[i]); p.put((char) ('i' + i), COPPER[i]); p.put((char) ('a' + i), WOOD[i]); }
        g = new Img(16, 16, 44); g.art(0, 0, p, // brass plating: a breastplate with shoulder pieces
            "..000......000..", ".06650....05530.", "0665550..0554430", "0654554114443320", "0544445114433220", ".00655441443200.", "..065554144330..", "..065544144320..", "..055544144320..", "..055444144220..", "...0544414320...", "..001111111100..", "..065555443320..", "..054444433220..", "...0000000000...", "................"
        ); g.save("item/brass_plating");
        int[] sea = {0x173f3a, 0x235a52, 0x2f766b, 0x3c9183, 0x4fae9c, 0x6cc6b4, 0x93dccd, 0xc3f1e6}; // the rubber of soles and seals
        Map<Character, Integer> rubber = new HashMap<>(p); for (int i = 0; i < 8; i++) rubber.put((char) ('a' + i), sea[Math.max(0, i - 2)]);
        g = new Img(16, 16, 45); g.art(0, 0, rubber, // grip soles: a pair of studded soles
            "...000....000...", "..0ggf0..0gfe0..", ".0gfoed00gfoed0.", ".0fommed0fomled0", ".0ffoeed0ffoeed0", ".0feeeed0feeeed0", ".0foeodd0foeodc0", ".0fnemcd0fnemcc0", "..0feedc0.0eedc0", "..0foed0..0fod0.", "..0omld0..0omd0.", "..0foed0..0fod0.", "..0feecd0.0feec0", "..0eedcc0.0eedc0", "...0ccb0...0cc0.", "....000.....00.."
        ); g.save("item/grip_soles");

        g = new Img(16, 16, 48); g.art(0, 0, p, // signal whistle: a steam whistle for the shoulder, on a chain
            "......0000......", ".....077650.....", "....07665430.D..", "...0nnmmlkkj0.C.", "....07654320..D.", "....07654320..C.", "....0AAAAA20..D.", "....0AAAA320.C..", "....0A654320.D..", "....07654320C...", "....07654320D...", "...0nnmmlkkj0...", "....06544320....", ".....055430.....", "......0430......", ".......00......."
        ); g.save("item/signal_whistle");
        g = new Img(16, 16, 49); // sealed joints: two rubber rings and the copper that holds them
        disc(g, 10.4, 5.4, 2.4, 5.4, COPPER, 4, 0); disc(g, 10.4, 5.4, 2.4, 3.5, sea, 3, 0); disc(g, 5.6, 10.4, 2.3, 5.5, sea, 4, 0); disc(g, 5.6, 10.4, 2.3, 3.3, COPPER, 3, 0); g.save("item/sealed_joints");

        g = new Img(16, 16, 65); g.art(0, 0, p, // crafting kit: a hammer and a file in a roll of leather, with a brass buckle
            "....aaaa..a.....", "...aCEFCaaDa....", "...aBDECaaDa....", "...aABCBaaCa....", "....aggaaaDa....", ".....aga.aCa....", "....aagaaaaaaa..", "...afffffeeeeda.", "..afeeeeeedddca.", "..aeddddddccccb.", "..0777766665540.", "..0655555544430.", "..addddd76ccccb.", "..accccc54cbbba.", "..abbbbbaabbbba.", "...aaaaaaaaaaa..");
        g.save("item/crafting_kit");

        // what of them shows on a Cogling: plain brass and copper in any size, a dial, a glass
        g = new Img(64, 64, 46); for (int y = 0; y < 16; y++) for (int x = 0; x < 64; x++) { int[] m = x < 32 ? BRASS : COPPER; int t = 4 + (y % 5 == 0 ? 2 : y % 5 == 4 ? -1 : 0) + (g.r.nextInt(6) == 0 ? g.r.nextBoolean() ? 1 : -1 : 0) - (x % 6 == 5 ? 1 : 0); g.px(x, y, m[Math.max(1, Math.min(7, t))]); }
        box(g, 0, 16, 1, 4, 4, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, BRASS, 4); if (w == 4 && h == 4) i.art(x, y, Map.of('o', BRASS[2], 'O', BRASS[6], 'w', 0xf3ead2, 'g', 0x7fae5a, 'r', 0xc9483a, 'y', 0xe2b13c), "Oyyo", "gwwr", "gwwr", "oooo"); });
        g.rect(20, 16, 6, 4, 0x8c1f16); g.rect(20, 22, 8, 4, IRON[4]);
        for (int k = 0; k < 2; k++) { int u = 16 * k, n = 4 - k; for (int y = 32; y < 40; y++) for (int x = u; x < u + 14; x++) g.px(x, y, BRASS[k == 0 ? 4 : 5]); // both have a depth of about 1: the front is at u+1, v+1
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) { boolean edge = x == 0 || y == 0 || x == n - 1 || y == n - 1; g.px(u + 1 + x, 33 + y, edge ? BRASS[x + y < n ? 6 : 3] : x + y == 2 ? 0xd6f3fa : x + y == 4 ? 0x3f7f9c : 0x6fc4de); } }
        packs(g); trinkets(g);
        g.save("entity/cogling/upgrades");
        plainUpgrades();
        gear();
        specialtySheet();
        guardSpecialties();
        farmSpecialties();
        digSpecialties();
        machineSpecialties();
        deliverSpecialties();
        transportSpecialties();
    }

    /** upgrades for anyone: a horseshoe magnet with a coil, a forearm with a hand that throws, a flywheel, a spring that glows */
    static void plainUpgrades() throws IOException {
        Map<Character, Integer> p = letters();
        p.put('!', 0xffd75a); p.put('@', 0xff9a2e); p.put('#', 0xe0561c); p.put('$', 0x9c2f12); p.put('%', 0xfff3b0); p.put('&', 0xd8dce0); p.put('*', 0x5a1a10); p.put('r', 0x5a1512); p.put('s', 0x8c1f16); p.put('t', 0xb93324); p.put('u', 0xe0664e);
        Img g = new Img(16, 16, 91); g.art(0, 0, p,
            "................", ".....rr0000.....", "...rrtu0654rr...", "..rtuut0654ttr..", ".rtutss0554sssr.", ".rtusrr0000rssr.", ".rutsr....rtssr.", ".rttsr....rtssr.", "0000000..0000000", "0665540..0665540", "0000000..0000000", ".rttsr....rtssr.", ".AAAAA....AAAAA.", ".A&HHA....A&HGA.", ".A&HGA....AHHGA.", ".AAAAA....AAAAA."); g.save("item/magnet_coil");
        g = new Img(16, 16, 92); g.art(0, 0, p,
            ".........00.00..", "........065065..", ".....00.064064..", "....0650064064..", "....065006555400", ".....06555554460", ".....0555554440.", "......0555440...", ".....0AAAA00....", "....innnmli.....", "...iAAAAAi......", "..innnmli.......", ".0AAAAA0........", "0665430.........", "0554330.........", ".00000.........."); g.save("item/throwing_arm");
        g = new Img(16, 16, 93); disc(g, 8, 8, 4.9, 7.9, BRASS, 4, 0);
        for (int i = 3; i < 13; i++) for (int k = -1; k < 1; k++) { if (g.b.getRGB(i, 8 + k) == 0) g.px(i, 8 + k, BRASS[k < 0 ? 5 : 2]); if (g.b.getRGB(8 + k, i) == 0) g.px(8 + k, i, BRASS[k < 0 ? 5 : 2]); }
        disc(g, 8, 8, 0, 2.7, IRON, 5, 0); g.px(7, 7, 0xd8dce0);
        for (int[] r : new int[][] {{3, 3}, {12, 3}, {3, 12}, {12, 12}}) g.px(r[0], r[1], COPPER[4]); g.save("item/flywheel_drive");
        g = new Img(16, 16, 94); g.art(0, 0, p,
            "................", "...0000000000...", "..076665555430..", "...0000000000...", "....*@!%!!@#*...", "...*#@@@##$$*...", "....*********...", "...*@!%!!@@#*...", "...*#@@###$$*...", "....*********...", "...*@!%!!@@#*...", "...*#@@###$$*...", "...0000000000...", "..076665555430..", "...0000000000...", "................"); g.save("item/hasty_spring");
        // a boot on a coil, a case of pigeonholes, an antenna with waves, tongs with a brass hand
        p = letters(); String more = "qrstuvRSTUVWXYZ"; int[] of = {LEATHER[0], LEATHER[1], LEATHER[2], LEATHER[3], LEATHER[4], 0xe0b184, 0x6e1916, 0xa92b24, 0xd5503f, 0xf19480, 0x2f7a35, 0x4fa845, 0x3c5f9e, 0x6a90cc, 0xe3cf9f};
        for (int i = 0; i < of.length; i++) p.put(more.charAt(i), of[i]);
        g = new Img(16, 16, 95); g.art(0, 0, p,
            "..qqqqqq........", "..quvvtq........", "..qttssq........", "..quttsq........", "..quttsqqqq.....", "..qutttstttqq...", "..quttttttssrq..", "..qqrrrrrrrrrq..", "..AAAAAAAAAAAA..", "..AHGGFFEEDDCA..", "..AAAAAAAAAAAA..", "....DHGFEDC.....", "...AAAAAAAAA....", "....DHGFEDC.....", "...AAAAAAAAA....", "..AHGGFFEEDDCA.."); g.save("item/spring_heels");
        g = new Img(16, 16, 96); g.art(0, 0, p,
            "................", "0000000000000000", "0776655555554430", "06aaacaaacaaac30", "06TTacZZacaaac30", "06SSacZZacWWac30", "06SSacYYacVVac30", "05ffffffffffff30", "05aaacaaacaaac20", "05aaacTTacZZac20", "05XYacSSacYYac20", "05XXacRRacYYac20", "0443333333322220", "0000000000000000", ".0a0........0a0.", "................"); g.save("item/sorting_rack");
        g = new Img(16, 16, 97); g.art(0, 0, p,
            "..T...SS...T....", ".T...STUS...T...", ".T...SSTS...T...", "..T...RR...T....", "......nl........", "...iiinliii.....", "...onmnlmlk.....", "...iiinliii.....", "......nl........", ".iiiiinliiiii...", ".onnmmnlmmllk...", ".iiiiinliiiii...", "......nl........", "....000000......", "...07665430.....", "...00000000....."); g.save("item/link_antenna");
        g = new Img(16, 16, 98); g.art(0, 0, p,
            "..........00.00.", ".........065064.", "........00540540", ".......065005500", ".......065555540", "........0554440.", "......D.055440..", ".....D65.0000...", "..D.D6.5D.......", "..5D6..D5.......", ".D65..D.........", "D6.5.D6.........", "000065..........", "0765005.........", "0654.0..........", "0000............"); g.save("item/extendo_arms");
        // a belt with three lanterns, a pearl on a ring of brass, a case with rivets and the same half done, a pouch with a pearl for a clasp
        int[] glow = {0xcf7417, 0xf7ab3a, 0xffd980, 0xfff8d6}, ender = {0x06201d, 0x0f3d37, 0x1c6156, 0x348d7c}, pearl = {0x2aa884, 0x5fdfb4, 0xaef7de, 0xf0fff9}, sturdy = {0x0e0c13, 0x1e1b27, 0x292534, 0x353043, 0x423c53, 0x514a65, 0x625b78, 0x77708d};
        for (int i = 0; i < 4; i++) { p.put("!@#$".charAt(i), glow[i]); p.put("%&*(".charAt(i), ender[i]); p.put("<>?/".charAt(i), pearl[i]); }
        for (int i = 0; i < 8; i++) p.put("[]{}~^:;".charAt(i), sturdy[i]);
        g = new Img(16, 16, 99); g.art(0, 0, p,
            "................", "................", "qqqqqq0000qqqqqq", "quutts0750tttusq", "qtssrr0540srssrq", "qqqqqq0000qqqqqq", "..0....00....0..", ".iii..iiii..iii.", ".onl..onml..onl.", ".@#!..@$#!..@#!.", ".#$@..#$$@..#$@.", ".@#!..@$#!..@#!.", ".nmk..@##!..nmk.", ".iii..nmlk..iii.", "......iiii......", "................"); g.save("item/lamp_belt");
        g = new Img(16, 16, 100); g.art(0, 0, p,
            "......0000......", ".....076650.....", "....0700.650....", "....060..050....", ".....0650540....", "......00000.....", "....%%%%%%......", "...%((**&&%.....", "..%(/?**&&&%....", "..%(?<<>*&&%....", "..%**>//<*&%....", "..%&*<//>&&%....", "..%&&*><*&&%....", "..%%&&&&&&%%....", "...%%&&&&%%.....", "....%%%%%%......"); g.save("item/ender_tether");
        String[] whole = {"................", ".[[[[[[[[[[[[[[.", "[;:::::::::::^~[", "[:65^^^^^^^^65}[", "[:50~~~~~~~~50}[", "[:^~[[[[[[[[~}}[", "[:^[{{]]]]{{[}}[", "[:^[{]07650][}}[", "[:^[{]05430][}}[", "[:^[{{]]]]{{[}}[", "[:^~[[[[[[[[~}}[", "[:65~~~~~~~~65}[", "[^50}}}}}}}}50{[", "[~}}}}}}}}}}}{{[", ".[[[[[[[[[[[[[[.", "................"}, begun = whole.clone();
        g = new Img(16, 16, 101); g.art(0, 0, p, whole); g.save("item/sturdy_casing");
        for (int i = 0; i < 16; i++) begun[i] = begun[i].replaceAll("07650|05430", "]]]]]").replace("65", "^^").replace("50", "~~"); // not riveted yet
        g = new Img(16, 16, 101); g.art(0, 0, p, begun); g.save("item/incomplete_sturdy_casing");
        g = new Img(16, 16, 102); g.art(0, 0, p,
            "................", "......0000......", ".....065540.....", "...%%0%%%%0%%...", "..%((((****&&%..", ".%(**********&%.", ".%(****%%****&%.", ".%***%%/?%%**&%.", ".%%%%*%/><%%%%%.", ".%(**&%%<%&**&%.", ".%(***&%%&***&%.", ".%(**********&%.", ".%***********&%.", ".%&*********&&%.", "..%&&&&&&&&&&%..", "...%%%%%%%%%%..."); g.save("item/ender_pouch");
        // a red handwheel on a pipe, a wheel of boards over water, a rod with a spark, a red box with a handle
        p = letters(); int[] red = {0x4a1210, 0x7a1c16, 0xa92b24, 0xcf4534, 0xe8705a}, water = {0x1f4f9c, 0x3b78cf, 0x7db4ee, 0xd6ecff};
        for (int i = 0; i < red.length; i++) p.put("qrstu".charAt(i), red[i]);
        for (int i = 0; i < 4; i++) p.put("!@#$".charAt(i), water[i]);
        g = new Img(16, 16, 103); g.art(0, 0, p,
            "....qqqqqqqq....", "...qtuuttttsq...", "..qtuqqqqqqtsq..", "..qtqq.qq.qqsq..", "..qtq.qtsq.qsq..", "..qtqqtHGsqqsq..", "..qtuutGFsssrq..", "..qtqqsssrqqrq..", "..qtq.qsrq.qrq..", "..qsqq.qq.qqrq..", "...qssqqqqrrq...", "....qqq65qqq....", "......0640......", "..00..0540..00..", ".06555555554430.", "..00000000000..."); g.save("item/throttle_valve");
        g = new Img(16, 16, 104); g.art(0, 0, p,
            "......aaaa......", "..aa..ahga..aa..", ".ahga.agfa.agga.", ".aggfaiiiiafffa.", "..affionnmifea..", "...aionaamnia...", "aaaiona55amniaaa", "ahgimna65amnifea", "aggimma54amnifea", "aaaimmaaaamliaaa", "...aimmaamlia...", "..affimmmliefa..", "!affeaiiiiaeeda!", "@#ea!@aeea!@ea#@", "!@@##$@aa@#$@@@!", ".!!!@@@!!@@@!!!."); g.save("item/little_water_wheel");
        p.put('*', 0xfff6b8); p.put('&', 0xffd94f);
        g = new Img(16, 16, 105); g.art(0, 0, p,
            "..........&&*&..", "....iiii.&*&....", "....ioni&*&.....", "....inmi*&&&&...", "....imli.&**&...", "....iiii.&*&....", ".....ni.&*&.....", ".....ni.*&......", ".....ni&&.......", ".....ni.........", ".....ni.........", ".....ni.........", "....0000........", "...075430.......", "...065430.......", "...000000......."); g.save("item/lightning_rod");
        g = new Img(16, 16, 106); g.art(0, 0, p,
            "................", "....AAAAAAAA....", "...AHGFFFFEDA...", "...AGAAAAAAEA...", "...AFA....ADA...", "0000000000000000", "076uuuutttttt650", "066uttttttsss540", "0qqqqqAHGAqqqqq0", "0qqqqqAFEAqqqqq0", "05tttsAAAAsssr40", "05ttssssssssrr40", "05tssssssssrrr30", "05ssssssssrrrr30", "0544444444333330", "0000000000000000"); g.save("item/crew_toolbox");
        // a coil of steel, a copper boiler with a chimney, two fires behind a door, a press with a screw, a hatch with its lid up
        p.put('!', 0xffd75a); p.put('@', 0xff9a2e); p.put('#', 0xe0561c); p.put('%', 0xfff3b0); p.put('*', 0x2a100c);
        g = new Img(16, 16, 107); g.art(0, 0, p,
            "................", ".....AAAAAA.....", "...AAHGGGGFAA...", "..AHGFEEEEFGFA..", "..AGEBBBBBBEGFA.", ".AGFB.AAAA.BEFA.", ".AGEBAHGGFA.BFA.", ".AFEBAFDEEA.BEA.", ".AFEBAEDEDA.BEA.", ".AFEB.ADDDA.BEA.", ".AEEBA.AAA.BEDA.", "..ADEBA...ABEDA.", "..AADEEBBBBDDAA.", "....AADDDDDDAAA.", "......AAAA..AEFA", "..............AA"); g.save("item/mainspring");
        g = new Img(16, 16, 108); g.art(0, 0, p,
            "......iiii......", "......inli......", "......inli......", "....iiiiiiii....", "...ionnmmlkji...", "..ionnnmmllkji..", "..000000000000..", "..067766555430..", "..000000000000..", "..ionnmmmllkji..", "..ionnAAAAlkji..", "..ionA@!!@Akji..", "..ionA#@@#Akji..", "..iinAAAAAAjii..", "...AA......AA...", "...AA......AA..."); g.save("item/little_boiler");
        g = new Img(16, 16, 109); g.art(0, 0, p,
            "................", ".AAAAAAAAAAAAAA.", ".AHGGGGGFFFFFEA.", ".AGAAAAAAAAAAEA.", ".AGA**A**A**AEA.", ".AGA**A#*A**AEA.", ".AGA*#A@#A#*AEA.", ".AFA#@A!@A@#ADA.", ".AFA@!A%!A!@ADA.", ".AFA@%A%%A%@ADA.", ".AFAAAAAAAAAADA.", ".AFFFFEEEEDDDDA.", ".AAAAAAAAAAAAAA.", "..AHGFFFEEEDCA..", "..AAAAAAAAAAAA..", "................"); g.save("item/belly_furnace");
        g = new Img(16, 16, 110); g.art(0, 0, p,
            "................", ".00000000000000.", ".07666655555540.", ".06000000000040.", ".060********040.", ".060!!!!!!@*040.", ".060*****#@*040.", ".050*@!!!!!*030.", ".050*@#*****030.", ".050*!!!!!!!030.", ".05000000000030.", ".05555444433330.", ".00000000000000.", "..076655554430..", "..000000000000..", "................"); g.save("item/precision_belly_furnace");
        g = new Img(16, 16, 111); g.art(0, 0, p,
            "...AAAAAAAAAA...", "...AHGGFFEEDA...", "...AAAAAAAAAA...", "......0650......", "......0540......", "......0650......", "..000000000000..", "..076665555430..", "..000000000000..", "....AHGFFEDA....", "....AAAAAAAA....", "....ipnnmlki....", "....iiiiiiii....", ".AAAAAAAAAAAAAA.", ".AHGGGFFFFEEEDA.", ".AAAAAAAAAAAAAA."); g.save("item/hand_press");
        g = new Img(16, 16, 112); g.art(0, 0, p,
            "..........0000..", ".......0007650..", "....00076665540.", ".00076666555540.", ".07666655554430.", ".0666555544300..", "..0555443000....", "..05443000......", "..0000..........", ".AAAAAAAAAAAAAA.", ".AHGGGGFFFFFEEA.", ".AG**********EA.", ".AF**********DA.", ".AE**********DA.", ".AEEEEDDDDDCCCA.", ".AAAAAAAAAAAAAA."); g.save("item/scrap_hatch");
        // two flanged wheels on a rail, a red parasol, a small round shield, bellows with a breath of wind, a cat of tin
        p = letters(); for (int i = 0; i < red.length; i++) p.put("qrstu".charAt(i), red[i]);
        p.put('!', 0xf0eee9); p.put('@', 0xd9d5cc); p.put('#', 0xa39d93); p.put('$', 0x9fd8ec); p.put('%', 0xdff3f8); p.put('&', 0x5c9fc0); p.put('*', 0x2b2f35); p.put('+', 0x5c646c); p.put('-', 0x8a949c); p.put('=', 0xb4bec5); p.put('_', 0xdde4e8); p.put('/', 0x6b4a33); p.put(':', 0x8f6a4a); p.put(';', 0x3f2a1c);
        g = new Img(16, 16, 113); g.art(0, 0, p,
            "................", "................", "..000000000000..", ".06665555444430.", ".00000000000000.", "..AAAA....AAAA..", ".AHGGFA..AHGGFA.", "AHG00FEAAHG00FEA", "AGF65EEAAGF65EEA", "AGF54EDAAGF54EDA", "AFE00DDAAFE00DDA", ".AEEDDA..AEEDDA.", "..AAAA....AAAA..", "AAAAAAAAAAAAAAAA", "HGGFFFFFFEEEEEDD", ".aga..afa..aea.."); g.save("item/rail_rollers");
        g = new Img(16, 16, 114); g.art(0, 0, p,
            ".......00.......", ".....qqttqq.....", "...qq!uutt@qq...", "..qt!!uttt@@sq..", ".qtt!!uttt@@ssq.", ".qtt!!uttt@@ssq.", "qttt!uutts@@sssq", "qqqq##qqqq##qqqq", "q..q..ahga..q..q", "......agfa......", "......agfa......", "......agfa......", "......agea......", "......agea..aa..", "......agfaaaea..", ".......affeea..."); g.save("item/drop_parasol");
        g = new Img(16, 16, 115); disc(g, 8, 8, 0, 7.4, IRON, 5, 0); disc(g, 8, 8, 0, 5.9, WOOD, 5, 0);
        for (int y = 3; y < 14; y++) for (int x : new int[] {5, 10}) if (Math.hypot(x + .5 - 8, y + .5 - 8) < 5.6) g.px(x, y, WOOD[1]);
        disc(g, 8, 8, 0, 2.4, BRASS, 5, 0); g.px(7, 7, BRASS[7]); for (int[] r : new int[][] {{7, 1}, {14, 7}, {8, 14}, {1, 8}, {3, 3}, {12, 12}}) g.px(r[0], r[1], IRON[7]);
        g.save("item/wrist_shield");
        g = new Img(16, 16, 116); g.art(0, 0, p,
            "..........%.....", ".%%..%..%%.%....", "%..%%.%%...%....", ".........%%.....", ".......00...$$..", "..%$..0650.$..$.", ".$..$$0650..$$..", ".....000000.....", "....ahggffea....", "....;;;;;;;;....", "...:://////;;...", "....;;;;;;;;....", "...:://////;;...", "....;;;;;;;;....", "....ahgffeea....", "...aaaaaaaaaa..."); g.save("item/breeze_bellows");
        g = new Img(16, 16, 117); g.art(0, 0, p,
            "..**....**......", ".*_=*..*=-*.....", ".*==****=-*.....", ".*_=======-*....", ".*=00==00=-*..**", ".*=06==06=-*.*=*", ".*===**===-*.*-*", "..*=====--*..*-*", "..*qqqqqqq*..*-*", ".*_=s06s=--*.*-*", ".*=====---+**-*.", ".*====----+*-+*.", ".*=-==-----+-*..", ".*=-*=--*-++**..", ".*=-*=-*--+*....", "..********.*...."); g.save("item/tin_cat");
        g = new Img(16, 16, 118); g.art(0, 0, p, // the better magnet: of brass, with glowing ends
            "................", ".....00iiii.....", "...0057ionm00...", "..05775ionm550..", ".057533innm3330.", ".057300iiii0330.", ".07530....05330.", ".05530....05330.", "iiiiiii..iiiiiii", "ioonnmi..ioonnmi", "iiiiiii..iiiiiii", ".05530....05330.", ".*****....*****.", ".*%$$*....*%$$*.", ".*%$$*....*$$$*.", ".*****....*****."); g.save("item/precision_magnet_coil");
        g = new Img(16, 16, 119); g.art(0, 0, p, // the better arm: with glowing coils and a cog at the shoulder
            ".........00.00..", "........065065..", ".....00.064064..", "....0650064064..", "....065006555400", ".....06555554460", ".....0555554440.", "......0555440...", ".....0000000....", "....*%%%$&*.....", "...*00000*......", "..*%%%$&*.......", ".0000000........", "0665430.........", "0554330.........", ".00000.........."); g.art(9, 9, p, "...00..", ".007500", ".06**50", "005**40", ".044430", "..00.0."); g.save("item/precision_throwing_arm");

        // the better ones of five old ones: what they were, in gold, and with a cog of their own
        p.put('n', 0x1c2440); p.put('o', 0x2c3a66); p.put('p', 0x44568f); p.put('v', 0xfff3c0); p.put('w', 0xe8cf7a);
        g = new Img(16, 16, 120); g.art(0, 0, p,
            "...;;......;;...", "..;:;......;:;..", ".00000000000000.", ".07766555544430.", ".00000000000000.", ".0hgghgghgghgg0.", ".0gffgffgffgff0.", ".00000000000000.", ".07766555544430.", ".00000000000000.", ".0gffgffgffgff0.", ".0ccccccccccff0.", ".0bbbbbbbbbbbb0.", ".00000000000000.", "..;;;....;;;....", "................"); cog(g, p, 10, 10); g.save("item/precision_cargo_frame");
        g = again("ender_pouch"); g.art(1, 2, p, "...00000000...", ".007666555400.", "00000000000000"); cog(g, p, 10, 10); g.save("item/precision_ender_pouch");
        g = again("signal_whistle"); g.art(9, 2, p, "..00...", ".0650..", "0000000", "0766430", ".0654..", ".0AA3..", ".0A43..", ".0654..", ".0654..", "0000000", ".0543..", "..00..."); cog(g, p, 10, 10); g.save("item/precision_signal_whistle");
        g = again("duty_roster"); g.art(3, 4, p, "0000000", "0oovoo0", "0ovwoo0", "0vwooo0", "0vwoov0", "0ovwwo0", "0pppop0", "0oopoo0", "0000000"); cog(g, p, 10, 10); g.save("item/precision_duty_roster");
        g = again("pocket_jukebox"); g.art(1, 10, p, ".0000000000000.", ".0766665555440.", ".0............0", ".0............0", ".0............0", ".0000000000000."); cog(g, p, 10, 10); g.save("item/precision_pocket_jukebox");
    }

    /** What is painted already, to go on from there. */
    static Img again(String item) throws IOException { Img g = new Img(16, 16, 1); g.b.setData(toArgb(ImageIO.read(new File(RES + "textures/item/" + item + ".png"))).getRaster()); return g; }
    static BufferedImage toArgb(BufferedImage b) { BufferedImage a = new BufferedImage(b.getWidth(), b.getHeight(), BufferedImage.TYPE_INT_ARGB); a.getGraphics().drawImage(b, 0, 0, null); return a; }
    /** The cog that says: this one has a Precision Mechanism in it. */
    static void cog(Img g, Map<Character, Integer> p, int x, int y) { g.art(x, y, p, "...00.", ".00750", "006**5", "05**40", ".04430", "..00..");
    }

    /** The letters for drawings of specialties: 0-7 brass, A-H iron, i-p copper, a-h wood. */
    static Map<Character, Integer> letters() {
        Map<Character, Integer> p = new HashMap<>(); for (int i = 0; i < 8; i++) { p.put((char) ('0' + i), BRASS[i]); p.put((char) ('A' + i), IRON[i]); p.put((char) ('i' + i), COPPER[i]); p.put((char) ('a' + i), WOOD[i]); }
        return p;
    }

    /** what makes a specialist of a guard: a shield, a plate with horns and a whirligig; of a spudslinger: two barrels and a pot of glue */
    static void guardSpecialties() throws IOException {
        Map<Character, Integer> p = letters();
        p.put('!', 0x2f7a35); p.put('@', 0x4fa845); p.put('#', 0x82cf5e); p.put('$', 0xc9f2a0); p.put('%', 0xdff3f2); p.put('&', 0x6f8f94);
        Img g = new Img(16, 16, 71); // bulwark: a round shield with a steel rim, a boss and four rivets
        disc(g, 8, 8, 0, 7.6, IRON, 5, 0); disc(g, 8, 8, 0, 6.1, BRASS, 4, 0); disc(g, 8, 8, 0, 2.6, IRON, 5, 0); g.px(7, 7, 0xe9ecef); for (int[] r : new int[][] {{7, 2}, {13, 7}, {8, 13}, {2, 8}}) { g.px(r[0], r[1], BRASS[7]); g.px(r[0] + (r[0] == 7 ? 1 : r[0] == 8 ? -1 : 0), r[1] + (r[1] == 7 ? 1 : r[1] == 8 ? -1 : 0), BRASS[1]); } g.save("item/bulwark");
        g = new Img(16, 16, 72); g.art(0, 0, p, // ram plate: a breastplate with two steel horns
            ".H............H.", ".GF..........FG.", "..GE........EG..", "..0FD......DF0..", ".0665D0..0D5530.", "0665550110554430", "0654554114443320", ".054445114433220", "..0655441443200.", "..065544144320..", "..055544144320..", "..055444144220..", "...0544414320...", "..001111111100..", "..065555443320..", "...0000000000..."); g.save("item/ram_plate");
        g = new Img(16, 16, 73); // whirligig: four fins round a hub
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 8, dy = y + .5 - 8, d = Math.hypot(dx, dy), a = (Math.atan2(dy, dx) + 2 * Math.PI + d * .11) % (Math.PI / 2); if (d > 7.9 || d < 1.5 || a > (d > 6.6 ? .55 : .75)) continue; g.px(x, y, a < 1.15 / d ? 0xe9ecef : a > .75 - 1.1 / d || d > 6.9 ? IRON[2] : IRON[6]); }
        disc(g, 8, 8, 0, 3, BRASS, 4, 0); g.px(7, 7, BRASS[7]); g.px(8, 8, BRASS[1]); g.save("item/whirligig");
        for (int k = 0; k < 2; k++) { g = new Img(16, 16, 74 + k); // the barrels, both from the lower left to the upper right
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double along = (x + 15 - y) / 2.0, over = (x - 15 + y) / 2.0; boolean ring = k == 0 && (Math.abs(along - 4) < .8 || Math.abs(along - 11.5) < .8); double half = k == 0 ? ring ? 2.4 : 1.7 : along < 7 ? 1.6 : along > 12.4 ? 5 : 1.6 + (along - 7) * .62; if (along < .9 || along > 14.1 || Math.abs(over) > half) { if (k == 0 && along > 5 && along < 10.2 && over < -2.3 && over > -4.1) g.px(x, y, along > 9.1 ? 0x8fcfe2 : along < 5.8 ? IRON[1] : over < -3.2 ? IRON[6] : IRON[3]); continue; }
                int[] m = k == 0 ? ring ? COPPER : BRASS : along > 12.4 ? COPPER : along < 3 ? BRASS : ANDESITE; double at = over / half; g.px(x, y, k == 0 && along > 13.2 || k == 1 && along > 13.3 && Math.abs(over) < 3.6 ? 0x1a120c : Math.abs(at) > .86 && k == 0 ? m[0] : m[at < -.55 ? 6 : at < 0 ? 5 : at < .5 ? 4 : 2]); }
            g.save(k == 0 ? "item/long_barrel" : "item/wide_barrel"); }
        g = new Img(16, 16, 76); g.art(0, 0, p, // glue pot: a jar with a brush in it
            "...........hg...", "..........hgf...", ".........hgf....", "...000000gf000..", "...07665gf5430..", "...00000000000..", "..&%##@@@@@@!&..", ".&%$##@@@@@@!!&.", ".&%$#@@@@@@@!!&.", ".&%##@@@@@@@!!&.", ".&%#@@@@@@@!!!&.", ".&#@@@@@@@@!!!&.", ".&#@@@@@@@!!!!&.", "..&@@@@@!!!!!&..", "...&&&&&&&&&&...", "................"); g.save("item/glue_pot");
    }

    /** what makes a specialist on a farm, on a building site or underground */
    static void digSpecialties() throws IOException {
        Map<Character, Integer> p = letters();
        Object[] more = {'w', 0x946c2b, 'x', 0xc49847, 'y', 0xe5c174, 'R', 0xa92b24, 'S', 0xe56f5a, 'r', 0x6f1713, 'T', 0x1a120c, 'X', 0xdff3f2, 'Y', 0x9dc0c4, 'Z', 0x6f8f94, 'u', 0x3b2415, 'v', 0x5d3d24, 'V', 0x7d5635, '*', 0xffffff, '(', 0x6b3fa0, ')', 0x9a5cc6, '{', 0xcfa0f3};
        for (int i = 0; i < more.length; i += 2) p.put((Character) more[i], (Integer) more[i + 1]);
        Img g = new Img(16, 16, 91); g.art(0, 0, p, // folding crane: a jib on a brass winch, with a rope and a hook
            "...........000..", ".........006650.", ".......0066550x.", ".....00665500.w.", "...00665500...x.", "..0665500.....w.", "..06550.......x.", "..0000AA......w.", "..AGAAFEA....AGA", "..AGA.AFEA...AGA", "..AGA..AFA.A..GA", "..AGA...AA.AG.GA", ".000000.....AGA.", "076665430....A..", "065554320.......", "000000000......."); g.save("item/folding_crane");
        g = new Img(16, 16, 92); g.art(0, 0, p, // earth scoop: a digger's bucket with teeth, full of earth
            ".............AA.", "............AHGA", "...........AGFA.", "..........AHFA..", "....VvV..AGFA...", "..VvVuvVvAFA....", ".vVuvVvuVvA.....", "AAAAAAAAAAAAA...", "AHHGGGFFFFEEA...", "AHGAFFFFEEADA...", ".AGFFFFEEEDA....", ".AGFFFEEEDDA....", "..AGFFEEDDA.....", "..AAAAAAAAA.....", "..AGA.AFA.AEA...", "...A...A...A...."); g.save("item/earth_scoop");
        g = new Img(16, 16, 93); // treasure compass: copper, with an amethyst for a needle
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 8, dy = y + .5 - 8.6, d = Math.hypot(dx, dy); if (d > 7.1) continue;
            int lit = dx + dy < -4 ? 2 : dx + dy > 4 ? -2 : 0; g.px(x, y, d > 6.3 ? COPPER[0] : d > 4.9 ? COPPER[4 + lit] : d > 4.1 ? COPPER[1] : 0xe9ddc0 - (dx + dy < -3 ? 0x1a1a1a : 0)); }
        g.art(3, 4, p, ".....T....", "........{.", ".......{).", "......{)..", "T....){..T", "....A)....", "...AG.....", "..GA......", "..........", ".....T...."); g.art(6, 0, p, ".00.", "0650"); g.save("item/treasure_compass");
        g = new Img(16, 16, 94); g.art(0, 0, p, // jackhammer: two grips, a copper casing and a chisel
            ".0000000000000..", "0766555554443 0.".replace(' ', '2'), ".0000iiiii0000..", "....ipnmlji.....", "....iiiiiii.....", "....0766540.....", "....0655430.....", "....0000000.....", "....ionmlki.....", "....ionmlki.....", "....iinmkii.....", ".....AAAAA......", "......AHEA......", "......AGEA......", "......AFDA......", ".......AA......."); g.save("item/jackhammer");
        g = new Img(16, 16, 95); // wrecking ball: iron on a chain
        for (int i = 0; i < 7; i++) { g.px(i + 1, i, 0x23262b); g.px(i, i + 1, 0x23262b); g.px(i, i, i % 3 == 2 ? 0x454b53 : i % 3 == 0 ? 0xaab2bb : 0x7f8791); if (i % 3 != 2) { g.px(i + 1, i, 0x7f8791); g.px(i + 2, i, 0x23262b); } }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 10.2, dy = y + .5 - 10.2, d = Math.hypot(dx, dy); if (d > 5.7) continue; double l = Math.hypot(dx + 2, dy + 2);
            g.px(x, y, d > 4.9 ? 0x23262b : l < 1.1 ? 0xaab2bb : l < 2.6 ? 0x7f8791 : l < 4.6 ? 0x5f666f : 0x454b53); } g.art(6, 6, p, "AAA", "AHA", "AAA"); g.save("item/wrecking_ball");
        g = new Img(16, 16, 96); g.art(0, 0, p, // pry bar: red, with a bent claw
            "..........AAA...", ".........AHGFA..", "........AGFAFEA.", "........AFA.AEA.", ".......rSRr..A..", "......rSRr......", "......rSRr......", ".....rSRr.......", ".....rSRr.......", "....rSRr........", "...rSRr.........", "...rSRr.........", "..rSRr..........", ".AGFA...........", "AHFA............", "AAA............."); g.save("item/pry_bar");
        g = new Img(16, 16, 97); g.art(0, 0, p, // mason's chisel, crossed with a wooden mallet
            "....aaaa........", "...ahhgfa....AA.", "..ahggffea..AHFA", ".ahggffeea.AGFA.", ".aggffeeaaAGFA..", "..affeeaafGFA...", "...aeea.aGFA....", "....aa.AGFAga...", "......0650.aga..", ".....0650...aga.", "....ahfa.....afa", "...ahfa.......aa", "..ahfa..........", ".ahfa...........", ".afa............", "..a............."); g.save("item/mason_chisel");
    }

    static void farmSpecialties() throws IOException {
        Map<Character, Integer> p = letters(); int[] rope = {0x5d4a2c, 0x77603a, 0x8f7548, 0xa68a57, 0xbb9f68, 0xcdb37c, 0xddc693, 0xebd9ae};
        Object[] more = {'q', 0x5f4216, 'w', 0x946c2b, 'x', 0xc49847, 'y', 0xe5c174, 'I', 0x33190b, 'J', 0x55301a, 'K', 0x7a4a26, 'L', 0x99643a, 'M', 0xb8854f, 'W', 0xffffff, 'V', 0xe7e4dd, 'U', 0xb2ada3, 'X', 0xdff3f2, 'Y', 0x9dc0c4, 'Z', 0x6f8f94, 'N', 0x305823, 'O', 0x4f8837, 'P', 0x79b458, 'Q', 0xb5db95, 'R', 0xa92b24, 'S', 0xe56f5a, 'T', 0x1a120c, '*', 0xe9ecef};
        for (int i = 0; i < more.length; i += 2) p.put((Character) more[i], (Integer) more[i + 1]);
        Img g = new Img(16, 16, 81); g.art(0, 0, p, // seed drill: a brass hopper full of seeds, with a spout
            "....yPyxyPyy....", "..xyPyyxPyyyPx..", ".00000000000000.", "0766666555554430", ".00000000000000.", "..065555544320..", "..065555444320..", "...0655444320...", "....06544320....", ".....000000.....", "......AHFA......", "......AGEA......", "......AGDA......", "......AAAA..y...", ".....y..P.......", "..P....y....P..."); g.save("item/seed_drill");
        g = new Img(16, 16, 82); g.art(0, 0, p, // compost drum: a lying barrel with a hatch, on two feet
            "................", "...AAaaaaaaAA...", "..AGFahhhhgAGFA.", ".aAGEgggggfAGEAa", ".ahAFaaaaaaAFAga", "agfAFaQPPOaAFAfa", "ahgAFaPPONaAFAfa", "ahgAFaPONOaAFAea", "aggAFaPOONaAFAea", "agfAFaaaaaaAFAea", ".afAEffeeeeAEAda", ".aeAEeeeedddEAa.", "..aADddddccDAa..", "...AAaaaaaaAA...", "..0430....0430..", "..0000....0000.."); g.save("item/compost_drum");
        g = new Img(16, 16, 83); g.art(0, 0, p, // wicker basket: mushrooms under its handle
            ".....wwwwww.....", "...wwyyyyxxww...", "..wyxwwwwwwxxw..", "..wxw..RR..wxw..", ".wxwRSSSRRR.wxw.", ".wxwRSWRRSR.wxw.", ".wxwRRRRRRJLMLJ.", ".wxwJVVVUJLMMKKJ", "qqqqqqqqqqqqqqqq", "qyyxyyxyyxyyxxwq", ".qwxxwxxwxxwxwq.", ".qyxyyxyyxyyxwq.", ".qxwxxwxxwxxwwq.", "..qyyxyyxyyxwq..", "..qxxwxxwxxwwq..", "...qqqqqqqqqq..."); g.save("item/wicker_basket");
        g = new Img(16, 16, 84); g.art(0, 0, p, // feeding bottle: milk, with a teat and a copper cap
            ".......JJ.......", "......JMLJ......", "......JMLJ......", ".....iMLLKi.....", "....ipnmmlji....", "....ionmlkji....", ".....iiiiii.....", ".....ZXYYYZ.....", "....ZXWWVVYZ....", "....ZXWWVVUZ....", "....ZXWZZZUZ....", "....ZXWVVVUZ....", "....ZXWWZZUZ....", "....ZXWVVVUZ....", "....ZYVVVUUZ....", ".....ZZZZZZ....."); g.save("item/feeding_bottle");
        g = new Img(16, 16, 85); g.art(0, 0, p, // hand bell: copper, with a wooden handle
            ".......aa.......", "......ahga......", "......agfa......", "......agfa......", "......agea......", "......0650......", ".....ipnlji.....", "....ipnmmlki....", "....ionmmlki....", "....ionmmlki....", "...ipnnmmllji...", "...ionmmmllji...", "..ipnnmmmllkji..", ".ippponnmmllkji.", ".iiiiiii0iiiiii.", ".......0650....."); g.save("item/hand_bell");
        g = new Img(16, 16, 86); // lasso: a coil of rope and the loop at its end
        for (int k = 0; k < 2; k++) for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - (k == 0 ? 10.6 : 6.4), dy = y + .5 - (k == 0 ? 5 : 9.6), d = Math.hypot(dx, dy), in = k == 0 ? 3 : 2.6, out = k == 0 ? 4.9 : 6.4; if (d < in || d > out) continue;
            boolean edge = d < in + .5 || d > out - .6; int twist = (int) Math.floor((Math.atan2(dy, dx) * (k == 0 ? 3.2 : 4) + d * .9) % 2 + 2) % 2, strand = k == 1 && Math.abs(d - 4.5) < .45 ? 2 : 0; g.px(x, y, edge || strand > 0 ? rope[dx + dy < 0 ? 1 : 0] : rope[Math.max(1, (dx + dy < -2 ? 6 : dx + dy > 3 ? 3 : 5) - twist)]); }
        g.art(10, 8, p, "IJJI", "JMLJ", "JLKJ", "IJJI"); g.save("item/lasso");
        g = new Img(16, 16, 87); // fishing net: a hoop with a mesh, on a stick
        for (int i = 0; i < 7; i++) { g.px(i, 15 - i, WOOD[6]); g.px(i + 1, 15 - i, WOOD[3]); g.px(i, 14 - i, WOOD[0]); }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 9.9, dy = y + .5 - 6.1, d = Math.hypot(dx, dy); if (d < 4.9) { boolean a = Math.floorMod(x + y, 3) == 0, b = Math.floorMod(x - y, 3) == 0; if (a || b) g.px(x, y, a && b ? 0xffffff : a ? 0xd9d5cc : 0xb2ada3); } }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 9.9, dy = y + .5 - 6.1, d = Math.hypot(dx, dy); if (d >= 4.9 && d < 6.2) g.px(x, y, COPPER[dx + dy < -4 ? 6 : dx + dy < 2 ? 4 : 2]); } g.save("item/fishing_net");
        g = new Img(16, 16, 88); g.art(0, 0, p, // salvage hook: three steel claws on a chain
            ".......AA.......", "......A..A......", "......A..A......", ".......AA.......", "......AHFA......", "......AGEA......", "A.....AGEA.....A", "HA....AGEA....AG", "AGA...AGEA...AGA", ".AFA..AGEA..AFA.", ".AGFA.AGEA.AFEA.", "..AGFAAGEAAFEA..", "...AGFFGFFFEA...", "....AAEFEDAA....", "......AEEA......", ".......AA......."); g.save("item/salvage_hook");
        g = new Img(16, 16, 89); g.art(0, 0, p, // log tongs: two bent arms on a pin, with a log between them
            ".AA..........AA.", "AHGA........AGFA", "AGFA........AFEA", ".AGFA......AFEA.", "..AGFA....AFEA..", "...AGFA..AFEA...", "....AGF0000A....", ".....A076530....", "....AFE5540GA...", "...AFEA000AGFA..", "..AFEA.aaaaAGFA.", "..AGEAahyyhaGFA.", "..AGFahywwyhaEA.", "...AGAhywwyhAA..", "....AaahyyhaA...", "......aaaaaa...."); g.save("item/log_tongs");
    }

    /** what makes a specialist in upkeep and at machines */
    static void machineSpecialties() throws IOException {
        Map<Character, Integer> p = letters();
        p.put('!', 0xa92b24); p.put('@', 0xd5503f); p.put('#', 0x6e1916); p.put('$', 0xf0eee9); p.put('%', 0xd9d5cc); p.put('&', 0xb2ada3); p.put('*', 0x1f2024); p.put('+', 0x34363d); p.put('(', 0x25427a); p.put(')', 0x3d6cb8); p.put('[', 0x6a9ddf); p.put(']', 0xb0d1f4); p.put('<', 0xffc45a); p.put('>', 0xe89023); p.put('~', 0xdff3f2); p.put('^', 0x8fb6bb); p.put('"', 0x4f8837); p.put(':', 0x77603a); p.put(';', 0xbb9f68);
        Img g = new Img(16, 16, 81); // pantograph: folding arms with a brass pin where they cross
        int[][] beams = {{1, 4, 8, 11}, {1, 11, 8, 4}, {7, 4, 14, 11}, {7, 11, 14, 4}};
        for (int k : new int[] {0, 2, 1, 3}) for (int t = 0; t <= 40; t++) { int[] b = beams[k]; double x = b[0] + (b[2] - b[0]) * t / 40.0, y = b[1] + (b[3] - b[1]) * t / 40.0; int i = (int) Math.round(x), j = (int) Math.round(y); g.px(i, j - 1, IRON[6]); g.px(i, j, IRON[4]); g.px(i, j + 1, IRON[1]); }
        for (int[] q : new int[][] {{4, 7}, {11, 7}, {7, 4}, {7, 11}, {1, 4}, {1, 11}, {14, 4}, {14, 11}}) { g.px(q[0], q[1], BRASS[6]); g.px(q[0] + 1 > 15 ? q[0] : q[0] + 1, q[1], BRASS[3]); g.px(q[0], q[1] + 1, BRASS[2]); }
        g.art(13, 12, p, "ed", "+.", "*."); g.save("item/pantograph");
        g = new Img(16, 16, 82); g.art(0, 0, p, // signal book: red, with a lamp of redstone on it
            "................", "..##########....", ".#@@@@@@@@@@#...", ".#@!!!!!!!!!#&..", ".#@!!7665!!!#$..", ".#@!7@@!!4!!#$..", ".#@!6@<@!3!!#$..", ".#@!6@@!!3!!#$..", ".#@!5!!!!2!!#$..", ".#@!!4332!!!#$..", ".#@!!!!!!!!!#$..", ".#@!$$%$%$!!#$..", ".#@!!!!!!!!!#$..", ".##########%$&..", "..&$$%$$$%$$&...", "...##########..."); g.save("item/signal_book");
        g = new Img(16, 16, 83); // load gauge: a dial with a green and a red end, on a strap
        for (int y = 5; y < 11; y++) { for (int x : new int[] {0, 1, 14, 15}) g.px(x, y, LEATHER[y == 5 ? 3 : y == 10 ? 1 : 2]); }
        disc(g, 8, 8, 0, 7, BRASS, 5, 0); disc(g, 8, 8, 0, 5.4, new int[] {0x9a958c, 0xb2ada3, 0xc8c3b9, 0xd9d5cc, 0xe7e4dd, 0xf0eee9, 0xf8f7f4, 0xffffff}, 5, 0);
        g.art(3, 3, p, "..\"\"\"!!..", ".\"......!.", "\".......*!", "\"......*.!", "......*...", "....++....", "....++...."); g.save("item/load_gauge");
        g = new Img(16, 16, 84); g.art(0, 0, p, // racing crank: a handle with a red grip, and a dial where it is fixed
            "..........##....", ".........#@!#...", ".........#@!#...", ".........#@!#...", ".........#@!#...", ".......AAGFEA...", "......AGFFEEA...", ".....AGFEEAA....", "..000AFEEA......", ".0766EEA0.......", "07$$%%E30.......", "06$*$%%20.......", "06%$*%&20.......", "05%%%&&10.......", ".053221 0.......".replace(" ", ""), "..00000........."); g.save("item/racing_crank");
        g = new Img(16, 16, 85); // flywheel hub: a heavy rim, four spokes, a steel shaft
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 8, dy = y + .5 - 8, d = Math.hypot(dx, dy); if (d > 5.1 || d < 2 || Math.abs(Math.abs(dx) - Math.abs(dy)) > 1.1) continue; g.px(x, y, dx * dy < 0 ? BRASS[dy < 0 ? 5 : 3] : BRASS[dx < 0 ? 6 : 2]); }
        disc(g, 8, 8, 4.9, 7.7, BRASS, 4, 0); disc(g, 8, 8, 0, 2.6, IRON, 5, 0); g.px(7, 7, 0xffffff); g.save("item/flywheel_hub");
        g = new Img(16, 16, 86); // fire tongs: two legs that cross at a pin, leather round the handles, and a live coal between the jaws
        double[][][] legs = {{{1.5, 9}, {5, 9.5}, {11, 2}, {13, 3}}, {{7, 14.5}, {6.5, 11}, {13.5, 5}, {13, 3}}};
        for (double[][] l : legs) for (int part = 0; part < 2; part++) for (int t = 0; t <= 30; t++) { double x = l[part][0] + (l[part + 1][0] - l[part][0]) * t / 30, y = l[part][1] + (l[part + 1][1] - l[part][1]) * t / 30; int a = (int) Math.round(x), b = (int) Math.round(y); int[] m = part == 0 ? LEATHER : IRON; g.px(a, b, m[part == 0 ? 3 : 6]); g.px(a, b + 1, m[part == 0 ? 1 : 3]); g.px(a + 1, b + 1, m[part == 0 ? 0 : 1]); }
        g.art(11, 1, p, ".><.", ">@<>", "!@@>", ".!!."); g.px(6, 9, BRASS[7]); g.px(7, 9, BRASS[5]); g.px(6, 10, BRASS[4]); g.px(7, 10, BRASS[2]); g.save("item/fire_tongs");
        g = new Img(16, 16, 87); g.art(0, 0, p, // thermometer: a glass tube on a copper plate
            "......jjj.......", ".....jpokj......", "....jo^~^kj.....", "....jn~*~kj.....", "....jn~.~kj.....".replace(".~k", "^~k"), "....jn~@~kj.....", "....jn~@~kj.....", "....jn~@~kj.....", "....jn~@~kj.....", "....jn~@~kj.....", "....jn~@~kj.....", "...jn^@@@^kj....", "...jn@$@!!kj....", "...jn@@!!#kj....", "....jl!!#kj.....", ".....jjjjj......"); g.save("item/thermometer");
        g = new Img(16, 16, 88); g.art(0, 0, p, // tally board: slate in a wooden frame, with four strokes and one across
            ".....00000......", ".bbbb07650bbbbb.", "bfedd04430dedec.", "be++++000++++dc.", "be+**********db.", "be*$*$*$*$***dc.", "be*$*$*$%%***db.", "be*$*$%%*$***dc.", "be*%%%*$*$***dc.", "be%$*$*$*$***db.", "be***********dc.", "be*$*$*******db.", "be*$*$****@**dc.", "be***********dc.", "bdcdcccdccdccbb.", ".bbbbbbbbbbbbb.."); g.save("item/tally_board");
        g = new Img(16, 16, 89); g.art(0, 0, p, // blueprint roll: one corner unrolled, tied in the middle
            "...........(((..", ".........(([)((.", "........([)()($(", ".......([))(($$(", "......([)))()((.", ".....(;:)))(((..", "....([);:)()(...", "...([)));:((....", "..([))))(;(.....", ".([)])))((......", "([)])]))(.......", "([])])(((.......", "()])](((........", "(())((..........", ".((((...........", "................"); g.save("item/blueprint_roll");
        for (int i = 0; i < 5; i++) p.put("qrstu".charAt(i), LEATHER[i]); p.put('v', 0xddc693); p.put('=', 0xa6e05a); p.put('_', 0x2f5a28); p.put('?', 0x52a284); p.put('/', 0x8fd6bb); p.put('\'', 0x2f6e58);
        g = new Img(16, 16, 90); // field winder: a key with two wings on a steel shaft
        disc(g, 4.5, 4.5, 1.7, 4.4, BRASS, 5, 0); disc(g, 11.5, 4.5, 1.7, 4.4, BRASS, 5, 0);
        g.art(5, 2, p, "..00..", ".0760.", "076540", "065430", ".0540.", ".AGEA.", ".AGEA.", ".AFEA.", ".AFEA.", ".AFEA.", "AAFEAA", "AGFEEA", "AFEEDA", "AAAAAA"); g.save("item/field_winder");
        g = new Img(16, 16, 91); g.art(0, 0, p, // rivet gun: a drum of rivets on top
            "................", "................", "................", "...jjjj.........", "..jonnmj........", "..jnmmlj..00....", "AAAAAAAAAA0650..", "AGFFFFFFEA065540", "AFEEEEEEDA0544HA", "AEDDDDDDCA043330", "ABCBBBBBBA0320..", "ceeb.A.A..00....", "cfedbAA.........", "cfedb...........", "ceddb...........", ".cccb..........."); g.save("item/rivet_gun");
        g = new Img(16, 16, 92); g.art(0, 0, p, // rescue hook: on a rope
            "...:::..........", "..:;;;:.........", ".:;:.:;:........", ".:;:..:;:.......", ".:;:...:;:......", "..:;::::;:......", "...:;;;;;:......", "....::::;:......", "......AAGA......", ".....AGEEA...AA.", ".....AFEA...AGA.", ".....AFEA..AGFEA", ".....AFEA...AFA.", ".....AFEEAAAFEA.", "......AFEEEEEA..", ".......AAAAAA..."); g.save("item/rescue_hook");
        g = new Img(16, 16, 93); g.art(0, 0, p, // pump hose: a nozzle on a loop of hose
            "............AAA.", "...........AGFA.", "..........AG000A", "..........A0650A", "........000654A.", ".......06554400.", "......065443200.", ".....06544320...", "..BBB0654320....", ".BCCCB04320.....", "BCDDCCB000......", "BCDBCCCB........", "BCCB.BCCB.......", ".BCCB.BCCB......", "..BCCCCCB.......", "...BBBBB........"); g.save("item/pump_hose");
        g = new Img(16, 16, 94); g.art(0, 0, p, // nugget jar: glass with a copper lid
            "................", "....jjjjjjjj....", "...jonnnnnmlj...", "...jnmmmmmllj...", "....jjjjjjjj....", "...^~......^....", "..^~........^...", "..^~.==.....^...", "..^.=$=\"....^...", "..^.=\"_\"==..^...", "..^==.=\"$=\".^...", "..^=$=\"\"=\"_\"^...", "..^=\"_==.\"=\"^...", "..^\"_=$=\"=\"_^...", "...^^\"\"_\"\"^^....", "....^^^^^^^....."); g.save("item/nugget_jar");
        g = new Img(16, 16, 95); g.art(0, 0, p, // torch quiver: three of them in leather
            "..<>...<>.......", ".<$>..<$>..<>...", ".>>>..>>>.<$>...", "..fe...fe.>>>...", "..fe...fe..fe...", "..fd...fd..fe...", "..fe..qfeqqfdqq.", "..fdqqqqqqqqqquq", "..qqusssssssssrq", "..qusrrrrrrrrrq.", "..qusr000rrrrq..", ".qusrr060rrrrq..", ".qusrr000rrrq...", ".qusrrrrrrrrq...", ".qssrrrrrrrq....", "..qqqqqqqqq....."); g.save("item/torch_quiver");
        g = new Img(16, 16, 96); g.art(0, 0, p, // lantern hook: a bent pole
            "...AAAAAAA......", "..AGGFFFFEA.....", "..AGEAAAAAFA....", "..AFA....AFA....", "..AFA.....AA....", "..feb.....A.....", "..feb....A.A....", "..fdb....AAA....", "..feb...AFEDA...", "..feb..A<<<<>A..", "..fdb..A<$$<>A..", "..feb..A<$<<>A..", "..feb..A<<<>>A..", "..fdb..AAAAAAA..", "..feb...AEDA....", "..ccb..........."); g.save("item/lantern_hook");
        g = new Img(16, 16, 97); g.art(0, 0, p, // bung bag: two corks look out
            "................", "....bbbb........", "...bhgfeb.bbbb..", "...bgffdbbhgfeb.", "...bbbbbbbgffdb.", "....bfedb.bbbbb.", "...qbfedbqbfedb.", "..qqqqqqqqqqqqqq", ".qutttttttttttsq", ".qvqvqvqvqvqvqvq", ".qutttttttttttsq", ".qutttssssssssrq", ".qttssssssssssrq", ".qtsssssssssrrrq", "..qrrrrrrrrrrrq.", "...qqqqqqqqqqq.."); g.save("item/bung_bag");
        g = new Img(16, 16, 98); g.art(0, 0, p, // patina flask: verdigris behind glass
            "......bbbb......", "......bgfb......", "......bfeb......", ".....^~~~^^.....", "......^~.^......", "......^~.^......", ".....^~..^^.....", "....^~....^^....", "...^//////?^....", "..^//?????//^...", "..^/?????''?^...", "..^/????????^...", "..^?/????'''^...", "..^??'???''?^...", "...^??''''?^....", "....^^^^^^^....."); g.save("item/patina_flask");
        g = new Img(16, 16, 99); g.art(0, 0, p, // mason's trowel
            "..........AA....", "........AAHGA...", "......AAHHGGFA..", "....AAHHGGGGFFA.", "..AAHHGGGGGFFEEA", ".AHHGGGGGFFFEEA.", "..AAGGGFFFEEDA..", "....AAFFEEDAA...", "......AAEAA.....", "......AEA.......", "......AEA.......", ".....AEA........", "...0AEA.........", "..bfeb..........", ".bfedb..........", ".beeb..........."); g.save("item/masons_trowel");
        g = new Img(16, 16, 100); g.art(0, 0, p, // pocket anvil: on a belt
            "................", "................", ".AAAAAAAAAAAAAA.", "AHGGGGGGGGGGGFFA", "AFEEEEEEEEEEEDCA", ".AAEDDDDDDDDCAA.", "...AADCCCCBAA...", ".....ADCCBA.....", ".....ADCCBA.....", "...AAEDDCCBAA...", "..AFEEEDDDCCBA..", "..ADCCCCCCCBBA..", "qqqAAAAAAAAAAqqq", "qutttt0650ttttsq", "qsrrrr0430rrrrrq", ".qqqqq0000qqqqq."); g.save("item/pocket_anvil");
        g = new Img(16, 16, 101); g.art(0, 0, p, // scrap hammer
            "...AAAAA........", "..AHGGFEA.......", ".AHGFFEEDA......", ".AGFFEEDDCA.....", ".AFEEDDCCBAA....", "..ADDCCBBAFEA...", "...ACBBAhgAEEA..", "....AAAhgfeADCA.", "......Ahgfe.AAA.", ".........hgfd...", "..........gfed..", "...........fedc.", "............edc.", ".............qrq", ".............qsr", "..............q."); g.save("item/scrap_hammer");
        g = new Img(16, 16, 103); // canal rake: a beam with four prongs on a long stick
        for (int t = 0; t <= 20; t++) { int q = 6 + t * 9 / 20; g.px(q, q - 1 < 0 ? 0 : q, WOOD[5]); g.px(q, Math.min(15, q + 1), WOOD[2]); }
        for (int t = 0; t <= 9; t++) { g.px(1 + t, 11 - t, IRON[1]); g.px(2 + t, 11 - t, IRON[6]); g.px(2 + t, 12 - t, IRON[2]); g.px(1 + t, 12 - t, IRON[3]); }
        for (int k = 0; k < 4; k++) for (int t = 0; t < 3; t++) { int x = 1 + k * 3 - t, y = 10 - k * 3 - t; if (x >= 0 && y >= 0) { g.px(x, y, IRON[t == 2 ? 6 : 4]); if (x > 0) g.px(x - 1, y, IRON[1]); } }
        g.save("item/canal_rake");
        Map<Character, Integer> q = new java.util.HashMap<>(); int[] card = {0x5f4322, 0x8a6335, 0xa97c46, 0xc4975c, 0xd9b27a, 0xecd0a0}; // folding box: open, with a string around it
        for (int i = 0; i < 6; i++) q.put((char) ('a' + i), card[i]); q.put('x', 0xe9e2d0); q.put('y', 0xb5ab94); q.put('k', 0x3c2a15);
        g = new Img(16, 16, 104); g.art(0, 0, q,
            "................", "...aaaaaaaaaa...", "...afeeeeeeda...", "...aeddddddca...", ".aaabbbbbbbbaaa.", "afeakkkkkkkkaeda", "aedakkkkkkkkadca", "aaaaaaaaaaaaaaaa", ".aeddddxyddddca.", ".aedddxyxydddca.", ".ayyyyxyxyyyyya.", ".aeddddxyddddca.", ".aeddddxydddcca.", ".aedddcxyccccba.", ".adccccxyccccba.", ".aaaaaaaaaaaaaa."); g.save("item/folding_box");
    }

    /** what makes a specialist of those who deliver and serve */
    static void deliverSpecialties() throws IOException {
        Map<Character, Integer> p = letters();
        String more = "qrstuvwxyRSTUPQWXYZ!@#%&"; int[] of = {LEATHER[0], LEATHER[1], LEATHER[2], LEATHER[3], LEATHER[4], 0x5d4a2c, 0x8f7548, 0xbb9f68, 0xddc693, 0x6e1916, 0xa92b24, 0xd5503f, 0xf19480, 0xa8946a, 0xd2c096, 0xebdebc, 0xfdf9ee, 0x7f7a70, 0xc8c3b9, 0x3f702c, 0x79b458, 0x30569b, 0x6a9ddf, 0xf7ab3a};
        for (int i = 0; i < of.length; i++) p.put(more.charAt(i), of[i]);
        Img g = new Img(16, 16, 81); g.art(0, 0, p, // catcher's mitt: open, with its laces
            "....qqq.qqq.....", "...qutqqutqqqq..", "...qutrqutrqutq.", "...qutrqutrqutrq", "...qutrqutrqutrq", ".qqqutrqutrqutrq", "qutqtttttttttsrq", "qutrtxttttxttsrq", "qttrttxssxttssrq", "qtttrssxxssttsrq", ".qtttssxxssssrq.", ".qstttxssxsssrq.", "..qsttttttssrq..", "...qrssssssrq...", "....qyxxxxyq....", ".....qqqqqq....."); g.save("item/catchers_mitt");
        g = new Img(16, 16, 82); g.art(0, 0, p, // sorting satchel: four tabs, a flap and a clasp
            "....vvvvvvvv....", "...vxwwwwwwxv...", "..vx........xv..", "..vx.TT..@@.xv..", "..v&&RT##!@%%v..", ".qq&&RS##!!%%qq.", "qutttttttttttttq", "quttttttttttttsq", "qutttttttttttssq", "qrsssssssssssrrq", "qqrrrrr65rrrrrqq", "qtqqqqq52qqqqqsq", "qttsssq32qsssssq", "qtssssssssssssrq", "qrrrrrrrrrrrrrrq", ".qqqqqqqqqqqqqq."); g.save("item/sorting_satchel");
        g = new Img(16, 16, 83); // hose reel: a drum of hose between two copper discs, and a brass nozzle
        disc(g, 7, 7, 0, 7, COPPER, 4, 0); disc(g, 7, 7, 0, 5.4, IRON, 2, 0); for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double d = Math.hypot(x + .5 - 7, y + .5 - 7); if (d < 5.2 && d > 2.2) g.px(x, y, ((int) (d * 1.25 + Math.atan2(y - 6.5, x - 6.5) / Math.PI / 2)) % 2 == 0 ? IRON[3] : IRON[1]); }
        disc(g, 7, 7, 0, 2.1, BRASS, 4, 0); g.px(6, 6, BRASS[7]); g.art(9, 9, p, "..BBB..", ".BDDB..", ".BCDB0.", "..B0650", "...0544", "....042", ".....00"); g.save("item/hose_reel");
        g = new Img(16, 16, 84); // parcel twine: a ball of string with a loose end
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 7.5, dy = y + .5 - 7, d = Math.hypot(dx, dy); if (d > 6.6) continue; boolean band = Math.abs(dx + dy * .25) < 2.1; double t = band ? (dy - dx * .3 + 20) % 2 : (dx * .8 + dy * (dx * 1.0 < dy ? .9 : -.9) + 20) % 2.2; double lit = -dx - dy; g.px(x, y, d > 5.7 ? lit > 3 ? 0x8f7548 : 0x5d4a2c : t < .9 ? lit > 1 ? 0xbb9f68 : 0x8f7548 : lit > 1 ? 0xebd9ae : lit > -4 ? 0xddc693 : 0xbb9f68); }
        g.art(9, 11, p, "..vxv..", "...vxv.", ".vvvxv.", "vxxxv..", "vvvv..."); g.save("item/parcel_twine");
        g = new Img(16, 16, 85); g.art(0, 0, p, // mail glider: a folded dart with a red tail
            "..............YY", "...........YYYXY", "........YYYXXXY.", ".....YYYXXXXWZY.", "..YYYXXXXXXWZXY.", "YYXXXXXXXWWZXWY.", "YZWXXXWWWWZXXWY.", ".YYZWWWWWZXXWY..", "...YYZWWZXXXWY..", ".....YYZPXXXWY..", "......YPPXXWY...", ".....RSYPXXWY...", "....RTSRYXWY....", "...RTSR.YXWY....", "...RSR...YY.....", "....R..........."); g.save("item/mail_glider");
        g = new Img(16, 16, 86); g.art(0, 0, p, // tool roll: a pickaxe, a hammer and a chisel in a leather roll tied with string
            "..AAAA..........", ".AGGFFA....AAAA.", "AGA.aeFA...AGFEA", "AA..af.FA.AAGFEA", "....ae..A.a.AAA.", "....af...aea....", "....ae...afa....", ".qqqqqqqqqqqqqq.", "qutttttttttttttq", "qutssusstussutsq", "qvvvvvvvvvvvvvvq", "qxxyxxxyxxxyxxxq", "qvvvvvvwvvvvvvvq", "qtssrtswrssrtssq", "qrrrrrrwvrrrrrrq", ".qqqqqqqwqqqqqq."); g.save("item/tool_roll");
        g = new Img(16, 16, 87); // trail compass: brass, with a lid hinge and a red needle
        disc(g, 8, 9, 0, 7, BRASS, 4, 0); disc(g, 8, 9, 0, 5.4, BRASS, 1, 0); for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double d = Math.hypot(x + .5 - 8, y + .5 - 9); if (d < 4.8) g.px(x, y, d > 4 ? 0xe0d0aa : 0xf8f1de); }
        g.art(0, 0, p, "......0660......", "......0..0......", "......0440......"); g.art(5, 5, p, ".....T.", "....TS.", "...TS..", "..A4A..", "..HG...", ".HG....", ".G....."); for (int[] t : new int[][] {{8, 5}, {4, 9}, {7, 12}}) g.px(t[0], t[1], 0xa8946a); g.save("item/trail_compass");
        g = new Img(16, 16, 88); g.art(0, 0, p, // camp stove: a copper box with a fire door and a pan on top
            "......Z..Z......", ".....Z..Z.......", "......Z..Z......", "................", "..DCCCCCCCD.....", "..AEEEEEEEAbbbbb", "..AACCCCCAAaaaaa", ".HGGGGGGGGGGGGH.", ".ABBBBBBBBBBBBA.", ".inonnnnnnnmmli.", ".inmmAAAAAAmmli.", ".inmA&6TT6&Amli.", ".inmA&6666&Amli.", ".immAS&&&&SAlli.", ".ilkkAAAAAAkkki.", "..A.iiiiiiii.A.."); g.save("item/camp_stove");
        g = new Img(16, 16, 89); g.art(0, 0, p, // guide's flag: red with a golden band, on a stick
            "..05............", "..021RRR....RR..", "...eRTTTRRRRTTR.", "...eRSTTTTTTTSR.", "...eRSSSTTTTSSR.", "...e55SSSSSS555.", "...e44555555444.", "...eSS444444SSR.", "...eRSSSSSSSSRR.", "...eRRRSSSSRRR..", "...e...RRRR.....", "...g............", "...e............", "...g............", "...e............", "...c............"); g.save("item/guides_flag");
        g = new Img(16, 16, 90); g.art(0, 0, p, // picnic basket: wicker, with a checked cloth
            "................", ".....vwwwwv.....", "....wx....xw....", "...vw......wv...", "...w........w...", ".TTXXTTXXTTXXTT.", ".TTXXTTXXTTXXTT.", "vXSTTXXTTXXTTXXv", "vwXXwwXXwwXXwwwv", "vyxwyxwyxwyxwyxv", "vxwyxwyxwyxwyxwv", ".vwyxwyxwyxwyxv.", ".vyxwyxwyxwyxwv.", ".vxwyxwyxwyxwyv.", ".vwwwwwwwwwwwwv.", "..vvvvvvvvvvvv.."); g.save("item/picnic_basket");
        g = new Img(16, 16, 91); g.art(0, 0, p, // brass scales: an emerald on one side, something golden on the other
            ".......55.......", "......2752......", ".......54.......", ".56666677666665.", "..y....54....y..", ".y.y...54...y.y.", ".y.y...54...y.y.", "y.@.y..54..y...y", "y@@!y..54..y&&&y", "56665..54..56665", ".444...54...444.", ".......54.......", ".......54.......", "......5654......", "....56666654....", "....22222222...."); g.save("item/brass_scales");
        g = new Img(16, 16, 92); g.art(0, 0, p, // recipe box: cards in a wooden box
            "................", "....PPPPPP......", "...PXXXXXWP.....", "..PPXTTTXWPPP...", ".PXXXXXXXXWWWP..", ".PX@@@XXX%%%WP..", ".PXXXXXXXXXXWP..", "vvvvvvvvvvvvvvv.", "vyyyyyyyyyyyyxv.", "vyxxxxxxxxxxxwv.", "vyxxxWWWWWxxxwv.", "vyxxxWTSTWxxxwv.", "vyxxxWWWWWxxxwv.", "vxwwwwwwwwwwwwv.", "vvvvvvvvvvvvvvv.", "................"); g.save("item/recipe_box");
        p.put('~', 0x363c43); g = new Img(16, 16, 93); g.art(0, 0, p, // stock slate: what there is, in chalk strokes
            "................", ".vvvvvvvvvvvvvv.", ".vxyyyyyyyyyyxv.", ".vy~~~~~~~~~~wv.", ".vy~X~X~X~XX~wv.", ".vy~X~X~XXX~~wv.", ".vy~X~XXX~X~~wv.", ".vy~XXX~X~X~~wv.", ".vyXX~X~X~X~~wv.", ".vy~~~~~~~~~~wv.", ".vy~X~X~~&&&~wv.", ".vy~X~X~~&&&~wv.", ".vxwwwwwwwwwwxv.", ".vvvvvvvvvvvvvv.", "......Z55Z......", "................"); g.save("item/stock_slate");
    }

    /** what makes a specialist at sea, on the road and beside a sickbed */
    static void transportSpecialties() throws IOException {
        Map<Character, Integer> p = letters(); // x leather seam to v light leather, r dark red to S light red, W white, e E glass
        p.put('x', 0x3b1d10); p.put('t', 0x6b381f); p.put('u', 0x995734); p.put('v', 0xad6840); p.put('q', 0x6e1916); p.put('r', 0x8c211c); p.put('R', 0xc2392f); p.put('S', 0xe56f5a); p.put('W', 0xf0eee9); p.put('w', 0xc8c3b9); p.put('e', 0x6f8f94); p.put('V', 0xb4d4d7); p.put('U', 0xdff3f2);
        Img g = new Img(16, 16, 81); g.art(0, 0, p, // doctor's bag
            "................", "......xxxx......", ".....xt..tx.....", ".....x....x.....", "..xxxxx65xxxxx..", ".xuuuuuu4uuuutx.", ".xvvvvvvvvvvutx.", ".xvvvvwWWwvvutx.", ".xvuuuWRRWuuutx.", ".xvuwWWRRWWwutx.", ".xvuWSRRRRRWutx.", ".xvuWRRRRRrWutx.", ".xvuwWWRRWWwutx.", ".xuuuuWRrWuuttx.", ".xttttwWWwttttx.", "..xxxxxxxxxxxx.."); g.save("item/doctors_bag");
        g = new Img(16, 16, 82); g.art(0, 0, p, // hot water bottle
            "......0000......", "......0650......", ".....q0440q.....", "......qSRq......", "......qSRq......", "....qqqSRrqq....", "...qRSSSRRRrq...", "..qRSSRRRRRRrq..", "..qSSRSRSRSRrq..", "..qSRRSRSRSrrq..", "..qSRRSRSRSrrq..", "..qRRRSRSRSrrq..", "..qRRRRRRRRrrq..", "..qRRRRRRRrrrq..", "...qrrrrrrrrq...", "....qqqqqqqq...."); g.save("item/hot_water_bottle");
        g = new Img(16, 16, 83); g.art(0, 0, p, // flask sling: three of them on a strap
            "................", "................", "xxxxxxxxxxxxxxxx", "xvvuvv65uvvuvvux", "xuutuu54tuutuutx", "xxhgxxxhgxxxhgxx", ".fUV...UV...UV..", "..eV...eV...eV..", ".eUVe.eUVe.eUVe.", ".eSRe.eSRe.eSRe.", ".eSRe.eSRe.eSRe.", ".eRRe.eRRe.eRRe.", ".eRre.eRre.eRre.", "..ee...ee...ee..", "................", "................"); g.save("item/flask_sling");
        g = new Img(16, 16, 84); g.art(0, 0, p, // diving bell
            ".......00.......", "......0650......", "......0..0......", ".....jj44jj.....", "....jnoonmlj....", "...jnoonmmmlj...", "...jnonmmmmlj...", "..jnon0550mmlj..", "..jnn5eVVe4mlj..", "..jno5VUVV4mlj..", "..jnn5eVVe3mlj..", "..jnon0430mmlj..", ".jnoonmmmmmmllj.", ".joonnmmmmmlllj.", ".jjjjjjjjjjjjjj.", "..CC........CC.."); g.save("item/diving_bell");
        g = new Img(16, 16, 85); // life ring
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = x + .5 - 8, dy = y + .5 - 8, d = Math.hypot(dx, dy); if (d > 7.6 || d < 3.2) continue;
            boolean red = Math.abs(Math.abs(dx) - Math.abs(dy)) < 2.6, edge = d > 6.7 || d < 4; double light = (-dx - dy) / d; g.px(x, y, red ? edge ? 0x6e1916 : light > .7 ? 0xe56f5a : light < -.7 ? 0x8c211c : 0xc2392f : edge ? 0x9a958c : light > .5 ? 0xffffff : light < -.5 ? 0xc8c3b9 : 0xe7e4dd); }
        for (int[] r : new int[][] {{1, 4}, {1, 11}, {14, 4}, {14, 11}, {4, 1}, {11, 1}, {4, 14}, {11, 14}}) g.px(r[0], r[1], 0xcdb37c); // where the rope goes through
        g.save("item/life_ring");
        vehicleSpecialties();
    }

    /** a bar between two points, lit from the top left */
    static void bar(Img g, double x0, double y0, double x1, double y1, double r, int[] m, int mid) {
        double lx = x1 - x0, ly = y1 - y0, l = lx * lx + ly * ly;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double px = x + .5 - x0, py = y + .5 - y0, k = Math.max(0, Math.min(1, (px * lx + py * ly) / l)), dx = px - k * lx, dy = py - k * ly, d = Math.hypot(dx, dy);
            if (d < r) g.px(x, y, m[d > r - .95 ? dx + dy < -.3 ? 1 : 0 : Math.max(1, Math.min(7, mid - (int) Math.round((dx + dy) / r * 1.6)))]); }
    }

    /** for cars, boats, ships, trains and yards */
    static void vehicleSpecialties() throws IOException {
        Map<Character, Integer> p = letters();
        p.put('x', 0x4f4028); p.put('P', 0xf4e6c2); p.put('Q', 0xe3cf9f); p.put('R', 0xc9ae78); p.put('T', 0x7c6a48); p.put('r', 0xc2392f); p.put('q', 0x7c2a1d); p.put('!', 0x2f7a35); p.put('@', 0x4fa845); p.put('#', 0x82cf5e);
        p.put('t', 0x6b3f08); p.put('u', 0xa86a0c); p.put('v', 0xd9981c); p.put('w', 0xf3bf3a); p.put('y', 0xffe27a); p.put('W', 0xf7f6f0); p.put('V', 0xd8d5c9);
        Img g = new Img(16, 16, 91); // ticket punch: a pair of steel jaws on a red ticket with a hole in it
        g.art(5, 8, p, "xxxxxxxxxx.", "xPPPPPPPPQx", "xPrrPPPPPQx", "xPPPPPPrPQx", "xPrrrPPPPQx", "xQQQQQQQQRx", ".xxxxxxxxx."); bar(g, 1.2, 4.6, 9.6, 9.2, 1.55, IRON, 5); bar(g, 4.6, 1.2, 11.6, 8.6, 1.55, IRON, 6); disc(g, 8.6, 7.4, 0, 2.1, BRASS, 5, 0); g.px(11, 10, 0x4f4028); g.px(12, 10, 0x4f4028); g.px(11, 11, 0x4f4028); g.px(12, 11, 0x4f4028); g.save("item/ticket_punch");
        g = new Img(16, 16, 92); g.art(0, 0, p, // loading list: a board with a clip, two ticks and a crate
            ".....000000.....", "..bbb065560bbb..", ".bhhh054450hhhb.", ".bgRR033330RRgb.", ".bgPPPPPPPPPPgb.", ".bgP@PxxxxxPPgb.", ".bg#P@PPPPPPPgb.", ".bgPPPxxxxPPQgb.", ".bgP@PPPPPPPQgb.", ".bg#P@PddddddgB.", ".bgPPPPdhgghdgb.", ".bgPPPPdgffgdgb.", ".bgPPPPdgffgdgb.", ".bgQQQQdhgghdfb.", ".bfffffddddddfb.", "..bbbbbbbbbbbb.."); g.save("item/loading_list");
        g = new Img(16, 16, 93); // plow: two steel wings that meet in a prow, on wooden arms
        g.art(0, 0, p, "...cc......cc...", "...cge....cge...", "...cge....cge..."); for (int x = 0; x < 16; x++) { int k = x < 8 ? x : 15 - x, top = 2 + k / 2, end = 10 + (k + 1) / 2; for (int y = top; y <= end; y++) { int t = y == top || y == end || x == 0 || x == 15 ? 0 : y == top + 1 ? 7 : y == end - 1 ? 6 : y < top + 4 ? 5 : y < top + 6 ? 3 : 4; g.px(x, y, IRON[Math.max(0, t - (x > 7 && t > 1 ? 2 : 0))]); } } for (int y = 7; y < 14; y++) g.px(7, y, IRON[7]); for (int x : new int[] {2, 5, 10, 13}) g.px(x, 6 + Math.min(x, 15 - x) / 2, BRASS[x < 8 ? 5 : 3]); g.save("item/plow");
        g = new Img(16, 16, 94); g.art(0, 0, p, // storm boots: yellow rubber, with a rope for the deck
            "................", ".tttttt.........", "twyyyywt.tttttt.", "tuttttut.wyyyywt", "tvwwwwvttuttttut", "tvywwvvttvwwwvvt", "tvywwvuttvywwvut", "tvywwvuttvywwvut", "tvywwvuttvywwvut", "tvwwwvuttvywwvut", "tvywwwvutvywwvut", "twyywwwvutwwwwvu", "tvwwwwwvutvwwwvu", "AAAAAAAAAAvvvvvA", "ABABABABABAAAAAA", ".A.A.A.A.ABABABA"); g.save("item/storm_boots");
        g = new Img(16, 16, 95); // railway watch: brass, on a chain, at five to twelve
        disc(g, 7.5, 9.5, 0, 6.4, BRASS, 5, 0); for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double d = Math.hypot(x + .5 - 7.5, y + .5 - 9.5); if (d < 4.7) g.px(x, y, d > 3.9 ? 0xd8d5c9 : 0xf7f6f0); }
        g.art(5, 0, p, ".....1441", "....14..4", "..000....", "..050....", "..000...."); for (int[] t : new int[][] {{7, 5}, {3, 9}, {11, 9}, {7, 13}}) g.px(t[0], t[1], 0x7c6a48); for (int y = 6; y < 10; y++) g.px(7, y, 0x2b1d14); g.px(6, 8, 0x2b1d14); g.px(5, 7, 0x2b1d14); g.px(8, 10, 0xc2392f); g.px(7, 9, 0xc2392f); g.save("item/railway_watch");
        g = new Img(16, 16, 96); // starting handle: an iron crank with a wooden grip
        g.art(0, 0, p, "................", "........cccccccc", ".......AchhhhggC", "......AGchggggfC", "......AGchffffeC", "......AGcccccccc", "......AGEA......", "......AGEA......", "......AGEA......", "......AGEA......", "......AGEA......", "00AAAAAFEA......", "05GGGGGFDA......", "04EEEEEDCA......", "00AAAAAAA.......", "................"); g.save("item/starting_handle");
    }

    /** what of them shows on a Cogling, for client/Wear.java: plain materials, 16 x 8 each, in rows of four, and below them the round face of the shield */
    static void specialtySheet() throws IOException {
        Img g = new Img(64, 64, 77); int[] steel = {0x44474d, 0x5a5d62, 0x787c83, 0x969aa1, 0xb4b8be, 0xcfd3d8, 0xe6e9ec, 0xf6f8fa}, glue = {0x1d5526, 0x2f7a35, 0x3f9140, 0x4fa845, 0x66bd50, 0x82cf5e, 0xa6e27c, 0xc9f2a0};
        int[][] plain = {steel, BRASS, COPPER, ANDESITE, glue, {0x6f8f94, 0x86a8ad, 0x9dc0c4, 0xb4d4d7, 0xc8e4e6, 0xdff3f2, 0xeefafa, 0xffffff}, WOOD, IRON,
            {0x3b1d10, 0x532a17, 0x6b381f, 0x824729, 0x995734, 0xad6840, 0xc27d52, 0xd6966b} /* leather */, {0x5d4a2c, 0x77603a, 0x8f7548, 0xa68a57, 0xbb9f68, 0xcdb37c, 0xddc693, 0xebd9ae} /* rope */, {0x5f4216, 0x7a571f, 0x946c2b, 0xad8238, 0xc49847, 0xd6ad5a, 0xe5c174, 0xf1d594} /* wicker */, {0x4f1210, 0x6e1916, 0x8c211c, 0xa92b24, 0xc2392f, 0xd5503f, 0xe56f5a, 0xf19480} /* red */,
            {0x9a958c, 0xb2ada3, 0xc8c3b9, 0xd9d5cc, 0xe7e4dd, 0xf0eee9, 0xf8f7f4, 0xffffff} /* white cloth */, {0xa8946a, 0xbfab80, 0xd2c096, 0xe0d0aa, 0xebdebc, 0xf2e8cd, 0xf8f1de, 0xfdf9ee} /* paper */, {0x7a4a0c, 0xa0660f, 0xc78614, 0xe3a41e, 0xf5bf33, 0xfdd655, 0xffe884, 0xfff6bd} /* gold */, {0x1b2f57, 0x25427a, 0x30569b, 0x3d6cb8, 0x4f84cf, 0x6a9ddf, 0x8bb7eb, 0xb0d1f4} /* blue */,
            {0xb25a12, 0xcf7417, 0xe89023, 0xf7ab3a, 0xffc45a, 0xffd980, 0xffeaa9, 0xfff8d6} /* lamp */, {0x0e0e10, 0x16161a, 0x1f2024, 0x292a30, 0x34363d, 0x41434b, 0x50535c, 0x636670} /* coal */, {0x22401a, 0x305823, 0x3f702c, 0x4f8837, 0x629f45, 0x79b458, 0x95c873, 0xb5db95} /* green */, {0x5c6b64, 0x73847b, 0x8a9c92, 0xa0b2a7, 0xb4c5ba, 0xc7d6cc, 0xd9e5dd, 0xebf3ee} /* zinc */,
            {0x06201d, 0x0a2e29, 0x0f3d37, 0x154e46, 0x1c6156, 0x267668, 0x348d7c, 0x4aa591} /* ender */, {0x1f8a6d, 0x2aa884, 0x3cc79c, 0x5fdfb4, 0x86efca, 0xaef7de, 0xd0fcec, 0xf0fff9} /* pearl */, {0x14121a, 0x1e1b27, 0x292534, 0x353043, 0x423c53, 0x514a65, 0x625b78, 0x77708d} /* sturdy sheet */};
        for (int k = 0; k < plain.length; k++) for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) g.px(16 * (k % 4) + x, 8 * (k / 4) + y, plain[k][Math.max(1, Math.min(7, 4 + (y % 5 == 0 ? 2 : y % 5 == 4 ? -1 : 0) + (g.r.nextInt(7) == 0 ? g.r.nextBoolean() ? 1 : -1 : 0)))]);
        box(g, 0, 48, 1, 8, 8, (i, side, x, y, w, h) -> { i.rect(x, y, w, h, steel[3]); if (w == 8 && h == 8) { String[] face = {"..0sS10.", ".sbBBb1.", "sbBBBbb1", "SBBSSbd1", "sBBS1bd0", "1bbbbdd0", ".1bddd0.", "..1100.."}; i.art(x, y, Map.of('s', steel[5], 'S', steel[6], '1', steel[2], '0', steel[1], 'b', BRASS[4], 'B', BRASS[5], 'd', BRASS[3]), face); for (int b = 0; b < 8; b++) for (int q = 0; q < 8; q++) if (face[b].charAt(q) == '.') i.clear(x + q, y + b); } });
        g.save("entity/cogling/specialties");
    }

    /** the crate of the Cargo Frame, the glass of the lens, riveted plates, a sole. Each box as large as in client/CrateLayer.java and client/UpgradeLayer.java. */
    static void gear() throws IOException {
        Img g = new Img(64, 64, 47);
        Painter slats = (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, WOOD[s.equals("top") ? 7 : s.equals("bottom") ? 2 : j % 3 == 2 ? 2 : (j % 3 == 0 ? 7 : 6) - ((k * 5 + j * 3) % 7 == 2 ? 1 : 0)]); };
        box(g, 0, 0, 8, 6, 1, slats); box(g, 18, 0, 1, 6, 3, slats);
        box(g, 26, 0, 8, 1, 3, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, WOOD[k % 3 == 2 ? 0 : 1]); });
        box(g, 48, 0, 1, 6, 1, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) i.rect(x, y + j, w, 1, h == 1 ? BRASS[6] : BRASS[j == 0 ? 7 : j == 5 ? 3 : j == 1 || j == 4 ? 2 : 5]); });
        box(g, 52, 0, 1, 6, 1, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) i.rect(x, y + j, w, 1, j == 2 ? BRASS[6] : j == 3 ? BRASS[4] : LEATHER[j == 0 ? 3 : 2]); });
        int[] canvas = {0x8f8264, 0xb3a47f, 0xcdbf98, 0xdfd2ac, 0xeee3c2};
        box(g, 0, 9, 8, 1, 3, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, canvas[h == 1 ? (k % 2 == 0 ? 1 : 2) : (k == 0 || k == w - 1) ? 2 : (k + 2 * j) % 5 == 0 ? 4 : 3]); });
        g.art(44, 9, Map.of('7', BRASS[7], '6', BRASS[6], '4', BRASS[4], '3', BRASS[3], 'w', 0xf2fdff, 'l', 0xa5e2f2, 'b', 0x63bcd8, 'd', 0x3a86a8), ".7766.", "7wllb4", "7llbb4", "6lbbd3", "6bbdd3", ".4433.");
        Painter rivets = (i, s, x, y, w, h) -> { i.plate(x, y, w, h, BRASS, s.equals("bottom") ? 2 : 4); if (w > 2 && h > 1) for (int k = 0; k < w; k++) { i.px(x + k, y, BRASS[k % 5 == 0 ? 7 : 5]); i.px(x + k, y + h - 1, BRASS[s.equals("top") ? 5 : 3]); } };
        box(g, 0, 14, 4, 2, 4, rivets); box(g, 16, 14, 1, 3, 11, rivets);
        int[] rubber = {0x1c1f1b, 0x282d26, 0x353b31, 0x434a3d};
        box(g, 42, 16, 3, 1, 4, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, h == 1 ? (k % 2 == 0 ? 0x57b3a0 : 0x3b8a7e) : rubber[(j + k) % 2 + 1]); });
        // the board of service pins for one to three, orders of iron, gold and diamond, gilt
        for (int k = 0; k < 3; k++) box(g, 8 * k, 30, 3, 3 + 2 * k, 1, (i, s, x, y, w, h) -> { for (int b = 0; b < h; b++) for (int a = 0; a < w; a++) i.px(x + a, y + b, a == 0 ? 0x34476c : 0x263450); });
        int[] ice = {0x1f6f78, 0x2b8d96, 0x3aa9b0, 0x4cc4c8, 0x66dcdc, 0x8cf0ec, 0xb8fbf6, 0xf0ffff}, iron = {0x4a4f58, 0x6b717b, 0x8d949e, 0xaab1ba, 0xc4cad1, 0xdde2e7, 0xf1f4f6, 0xffffff}, gold = {0x7a4a08, 0xa8690c, 0xd08c12, 0xeeb01c, 0xfccb30, 0xffe05a, 0xfff08c, 0xfffbd0};
        for (int k = 0; k < 3; k++) { int[] m = k == 0 ? iron : k == 1 ? gold : ice; box(g, 24 + 8 * k, 30, 3, 3, 1, (i, s, x, y, w, h) -> { for (int b = 0; b < h; b++) for (int a = 0; a < w; a++) i.px(x + a, y + b, m[a + b == 0 ? 7 : a + b == 1 ? 6 : a + b == 4 ? 2 : a + b == 3 ? 3 : 4]); }); }
        box(g, 56, 34, 1, 1, 1, (i, s, x, y, w, h) -> i.rect(x, y, w, h, BRASS[s.equals("bottom") ? 4 : s.equals("front") ? 6 : 5]));
        // the bars of a belt
        box(g, 26, 40, 4, 1, 2, (i, s, x, y, w, h) -> i.rect(x, y, w, h, h == 2 ? IRON[3] : IRON[4]));
        // the tyre of a Unicog with Grip Soles
        box(g, 0, 40, 4, 1, 2, (i, s, x, y, w, h) -> { for (int b = 0; b < h; b++) for (int a = 0; a < w; a++) i.px(x + a, y + b, h == 2 ? (b == 0 ? 0x6cc6b2 : 0x4aa391) : 0x3b8a7e); });
        box(g, 12, 40, 4, 1, 3, (i, s, x, y, w, h) -> { for (int b = 0; b < h; b++) for (int a = 0; a < w; a++) i.px(x + a, y + b, rubber[h == 3 ? 1 + b % 2 : 2]); });
        g.save("entity/cogling/gear");
    }

    /** Six hats on one sheet. Each box is as large as in client/HatLayer.java. */
    /** sixteen enamel number plates, 5 x 7 each: 1 to 9, 0, and six signs */
    static void badges() throws IOException {
        String[][] glyph = {{"010", "110", "010", "010", "111"}, {"111", "001", "111", "100", "111"}, {"111", "001", "111", "001", "111"}, {"101", "101", "111", "001", "001"}, {"111", "100", "111", "001", "111"},
            {"111", "100", "111", "101", "111"}, {"111", "001", "001", "010", "010"}, {"111", "101", "111", "101", "111"}, {"111", "101", "111", "001", "111"}, {"111", "101", "101", "101", "111"},
            {"000", "010", "111", "010", "000"}, {"101", "111", "111", "010", "000"}, {"010", "111", "111", "010", "010"}, {"000", "111", "101", "111", "000"}, {"101", "101", "010", "101", "101"}, {"111", "000", "111", "000", "111"}};
        Img g = new Img(128, 8, 41);
        for (int k = 0; k < 16; k++) { int x = k * 8; g.rect(x, 0, 5, 7, 0x2a2420); for (int i = 0; i < 5; i++) { g.px(x + i, 0, 0x3a322c); g.px(x + i, 6, 0x1c1815); }
            for (int r = 0; r < 5; r++) for (int q = 0; q < 3; q++) if (glyph[k][r].charAt(q) == '1') g.px(x + 1 + q, 1 + r, r < 2 ? 0xf4e6c2 : 0xe3cf9f); }
        g.save("entity/cogling/badges");
        g = new Img(8, 8, 42); // the L plate of the first day
        g.rect(0, 0, 5, 7, 0xf2efe6); g.rect(1, 1, 1, 5, 0xc8321f); g.rect(1, 5, 3, 1, 0xc8321f); for (int i = 0; i < 5; i++) g.px(i, 6, 0xcfcabb);
        g.save("entity/cogling/learner");
        Map<Character, Integer> p = new HashMap<>(Map.of('0', 0x1d3a44, '1', 0x2f6b78, '2', 0x479aa4, '3', 0x73c6c6, '4', 0xb5eee6, '5', 0xffffff)); // a pebble, smooth and wet
        g = new Img(16, 16, 43); g.art(3, 4, p, "...0000...", ".00233320.", ".0234533200".substring(0, 10), "0234432221", "0233222211", "0122221110", ".011111100", "..000000.."); g.save("item/shiny_pebble");
        p = new HashMap<>(Map.of('e', 0x6d5233, 'w', 0xf4e9cf, 's', 0x8ecbe0, 'c', 0xe9f6f8, 'h', 0x6f9d4a, 'g', 0x4d7a38, 'y', 0xf2c84b, 'r', 0xb8402e, 'v', 0xd9c9a3)); // hills and a sun, with a stamp
        g = new Img(16, 16, 44); g.art(0, 2, p, "eeeeeeeeeeeeeeee", "ewwwwwwwwwwwwwwe", "ewssssssssswrrwe", "ewsyysscccswrrwe", "ewsyyssssssswwwe".substring(0, 16), "ewssssssshhssswe", "ewsshhhshhhhhswe", "ewshhhhhhgghhhwe", "ewhhgghhggggghwe", "ewggggggggggggwe", "ewwwwwwwwwwwwwwe", "evvvvvvvvvvvvvve", "eeeeeeeeeeeeeeee"); g.save("item/postcard");
        signs();
    }

    /** The signs over Coglings that need their owner: round brass plates of 11 x 11, 16 apart. An exclamation mark, a key, and an arrow up for one that can learn a talent. */
    static void signs() throws IOException {
        String[] plate = {"...ooooo...", "..olllllo..", ".olbbbbbmo.", "olbbbbbbbmo", "olbbbbbbbmo", "olbbbbbbbmo", "olbbbbbbbmo", "olbbbbbbbmo", ".olbbbbbmo.", "..ommmmmo..", "...ooooo..."};
        String[][] on = {
            {"", "", "....rrr....", "....rrr....", "....rrr....", "....rrr....", "", "....rrr....", "....rrr....", "", ""},
            {"", "", "....kkk....", "...kk.kk...", "....kkk....", ".....k.....", ".....kkk...", ".....k.....", ".....kkk...", "", ""},
            {"", "", ".....g.....", "....ggg....", "...ggggg...", "..ggggggg..", "....ggg....", "....ggg....", "....ggg....", "", ""}};
        BufferedImage i = new BufferedImage(64, 16, BufferedImage.TYPE_INT_ARGB);
        for (int s = 0; s < 3; s++) for (int y = 0; y < 11; y++) for (int x = 0; x < 11; x++) {
            char c = on[s][y].length() > x && on[s][y].charAt(x) != '.' ? on[s][y].charAt(x) : plate[y].charAt(x);
            if (c != '.') i.setRGB(16 * s + x, y, 0xFF000000 | switch (c) { case 'o' -> 0x3A2A1C; case 'l' -> 0xF7DE9A; case 'b' -> 0xE0B45C; case 'm' -> 0xB07F3A; case 'r' -> 0xA8321E; case 'g' -> 0x3F7D2C; default -> 0x4A3426; });
        }
        ImageIO.write(i, "png", new File(RES + "textures/entity/cogling/signs.png"));
    }
    /** The umbrella of a Cogling in the rain: a brass stick with its tip, and the cloth in three rings, white so that it takes the paint. */
    static void umbrella() throws IOException {
        Img g = new Img(64, 32, 43);
        box(g, 48, 0, 1, 6, 1, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) i.px(x, y + j, BRASS[s.equals("front") || s.equals("right") ? 5 : 3]); });
        box(g, 52, 0, 1, 1, 1, (i, s, x, y, w, h) -> i.px(x, y, BRASS[s.equals("top") ? 7 : 5]));
        int[] cloth = {0x9a9a9a, 0xb4b4b4, 0xcccccc, 0xe2e2e2, 0xf6f6f6};
        Painter panels = (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) {
            boolean top = s.equals("top"), under = s.equals("bottom");
            int rib = top || under ? (k == j || k == w - 1 - j || k == w / 2 - (w % 2 == 0 && j >= h / 2 ? 1 : 0) || j == h / 2 - (h % 2 == 0 && k >= w / 2 ? 1 : 0) ? 1 : 0) : (k % 3 == 0 ? 1 : 0);
            i.px(x + k, y + j, cloth[under ? 1 - rib : top ? 4 - rib : 3 - rib]); } };
        box(g, 0, 0, 12, 1, 12, panels);
        box(g, 0, 13, 8, 1, 8, panels);
        box(g, 32, 13, 4, 1, 4, panels);
        // the oil can of the tea break: tin with a red band, and a brass lid and spout
        int[] tin = {0x7d858c, 0x9aa3a9, 0xb9c1c5, 0xd8dee0, 0xeef2f2};
        box(g, 0, 22, 3, 3, 3, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, h == 3 && !s.equals("top") && !s.equals("bottom") && k == 1 ? 0xB8402E : tin[Math.clamp((s.equals("front") ? 3 : s.equals("back") ? 1 : 2) + (k == 0 && j == 0 ? 1 : k == w - 1 && j == h - 1 ? -1 : 0), 0, 4)]); });
        for (int u : new int[] {12, 18}) box(g, u, 22, 1, 1, u == 12 ? 1 : 2, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, BRASS[s.equals("bottom") || s.equals("left") ? 3 : 6]); });
        // a piece of the rubber ring for the pool: white, every second one takes the paint
        int[] rubber = {0xa8a8a8, 0xc4c4c4, 0xdcdcdc, 0xf0f0f0, 0xffffff};
        box(g, 24, 22, 7, 3, 3, (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, rubber[s.equals("bottom") ? 0 : s.equals("top") ? (k == 2 && j == 1 ? 4 : 3) : 3 - j]); });
        g.save("entity/cogling/umbrella");
    }
    /** Plain cloth for the hats of the trades, almost white: client/TradeHat.java gives each piece its colour. */
    static void felt() throws IOException {
        Img g = new Img(64, 64, 57);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) { int v = 213 + g.r.nextInt(43); g.px(x, y, v << 16 | v << 8 | v); }
        g.save("entity/cogling/felt");
    }
    static void hats() throws IOException {
        Img g = new Img(128, 64, 51);
        int[] pail = {0x4a4d50, 0x62666a, 0x7c8084, 0x989ca0, 0xb2b6b9, 0xc8cbcd, 0xdcdedf, 0xf0f1f1};
        int[] straw = {0x5a431f, 0x7a5c2b, 0x9a7a3c, 0xb5934c, 0xcaa95e, 0xd9bc74, 0xe6cd8d, 0xf0dda6}, felt = {0x16141a, 0x1e1b22, 0x27242c, 0x312d37, 0x3b3642, 0x47414e, 0x544d5b, 0x655d6c},
            shell = {0x6b4a12, 0x8a6119, 0xa87a22, 0xc2922d, 0xd6a63a, 0xe2b74c, 0xebc866, 0xf3d989}, cloth = {0x8d8a80, 0xa3a095, 0xb8b5a9, 0xcac7ba, 0xd8d5c9, 0xe4e1d6, 0xeeece3, 0xf7f6f0}, denim = {0x222c3c, 0x2b384b, 0x35455c, 0x40536e, 0x4c6280, 0x5a7190, 0x6b82a0, 0x7f95b1};
        Painter weave = (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) { boolean flat = s.equals("top") || s.equals("bottom"); int ring = Math.min(Math.min(k, w - 1 - k), Math.min(j, h - 1 - j));
            int t = flat ? (s.equals("bottom") ? 2 : 4) + (ring % 2 == 0 ? 1 : -1) + ((k + j) % 4 == 0 ? 1 : 0) : (h == 1 ? 3 + k % 2 : 4 + (k + j) % 2 - (j == h - 1 ? 1 : 0)); i.px(x + k, y + j, straw[Math.max(0, Math.min(7, t))]); } };
        box(g, 0, 0, 11, 1, 11, weave);
        box(g, 44, 0, 6, 3, 6, (i, s, x, y, w, h) -> { weave.face(i, s, x, y, w, h); if (h == 3) for (int k = 0; k < w; k++) { i.px(x + k, y + 1, 0x9a3b30); i.px(x + k, y + 2, 0x7a2c25); } });
        box(g, 68, 0, 9, 1, 9, (i, s, x, y, w, h) -> i.plate(x, y, w, h, felt, s.equals("bottom") ? 1 : 4));
        box(g, 104, 0, 6, 6, 6, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, felt, 4); if (s.equals("top")) i.frame(x, y, w, h, felt, 6, 2); else if (!s.equals("bottom")) { i.rect(x + 1, y + 1, 1, 3, felt[6]); for (int k = 0; k < w; k++) { i.px(x + k, y + 4, COPPER[5]); i.px(x + k, y + 5, COPPER[2]); } if (s.equals("left")) { i.rect(x + 2, y + 3, 2, 3, BRASS[5]); i.px(x + 2, y + 3, BRASS[7]); i.px(x + 3, y + 5, BRASS[2]); } } });
        box(g, 0, 12, 8, 3, 8, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, shell, 4); if (s.equals("top")) i.frame(x, y, w, h, shell, 6, 2); if (s.equals("front")) { i.rect(x + 3, y + 1, 2, 2, BRASS[3]); i.px(x + 3, y + 1, 0xfff6d5); i.px(x + 4, y + 1, 0xffd27a); } });
        box(g, 32, 12, 9, 1, 9, (i, s, x, y, w, h) -> i.plate(x, y, w, h, shell, s.equals("bottom") ? 1 : 3));
        box(g, 96, 12, 2, 1, 8, (i, s, x, y, w, h) -> i.plate(x, y, w, h, shell, 5));
        box(g, 98, 34, 7, 1, 2, (i, s, x, y, w, h) -> i.plate(x, y, w, h, shell, s.equals("bottom") ? 1 : 4));
        box(g, 68, 12, 7, 3, 7, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, IRON, 4); if (s.equals("top")) i.frame(x, y, w, h, IRON, 6, 2); else if (h == 3) for (int k = 0; k < w; k += 3) i.px(x + k, y + 2, BRASS[6]); });
        box(g, 64, 23, 10, 1, 10, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, IRON, s.equals("bottom") ? 1 : 3); if (s.equals("top")) i.frame(x, y, w, h, IRON, 6, 2); });
        box(g, 104, 23, 1, 1, 6, (i, s, x, y, w, h) -> i.plate(x, y, w, h, BRASS, 5));
        box(g, 0, 46, 8, 2, 8, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, denim, 1); if (h == 2) for (int k = 0; k < w; k++) i.px(x + k, y, BRASS[k % 2 == 0 ? 6 : 4]); });
        box(g, 28, 23, 9, 2, 9, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, cloth, s.equals("bottom") ? 1 : 5); if (s.equals("top")) i.frame(x, y, w, h, cloth, 7, 3); if (s.equals("front")) { i.rect(x + 3, y, 3, 2, BRASS[5]); i.px(x + 4, y, BRASS[7]); i.px(x + 4, y + 1, COPPER[3]); i.px(x + 5, y + 1, BRASS[3]); } });
        box(g, 32, 46, 7, 1, 2, (i, s, x, y, w, h) -> i.plate(x, y, w, h, felt, s.equals("top") ? 5 : 2));
        Painter stripes = (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) i.px(x + k, y + j, k % 2 == 0 ? denim[s.equals("bottom") ? 1 : 4 - (j == h - 1 && h < 4 ? 1 : 0)] : cloth[s.equals("bottom") ? 0 : 3 - (j == h - 1 && h < 4 ? 1 : 0)]); };
        box(g, 0, 34, 8, 2, 7, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, denim, 3); if (s.equals("front")) { i.px(x + 3, y, COPPER[6]); i.px(x + 4, y, COPPER[4]); } });
        box(g, 30, 34, 9, 2, 8, (i, s, x, y, w, h) -> { stripes.face(i, s, x, y, w, h); if (s.equals("top")) { i.px(x + 4, y + 4, BRASS[6]); } });
        box(g, 80, 34, 7, 1, 2, (i, s, x, y, w, h) -> i.plate(x, y, w, h, denim, s.equals("top") ? 4 : 2));
        // a red cap for a few days in December: trim, cap, its tip and the bobble. Nobody chooses it, so it has no button
        int[] red = {0x5e1010, 0x741616, 0x8c1c1c, 0xa52424, 0xbb2f2f, 0xcc4040, 0xda5a54, 0xe6766e};
        box(g, 52, 46, 8, 2, 8, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, cloth, s.equals("bottom") ? 2 : 6); if (h == 2) for (int k = 0; k < w; k += 2) i.px(x + k, y + 1, cloth[4]); });
        box(g, 84, 46, 6, 3, 6, (i, s, x, y, w, h) -> i.plate(x, y, w, h, red, s.equals("top") ? 5 : 4));
        box(g, 108, 46, 3, 2, 3, (i, s, x, y, w, h) -> i.plate(x, y, w, h, red, 4));
        box(g, 108, 52, 2, 2, 2, (i, s, x, y, w, h) -> i.plate(x, y, w, h, cloth, 6));
        // a paper cone for its build day, in stripes, with a bobble on top. Nobody chooses it either
        int[] teal = {0x1d6f78, 0x2a8f96, 0x3fb0b2}, sun = {0xd9a92c, 0xf0c948, 0xfae27c};
        Painter paper = (i, s, x, y, w, h) -> { for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) { int[] m = (k + j + (s.equals("left") || s.equals("back") ? 1 : 0)) % 2 == 0 ? teal : sun; i.px(x + k, y + j, m[s.equals("bottom") ? 0 : s.equals("top") ? 2 : 1]); } };
        box(g, 56, 56, 6, 2, 6, paper);
        box(g, 80, 56, 4, 2, 4, paper);
        box(g, 96, 56, 2, 2, 2, paper);
        box(g, 104, 56, 1, 1, 1, (i, s, x, y, w, h) -> i.px(x, y, s.equals("bottom") ? 0xa52424 : 0xda5a54));
        // a bucket, upside down: rim, pail and handle
        box(g, 64, 37, 8, 1, 8, (i, s, x, y, w, h) -> i.plate(x, y, w, h, pail, s.equals("bottom") ? 1 : 5));
        box(g, 0, 23, 7, 4, 7, (i, s, x, y, w, h) -> { i.plate(x, y, w, h, pail, s.equals("bottom") ? 2 : 4); if (s.equals("top")) i.frame(x, y, w, h, pail, 6, 2); else if (h == 4) { i.rect(x + 1, y + 1, 1, 2, pail[7]); i.rect(x, y + 3, w, 1, pail[2]); if (s.equals("left") || s.equals("right")) i.px(x + 3, y + 2, pail[0]); } });
        box(g, 28, 56, 9, 1, 5, (i, s, x, y, w, h) -> { if (s.equals("front")) return; i.rect(x, y, w, h, pail[1]); if (h == 5) { i.rect(x, y, 1, 5, pail[2]); i.rect(x + 8, y, 1, 5, pail[2]); for (int j = 0; j < 5; j++) for (int k = 1; k < 8; k++) if (j != (s.equals("top") ? 0 : 4)) i.clear(x + k, y + j); } });
        g.save("entity/cogling/hats");
    }

    /** The cardboard box that a Cogling pulls over itself when a creeper is near: one cube, with a slot to look out of. */
    static void cardboard() throws IOException {
        Img g = new Img(64, 32, 77);
        int[] board = {0x6b4a2a, 0x7e582f, 0x916838, 0xa57943, 0xb68950, 0xc4985e, 0xd1a86f, 0xddb883};
        box(g, 0, 0, 16, 16, 16, (i, s, x, y, w, h) -> {
            i.plate(x, y, w, h, board, s.equals("top") ? 5 : s.equals("bottom") ? 2 : 4);
            for (int k = 1; k < w - 1; k += 3) for (int j = 2; j < h - 1; j += 4) i.px(x + k + (j / 4) % 2, y + j, board[3]); // the ribs of the board show through
            if (s.equals("top")) { i.rect(x, y + 7, w, 2, 0xd9c79a); for (int k = 0; k < w; k++) i.px(x + k, y + 9, board[2]); i.rect(x + 7, y, 1, 7, board[2]); i.rect(x + 7, y + 9, 1, 7, board[2]); } // flaps, and the tape across them
            else if (s.equals("front")) { i.rect(x + 3, y + 5, 10, 3, 0x1c130d); i.rect(x + 3, y + 8, 10, 1, board[6]); i.rect(x + 5, y + 6, 2, 1, 0xffd27a); i.rect(x + 9, y + 6, 2, 1, 0xffd27a); i.px(x + 5, y + 6, 0xfff2c4); i.px(x + 9, y + 6, 0xfff2c4); } // someone looks out
            else if (s.equals("left") || s.equals("right")) { for (int k = 0; k < 3; k++) i.rect(x + 7 - k, y + 4 + k, 2 + 2 * k, 1, board[1]); i.rect(x + 7, y + 7, 2, 4, board[1]); } // this side up
            else if (s.equals("back")) for (int k = 0; k < 6; k++) i.px(x + 3 + k + (k > 2 ? 1 : 0), y + 11, board[1]); // something was printed there once
        });
        g.save("entity/cogling/box");
    }

    static void gui() throws IOException {
        Img g = new Img(256, 256, 31); int W = 194, H = 118;
        g.rect(0, 0, W, H, BRASS[0]); g.rect(1, 1, W - 2, H - 2, BRASS[4]); g.frame(1, 1, W - 2, H - 2, BRASS, 6, 2); g.rect(3, 3, W - 6, H - 6, BRASS[1]);
        g.rect(4, 4, W - 8, 13, 0x4a3426); for (int i = 0; i < W - 8; i++) { g.px(4 + i, 4, 0x5e4432); g.px(4 + i, 16, 0x2b1d14); }
        for (int y = 17; y < H - 4; y++) for (int x = 4; x < W - 4; x++) g.px(x, y, (x * 7 + y * 13) % 23 == 0 ? 0xe9d8ae : 0xefe0ba); // card stock
        for (int x = 4; x < W - 4; x++) { g.px(x, 17, 0xd2bd8b); g.px(x, H - 5, 0xd2bd8b); } for (int y = 17; y < H - 4; y++) { g.px(4, y, 0xd2bd8b); g.px(W - 5, y, 0xd2bd8b); }
        for (int x = 10; x < W - 12; x += 9) for (int y = 0; y < 2; y++) g.rect(x, H - 11 + y * 3, 4, 2, (x * 31 + y * 17) % 5 < 2 ? 0xd9c595 : 0x5a4630); // punched rows along the bottom
        for (int[] c : new int[][]{{2, 2}, {W - 3, 2}, {2, H - 3}, {W - 3, H - 3}}) g.px(c[0], c[1], BRASS[7]);
        slot(g, 164, 43);
        // buttons (18x18): normal, hovered, selected at y 120
        for (int k = 0; k < 3; k++) { int x = k * 18, y = 120; int[] m = k == 2 ? BRASS : ANDESITE; g.rect(x, y, 18, 18, m[0]); g.plate(x + 1, y + 1, 16, 16, m, k == 1 ? 5 : 4); g.frame(x + 1, y + 1, 16, 16, m, k == 2 ? 3 : 7, k == 2 ? 6 : 2); }
        // small buttons (10x10): minus, plus, cross, in order (off, on); normal then hovered
        String[][] sm = {{"......", "......", ".####.", ".####.", "......", "......"}, {"..##..", "..##..", "######", "######", "..##..", "..##.."}, {"#....#", ".#..#.", "..##..", "..##..", ".#..#.", "#....#"},
            {"#.....", "#.####", "......", "#.....", "#.####", "......"}, {"#.....", "#.####", "......", "#.....", "#.####", "......"}};
        for (int k = 0; k < 5; k++) for (int hov = 0; hov < 2; hov++) { int x = 60 + k * 10, y = 120 + hov * 10; int[] m = k == 4 ? BRASS : ANDESITE; g.rect(x, y, 10, 10, m[0]); g.rect(x + 1, y + 1, 8, 8, m[hov == 1 ? 5 : 3]); g.frame(x + 1, y + 1, 8, 8, m, hov == 1 ? 7 : 6, 1); for (int j = 0; j < 6; j++) for (int i = 0; i < 6; i++) if (sm[k][j].charAt(i) == '#') g.px(x + 2 + i, y + 2 + j, 0xf7f0dc); }
        // job icons 16x16 at y 142
        Map<Character, Integer> p = new HashMap<>(); p.put('#', 0x2b1d14); p.put('o', 0xf4e6c2); p.put('b', BRASS[4]); p.put('B', BRASS[6]); p.put('d', BRASS[2]); p.put('g', 0x6f9f3d); p.put('G', 0x9ccb5a); p.put('w', 0xe2b13c); p.put('r', 0xc9483a); p.put('R', 0xe87a64); p.put('i', IRON[5]); p.put('I', IRON[7]); p.put('c', 0x5a93c9); p.put('n', WOOD[5]); p.put('N', WOOD[7]);
        String[][] ic = {
            {"................", "................", ".######.........", ".#NnNn#...##....", ".#nNnN#...#o#...", ".#NnNn#####oo#..", ".#nNnN#ooooooo#.", ".#NnNn#####oo#..", ".#nNnN#...#o#...", ".######...##....", "................", "...####...####..", "...#bb#...#bb#..", "...####...####..", "................", "................"},
            {"................", "..........####..", ".........#BBB#..", ".........#bbb#..", ".........#bdb#..", "..........###...", "..........#i#...", "..........#i#...", "...########i#...", "..#IIIIIIIIi#...", "..#iiiiiiiii#...", "...#########....", "...#n#..........", "...#n#..........", "...###..........", "................"},
            {"................", "......#...#.....", ".....#w#.#w#....", "....#wBw#wBw#...", "....#wBw#wBw#...", ".....#w#.#w#....", ".....#wG#w#.....", "...##.#G#G#.##..", "..#Gg##GgG##gG#.", "...#Gg#GgG#gG#..", "....#gggGggg#...", ".....##gGg##....", "...###########..", "...#nNnnNnnNn#..", "...###########..", "................"},
            {"................", "....##....##....", "...#rr#..#rr#...", "...#rr#..#rr#...", "...#Rr#..#Rr#...", "...#Rr#..#Rr#...", "...#Rr####Rr#...", "...#RrrrrrRr#...", "....#RRRRRR#....", ".....######.....", "................", ".....#..#..#....", "....#B##B##B#...", ".....#..#..#....", "................", "................"},
            {"................", "...........##...", "..........#RR#..", "..........#rr#..", ".........#i##...", "........#I#.....", ".......#I#......", "......#I#.......", ".....#I#........", "...###i####.....", "..#IIIIIIII#....", "..#iiiiiiii#....", "..#iiiiiiii#....", "..##########....", "................", "................"},
            {"................", "..........##....", ".........#I#....", "........#Ii#..#.", "........#ii#.#I#", "........#iii#ii#", ".........#iiii#.", "........#iii##..", ".......#iii#....", "......#iii#.....", ".....#iii#......", "....#iii#.......", "...#Iii#........", "...#ii#.........", "....##..........", "................"}};
        for (int k = 0; k < 6; k++) g.art(k * 16, 142, p, ic[k]);
        // guard, herd, route, fish
        p.put('x', 0xe8e2d2); p.put('X', 0xffffff); p.put('y', 0xbdb39c); p.put('f', 0x4a3426); p.put('F', 0x6b4c36); p.put('P', 0xe0a09a); p.put('s', 0x8d8879); p.put('S', 0x6b665a); p.put('u', 0x6fa8c8); p.put('U', 0xb5dcea); p.put('v', 0x3f7392); p.put('7', 0x8a5a32); p.put('8', 0xc08a55); p.put('L', 0xf4e6c2);
        String[][] more = {
            {"................", "..####....####..", "..#BB######BB#..", "..#BrrrRRiiib#..", "..#BrrRRRIiib#..", "..#BrrRRRIiib#..", "..#BrrrRRiiib#..", "..#bIIiibrrrd#..", "..#bIIIibrrRd#..", "...#bIiibrrd#...", "...#bIiibrrd#...", "....#bIibrd#....", ".....#bbbd#.....", "......#dd#......", ".......##.......", "................"},
            {"................", ".....######.....", "...##XXXXXX##...", "..#XXXxXXxXXx#..", ".##xXxxxxxxXx##.", "#FF#x######x#FF#", "#fFF#FFFFFF#FFf#", ".#ff#FFFFFF#ff#.", "..##F#XFFX#F##..", "...#F##FF##F#...", "...#FFFFFFFF#...", "....#FFFFFF#....", "....#fPPPPf#....", ".....#PffP#.....", "......####......", "................"},
            {"..........####..", ".........#RRrr#.", "........#RrXXrr#", "........#rrXXrr#", ".........#rrrr#.", "...#######rr##..", "..#oooooo##.#...", ".#oo######......", ".#oo#########...", "..#ooooooooo#...", "...#######ooo#..", ".........##oo#..", ".####.####ooo#..", "#wBB##ooooooo#..", "#BBb##oooooo#...", ".####.######...."},
            {"...........###..", "..........#88#..", ".........#87#L..", "........#87#.L..", ".......#87#..L..", "......#87#..###.", ".....#87#..#UUu#", "....#87#...#U#U#", "...#87#....#Uuu#", "..#87#.....#Uuv#", ".#87#......#Uuv#", ".###.......#uuv#", "............#uv#", "...........#uuv#", "..........#u##v#", "...........#..#."}};
        for (int k = 0; k < more.length; k++) g.art((6 + k) * 16, 142, p, more[k]);
        // more small buttons: record, finish, add a stop, cull off and on, rebuild on and off
        p.put('k', 0x2b1d14); p.put('m', 0x8c2c22); p.put('1', 0xb9b3a2); p.put('2', 0x4c4a43); p.put('5', 0x79d04a); p.put('6', 0x6fb8e6);
        String[][] tools = {{"........", "..rrrr..", ".rRRrrr.", ".rRrrrr.", ".rrrrrr.", ".rrrrrm.", "..rrmm..", "........"}, {"........", "nXXkkXX.", "nXXkkXX.", "nkkXXkk.", "nkkXXkk.", "n.......", "n.......", "n......."}, {"..rrrr..", ".rrXXrr.", ".rXXXXr.", ".rrXXrr.", "..rrrr..", "...rm...", "...rm...", "........"},
            {"2222222.", "2111212.", "2111112.", "2111112.", "22222212", "....2112", ".....212", "......22"}, {"kkkkkkk.", "kXXXkXk.", "kIIIIIk.", "kiiiiik.", "kkkkkkNk", "....kNnk", ".....knk", "......kk"},
            {"RRRRoRRR", "rrrrorrr", "oooooooo", "RRoRRRRo", "rrorrrro", "oooooooo", "RRRRoRRR", "rrrrorrr"}, {"11......", "11......", "222.....", "11211...", "11211..1", "22222222", "11112111", "11112111"},
            // waits for its owner / goes on without them, then first job / spare-time job
            {"...22...", "..2112..", "..2112..", "...22...", "..2222..", ".211112.", ".211112.", ".222222."}, {".kk.k...", "kXXk5k..", "kXXk55k.", ".kkk555k", "kXXk55k.", "kXXk5k..", "kXXkk...", ".kk....."},
            {".22222..", ".21112..", ".211122.", ".211112.", ".211112.", ".211112.", ".222222.", "........"}, {"kkkkk...", "kXXXk...", "kXXkkkkk", "kXXk666k", "kXXk6X6k", "kkkk666k", "...k6X6k", "...kkkkk"},
            // a route by car / on foot
            {"........", "..2222..", ".211112.", "22222222", "21111112", "22222222", ".22..22.", "........"}, {"..kkk...", "..kXk...", "..kXk...", "..kXkk..", "..kXXXk.", ".kXXXXXk", ".kkkkkkk", "........"},
            // brings things anywhere / each to its own kind
            {"22222222", "2.1..1.2", "21..1..2", "22222222", "22222222", "2..1..12", "2.1..1.2", "22222222"}, {"kkkkkkkk", "k5.5.5.k", "k5.5.5.k", "kkkkkkkk", "kkkkkkkk", "k6.6.6.k", "k6.6.6.k", "kkkkkkkk"},
            // an area round a mark / between two corners
            {"22222222", "2......2", "2......2", "2..11..2", "2..11..2", "2......2", "2......2", "22222222"}, {"55kkkkkk", "55.....k", "k......k", "k......k", "k......k", "k......k", "k.....55", "kkkkkk55"}};

        for (int k = 0; k < tools.length; k++) for (int hov = 0; hov < 2; hov++) { int x = 110 + k * 10, y = 120 + hov * 10; if (k > 12) /* the row is full */ { x -= 180; y += 40; } int[] m = k == 4 || k == 5 || k == 8 || k == 10 || k == 12 || k == 14 || k == 16 ? BRASS : ANDESITE; g.rect(x, y, 10, 10, m[0]); g.rect(x + 1, y + 1, 8, 8, m[hov == 1 ? 5 : 3]); g.frame(x + 1, y + 1, 8, 8, m, hov == 1 ? 7 : 6, 1); if (k == 5) /* the wall hides its plate, so it lights up itself */ { p.put('R', hov == 1 ? 0xffab94 : 0xe87a64); p.put('r', hov == 1 ? 0xe5674f : 0xc9483a); } g.art(x + 1, y + 1, p, tools[k]); }
        // point markers 8x8 at y 160: take, deposit, work, watch, seat
        int[][] mk = {{0x4f8fd0, 0x8fc4f0}, {0xd88a2e, 0xf6c06a}, {0x6f9f3d, 0xa9d46a}, {0xc4583e, 0xf0a088}, {0x8a5fc4, 0xc4a4ec}}; for (int k = 0; k < mk.length; k++) { g.rect(k * 8, 160, 8, 8, 0x2b1d14); g.rect(k * 8 + 1, 161, 6, 6, mk[k][0]); g.rect(k * 8 + 1, 161, 6, 2, mk[k][1]); }
        // speedometer 30x18 at y 176, centre 15 / 14.5: green, yellow, red round the edge
        for (int y = 0; y < 18; y++) for (int x = 0; x < 30; x++) { double dx = x + .5 - 15, dy = y + .5 - 14.5, d = Math.hypot(dx, dy); if (d > 14.2 || dy > 3) continue;
            double a = Math.atan2(-dy, -dx) / Math.PI; int c = d > 13.2 || dy > 2 ? BRASS[0] : d > 11.6 ? BRASS[dx + dy < -8 ? 7 : dx + dy < 2 ? 5 : 3] : dy > .6 ? BRASS[3] : d > 9.4 ? (a < .5 ? 0x7fae5a : a < .78 ? 0xe2b13c : 0xc9483a) : 0xf6ead0; g.px(x, 176 + y, c); }
        for (int k = 0; k <= 8; k++) { double a = Math.PI * k / 8; g.px((int) Math.round(14.5 - 8.4 * Math.cos(a)), (int) Math.round(176 + 14 - 8.4 * Math.sin(a)), 0x5a4630); }
        // the slider's knob 7x9, normal and pointed at, and its rail 148x9 at y 196
        for (int k = 0; k < 2; k++) { int x = 32 + 8 * k; g.rect(x, 176, 7, 9, BRASS[0]); g.rect(x + 1, 177, 5, 7, BRASS[k == 0 ? 4 : 5]); g.frame(x + 1, 177, 5, 7, BRASS, k == 0 ? 6 : 7, 2); g.rect(x + 3, 178, 1, 5, BRASS[k == 0 ? 1 : 2]); }
        g.rect(0, 199, 148, 4, IRON[0]); g.rect(1, 200, 146, 2, IRON[3]); for (int x = 1; x < 147; x++) { g.px(x, 200, IRON[2]); g.px(x, 202, 0xd2bd8b); } for (int x : new int[]{0, 147}) g.rect(x, 198, 1, 6, BRASS[3]);
        g.save("gui/punch_card");
        // player inventory panel
        Img v = new Img(256, 256, 32); v.rect(0, 0, 176, 100, ANDESITE[0]); v.rect(1, 1, 174, 98, ANDESITE[5]); v.frame(1, 1, 174, 98, ANDESITE, 7, 2); v.rect(4, 4, 168, 92, ANDESITE[4]);
        for (int r = 0; r < 4; r++) for (int c = 0; c < 9; c++) slot(v, 7 + c * 18, r == 3 ? 75 : 17 + r * 18); v.save("gui/player_inventory");
    }
    /** the panel behind the looks: a stage, a tray for tiles, and a row of hats */
    static void picker() throws IOException {
        Img g = new Img(512, 256, 33); int W = 305, H = 207, B = 203; g.rect(0, 0, W, H, BRASS[0]); g.frame(1, 1, W - 2, H - 2, BRASS, 6, 2); g.rect(2, 2, W - 4, H - 4, BRASS[4]); g.rect(3, 3, W - 6, H - 6, BRASS[1]);
        g.rect(4, 4, W - 8, 13, 0x4a3426); for (int i = 0; i < W - 8; i++) { g.px(4 + i, 4, 0x5e4432); g.px(4 + i, 16, 0x2b1d14); }
        for (int y = 17; y < H - 4; y++) for (int x = 4; x < W - 4; x++) g.px(x, y, ANDESITE[y == H - 5 ? 2 : 3]);
        // a dark stage on the left and a dark tray on the right, where the screen draws its tiles
        for (int[] q : new int[][]{{6, 35, 86, 165}, {94, 35, 205, 165}}) { int x = q[0], y = q[1], w = q[2], h = q[3]; g.rect(x, y, w, h, IRON[0]); g.rect(x + 1, y + 1, w - 1, h - 1, ANDESITE[6]); g.rect(x + 1, y + 1, w - 2, h - 2, x == 6 ? 0x3c3f45 : 0x26282c); if (x == 6) { for (int k = 0; k < 40; k++) g.rect(x + 1, y + 1 + k, w - 2, 1, 0x33363b); for (int k = 105; k < 151; k++) g.rect(x + 1, y + 1 + k, w - 2, 1, 0x46494f); g.rect(x + 1, y + 152, w - 2, 12, 0x4a3426); g.rect(x + 1, y + 152, w - 2, 1, 0x2b1d14); } }
        for (int[] c : new int[][]{{2, 2}, {W - 3, 2}, {2, H - 3}, {W - 3, H - 3}}) g.px(c[0], c[1], BRASS[7]);
        // the row of hats: eight buttons, and what is on them at y 238
        g.rect(0, B, W, 34, 0); for (int y = B; y < B + 34; y++) for (int x = 0; x < W; x++) g.clear(x, y);
        g.rect(0, B, W, 29, BRASS[0]); g.rect(1, B, 1, 28, BRASS[5]); g.rect(W - 2, B, 1, 28, BRASS[3]); g.rect(2, B, W - 4, 27, BRASS[4]); g.rect(1, B + 27, W - 2, 1, BRASS[2]); g.rect(3, B, W - 6, 26, BRASS[1]); g.rect(4, B, W - 8, 25, ANDESITE[3]); g.rect(4, B + 24, W - 8, 1, ANDESITE[2]);
        for (int c = 0; c < 8; c++) { int x = 37 + c * 29; g.rect(x, B + 1, 28, 22, IRON[0]); g.rect(x + 1, B + 2, 26, 20, 0x3c3f45); g.rect(x + 1, B + 2, 26, 7, 0x33363b); }
        for (int[] c : new int[][]{{2, B + 26}, {W - 3, B + 26}}) g.px(c[0], c[1], BRASS[7]);
        Map<Character, Integer> p = new HashMap<>(); p.put('#', 0x1b1410); p.put('b', BRASS[4]); p.put('B', BRASS[6]); p.put('d', BRASS[2]); p.put('r', 0x9a3b30); p.put('s', 0xcaa95e); p.put('S', 0xe6cd8d); p.put('y', 0xd6a63a); p.put('Y', 0xebc866); p.put('w', 0xd8d5c9); p.put('W', 0xf7f6f0); p.put('n', 0x35455c); p.put('N', 0x5a7190); p.put('i', IRON[4]); p.put('I', IRON[6]); p.put('k', 0x312d37); p.put('K', 0x544d5b); p.put('c', COPPER[5]); p.put('x', 0xc9483a);
        String[][] ic = {
            {"................", "................", "................", "....xx....xx....", "....xxx..xxx....", ".....xxxxxx.....", "......xxxx......", "......xxxx......", ".....xxxxxx.....", "....xxx..xxx....", "....xx....xx....", "................", "................", "................"},
            {"................", "......#BB#......", "...##.#Bb#.##...", "..#Bb##bb##bb#..", "..#bBBbbbbbbd#..", "...#Bb####bb#...", ".###b#....#b###.", ".#Bb#......#bd#.", ".###b#....#b###.", "...#bb####bd#...", "..#bbbbbbbbdd#..", "..#bd##bb##dd#..", "...##.#bd#.##...", "......####......"},
            {"................", "................", "................", "................", ".....######.....", "....#SSSSss#....", "....#Sssssr#....", "....#rrrrrr#....", ".####rrrrrr####.", "#SSSSsssssssssd#", ".#ddssssssssdd#.", "..############..", "................", "................"},
            {"................", "................", "................", "......####......", "....##YYYY##....", "...#YYyYYyyy#...", "..#YYyyYYyyyy#..", "..#YyyyWWyyyd#..", "..#YyyyWWyyyd#..", ".##############.", ".#YYYyyyyyyydd#.", "..############..", "................", "................"},
            {"................", "................", "................", "..############..", ".#WWWWnBnWWWww#.", ".#WWWnBBBnwwww#.", "..#wwwwwwwwww#..", "...#BbBbBbBb#...", "...#nnnnnnnn#...", "..#KKKKkkkkkk#..", "...##########...", "................", "................", "................"},
            {"................", "................", "......####......", "....##BBbb##....", "...#IIIIiiii#...", "...#IIiiiiii#...", "..#IIiiiiiiii#..", "..#BiiBiiBiib#..", ".##############.", "#IIIiiiiiiiiiii#", ".##############.", "................", "................", "................"},
            {"................", "....########....", "....#KKKkkk#....", "....#Kkkkkk#....", "....#Kkkkkk#....", "....#Kkkkkk#....", "....#Kkkkkk#....", "....#ccccBB#....", "....#ccccBB#....", ".##############.", ".#KKKkkkkkkkkk#.", "..############..", "................", "................"},
            {"................", "................", "................", "...##########...", "..#wNwNwNwNwN#..", ".#NwNwNwNwNwNw#.", ".#nwnwnwnwnwnw#.", "..#NNNNccnnnn#..", "..#nnnnnnnnnn#..", "...#######NNN##.", ".........#nnnnn#", "..........#####.", "................", "................"}};
        for (int k = 0; k < 8; k++) g.art(k * 16, 238, p, ic[k]);
        g.save("gui/looks");
    }
    static final int[] CLOTH = {0x16323a, 0x1d4049, 0x255059, 0x2e6069, 0x38707a, 0x45838c};
    /** the handbook: a bound book lying open, 312 x 218, and below it what moves: bookmarks, arrows and the arrow of a recipe. And its picture in the inventory. */
    static void handbook() throws IOException {
        Img g = new Img(512, 256, 77); int W = 312, H = 218;
        g.rect(0, 0, W, H, CLOTH[0]); g.rect(1, 1, W - 2, H - 2, CLOTH[2]);
        for (int y = 1; y < H - 1; y++) for (int x = 1; x < W - 1; x++) if (g.r.nextInt(5) == 0) g.px(x, y, CLOTH[g.r.nextBoolean() ? 1 : 3]);
        for (int x = 1; x < W - 1; x++) { g.px(x, 1, CLOTH[4]); g.px(x, H - 2, CLOTH[1]); } for (int y = 1; y < H - 1; y++) { g.px(1, y, CLOTH[4]); g.px(W - 2, y, CLOTH[1]); }
        for (int c = 0; c < 4; c++) for (int j = 0; j < 9; j++) for (int i = 0; i < 9 - j; i++) { // brass corners
            int x = c % 2 == 0 ? i : W - 1 - i, y = c < 2 ? j : H - 1 - j; g.px(x, y, i == 0 || j == 0 ? BRASS[1] : i + j == 8 ? BRASS[2] : i == 1 || j == 1 ? BRASS[c == 0 ? 6 : 5] : BRASS[4]); }
        for (int c = 0; c < 4; c++) g.px(c % 2 == 0 ? 3 : W - 4, c < 2 ? 3 : H - 4, BRASS[1]);
        g.rect(W / 2 - 6, 0, 12, H, CLOTH[1]); g.rect(W / 2 - 6, 0, 1, H, CLOTH[0]); g.rect(W / 2 + 5, 0, 1, H, CLOTH[0]);
        int[] paper = {0xb99a5e, 0xd8c08b, 0xe9d6a8, 0xf1e1b8, 0xf6e9c6, 0xfaf0d3};
        for (int p = 0; p < 2; p++) { int x0 = p == 0 ? 6 : W / 2, x1 = p == 0 ? W / 2 : W - 6;
            for (int k = 0; k < 3; k++) { int a = p == 0 ? x0 + k : x0, b = p == 0 ? x1 : x1 - k; g.rect(a, 6 + (k > 0 ? 0 : 1), b - a, H - 12 - k - (k > 0 ? 0 : 1), k % 2 == 0 ? paper[0] : paper[2]); } // the edges of the pages below
            int a = p == 0 ? x0 + 3 : x0, b = p == 0 ? x1 : x1 - 3;
            for (int y = 6; y < H - 9; y++) for (int x = a; x < b; x++) { int d = p == 0 ? x1 - 1 - x : x - x0, t = d == 0 ? 0 : d < 3 ? 1 : d < 6 ? 2 : d < 11 ? 3 : 4; if (d > 12 && g.r.nextInt(38) == 0) t += g.r.nextInt(3) == 0 ? 1 : -1; g.px(x, y, paper[t]); } }
        for (int y = H - 9; y < H - 3; y++) for (int x = W / 2 + 62; x < W / 2 + 69; x++) g.px(x, y, x == W / 2 + 62 ? 0xc2543f : x == W / 2 + 68 ? 0x7c2a1d : 0xa33b2a); // a ribbon between the pages
        for (int s = 0; s < 2; s++) { int x = s * 26; int[] m = s == 0 ? new int[]{0x8a6a3a, 0xd8c08b, 0xe3cf9f} : new int[]{0xb99a5e, 0xfaf0d3, 0xf6e9c6};
            g.rect(x + 1, 220, 22, 1, m[0]); g.rect(x, 221, 24, 19, m[0]); g.rect(x + 1, 221, 22, 19, m[2]); g.rect(x + 1, 221, 22, 1, m[1]); g.rect(x + 1, 221, 1, 19, m[1]); }
        for (int h = 0; h < 2; h++) for (int d = 0; d < 2; d++) { int x = 52 + d * 20, y = 220 + h * 11, m = h == 0 ? 0xa8864c : 0xc98212, k = h == 0 ? 0x7a5c2e : 0x8a4f12;
            for (int i = 0; i < 18; i++) for (int j = 0; j < 9; j++) { int q = d == 0 ? i : 17 - i; boolean head = q < 7 && Math.abs(j - 4) <= q * 4 / 6, shaft = q >= 7 && j > 2 && j < 6; if (head || shaft) g.px(x + i, y + j, j > 4 ? k : m); } }
        for (int i = 0; i < 22; i++) for (int j = 0; j < 15; j++) { int q = 21 - i; if (q < 8 && Math.abs(j - 7) <= q || q >= 8 && j > 5 && j < 9) g.px(92 + i, 220 + j, 0xb99a5e); }
        g.save("gui/handbook");
        Map<Character, Integer> q = new HashMap<>(); for (int i = 0; i < 8; i++) q.put((char) ('0' + i), BRASS[i]); for (int i = 0; i < 6; i++) q.put((char) ('a' + i), CLOTH[i]);
        q.put('P', 0xf6e9c6); q.put('Q', 0xd8c08b); q.put('X', 0xc2543f); q.put('Y', 0x7c2a1d);
        g = new Img(16, 16, 2); g.art(0, 0, q, // a book in blue cloth with brass corners, a winding key on the cover and a red ribbon
            "................", "..aaaaaaaaaaa...", ".a56eeeeeee65aP.", ".a5eddddddde5bQ.", ".aedd55d55dddbP.", ".aed5dd5dd5ddbQ.", ".aed5dd5dd5ddbP.", ".aedd55555dddbQ.", ".aeddddd5ddddbP.", ".aeddddd5ddddbQ.", ".aedddd445dddbP.", ".a4cccccccccbbQ.", ".a34cccccccb43P.", "..aaaaaaaaaaXY..", "...QPQPQPQPQXY..", "............X...");
        g.save("item/handbook");
    }
    static void slot(Img g, int x, int y) { g.rect(x, y, 18, 18, ANDESITE[7]); g.rect(x, y, 17, 17, IRON[0]); g.rect(x + 1, y + 1, 16, 16, 0x6b6f6c); }

    // ---------------------------------------------------------------- generated files
    static String RES, JAVA;
    static String f(double v) { return v == Math.rint(v) ? Integer.toString((int) v) : String.format(Locale.ROOT, "%.3f", v).replaceAll("\\.?0+$", ""); }

    /** block-model version of the standing pose, so the item shows the real figure without any custom item renderer */
    private static double tall = 1;
    /** When set, only these parts are in the item: a Cogling still on the assembly line. */
    static Set<String> only;
    static void itemModel(String file, String sheet, String overrides, int texH) throws IOException {
        tall = texH / 64.0; StringBuilder e = new StringBuilder(); double k = 0.8;
        for (Part p : PARTS.values()) { if (p.name.equals("fine_key") || p.name.equals("needle") || only != null && !only.contains(p.name)) continue;
            double ox = 0, oy = 0, oz = 0; for (Part q = p; q != null; q = q.parent == null ? null : PARTS.get(q.parent)) { ox += q.px; oy += q.py; oz += q.pz; }
            for (Cube c : p.cubes) { if (p.ry > 90) { /* 135 degrees = a 90 degree bar turned by 45 */ }
                double x0 = c.x - c.grow, x1 = c.x + c.w + c.grow, y0 = c.y - c.grow, y1 = c.y + c.h + c.grow, z0 = c.z - c.grow, z1 = c.z + c.d + c.grow; int w = c.w, d = c.d, h = c.h, u = c.u, v = c.v;
                String rot = ""; boolean quarter = p.ry >= 90; if (quarter) { double a = x0; x0 = z0; z0 = -x1; double b = z1; x1 = b; z1 = -a; double t0 = Math.min(z0, z1), t1 = Math.max(z0, z1); z0 = t0; z1 = t1; }
                // entity space is y down and x mirrored: flip into block space, front stays at -z
                double X0 = 8 - k * (ox + x1), X1 = 8 - k * (ox + x0), Y0 = k * (24 - oy - y1), Y1 = k * (24 - oy - y0), Z0 = 8 + k * (oz + z0), Z1 = 8 + k * (oz + z1);
                if (Math.abs(Math.abs(p.ry % 90) - 45) < 1) rot = String.format(Locale.ROOT, ",\"rotation\":{\"origin\":[%s,%s,%s],\"axis\":\"y\",\"angle\":45}", f(8 - k * ox), f(k * (24 - oy)), f(8 + k * oz));
                if (p.rx != 0 || p.rz != 0) { boolean about = p.rx != 0; double q = Math.rint((about ? -p.rx : p.rz) / 22.5) * 22.5; if (q != 0) rot = String.format(Locale.ROOT, ",\"rotation\":{\"origin\":[%s,%s,%s],\"axis\":\"%s\",\"angle\":%s}", f(8 - k * ox), f(k * (24 - oy)), f(8 + k * oz), about ? "x" : "z", f(q)); }
                if (e.length() > 0) e.append(",\n    ");
                e.append(String.format(Locale.ROOT, "{\"from\":[%s,%s,%s],\"to\":[%s,%s,%s]%s,\"faces\":{", f(X0), f(Y0), f(Z0), f(X1), f(Y1), f(Z1), rot));
                String[] n = quarter ? new String[]{"west", "east", "north", "south"} : new String[]{"north", "south", "west", "east"};
                String fs = face("up", u + d + w, v + d, u + d, v, quarter) + "," + face("down", u + d + 2 * w, v, u + d + w, v + d, quarter);
                if (h > 0) fs += "," + face(n[0], u + d + w, v + d, u + d, v + d + h, false, true) + "," + face(n[1], u + 2 * d + 2 * w, v + d, u + 2 * d + w, v + d + h, false, true) + "," + face(n[2], u + 2 * d + w, v + d, u + d + w, v + d + h, false, true) + "," + face(n[3], u + d, v + d, u, v + d + h, false, true);
                e.append(fs).append("}}"); } }
        write(RES + "models/item/" + file + ".json", "{\n  \"credit\": \"generated by tools/ArtGen.java\",\n  \"gui_light\": \"front\",\n  \"texture_size\": [64, " + texH + "],\n  \"textures\": {\"0\": \"create_coglings:item/" + sheet + "\", \"particle\": \"create_coglings:item/" + sheet + "\"},\n  \"elements\": [\n    " + e + "\n  ],\n  \"display\": {\n"
            + "    \"gui\": {\"rotation\": [18, 205, 0], \"translation\": [0, -0.5, 0], \"scale\": [0.92, 0.92, 0.92]},\n    \"ground\": {\"translation\": [0, 2, 0], \"scale\": [0.5, 0.5, 0.5]},\n    \"fixed\": {\"rotation\": [0, 180, 0], \"scale\": [0.85, 0.85, 0.85]},\n    \"head\": {\"translation\": [0, 13, 0]},\n"
            + "    \"thirdperson_righthand\": {\"rotation\": [60, 180, 0], \"translation\": [0, 2.5, 1], \"scale\": [0.45, 0.45, 0.45]},\n    \"firstperson_righthand\": {\"rotation\": [0, 200, 0], \"translation\": [0, 2, 0], \"scale\": [0.5, 0.5, 0.5]},\n    \"firstperson_lefthand\": {\"rotation\": [0, 160, 0], \"translation\": [0, 2, 0], \"scale\": [0.5, 0.5, 0.5]}\n  }" + overrides + "\n}\n");
    }
    static String face(String n, double u0, double v0, double u1, double v1, boolean turn) { return face(n, u0, v0, u1, v1, turn, false); }
    static String face(String n, double u0, double v0, double u1, double v1, boolean turn, boolean mirror) {
        if (mirror) { double t = u0; u0 = u1; u1 = t; } // seen from outside the picture reads left to right again
        return String.format(Locale.ROOT, "\"%s\":{\"uv\":[%s,%s,%s,%s]%s,\"texture\":\"#0\"}", n, f(u0 / 4), f(v0 / 4 / tall), f(u1 / 4), f(v1 / 4 / tall), turn ? ",\"rotation\":90" : ""); }
    /** the same shape as plain data, for the web preview */
    static void json(String out) throws IOException { StringBuilder s = new StringBuilder("["); for (Part p : PARTS.values()) { if (s.length() > 1) s.append(","); s.append("{\"n\":\"").append(p.name).append("\",\"p\":").append(p.parent == null ? "null" : "\"" + p.parent + "\"").append(",\"o\":[").append(f(p.px)).append(",").append(f(p.py)).append(",").append(f(p.pz)).append("],\"ry\":").append(f(p.ry)).append(",\"c\":[");
        for (int i = 0; i < p.cubes.size(); i++) { Cube c = p.cubes.get(i); if (i > 0) s.append(","); s.append("[").append(c.u).append(",").append(c.v).append(",").append(f(c.x)).append(",").append(f(c.y)).append(",").append(f(c.z)).append(",").append(c.w).append(",").append(c.h).append(",").append(c.d).append(",").append(f(c.grow)).append("]"); } s.append("]}"); } write(out, s.append("]").toString()); }
    static void write(String f, String s) throws IOException { Path p = Paths.get(f); Files.createDirectories(p.getParent()); Files.writeString(p, s); }

    public static void main(String[] a) throws Exception {
        String root = a.length > 0 ? a[0] : "."; RES = root + "/src/main/resources/assets/create_coglings/"; JAVA = root + "/src/main/java/net/coglings/";
        shape(); block(); items(); upgrades(); packItems(); gadgets(); hats(); felt(); umbrella(); badges(); cardboard(); board(); cubby(); pole(); gui(); picker(); handbook(); json(root + "/build/cogling-shape.json");
        System.out.println("art written to " + RES);
    }
}
