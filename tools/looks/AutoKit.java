import java.util.*;

/** A look put together from blocks of a material. Heights are measured upwards from the ground, x and z from the middle; the places on the sheet are found by itself. */
public abstract class AutoKit extends LookKit {
    enum M { BRASS, PAINT, IRON, STONE, WOOD, CASING, BELT, LAMP, EYE, DIAL, GLASS, COPPER, GRILLE, KEY, FINE }
    record Slot(M m, int w, int h, int d) {}
    private record Put(ArtGen.Part p, int at, Slot s) {}
    private final List<Put> puts = new ArrayList<>();
    private final Map<String, double[]> from = new HashMap<>();
    private Map<Slot, int[]> place;
    private ArtGen.Part cur; private double ox, oy, oz;
    static final int[] B = ArtGen.BRASS, A = ArtGen.ANDESITE, C = ArtGen.COPPER, W = ArtGen.WOOD, I = ArtGen.IRON, P = ArtGen.PAINT, RUBBER = {0x15130f, 0x1d1a16, 0x272320, 0x322d28, 0x3d3731, 0x4a433b, 0x585047, 0x675e53};

    int texH() { return 128; }
    abstract void model();

    /** the part that is built from here on; its origin is where it turns. Angles in degrees */
    void on(String n, String parent, double x, double up, double z) { on(n, parent, x, up, z, 0, 0, 0); }
    void on(String n, String parent, double x, double up, double z, double rx, double ry, double rz) {
        double[] f = parent == null ? new double[] {0, 24, 0} : from.get(parent); cur = part(n, parent, x - f[0], f[1] - up, z - f[2], ry); if (parent == null) cur.py = (float) (24 - up); cur.rx = (float) rx; cur.rz = (float) rz; from.put(n, new double[] {ox = x, oy = up, oz = z}); }
    /** x, height of the lower side, z, then the size; it can be a little larger or smaller than its picture on all sides */
    void b(M m, double x, double up, double z, int w, int h, int d) { b(m, x, up, z, w, h, d, 0); }
    void b(M m, double x, double up, double z, int w, int h, int d, double grow) { puts.add(new Put(cur, cur.cubes.size(), new Slot(m, w, h, d))); cur.c(0, 0, x - ox, oy - up - h, z - oz, w, h, d, grow); }
    void two(M m, double x, double up, double z, int w, int h, int d, double grow) { b(m, x, up, z, w, h, d, grow); b(m, -x - w, up, z, w, h, d, grow); }
    /** round, w thick along x from x0, n across (n > 2) */
    void disc(M m, double x0, int w, double up, double z, int n, double grow) { if (n < 3) { b(m, x0, up - n / 2.0, z - n / 2.0, w, n, n, grow); return; } int s = n < 5 ? n - 2 : n / 2 - (n % 2 == n / 2 % 2 ? 0 : 1), e = n - (n < 5 ? 1 : 2); double r = n / 2.0;
        b(m, x0, up - r, z - s / 2.0, w, n, s, grow); b(m, x0, up - s / 2.0, z - r, w, s, n, grow - .015); if (n > 4) b(m, x0, up - e / 2.0, z - e / 2.0, w, e, e, grow - .03); }
    /** round, facing forward from z0 */
    void round(M m, double x, double up, double z0, int n, int d, double grow) { int s = n - 2; b(m, x - n / 2.0, up - s / 2.0, z0, n, s, d, grow); b(m, x - s / 2.0, up - n / 2.0, z0, s, n, d, grow - .015); }
    /** a wheel with eight teeth, which stand in a part of their own so that a tyre can take their place */
    void cog(String n, double x0, double up, double z, int across, M rim, M hub, double k) {
        double mid = x0 + .5; on(n, null, mid, up, z); disc(rim, x0, 1, up, z, across - 1, .05); int in = Math.max(1, across - 4); b(hub, x0, up - in / 2.0, z - in / 2.0, 1, in, in, .16); b(M.IRON, x0, up - .5, z - .5, 1, 1, 1, .32);
        on(n + "_teeth", n, mid, up, z); teeth(x0, up, z, across); on(n + "_teeth2", n, mid, up, z, 45, 0, 0); teeth(x0, up, z, across); spin(n, "walk", "x", k); }
    private void teeth(double x0, double up, double z, int across) { double r = across / 2.0; for (int s = -1; s <= 1; s += 2) { b(M.BRASS, x0, up + (s < 0 ? -r : r - 1), z - .5, 1, 1, 1, .02); b(M.BRASS, x0, up - .5, z + (s < 0 ? -r : r - 1), 1, 1, 1, .02); } }
    /** shaft and turning key, both of them */
    void keys(double up, double z) { for (String n : new String[] {"key", "fine_key"}) { on(n, "body", 0, up, z); b(M.IRON, -.5, up - .5, z, 1, 1, 2); b(n.equals("key") ? M.KEY : M.FINE, -4.5, up - 2.5, z + 2, 9, 5, 1); } }
    void gauge(String parent, double up, double z) { on(parent + "_gauge", parent, 0, up, z); b(M.DIAL, -2, up - 2, z - .6, 4, 4, 1); on("needle", parent, 0, up, z - .66); cur.c(0, 0, -.5, -1.5, 0, 1, 2, 0); puts.add(new Put(cur, 0, new Slot(M.IRON, 1, 2, 0))); }
    /** shoulder of paint, rod, cuff and pincer; y is the shoulder joint, rod how much of it shows, claw how long the pincer is */
    void arms(double x, double y, double z, int rod, int claw) { arms(x, y, z, rod, claw, 0); }
    /** @param pitch how far they hang forward, in degrees below 0 */
    void arms(double x, double y, double z, int rod, int claw, double pitch) { for (int s = -1; s <= 1; s += 2) { double q = s * x; on(s < 0 ? "right_arm" : "left_arm", "body", q, y, z, pitch, 0, 0); b(M.PAINT, q - 1.5, y - 1, z - 1.5, 3, 2, 3); b(M.STONE, q - 1, y - 1 - rod, z - 1, 2, rod + 1, 2, -.06); double p = y - 1 - rod - 2; b(M.BRASS, q - 1.5, p, z - 1.5, 3, 2, 3); b(M.BRASS, s < 0 ? q - 1.5 : q + .5, p - claw, z - 1.5, 1, claw, 3, -.02); b(M.BRASS, s < 0 ? q + .5 : q - 1.5, p - claw + 1, z - 1, 1, claw - 1, 2, -.02); } }
    /** a lamp with a painted visor; x is its middle */
    void lamp(double x, double up, double z) { b(M.LAMP, x - 1.5, up, z, 3, 3, 2); b(M.PAINT, x - 1.5, up + 2.9, z - .2, 3, 1, 3, .12); }

    @Override final void shape() {
        puts.clear(); from.clear(); model(); place = new HashMap<>(); boolean[][] used = new boolean[texH()][64];
        List<Slot> l = new ArrayList<>(new LinkedHashSet<>(puts.stream().map(Put::s).toList())); l.sort((p, q) -> (q.h + q.d) * 100 + q.w + q.d - (p.h + p.d) * 100 - p.w - p.d);
        for (Slot s : l) { int w = 2 * (s.w + s.d), h = s.h + s.d; int[] at = null; for (int y = 0; at == null && y + h <= texH(); y++) for (int x = 0; at == null && x + w <= 64; x++) { boolean free = true; for (int j = 0; free && j < h; j++) for (int i = 0; free && i < w; i++) free = !used[y + j][x + i]; if (free) at = new int[] {x, y}; }
            if (at == null) throw new IllegalStateException("no room on the sheet for " + s); for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) used[at[1] + j][at[0] + i] = true; place.put(s, at); }
        for (Put p : puts) { ArtGen.Cube c = p.p.cubes.get(p.at); int[] at = place.get(p.s); p.p.cubes.set(p.at, new ArtGen.Cube(at[0], at[1], c.x(), c.y(), c.z(), c.w(), c.h(), c.d(), c.grow())); }
    }

    /** the wooden panels on the sheet {x, y, w, h}, without their frame */
    List<int[]> panels() { List<int[]> l = new ArrayList<>(); for (var e : place.entrySet()) if (e.getKey().m == M.CASING && e.getKey().h > 2) { Slot s = e.getKey(); int[] at = e.getValue(); int x = at[0], y = at[1] + s.d; for (int w : new int[] {s.d, s.w, s.d, s.w}) { l.add(new int[] {x + 1, y + 1, w - 2, s.h - 2}); x += w; } } return l; }

    // ---------------------------------------------------------------- pictures
    @Override void draw() { for (var e : place.entrySet()) { Slot s = e.getKey(); int[] at = e.getValue(); if (s.m == M.KEY || s.m == M.FINE) key(at[0], at[1], s.m == M.KEY ? B : C); else if (s.d == 0) skin.rect(at[0], at[1], 2 * s.w, s.h, I[0]); else ArtGen.box(s.m == M.PAINT ? paint : skin, at[0], at[1], s.w, s.h, s.d, (g, side, x, y, w, h) -> face(s, g, side, x, y, w, h)); } }
    static void metal(ArtGen.Img g, int x, int y, int w, int h, int[] m, int mid) { Scuttler.metal(g, x, y, w, h, m, mid); }
    private void face(Slot s, ArtGen.Img g, String side, int x, int y, int w, int h) {
        boolean top = side.equals("top"), low = side.equals("bottom"), front = side.equals("front"), flat = top || low;
        switch (s.m) {
            case BRASS -> metal(g, x, y, w, h, B, low ? 2 : top ? 5 : 4); case COPPER -> metal(g, x, y, w, h, C, low ? 2 : 4); case IRON -> metal(g, x, y, w, h, I, low ? 2 : 4);
            case STONE -> { metal(g, x, y, w, h, A, low ? 1 : 4); if (!flat && w >= 5 && h >= 4) for (int[] c : new int[][] {{0, 0}, {w - 1, 0}, {0, h - 1}, {w - 1, h - 1}}) g.px(x + c[0], y + c[1], B[6]); }
            case PAINT -> { if (top && w > 4 && h > 4) { g.rect(x, y, w, h, P[4]); g.frame(x, y, w, h, P, 6, 5); if (w > 6) for (int j = 0; j < h; j++) g.px(x + w / 2, y + j, P[2]); } else { metal(g, x, y, w, h, P, low ? 1 : top ? 5 : 4); if (!flat && w > 6 && h < 6) for (int j = 0; j < h; j++) g.px(x + w / 2, y + j, P[1]); if (!flat && w > 6 && h >= 6) for (int[] c : new int[][] {{1, 1}, {w - 2, 1}, {1, h - 2}, {w - 2, h - 2}}) g.px(x + c[0], y + c[1], P[7]); } }
            case WOOD -> { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) g.px(x + i, y + j, W[(w > h ? j : i) == 0 ? 6 : (w > h ? j == h - 1 : i == w - 1) ? 3 : 5]); }
            case CASING -> { if (flat) { metal(g, x, y, w, h, A, low ? 1 : 3); return; } for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) g.px(x + i, y + j, W[i % 3 == 0 ? 1 : i % 3 == 1 ? 6 : 5]); if (h > 2) g.frame(x, y, w, h, A, 4, 1); else g.rect(x, y, w, 1, A[5]); g.px(x, y + h - 1, A[2]); }
            case BELT -> { boolean along = side.equals("right") || side.equals("left"); for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { int rib = along ? i : j; g.px(x + i, y + j, RUBBER[along && (j == 0 || j == h - 1) ? 5 : rib % 2 == 0 ? 2 : 3]); } }
            case LAMP, EYE -> { metal(g, x, y, w, h, s.m == M.LAMP ? A : B, low ? 1 : 4); if (front) for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { double q = Math.hypot((i + .5) / w - .42, (j + .5) / h - .4), e = Math.max(i, j) == w - 1 ? .08 : 0; int c = q + e < .16 ? 0xfff9e0 : q + e < .3 ? 0xffe39a : q + e < .46 ? 0xffc65c : q + e < .6 ? 0xffb347 : 0xf29a34; if (w > 3 && (i == 0 || i == w - 1) && (j == 0 || j == h - 1)) c = 0xe08328; g.px(x + i, y + j, c); glow.px(x + i, y + j, c); } }
            case DIAL -> { metal(g, x, y, w, h, B, 4); if (front) g.art(x, y, Map.of('o', B[3], 'O', B[6], 'w', 0xf3ead2, 'g', 0x7fae5a, 'r', 0xc9483a, 'k', 0xd8c9a4), "OOOo", "Orgo", "Owko", "oooo"); }
            case GLASS -> { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) g.px(x + i, y + j, i + j < Math.max(1, (w + h) / 4) ? 0xd6f2f6 : i + j > (w + h) * .7 ? 0x4f9fb8 : 0x7cc7d9); }
            case GRILLE -> { metal(g, x, y, w, h, I, 3); if (front) for (int j = 0; j < h; j++) g.rect(x, y + j, w, 1, j % 2 == 0 ? A[6] : I[0]); }
            default -> {}
        }
    }
    private void key(int u, int v, int[] m) {
        String[] bow = {".aa...aa.", "a..a.a..a", "a..aca..a", "b..b.b..b", ".bb...bb."};
        for (int f = 0; f < 2; f++) for (int j = 0; j < 5; j++) for (int i = 0; i < 9; i++) { char c = bow[j].charAt(i); if (c != '.') skin.px(u + 1 + 10 * f + i, v + 1 + j, c == 'c' ? I[5] : m[(c == 'a' ? 6 : 4) - f]); }
        for (int f = 0; f < 2; f++) for (int i : new int[] {1, 2, 6, 7}) skin.px(u + 1 + 9 * f + i, v, m[5 - 2 * f]);
        for (int j = 1; j < 4; j++) { skin.px(u, v + 1 + j, m[4]); skin.px(u + 10, v + 1 + j, m[4]); }
    }
}
