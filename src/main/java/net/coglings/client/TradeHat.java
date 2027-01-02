package net.coglings.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.card.Trade;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/**
 * The hats that belong to a trade. All are made of plain cloth, tinted piece by piece, so that the trim can take the colour of the crew.
 * Each is built standing on its brim, and {@link HatLayer} puts it on.
 */
public final class TradeHat {
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/felt.png");
    /** Drawn a little flatter than they are built. */
    static final float HIGH = 0.92F;
    private static final int NAVY = 0x2b4a86, WHITE = 0xf3f1ea, RED = 0xc23028, DARK = 0x2b2d33, YEL = 0xf0c02e, GOLD = 0xd9a441, STRAW = 0xdcbf78, PINK = 0xf08aa8, FLAME = 0xff9a2a;
    private static final Map<Trade, TradeHat> ALL = new EnumMap<>(Trade.class);

    /** Trim takes the dye of its Cogling. Of the two lamps one is lit, depending on whether there is work. */
    private enum Lamp { NONE, TRIM, WAITS, WORKS }
    private record Tint(int color, Lamp lamp) {}
    private record Piece(Tint tint, ModelPart part) {}

    private final Map<Tint, List<ModelPart.Cube>> cubes = new LinkedHashMap<>();
    private final List<Piece> pieces = new ArrayList<>();
    /** How tall it is as built. */
    private float tall;

    static TradeHat of(Trade t) { return ALL.computeIfAbsent(t, TradeHat::new); }

    private TradeHat(Trade t) {
        build(t);
        cubes.forEach((tint, l) -> pieces.add(new Piece(tint, new ModelPart(l, Map.of()))));
    }

    float tall() { return tall; }

    void render(PoseStack ms, VertexConsumer to, int light, int overlay, Cogling c) { render(ms, to, light, overlay, c.paint(), works(c.status()), c.status() != CoglingStatus.UNWOUND); }

    void render(PoseStack ms, VertexConsumer to, int light, int overlay, int paint, boolean works, boolean awake) {
        for (Piece p : pieces) {
            Lamp l = p.tint.lamp;
            boolean lit = l == Lamp.WORKS && works || l == Lamp.WAITS && !works && awake;
            int color = switch (l) {
                case TRIM -> paint == Cogling.COPPER ? p.tint.color : paint;
                case WAITS -> lit ? 0xff4a3a : 0x5e2420;
                case WORKS -> lit ? 0x5be36a : 0x1f4d2a;
                case NONE -> p.tint.color;
            };
            p.part.render(ms, to, lit ? LightTexture.FULL_BRIGHT : light, overlay, 0xFF000000 | color);
        }
    }

    /** As the sign for its trade on a screen, in a square of sixteen pixels. */
    public static void icon(GuiGraphics g, Trade t, int x, int y) {
        TradeHat h = of(t);
        PoseStack ms = g.pose();
        ms.pushPose();
        ms.translate(x + 8, y + 9 + h.tall * 0.45F, 100);
        ms.scale(20, 20, 20);
        ms.mulPose(Axis.XP.rotationDegrees(-22));
        ms.mulPose(Axis.YP.rotationDegrees(205));
        g.flush();
        Lighting.setupForEntityInInventory();
        h.render(ms, g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(SHEET)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Cogling.COPPER, true, true);
        g.flush();
        Lighting.setupFor3DItems();
        ms.popPose();
    }

    private static boolean works(CoglingStatus s) {
        return switch (s) { case WALKING, WORKING, CRANKING, STEERING, WATCHING, DRIVING -> true; default -> false; };
    }

    private void b(int color, double x, double y, double z, double w, double h, double d) { add(new Tint(color, Lamp.NONE), x, y, z, w, h, d); }
    private void trim(int usual, double x, double y, double z, double w, double h, double d) { add(new Tint(usual, Lamp.TRIM), x, y, z, w, h, d); }
    private void lamp(Lamp l, double x, double y, double z, double w, double h, double d) { add(new Tint(0, l), x, y, z, w, h, d); }
    private void brim(int color, double wide) { b(color, -wide / 2, -1, -wide / 2, wide, 1, wide); }

    private void add(Tint tint, double x, double y, double z, double w, double h, double d) {
        tall = Math.max(tall, (float) -y);
        cubes.computeIfAbsent(tint, k -> new ArrayList<>()).add(cube(x, y, z, w, h, d));
    }

    private static ModelPart.Cube cube(double x, double y, double z, double w, double h, double d) {
        return new ModelPart.Cube(0, 0, (float) x, (float) y, (float) z, (float) w, (float) h, (float) d, 0, 0, 0, false, 64, 64, EnumSet.allOf(Direction.class));
    }

    /** At the side of the forester's hat, leaning back. */
    private void feather(int color) {
        ModelPart p = new ModelPart(List.of(cube(0, -3, -0.4, 0.35, 3.2, 0.9)), Map.of());
        p.setPos(3.75F, -1.3F, -0.6F);
        p.xRot = (float) Math.toRadians(-35);
        pieces.add(new Piece(new Tint(color, Lamp.NONE), p));
    }

    private void build(Trade t) {
        switch (t) {
            case FARMER -> {
                brim(STRAW, 12.6); b(0xe7cf8f, -3.3, -4, -3.3, 6.6, 3, 6.6); trim(0x6fa53a, -3.4, -2, -3.4, 6.8, 1, 6.8);
            }
            case HERDER -> {
                int c = 0x8d7a68, d = 0x776656; b(d, -4.3, -1.3, -4.1, 8.6, 1.3, 8.3); b(c, -4.8, -2.7, -4.9, 9.6, 1.5, 9.4); b(c, -4, -3.4, -3.6, 8, 0.8, 7.6);
                b(d, -3.6, -0.9, -6.2, 7.2, 0.8, 2.3); trim(PINK, -4.4, -1, -4.2, 8.8, 0.7, 8.5); b(0xa08d7a, -0.6, -3.7, -0.4, 1.2, 0.4, 1.2);
            }
            case WRANGLER -> {
                int c = 0xa9743c, d = 0x94632f; b(d, -5.4, -0.9, -5.6, 10.8, 0.9, 11.6);
                for (int q = -1; q < 2; q += 2) { b(d, q < 0 ? -6.6 : 5.4, -1.7, -4.6, 1.2, 1.3, 9.4); b(c, q < 0 ? -7.1 : 6.1, -2.9, -3.8, 1, 1.4, 7.8); }
                b(c, -3.9, -3.6, -3.9, 7.8, 2.8, 7.8); b(c, -3.5, -4.9, -3.4, 2.7, 1.4, 6.9); b(c, 0.8, -4.9, -3.4, 2.7, 1.4, 6.9); b(d, -0.9, -4.3, -3, 1.8, 0.8, 6.2);
                trim(0x5a2f1c, -4, -1.8, -4, 8, 0.9, 8); b(GOLD, -0.9, -2.5, -4.35, 1.8, 1.8, 0.4); b(0xf3cf6a, -0.4, -2, -4.5, 0.8, 0.8, 0.3);
            }
            case ANGLER -> {
                b(0x4c7f8e, -5, -0.9, -4.9, 10, 0.9, 9.8); b(0x5d93a2, -3.9, -3.7, -3.8, 7.8, 2.9, 7.6); b(0x6aa0ae, -3.3, -4.2, -3.2, 6.6, 0.6, 6.4);
                trim(0xd8cfb4, -4, -1.7, -3.9, 8, 0.8, 7.8); b(0xd9533a, 1.6, -2.3, -4.2, 0.8, 0.8, 0.4); b(WHITE, 1.6, -1.5, -4.2, 0.8, 0.7, 0.4); b(0xe0a73c, 3.9, -2.2, -1, 0.3, 1.3, 0.7);
            }
            case FORESTER -> {
                brim(0x2f5f2c, 10); b(0x3f7a3a, -3.6, -3.7, -3.6, 7.2, 2.8, 7.2); b(0x4b8a45, -2.9, -4.3, -2.9, 5.8, 0.7, 5.8); trim(0x6a4526, -3.7, -1.8, -3.7, 7.4, 0.8, 7.4);
                feather(0xa8402f);
            }
            case REEFKEEPER -> {
                b(0x2f6d84, -4.1, -2.9, -3.9, 8.2, 2.9, 7.8); b(0x397d96, -3.4, -3.6, -3.2, 6.8, 0.8, 6.4); b(0x24566a, -4.35, -1.3, -3.95, 8.7, 1.1, 8);
                b(0x2b3038, -3.5, -2.3, -5.1, 7, 2.7, 1.2); b(GOLD, -3.1, -1.95, -5.25, 6.2, 2, 0.3); b(0x8fd3e6, -2.7, -1.6, -5.4, 2.4, 1.3, 0.3);
                b(0x8fd3e6, 0.3, -1.6, -5.4, 2.4, 1.3, 0.3); trim(0x24566a, -4.4, -1.05, 3.5, 8.8, 0.6, 0.6);
            }
            case BUILDER -> {
                brim(0xd9a81e, 10); b(0xd9a81e, -3.6, -0.95, -6.6, 7.2, 0.9, 2); b(YEL, -4.1, -4.2, -4.1, 8.2, 3.3, 8.2); trim(0xfff0b0, -0.9, -4.9, -4.2, 1.8, 0.8, 8.4);
            }
            case WRECKER -> {
                brim(0xc8641c, 10); b(0xc8641c, -3.6, -1, 4.6, 7.2, 1, 2); b(0xf0842c, -4.1, -4.2, -4.1, 8.2, 3.3, 8.2); trim(WHITE, -4.15, -2.6, -4.15, 8.3, 0.8, 8.3);
            }
            case GARDENER -> {
                b(0x7f8153, -5.3, -0.8, -5.1, 10.6, 0.8, 10.2); b(0x8d8f5e, -4, -3.6, -3.8, 8, 2.9, 7.6); b(0x999b69, -3.5, -4, -3.3, 7, 0.5, 6.6); trim(0xd9cfae, -4.1, -1.7, -3.9, 8.2, 0.8, 7.8);
                b(0xf0d9dd, 1.9, -2, -4.2, 1.2, 1.2, 0.4); b(YEL, 2.25, -1.65, -4.35, 0.5, 0.5, 0.3);
            }
            case POLISHER -> {
                b(0xe0794f, -4.4, -2, -4.3, 8.8, 2.2, 8.6); b(0xf09a6c, -3.6, -3.3, -3.5, 7.2, 1.4, 7); trim(0x58b89a, -4.5, -0.4, -4.4, 9, 0.8, 8.8); b(0xffd9b8, -2.6, -3.6, -2.6, 2, 0.5, 2);
            }
            case MINER -> {
                brim(0x9a7a2a, 10); b(0xc9a03a, -4, -4, -4, 8, 3, 8); b(DARK, -1.7, -3.9, -5.2, 3.4, 2.9, 1.4); b(0xfff6b0, -1.1, -3.4, -5.6, 2.2, 1.9, 0.5);
            }
            case RELIC_HUNTER -> {
                b(0x8a6b45, -5.2, -0.9, -5.4, 10.4, 0.9, 10.8); b(0xa5835a, -3.9, -3.8, -4, 7.8, 3, 8); b(0xb39167, -3, -4.4, -3.1, 6, 0.7, 6.2); trim(0x5d4426, -4, -1.8, -4.1, 8, 0.9, 8.2);
                b(GOLD, -0.6, -1.75, -4.3, 1.2, 0.8, 0.3);
            }
            case MECHANIC -> {
                b(0x8a6a48, -4.2, -3.2, -4.1, 8.4, 3.2, 8.2); b(0x96754f, -3.5, -3.9, -3.4, 7, 0.8, 6.8); trim(0x5f4630, -4.65, -1.2, -4.65, 9.3, 1.5, 9.3);
                b(GOLD, -4.3, -2.3, -6.2, 3.9, 3.3, 1.9); b(GOLD, 0.4, -2.3, -6.2, 3.9, 3.3, 1.9); b(0x86d8f2, -3.5, -1.5, -6.5, 2.3, 1.7, 0.4); b(0x86d8f2, 1.2, -1.5, -6.5, 2.3, 1.7, 0.4);
            }
            case SWEEPER -> {
                b(0xe9e4d6, -4.9, -2, -4.9, 9.8, 2, 9.8); b(0x3fb5a5, -4.4, -4.2, -4.3, 8.8, 2.4, 8.6); b(0x58ccbc, -3, -5.2, -2.9, 6, 1.2, 5.8); b(0x3fb5a5, 3, -3, 4, 2.6, 1.4, 1.4);
                b(0x3fb5a5, 1, -2.1, 4, 1.4, 2.9, 1.2);
            }
            case MOPPER -> {
                int c = 0x7fb0c6; b(c, -4.2, -3, -4, 8.4, 3, 8); b(0x90bed2, -3.5, -3.8, -3.3, 7, 0.9, 6.6); b(0x6797ad, -3.5, -0.8, -6, 7, 0.7, 2.2);
                trim(0xe8e4d6, -4.3, -1.4, -4.1, 8.6, 0.5, 8.2);
            }
            case LAMPLIGHTER -> {
                int c = 0x2f3050; b(0x272842, -5.2, -0.8, -5, 10.4, 0.8, 10); b(c, -3.7, -4.6, -3.5, 7.4, 3.9, 7); b(0x383a5e, -3.3, -5, -3.1, 6.6, 0.5, 6.2);
                trim(0xb98a3a, -3.8, -1.7, -3.6, 7.6, 0.9, 7.2); b(0xffd777, -0.7, -1.9, -3.9, 1.4, 1.3, 0.4);
            }
            case FIREFIGHTER -> {
                b(0x8e1d18, -4.8, -1, -4.9, 9.6, 1, 12); b(RED, -4, -4, -4, 8, 3.1, 8); b(0xe0483c, -0.8, -5, -4.1, 1.6, 1.1, 8.2); b(GOLD, -1.8, -4.6, -4.7, 3.6, 3.4, 0.7);
            }
            case TIDE_WATCHER -> {
                int c = 0xefe9da; b(0xe2dac6, -5.3, -0.8, -5.6, 10.6, 0.8, 11.4); b(c, -4.1, -3.4, -4, 8.2, 2.7, 8); b(0xf6f1e4, -3.3, -4.3, -3.2, 6.6, 1, 6.4);
                b(0xe2dac6, -0.6, -4.8, -0.6, 1.2, 0.6, 1.2); trim(0x2f8fa3, -4.2, -1.7, -4.1, 8.4, 0.9, 8.2); b(0xc9553a, -0.9, -2.3, -4.45, 1.8, 1.7, 0.5);
                b(WHITE, -0.4, -1.85, -4.6, 0.8, 0.8, 0.3);
            }
            case PAVER -> {
                int c = 0xb4c93a; b(0xa3b733, -4.7, -0.8, -5.4, 9.4, 0.8, 10.2); b(c, -4.2, -3.3, -4, 8.4, 2.6, 8.2); b(0xc4d84e, -3.3, -4.1, -3.2, 6.6, 0.9, 6.6);
                b(0xa3b733, -0.8, -4.5, -3.4, 1.6, 0.5, 7); trim(0xdfe6ea, -4.3, -1.7, -4.1, 8.6, 0.8, 8.4); b(0xe8622c, -0.9, -2.3, -4.5, 1.8, 0.6, 0.5);
                b(0xe8622c, -0.5, -3, -4.45, 1, 0.8, 0.4); b(WHITE, -0.7, -2.5, -4.6, 1.4, 0.3, 0.4);
            }
            case QUARTERMASTER -> {
                int c = 0x2f4a38; b(0x223629, -4.3, -2, -4.1, 8.6, 2, 8.3); b(c, -4.1, -4.1, -3.7, 8.2, 2.2, 7.8);
                b(0x3a5a45, -3.7, -4.9, -2.6, 7.4, 0.9, 6.4); b(0x17251c, -3.6, -0.8, -6.2, 7.2, 0.8, 2.3); b(0xf2bf3a, -4.5, -1.95, -4.3, 9, 1.05, 8.7);
                trim(0x223629, -4.4, -0.85, -4.2, 8.8, 0.7, 8.5); b(GOLD, -1.1, -3.7, -4.1, 2.2, 0.7, 0.5); b(GOLD, -0.4, -3.1, -4.1, 0.8, 1, 0.5);
            }
            case MEDIC -> {
                b(0xf1eee4, -4.3, -2.9, -4.1, 8.6, 2.9, 8.3); b(WHITE, -3.6, -3.7, -3.4, 7.2, 0.9, 6.9); trim(0x3f9d6b, -4.4, -0.9, -4.2, 8.8, 0.8, 8.5);
                b(0x2f9a62, -0.5, -3.2, -4.5, 1, 2.2, 0.5); b(0x2f9a62, -1.2, -2.55, -4.5, 2.4, 0.9, 0.45);
            }
            case STEWARD -> {
                b(WHITE, -4.2, -2.6, -4.9, 8.4, 2.6, 9.8); b(0xe4e0d4, -1.5, -4, -4.5, 3, 1.5, 9); trim(0x2f8f86, -4.25, -1.5, -4.95, 8.5, 0.9, 9.9);
            }
            case COOK -> {
                b(WHITE, -3.9, -3.4, -3.8, 7.8, 3.4, 7.6); b(0xfffdf6, -5, -7, -4.9, 10, 3.8, 9.8); b(0xe4e0d4, -3.4, -8, -3.3, 6.8, 1.2, 6.6);
            }
            case MERCHANT -> {
                b(0x27795b, -3.9, -2.9, -3.8, 7.8, 2.9, 7.6); b(0x2e8b57, -4.5, -1.6, -4.4, 9, 1.6, 8.8); b(0x58c98a, -4.3, -0.8, -7.6, 8.6, 0.7, 3.4);
                b(0x3ddc84, -0.9, -3.2, -4.7, 1.8, 2, 0.6);
            }
            case DRIVER -> {
                b(0x5f3d22, -4.5, -2.6, -4.3, 9, 2.6, 8.8); b(0x74502f, -3.7, -3.6, -3.5, 7.4, 1.1, 7.2); b(0x5f3d22, -5.2, -1, -2, 1, 4.8, 4); b(0x5f3d22, 4.2, -1, -2, 1, 4.8, 4);
                b(GOLD, -3.9, -2.8, -5.6, 3.3, 2.3, 1.4); b(GOLD, 0.6, -2.8, -5.6, 3.3, 2.3, 1.4); b(0xc9f0ff, -3.3, -2.3, -5.8, 2.1, 1.3, 0.3); b(0xc9f0ff, 1.2, -2.3, -5.8, 2.1, 1.3, 0.3);
            }
            case ROWER -> {
                trim(NAVY, -4.4, -1.2, -4.2, 8.8, 1.2, 8.4); b(WHITE, -4.2, -2.4, -4, 8.4, 1.2, 8); trim(NAVY, -4, -3.6, -3.8, 8, 1.2, 7.6);
                b(0x35528c, -3.3, -4.3, -3.1, 6.6, 0.8, 6.2);
            }
            case CAPTAIN -> {
                trim(NAVY, -4.2, -1.9, -4, 8.4, 1.9, 8.2); b(WHITE, -4.9, -4.2, -4.8, 9.8, 2.4, 9.6); b(DARK, -3.5, -0.9, -6, 7, 0.85, 2.2); b(GOLD, -1.4, -3.6, -5.1, 2.8, 2, 0.4);
            }
            case ENGINEER -> {
                b(0x40536e, -4.2, -2, -4, 8.4, 2, 8.2);
                for (int k = 0; k < 9; k++) b(k % 2 == 0 ? 0x5a7190 : 0xe4e1d6, -4.7 + k * 1.045, -4, -4.5, 1.045, 2, 9); b(0x35455c, -3.5, -0.9, -6, 7, 0.85, 2.2);
            }
            case DECKHAND -> {
                b(0xe8b92e, -5, -1, -5.4, 10, 1, 10); b(0xe8b92e, -4.4, -0.6, 4.4, 8.8, 1, 2); b(0xf4cf4c, -4, -3.6, -4, 8, 2.7, 8); b(0xf4cf4c, -2.9, -4.6, -2.9, 5.8, 1.1, 5.8);
                trim(0xc8961c, -4.1, -1.8, -4.1, 8.2, 0.8, 8.2);
            }
            case GUARD -> {
                brim(0x9aa2ab, 10); b(0xb9c0c8, -3.8, -3.6, -3.8, 7.6, 2.7, 7.6); b(0xc6ccd3, -3, -4.3, -3, 6, 0.8, 6); trim(0x3f62cc, -0.6, -5, -3.4, 1.2, 0.9, 6.8);
                trim(0x3f62cc, -3.9, -1.6, -3.9, 7.8, 0.6, 7.8);
            }
            case SPUDSLINGER -> {
                int c = 0x6e6a45, d = 0x5f5b3a; b(d, -4.8, -0.9, -4.7, 9.6, 0.9, 9.4); b(c, -4.5, -3, -4.3, 9, 2.2, 8.6); b(c, -3.9, -4.1, -3.7, 7.8, 1.2, 7.4); b(c, -2.9, -4.7, -2.7, 5.8, 0.7, 5.4); trim(0x8b7b4c, -4.6, -1.6, -4.4, 9.2, 0.7, 8.8);
                for (int q = -1; q < 2; q += 2) b(0x4b3a24, q * 4.45 - 0.25, 0, -1.2, 0.5, 4.6, 0.9); b(0xc79a55, -0.9, -3.3, -4.5, 1.8, 1.3, 0.4); b(0x8a6230, -0.4, -2.9, -4.6, 0.5, 0.4, 0.3);
            }
            case HAULER -> {
                trim(0x565d68, -4.3, -2, -4, 8.6, 2, 8.2); b(0x6f7784, -4.8, -3.6, -4.6, 9.6, 1.8, 9.4); b(0x454b55, -3.5, -0.9, -6.2, 7, 0.85, 2.4); b(GOLD, -0.6, -4, -0.6, 1.2, 0.5, 1.2);
            }
            case POSTIE -> {
                trim(0x1d3260, -4.2, -2, -4, 8.4, 2, 8.2); b(NAVY, -4.8, -4.4, -4.6, 9.6, 2.4, 9.4); b(0x16213f, -3.6, -0.8, -6.4, 7.2, 0.75, 2.6); b(WHITE, -1.7, -3.9, -4.95, 3.4, 2.1, 0.4);
                b(RED, -0.5, -3.4, -5.1, 1, 1, 0.3);
            }
            case PORTER -> {
                b(0xb02a30, -4.2, -3, -4, 8.4, 3, 8); b(GOLD, -4.3, -1.1, -4.1, 8.6, 0.8, 8.2); b(0x982328, -3.6, -3.4, -3.4, 7.2, 0.5, 6.8); b(GOLD, -0.5, -3.9, -0.5, 1, 0.6, 1);
            }
            case RUNNER -> {
                int c = 0x7d6aa0; b(c, -4.2, -2.8, -4, 8.4, 2.8, 8); b(0x8b78ae, -3.5, -3.6, -3.3, 7, 0.9, 6.6); b(0x66558a, -3.5, -0.8, -6, 7, 0.7, 2.2); trim(0xe6dfd0, -4.3, -1.4, -4.1, 8.6, 0.6, 8.2);
                for (int q = -1; q < 2; q += 2) { double x = q < 0 ? -4.5 : 4.2; b(WHITE, x, -2.5, -1.2, 0.3, 0.6, 2.6); b(WHITE, x, -2, -1.2, 0.3, 0.6, 1.8); }
            }
            case OPERATOR -> {
                brim(0x3a2c22, 10); b(0x4d3b2d, -3.9, -4.4, -3.9, 7.8, 3.5, 7.8); b(0x4d3b2d, -3, -5.2, -3, 6, 0.9, 6); trim(0x8a5a2e, -4, -1.9, -4, 8, 1, 8);
                b(GOLD, -3.1, -4.9, -4.9, 6.2, 3.3, 1); b(DARK, -2.6, -4.4, -5.1, 5.2, 2.3, 0.4); lamp(Lamp.WAITS, -2.2, -4.1, -5.4, 1.9, 1.7, 0.5);
                lamp(Lamp.WORKS, 0.3, -4.1, -5.4, 1.9, 1.7, 0.5);
            }
            case YARDMASTER -> {
                b(0x3f2b1c, -4.3, -2, -4.1, 8.6, 2, 8.3); b(0x573b26, -4.8, -3.8, -4.7, 9.6, 1.9, 9.4); b(0x2b1d13, -3.6, -0.8, -6.2, 7.2, 0.8, 2.3); b(0xf2bf3a, -4.5, -1.95, -4.3, 9, 1.05, 8.7);
                trim(0x3f2b1c, -4.4, -0.85, -4.2, 8.8, 0.7, 8.5); b(0x1f6b3a, -1.9, -3.5, -5, 1.6, 1.5, 0.4); b(0xa02c22, 0.3, -3.5, -5, 1.6, 1.5, 0.4);
                lamp(Lamp.WORKS, -1.5, -3.15, -5.15, 0.8, 0.8, 0.3); lamp(Lamp.WAITS, 0.7, -3.15, -5.15, 0.8, 0.8, 0.3);
            }
            case CRANKER -> {
                int c = 0x7d3a32; trim(0x93483e, -4.4, -1.6, -4.1, 8.8, 1.7, 8.2); b(c, -4.1, -3.7, -3.8, 8.2, 2.2, 7.6); b(c, -3.2, -4.5, -2.9, 6.4, 0.9, 5.8);
                b(GOLD, -0.8, -1.5, -4.35, 1.6, 1.4, 0.4);
            }
            case CRAFTER -> {
                int c = 0xb9a27a, d = 0xa48d66; b(d, -4.3, -1.4, -4.1, 8.6, 1.4, 8.3); b(c, -4.5, -3.3, -4.4, 9, 2, 8.8); b(0xc6b08a, -3.8, -4, -3.7, 7.6, 0.8, 7.3); b(d, -3.5, -0.8, -6.1, 7, 0.75, 2.3);
                trim(0x4f7f8a, -4.4, -1.5, -4.2, 8.8, 0.6, 8.5); b(0xe8b53a, 4.5, -2.1, -3.2, 0.7, 0.7, 4.6); b(0xf0d9b0, 4.5, -2.1, -3.8, 0.7, 0.7, 0.6); b(DARK, 4.7, -1.9, -4.1, 0.3, 0.3, 0.3); b(0xd9786a, 4.5, -2.1, 1.4, 0.7, 0.7, 0.6);
            }
            case STOKER -> {
                b(DARK, -4.3, -2.4, -4.2, 8.6, 2.4, 8.4); b(0x4a4d55, -3.6, -3.4, -3.5, 7.2, 1, 7); b(GOLD, -3.9, -2.3, -5.4, 3.2, 2.6, 1.3); b(GOLD, 0.7, -2.3, -5.4, 3.2, 2.6, 1.3);
                b(0x7a2c16, -3.3, -1.7, -5.6, 2, 1.4, 0.3); b(0x7a2c16, 1.3, -1.7, -5.6, 2, 1.4, 0.3); b(FLAME, -1, -3, -4.4, 2, 1.2, 0.3);
            }
        }
    }
}
