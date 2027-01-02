package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Hat;
import net.coglings.Look;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The hats. Each is built once, standing on its brim, and put on wherever a look has the top of its head. */
public class HatLayer extends RenderLayer<Cogling, CoglingModel> {
    /** Drawn a little flatter than they are built. */
    static final float HIGH = 0.88F;
    /** The size of small and of large blocks on a head. */
    private static final float SMALL = 0.75F, LARGE = 0.5F;
    static final ResourceLocation SHEET = Coglings.id("textures/entity/cogling/hats.png");
    static final Map<Hat, ModelPart> HATS = new EnumMap<>(Hat.class);
    /** A red cap with a bobble, for a few days in December. */
    static final ModelPart WINTER = hat(box(52, 46, -4, -2, -4, 8, 2, 8), box(84, 46, -3, -5, -3, 6, 3, 6), box(108, 46, -1.5F, -6.6F, -0.5F, 3, 2, 3), box(108, 52, -1, -7.4F, 1.8F, 2, 2, 2));
    /** A bucket upside down, its handle hanging down behind. */
    static final ModelPart BUCKET = hat(box(64, 37, -4, -1, -4, 8, 1, 8), box(0, 23, -3.5F, -5, -3.5F, 7, 4, 7), box(28, 56, -4.5F, -0.8F, 0.5F, 9, 1, 5));
    /** A paper cone for its build day: three rings and a bobble. */
    static final ModelPart PARTY = hat(box(56, 56, -3, -2, -3, 6, 2, 6), box(80, 56, -2, -4, -2, 4, 2, 4), box(96, 56, -1, -6, -1, 2, 2, 2), box(104, 56, -0.5F, -7, -0.5F, 1, 1, 1));
    private static final ItemStack PUMPKIN = new ItemStack(Items.CARVED_PUMPKIN);

    static {
        HATS.put(Hat.STRAW, hat(box(0, 0, -5.5F, -1, -5.5F, 11, 1, 11), box(44, 0, -3, -4, -3, 6, 3, 6)));
        HATS.put(Hat.TOP, hat(box(68, 0, -4.5F, -1, -4.5F, 9, 1, 9), box(104, 0, -3, -7, -3, 6, 6, 6)));
        HATS.put(Hat.HARD, hat(box(32, 12, -4.5F, -1, -4.5F, 9, 1, 9), box(0, 12, -4, -4, -4, 8, 3, 8), box(96, 12, -1, -4.6F, -4.2F, 2, 1, 8), box(98, 34, -3.5F, -0.95F, -6, 7, 1, 2)));
        HATS.put(Hat.CAPTAIN, hat(box(0, 46, -4, -1.9F, -4, 8, 2, 8), box(28, 23, -4.5F, -3.8F, -4.5F, 9, 2, 9), box(32, 46, -3.5F, -0.9F, -5.8F, 7, 1, 2)));
        HATS.put(Hat.HELMET, hat(box(64, 23, -5, -1, -5, 10, 1, 10), box(68, 12, -3.5F, -4, -3.5F, 7, 3, 7), box(104, 23, -0.5F, -4.7F, -3, 1, 1, 6)));
        HATS.put(Hat.ENGINEER, hat(box(0, 34, -4, -2, -3.5F, 8, 2, 7), box(30, 34, -4.5F, -3.8F, -4, 9, 2, 8), box(80, 34, -3.5F, -0.9F, -5.4F, 7, 1, 2)));
    }

    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    HatLayer(RenderLayerParent<Cogling, CoglingModel> parent, EntityRendererProvider.Context ctx) {
        super(parent);
        blocks = ctx.getBlockRenderDispatcher();
        items = ctx.getItemRenderer();
    }

    private static ModelPart hat(ModelPart.Cube... cubes) { return new ModelPart(List.of(cubes), Map.of()); }

    private static ModelPart.Cube box(int u, int v, float x, float y, float z, float w, float h, float d) {
        return new ModelPart.Cube(u, v, x, y, z, w, h, d, 0, 0, 0, false, 128, 64, EnumSet.allOf(Direction.class));
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel model = getParentModel();
        ItemStack worn = worn(model);
        ModelPart hat = part(model);
        TradeHat own = own(model);
        boolean bare = hat == null && own == null;
        if (bare && worn.isEmpty() || c.isInvisible() || model.covered) return;
        Look look = c.look();
        ms.pushPose();
        if (look == Look.SCUTTLER) getParentModel().toBody(ms); // its face is far too low for a hat
        else getParentModel().toHead(ms);
        ms.translate(0, (bare ? model.stand(slight(worn)) : top(model) - lift(model, model.hatFold)) / 16F, back(model) / 16F);
        if (model.hatTip > 0) { // lifted to someone
            ms.translate(0, -1.8F * model.hatTip / 16F, -0.6F * model.hatTip / 16F);
            ms.mulPose(com.mojang.math.Axis.XP.rotationDegrees(14 * model.hatTip));
        }
        float size = size(model);
        if (bare) {
            ms.scale(1, model.hatFold, 1);
            wear(worn, ms, buf, light, c, size);
        }
        else if (hat == null) {
            ms.scale(size, size * TradeHat.HIGH * getParentModel().hatFold, size);
            own.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(TradeHat.SHEET)), light, LivingEntityRenderer.getOverlayCoords(c, 0), c);
        }
        else {
            ms.scale(size, size * HIGH * getParentModel().hatFold, size);
            hat.render(ms, buf.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, LivingEntityRenderer.getOverlayCoords(c, 0));
        }
        ms.popPose();
    }

    /** Anything else it has on its head: a block stands there as it would stand on the ground, only smaller, and everything else lies flat like a beret. */
    private void wear(ItemStack worn, PoseStack ms, MultiBufferSource buf, int light, Cogling c, float size) {
        ms.mulPose(Axis.XP.rotationDegrees(180)); // a model hangs head down
        if (worn.getItem() instanceof BlockItem item) {
            BlockState state = item.getBlock().defaultBlockState();
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH); // a face looks the way its own does
            float k = size * (slight(worn) ? SMALL : LARGE);
            ms.scale(k, k, k);
            ms.translate(-0.5F, 0, -0.5F);
            blocks.renderSingleBlock(state, ms, buf, light, OverlayTexture.NO_OVERLAY);
        } else {
            ms.translate(0, 0.5F / 16, 0);
            ms.scale(0.6F * size, 0.6F * size, 0.6F * size);
            ms.mulPose(Axis.XP.rotationDegrees(90));
            items.renderStatic(worn, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ms, buf, c.level(), c.getId());
        }
    }

    /** A thing on its head that is not one of the hats, or nothing. */
    private static ItemStack worn(CoglingModel m) { return m.festive == Season.PUMPKIN ? PUMPKIN : m.onHead.is(Items.BUCKET) ? ItemStack.EMPTY : m.onHead; }

    private static ModelPart part(CoglingModel m) { return m.festive == Season.PARTY ? PARTY : m.festive == Season.WINTER ? WINTER : m.onHead.is(Items.BUCKET) ? BUCKET : HATS.get(m.hat); }

    /** The one of its trade. */
    @Nullable private static TradeHat own(CoglingModel m) { return m.hat == Hat.AUTO && m.trade != null && part(m) == null && worn(m).isEmpty() ? TradeHat.of(m.trade) : null; }
    private static boolean hatted(CoglingModel m) { return part(m) != null || own(m) != null; }

    private static VoxelShape shape(ItemStack worn) { return worn.getItem() instanceof BlockItem b ? b.getBlock().defaultBlockState().getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) : Shapes.empty(); }

    /** Flowers, a lantern, anything that lies flat: it stands on the look's own cap. A large one takes its place. */
    private static boolean slight(ItemStack worn) {
        VoxelShape s = shape(worn);
        return s.isEmpty() || s.max(Direction.Axis.X) - s.min(Direction.Axis.X) < 0.6 || worn.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    /** Whether the look's own cap shows. */
    public static boolean keepsCap(CoglingModel m) { return !hatted(m) && (worn(m).isEmpty() || slight(worn(m)) && m.look() != Look.SCUTTLER); }

    public static boolean bare(CoglingModel m) { return !hatted(m) && worn(m).isEmpty(); }

    /** How tall whatever it wears is, before it is folded. */
    public static float tall(CoglingModel m) {
        if (m.festive == Season.WINTER) return 7.4F * size(m) * HIGH;
        if (m.festive == Season.PARTY) return 7 * size(m) * HIGH;
        if (m.onHead.is(Items.BUCKET)) return 5 * size(m) * HIGH;
        ItemStack worn = worn(m);
        if (own(m) instanceof TradeHat h) return h.tall() * size(m) * TradeHat.HIGH;
        if (worn.isEmpty()) return tall(m, m.hat);
        VoxelShape s = shape(worn);
        return s.isEmpty() ? 1 : 16 * (float) s.max(Direction.Axis.Y) * size(m) * (slight(worn) ? SMALL : LARGE);
    }

    /** What folding it all the way would save. */
    public static float gives(CoglingModel m) { return tall(m) - (!hatted(m) ? 0 : lift(m, 0)); }

    /** Its highest point, from the origin of the part it is on. */
    public static float peak(CoglingModel m) { return (!hatted(m) ? m.stand(slight(worn(m))) : top(m) - lift(m, m.hatFold)) - tall(m) * m.hatFold; }

    private static float tall(CoglingModel m, Hat hat) {
        float tall = switch (hat) { case STRAW -> 4; case TOP -> 7; case HARD -> 4.6F; case HELMET -> 4.7F; case CAPTAIN, ENGINEER -> 3.8F; default -> 0; };
        return tall * size(m) * HIGH;
    }

    /** How much higher a folded one stands: its brim gets too thin to cover the top of the head, which would show through it. */
    public static float lift(CoglingModel m, float fold) { return (1 - fold) * size(m) * HIGH; }

    public static float top(CoglingModel m) { return m.made == null ? top(m.look()) : -m.made.hat[0]; }
    static float size(CoglingModel m) { return m.made == null ? size(m.look()) : m.made.hat[1]; }
    static float back(CoglingModel m) { return m.made == null ? back(m.look()) : m.made.hat[2]; }

    /** Where it stands, from the origin of the part it is on. */
    public static float top(Look l) {
        return switch (l) { case FOREMAN -> -4.4F; case UNICOG -> -4.8F; case MANTEL -> -7.3F; case SCUTTLER -> -4.45F; case KETTLE -> -5.4F; case TRUNDLER -> -4.1F; case DIVER -> -5.7F; case PADDLER -> -4.9F; case COILER -> -6.9F; case CRAWLER -> -3.5F; default -> -5.1F; }; // the brim goes round the head, not on top of it
    }

    /** Broad heads need larger ones. A little more than the head itself, or the two would flicker. */
    static float size(Look l) { return switch (l) { case MANTEL -> 1.17F; case UNICOG -> 1.12F; case SCUTTLER, PADDLER -> 0.8F; case COILER, CRAWLER -> 0.85F; case DIVER -> 1.12F; default -> 1.05F; }; }

    /** How far behind the origin its middle is. */
    static float back(Look l) { return switch (l) { case SCUTTLER -> 1.65F; case MANTEL -> -0.5F; case TRUNDLER -> -1.5F; case PADDLER -> -3.2F; case COILER -> -1.2F; case CRAWLER -> -1.6F; default -> 0; }; }
}
