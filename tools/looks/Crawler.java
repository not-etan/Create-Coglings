/** Crawler: a caterpillar of three carriages on six cogwheels. */
public class Crawler extends AutoKit {
    void model() {
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++) cog((s < 0 ? "wheel_r" : "wheel_l") + (i + 1), s < 0 ? -5.1 : 4.1, 2.5, -5.6 + i * 5.6, 5, M.STONE, M.WOOD, 1.26);
        on("body", null, 0, 2.6, 0); double[] up = {0, 1.6, .8}; for (int i = 0; i < 3; i++) { double z = -5.6 + i * 5.6, u = 2.6 + up[i]; b(M.CASING, -4, u, z - 2.5, 8, 5, 5); b(M.PAINT, -4, u + 4.9, z - 2.5, 8, 1, 5, .2); b(M.PAINT, -3, u + 5.9, z - 1.5, 6, 1, 3); if (i > 0) two(M.STONE, 3.2, 2, z - 1, 1, 3, 2, -.05); }
        b(M.STONE, -6, 7, -8.3, 12, 2, 2, -.1); b(M.BRASS, -2.5, 4.2, -3.3, 5, 4, 1, .1); b(M.BRASS, -2.5, 4.6, 2.3, 5, 4, 1, .1); on("crest", "body", 0, 11.1, 0); disc(M.BRASS, -.5, 1, 11.1, 0, 4, 0); b(M.IRON, -.5, 10.6, -.5, 1, 1, 1, .15); spin("crest", "key", "x", .5);
        gauge("body", 4.8, -8.1);
        on("head", "body", 0, 7.4, -8); b(M.STONE, -3, 6.8, -9.4, 6, 3, 2); for (int s = -1; s <= 1; s += 2) lamp(s * 1.9, 7, -10.9);
        on("cap", "head", 0, 9.8, -8.6); for (int s = -1; s <= 1; s += 2) { on(s < 0 ? "feeler_right" : "feeler_left", "cap", s * 1.6, 9.4, -8.4, 18, 0, s * 14); double x = s * 1.6; b(M.IRON, x - .5, 9.4, -8.9, 1, 4, 1, -.15); b(M.BRASS, x - .5, 13, -8.9, 1, 1, 1, .2); }
        keys(9, 8); arms(6.9, 8, -7.2, 1, 3);
    }
}
