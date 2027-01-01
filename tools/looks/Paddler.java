/** Paddler: a turtle of a boat, with a paddle wheel on each side. */
public class Paddler extends AutoKit {
    void model() {
        for (int s = -1; s <= 1; s += 2) { String n = s < 0 ? "wheel_right" : "wheel_left"; double a = s < 0 ? -8 : 5, mid = s * 6.5; on(n, null, mid, 4.5, 1); boards(a, 4.5, 1, 7);
            for (double x : new double[] {a, a + 2}) { disc(M.BRASS, x, 1, 4.5, 1, 6, .04); b(M.IRON, x, 3, -.5, 1, 3, 3, .14); b(M.BRASS, x, 4, .5, 1, 1, 1, .3); }
            on(n + "_boards", n, mid, 4.5, 1, 45, 0, 0); boards(a, 4.5, 1, 7); on(n + "_teeth", n, mid, 4.5, 1); tips(a); on(n + "_teeth2", n, mid, 4.5, 1, 45, 0, 0); tips(a); spin(n, "walk", "x", .7); }
        on("wheel_back", null, 0, 1.5, 4); disc(M.BELT, -1, 2, 1.5, 4, 3, 0); b(M.BRASS, -1, 1, 3.5, 2, 1, 1, .15); spin("wheel_back", "walk", "x", 2.1);
        on("body", null, 0, 2.8, 0); b(M.CASING, -4.5, 2.8, -5, 9, 3, 10); b(M.BRASS, -4.5, 5.7, -5, 9, 1, 10, .2); b(M.PAINT, -4.5, 6.7, -5, 9, 2, 10); b(M.PAINT, -3.5, 8.6, -3.5, 7, 2, 8); b(M.STONE, -3, 6.6, 4, 6, 4, 2, -.05); b(M.STONE, -4, 4.8, -6.4, 8, 4, 2); two(M.IRON, .9, 1.4, 3.5, 1, 2, 1, -.1); keys(9.2, 5.5); gauge("body", 7.4, -6.4);
        on("scope", "body", 2, 10.6, -1.6); b(M.BRASS, 1.5, 10.6, -2.1, 1, 3, 1); b(M.BRASS, 1.5, 12.9, -2.9, 1, 1, 2, .15); b(M.GLASS, 1.5, 12.9, -3.2, 1, 1, 1, .02);
        on("head", "body", 0, 5, -6); b(M.IRON, -1, 4, -8, 2, 2, 2); b(M.STONE, -3, 3.7, -10.6, 6, 3, 3); b(M.BRASS, -3, 3.4, -10.6, 6, 1, 3, .12); for (int s = -1; s <= 1; s += 2) lamp(s * 1.8, 6.6, -10.4); on("cap", "head", 0, 9.4, -9); b(M.BRASS, -.5, 9.2, -9.8, 1, 1, 2, .1);
        arms(6.2, 7.6, -6.7, 1, 3);
    }
    private void boards(double x, double up, double z, int n) { b(M.WOOD, x, up - n / 2.0, z - .5, 3, n, 1, -.08); b(M.WOOD, x, up - .5, z - n / 2.0, 3, 1, n, -.1); }
    private void tips(double x) { for (int s = -1; s <= 1; s += 2) { b(M.WOOD, x, 4.5 + (s < 0 ? -4.5 : 3.5), .5, 3, 1, 1); b(M.WOOD, x, 4, 1 + (s < 0 ? -4.5 : 3.5), 3, 1, 1); } }
}
