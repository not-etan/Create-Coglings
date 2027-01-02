package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.coglings.entity.Cogling;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Line and float of a Cogling that fishes. The float is the game's own picture. */
final class LineView {
    private static final RenderType FLOAT = RenderType.entityCutout(ResourceLocation.withDefaultNamespace("textures/entity/fishing_hook.png"));
    private static final int PARTS = 16;
    private static final Set<Item> KNOWN = new HashSet<>();
    /** Where the Cogling is drawn, upright also when it leans: a line hangs straight down. And and the tip of its rod as seen from there. */
    private static Matrix4f base = new Matrix4f();
    @Nullable private static Vec3 tip;

    private LineView() {}

    static void begin(PoseStack ms) {
        base = new Matrix4f(ms.last().pose());
        tip = null;
    }

    /** Rods look different while the line is out, but only in the hands of players. */
    static void castable(ItemStack rod) {
        if (!KNOWN.add(rod.getItem())) return;
        for (String space : new String[] {"minecraft", BuiltInRegistries.ITEM.getKey(rod.getItem()).getNamespace()}) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(space, "cast");
            ItemPropertyFunction old = ItemProperties.getProperty(rod, id);
            if (old != null) ItemProperties.register(rod.getItem(), id, (s, l, e, n) -> e instanceof Cogling c ? c.line.isOut() ? 1 : 0 : old.call(s, l, e, n));
            if (space.equals("minecraft") && rod.is(net.minecraft.world.item.Items.FISHING_ROD)) return;
        }
    }

    /** Called with the hand as it is right before the rod is drawn. */
    static void rod(PoseStack ms, Cogling c, ItemStack rod) {
        ms.pushPose();
        Minecraft.getInstance().getItemRenderer().getModel(rod, c.level(), c, c.getId()).getTransforms().getTransform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).apply(false, ms);
        Vector3f v = ms.last().pose().transformPosition(14.5F / 16 - 0.5F, 14.5F / 16 - 0.5F, 0, new Vector3f());
        new Matrix4f(base).invert().transformPosition(v);
        tip = new Vec3(v.x, v.y, v.z);
        ms.popPose();
    }

    static void draw(Cogling c, float pt, PoseStack ms, MultiBufferSource buf, Vec3 here) {
        if (!c.line.isOut() || tip == null || c.isInvisible()) return;
        Vec3 from = tip.add(here), to = c.line.at(from, pt).subtract(here);
        ms.pushPose();
        ms.translate(to.x, to.y, to.z);
        ms.pushPose();
        net.minecraft.client.model.geom.ModelPart own = FarmWear.onLine(c);
        int light = LevelRenderer.getLightColor(c.level(), BlockPos.containing(to.add(here).add(0, 0.3, 0)));
        if (own != null) own.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET)), light, OverlayTexture.NO_OVERLAY);
        else {
            ms.scale(0.4F, 0.4F, 0.4F);
            ms.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            PoseStack.Pose p = ms.last();
            VertexConsumer out = buf.getBuffer(FLOAT);
            for (int k = 0; k < 4; k++) {
                int x = k == 1 || k == 2 ? 1 : 0, y = k > 1 ? 1 : 0;
                out.addVertex(p, x - 0.5F, y - 0.5F, 0).setColor(-1).setUv(x, 1 - y).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 1, 0);
            }
        }
        ms.popPose();
        ms.popPose();
        VertexConsumer line = buf.getBuffer(RenderType.lineStrip());
        PoseStack.Pose q = ms.last();
        float slack = c.line.slack(pt);
        Vec3 end = to.add(0, 0.1, 0);
        for (int i = 0; i <= PARTS; i++) {
            Vec3 a = on(tip, end, slack, i / (float) PARTS), d = on(tip, end, slack, (i + 1) / (float) PARTS).subtract(a).normalize();
            line.addVertex(q, (float) a.x, (float) a.y, (float) a.z).setColor(0xFF000000).setNormal(q, (float) d.x, (float) d.y, (float) d.z);
        }
    }

    private static Vec3 on(Vec3 a, Vec3 b, float slack, float t) { return a.lerp(b, t).subtract(0, 4 * slack * t * (1 - t), 0); }
}
