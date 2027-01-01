package net.coglings.cubby;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.entity.Cogling;
import net.createmod.catnip.lang.Lang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Who lives here, and whose cubby it is. The Cogling itself stays in the world, asleep inside the block; this only keeps its place. */
public class CubbyBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** How far a Cogling looks for a home. */
    public static final int RANGE = 16;
    /** Every cubby that is loaded, by world, so that nobody has to search the blocks around for one. */
    private static final Map<Level, Set<BlockPos>> LOADED = new WeakHashMap<>();
    /** After this many looks without finding whoever should be in, the place is free again. */
    private static final int MISSED = 3;

    @Nullable private UUID owner, occupant;
    private String name = "";
    private int missed;

    public CubbyBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.CUBBY_BE.get(), pos, state);
        setLazyTickRate(100);
    }

    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public void setOwner(@Nullable UUID id) { owner = id; setChanged(); }

    @Override
    public void initialize() {
        super.initialize();
        if (level != null && !level.isClientSide) LOADED.computeIfAbsent(level, l -> new HashSet<>()).add(worldPosition);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && !level.isClientSide) {
            Set<BlockPos> all = LOADED.get(level);
            if (all != null) all.remove(worldPosition);
        }
    }

    /** The nearest free cubby this Cogling may move into: one of its owner's, or one that is nobody's. */
    @Nullable
    public static BlockPos nearest(Cogling c) {
        Set<BlockPos> all = LOADED.get(c.level());
        if (all == null || all.isEmpty() || !CoglingsConfig.CUBBIES.get()) return null;
        BlockPos best = null;
        double least = RANGE * RANGE;
        for (BlockPos p : all) {
            double d = p.distToCenterSqr(c.position());
            if (d >= least || !(c.level().getBlockEntity(p) instanceof CubbyBlockEntity be) || !be.takes(c)) continue;
            least = d;
            best = p;
        }
        return best;
    }

    public boolean takes(Cogling c) {
        return !isRemoved() && (occupant == null || occupant.equals(c.getUUID())) && (owner == null || c.getOwnerUUID() == null || owner.equals(c.getOwnerUUID()));
    }

    public boolean holds(Cogling c) { return !isRemoved() && c.getUUID().equals(occupant); }

    /** It moves in. */
    public void claim(Cogling c) {
        occupant = c.getUUID();
        name = c.hasCustomName() ? c.getName().getString() : "";
        missed = 0;
        show();
    }

    /** It has gone back to work, or is gone. */
    public void release(Cogling c) {
        if (!c.getUUID().equals(occupant)) return;
        occupant = null;
        name = "";
        show();
    }

    private void show() {
        setChanged();
        if (level == null || level.isClientSide) return;
        BlockState s = getBlockState();
        if (s.hasProperty(CubbyBlock.OCCUPIED) && s.getValue(CubbyBlock.OCCUPIED) != (occupant != null)) level.setBlockAndUpdate(worldPosition, s.setValue(CubbyBlock.OCCUPIED, occupant != null));
        sendData();
    }

    @Nullable
    private Cogling sleeper() {
        return occupant != null && level instanceof ServerLevel s && s.getEntity(occupant) instanceof Cogling c && c.isAlive() && worldPosition.equals(c.cubby()) ? c : null;
    }

    /** Whoever is in comes out and keeps away from cubbies for a minute, so that it can be handed something. False when nobody was in after all. */
    boolean knock() {
        Cogling c = sleeper();
        if (c == null) {
            occupant = null;
            show();
            return false;
        }
        c.leaveCubby(true);
        return true;
    }

    /** The block is going. */
    void turnOut() {
        Cogling c = sleeper();
        if (c != null) c.leaveCubby(false);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide || occupant == null) return;
        if (sleeper() != null) missed = 0;
        else if (++missed >= MISSED) { // it broke, was carried off by a command, or never arrived
            occupant = null;
            name = "";
            show();
        }
    }

    @Override
    protected void write(CompoundTag t, HolderLookup.Provider reg, boolean clientPacket) {
        super.write(t, reg, clientPacket);
        if (occupant != null) t.putUUID("Occupant", occupant);
        if (!name.isEmpty()) t.putString("Name", name);
        if (!clientPacket && owner != null) t.putUUID("Owner", owner);
    }

    @Override
    protected void read(CompoundTag t, HolderLookup.Provider reg, boolean clientPacket) {
        super.read(t, reg, clientPacket);
        occupant = t.hasUUID("Occupant") ? t.getUUID("Occupant") : null;
        name = t.getString("Name");
        if (!clientPacket) owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tip, boolean sneaking) {
        Lang.builder(Coglings.ID).translate("cubby.title").style(ChatFormatting.WHITE).forGoggles(tip);
        if (occupant == null) Lang.builder(Coglings.ID).translate("cubby.free").style(ChatFormatting.GRAY).forGoggles(tip, 1);
        else if (name.isEmpty()) Lang.builder(Coglings.ID).translate("cubby.taken").style(ChatFormatting.GOLD).forGoggles(tip, 1);
        else Lang.builder(Coglings.ID).add(Component.translatable("create_coglings.cubby.taken_by", name)).style(ChatFormatting.GOLD).forGoggles(tip, 1);
        return true;
    }
}
