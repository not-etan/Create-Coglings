package net.coglings.machine;

import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import plus.dragons.createenchantmentindustry.common.fluids.experience.ExperienceHatchBehaviour;

/** The Experience Hatch of Create: Enchantment Industry only deals in liquid experience: its own, or that of another mod when a bucket of it is in the filter. */
final class Experience {
    private static boolean broken = ModList.get() == null || !ModList.get().isLoaded("create_enchantment_industry");

    private Experience() {}

    /** What such a hatch lets through, or null if this is another hatch's filter. */
    @Nullable
    static Predicate<FluidStack> of(FilteringBehaviour filter) {
        if (!broken) try {
            return Known.of(filter);
        } catch (LinkageError e) {
            broken = true;
            Coglings.LOG.warn("This version of Create: Enchantment Industry is not known, its hatch passes any fluid for Coglings", e);
        }
        return null;
    }

    /** Everything that names the mod's classes. */
    private static final class Known {
        @Nullable
        static Predicate<FluidStack> of(FilteringBehaviour filter) {
            if (!(filter instanceof ExperienceHatchBehaviour hatch)) return null;
            FluidStack deals = hatch.getFluidToDrain();
            return f -> !deals.isEmpty() && FluidStack.isSameFluid(f, deals);
        }
    }
}
