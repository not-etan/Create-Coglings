package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.Look;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Idle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class CoglingRenderer extends MobRenderer<Cogling, CoglingModel> {
    private static final Map<Look, Outfit> OUTFITS = new EnumMap<>(Look.class);
    static { for (Look l : Look.values()) OUTFITS.put(l, new Outfit(sheet(l, ""), sheet(l, "_paint"), sheet(l, "_eyes"))); }
    public static final float SCALE = 0.85F;
    private final Map<Look, CoglingModel> models = new EnumMap<>(Look.class);

    private record Outfit(ResourceLocation skin, ResourceLocation paint, ResourceLocation eyes) {}
    private static ResourceLocation sheet(Look l, String layer) { return Coglings.id("textures/entity/cogling/" + l.getSerializedName() + layer + ".png"); }

    public CoglingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CoglingModel(Look.ORIGINAL, ctx.bakeLayer(CoglingModel.layer(Look.ORIGINAL))), 0.32F);
        for (Look l : Look.values()) models.put(l, l == Look.ORIGINAL ? model : new CoglingModel(l, ctx.bakeLayer(CoglingModel.layer(l))));
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
                if (c.isInvisible()) return;
                getParentModel().renderToBuffer(ms, buf.getBuffer(RenderType.entityCutoutNoCull(OUTFITS.get(c.look()).paint)), light, LivingEntityRenderer.getOverlayCoords(c, 0), 0xFF000000 | c.paint());
            }
        });
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
                if (c.isInvisible() || c.status() == CoglingStatus.UNWOUND || c.idle.now[Idle.NOD] > 0.8F) return;
                getParentModel().renderToBuffer(ms, buf.getBuffer(RenderType.eyes(OUTFITS.get(c.look()).eyes)), 0xF00000, OverlayTexture.NO_OVERLAY, -1);
            }
        });
        addLayer(new LoadLayer(this, ctx));
        addLayer(new UpgradeLayer(this));
        addLayer(new PackLayer(this));
        addLayer(new CrateLayer(this));
        addLayer(new TrinketLayer(this));
        addLayer(new ToolLayer(this, ctx));
        addLayer(new HatLayer(this, ctx));
        addLayer(new BoxLayer(this));
        addLayer(new RenderLayer<>(this) { // the lookout's spyglass
            private final ItemStack glass = new ItemStack(Items.SPYGLASS);

            @Override
            public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
                if (c.isInvisible() || getParentModel().covered || getParentModel().spyglass(c) < 0.6F) return;
                ms.pushPose();
                getParentModel().toEye(ms);
                ms.translate(0, 0, 0.2F); // the item starts four pixels in front of the middle of a player's head
                ms.mulPose(Axis.YP.rotationDegrees(180));
                ms.scale(0.5F, -0.5F, -0.5F);
                ctx.getItemRenderer().renderStatic(glass, ItemDisplayContext.HEAD, light, OverlayTexture.NO_OVERLAY, ms, buf, c.level(), c.getId());
                ms.popPose();
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(Cogling c) {
        return OUTFITS.get(c.look()).skin;
    }

    /** Every look has its own model; the layers ask for whichever is set here. */
    @Override
    public void render(Cogling c, float yaw, float pt, PoseStack ms, MultiBufferSource buf, int light) {
        model = models.get(c.look());
        ms.pushPose();
        Vec3 off = model.besideCrank(c, pt);
        ms.translate(off.x, off.y, off.z);
        LineView.begin(ms);
        super.render(c, yaw, pt, ms, buf, light);
        LineView.draw(c, pt, ms, buf, off);
        ms.popPose();
    }

    @Override
    protected void setupRotations(Cogling c, PoseStack ms, float bob, float yaw, float pt, float scale) {
        super.setupRotations(c, ms, bob, yaw + model.aside(), pt, scale);
    }

    /** The shadow stays where it really stands, so it goes when the picture moves away from there. */
    @Override
    protected float getShadowRadius(Cogling c) { return super.getShadowRadius(c) * (1 - c.siding.turn(1)); }

    @Override
    protected void scale(Cogling c, PoseStack ms, float pt) {
        ms.scale(SCALE, SCALE, SCALE);
    }

    private static class LoadLayer extends RenderLayer<Cogling, CoglingModel> {
        private final EntityRendererProvider.Context ctx;

        LoadLayer(RenderLayerParent<Cogling, CoglingModel> parent, EntityRendererProvider.Context ctx) {
            super(parent);
            this.ctx = ctx;
        }

        @Override
        public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
            ItemStack item = c.shownItem();
            if (item.isEmpty() || getParentModel().covered || !c.wearsCrate() && c.isFishing(pt)) return; // both hands are on the rod
            ms.pushPose();
            boolean crate = c.hasFrame();
            getParentModel().toLoad(ms, crate);
            ms.mulPose(Axis.XP.rotationDegrees(180));
            if (crate) ms.mulPose(Axis.ZP.rotationDegrees(8)); // not put in quite straight
            float size = crate ? CrateLayer.LOAD : 0.5F;
            ms.scale(size, size, size);
            ctx.getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ms, buf, c.level(), c.getId());
            ms.popPose();
        }
    }
}
