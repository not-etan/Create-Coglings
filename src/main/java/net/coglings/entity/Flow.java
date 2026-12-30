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
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import javax.annotation.Nullable;

/** One way in and out of a block for what is poured rather than carried by hand. Every mod's tanks and batteries answer to the same two standard capabilities. */
public sealed interface Flow {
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

    /** Some machines have one side for energy in and another for energy out, so a side that does what is wanted goes before one that doesn't. */
    @Nullable
    static IEnergyStorage energy(Level level, BlockPos pos, Direction side, boolean out) {
        IEnergyStorage any = null;
        for (int i = -2; i < 6; i++) {
            Direction d = i == -2 ? side : i == -1 ? null : Direction.from3DDataValue(i);
            if (i >= 0 && d == side) continue;
            IEnergyStorage h = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, d);
            if (h != null && (out ? h.canExtract() : h.canReceive())) return h;
            if (any == null) any = h;
        }
        return any;
    }

    /** Whether a card can mark this block for its fluid or its energy. */
    static boolean isAt(Level level, BlockPos pos, Direction side) { return fluids(level, pos, side) != null || energy(level, pos, side, true) != null; }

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

    record Energy(IEnergyStorage h) implements Flow {
        @Override public Object storage() { return h; }

        @Override public int available(Packs p) { return h.canExtract() ? h.extractEnergy(p.chargeLimit() - p.charge(), true) : 0; }

        @Override
        public int take(Packs p, int most) {
            int n = h.canExtract() ? h.extractEnergy(Math.min(most, p.chargeLimit() - p.charge()), false) : 0;
            p.setCharge(p.charge() + n);
            return n;
        }

        @Override public int room(Packs p) { return h.canReceive() ? h.receiveEnergy(p.charge(), true) : 0; }

        @Override
        public int give(Packs p, int most) {
            int n = h.canReceive() ? h.receiveEnergy(Math.min(most, p.charge()), false) : 0;
            p.setCharge(p.charge() - n);
            return n;
        }
    }
}
