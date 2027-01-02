package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What makes a specialist on a farm, on a building site or underground, as far as it shows. All of it hangs at the left hip: x leads away from the body, y down, z to its back. */
final class FarmWear {
    private FarmWear() {}

    static void add(Map<Specialty, Function<CoglingModel, Wear>> to) {
        to.put(Specialty.SEED_DRILL, m -> hip(Wear.box(Wear.GREEN, 0.55F, -2, -1.35F, 2.15F, -1.6F, 1.35F), Wear.box(Wear.BRASS, 0.15F, -1.75F, -1.75F, 2.55F, -1.05F, 1.75F), Wear.box(Wear.BRASS, 0.45F, -1.1F, -1.25F, 2.25F, 0.15F, 1.25F), Wear.box(Wear.COPPER, 0.75F, 0.1F, -0.8F, 1.95F, 0.75F, 0.8F), Wear.box(Wear.STEEL, 0.95F, 0.7F, -0.4F, 1.75F, 2, 0.4F)));
        to.put(Specialty.COMPOST_DRUM, m -> hip(Wear.box(Wear.WOOD, 0.1F, -0.75F, -1.9F, 2.6F, 0.75F, 1.9F), Wear.box(Wear.WOOD, 0.6F, -1.25F, -1.89F, 2.1F, 1.25F, 1.89F), Wear.box(Wear.WOOD, 0.33F, -1.02F, -1.88F, 2.37F, 1.02F, 1.88F),
            Wear.box(Wear.IRON, 0.02F, -0.83F, -1.5F, 2.68F, 0.83F, -1.05F), Wear.box(Wear.IRON, 0.52F, -1.33F, -1.49F, 2.18F, 1.33F, -1.06F), Wear.box(Wear.IRON, 0.02F, -0.83F, 1.05F, 2.68F, 0.83F, 1.5F), Wear.box(Wear.IRON, 0.52F, -1.33F, 1.06F, 2.18F, 1.33F, 1.49F), Wear.box(Wear.GREEN, 2.2F, -0.55F, -0.7F, 2.72F, 0.55F, 0.7F)));
        to.put(Specialty.WICKER_BASKET, m -> hip(Wear.box(Wear.WICKER, 0.35F, -0.6F, -1.6F, 2.35F, 1.3F, 1.6F), Wear.box(Wear.ROPE, 0.15F, -0.95F, -1.85F, 2.55F, -0.45F, 1.85F), Wear.box(Wear.WICKER, 1.15F, -2.7F, -1.8F, 1.55F, -0.9F, -1.4F), Wear.box(Wear.WICKER, 1.15F, -2.7F, 1.4F, 1.55F, -0.9F, 1.8F), Wear.box(Wear.WICKER, 1.16F, -3, -1.5F, 1.54F, -2.6F, 1.5F),
            Wear.box(Wear.RED, 0.6F, -1.5F, -1.1F, 1.9F, -0.9F, 0.1F), Wear.box(Wear.LEATHER, 0.8F, -1.3F, 0.3F, 1.8F, -0.9F, 1.2F)));
        to.put(Specialty.FEEDING_BOTTLE, m -> hip(Wear.box(Wear.WHITE, 0.45F, -0.35F, -0.85F, 2.15F, 1.9F, 0.85F), Wear.box(Wear.GLASS, 0.5F, -0.85F, -0.8F, 2.1F, -0.3F, 0.8F), Wear.box(Wear.COPPER, 0.4F, -1.45F, -0.9F, 2.2F, -0.8F, 0.9F), Wear.box(Wear.LEATHER, 0.9F, -2.2F, -0.4F, 1.7F, -1.4F, 0.4F), Wear.box(Wear.LEATHER, 0.33F, 0.5F, -0.97F, 2.27F, 0.95F, 0.97F)));
        to.put(Specialty.HAND_BELL, m -> bell());
        to.put(Specialty.LASSO, m -> hip(Wear.box(Wear.ROPE, 0.2F, -1.9F, -1.4F, 1.3F, -1.1F, 1.4F), Wear.box(Wear.ROPE, 0.2F, 1.1F, -1.4F, 1.3F, 1.9F, 1.4F), Wear.box(Wear.ROPE, 0.21F, -1.4F, -1.9F, 1.29F, 1.4F, -1.1F), Wear.box(Wear.ROPE, 0.21F, -1.4F, 1.1F, 1.29F, 1.4F, 1.9F),
            Wear.box(Wear.LEATHER, 0.1F, -2.15F, -0.4F, 1.45F, -0.9F, 0.4F), Wear.box(Wear.ROPE, 1.3F, 0.3F, -0.75F, 1.7F, 2.5F, -0.35F), Wear.box(Wear.ROPE, 1.3F, 0.3F, 0.35F, 1.7F, 2.5F, 0.75F), Wear.box(Wear.ROPE, 1.31F, 2.3F, -0.6F, 1.69F, 2.7F, 0.6F), Wear.box(Wear.ROPE, 1.31F, 0.1F, -0.6F, 1.69F, 0.5F, 0.6F)));
        to.put(Specialty.FISHING_NET, m -> hip(Wear.box(Wear.WHITE, 0.25F, -1.5F, -1.7F, 1.85F, 1.1F, 1.7F), Wear.box(Wear.COPPER, 0.12F, -1.9F, -1.9F, 2, -1.3F, 1.9F), Wear.box(Wear.ROPE, 0.14F, -1.35F, -1.05F, 1.97F, 1.2F, -0.65F), Wear.box(Wear.ROPE, 0.14F, -1.35F, 0.65F, 1.97F, 1.2F, 1.05F),
            Wear.box(Wear.IRON, 0.75F, 1, -1.6F, 1.35F, 1.7F, -1), Wear.box(Wear.IRON, 0.75F, 1, -0.3F, 1.35F, 1.7F, 0.3F), Wear.box(Wear.IRON, 0.75F, 1, 1, 1.35F, 1.7F, 1.6F)));
        to.put(Specialty.SALVAGE_HOOK, m -> hip(Wear.box(Wear.STEEL, 0.85F, -1.6F, -0.3F, 1.45F, 1.5F, 0.3F), Wear.box(Wear.ZINC, 0.95F, -2.4F, -0.6F, 1.35F, -1.5F, 0.6F), Wear.box(Wear.STEEL, 0.86F, 1, -1.8F, 1.44F, 1.6F, 1.8F), Wear.box(Wear.STEEL, 0.9F, -0.2F, -2.1F, 1.4F, 1.3F, -1.6F), Wear.box(Wear.STEEL, 0.9F, -0.2F, 1.6F, 1.4F, 1.3F, 2.1F), Wear.box(Wear.STEEL, 1.4F, 1.01F, -0.29F, 2.8F, 1.59F, 0.29F), Wear.box(Wear.STEEL, 2.5F, -0.2F, -0.25F, 3, 1.3F, 0.25F)));
        to.put(Specialty.LOG_TONGS, m -> Wear.atHip(bar(0.35F, 0.5F), bar(0.95F, -0.5F), Fit.part(Wear.box(Wear.BRASS, 0.25F, -0.5F, -0.5F, 1.75F, 0.5F, 0.5F))));
        to.put(Specialty.FOLDING_CRANE, m -> Wear.atHip(Fit.part(Wear.box(Wear.BRASS, 0.1F, 1.1F, -1.3F, 1.95F, 2.3F, 1.3F), Wear.box(Wear.COPPER, 0.35F, 1.35F, -1.5F, 1.7F, 2.05F, 1.5F)), folded(0.5F, 0.42F, -1.9F, 2.1F), folded(1.15F, -0.42F, -2.4F, 1.4F), Fit.part(Wear.box(Wear.ROPE, 1.3F, -2.1F, 1.15F, 1.55F, 0.2F, 1.4F), Wear.box(Wear.STEEL, 1.15F, 0.2F, 0.95F, 1.7F, 0.55F, 1.6F), Wear.box(Wear.STEEL, 1.2F, 0.5F, 1.35F, 1.65F, 1, 1.65F), Wear.box(Wear.STEEL, 1.2F, 0.9F, 0.8F, 1.65F, 1.2F, 1.64F))));
        to.put(Specialty.EARTH_SCOOP, m -> hip(Wear.box(Wear.STEEL, 0.2F, -0.7F, -1.5F, 2.2F, 1.5F, 1.5F), Wear.box(Wear.IRON, 0.05F, -1.1F, -1.75F, 2.4F, -0.55F, 1.75F), Wear.box(Wear.LEATHER, 0.4F, -1.5F, -1.2F, 2, -0.9F, 1.2F), Wear.box(Wear.IRON, 0.4F, 1.3F, -1.3F, 2, 1.75F, 1.3F), Wear.box(Wear.STEEL, 1, 1.7F, -1.1F, 1.5F, 2.3F, -0.7F), Wear.box(Wear.STEEL, 1, 1.7F, -0.2F, 1.5F, 2.3F, 0.2F), Wear.box(Wear.STEEL, 1, 1.7F, 0.7F, 1.5F, 2.3F, 1.1F)));
        to.put(Specialty.TREASURE_COMPASS, m -> Wear.atHip(Fit.part(Wear.box(Wear.COPPER, 0.15F, -1.2F, -1.7F, 1.15F, 1.2F, 1.7F), Wear.box(Wear.COPPER, 0.16F, -1.7F, -1.2F, 1.14F, 1.7F, 1.2F), Wear.box(Wear.WHITE, 0.5F, -1, -1.2F, 1.25F, 1, 1.2F), Wear.box(Wear.WHITE, 0.51F, -1.2F, -1, 1.24F, 1.2F, 1), Wear.box(Wear.BRASS, 0.35F, -2.5F, -0.45F, 0.95F, -1.6F, 0.45F)), needle()));
        to.put(Specialty.JACKHAMMER, m -> unlessHeld(Wear.atHip(Fit.part(Wear.box(Wear.BRASS, 0.7F, -2.5F, -1.7F, 1.3F, -1.95F, 1.7F), Wear.box(Wear.COPPER, 0.3F, -2, -0.75F, 1.7F, 0.5F, 0.75F), Wear.box(Wear.BRASS, 0.2F, -1.2F, -0.85F, 1.8F, -0.6F, 0.85F), Wear.box(Wear.STEEL, 0.65F, 0.4F, -0.35F, 1.35F, 2.5F, 0.35F)))));
        to.put(Specialty.WRECKING_BALL, m -> hip(Wear.box(Wear.IRON, 0.1F, -0.5F, -1.1F, 2.5F, 1.7F, 1.1F), Wear.box(Wear.IRON, 0.4F, -0.8F, -0.8F, 2.2F, 2, 0.8F), Wear.box(Wear.IRON, 0.4F, -0.2F, -1.4F, 2.2F, 1.4F, 1.4F), Wear.box(Wear.ZINC, 1.05F, -1.4F, -0.35F, 1.55F, -0.7F, 0.35F), Wear.box(Wear.STEEL, 0.95F, -2, -0.2F, 1.65F, -1.3F, 0.2F), Wear.box(Wear.ZINC, 1.05F, -2.6F, -0.35F, 1.55F, -1.9F, 0.35F)));
        to.put(Specialty.PRY_BAR, m -> Wear.atHip(turned(0.45F, Wear.box(Wear.RED, 0.6F, -2, -0.3F, 1.2F, 2.2F, 0.3F), Wear.box(Wear.STEEL, 0.62F, 2.1F, -0.25F, 1.18F, 2.9F, 0.25F), Wear.box(Wear.STEEL, 0.58F, -2.7F, -0.32F, 1.22F, -1.9F, 0.32F), Wear.box(Wear.STEEL, 0.6F, -3, -0.1F, 1.2F, -2.5F, 1.1F), Wear.box(Wear.STEEL, 0.62F, -2.9F, 0.9F, 1.18F, -2, 1.3F))));
        to.put(Specialty.MASON_CHISEL, m -> Wear.atHip(turned(0.5F, Wear.box(Wear.WOOD, 0.25F, -0.2F, -0.25F, 0.75F, 2.6F, 0.25F), Wear.box(Wear.WOOD, 0, -1.8F, -1.1F, 1, -0.1F, 1.1F)), turned(-0.5F, Wear.box(Wear.WOOD, 1.05F, -2.1F, -0.35F, 1.65F, -0.2F, 0.35F), Wear.box(Wear.BRASS, 1, -0.3F, -0.4F, 1.7F, 0.2F, 0.4F), Wear.box(Wear.STEEL, 1.1F, 0.1F, -0.3F, 1.6F, 2.3F, 0.3F), Wear.box(Wear.STEEL, 1.15F, 1.8F, -0.55F, 1.55F, 2.5F, 0.55F))));
    }

    private static ModelPart turned(float by, ModelPart.Cube... of) {
        ModelPart p = Fit.part(of);
        p.xRot = by;
        return p;
    }

    /** One half of the folded jib. */
    private static ModelPart folded(float x, float by, float top, float end) { return turned(by, Wear.box(Wear.BRASS, x, top, -0.35F, x + 0.5F, end, 0.35F)); }

    /** What it has in its hand just now doesn't hang at its hip as well. */
    private static Wear unlessHeld(Wear w) {
        return new Wear() {
            private boolean held;
            @Override public void move(Cogling c, float pt, float age) { held = c.tool().isEmpty(); }
            @Override public void draw(PoseStack ms, VertexConsumer to, int light, int over, CoglingModel m) { if (!held) w.draw(ms, to, light, over, m); }
        };
    }

    private static ModelPart needle() { return turned(0.7F, Wear.box(Wear.RED, 1.2F, -1, -0.18F, 1.4F, 0, 0.18F), Wear.box(Wear.STEEL, 1.2F, 0, -0.18F, 1.4F, 1, 0.18F)); }

    /** How far it may stand out before the arm that hangs beside it gets in its way. */
    private static final float ROOM = 2.2F;

    private static Wear hip(ModelPart.Cube... of) {
        ModelPart p = Fit.part(of);
        float out = 0;
        for (ModelPart.Cube c : of) out = Math.max(out, c.maxX);
        p.xScale = Math.min(1, ROOM / out);
        return Wear.atHip(p);
    }

    /** One half of a pair of tongs, with its tooth. */
    private static ModelPart bar(float x, float turned) {
        float d = Math.signum(turned);
        ModelPart p = Fit.part(Wear.box(Wear.STEEL, x, -2.4F, -0.3F, x + 0.6F, 2.2F, 0.3F), Wear.box(Wear.STEEL, x + 0.01F, 1.7F, d > 0 ? -1.2F : -0.2F, x + 0.59F, 2.2F, d > 0 ? 0.2F : 1.2F), Wear.box(Wear.RED, x - 0.06F, -2.9F, -0.37F, x + 0.66F, -1.6F, 0.37F));
        p.xRot = turned;
        return p;
    }

    // ------------------------------------------------------------------------------------------------ at work

    /** What hangs on the line of an angler that doesn't fish with a hook alone: a hoop with a net in it, or a grapnel. Up is up here. */
    private static final ModelPart NET = Fit.part(Wear.box(Wear.COPPER, -3, 0, -3, 3, 0.8F, -2.2F), Wear.box(Wear.COPPER, -3, 0, 2.2F, 3, 0.8F, 3), Wear.box(Wear.COPPER, -3, 0.01F, -3, -2.2F, 0.79F, 3), Wear.box(Wear.COPPER, 2.2F, 0.01F, -3, 3, 0.79F, 3), Wear.box(Wear.WHITE, -2.4F, -2, -2.4F, 2.4F, 0.3F, 2.4F), Wear.box(Wear.ROPE, -0.2F, 0.3F, -2.4F, 0.2F, 0.7F, 2.4F), Wear.box(Wear.ROPE, -2.4F, 0.31F, -0.2F, 2.4F, 0.69F, 0.2F)),
        GRAPNEL = Fit.part(Wear.box(Wear.STEEL, -0.4F, -2.5F, -0.4F, 0.4F, 1.6F, 0.4F), Wear.box(Wear.STEEL, -2, -2.5F, -0.35F, 2, -1.8F, 0.35F), Wear.box(Wear.STEEL, -0.35F, -2.49F, -2, 0.35F, -1.81F, 2), Wear.box(Wear.STEEL, -2.4F, -2, -0.3F, -1.8F, -0.4F, 0.3F), Wear.box(Wear.STEEL, 1.8F, -2, -0.3F, 2.4F, -0.4F, 0.3F), Wear.box(Wear.STEEL, -0.3F, -2, -2.4F, 0.3F, -0.4F, -1.8F), Wear.box(Wear.STEEL, -0.3F, -2, 1.8F, 0.3F, -0.4F, 2.4F));

    @Nullable
    static ModelPart onLine(Cogling c) { return c.specialty() == Specialty.FISHING_NET ? NET : c.specialty() == Specialty.SALVAGE_HOOK ? GRAPNEL : null; }

    /** A link of the chain, one pixel long. */
    private static final ModelPart LINK = Fit.part(Wear.box(Wear.STEEL, -0.35F, -0.2F, -0.9F, 0.35F, 0.2F, 0.9F)), CROSS = Fit.part(Wear.box(Wear.IRON, -0.2F, -0.35F, -0.9F, 0.2F, 0.35F, 0.9F));
    private static final float THICK = 0.5F, NEAR = 0.85F, GRIP = 0.42F;

    /** The trunk that it pulls behind itself on a chain. It lies on the ground there, also on a slope. */
    static void drag(Cogling c, float pt, PoseStack ms, MultiBufferSource buf) {
        BlockState log = Block.byItem(c.shownItem().getItem()).defaultBlockState();
        if (!log.is(BlockTags.LOGS)) log = Blocks.OAK_LOG.defaultBlockState();
        float yaw = Mth.rotLerp(pt, c.yBodyRotO, c.yBodyRot);
        Vec3 at = c.getPosition(pt), back = Vec3.directionFromRotation(0, yaw).scale(-1);
        double near = ground(c, at, back.scale(NEAR)), far = ground(c, at, back.scale(NEAR + 2 * THICK));
        float slope = (float) Math.atan2(far - near, 2 * THICK);
        ms.pushPose();
        ms.mulPose(Axis.YP.rotationDegrees(180 - yaw)); // z leads to its back
        int light = LevelRenderer.getLightColor(c.level(), BlockPos.containing(at.add(back.scale(NEAR + THICK)).add(0, 0.5, 0)));
        ms.pushPose();
        ms.translate(0, near, NEAR);
        ms.mulPose(Axis.XP.rotation(-slope));
        for (int i = 0; i < 2; i++) {
            ms.pushPose();
            ms.translate(-THICK / 2, THICK, i * THICK);
            ms.mulPose(Axis.XP.rotationDegrees(90));
            ms.scale(THICK, THICK, THICK);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(log, ms, buf, light, OverlayTexture.NO_OVERLAY);
            ms.popPose();
        }
        ms.popPose();
        // from its back down to the end of the trunk
        Vec3 from = new Vec3(0, GRIP, 0.3), to = new Vec3(0, near + THICK / 2, NEAR), way = to.subtract(from);
        float step = 1.5F / 16;
        int links = Math.max(1, (int) (way.length() / step));
        ms.translate(from.x, from.y, from.z);
        ms.mulPose(Axis.XP.rotation((float) -Math.atan2(way.y, way.z)));
        var out = buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET));
        for (int i = 0; i < links; i++) {
            ms.translate(0, 0, step);
            (i % 2 == 0 ? LINK : CROSS).render(ms, out, light, OverlayTexture.NO_OVERLAY);
        }
        ms.popPose();
    }

    /** How high the ground is there, from its feet. */
    private static double ground(Cogling c, Vec3 at, Vec3 off) {
        Vec3 from = at.add(off).add(0, 1.1, 0);
        var hit = c.level().clip(new ClipContext(from, from.add(0, -2.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? 0 : hit.getLocation().y - at.y;
    }

    /** It swings with every step. */
    private static Wear bell() {
        ModelPart p = Fit.part(Wear.box(Wear.WOOD, -0.3F, 0, -0.3F, 0.3F, 1.5F, 0.3F), Wear.box(Wear.BRASS, -0.5F, 1.3F, -0.5F, 0.5F, 1.75F, 0.5F), Wear.box(Wear.COPPER, -0.75F, 1.7F, -0.75F, 0.75F, 3, 0.75F), Wear.box(Wear.COPPER, -1.05F, 2.9F, -1.05F, 1.05F, 3.55F, 1.05F), Wear.box(Wear.BRASS, -0.3F, 3.5F, -0.3F, 0.3F, 3.95F, 0.3F));
        p.setPos(1.15F, -2, 0);
        Wear still = Wear.atHip(p);
        return new Wear() {
            @Override public void draw(PoseStack ms, VertexConsumer to, int light, int over, CoglingModel m) { still.draw(ms, to, light, over, m); }
            @Override public void move(Cogling c, float pt, float age) { p.xRot = 0.35F * Mth.sin(c.walkAnimation.position(pt) * 0.9F) * c.walkAnimation.speed(pt); }
        };
    }
}
