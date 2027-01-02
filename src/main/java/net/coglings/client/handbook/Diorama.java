package net.coglings.client.handbook;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.coglings.ModRegistry;
import net.coglings.card.PointMode;
import net.coglings.card.Trade;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/** A small scene for a page: some blocks, the marks a card would show on them, and real Coglings. It uses the game's own models, so a resource pack changes the pictures as well. */
public final class Diorama {
    private record Cell(double x, double y, double z, String block) {}
    private record Mark(int x, int y, int z, PointMode mode) {}
    private record Thing(double x, double y, double z, float size, ItemStack what) {}
    private record Actor(double x, double y, double z, float yaw, boolean walks, Consumer<Cogling> dress, @Nullable EntityType<?> other) {}
    private record Pool(int x1, int z1, int x2, int z2) {}

    private final List<Cell> cells = new ArrayList<>();
    private final List<Mark> marks = new ArrayList<>();
    private final List<Thing> things = new ArrayList<>();
    private final List<Actor> actors = new ArrayList<>();
    private final List<Pool> pools = new ArrayList<>();
    private final List<BlockState> states = new ArrayList<>();
    private final List<Entity> cast = new ArrayList<>();
    private double lowX = 99, lowZ = 99, highX = -99, highZ = -99;
    private float scale = 22, lift;
    private Object builtFor;

    /** The ground, from one corner to the other; its top is at height 0. */
    Diorama floor(int x1, int z1, int x2, int z2, String block) {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) put(x, -1, z, block);
        return this;
    }

    Diorama put(double x, double y, double z, String block) {
        cells.add(new Cell(x, y, z, block));
        reach(x, z);
        return this;
    }

    Diorama mark(int x, int y, int z, PointMode mode) {
        marks.add(new Mark(x, y, z, mode));
        return this;
    }

    /** An item that floats where it is put. */
    Diorama item(double x, double y, double z, float size, ItemStack what) {
        things.add(new Thing(x, y, z, size, what));
        return this;
    }

    /** One that stands, or walks on the spot. Yaw 0 looks at the reader, 270 along x to the right. */
    Diorama cogling(double x, double y, double z, float yaw, boolean walks, Consumer<Cogling> dress) {
        actors.add(new Actor(x, y, z, yaw, walks, dress, null));
        return this;
    }

    /** Somebody else, standing still. */
    Diorama mob(double x, double z, float yaw, EntityType<?> who) {
        actors.add(new Actor(x, 0, z, yaw, false, c -> {}, who));
        return this;
    }

    /** Open water, a little below the ground. */
    Diorama water(int x1, int z1, int x2, int z2) {
        pools.add(new Pool(x1, z1, x2, z2));
        reach(x1, z1);
        reach(x2, z2);
        return this;
    }

    private void reach(double x, double z) {
        lowX = Math.min(lowX, x);
        lowZ = Math.min(lowZ, z);
        highX = Math.max(highX, x + 1);
        highZ = Math.max(highZ, z + 1);
    }

    Diorama cogling(double x, double z, float yaw, @Nullable Trade trade) { return cogling(x, 0, z, yaw, false, c -> c.showTrade(trade)); }

    /** Pixels for one block, and how far up the picture is moved. */
    Diorama zoom(float scale, float lift) {
        this.scale = scale;
        this.lift = lift;
        return this;
    }

    /** Nothing that is marked may be cut off. */
    private void fit(int w, int h) {
        double wide = 0, high = -99, low = 99;
        for (Mark m : marks)
            for (int i = 0; i < 8; i++) {
                double x = m.x + (i & 1) - (lowX + highX) / 2, y = m.y + (i >> 1 & 1) + -0.35, z = m.z + (i >> 2) - (lowZ + highZ) / 2;
                double across = x * 0.927 - z * 0.375, deep = x * 0.375 + z * 0.927, up = y * 0.899 - deep * 0.438;
                wide = Math.max(wide, Math.abs(across));
                high = Math.max(high, up);
                low = Math.min(low, up);
            }
        if (wide == 0) return;
        scale = (float) Math.min(scale, (w / 2 - 3) / wide);
        lift = (float) Math.clamp(lift, 3 - h / 2 - low * scale, Math.max(3 - h / 2 - low * scale, h / 2 - 3 - high * scale));
    }

    private void build() {
        Minecraft mc = Minecraft.getInstance();
        if (builtFor == mc.level) return;
        builtFor = mc.level;
        states.clear();
        cast.clear();
        for (Cell c : cells) {
            BlockState s = null;
            try {
                s = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), c.block, false).blockState();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { // a block of another version: the picture does without
                net.coglings.Coglings.LOG.warn("Handbook: {}", e.getMessage());
            }
            states.add(s);
        }
        for (Actor a : actors) {
            if (a.other != null) {
                Entity e = a.other.create(mc.level);
                e.setPos(a.x, a.y, a.z);
                e.setYRot(a.yaw);
                e.yRotO = a.yaw;
                e.setYHeadRot(a.yaw);
                e.setYBodyRot(a.yaw);
                if (e instanceof LivingEntity l) l.yBodyRotO = l.yHeadRotO = a.yaw;
                cast.add(e);
                continue;
            }
            Cogling c = new Cogling(ModRegistry.COGLING.get(), mc.level);
            c.showWound(0.8F);
            c.setPos(a.x, a.y, a.z);
            a.dress.accept(c);
            turn(c, a.yaw);
            c.tickInScreen(false);
            cast.add(c);
        }
    }

    void forget() {
        builtFor = null;
        cast.clear();
    }

    private static void turn(Cogling c, float yaw) {
        c.faceYaw(yaw);
        c.yRotO = c.yBodyRotO = c.yHeadRotO = yaw;
    }

    void tick() {
        for (int i = 0; i < cast.size(); i++) {
            if (!(cast.get(i) instanceof Cogling c)) continue;
            CoglingStatus s = c.status();
            c.tickInScreen(actors.get(i).walks);
            if (!actors.get(i).walks) c.setStatus(s);
        }
    }

    void render(GuiGraphics g, int x, int y, int w, int h, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        build();
        fit(w, h);
        g.flush();
        g.enableScissor(x, y, x + w, y + h);
        PoseStack ms = g.pose();
        ms.pushPose();
        ms.translate(x + w / 2F, y + h / 2F - lift, 150);
        ms.scale(scale, -scale, scale);
        ms.mulPose(Axis.XP.rotationDegrees(26));
        ms.mulPose(Axis.YP.rotationDegrees(-22));
        ms.translate(-(lowX + highX) / 2, -0.35, -(lowZ + highZ) / 2);
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Lighting.setupFor3DItems();
        for (int i = 0; i < cells.size(); i++) {
            Cell c = cells.get(i);
            if (states.get(i) == null) continue;
            ms.pushPose();
            ms.translate(c.x, c.y, c.z);
            block(states.get(i), ms, buf);
            ms.popPose();
        }
        for (Pool p : pools) water(p, ms, buf);
        for (Thing t : things) {
            ms.pushPose();
            ms.translate(t.x, t.y, t.z);
            ms.mulPose(Axis.YP.rotationDegrees(22));
            ms.scale(t.size, t.size, t.size);
            mc.getItemRenderer().renderStatic(t.what, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ms, buf, mc.level, 0);
            ms.popPose();
        }
        buf.endBatch();
        Lighting.setupForEntityInInventory();
        var people = mc.getEntityRenderDispatcher();
        people.setRenderShadow(false);
        for (int i = 0; i < cast.size(); i++) {
            Actor a = actors.get(i);
            people.render(cast.get(i), a.x, a.y, a.z, a.yaw, pt, ms, buf, LightTexture.FULL_BRIGHT);
        }
        buf.endBatch();
        people.setRenderShadow(true);
        for (Mark m : marks) {
            AABB box = new AABB(m.x, m.y, m.z, m.x + 1, m.y + 1, m.z + 1).inflate(0.03);
            float r = (m.mode.color >> 16 & 255) / 255F, gr = (m.mode.color >> 8 & 255) / 255F, b = (m.mode.color & 255) / 255F;
            LevelRenderer.renderLineBox(ms, buf.getBuffer(RenderType.lines()), box, r, gr, b, 1F);
        }
        buf.endBatch();
        ms.popPose();
        Lighting.setupFor3DItems();
        g.disableScissor();
    }

    private static void block(BlockState s, PoseStack ms, MultiBufferSource buf) {
        var blocks = Minecraft.getInstance().getBlockRenderer();
        if (s.getBlock() instanceof com.simibubi.create.content.kinetics.base.KineticBlock && s.getRenderShape() == net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED) { // its model is there, but the game leaves it to the moving parts
            blocks.getModelRenderer().renderModel(ms.last(), buf.getBuffer(RenderType.cutout()), s, blocks.getBlockModel(s), 1, 1, 1, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            if (s.getBlock() instanceof com.simibubi.create.content.kinetics.crank.HandCrankBlock)
                net.createmod.catnip.render.CachedBuffers.partialFacing(com.simibubi.create.AllPartialModels.HAND_CRANK_HANDLE, s, s.getValue(com.simibubi.create.content.kinetics.crank.HandCrankBlock.FACING).getOpposite()).light(LightTexture.FULL_BRIGHT).renderInto(ms, buf.getBuffer(RenderType.solid()));
        } else blocks.renderSingleBlock(s, ms, buf, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    private static void water(Pool p, PoseStack ms, MultiBufferSource buf) {
        TextureAtlasSprite still = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace("block/water_still"));
        VertexConsumer to = buf.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
        for (int x = p.x1; x <= p.x2; x++)
            for (int z = p.z1; z <= p.z2; z++)
                for (int side = 0; side < (z == p.z2 ? 3 : 2); side++) { // the surface, the right edge and the edge towards the reader
                    if (side == 1 && x != p.x2) continue;
                    for (int c = 0; c < 4; c++) {
                        float u = c == 0 || c == 1 ? 0 : 1, v = c == 0 || c == 3 ? 0 : 1, top = -0.12F;
                        float px = side == 1 ? x + 1 : x + u, py = side == 0 ? top : top - v * 0.88F, pz = side == 0 ? z + v : side == 1 ? z + 1 - u : z + 1;
                        to.addVertex(ms.last(), px, py, pz).setColor(0xE03F76E4).setUv(still.getU(u), still.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ms.last(), side == 1 ? 1 : 0, side == 0 ? 1 : 0, side == 2 ? 1 : 0);
                    }
                }
    }
}
