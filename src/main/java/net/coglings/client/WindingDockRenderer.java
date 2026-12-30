package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.coglings.dock.WindingDockBlock;
import net.coglings.dock.WindingDockBlockEntity;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/** Draws the shaft and the winding chuck. The parent would skip both whenever Flywheel is active, so it is deliberately not called. */
public class WindingDockRenderer extends KineticBlockEntityRenderer<WindingDockBlockEntity> {
    public WindingDockRenderer(BlockEntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    protected void renderSafe(WindingDockBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
        BlockState s = be.getBlockState();
        Direction front = s.getValue(WindingDockBlock.HORIZONTAL_FACING), back = front.getOpposite();
        renderRotatingBuffer(be, CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, s, back), ms, buf.getBuffer(RenderType.solid()), light);
        float angle = Mth.lerp(pt, be.chuckO, be.chuck) * Mth.DEG_TO_RAD;
        CachedBuffers.partialFacing(CoglingsClient.CHUCK, s, back).rotateCentered(angle, front).light(light).renderInto(ms, buf.getBuffer(RenderType.solid()));
    }
}
