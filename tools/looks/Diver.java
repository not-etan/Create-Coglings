/** Diver: a diving suit on lead boots, one round window for a face. */
public class Diver extends AutoKit {
    void model() {
        for (int s = -1; s <= 1; s += 2) { double q = s * 2.2; on(s < 0 ? "right_leg" : "left_leg", null, q, 4.8, 0); b(M.IRON, q - 1, 1.8, -.8, 2, 3, 2); b(M.BRASS, q - 1, 3, -.8, 2, 1, 2, .2); b(M.STONE, q - 1.5, 0, -3, 3, 2, 5); b(M.BRASS, q - 1.5, .5, -3.2, 3, 1, 2, .12); }
        on("body", null, 0, 4.6, 0); b(M.CASING, -4, 4.6, -3.5, 8, 4, 7); b(M.BRASS, -4.5, 8.4, -4, 9, 1, 8, .1); two(M.COPPER, 3.8, 8.4, -3.3, 1, 1, 1, .15); two(M.COPPER, 3.8, 8.4, 2.3, 1, 1, 1, .15); gauge("body", 6.25, -3.5); keys(9, 4);
        on("lung", "body", 0, 4.8, 3.5); two(M.PAINT, 1, 5, 3.5, 2, 3, 2, 0); two(M.BRASS, 1, 7.8, 3.5, 2, 1, 2, .08); two(M.BRASS, 1, 4.6, 3.5, 2, 1, 2, .08);
        on("head", "body", 0, 9.6, 0); b(M.PAINT, -4, 9.6, -4, 8, 6, 8); b(M.PAINT, -3, 15.5, -3, 6, 1, 6); b(M.BRASS, -4, 9.5, -4, 8, 1, 8, .12); round(M.BRASS, 0, 12.6, -4.8, 6, 1, 0); round(M.EYE, 0, 12.6, -5, 4, 1, 0); b(M.EYE, -1.5, 11.1, -4.95, 3, 3, 1); b(M.IRON, -.5, 10.2, -5.2, 1, 5, 1, -.25); b(M.IRON, -2.5, 12.1, -5.2, 5, 1, 1, -.25);
        for (int s = -1; s <= 1; s += 2) { double a = s < 0 ? -4.5 : 3.5; b(M.BRASS, a, 11.1, -1, 1, 3, 2); b(M.BRASS, a, 11.6, -1.5, 1, 2, 3, -.02); b(M.GLASS, s < 0 ? -4.75 : 3.75, 12.1, -.5, 1, 1, 1, .15); }
        on("cap", "head", 0, 16.4, 0); b(M.BRASS, -1, 16.4, -1, 2, 1, 2); b(M.BRASS, -.5, 17.2, -.5, 1, 1, 1, -.1);
        arms(6.1, 8.2, 0, 1, 3);
    }
}
