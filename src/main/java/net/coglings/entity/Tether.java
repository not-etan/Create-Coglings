package net.coglings.entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Coglings;
import net.coglings.ModRegistry;
import net.coglings.Upgrade;
import net.coglings.card.Anchors;
import net.coglings.dock.Docks;
import net.coglings.dock.WindingDockBlock;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The Winding Dock that a Cogling calls its home: the last one it was wound at. With an Ender Tether it wakes up there when it breaks. */
public final class Tether {
    /** The dock's own id goes along when a ship is built around it; where it was last is for when it isn't loaded. */
    record Home(ResourceLocation dim, BlockPos pos, UUID id) {
        static Home of(WindingDockBlockEntity d) { return new Home(d.getLevel().dimension().location(), d.getBlockPos().immutable(), d.anchorId()); }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", dim.toString());
            t.putLong("Pos", pos.asLong());
            t.putUUID("Id", id);
            return t;
        }

        @Nullable
        static Home load(CompoundTag t) {
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("Dim"));
            return dim == null || !t.hasUUID("Id") ? null : new Home(dim, BlockPos.of(t.getLong("Pos")), t.getUUID("Id"));
        }
    }

    private final Cogling c;
    @Nullable private Home home;

    Tether(Cogling c) { this.c = c; }

    @Nullable Home home() { return home; }
    void setHome(@Nullable Home h) { home = h; }
    /** It is being wound there. */
    void note(WindingDockBlockEntity dock) { if (home == null || !home.id.equals(dock.anchorId()) || !home.pos.equals(dock.getBlockPos())) home = Home.of(dock); }

    /** New here, or only just tethered: the nearest dock will do until it has been to one. */
    void settle() {
        BlockPos p = Docks.nearest(c.level(), c.position(), c.dockRange(), x -> true, d -> true);
        if (p != null && Docks.at(c.level(), p) instanceof WindingDockBlockEntity d) home = Home.of(d);
    }

    /** It breaks, and all that it is and has goes home. False when it has to fall to the ground like any other. A command that clears Coglings away means it. */
    boolean takes(ServerLevel level, DamageSource why, List<ItemStack> all) {
        if (!c.has(Upgrade.TETHER) || home == null || why.is(DamageTypes.GENERIC_KILL) || level(level.getServer(), home) == null) return false;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.getX(), c.getY(0.5), c.getZ(), 40, 0.2, 0.3, 0.2, 0.1);
        level.playSound(null, c.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.7F, 1.3F);
        Waiting w = Waiting.of(level.getServer());
        w.all.add(new Trip(home, c.getOwnerUUID(), c.getDisplayName().getString(), List.copyOf(all), level.getServer().overworld().getGameTime() + AWAY));
        w.setDirty();
        return true;
    }

    // ------------------------------------------------------------------------------------------------ on the way home

    /** Ticks until it is there, and how much of its spring is left then: it has to be wound before it can go back. */
    private static final int AWAY = 200;
    private static final double LEFT = 0.1;

    /** @param all itself as an item, then what it carried */
    private record Trip(Home home, @Nullable UUID owner, String name, List<ItemStack> all, long due) {}

    @Nullable private static ServerLevel level(MinecraftServer s, Home h) { return s.getLevel(ResourceKey.create(Registries.DIMENSION, h.dim)); }

    /** Those whose dock is not loaded, or who have only just broken. Each is either here or in the world, never both. */
    public static final class Waiting extends SavedData {
        private static final SavedData.Factory<Waiting> KIND = new SavedData.Factory<>(Waiting::new, Waiting::load);
        private final List<Trip> all = new ArrayList<>();
        private final java.util.Set<Trip> told = new java.util.HashSet<>();

        static Waiting of(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(KIND, "create_coglings_tether"); }

        private static Waiting load(CompoundTag t, HolderLookup.Provider r) {
            Waiting w = new Waiting();
            for (Tag x : t.getList("Trips", Tag.TAG_COMPOUND)) {
                CompoundTag one = (CompoundTag) x;
                List<ItemStack> all = new ArrayList<>();
                for (Tag s : one.getList("All", Tag.TAG_COMPOUND)) ItemStack.parse(r, s).ifPresent(all::add);
                if (Home.load(one.getCompound("Home")) instanceof Home h && !all.isEmpty()) w.all.add(new Trip(h, one.hasUUID("Owner") ? one.getUUID("Owner") : null, one.getString("Name"), all, one.getLong("Due")));
            }
            return w;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
            ListTag l = new ListTag();
            for (Trip x : all) {
                CompoundTag one = new CompoundTag();
                one.put("Home", x.home.save());
                if (x.owner != null) one.putUUID("Owner", x.owner);
                one.putString("Name", x.name);
                one.putLong("Due", x.due);
                ListTag items = new ListTag();
                for (ItemStack s : x.all) if (!s.isEmpty()) items.add(s.save(r));
                one.put("All", items);
                l.add(one);
            }
            t.put("Trips", l);
            return t;
        }
    }

    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer s = e.getServer();
        if (s.getTickCount() % 20 != 7) return;
        Waiting w = Waiting.of(s);
        for (Iterator<Trip> i = w.all.iterator(); i.hasNext();) {
            Trip t = i.next();
            if (s.overworld().getGameTime() < t.due) continue;
            boolean done;
            try {
                done = arrives(s, t, w);
            } catch (RuntimeException | LinkageError x) { // a dock of a world that is no longer what it was
                Coglings.LOG.error("{} could not come home", t.name, x);
                done = backTo(s, t);
            }
            if (!done) continue;
            i.remove();
            w.told.remove(t);
            w.setDirty();
        }
    }

    private static boolean arrives(MinecraftServer s, Trip t, Waiting w) {
        ServerLevel level = level(s, t.home);
        if (level == null) return backTo(s, t);
        BlockPos now = Anchors.find(level, t.home.id), pos = now != null ? now : t.home.pos;
        if (!level.isPositionEntityTicking(pos)) {
            if (w.told.add(t)) tell(s, t, "create_coglings.tether.waits", ChatFormatting.GRAY, t.name, pos.getX(), pos.getY(), pos.getZ());
            return false;
        }
        if (!(Docks.at(level, pos) instanceof WindingDockBlockEntity dock)) return backTo(s, t);
        Cogling c = ModRegistry.COGLING.get().create(level);
        if (c == null) return backTo(s, t);
        Direction out = dock.getBlockState().getValue(WindingDockBlock.HORIZONTAL_FACING);
        BlockPos at = beside(level, pos, out);
        Vec3 to = Ships.toWorld(level, at, Vec3.atBottomCenterOf(at).add(0, 0.05, 0));
        float yaw = Ships.yaw(level, pos, Vec3.atLowerCornerOf(out.getNormal()));
        c.moveTo(to.x, to.y, to.z, yaw, 0);
        c.faceYaw(yaw);
        c.fromItem(t.all.get(0));
        c.setTension((int) Math.min(c.tension(), LEFT * c.maxTension()));
        if (t.owner != null) c.setOwner(t.owner);
        c.party().leave();
        if (!level.addFreshEntity(c)) return backTo(s, t);
        for (ItemStack x : t.all.subList(1, t.all.size())) {
            ItemStack rest = c.pickUp(x.copy());
            if (!rest.isEmpty()) c.spawnAtLocation(rest);
        }
        level.sendParticles(ParticleTypes.PORTAL, to.x, to.y + 0.5, to.z, 50, 0.2, 0.3, 0.2, 0.4);
        level.playSound(null, c.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.7F, 1.5F);
        tell(s, t, "create_coglings.tether.home", ChatFormatting.GREEN, t.name, c.blockPosition().getX(), c.blockPosition().getY(), c.blockPosition().getZ());
        c.award("step/tether");
        return true;
    }

    /** In front of the dock if there is room, else as near as there is any. */
    private static BlockPos beside(ServerLevel level, BlockPos dock, Direction out) {
        BlockPos front = dock.relative(out);
        if (isFree(level, front)) return front;
        for (BlockPos p : BlockPos.withinManhattan(front, 2, 1, 2)) if (!p.equals(dock) && isFree(level, p)) return p.immutable();
        return dock.above();
    }

    private static boolean isFree(ServerLevel level, BlockPos p) {
        BlockState under = level.getBlockState(p.below());
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && !level.getBlockState(p).liquid() && under.isFaceSturdy(level, p.below(), Direction.UP);
    }

    /** Its dock is gone. Then its owner gets it, as soon as they are there. */
    private static boolean backTo(MinecraftServer s, Trip t) {
        ServerPlayer p = t.owner == null ? null : s.getPlayerList().getPlayer(t.owner);
        if (t.owner != null && (p == null || !p.isAlive())) return false;
        if (p != null) {
            for (ItemStack x : t.all) p.getInventory().placeItemBackInInventory(x.copy());
            p.sendSystemMessage(Component.translatable("create_coglings.tether.no_dock", t.name).withStyle(ChatFormatting.GOLD));
            return true;
        }
        ServerLevel level = level(s, t.home) == null ? s.overworld() : level(s, t.home);
        BlockPos at = level(s, t.home) == null ? level.getSharedSpawnPos() : t.home.pos;
        for (ItemStack x : t.all) net.minecraft.world.Containers.dropItemStack(level, at.getX(), at.getY(), at.getZ(), x.copy());
        return true;
    }

    private static void tell(MinecraftServer s, Trip t, String key, ChatFormatting colour, Object... with) {
        if (t.owner != null && s.getPlayerList().getPlayer(t.owner) instanceof ServerPlayer p) p.sendSystemMessage(Component.translatable(key, with).withStyle(colour));
    }
}
