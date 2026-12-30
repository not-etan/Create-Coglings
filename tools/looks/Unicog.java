import java.io.IOException;
import java.util.Map;

/** Unicog: a courier that balances on one toothed wheel. Andesite head and fork, brass gearbox, painted cap, visor, shoulders and mudguard. */
public class Unicog extends LookKit {
    static final int[] B = ArtGen.BRASS, A = ArtGen.ANDESITE, C = ArtGen.COPPER, W = ArtGen.WOOD, I = ArtGen.IRON, P = ArtGen.PAINT;

    void shape() {
        // the wheel: a stepped round disc (five slabs that share one drawn face), hub, axle and eight teeth; 11 across, axle 5.5 above the ground
        part("wheel", null, 0, 18.5, 0).c(46, 46, -2, -4.5, -2.5, 4, 9, 5)
            .c(32, 50, -2, -3.5, 2.5, 4, 7, 1).c(32, 50, -2, -3.5, -3.5, 4, 7, 1).c(32, 58, -2, -2.5, 3.5, 4, 5, 1).c(32, 58, -2, -2.5, -4.5, 4, 5, 1)
            .c(0, 54, -2.5, -2, -2, 5, 4, 4, -0.1).c(32, 38, -4, -1, -1, 8, 2, 2, -0.05);
        part("wheel_teeth", "wheel", 0, 0, 0).c(28, 23, -1.5, -5.5, -1, 3, 1, 2).c(28, 23, -1.5, 4.5, -1, 3, 1, 2).c(28, 26, -1.5, -1, -5.5, 3, 2, 1).c(28, 26, -1.5, -1, 4.5, 3, 2, 1);
        for (int a = -1; a < 2; a += 2) for (int b = -1; b < 2; b += 2) ArtGen.PARTS.get("wheel_teeth").c(38, 25, -1.5, a * 3.4 - .5, b * 3.4 - .5, 3, 1, 1, 0.15);
        spin("wheel", "walk", "x", 0.57);

        // body: turns about the axle, so it leans like a rider on a unicycle
        part("body", null, 0, 18.5, 0).c(0, 11, -4, -9.5, -3, 8, 6, 6).c(0, 23, -4, -3.5, -2.5, 8, 1, 5)
            .c(58, 16, -3.6, -2.7, -1, 1, 3, 2).c(58, 16, 2.6, -2.7, -1, 1, 3, 2).c(42, 18, -3.6, -1.5, -1.5, 1, 3, 3, 0.1).c(42, 18, 2.6, -1.5, -1.5, 1, 3, 3, 0.1)
            .c(28, 11, -2.5, -9.4, -3.7, 5, 5, 1).c(44, 42, -3, -4.6, -5.6, 6, 1, 3);
        part("needle", "body", 0, -6.9, -3.76).c(60, 21, -0.5, -1.5, 0, 1, 2, 0);
        part("neck", "body", 0, -9.5, 0).c(52, 5, -1.5, -1, -1.5, 3, 1, 3);
        part("head", "body", 0, -10.5, 0).c(0, 0, -5, -5, -3, 10, 5, 6).c(32, 5, -4.5, -4.2, -4.6, 4, 4, 2).c(32, 5, 0.5, -4.2, -4.6, 4, 4, 2)
            .c(32, 0, -5, -5.2, -6, 10, 1, 4, 0.15).c(44, 5, -5.7, -4, -1.5, 1, 3, 3).c(44, 5, 4.7, -4, -1.5, 1, 3, 3);
        part("cap", "head", 0, -5, 0).c(32, 31, -4, -1, -2.8, 8, 1, 6).c(0, 48, -1, -2, -1, 2, 1, 2);
        for (int s = -1; s < 2; s += 2) part(s < 0 ? "right_arm" : "left_arm", "body", 5.45 * s, -7.7, 0).c(8, 48, -1.5, -1.5, -1.5, 3, 3, 3).c(50, 24, -1, 1.5, -1, 2, 4, 2)
            .c(20, 48, -1.5, 4.5, -1.5, 3, 2, 3).c(50, 19, -1.5, 6.5, -0.5, 1, 3, 1).c(50, 19, 0.5, 6.5, -0.5, 1, 3, 1);
        ArtGen.PARTS.get("body").c(0, 30, -1.5, -6.85, 2.95, 3, 3, 1, -0.05); // the bearing of the key, above the wheel
        part("key", "body", 0, -5, 3).c(40, 46, -0.5, -0.5, -0.4, 1, 1, 2, -0.02).c(40, 46, -0.5, -0.5, 0.6, 1, 1, 2).c(0, 42, -4.5, -2.5, 2.55, 9, 5, 1);
        part("fine_key", "body", 0, -5, 3).c(40, 46, -0.5, -0.5, -0.4, 1, 1, 2, -0.02).c(40, 46, -0.5, -0.5, 0.6, 1, 1, 2).c(20, 42, -4.5, -2.5, 2.55, 9, 5, 1);
    }

    /** calm metal: lit top and left, dark bottom and right, no speckle */
    static void metal(ArtGen.Img i, int x, int y, int w, int h, int[] m, int mid) {
        for (int b = 0; b < h; b++) for (int a = 0; a < w; a++) { int t = mid; if (h > 1) t += b == 0 ? 1 : b == h - 1 ? -1 : 0; if (w > 2) t += a == 0 && b < h - 1 ? 1 : a == w - 1 && b > 0 ? -1 : 0; i.px(x + a, y + b, m[Math.max(0, Math.min(7, t))]); } }
    /** picture from text: 0-7 = tones of ramp m, a-h = iron, A-H = brass, anything else stays as it is */
    static void map(ArtGen.Img i, int x, int y, int[] m, String... rows) { for (int b = 0; b < rows.length; b++) for (int a = 0; a < rows[b].length(); a++) { char c = rows[b].charAt(a); if (c >= '0' && c <= '7') i.px(x + a, y + b, m[c - '0']); else if (c >= 'a' && c <= 'h') i.px(x + a, y + b, I[c - 'a']); else if (c >= 'A' && c <= 'H') i.px(x + a, y + b, B[c - 'A']); } }
    void metal(int u, int v, int w, int h, int d, int[] m, int mid) { ArtGen.box(skin, u, v, w, h, d, (i, s, x, y, a, b) -> metal(i, x, y, a, b, m, s.equals("bottom") ? mid - 2 : mid)); }

    /** colour of the wheel's side at pixel (y, z) from the axle: bright rim, sunken web with four spokes, all round */
    static int wheel(int y, int z) { double r = Math.hypot(y, z); if (r > 3.5) return W[Math.min(Math.abs(y), Math.abs(z)) == 1 ? 6 : 7]; return y == 0 || z == 0 ? W[5] : r > 2 ? W[1] : W[2]; }
    void slab(int u, int v, int h, int d, int z0) { ArtGen.box(skin, u, v, 4, h, d, (i, s, x, y, w, k) -> { for (int b = 0; b < k; b++) for (int a = 0; a < w; a++) i.px(x + a, y + b, s.equals("right") || s.equals("left") ? wheel(b - h / 2, z0 + a) : W[a == 0 || a == 3 ? 6 : 4]); }); }

    void draw() {
        metal(0, 30, 3, 3, 1, B, 4);
        // ---- wheel
        slab(46, 46, 9, 5, -2); slab(32, 50, 7, 1, 3); slab(32, 58, 5, 1, 4);
        metal(0, 54, 5, 4, 4, B, 4); for (int x : new int[]{0, 9}) map(skin, x, 58, B, "2552", "5445", "5434", "2432");
        metal(32, 38, 8, 2, 2, B, 4); for (int x : new int[]{32, 42}) map(skin, x, 40, B, "75", "53");
        metal(28, 23, 3, 1, 2, B, 5); metal(28, 26, 3, 2, 1, B, 5); metal(38, 25, 3, 1, 1, B, 5);
        // ---- fork
        metal(0, 23, 8, 1, 5, A, 4); metal(58, 16, 1, 3, 2, A, 4); metal(42, 18, 1, 3, 3, A, 5);
        for (int x : new int[]{42, 46}) map(skin, x, 21, A, "565", "6b4", "343");
        // ---- gearbox
        ArtGen.box(skin, 0, 11, 8, 6, 6, (i, s, x, y, w, h) -> { switch (s) {
            case "front" -> map(i, x, y, B, "76666665", "64444443", "54444443", "54444443", "44444442", "32222221");
            case "back" -> map(i, x, y, B, "76666665", "64444443", "54333343", "54dccd43", "44baab42", "32baab21");
            case "top" -> map(i, x, y, B, "66666666", "65555554", "65333354", "65333354", "65555554", "54444443");
            case "bottom" -> metal(i, x, y, w, h, B, 2);
            default -> map(i, x, y, B, "766665", "644443", "644443", "544443", "535352", "322221"); } });
        ArtGen.box(skin, 28, 11, 5, 5, 1, (i, s, x, y, w, h) -> { metal(i, x, y, w, h, B, 3); if (w == 5 && h == 5) i.art(x, y, Map.of('c', B[4], 'o', A[2], 'O', A[7], 'w', 0xf6ecd2, 'k', 0xdccba2, 'g', 0x7fae5a, 'r', 0xc9483a, 'y', 0xe2b13c), "cOOOc", "Orygo", "Owwwo", "Okwko", "coooc"); });
        skin.px(60, 21, I[0]); skin.px(60, 22, I[1]); skin.px(61, 21, I[0]); skin.px(61, 22, I[1]);
        metal(52, 5, 3, 1, 3, I, 3);
        // ---- head: andesite, with the goggles' leather strap round it
        ArtGen.box(skin, 0, 0, 10, 5, 6, (i, s, x, y, w, h) -> { switch (s) {
            case "front" -> map(i, x, y, A, "3333333333", "5222222223", "5222GF2222", "5222DC2222", "4333333332");
            case "back" -> map(i, x, y, A, "7666666665", "6444444443", "5444444443", "5444444442", "3222222221");
            case "top" -> map(i, x, y, A, "6666666666", "6444444443", "6444444443", "6444444443", "6444444443", "5333333332");
            case "bottom" -> metal(i, x, y, w, h, A, 2);
            default -> map(i, x, y, A, "766665", "644443", "544443", "544442", "322221"); }
            if (h == 5 && !s.equals("front")) for (int a = 0; a < w; a++) { i.px(x + a, y + 2, W[5]); i.px(x + a, y + 3, W[2]); }
            if (s.equals("back")) map(i, x + 4, y + 2, B, "65", "42"); });
        ArtGen.box(skin, 32, 5, 4, 4, 2, (i, s, x, y, w, h) -> metal(i, x, y, w, h, B, s.equals("bottom") ? 2 : 4));
        int[][] eye = {{0, 0xffc65c, 0xffb648, 0}, {0xffd98a, 0xfff9e0, 0xffd27a, 0xf29a34}, {0xffc65c, 0xffd27a, 0xffb648, 0xe08328}, {0, 0xf29a34, 0xe08328, 0}};
        map(skin, 34, 7, B, "3..2", "....", "....", "2..1");
        for (int b = 0; b < 4; b++) for (int a = 0; a < 4; a++) if (eye[b][a] != 0) { skin.px(34 + a, 7 + b, eye[b][a]); glow.px(34 + a, 7 + b, eye[b][a]); }
        metal(44, 5, 1, 3, 3, B, 4); for (int x : new int[]{44, 48}) map(skin, x, 8, B, "464", "6b3", "432");
        // ---- paint: visor, cap, shoulders, mudguard
        ArtGen.box(paint, 32, 0, 10, 1, 4, (i, s, x, y, w, h) -> { if (h == 4) metal(i, x, y, w, h, P, s.equals("bottom") ? 1 : 5); else for (int a = 0; a < w; a++) i.px(x + a, y, P[a == 0 ? 6 : a == w - 1 ? 3 : 5]); });
        ArtGen.box(paint, 32, 31, 8, 1, 6, (i, s, x, y, w, h) -> { if (h == 6) map(i, x, y, P, "77777776", "76666665", "76444465", "76444465", "76666665", "65555554"); else metal(i, x, y, w, h, P, 4); });
        ArtGen.box(paint, 8, 48, 3, 3, 3, (i, s, x, y, w, h) -> metal(i, x, y, w, h, P, s.equals("bottom") ? 1 : 4));
        ArtGen.box(paint, 44, 42, 6, 1, 3, (i, s, x, y, w, h) -> metal(i, x, y, w, h, P, s.equals("bottom") ? 1 : 5));
        metal(0, 48, 2, 1, 2, B, 5);
        // ---- arms
        ArtGen.box(skin, 50, 24, 2, 4, 2, (i, s, x, y, w, h) -> { if (h == 4) map(i, x, y, I, "53", "64", "FD", "53"); else metal(i, x, y, w, h, I, 3); });
        metal(20, 48, 3, 2, 3, B, 4); metal(50, 19, 1, 3, 1, I, 5);
        // ---- keys: two-loop bow, brass and copper
        metal(40, 46, 1, 1, 2, I, 5);
        String[] bow = {".666.666.", "6..6.6..5", "6..5g5..5", "5..5.5..4", ".444.444."};
        for (int k = 0; k < 2; k++) { int u = 20 * k; int[] m = k == 0 ? B : C; map(skin, u + 1, 43, m, bow); map(skin, u + 11, 43, m, bow);
            for (int f = 0; f < 2; f++) for (int a : new int[]{1, 2, 3, 5, 6, 7}) skin.px(u + 1 + 9 * f + a, 42, m[f == 0 ? 5 : 3]);
            for (int b = 1; b < 4; b++) { skin.px(u, 43 + b, m[4]); skin.px(u + 10, 43 + b, m[4]); } }
    }
    public static void main(String[] a) throws IOException { new Unicog().run("unicog"); }
}
