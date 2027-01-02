package net.coglings.dock;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.List;
import java.util.UUID;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.card.Anchors;
import net.coglings.ModRegistry;
import net.coglings.entity.CoglingStatus;
import net.createmod.catnip.lang.Lang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.ForwardingItemHandler;
import javax.annotation.Nullable;

public class WindingDockBlockEntity extends KineticBlockEntity implements Anchors.Holder, Clearable {
    /** Its own for good: it tells punch cards where their marks went when a ship is built or taken apart. */
    private UUID id = UUID.randomUUID();
    private boolean isRegistered;
    public final ItemStackHandler fuel = new ItemStackHandler(1) {
        @Override public boolean isItemValid(int slot, ItemStack s) { return isFuel(s); }
        @Override protected void onContentsChanged(int slot) { notifyUpdate(); }
    };
    /** For hoppers, funnels and other Coglings: fuel goes in, only empty buckets and the like come out. */
    private final IItemHandler automation = new ForwardingItemHandler(fuel) {
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return isFuel(fuel.getStackInSlot(slot)) ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate); }
    };
    private int burnTime, busy, asked, shownTwentieths, shownSignal;
    /** The dock's own spring. It fills slowly while there is power and empties quickly into a Cogling, also when the shaft stands still by then. */
    private double stored;
    private boolean winding, burning;
    // client side
    public float chuck, chuckO;
    private float chuckSpeed;

    public WindingDockBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.WINDING_DOCK_BE.get(), pos, state);
    }

    public static boolean isFuel(ItemStack s) { return !s.isEmpty() && CoglingsConfig.get(CoglingsConfig.DOCK_FUEL) > 0 && s.getBurnTime(null) > 0; }
    public IItemHandler fuelAccess(@Nullable Direction side) { return automation; }

    private boolean turning() { return getSpeed() != 0; }
    private boolean powered() { return turning() || burnTime > 0 || isFuel(fuel.getStackInSlot(0)); }
    /** Whether a trip to this dock is worth it: it is being powered, or has a minute's walk left in its spring. */
    public boolean canWind() { return powered() || stored >= 1200; }
    /** Whether it can wind even if its shaft stops now, as it does when the Cogling that turns it lets go of the crank. */
    public boolean canWindAlone() { return burnTime > 0 || isFuel(fuel.getStackInSlot(0)) || stored >= 1200; }
    public double stored() { return stored; }
    /** Another Cogling is nearly run down and waits for its turn here. */
    public void ask() { asked = 60; }
    public boolean isAsked() { return asked > 0; }
    private static int capacity() { return CoglingsConfig.get(CoglingsConfig.DOCK_STORE); }

    /** Called every tick by the Cogling at the dock, with the room left in its spring and how much of that it can take at once. Returns the tension it receives. */
    public int wind(int room, int rate) {
        int given = (int) Math.min(Math.min(room, stored), rate);
        if (given <= 0) return 0;
        stored -= given;
        busy = 5;
        setChanged();
        return given;
    }

    /** What it can give to a pack: the last quarter stays for those who come with an empty spring. */
    public int spare() { return (int) Math.max(0, stored - capacity() / 4.0); }
    /** Whether a mechanic should come for that much, or a good part of it. */
    public boolean canFill(int room) { return !isAsked() && spare() >= Math.max(1, Math.min(room, capacity() / 4)); }

    /** The same as wind, for the Winding Pack of the Cogling at the dock. */
    public int windPack(int room) {
        int given = Math.min(Math.min(room, spare()), CoglingsConfig.packRate());
        if (given <= 0) return 0;
        stored -= given;
        busy = 5;
        setChanged();
        return given;
    }

    /** Winds the dock's own spring from the shaft, or from fuel while the shaft stands still. Fuel is only used while there is room. */
    private void charge() {
        burning = false;
        double room = capacity() - stored;
        if (room <= 0) { stored = capacity(); return; }
        double gain;
        if (turning()) gain = Math.abs(getSpeed()) * CoglingsConfig.DOCK_PER_RPM.get();
        else {
            if (burnTime <= 0 && (stored > capacity() / 2.0 || !lightFuel())) return;
            burnTime--;
            burning = true;
            gain = CoglingsConfig.DOCK_FUEL.get();
        }
        stored += Math.min(room, gain);
        setChanged();
    }

    private boolean lightFuel() {
        ItemStack s = fuel.getStackInSlot(0);
        int time = s.isEmpty() ? 0 : s.getBurnTime(null);
        if (time <= 0) return false;
        ItemStack left = s.getCraftingRemainingItem();
        burnTime = time;
        ItemStack rest = s.copyWithCount(s.getCount() - 1);
        if (rest.isEmpty()) fuel.setStackInSlot(0, left);
        else {
            fuel.setStackInSlot(0, rest);
            if (!left.isEmpty()) Block.popResource(level, worldPosition, left);
        }
        return true;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel) {
            Docks.add(level, worldPosition);
            isRegistered = true;
            if (Anchors.isElsewhere(level, id, worldPosition)) { // a copy made by a command or in creative mode: cards for the first one shouldn't come over here
                id = UUID.randomUUID();
                setChanged();
            }
            Anchors.add(level, id, worldPosition);
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level instanceof ServerLevel) {
            Docks.remove(level, worldPosition);
            isRegistered = false;
            Anchors.remove(level, id, worldPosition);
        }
    }

    /** Sable and the game's own commands empty a block that they have copied, or destroy() would drop the fuel a second time. */
    @Override
    public void clearContent() { fuel.setStackInSlot(0, ItemStack.EMPTY); }

    @Override
    public void destroy() {
        super.destroy();
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), fuel.getStackInSlot(0));
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            chuckO = chuck;
            float want = winding ? 36F : 0F; // degrees per tick
            chuckSpeed += (want - chuckSpeed) * 0.2F;
            chuck += chuckSpeed;
            if (chuck >= 360F) { chuck -= 360F; chuckO -= 360F; }
            return;
        }
        charge();
        boolean now = busy > 0;
        if (busy > 0) busy--;
        if (asked > 0) asked--;
        if (signal() != shownSignal) {
            shownSignal = signal();
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if ((level.getGameTime() + worldPosition.asLong()) % ALARM_EVERY == 0) {
            boolean needed = net.coglings.CoglingsConfig.ALARM.get() && DockDisplay.crew(this).stream().anyMatch(c -> needsOwner(c.status()));
            if (needed != alarm) {
                alarm = needed;
                level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            }
        }
        int twentieths = (int) (20 * stored / capacity());
        if (now != winding || twentieths != shownTwentieths) {
            winding = now;
            shownTwentieths = twentieths;
            notifyUpdate();
        }
        if (getBlockState().getValue(WindingDockBlock.LIT) != burning) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(WindingDockBlock.LIT, burning));
    }

    private static final int ALARM_EVERY = 60;
    /** Someone around it is stuck. Not saved: it is found out again within three seconds. */
    private boolean alarm;
    public boolean alarm() { return alarm; }

    /** What doesn't pass by itself. A pause is the owner's own doing, and one that waits for a free dock is looked after. */
    public static boolean needsOwner(net.coglings.entity.CoglingStatus s) {
        return switch (s) { case BLOCKED, UNREACHABLE, UNWOUND, ADRIFT, UNFIT, STUCK, FORBIDDEN, GONE, DRY, NO_ROD, LEFT_BEHIND -> true; default -> false; };
    }

    @Override public UUID anchorId() { return id; }
    @Override public Direction anchorFacing() { return getBlockState().getValue(WindingDockBlock.HORIZONTAL_FACING); }

    /** For Ponder scenes. */
    public void showWinding(boolean on) { winding = on; }

    @Override
    protected void write(CompoundTag t, HolderLookup.Provider reg, boolean clientPacket) {
        super.write(t, reg, clientPacket);
        t.put("Fuel", fuel.serializeNBT(reg));
        t.putInt("BurnTime", burnTime);
        t.putDouble("Stored", stored);
        if (!clientPacket) t.putUUID("Id", id);
        if (clientPacket) t.putBoolean("Winding", winding);
    }

    @Override
    protected void read(CompoundTag t, HolderLookup.Provider reg, boolean clientPacket) {
        super.read(t, reg, clientPacket);
        fuel.deserializeNBT(reg, t.getCompound("Fuel"));
        burnTime = t.getInt("BurnTime");
        stored = t.getDouble("Stored");
        if (!clientPacket && t.hasUUID("Id") && !t.getUUID("Id").equals(id)) {
            if (level instanceof ServerLevel && isRegistered) Anchors.remove(level, id, worldPosition);
            id = t.getUUID("Id");
            if (level instanceof ServerLevel && isRegistered) Anchors.add(level, id, worldPosition);
        }
        if (clientPacket) winding = t.getBoolean("Winding");
    }

    public int signal() { return stored <= 0 ? 0 : 1 + (int) (14 * share()); }
    /** How full its own spring is, 0 to 1. */
    public float share() { return (float) (stored / capacity()); }

    /** Seconds for one Cogling's winding from which on goggles say how to speed it up. */
    private static final int SLOW = 300;

    /** What it runs on right now, for goggles and Jade. */
    public Component source() {
        if (turning()) return Component.translatable("create_coglings.dock.on_rotation").withStyle(ChatFormatting.AQUA);
        if (!powered()) return Component.translatable("create_coglings.dock.no_power").withStyle(ChatFormatting.RED);
        return getBlockState().getValue(WindingDockBlock.LIT) ? Component.translatable("create_coglings.dock.on_fuel").withStyle(ChatFormatting.GOLD) : Component.translatable("create_coglings.dock.reserve").withStyle(ChatFormatting.GRAY);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tip, boolean sneaking) {
        Lang.builder(Coglings.ID).translate("dock.title").style(ChatFormatting.WHITE).forGoggles(tip);
        Lang.builder(Coglings.ID).translate("dock.stored").style(ChatFormatting.GRAY).space().add(CoglingStatus.bar(share()).copy()).forGoggles(tip, 1);
        Lang.builder(Coglings.ID).add(source().copy()).forGoggles(tip, 1);
        double gain = turning() ? Math.abs(getSpeed()) * CoglingsConfig.DOCK_PER_RPM.get() : getBlockState().getValue(WindingDockBlock.LIT) ? CoglingsConfig.DOCK_FUEL.get() : 0;
        if (gain > 0) {
            int takes = (int) Math.min(Math.ceil(CoglingsConfig.spring(false) / gain / 20), 359_999);
            Lang.builder(Coglings.ID).translate("dock.takes", takes / 60 + ":" + (takes % 60 < 10 ? "0" : "") + takes % 60).style(ChatFormatting.GRAY).forGoggles(tip, 1);
            if (turning() && takes > SLOW) Lang.builder(Coglings.ID).translate("dock.slow").style(ChatFormatting.YELLOW).forGoggles(tip, 1);
        }
        ItemStack s = fuel.getStackInSlot(0);
        if (!s.isEmpty()) Lang.builder(Coglings.ID).translate("dock.fuel", s.getHoverName(), s.getCount()).style(ChatFormatting.GRAY).forGoggles(tip, 1);
        super.addToGoggleTooltip(tip, sneaking);
        return true;
    }
}
