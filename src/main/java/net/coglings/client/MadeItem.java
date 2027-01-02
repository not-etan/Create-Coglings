package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.coglings.Build;
import net.coglings.Look;
import net.coglings.ModRegistry;
import net.coglings.entity.Cogling;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.world.item.component.CustomData;

/** The item of a Cogling that is drawn from parts.json. All others have a model of their own in the files. */
public class MadeItem extends BlockEntityWithoutLevelRenderer {
    /** As large as the item models of the others. Tall ones are drawn smaller, or they would stick out of their slot. */
    private static final float SIZE = 0.8F, ROOM = 21;

    private MadeItem() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }

    static IClientItemExtensions extension() {
        return new IClientItemExtensions() {
            private MadeItem own;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { return own == null ? own = new MadeItem() : own; }
        };
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext where, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
        CoglingRenderer r = CoglingRenderer.get();
        if (r == null) return;
        CustomData d = stack.get(ModRegistry.COGLING_DATA.get());
        int paint = d != null && d.contains("Paint") ? d.getUnsafe().getInt("Paint") : Cogling.COPPER;
        Look look = stack.getOrDefault(ModRegistry.LOOK.get(), Look.ORIGINAL);
        Build build = stack.getOrDefault(ModRegistry.BUILD.get(), Build.FIRST);
        float size = SIZE * Math.min(1, ROOM / r.tall(look, build));
        ms.pushPose();
        ms.translate(0.5F, 0, 0.5F);
        ms.scale(-size, -size, size);
        ms.translate(0, -1.5F, 0);
        r.drawAtRest(look, build, paint, ms, buf, light, overlay);
        ms.popPose();
    }
}
