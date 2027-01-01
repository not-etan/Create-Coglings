package net.coglings.mixin.optional;

import com.simibubi.create.content.kinetics.saw.TreeCutter;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a tree is made of, as Create's Mechanical Saw sees it. */
@Mixin(value = TreeCutter.Tree.class, remap = false)
public interface TreeAccess {
    @Accessor("logs") List<BlockPos> coglings$logs();
    @Accessor("leaves") List<BlockPos> coglings$leaves();
}
