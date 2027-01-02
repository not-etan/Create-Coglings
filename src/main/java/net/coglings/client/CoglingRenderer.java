package net.coglings.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Build;
import net.coglings.Look;
import net.coglings.Parts.Slot;
import net.coglings.client.model.CoglingModel;
import net.coglings.client.model.Made;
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
    /** How tall one is, in pixels, that still fits under its name with a hat on. */
    private static final float LOWEST_NAME = 23;
    private static final Matrix4f STRAIGHT = new Matrix4f();
    private final Map<Look, CoglingModel> models = new EnumMap<>(Look.class);
    /** For each look, the few boxes that its paint and its eyes are on. */
    private final Map<Look, Patches> painted = new EnumMap<>(Look.class), lit = new EnumMap<>(Look.class);

    /** One put together from parts, with the paint of each slot on its own, since each may have another dye. */
    private static final class Mix {
        final long key;
        final CoglingModel model;
        final Patches[] painted;
        final Patches lit;
        long seen;

        Mix(long key, CoglingModel model, Patches[] painted, Patches lit) {
            this.key = key;
            this.model = model;
            this.painted = painted;
            this.lit = lit;
        }
    }
    private final Patches.Sheet paint, eyes;
    /** One that nobody has seen for a minute goes when another is made. However many there are in view, they stay. */
    private static final int KEPT = 3000;
    private static final long FORGOTTEN = 60_000;
    private final Map<Long, Mix> mixes = new LinkedHashMap<>(64, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, Mix> e) { return size() > KEPT || net.minecraft.Util.getMillis() - e.getValue().seen > FORGOTTEN; }
    };
    /** The one asked for last: body, paint and eyes of a Cogling follow each other. */
    @Nullable private Mix recent;

    private Mix mix(Build b) {
        long key = b.undyed(); // dyes are put on while drawing
        if (recent != null && recent.key == key) return recent;
        recent = mixes.get(key);
        if (recent == null) {
            Made made = new Made(new Build(key));
            CoglingModel m = new CoglingModel(made);
            Patches[] own = new Patches[Slot.ALL.size()];
            for (Slot s : Slot.ALL) own[s.ordinal()] = new Patches(m.root(), paint, c -> made.flat(c, s));
            recent = new Mix(key, m, own, new Patches(m.root(), eyes, c -> made.flat(c, null)));
            recent.seen = net.minecraft.Util.getMillis();
            mixes.put(key, recent);
        }
        recent.seen = net.minecraft.Util.getMillis();
        return recent;
    }

    /** The one in use. The game makes a new one whenever resources are loaded again. */
    @Nullable private static CoglingRenderer latest;
    @Nullable static CoglingRenderer get() { return latest; }

    private CoglingModel model(Look look, Build build) { return look == Look.MIXED ? mix(build).model : models.get(look); }

    /** How tall one is that stands still, in pixels of its model. */
    float tall(Look look, Build build) { return 24 - span(look, build, null)[0]; }

    private final Map<CoglingModel, Map<Slot, float[]>> spans = new java.util.WeakHashMap<>();

    /** Where a slot of a model begins and ends when it stands still: from the top down, then half its width. Without a slot all of it, apart from the key. */
    float[] span(Look look, Build build, @Nullable Slot slot) {
        CoglingModel m = model(look, build);
        return spans.computeIfAbsent(m, k -> new java.util.HashMap<>()).computeIfAbsent(slot, k -> {
            float[] b = {24, 0, 0};
            m.root().getAllParts().forEach(net.minecraft.client.model.geom.ModelPart::resetPose);
            m.root().visit(new PoseStack(), (pose, path, i, cube) -> {
                if (path.contains("key") || slot != null && slot != (path.contains("/head") ? Slot.HEAD : path.contains("_arm") ? Slot.ARMS : path.startsWith("/body") ? Slot.TORSO : Slot.LEGS)) return;
                for (int c = 0; c < 8; c++) {
                    Vector3f v = pose.pose().transformPosition((c & 1) == 0 ? cube.minX / 16 : cube.maxX / 16, (c & 2) == 0 ? cube.minY / 16 : cube.maxY / 16, (c & 4) == 0 ? cube.minZ / 16 : cube.maxZ / 16, new Vector3f());
                    b[0] = Math.min(b[0], 16 * v.y);
                    b[1] = Math.max(b[1], 16 * v.y);
                    b[2] = Math.max(b[2], 16 * (0.8F * Math.max(Math.abs(v.x), Math.abs(v.z)) + 0.35F * Math.min(Math.abs(v.x), Math.abs(v.z)))); // as it turns
                }
            });
            return b;
        });
    }

    /** Without an entity, for its item. */
    void drawAtRest(Look look, Build build, int paint, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
        CoglingModel m = model(look, build);
        m.rest();
        Outfit o = OUTFITS.get(look);
        m.root().render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(o.skin)), light, overlay, -1);
        drawPaint(look, build, paint, ms, buf, light, overlay);
        (look == Look.MIXED ? mix(build).lit : lit.get(look)).render(ms, buf.getBuffer(RenderType.eyes(o.eyes)), 0xF00000, OverlayTexture.NO_OVERLAY, -1);
        waiting = true;
        if (!crew || !CoglingsConfig.BATCHES.get()) drawBatched();
    }

    private void drawPaint(Look look, Build build, int paint, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
        Patches all = look == Look.MIXED ? null : painted.get(look);
        if (all != null && all.isEmpty()) return;
        VertexConsumer out = buf.getBuffer(RenderType.entityCutoutNoCull(OUTFITS.get(look).paint));
        if (all != null) all.render(ms, out, light, overlay, 0xFF000000 | paint);
        else for (Slot s : Slot.ALL) mix(build).painted[s.ordinal()].render(ms, out, light, overlay, 0xFF000000 | (build.dye(s) == Build.Dye.CREW ? paint : build.dye(s).rgb));
    }

    private record Outfit(ResourceLocation skin, ResourceLocation paint, ResourceLocation eyes) {}
    private static ResourceLocation sheet(Look l, String layer) { return Coglings.id("textures/entity/cogling/" + (l.isMade() ? "parts" : l.getSerializedName()) + layer + ".png"); }

    public CoglingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CoglingModel(Look.ORIGINAL, ctx.bakeLayer(CoglingModel.layer(Look.ORIGINAL))), 0.32F);
        latest = this;
        CoglingModel.of = c -> model(c.look(), c.build());
        paint = read(ctx.getResourceManager(), OUTFITS.get(Look.MIXED).paint);
        eyes = read(ctx.getResourceManager(), OUTFITS.get(Look.MIXED).eyes);
        for (Look l : Look.values()) {
            if (l == Look.MIXED) continue;
            Made made = l.isMade() ? new Made(l) : null;
            CoglingModel m = l == Look.ORIGINAL ? model : made != null ? new CoglingModel(made) : new CoglingModel(l, ctx.bakeLayer(CoglingModel.layer(l)));
            models.put(l, m);
            painted.put(l, made != null ? new Patches(m.root(), paint, b -> made.flat(b, null)) : new Patches(m.root(), read(ctx.getResourceManager(), OUTFITS.get(l).paint)));
            lit.put(l, made != null ? new Patches(m.root(), eyes, b -> made.flat(b, null)) : new Patches(m.root(), read(ctx.getResourceManager(), OUTFITS.get(l).eyes)));
        }
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
                if (!c.isInvisible()) drawPaint(c.look(), c.build(), c.paint(), ms, buf, light, LivingEntityRenderer.getOverlayCoords(c, 0));
            }
        });
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
                Patches eyes = c.look() == Look.MIXED ? mix(c.build()).lit : lit.get(c.look());
                if (c.isInvisible() || eyes.isEmpty() || c.status() == CoglingStatus.UNWOUND || c.idle.now[Idle.NOD] > 0.8F) return;
                eyes.render(ms, buf.getBuffer(RenderType.eyes(OUTFITS.get(c.look()).eyes)), 0xF00000, OverlayTexture.NO_OVERLAY, -1);
            }
        });
        addLayer(new LoadLayer(this, ctx));
        addLayer(new UpgradeLayer(this));
        addLayer(new GadgetLayer(this));
        addLayer(new WaistLayer(this));
        addLayer(new HarnessLayer(this));
        addLayer(new SpecialtyLayer(this));
        addLayer(new HookLayer(this));
        addLayer(new PackLayer(this));
        addLayer(new CrateLayer(this));
        addLayer(new TrinketLayer(this));
        addLayer(new BadgeLayer(this));
        addLayer(new ToolLayer(this, ctx));
        addLayer(new NeckLayer(this));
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
        LinkedHashSet<RenderType> sheets = new LinkedHashSet<>(); // those from parts share theirs
        for (Look l : Look.values()) sheets.add(RenderType.entityCutoutNoCull(OUTFITS.get(l).skin));
        for (Look l : Look.values()) sheets.add(RenderType.entityCutoutNoCull(OUTFITS.get(l).paint));
        for (Look l : Look.values()) sheets.add(RenderType.eyes(OUTFITS.get(l).eyes));
        // every sheet that a Cogling draws from belongs here: one that is missing goes through the buffer that shadows share, and then each Cogling that
        // wears it sends its plate and its shadow to the graphics card on their own
        for (ResourceLocation worn : List.of(PackLayer.SHEET, CrateLayer.SHEET, HatLayer.SHEET, TradeHat.SHEET, BadgeLayer.SHEET, BadgeLayer.LEARNER, CharmLayer.SHEET, Wear.SHEET, BoxLayer.BOX, SignView.SHEET))
            sheets.add(RenderType.entityCutoutNoCull(worn));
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
        model = c.look() == Look.MIXED ? mix(c.build()).model : models.get(c.look());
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
        SignView.draw(c, pt, ms, buf, off, entityRenderDispatcher.cameraOrientation(), entityRenderDispatcher.distanceToSqr(c), model, shouldShowName(c) ? higher(c) : -1);
        LineView.draw(c, pt, ms, buf, feet.add(turn == null ? off : new Vec3(turn.transform(off.toVector3f()))));
        if (c.isDragging() && !c.isInvisible()) FarmWear.drag(c, pt, ms, buf);
        ms.popPose();
        ms.popPose();
        if (!crew || !CoglingsConfig.BATCHES.get()) drawBatched();
    }

    /** How much higher than usual its name is, in blocks. */
    private float higher(Cogling c) { return Math.max(0, tall(c.look(), c.build()) - LOWEST_NAME) * SCALE / 16; }

    /** A name lies over everything that is in the picture so far. A Cogling still waiting, this one included, would come after it and over its panel. */
    @Override
    protected void renderNameTag(Cogling c, Component name, PoseStack ms, MultiBufferSource buf, int light, float pt) {
        drawBatched();
        Vec3 at = added == null ? null : c.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, c.getViewYRot(pt));
        float higher = higher(c);
        ms.pushPose();
        if (at != null) { // over its head, wherever that is, but level. Sable undoes its own part
            ms.translate(at.x, at.y, at.z);
            ms.mulPose(added.invert(new Quaternionf()));
            ms.translate(-at.x, -at.y, -at.z);
        }
        ms.translate(0, higher, 0);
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
