/** Coiler: a snail on one broad belt, with a mainspring of a shell. */
public class Coiler extends AutoKit {
    void model() {
        on("track", null, 0, 1.3, 0); b(M.BELT, -3.5, .3, -7, 7, 2, 14); b(M.BELT, -3.5, .8, -8, 7, 1, 16, -.03);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) cog((s < 0 ? "wheel_r" : "wheel_l") + (i + 1), s < 0 ? -4.35 : 3.35, 1.9, -5.7 + i * 3.8, 3, M.STONE, M.WOOD, 2.1);
        on("body", null, 0, 2.4, 0); b(M.CASING, -3, 2.3, -7, 6, 3, 14); b(M.BRASS, -3, 4.6, -7, 6, 1, 14, .15); b(M.STONE, -2, 4.8, 5.4, 4, 1, 4);
        on("shell", "body", 0, 9.6, 1); disc(M.PAINT, -2.5, 5, 9.6, 1, 11, 0); disc(M.BRASS, -.5, 1, 9.6, 1, 11, .3);
        for (int s = -1; s <= 1; s += 2) { disc(M.BRASS, s < 0 ? -2.9 : 1.9, 1, 9.6, 1, 9, 0); disc(M.PAINT, s < 0 ? -3.3 : 2.3, 1, 9.4, 1.3, 7, 0); disc(M.BRASS, s < 0 ? -3.7 : 2.7, 1, 9.2, 1, 5, 0); }
        for (int s = -1; s <= 1; s += 2) { double x = s < 0 ? -4.2 : 3.2; on(s < 0 ? "coil_right" : "coil_left", "shell", s * 3.7, 9.4, 1.2); disc(M.STONE, x, 1, 9.4, 1.2, 3, 0); b(M.IRON, x, 8.9, .7, 1, 1, 1, .2); spin(s < 0 ? "coil_right" : "coil_left", "key", "x", .5); }
        on("neck", "body", 0, 5, -7); b(M.STONE, -1.5, 4.8, -8.4, 3, 5, 3); b(M.BRASS, -1.5, 8.2, -8.4, 3, 1, 3, .25); b(M.STONE, -5, 6.6, -7.4, 10, 2, 2, -.05); gauge("body", 6.6, -8.4);
        on("head", "body", 0, 9.6, -7.4); b(M.STONE, -3, 9.4, -10, 6, 3, 3); b(M.BRASS, -3, 9.2, -10, 6, 1, 3, .12); for (int s = -1; s <= 1; s += 2) { b(M.IRON, s * 1.9 - .5, 12, -8.9, 1, 1, 1); lamp(s * 1.9, 12.8, -9.8); } on("cap", "head", 0, 12.3, -8.5); b(M.BRASS, -.5, 12.2, -9.6, 1, 1, 2, .1);
        keys(9.6, 6.6); arms(6.2, 7.6, -6.4, 1, 3);
    }
}
