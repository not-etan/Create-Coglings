import com.google.gson.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Offline renderer for the generated models: same cube and UV rules as the game. Run: java -cp gson.jar tools/Preview.java <project> <out.png> */
public class LookPreview {
    static class M { double[] a = {1,0,0,0, 0,1,0,0, 0,0,1,0};
        M mul(double[] b) { double[] r = new double[12]; for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) { r[i*4+j] = a[i*4]*b[j] + a[i*4+1]*b[4+j] + a[i*4+2]*b[8+j] + (j == 3 ? a[i*4+3] : 0); } M m = new M(); m.a = r; return m; }
        M t(double x, double y, double z) { return mul(new double[]{1,0,0,x, 0,1,0,y, 0,0,1,z}); } M s(double x, double y, double z) { return mul(new double[]{x,0,0,0, 0,y,0,0, 0,0,z,0}); }
        M rx(double d) { double c = Math.cos(d), s = Math.sin(d); return mul(new double[]{1,0,0,0, 0,c,-s,0, 0,s,c,0}); } M ry(double d) { double c = Math.cos(d), s = Math.sin(d); return mul(new double[]{c,0,s,0, 0,1,0,0, -s,0,c,0}); } M rz(double d) { double c = Math.cos(d), s = Math.sin(d); return mul(new double[]{c,-s,0,0, s,c,0,0, 0,0,1,0}); }
        double[] p(double x, double y, double z) { return new double[]{a[0]*x+a[1]*y+a[2]*z+a[3], a[4]*x+a[5]*y+a[6]*z+a[7], a[8]*x+a[9]*y+a[10]*z+a[11]}; } }
    static class Canvas { final int w, h; final double[] z; final double[][] c; final BufferedImage out; Canvas(int w, int h) { this.w = w; this.h = h; z = new double[w*h]; Arrays.fill(z, -1e9); c = new double[w*h][]; out = new BufferedImage(w, h, 2); }
        void quad(double[][] v, double[][] uv, BufferedImage t, int tint, boolean glow) {
            double[] e1 = sub(v[1], v[0]), e2 = sub(v[3], v[0]); double[] n = cross(e1, e2); double l = Math.sqrt(n[0]*n[0]+n[1]*n[1]+n[2]*n[2]); if (l < 1e-9) return; for (int i = 0; i < 3; i++) n[i] /= l; if (n[2] < 0) for (int i = 0; i < 3; i++) n[i] = -n[i];
            double sh = glow ? 1.08 : Math.min(1.12, 0.42 + 0.62 * Math.max(0, n[0]*-0.35 + n[1]*0.72 + n[2]*0.6) + 0.12 * n[2]);
            tri(v[0], v[1], v[2], uv[0], uv[1], uv[2], t, tint, sh); tri(v[0], v[2], v[3], uv[0], uv[2], uv[3], t, tint, sh); }
        void tri(double[] a, double[] b, double[] d, double[] ta, double[] tb, double[] td, BufferedImage t, int tint, double sh) {
            int x0 = (int) Math.max(0, Math.floor(Math.min(a[0], Math.min(b[0], d[0])))), x1 = (int) Math.min(w-1, Math.ceil(Math.max(a[0], Math.max(b[0], d[0])))), y0 = (int) Math.max(0, Math.floor(Math.min(a[1], Math.min(b[1], d[1])))), y1 = (int) Math.min(h-1, Math.ceil(Math.max(a[1], Math.max(b[1], d[1]))));
            double den = (b[1]-d[1])*(a[0]-d[0]) + (d[0]-b[0])*(a[1]-d[1]); if (Math.abs(den) < 1e-9) return;
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) { double p = ((b[1]-d[1])*(x+.5-d[0]) + (d[0]-b[0])*(y+.5-d[1]))/den, q = ((d[1]-a[1])*(x+.5-d[0]) + (a[0]-d[0])*(y+.5-d[1]))/den, r = 1-p-q; if (p < -1e-6 || q < -1e-6 || r < -1e-6) continue;
                double zz = p*a[2]+q*b[2]+r*d[2]; if (tint != -1) zz += 1e-3; if (zz <= z[y*w+x]) continue; int tx = (int) Math.floor(p*ta[0]+q*tb[0]+r*td[0]), ty = (int) Math.floor(p*ta[1]+q*tb[1]+r*td[1]); tx = Math.max(0, Math.min(t.getWidth()-1, tx)); ty = Math.max(0, Math.min(t.getHeight()-1, ty)); int c = t.getRGB(tx, ty); if (c >>> 24 < 26) continue;
                z[y*w+x] = zz; int o = 0; for (int s = 0; s < 24; s += 8) o |= Math.min(255, (int) ((c >> s & 255) * (tint == -1 ? 1 : (tint >> s & 255) / 255.0) * sh)) << s; out.setRGB(x, y, 0xff000000 | o); } } }
    static double[] sub(double[] a, double[] b) { return new double[]{a[0]-b[0], a[1]-b[1], a[2]-b[2]}; } static double[] cross(double[] a, double[] b) { return new double[]{a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]}; }
    static String RES; static BufferedImage tex(String f) throws IOException { return ImageIO.read(new File(RES + "textures/" + f + ".png")); }

    /** view: yaw 0 looks at the front */
    static M view(double cx, double cy, double sc, double yaw, double pitch) { return new M().t(cx, cy, 0).s(sc, -sc, sc).rx(Math.toRadians(pitch)).ry(Math.toRadians(yaw)); }

    static void cogling(Canvas cv, M view, Map<String, double[]> pose, Set<String> hide, int paint) throws IOException {
        JsonArray sh = JsonParser.parseString(Files.readString(Path.of(LOOK, "shape.json"))).getAsJsonArray(); Map<String, M> ms = new HashMap<>(); BufferedImage skin = look("skin"), pt = look("paint"), eyes = look("eyes");
        M base = view.s(-1, -1, 1).s(-1, 1, -1).t(0, -24, 0); // entity space is y down; turn the front (-z) towards the viewer
        base = view.t(0, 0, 0).ry(Math.PI).s(-1, -1, 1).t(0, -24, 0); Set<String> gone = new HashSet<>(hide);
        for (JsonElement e : sh) { JsonObject o = e.getAsJsonObject(); String n = o.get("n").getAsString(); String par = o.get("p").isJsonNull() ? null : o.get("p").getAsString(); JsonArray of = o.getAsJsonArray("o"); double[] r = pose.getOrDefault(n, new double[3]).clone(); if (o.has("a")) for (JsonElement ae : o.getAsJsonArray("a")) { JsonObject an = ae.getAsJsonObject(); int ax = "xyz".indexOf(an.get("ax").getAsString()); double k = an.get("k").getAsDouble(); switch (an.get("m").getAsString()) { case "spin" -> r[ax] += k * (an.get("d").getAsString().equals("walk") ? WALK : TURN); case "swing" -> r[ax] += k * Math.sin(WALK + an.get("ph").getAsDouble()) * (WALK == 0 ? 0 : 1); default -> r[ax] += k * .7; } }
            M m = (par == null ? base : ms.get(par)).t(of.get(0).getAsDouble() + (r.length > 3 ? r[3] : 0), of.get(1).getAsDouble() + (r.length > 4 ? r[4] : 0), of.get(2).getAsDouble()).rz(r[2]).ry(r[1] + Math.toRadians(o.get("ry").getAsDouble())).rx(r[0]); ms.put(n, m); if (gone.contains(n)) continue;
            for (JsonElement ce : o.getAsJsonArray("c")) { JsonArray c = ce.getAsJsonArray(); double u = c.get(0).getAsDouble(), v = c.get(1).getAsDouble(), g = c.get(8).getAsDouble(), w = c.get(5).getAsDouble(), h = c.get(6).getAsDouble(), d = c.get(7).getAsDouble(), x = c.get(2).getAsDouble()-g, y = c.get(3).getAsDouble()-g, z = c.get(4).getAsDouble()-g, X = x+w+2*g, Y = y+h+2*g, Z = z+d+2*g;
                double[][][] f = {{m.p(X,y,Z),m.p(x,y,Z),m.p(x,y,z),m.p(X,y,z),{u+d,v,u+d+w,v+d}}, {m.p(X,Y,z),m.p(x,Y,z),m.p(x,Y,Z),m.p(X,Y,Z),{u+d+w,v+d,u+d+2*w,v}}, {m.p(x,y,z),m.p(x,y,Z),m.p(x,Y,Z),m.p(x,Y,z),{u,v+d,u+d,v+d+h}}, {m.p(X,y,z),m.p(x,y,z),m.p(x,Y,z),m.p(X,Y,z),{u+d,v+d,u+d+w,v+d+h}}, {m.p(X,y,Z),m.p(X,y,z),m.p(X,Y,z),m.p(X,Y,Z),{u+d+w,v+d,u+2*d+w,v+d+h}}, {m.p(x,y,Z),m.p(X,y,Z),m.p(X,Y,Z),m.p(x,Y,Z),{u+2*d+w,v+d,u+2*d+2*w,v+d+h}}};
                for (double[][] q : f) { double[] t = q[4]; double[][] uv = {{t[2],t[1]},{t[0],t[1]},{t[0],t[3]},{t[2],t[3]}}; double[][] vs = {q[0],q[1],q[2],q[3]}; cv.quad(vs, uv, skin, -1, false); cv.quad(vs, uv, pt, paint, false); if (n.equals("head")) for (double[] k : vs) k[2] += 2e-3; if (n.equals("head")) cv.quad(vs, uv, eyes, -1, true); } } } }

    static void block(Canvas cv, M view, String model, Map<String, String> over) throws IOException {
        JsonObject o = JsonParser.parseString(Files.readString(Path.of(RES, "models/" + model + ".json"))).getAsJsonObject(); Map<String, String> tx = new HashMap<>(); if (!o.has("elements")) { JsonObject own = o.getAsJsonObject("textures"); o = JsonParser.parseString(Files.readString(Path.of(RES, "models/" + o.get("parent").getAsString().substring(16) + ".json"))).getAsJsonObject(); for (var e : own.entrySet()) o.getAsJsonObject("textures").add(e.getKey(), e.getValue()); } for (var e : o.getAsJsonObject("textures").entrySet()) tx.put(e.getKey(), e.getValue().getAsString()); tx.putAll(over); Map<String, BufferedImage> im = new HashMap<>(); M b = view.ry(Math.PI).t(-8, 0, -8);
        for (JsonElement ee : o.getAsJsonArray("elements")) { JsonObject e = ee.getAsJsonObject(); double[] f = arr(e, "from"), t = arr(e, "to"); M m = b; if (e.has("rotation")) { JsonObject r = e.getAsJsonObject("rotation"); double[] c = arr(r, "origin"); double an = Math.toRadians(r.get("angle").getAsDouble()); m = m.t(c[0], c[1], c[2]); m = switch (r.get("axis").getAsString()) { case "x" -> m.rx(an); case "y" -> m.ry(an); default -> m.rz(an); }; m = m.t(-c[0], -c[1], -c[2]); }
            double x = f[0], y = f[1], z = f[2], X = t[0], Y = t[1], Z = t[2];
            for (var fe : e.getAsJsonObject("faces").entrySet()) { JsonObject fo = fe.getValue().getAsJsonObject(); String s = fe.getKey(); String tn = fo.get("texture").getAsString().substring(1); while (tx.get(tn).startsWith("#")) tn = tx.get(tn).substring(1); String path = tx.get(tn); if (!path.startsWith("create_coglings:")) continue; BufferedImage img = im.computeIfAbsent(path, k -> { try { return tex(k.substring(16)); } catch (IOException ex) { throw new RuntimeException(k, ex); } });
                double[] uv = fo.has("uv") ? arr(fo, "uv") : switch (s) { case "up" -> new double[]{x, z, X, Z}; case "down" -> new double[]{x, 16-Z, X, 16-z}; case "north" -> new double[]{16-X, 16-Y, 16-x, 16-y}; case "south" -> new double[]{x, 16-Y, X, 16-y}; case "west" -> new double[]{z, 16-Y, Z, 16-y}; default -> new double[]{16-Z, 16-Y, 16-z, 16-y}; };
                double k = img.getWidth() / 16.0; double[][] v = switch (s) { case "up" -> new double[][]{m.p(x,Y,z),m.p(x,Y,Z),m.p(X,Y,Z),m.p(X,Y,z)}; case "down" -> new double[][]{m.p(x,y,Z),m.p(x,y,z),m.p(X,y,z),m.p(X,y,Z)}; case "north" -> new double[][]{m.p(X,Y,z),m.p(X,y,z),m.p(x,y,z),m.p(x,Y,z)}; case "south" -> new double[][]{m.p(x,Y,Z),m.p(x,y,Z),m.p(X,y,Z),m.p(X,Y,Z)}; case "west" -> new double[][]{m.p(x,Y,z),m.p(x,y,z),m.p(x,y,Z),m.p(x,Y,Z)}; default -> new double[][]{m.p(X,Y,Z),m.p(X,y,Z),m.p(X,y,z),m.p(X,Y,z)}; };
                double[][] c = {{uv[0]*k,uv[1]*k},{uv[0]*k,uv[3]*k},{uv[2]*k,uv[3]*k},{uv[2]*k,uv[1]*k}}; int turn = fo.has("rotation") ? fo.get("rotation").getAsInt() / 90 : 0; double[][] cc = new double[4][]; for (int i = 0; i < 4; i++) cc[i] = c[(i + 4 - turn) % 4]; cv.quad(v, cc, img, -1, false); } } }
    static double[] arr(JsonObject o, String k) { JsonArray a = o.getAsJsonArray(k); double[] r = new double[a.size()]; for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsDouble(); return r; }

    static double WALK, TURN; static String ROOT, LOOK; static BufferedImage look(String f) throws IOException { return ImageIO.read(new File(LOOK + "/" + f + ".png")); }
    static double[] v(double... d) { return d; }
    /** java -cp ... LookPreview <id> <out.png>, from the project folder */
    public static void main(String[] a) throws Exception {
        ROOT = "."; RES = "./src/main/resources/assets/create_coglings/"; LOOK = "looks/" + a[0]; Canvas c = new Canvas(1600, 1000); double S = 14; Set<String> plain = Set.of("basket", "fine_key"), full = Set.of("key", "cap"); int cu = 0xd9724c;
        Map<String, double[]> stand = Map.of("right_arm", v(0,0,.1), "left_arm", v(0,0,-.1), "needle", v(0,0,.7));
        cogling(c, view(200, 440, S, -32, 16), stand, plain, cu); cogling(c, view(580, 440, S, 0, 4), stand, plain, cu); cogling(c, view(960, 440, S, 212, 16), stand, plain, cu); cogling(c, view(1360, 440, S, -90, 4), stand, plain, cu);
        Map<String, double[]> walk = new HashMap<>(Map.of("right_leg", v(.42,0,0), "left_leg", v(-.42,0,0), "right_arm", v(-1.2,-.25,0), "left_arm", v(-1.2,.25,0), "head", v(0,-.25,0), "key", v(0,0,.9), "fine_key", v(0,0,.9))); WALK = 1; TURN = .9;
        cogling(c, view(190, 930, S, -38, 18), walk, full, 0x4a7fc4); WALK = 0;
        cogling(c, view(520, 930, S, -60, 14), Map.of("right_arm", v(-1.9,.2,0), "left_arm", v(-1.5,-.2,0), "body", v(.15,0,0), "head", v(-.1,0,0)), plain, cu); TURN = 0;
        cogling(c, view(850, 930, S, -32, 14), Map.of("body", v(.32,0,0,0,.4), "head", v(.5,0,.1), "right_arm", v(-.35,0,.1), "left_arm", v(-.35,0,-.1)), plain, 0x5fa05a);
        M d = view(1250, 930, S, -62, 14); block(c, d.t(0, 0, -14.7), "block/winding_dock_lit", Map.of()); block(c, d.t(0, 0, -14.7), "block/winding_dock_chuck", Map.of()); cogling(c, d.s(.85, .85, .85), Map.of("key", v(0,0,Math.PI/2)), plain, 0x169c9c);
        BufferedImage o = new BufferedImage(c.w, c.h, 1); Graphics2D g = o.createGraphics(); g.setPaint(new GradientPaint(0, 0, new Color(0x59626e), 0, c.h, new Color(0x2f343c))); g.fillRect(0, 0, c.w, c.h); g.drawImage(c.out, 0, 0, null); ImageIO.write(o, "png", new File(a[1]));
        if (a.length > 2) { BufferedImage sk = look("skin"), pt = look("paint"); int k = 960 / sk.getWidth(); BufferedImage t = new BufferedImage(960, sk.getHeight() * k, 1); for (int y = 0; y < t.getHeight(); y++) for (int x = 0; x < 960; x++) { int p = pt.getRGB(x / k, y / k), q = sk.getRGB(x / k, y / k); t.setRGB(x, y, p >>> 24 != 0 ? ArtGen.mul(p, cu) : q >>> 24 != 0 ? q : (x / k + y / k) % 2 == 0 ? 0x33383f : 0x3b4048); } ImageIO.write(t, "png", new File(a[2])); }
    }
}
