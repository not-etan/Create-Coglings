package net.coglings.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Look;
import net.coglings.client.model.CoglingModel;
import net.coglings.client.model.Patches;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Idle;
import net.coglings.ships.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class CoglingRenderer extends MobRenderer<Cogling, CoglingModel> {
    private static final Map<Look, Outfit> OUTFITS = new EnumMap<>(Look.class);
    static { for (Look l : Look.values()) OUTFITS.put(l, new Outfit(sheet(l, ""), sheet(l, "_paint"), sheet(l, "_eyes"))); }
    public static final float SCALE = 0.85F;
    private static final Matrix4f STRAIGHT = new Matrix4f();
    private final Map<Look, CoglingModel> models = new EnumMap<>(Look.class);
    /** For each look, the few boxes that its paint and its eyes are on. */
    private final Map<Look, Patches> painted = new EnumMap<>(Look.class), lit = new EnumMap<>(Look.class);

    private record Outfit(ResourceLocation skin, ResourceLocation paint, ResourceLocation eyes) {}
    private static ResourceLocation sheet(Look l, String layer) { return Coglings.id("textures/entity/cogling/" + l.getSerializedName() + layer + ".png"); }

    public CoglingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CoglingModel(Look.ORIGINAL, ctx.bakeLayer(CoglingModel.layer(Look.ORIGINAL))), 0.32F);
        for (Look l : Look.values()) models.put(l, l == Look.ORIGINAL ? model : new CoglingModel(l, ctx.bakeLayer(CoglingModel.layer(l))));
        for (Look l : Look.values()) {
            painted.put(l, new Patches(models.get(l).root(), read(ctx.getResourceManager(), OUTFITS.get(l).paint)));
            lit.put(l, new Patches(models.get(l).root(), read(ctx.getResourceManager(), OUTFITS.get(l).eyes)));
        }
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
                Patches paint = painted.get(c.look());
                if (c.isInvisible() || paint.isEmpty()) return;
                paint.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(OUTFITS.get(c.look()).paint)), light, LivingEntityRenderer.getOverlayCoords(c, 0), 0xFF000000 | c.paint());
            }
        });
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
                Patches eyes = lit.get(c.look());
                if (c.isInvisible() || eyes.isEmpty() || c.status() == CoglingStatus.UNWOUND || c.idle.now[Idle.NOD] > 0.8F) return;
                eyes.render(ms, buf.getBuffer(RenderType.eyes(OUTFITS.get(c.look()).eyes)), 0xF00000, OverlayTexture.NO_OVERLAY, -1);
            }
        });
        addLayer(new LoadLayer(this, ctx));
        addLayer(new UpgradeLayer(this));
        addLayer(new HookLayer(this));
        addLayer(new PackLayer(this));
        addLayer(new CrateLayer(this));
        addLayer(new TrinketLayer(this));
        addLayer(new BadgeLayer(this));
        addLayer(new ToolLayer(this, ctx));
        addLayer(new HatLayer(this, ctx));
        addLayer(new CharmLayer(this));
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

    /**
     * The sheets that Coglings are drawn from, in the order in which one Cogling draws them: body, paint over it, eyes over that, then what it wears.
     * The game keeps a buffer of its own for each of these. Without that, every change of sheet sends what little there is straight to the graphics card:
     * three times and more for every single Cogling. With it, Coglings that are drawn one after the other go there together, once per sheet.
     */
    private static List<RenderType> batched = List.of();
    /** Something of a Cogling is in those buffers and not in the picture yet. */
    private static boolean waiting;
    /** The game is drawing the mobs of the world at the moment. Only then do Coglings wait for each other; anywhere else, such as on a screen, each is drawn at once. */
    private static boolean crew;

    static void batch(RegisterRenderBuffersEvent e) {
        List<RenderType> sheets = new ArrayList<>();
        for (Look l : Look.values()) sheets.add(RenderType.entityCutoutNoCull(OUTFITS.get(l).skin));
        for (Look l : Look.values()) sheets.add(RenderType.entityCutoutNoCull(OUTFITS.get(l).paint));
        for (Look l : Look.values()) sheets.add(RenderType.eyes(OUTFITS.get(l).eyes));
        for (ResourceLocation worn : List.of(PackLayer.SHEET, CrateLayer.SHEET, HatLayer.SHEET, TradeHat.SHEET)) sheets.add(RenderType.entityCutoutNoCull(worn));
        sheets.forEach(e::registerRenderBuffer);
        batched = List.copyOf(sheets);
    }

    /**
     * Puts the Coglings that are waiting into the picture. What has a buffer of its own is only drawn when somebody says so, and the game says so for its own
     * sheets alone, at the very end, when water and glass are already there to hide them. So this is called before anything that is not a Cogling is drawn:
     * then the picture comes together in the order it always did, and a name or a slime in front of a Cogling looks as it used to.
     */
    static void drawBatched() {
        if (!waiting) return;
        waiting = false;
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        for (RenderType sheet : batched) buf.endBatch(sheet);
    }

    /** The mobs come right after the blocks with holes in them. At every later step of the picture nothing is left waiting. */
    static void step(RenderLevelStageEvent e) {
        crew = e.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS;
        waiting |= !batched.isEmpty(); // whoever else drew from one of these sheets
        drawBatched();
    }

    static void beforeAnother(RenderLivingEvent.Pre<?, ?> e) {
        if (!(e.getEntity() instanceof Cogling)) drawBatched();
    }

    static void nameOfAnother(RenderNameTagEvent e) {
        if (!(e.getEntity() instanceof Cogling)) drawBatched();
    }

    /** Where a sheet has anything on it, whichever resource pack it comes from. One that can't be read counts as full, so that everything is drawn as it used to be. */
    private static Patches.Sheet read(ResourceManager files, ResourceLocation sheet) {
        try (InputStream in = files.open(sheet); NativeImage image = NativeImage.read(in)) {
            int w = image.getWidth(), h = image.getHeight();
            boolean[] filled = new boolean[w * h];
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) filled[y * w + x] = image.getPixelRGBA(x, y) != 0; // any colour at all: the eyes are added to what is behind them, so even see-through colour would glow
            return Patches.sheet(filled, w, h);
        } catch (IOException | RuntimeException e) {
            return Patches.EVERYWHERE;
        }
    }

    /** How far the one being drawn is turned from upright, by Sable and by us; null off ships. */
    @Nullable private Quaternionf turn;
    /** Our part of that. */
    @Nullable private Quaternionf added;

    /**
     * Puts it at the angle of the deck it is on and returns where its feet are drawn. Sable has turned it already when it sits, and so has a mod like
     * Aeronautics Player Tilt: then only what is missing is added, so that it never leans twice.
     */
    private Vec3 stand(Cogling c, float pt, PoseStack ms) {
        Vec3 feet = c.getPosition(pt);
        turn = added = null;
        Quaternionf lean = c.isAddedToLevel() ? c.lean.upright(c, pt) : null;
        if (lean != null) {
            Quaternionf done = Ships.turnedBySable(c, pt);
            Matrix4f here = ms.last().pose();
            if (done != null && here.mul(new Matrix4f().rotation(done.invert(new Quaternionf())), new Matrix4f()).setTranslation(0, 0, 0).equals(STRAIGHT, 1e-3F)) { // it may have been moved as well
                Vector3f at = here.getTranslation(new Vector3f());
                feet = entityRenderDispatcher.camera.getPosition().add(at.x, at.y, at.z);
            }
            if (c.isPassenger()) turn = done;
            else {
                if (done == null) {
                    Vec3 down = c.lean.settle(pt);
                    ms.translate(down.x, down.y, down.z);
                    feet = feet.add(down);
                    added = lean;
                } else added = done.invert(new Quaternionf()).mul(lean);
                ms.mulPose(added);
                turn = lean;
            }
        }
        model.stand(feet, turn);
        return feet;
    }

    private void straighten(PoseStack ms) {
        ms.pushPose();
        if (turn != null) ms.mulPose(turn.invert(new Quaternionf()));
    }

    /** Every look has its own model; the layers ask for whichever is set here. */
    @Override
    public void render(Cogling c, float yaw, float pt, PoseStack ms, MultiBufferSource buf, int light) {
        if (c.isTuckedIn()) return; // inside its cubby: the block shows its eyes
        model = models.get(c.look());
        ms.pushPose();
        Vec3 feet = stand(c, pt, ms), off = model.besideCrank(c, pt);
        model.onRungs(c, pt);
        ms.translate(off.x, off.y, off.z);
        straighten(ms);
        LineView.begin(ms);
        ms.popPose();
        waiting = true;
        super.render(c, yaw, pt, ms, buf, light);
        straighten(ms);
        SignView.draw(c, pt, ms, buf, off, entityRenderDispatcher.cameraOrientation(), entityRenderDispatcher.distanceToSqr(c), shouldShowName(c));
        LineView.draw(c, pt, ms, buf, feet.add(turn == null ? off : new Vec3(turn.transform(off.toVector3f()))));
        ms.popPose();
        ms.popPose();
        if (!crew || !CoglingsConfig.BATCHES.get()) drawBatched();
    }

    /** A name lies over everything that is in the picture so far. A Cogling still waiting, this one included, would come after it and over its panel. */
    @Override
    protected void renderNameTag(Cogling c, Component name, PoseStack ms, MultiBufferSource buf, int light, float pt) {
        drawBatched();
        Vec3 at = added == null ? null : c.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, c.getViewYRot(pt));
        if (at == null) {
            super.renderNameTag(c, name, ms, buf, light, pt);
            return;
        }
        ms.pushPose(); // over its head, wherever that is, but level. Sable undoes its own part
        ms.translate(at.x, at.y, at.z);
        ms.mulPose(added.invert(new Quaternionf()));
        ms.translate(-at.x, -at.y, -at.z);
        super.renderNameTag(c, name, ms, buf, light, pt);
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
