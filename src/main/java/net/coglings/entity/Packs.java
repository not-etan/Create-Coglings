package net.coglings.entity;

import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** What a Cogling carries besides items: the fluid in its Tank Pack and the charge in its Battery Pack. Server side; clients are told how full they are. */
public final class Packs {
    private final Cogling c;
    private final FluidTank tank = new FluidTank(0) {
        @Override protected void onContentsChanged() { c.packsChanged(); }
    };
    private int charge;
    private boolean winding;

    Packs(Cogling c) { this.c = c; }

    public FluidTank tank() { return tank; }
    public int charge() { return charge; }
    public int chargeLimit() { return c.has(Upgrade.BATTERY) ? CoglingsConfig.get(CoglingsConfig.BATTERY_SIZE) : 0; }

    public void setCharge(int fe) {
        int next = Math.clamp(fe, 0, chargeLimit());
        if (next == charge) return;
        charge = next;
        c.packsChanged();
    }

    /** After an upgrade was built in or taken off, or the config has changed. */
    void fit() {
        tank.setCapacity(c.has(Upgrade.TANK) ? CoglingsConfig.get(CoglingsConfig.TANK_SIZE) : 0);
        if (tank.getFluidAmount() > tank.getCapacity()) tank.setFluid(tank.getFluid().copyWithAmount(tank.getCapacity()));
        setCharge(charge);
        c.packsChanged(); // neither of the two above tells anyone about the tank
    }

    float fill() { return tank.getCapacity() == 0 ? 0 : tank.getFluidAmount() / (float) tank.getCapacity(); }
    float charged() { return chargeLimit() == 0 ? 0 : charge / (float) chargeLimit(); }

    /** How much winding there is in the battery. */
    public int turns() {
        double cost = CoglingsConfig.WIND_ENERGY.get();
        return cost <= 0 ? 0 : (int) Math.min(Integer.MAX_VALUE / 2, charge / cost);
    }

    /** Buckets and flasks, and the bottles that a Spout can fill and an Item Drain can empty. */
    static boolean holdsFluid(Level level, ItemStack s) {
        return !s.isEmpty() && (s.getCapability(Capabilities.FluidHandler.ITEM) != null || GenericItemEmptying.canItemBeEmptied(level, s) || GenericItemFilling.canItemBeFilled(level, s));
    }

    /** What a player holds is emptied into the tank, or filled from it. False when neither works. */
    boolean byHand(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getCapability(Capabilities.FluidHandler.ITEM) != null) return FluidUtil.interactWithFluidHandler(player, hand, tank);
        ItemStack one = held.copyWithCount(1);
        if (GenericItemEmptying.canItemBeEmptied(c.level(), one)) {
            var poured = GenericItemEmptying.emptyItem(c.level(), one, false);
            FluidStack f = poured.getFirst();
            if (f.isEmpty() || tank.fill(f, FluidAction.SIMULATE) != f.getAmount()) return false;
            tank.fill(f, FluidAction.EXECUTE);
            held.consume(1, player);
            if (!player.hasInfiniteMaterials() && !poured.getSecond().isEmpty()) player.getInventory().placeItemBackInInventory(poured.getSecond());
            c.playSound(SoundEvents.BOTTLE_EMPTY, 0.6F, 1F);
            return true;
        }
        int needs = tank.isEmpty() ? -1 : GenericItemFilling.getRequiredAmountForItem(c.level(), one, tank.getFluid().copy());
        if (needs <= 0 || needs > tank.getFluidAmount()) return false;
        ItemStack full = GenericItemFilling.fillItem(c.level(), needs, one, tank.getFluid().copy()); // takes one bottle out of what it is given, and nothing out of the tank
        if (full.isEmpty()) return false;
        tank.drain(needs, FluidAction.EXECUTE);
        held.consume(1, player);
        player.getInventory().placeItemBackInInventory(full);
        c.playSound(SoundEvents.BOTTLE_FILL, 0.6F, 1F);
        return true;
    }

    /** With no dock to be had, it winds itself from its battery: from a tenth of the spring to half. */
    void windItself() {
        double cost = CoglingsConfig.WIND_ENERGY.get();
        if (charge <= 0 || cost <= 0) {
            winding = false;
            return;
        }
        double share = c.tension() / (double) c.maxTension();
        if (!winding && share > CoglingsConfig.LOW_TENSION.get() / 2) return;
        winding = share < 0.5;
        if (!winding) return;
        int turn = (int) Math.min(CoglingsConfig.windingRate(), charge / cost);
        if (turn <= 0) {
            winding = false;
            return;
        }
        c.rewind(turn);
        setCharge(charge - (int) Math.ceil(turn * cost));
        c.turnKey();
    }

    /** The same for a Cogling that is only a note, at once and up to half: the tension it gets. Nothing when that isn't worth it. */
    public static int wound(CompoundTag t, int most, int least) {
        double cost = CoglingsConfig.WIND_ENERGY.get();
        if (cost <= 0) return 0;
        int charge = t.getInt("Charge"), turns = (int) Math.min(most / 2.0, charge / cost);
        if (turns < least) return 0;
        t.putInt("Charge", Math.max(0, charge - (int) Math.ceil(turns * cost)));
        return turns;
    }

    void save(CompoundTag t) {
        if (!tank.isEmpty()) t.put("Fluid", tank.writeToNBT(c.registryAccess(), new CompoundTag()));
        if (charge > 0) t.putInt("Charge", charge);
    }

    /** What was saved, put on a copy that is only drawn. */
    static void show(Cogling copy, CompoundTag t) {
        FluidStack f = FluidStack.parseOptional(copy.registryAccess(), t.getCompound("Fluid").getCompound("Fluid"));
        copy.showPacks(f, Math.min(1F, f.getAmount() / (float) CoglingsConfig.get(CoglingsConfig.TANK_SIZE)), Math.min(1F, t.getInt("Charge") / (float) CoglingsConfig.get(CoglingsConfig.BATTERY_SIZE)));
    }

    void load(CompoundTag t) {
        fit();
        tank.setFluid(FluidStack.EMPTY);
        if (t.contains("Fluid")) tank.readFromNBT(c.registryAccess(), t.getCompound("Fluid"));
        charge = 0;
        setCharge(t.getInt("Charge"));
        fit();
        c.packsChanged();
    }
}
