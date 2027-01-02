package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.client.model.CoglingModel;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** A small brass sign over a Cogling that needs its owner, for the owner's eyes only: a key when it has run down, an exclamation mark when it is stuck, and an arrow when it can learn a talent. */
final class SignView {
    private SignView() {}

    private static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/signs.png");
    private static final double FAR = 32;
    /** Ticks of trouble before it shows: most of it passes by itself. A full chest is often meant to be full for a while. */
    private static final int SOON = 60, FULL = 400, CALM = 200;
    /** Blocks. The sheet: plates of 11 x 11, 16 apart, room for four. */
    private static final float SIZE = 0.3F;

    /** Free air between the sign and what is under it. */
    private static final float GAP = 0.08F;

    /** @param name how much higher than usual its name is, or less than 0 if it shows none */
    static void draw(Cogling c, float pt, PoseStack ms, MultiBufferSource buf, Vec3 off, Quaternionf camera, double distance, CoglingModel model, float name) {
        CoglingStatus s = c.status();
        boolean learns = c.waitsForTalent() > 0 && !WindingDockBlockEntity.needsOwner(s);
        if (WindingDockBlockEntity.needsOwner(s)) c.stuckLast = s == CoglingStatus.UNWOUND ? -1 : c.tickCount;
        else if (learns) c.stuckLast = -1;
        else if (c.stuckSince < 0 || c.stuckLast < 0 || c.tickCount - c.stuckLast > CALM || s != CoglingStatus.WALKING && s != CoglingStatus.NOTHING) { // on its way, it may only be trying again
            c.stuckSince = -1;
            return;
        }
        if (c.stuckSince < 0) {
            c.stuckSince = c.tickCount;
            c.stuckTop = 0;
        }
        Minecraft mc = Minecraft.getInstance();
        if (c.tickCount - c.stuckSince < (learns ? 0 : s == CoglingStatus.BLOCKED ? FULL : SOON) || !CoglingsConfig.STUCK_MARKS.get() || distance > FAR * FAR || c.isInvisible() || mc.options.hideGui
            || mc.player == null || c.level() != mc.level || !mc.player.getUUID().equals(c.getOwnerUUID())) return;
        float top = (24 - model.top() + CharmLayer.tall(c, pt)) * CoglingRenderer.SCALE / 16;
        c.stuckTop = Math.max(top, Mth.lerp(0.02F, c.stuckTop, top)); // a nod doesn't pull it down
        double over = Math.max(c.getBbHeight() + (name < 0 ? 0.5F : 0.85F + name), c.stuckTop + GAP + SIZE / 2);
        ms.pushPose();
        ms.translate(off.x, off.y + over + 0.03 * Mth.sin((c.tickCount + pt) * 0.1F), off.z);
        ms.mulPose(camera);
        float h = SIZE / 2, u = learns ? 0.5F : s == CoglingStatus.UNWOUND ? 0.25F : 0;
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(SHEET));
        PoseStack.Pose p = ms.last();
        corner(v, p, -h, -h, u, 11 / 16F);
        corner(v, p, h, -h, u + 11 / 64F, 11 / 16F);
        corner(v, p, h, h, u + 11 / 64F, 0);
        corner(v, p, -h, h, u, 0);
        ms.popPose();
    }

    private static void corner(VertexConsumer v, PoseStack.Pose p, float x, float y, float s, float t) {
        v.addVertex(p, x, y, 0).setColor(-1).setUv(s, t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
