import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Base for one alternative look: subclass it, fill in shape() and draw(), call run(id). Uses the shape and paint helpers of tools/ArtGen.java. */
public abstract class LookKit {
    protected ArtGen.Img skin, paint, glow;
    private final Map<String, String> anim = new LinkedHashMap<>();
    /** the same motions as Java source, for LookExport */
    final List<String> motions = new ArrayList<>();
    abstract void shape();
    abstract void draw();
    int texW() { return 64; } int texH() { return 64; }

    ArtGen.Part part(String n, String parent, double x, double y, double z) { return ArtGen.part(n, parent, x, y, z, 0); }
    ArtGen.Part part(String n, String parent, double x, double y, double z, double ryDeg) { return ArtGen.part(n, parent, x, y, z, ryDeg); }
    /** extra motion: turns steadily. driver "walk" (distance walked) or "key" (the turning key); axis x, y or z */
    void spin(String part, String driver, String axis, double k) { motion(part, driver.equals("walk") ? "WALK" : "KEY", axis, k, 0); add(part, "{\"m\":\"spin\",\"d\":\"" + driver + "\",\"ax\":\"" + axis + "\",\"k\":" + k + "}"); }
    /** extra motion: swings to and fro while walking. k = radians, phase = radians */
    void swing(String part, String axis, double k, double phase) { motion(part, "SWING", axis, k, phase); add(part, "{\"m\":\"swing\",\"d\":\"walk\",\"ax\":\"" + axis + "\",\"k\":" + k + ",\"ph\":" + phase + "}"); }
    /** extra motion: sways gently all the time (a pendulum) */
    void sway(String part, String axis, double k, double speed) { motion(part, "SWAY", axis, k, speed); add(part, "{\"m\":\"sway\",\"d\":\"age\",\"ax\":\"" + axis + "\",\"k\":" + k + ",\"ph\":" + speed + "}"); }
    private void motion(String part, String kind, String axis, double k, double ph) { motions.add("new CoglingModel.Motion(\"" + part + "\", CoglingModel.Drive." + kind + ", '" + axis + "', " + k + "F, " + ph + "F)"); }
    private void add(String p, String s) { anim.merge(p, s, (a, b) -> a + "," + b); }

    /** fills ArtGen.PARTS and the three sheets */
    void make() {
        ArtGen.PARTS.clear(); shape();
        skin = new ArtGen.Img(texW(), texH(), 11); paint = new ArtGen.Img(texW(), texH(), 12); glow = new ArtGen.Img(texW(), texH(), 13); draw();
        solidKey("key"); solidKey("fine_key"); cut();
    }

    /** plates with missing corners go to solidPlate here */
    void cut() {}
    /** The looks draw the turning key as a flat 9 x 5 plate with holes. This cuts it into solid bars, so the loops have real walls on every side, and lays the bars out in the same 20 x 6 corner of the sheet. */
    private void solidKey(String name) {
        ArtGen.Part p = ArtGen.PARTS.get(name); ArtGen.Cube plate = p.cubes.remove(p.cubes.size() - 1); if (plate.w() != 9 || plate.h() != 5 || plate.d() != 1) throw new IllegalStateException(name);
        int u = plate.u(), v = plate.v(); int[][] o = new int[6][20]; TreeMap<Double, Integer> tones = new TreeMap<>();
        for (int j = 0; j < 6; j++) for (int i = 0; i < 20; i++) { int c = o[j][i] = skin.b.getRGB(u + i, v + j); skin.clear(u + i, v + j); if (c >> 24 != 0 && !(j == 3 && (i == 5 || i == 15))) tones.put(light(c), c); }
        int bars = 0, rails = 0;
        for (int i = 0; i < 9; i++) if (o[3][1 + i] >> 24 != 0 && i != 4) { // upright bars, three high
            int x = u + 4 * bars++; boolean left = i == 0 || i == 5; p.c(x, v, plate.x() + i, plate.y() + 1, plate.z(), 1, 3, 1);
            set(x + 1, v, tone(tones, o[2][1 + i], 1)); set(x + 2, v, tone(tones, o[4][1 + i], -1));
            for (int j = 0; j < 3; j++) { int f = o[2 + j][1 + i], side = o[2 + j][i < 5 ? 0 : 10], in = tone(tones, f, -1); if (side >> 24 == 0) side = f; set(x, v + 1 + j, left ? side : in); set(x + 1, v + 1 + j, f); set(x + 2, v + 1 + j, left ? in : side); set(x + 3, v + 1 + j, o[2 + j][19 - i]); } }
        for (int j = 0; j < 5; j += 4) { int from = 0; while (o[1 + j][1 + from] >> 24 == 0) from++; int n = 0; while (o[1 + j][1 + from + n] >> 24 != 0) n++; // the bars above and below, alike on both loops
            int x = u + (2 * n + 2) * rails++, y = v + 4, right = from + n; while (o[1 + j][1 + right] >> 24 == 0) right++;
            p.c(x, y, plate.x() + from, plate.y() + j, plate.z(), n, 1, 1); p.c(x, y, plate.x() + right, plate.y() + j, plate.z(), n, 1, 1);
            for (int i = 0; i < n; i++) { int f = o[1 + j][1 + from + i]; set(x + 1 + i, y, tone(tones, f, j == 0 ? 0 : 1)); set(x + 1 + n + i, y, tone(tones, f, j == 0 ? -2 : -1)); set(x + 1 + i, y + 1, f); set(x + 2 + n + i, y + 1, o[1 + j][19 - from - i]); }
            set(x, y + 1, tone(tones, o[1 + j][1 + from], 0)); set(x + 1 + n, y + 1, tone(tones, o[1 + j][from + n], -1)); }
        p.c(u + 16, v, plate.x() + 4, plate.y() + 2, plate.z(), 1, 1, 1); int mid = o[3][5]; // the boss in the middle
        for (int i = 0; i < 4; i++) { set(u + 16 + i, v + 1, mid); if (i == 1 || i == 2) set(u + 16 + i, v, mid); }
    }
    /** Cuts a one deep plate with missing corners into solid pieces {x, y, w, h, new u, new v}, for the same reason as solidKey. The faces that open up take the metal beside them, a shade darker or lighter. */
    void solidPlate(String part, int u, int v, int[]... pieces) {
        ArtGen.Part p = ArtGen.PARTS.get(part); ArtGen.Cube c = p.cubes.stream().filter(q -> q.u() == u && q.v() == v).findFirst().orElseThrow(); int at = p.cubes.indexOf(c), W = c.w(), H = c.h(); p.cubes.remove(at);
        int[][] o = new int[H + 1][2 * W + 2]; for (int j = 0; j <= H; j++) for (int i = 0; i < 2 * W + 2; i++) { o[j][i] = skin.b.getRGB(u + i, v + j); skin.clear(u + i, v + j); }
        for (int[] q : pieces) { int x = q[0], y = q[1], w = q[2], h = q[3], a = q[4], b = q[5]; p.cubes.add(at++, new ArtGen.Cube(a, b, c.x() + x, c.y() + y, c.z(), w, h, 1, c.grow()));
            for (int i = 0; i < w; i++) { int f = o[1 + y][1 + x + i], g = o[y + h][1 + x + i], t = o[0][1 + x + i], d = o[0][1 + W + x + i]; set(a + 1 + i, b, y == 0 && t >> 24 != 0 ? t : ArtGen.mul(f, 0xe8e8e8)); set(a + 1 + w + i, b, y + h == H && d >> 24 != 0 ? d : ArtGen.mul(g, 0xa0a0a0)); }
            for (int j = 0; j < h; j++) { int l = o[1 + y + j][0], r = o[1 + y + j][1 + W], f = o[1 + y + j][1 + x], g = o[1 + y + j][x + w]; set(a, b + 1 + j, x == 0 && l >> 24 != 0 ? l : ArtGen.mul(f, 0xd0d0d0)); set(a + 1 + w, b + 1 + j, x + w == W && r >> 24 != 0 ? r : ArtGen.mul(g, 0xb0b0b0));
                for (int i = 0; i < w; i++) { set(a + 1 + i, b + 1 + j, o[1 + y + j][1 + x + i]); int k = o[1 + y + j][2 * W + 1 - x - i]; set(a + 2 * w + 1 - i, b + 1 + j, k >> 24 != 0 ? k : o[1 + y + j][1 + x + i]); } } }
    }
    private void set(int x, int y, int c) { skin.px(x, y, c & 0xffffff); }
    private static double light(int c) { return .3 * (c >> 16 & 255) + .59 * (c >> 8 & 255) + .11 * (c & 255); }
    /** the key's own next lighter or darker metal */
    private static int tone(TreeMap<Double, Integer> t, int c, int by) { double k = light(c); for (; by < 0; by++) { Double n = t.lowerKey(k); if (n == null) return ArtGen.mul(0xff000000 | c, 0xc8c8c8); k = n; } for (; by > 0; by--) { Double n = t.higherKey(k); if (n != null) k = n; } return t.get(k); }

    void run(String id) throws IOException {
        make();
        Path dir = Path.of("looks", id); Files.createDirectories(dir);
        ImageIO.write(skin.b, "png", dir.resolve("skin.png").toFile()); ImageIO.write(paint.b, "png", dir.resolve("paint.png").toFile()); ImageIO.write(glow.b, "png", dir.resolve("eyes.png").toFile());
        StringBuilder s = new StringBuilder("["); boolean first = true;
        for (ArtGen.Part p : ArtGen.PARTS.values()) { s.append(first ? "" : ",").append("{\"n\":\"").append(p.name).append("\",\"p\":").append(p.parent == null ? "null" : "\"" + p.parent + "\"").append(",\"o\":[").append(p.px).append(',').append(p.py).append(',').append(p.pz).append("],\"ry\":").append(p.ry); first = false;
            if (anim.containsKey(p.name)) s.append(",\"a\":[").append(anim.get(p.name)).append("]");
            s.append(",\"c\":["); boolean f2 = true; for (ArtGen.Cube c : p.cubes) { s.append(f2 ? "" : ",").append("[").append(c.u()).append(',').append(c.v()).append(',').append(c.x()).append(',').append(c.y()).append(',').append(c.z()).append(',').append(c.w()).append(',').append(c.h()).append(',').append(c.d()).append(',').append(c.grow()).append("]"); f2 = false; } s.append("]}"); }
        Files.writeString(dir.resolve("shape.json"), s.append("]")); check(id);
    }

    private void check(String id) {
        Set<String> need = new LinkedHashSet<>(List.of("body", "head", "right_arm", "left_arm", "key", "fine_key", "needle")); need.removeAll(ArtGen.PARTS.keySet()); if (!need.isEmpty()) System.out.println("MISSING parts " + need);
        Map<String, int[]> rects = new LinkedHashMap<>(); int cubes = 0;
        for (ArtGen.Part p : ArtGen.PARTS.values()) for (ArtGen.Cube c : p.cubes) { cubes++; int w = c.w(), h = c.h(), d = c.d(), u = c.u(), v = c.v(); String k = u + "," + v + " " + w + "x" + h + "x" + d;
            if (u + 2 * (w + d) > texW() || v + d + h > texH()) System.out.println("OUTSIDE the sheet: " + p.name + " " + k);
            int[][] f = {{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + 2 * d + w, v + d, w, h}}; String[] side = {"top", "bottom", "right", "front", "left", "back"};
            for (int i = 0; i < 6; i++) { if (f[i][2] == 0 || f[i][3] == 0) continue; String key = k + " " + side[i]; if (rects.containsKey(key)) continue;
                for (var e : rects.entrySet()) { if (e.getKey().startsWith(k + " ")) continue; int[] o = e.getValue(); if (f[i][0] < o[0] + o[2] && o[0] < f[i][0] + f[i][2] && f[i][1] < o[1] + o[3] && o[1] < f[i][1] + f[i][3]) System.out.println("OVERLAP on the sheet: " + p.name + " " + key + "  with  " + e.getKey()); }
                rects.put(key, f[i]); boolean any = false; for (int y = 0; y < f[i][3]; y++) for (int x = 0; x < f[i][2]; x++) { int X = f[i][0] + x, Y = f[i][1] + y; if (X < texW() && Y < texH() && ((skin.b.getRGB(X, Y) >>> 24) != 0 || (paint.b.getRGB(X, Y) >>> 24) != 0)) any = true; }
                if (!any) System.out.println("BLANK face: " + p.name + " " + key);
                int holes = 0; for (int y = 0; y < f[i][3]; y++) for (int x = 0; x < f[i][2]; x++) if ((skin.b.getRGB(f[i][0] + x, f[i][1] + y) >> 24) == 0 && (paint.b.getRGB(f[i][0] + x, f[i][1] + y) >> 24) == 0) holes++;
                if (any && holes > 0) System.out.println("HOLES: " + holes + " in " + p.name + " " + key); } }
        System.out.println(id + ": " + ArtGen.PARTS.size() + " parts, " + cubes + " cubes");
    }
}
