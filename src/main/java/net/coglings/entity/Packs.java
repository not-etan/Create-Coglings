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

/** What a Cogling carries besides items: the fluid in its Tank Pack and the winding in its Winding Pack. Server side; clients are told how full they are. */
public final class Packs {
    private final Cogling c;
    private final FluidTank tank = new FluidTank(0) {
        @Override protected void onContentsChanged() { c.packsChanged(); }
    };
    /** Tension, and how much of it the wearer has used for itself since its spring was last half full. */
    private int charge, used;
    private boolean winding;

    Packs(Cogling c) { this.c = c; }

    public FluidTank tank() { return tank; }
    public int charge() { return charge; }
    public int chargeLimit() { return c.has(Upgrade.BATTERY) ? CoglingsConfig.get(CoglingsConfig.PACK_WINDING) : 0; }

    public void setCharge(int tension) {
        int next = Math.clamp(tension, 0, chargeLimit());
        if (next == charge) return;
        charge = next;
        c.packsChanged();
    }

    /** After an upgrade was built in or taken off, or the config has changed. */
    void fit() {
        tank.setCapacity(c.has(Upgrade.TANK) ? CoglingsConfig.get(CoglingsConfig.TANK_SIZE) + (c.specialty() instanceof net.coglings.Specialty s && s.has(c.training(), net.coglings.Talent.BIG_TANK) ? 4000 : 0) : 0);
        if (tank.getCapacity() == 0 && !tank.isEmpty()) tank.setFluid(FluidStack.EMPTY); // what is too much for a smaller one stays in until it is used
        setCharge(charge);
        c.packsChanged(); // neither of the two above tells anyone about the tank
    }

    float fill() { return tank.getCapacity() == 0 ? 0 : Math.min(1F, tank.getFluidAmount() / (float) tank.getCapacity()); }
    float charged() { return chargeLimit() == 0 ? 0 : charge / (float) chargeLimit(); }

    /** How much of it the one who wears the pack can still wind itself with. */
    public int turns() { return Math.max(0, Math.min(charge, CoglingsConfig.gift() - used)); }

    /** What there is for others. The rest stays for the way to a dock. */
    public int spare() { return Math.max(0, charge - Math.min(CoglingsConfig.gift(), chargeLimit() / 8)); }

    /** What it should still get at a dock. Only a mechanic has a use for all of it. */
    int room() { return c.has(Upgrade.BATTERY) ? Math.max(0, (c.isMechanic() ? chargeLimit() : Math.min(chargeLimit(), CoglingsConfig.gift())) - charge) : 0; }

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

    /** With no dock to be had it winds itself, but only once until its spring has been half full again: enough for the way to a dock. To run longer there is the Precision Mainspring. */
    void windItself() {
        double share = c.tension() / (double) c.maxTension();
        if (share >= 0.5) used = 0;
        if (!winding && share > CoglingsConfig.LOW_TENSION.get() / 2) return;
        int turn = Math.min(CoglingsConfig.windingRate(), turns());
        winding = turn > 0;
        if (!winding) return;
        used += turn;
        c.rewind(turn);
        setCharge(charge - turn);
        c.turnKey();
    }

    /** The same for a Cogling that is only a note, at once: the tension it gets. Nothing when that isn't worth it. */
    public static int wound(CompoundTag t, int most, int least) {
        int charge = stored(t), used = t.getInt("PackUsed"), turns = Math.min(most, Math.min(charge, CoglingsConfig.gift() - used));
        if (turns < Math.max(1, least)) return 0;
        t.remove("Charge");
        t.putInt("PackWinding", charge - turns);
        t.putInt("PackUsed", used + turns);
        return turns;
    }

    /** Before packs held winding they held energy, 10 FE for each tension. */
    private static int stored(CompoundTag t) { return Math.max(0, t.contains("PackWinding") ? t.getInt("PackWinding") : t.getInt("Charge") / 10); }

    void save(CompoundTag t) {
        if (!tank.isEmpty()) t.put("Fluid", tank.writeToNBT(c.registryAccess(), new CompoundTag()));
        if (charge > 0) t.putInt("PackWinding", charge);
        if (used > 0) t.putInt("PackUsed", used);
    }

    /** What was saved, put on a copy that is only drawn. */
    static void show(Cogling copy, CompoundTag t) {
        FluidStack f = FluidStack.parseOptional(copy.registryAccess(), t.getCompound("Fluid").getCompound("Fluid"));
        copy.showPacks(f, Math.min(1F, f.getAmount() / (float) CoglingsConfig.get(CoglingsConfig.TANK_SIZE)), Math.min(1F, stored(t) / (float) CoglingsConfig.get(CoglingsConfig.PACK_WINDING)));
    }

    void load(CompoundTag t) {
        fit();
        tank.setFluid(FluidStack.EMPTY);
        if (t.contains("Fluid")) tank.readFromNBT(c.registryAccess(), t.getCompound("Fluid"));
        charge = 0;
        used = t.getInt("PackUsed");
        setCharge(stored(t));
        fit();
        c.packsChanged();
    }
}
