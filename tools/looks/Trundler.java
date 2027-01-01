/** Trundler: a crate of a body on two triangular belt tracks, with a pair of big lamps on a neck. */
public class Trundler extends AutoKit {
    void model() {
        for (int s = -1; s <= 1; s += 2) { String n = s < 0 ? "track_right" : "track_left"; double a = s < 0 ? -7.6 : 4.6, side = s < 0 ? -8.05 : 7.05; on(n, null, s * 6.1, 2, 0); b(M.BELT, a, .3, -5, 3, 1, 10); for (int z = -5; z <= 5; z += 5) disc(M.BELT, a, 3, z == 0 ? 3.8 : 2, z, 3, .2); b(M.STONE, a, 1, -5, 3, 2, 10, -.15); b(M.STONE, a, 2.8, -3, 3, 1, 6, -.2); b(M.STONE, a, 3.5, -1, 3, 1, 2, -.2);
            for (int q = -1; q <= 1; q += 2) { on(n + (q < 0 ? "_front" : "_back"), n, s * 6.1, 2.9, q * 2.5, -q * 19.8, 0, 0); b(M.BELT, a, 3.6, q * 2.5 - 3, 3, 1, 6); }
            String w = s < 0 ? "wheel_r" : "wheel_l"; cog(w + 1, side, 2, -5, 3, M.STONE, M.WOOD, 2.1); cog(w + 2, side, 3.8, 0, 3, M.STONE, M.WOOD, 2.1); cog(w + 3, side, 2, 5, 3, M.STONE, M.WOOD, 2.1); }
        on("axle", null, 0, 2.4, 0); b(M.STONE, -5, 2.8, -1, 10, 2, 2); b(M.STONE, -3, 2, -3, 6, 2, 6);
        on("body", null, 0, 3.4, 0); b(M.CASING, -4, 3.4, -4, 8, 7, 9); b(M.PAINT, -4.5, 10.3, -4.5, 9, 1, 10, .05); b(M.PAINT, -3, 11.3, -2.5, 6, 1, 6); b(M.BRASS, -4, 4.4, -4, 8, 1, 9, .2); b(M.GRILLE, -2, 3.75, -4.6, 4, 2, 1, -.1); two(M.BRASS, 2.6, 4, -4.5, 1, 1, 1, .1); b(M.IRON, -1, 12, -.7, 2, 2, 2); b(M.BRASS, -1, 12.2, -.7, 2, 1, 2, .34);
        gauge("body", 8.2, -4); keys(9.2, 5);
        on("head", "body", 0, 13.4, .3); b(M.BRASS, -1, 13.6, -1.4, 2, 2, 3); on("cap", "head", 0, 15.6, .3); b(M.PAINT, -1, 15.6, -.9, 2, 1, 2, -.05); b(M.BRASS, -.5, 16.5, -.4, 1, 1, 1);
        for (int s = -1; s <= 1; s += 2) { on(s < 0 ? "eye_right" : "eye_left", "head", s * .4, 14.6, 0, 0, 0, s * 6); double a = s < 0 ? -4.6 : .6; b(M.LAMP, a, 12.9, -3.2, 4, 4, 4); b(M.BRASS, a + .5, 13.4, .6, 3, 3, 1); b(M.PAINT, a, 16.7, -3.6, 4, 1, 5, .2); }
        arms(6.2, 10.6, -4.2, 1, 2, -30); // forward, so the hands hang in front of the slope of the tracks
    }
}
