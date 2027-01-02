package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.coglings.Upgrade;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** What a Cogling works with: a guard's weapon, a herder's shears, an angler's rod. In its right hand, or at its hip while that hand is busy. */
class ToolLayer extends RenderLayer<Cogling, CoglingModel> {
    private final ItemInHandRenderer items;

    ToolLayer(RenderLayerParent<Cogling, CoglingModel> parent, EntityRendererProvider.Context ctx) {
        super(parent);
        items = ctx.getItemInHandRenderer();
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        ItemStack tool = CoglingModel.held(c);
        if (tool.isEmpty() || c.isInvisible() || getParentModel().covered) return;
        CoglingModel m = getParentModel();
        ms.pushPose();
        boolean rod = tool.is(net.neoforged.neoforge.common.Tags.Items.TOOLS_FISHING_ROD);
        if (rod) LineView.castable(tool);
        if (m.holdsTool(c)) {
            m.toHand(ms);
            ms.mulPose(Axis.XP.rotationDegrees(-90)); // as other mobs hold theirs, but for shorter arms
            ms.mulPose(Axis.YP.rotationDegrees(180));
            ms.translate(0, 0.06F, 0);
            ms.scale(0.7F, 0.7F, 0.7F);
            if (rod) LineView.rod(ms, c, tool);
            items.renderItem(c, tool, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, ms, buf, light);
        } else if (!c.tool().isEmpty()) {
            m.toHip(ms);
            ms.translate(c.has(Upgrade.GEARS) ? -0.1F : -0.03F, 0, 0);
            ms.mulPose(Axis.XP.rotationDegrees(tool.is(ItemTags.SWORDS) ? 235 : 20)); // a blade points down and back, an axe hangs by its head
            ms.mulPose(Axis.YP.rotationDegrees(90));
            ms.mulPose(Axis.ZP.rotationDegrees(90));
            ms.scale(0.5F, 0.5F, 0.5F);
            items.renderItem(c, tool, ItemDisplayContext.FIXED, false, ms, buf, light);
        }
        ms.popPose();
    }
}
