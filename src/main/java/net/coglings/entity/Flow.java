package net.coglings.entity;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import java.util.function.Predicate;
import net.coglings.machine.Hatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import javax.annotation.Nullable;

/** One way in and out of a block for what is poured rather than carried by hand. Every mod's tanks answer to the same standard capability. */
public interface Flow {
    /** What a Cogling could take there now, all in all. */
    int available(Packs p);
    /** From the block into the pack. */
    int take(Packs p, int most);
    /** How much of what is in the pack would go in there now. */
    int room(Packs p);
    int give(Packs p, int most);
    /** The storage itself. Two marks on one big tank are the same place, and pouring from one to the other would never end. */
    Object storage();

    /** The clicked side first, then no side in particular, then all others. */
    @Nullable
    static IFluidHandler fluids(Level level, BlockPos pos, Direction side) {
        if (Hatch.at(level, pos) instanceof Hatch hatch) return hatch.fluids(level, false);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FluidTankBlockEntity t && t.getControllerBE() instanceof FluidTankBlockEntity all && all.boiler.isActive()) return null; // it would swallow a whole load and gain nothing from it
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        if (h == null) h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        for (Direction d : Direction.values()) if (h == null && d != side) h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, d);
        if (h == null && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) // a tank minecart on a marked rail
            for (Entity e : level.getEntities((Entity) null, new AABB(pos), e -> e.isAlive() && !(e instanceof LivingEntity) && e.getDeltaMovement().lengthSqr() < 1e-3)) if (h == null) h = e.getCapability(Capabilities.FluidHandler.ENTITY, null);
        return h;
    }

    /** To take from: the side that was clicked may only let things in. */
    @Nullable
    static IFluidHandler source(Level level, BlockPos pos, Direction side) {
        if (Hatch.at(level, pos) instanceof Hatch hatch) return hatch.fluids(level, true);
        IFluidHandler h = fluids(level, pos, side);
        if (h == null || !keeps(h)) return h;
        for (Direction d : Direction.values()) if (level.getCapability(Capabilities.FluidHandler.BLOCK, pos, d) instanceof IFluidHandler other && gives(other)) return other;
        return h;
    }

    private static boolean keeps(IFluidHandler h) {
        for (int i = 0; i < h.getTanks(); i++) if (!h.getFluidInTank(i).isEmpty()) return !gives(h);
        return false;
    }

    private static boolean gives(IFluidHandler h) {
        for (int i = 0; i < h.getTanks(); i++) if (!h.getFluidInTank(i).isEmpty() && !h.drain(h.getFluidInTank(i).copyWithAmount(FluidType.BUCKET_VOLUME), FluidAction.SIMULATE).isEmpty()) return true;
        return false;
    }

    /** Whether a card can mark this block for its fluid. */
    static boolean isAt(Level level, BlockPos pos, Direction side) { return fluids(level, pos, side) != null; }

    /** The filter is only asked about what is taken; whatever is in the tank already has to go somewhere. */
    record Fluid(IFluidHandler h, Predicate<FluidStack> wanted) implements Flow {
        @Override public Object storage() { return h instanceof Hatch.Fluids f ? f.inner() : h; }

        /** One of its fluids that the card asks for, that fits with what is in the tank already, and that it gives away. */
        public FluidStack offer(Packs p, int most) {
            int n = Math.min(most, p.tank().getSpace());
            if (n <= 0) return FluidStack.EMPTY;
            if (!p.tank().isEmpty()) return wanted.test(p.tank().getFluid()) ? h.drain(p.tank().getFluid().copyWithAmount(n), FluidAction.SIMULATE) : FluidStack.EMPTY;
            for (int i = h.getTanks() - 1; i >= 0; i--) { // machines have what they made in their last tanks
                FluidStack in = h.getFluidInTank(i);
                if (in.isEmpty() || !wanted.test(in)) continue;
                FluidStack got = h.drain(in.copyWithAmount(n), FluidAction.SIMULATE);
                if (!got.isEmpty()) return got;
            }
            return FluidStack.EMPTY;
        }

        @Override public int available(Packs p) { return offer(p, Integer.MAX_VALUE).getAmount(); }

        @Override
        public int take(Packs p, int most) {
            FluidStack got = offer(p, most);
            if (got.isEmpty()) got = offer(p, FluidType.BUCKET_VOLUME); // a cauldron gives all or nothing
            if (got.isEmpty()) return 0;
            got = h.drain(got, FluidAction.EXECUTE);
            return got.isEmpty() ? 0 : p.tank().fill(got, FluidAction.EXECUTE);
        }

        public int room(FluidStack f) { return f.isEmpty() ? 0 : h.fill(f.copy(), FluidAction.SIMULATE); }
        @Override public int room(Packs p) { return room(p.tank().getFluid()); }

        @Override
        public int give(Packs p, int most) {
            FluidStack has = p.tank().getFluid();
            if (has.isEmpty()) return 0;
            int n = h.fill(has.copyWithAmount(Math.min(most, has.getAmount())), FluidAction.EXECUTE);
            if (n == 0) n = h.fill(has.copyWithAmount(Math.min(FluidType.BUCKET_VOLUME, has.getAmount())), FluidAction.EXECUTE);
            if (n > 0) p.tank().drain(n, FluidAction.EXECUTE);
            return n;
        }
    }
}
