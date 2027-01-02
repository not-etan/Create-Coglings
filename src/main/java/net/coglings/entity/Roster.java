package net.coglings.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Training;
import net.coglings.card.Job;
import net.coglings.card.Trade;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Who works for whom, also where the world is not loaded: each Cogling leaves a line about itself every few seconds if something changed,
 * and that line stays when its chunk goes to sleep. "My crew" in the handbook reads it, and so does the note at login about those that are stuck.
 * One that has never been awake since this was added is not in it yet.
 */
public final class Roster extends SavedData {
    private static final String NAME = "create_coglings_roster";
    /** More than anyone looks through, and as much as one packet should carry. */
    public static final int MOST = 400;

    /**
     * One of the crew as it was last seen. {@code awake} is only true for the moment it was asked: then all of it is fresh.
     * @param job the number of its job, -1 for none
     * @param trade the number of its trade, -1 for none
     * @param special its specialty with its rank, see {@link #special}; 0 for none
     * @param place the Job Board it works for or is off shift at, or null
     */
    public record Line(UUID id, Component name, int job, int trade, int special, int status, Component at, float wound, BlockPos pos, ResourceLocation dim, long seen, @Nullable BlockPos place, boolean awake) {
        public boolean hired() { return place != null; }

        public static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.of((b, l) -> {
            b.writeUUID(l.id);
            ComponentSerialization.STREAM_CODEC.encode(b, l.name);
            b.writeVarInt(l.job + 1);
            b.writeVarInt(l.trade + 1);
            b.writeVarInt(l.special);
            b.writeVarInt(l.status);
            ComponentSerialization.STREAM_CODEC.encode(b, l.at);
            b.writeFloat(l.wound);
            b.writeBlockPos(l.pos);
            b.writeResourceLocation(l.dim);
            b.writeVarLong(l.seen);
            b.writeNullable(l.place, (o, p) -> o.writeBlockPos(p));
            b.writeBoolean(l.awake);
        }, b -> new Line(b.readUUID(), ComponentSerialization.STREAM_CODEC.decode(b), b.readVarInt() - 1, b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), ComponentSerialization.STREAM_CODEC.decode(b), b.readFloat(), b.readBlockPos(), b.readResourceLocation(), b.readVarLong(), b.readNullable(o -> o.readBlockPos()), b.readBoolean()));
        public static final StreamCodec<RegistryFriendlyByteBuf, List<Line>> LIST = STREAM_CODEC.apply(ByteBufCodecs.list(MOST));

        static Line of(Cogling c, boolean awake) {
            Job j = c.shownJob();
            return new Line(c.getUUID(), c.getDisplayName(), j == null ? -1 : j.ordinal(), c.trade() == null ? -1 : c.trade().ordinal(), special(c.specialist(), c.training().rank()), c.status().ordinal(), c.at(), c.wound(), c.blockPosition(), c.level().dimension().location(), c.level().getGameTime(), c.board() != null ? c.board() : c.offShift().board(), awake);
        }

        @Nullable public Job work() { return job < 0 ? null : Job.BY_ID.apply(job); }
        private static int special(@Nullable Specialty s, int rank) { return s == null ? 0 : 8 * (s.ordinal() + 1) + rank; }
        @Nullable private Specialty specialty() { return special < 8 || special / 8 > Specialty.values().length ? null : Specialty.values()[special / 8 - 1]; }
        /** What it is called for its work, or null without any. */
        @Nullable public MutableComponent called() { return specialty() instanceof Specialty s && Trade.byNumber(trade) instanceof Trade t ? s.calling(t).append(" ").append(Training.numeral(special % 8)) : Trade.byNumber(trade) instanceof Trade t ? t.title() : work() == null ? null : work().title(); }
        public CoglingStatus state() { return CoglingStatus.byId(status); }

        /** Something is wrong that it can't put right itself. */
        public boolean needsHelp() {
            return switch (state()) { case UNWOUND, BLOCKED, UNREACHABLE, ADRIFT, UNFIT, STUCK, FORBIDDEN, GONE, WAITING, DRY, NO_ROD -> true; default -> false; };
        }

        /** Nothing about it is different enough to write down again. */
        boolean isMuch(Line o) {
            return job == o.job && trade == o.trade && special == o.special && status == o.status && java.util.Objects.equals(place, o.place) && dim.equals(o.dim) && Math.abs(wound - o.wound) < 0.05F && pos.distManhattan(o.pos) < 8 && name.equals(o.name) && at.equals(o.at);
        }

        public MutableComponent text() {
            MutableComponent line = Component.empty().append(name.copy().withStyle(ChatFormatting.WHITE)).append(" · ").append(called() == null ? Component.translatable("create_coglings.crew.no_job") : called()).append(" · ").append(state().text());
            if (!at.getString().isEmpty() && state() != CoglingStatus.UNWOUND) line.append(Component.literal(" (").append(at).append(")"));
            line.append(" · " + Math.round(100 * wound) + "% · ").append(Component.translatable("create_coglings.crew.at", pos.getX(), pos.getY(), pos.getZ()));
            if (!awake) line.append(" · ").append(Component.translatable("create_coglings.crew.asleep"));
            return line.withStyle(ChatFormatting.GRAY);
        }

        CompoundTag save(HolderLookup.Provider r) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", id);
            t.putString("Name", Component.Serializer.toJson(name, r));
            t.putInt("Job", job);
            if (Trade.byNumber(trade) instanceof Trade now) t.putString("Trade", now.id);
            if (specialty() != null) t.putString("Specialty", specialty().item.id);
            if (specialty() != null) t.putInt("Rank", special % 8);
            t.putInt("Status", status);
            if (!at.getString().isEmpty()) t.putString("At", Component.Serializer.toJson(at, r));
            t.putFloat("Wound", wound);
            t.putLong("Pos", pos.asLong());
            t.putString("Dim", dim.toString());
            t.putLong("Seen", seen);
            if (place != null) t.putLong("Place", place.asLong());
            return t;
        }

        @Nullable
        static Line load(CompoundTag t, HolderLookup.Provider r) {
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("Dim"));
            if (!t.hasUUID("Id") || dim == null) return null;
            Component name = null, at = null;
            try {
                name = Component.Serializer.fromJson(t.getString("Name"), r);
                at = t.contains("At") ? Component.Serializer.fromJson(t.getString("At"), r) : null;
            } catch (RuntimeException e) {
                // a name from a world that knew other things: it will write a new line soon enough
            }
            return new Line(t.getUUID("Id"), name == null ? Component.literal("?") : name, t.getInt("Job"), Trade.byId(t.getString("Trade")) instanceof Trade was ? was.ordinal() : -1, special(java.util.stream.Stream.of(Specialty.values()).filter(s -> s.item.id.equals(t.getString("Specialty"))).findFirst().orElse(null), Math.clamp(t.getInt("Rank"), 1, Training.RANKS)), t.getInt("Status"), at == null ? Component.empty() : at, t.getFloat("Wound"), BlockPos.of(t.getLong("Pos")), dim, t.getLong("Seen"), t.contains("Place") ? BlockPos.of(t.getLong("Place")) : null, false);
        }
    }

    /**
     * A Job Board as it was last seen.
     * @param have how many are at work now, of those the cards ask for at this time of the day
     * @param off whether a card waits for its shift
     * @param asked what the crew still needs, one bit for each upgrade
     */
    public record Place(BlockPos pos, ResourceLocation dim, String name, int have, int want, boolean off, long asked) {
        static final StreamCodec<RegistryFriendlyByteBuf, List<Place>> LIST = StreamCodec.<RegistryFriendlyByteBuf, Place>of((b, p) -> {
            b.writeBlockPos(p.pos);
            b.writeResourceLocation(p.dim);
            b.writeUtf(p.name);
            b.writeVarInt(p.have);
            b.writeVarInt(p.want);
            b.writeBoolean(p.off);
            b.writeLong(p.asked);
        }, b -> new Place(b.readBlockPos(), b.readResourceLocation(), b.readUtf(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readLong())).apply(ByteBufCodecs.list(MOST_PLACES));

        public MutableComponent title() { return name.isEmpty() ? Component.translatable("block.create_coglings.job_board") : Component.literal(name); }

        /** "2 of 3, needs a Tank Pack" */
        public MutableComponent state() {
            if (want == 0) return Component.translatable(off ? "create_coglings.place.off" : "create_coglings.place.paused");
            MutableComponent t = Component.translatable("create_coglings.place.hands", have, want);
            MutableComponent parts = Component.empty();
            int n = 0;
            for (net.coglings.Upgrade u : net.coglings.Upgrade.values()) if ((asked >> u.ordinal() & 1) != 0) parts.append(n++ == 0 ? "" : ", ").append(u.item().getDescription());
            return n == 0 ? t : Component.translatable("create_coglings.place.needs", t, parts);
        }
    }

    public static final int MOST_PLACES = 64;
    private final Map<UUID, List<Place>> places = new HashMap<>();

    /** From the board itself, every two seconds. Only what has changed is written. */
    public static void note(ServerLevel level, net.coglings.board.JobBoardBlockEntity b) {
        Place now = b.place();
        if (now == null || b.owner() == null) {
            drop(level, b);
            return;
        }
        Roster all = of(level.getServer());
        List<Place> mine = all.places.computeIfAbsent(b.owner(), o -> new ArrayList<>());
        if (mine.contains(now)) return;
        mine.removeIf(p -> p.pos.equals(now.pos) && p.dim.equals(now.dim));
        mine.add(now);
        all.setDirty();
    }

    /** Taken down, or without any cards. */
    public static void drop(ServerLevel level, net.coglings.board.JobBoardBlockEntity b) {
        Roster all = of(level.getServer());
        if (b.owner() != null && all.places.get(b.owner()) instanceof List<Place> mine && mine.removeIf(p -> p.pos.equals(b.getBlockPos()) && p.dim.equals(level.dimension().location()))) all.setDirty();
    }

    /** The workplaces of this player, by name. What is no longer there is forgotten on the way. */
    public static List<Place> places(MinecraftServer server, UUID owner) {
        Roster all = of(server);
        List<Place> mine = all.places.get(owner);
        if (mine == null) return List.of();
        if (mine.removeIf(p -> server.getLevel(key(p.dim)) instanceof ServerLevel l && l.isLoaded(p.pos) && !(l.getBlockEntity(p.pos) instanceof net.coglings.board.JobBoardBlockEntity))) all.setDirty();
        return mine.stream().sorted(Comparator.comparing((Place p) -> p.name.isEmpty()).thenComparing(Place::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Place::pos)).limit(MOST_PLACES).toList();
    }

    private final Map<UUID, Map<UUID, Line>> crews = new HashMap<>();

    private Roster() {}

    private static final SavedData.Factory<Roster> KIND = new SavedData.Factory<>(Roster::new, Roster::load);

    public static Roster of(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(KIND, NAME); }

    private static Roster load(CompoundTag t, HolderLookup.Provider r) {
        Roster all = new Roster();
        ListTag boards = t.getList("Places", 10);
        for (int i = 0; i < boards.size(); i++) {
            CompoundTag b = boards.getCompound(i);
            ResourceLocation dim = ResourceLocation.tryParse(b.getString("Dim"));
            if (dim != null && b.hasUUID("Owner")) all.places.computeIfAbsent(b.getUUID("Owner"), o -> new ArrayList<>()).add(new Place(BlockPos.of(b.getLong("Pos")), dim, b.getString("Name"), b.getInt("Have"), b.getInt("Want"), b.getBoolean("Off"), 0));
        }
        for (String owner : t.getAllKeys()) try {
            Map<UUID, Line> crew = new HashMap<>();
            ListTag l = t.getList(owner, 10);
            for (int i = 0; i < l.size(); i++) if (Line.load(l.getCompound(i), r) instanceof Line line) crew.put(line.id, line);
            if (!crew.isEmpty()) all.crews.put(UUID.fromString(owner), crew);
        } catch (IllegalArgumentException e) {
            // not an owner
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        crews.forEach((owner, crew) -> {
            ListTag l = new ListTag();
            for (Line line : crew.values()) l.add(line.save(r));
            t.put(owner.toString(), l);
        });
        ListTag boards = new ListTag();
        places.forEach((owner, mine) -> {
            for (Place p : mine) {
                CompoundTag b = new CompoundTag();
                b.putUUID("Owner", owner);
                b.putLong("Pos", p.pos.asLong());
                b.putString("Dim", p.dim.toString());
                b.putString("Name", p.name);
                b.putInt("Have", p.have);
                b.putInt("Want", p.want);
                b.putBoolean("Off", p.off);
                boards.add(b);
            }
        });
        t.put("Places", boards);
        return t;
    }

    /** Every few seconds, from the Cogling itself. Only what has changed is written. */
    static void note(Cogling c) {
        if (c.getOwnerUUID() == null || !(c.level() instanceof ServerLevel level)) return;
        Roster all = of(level.getServer());
        Line now = Line.of(c, false), old = all.crews.computeIfAbsent(c.getOwnerUUID(), o -> new HashMap<>()).get(c.getUUID());
        if (old != null && old.isMuch(now)) return;
        all.crews.get(c.getOwnerUUID()).put(c.getUUID(), now);
        all.setDirty();
    }

    /** Broken, or picked up. */
    static void forget(Cogling c) {
        if (c.getOwnerUUID() == null || !(c.level() instanceof ServerLevel level)) return;
        Roster all = of(level.getServer());
        Map<UUID, Line> crew = all.crews.get(c.getOwnerUUID());
        if (crew != null && crew.remove(c.getUUID()) != null) {
            if (crew.isEmpty()) all.crews.remove(c.getOwnerUUID());
            all.setDirty();
        }
    }

    /** Where it is awake, as it is now; otherwise as it was last seen. Those that need someone come first. */
    /** Lost in a crash or removed by a command: the place where it was last seen is awake all around, for a good while already, and it is not there. */
    private static boolean isGone(ServerLevel level, Line l) {
        if (level.getGameTime() - l.seen < 1200) return false;
        for (int dx = -48; dx <= 48; dx += 48) for (int dz = -48; dz <= 48; dz += 48) if (!level.isPositionEntityTicking(l.pos.offset(dx, 0, dz))) return false;
        return true;
    }

    public static List<Line> crew(MinecraftServer server, @Nullable UUID owner) {
        Roster all = of(server);
        List<Line> lines = new ArrayList<>();
        List<UUID> gone = new ArrayList<>();
        for (Map.Entry<UUID, Map<UUID, Line>> crew : all.crews.entrySet()) if (owner == null || owner.equals(crew.getKey())) for (Line l : crew.getValue().values()) {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, l.dim));
            Entity e = level == null ? null : level.getEntity(l.id);
            if (e == null && level != null && isGone(level, l)) gone.add(l.id);
            else lines.add(e instanceof Cogling c && c.isAlive() ? Line.of(c, true) : l);
        }
        if (!gone.isEmpty()) {
            for (Map<UUID, Line> crew : all.crews.values()) crew.keySet().removeAll(gone);
            all.setDirty();
        }
        lines.sort(Comparator.comparing((Line l) -> !l.needsHelp()).thenComparing(l -> l.name.getString(), String.CASE_INSENSITIVE_ORDER).thenComparing(Line::id));
        return lines;
    }

    /** Awake somewhere, and this player's own, or anyone's for an operator. */
    @Nullable
    public static Cogling find(ServerPlayer asks, UUID id) {
        for (ServerLevel level : asks.server.getAllLevels()) if (level.getEntity(id) instanceof Cogling c && c.isAlive() && (asks.getUUID().equals(c.getOwnerUUID()) || asks.hasPermissions(2))) return c;
        return null;
    }

    /** Whoever comes back hears which of the crew can't get on without them. */
    public static void greets(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        List<Line> stuck = crew(p.server, p.getUUID()).stream().filter(Line::needsHelp).toList();
        if (stuck.isEmpty()) return;
        MutableComponent names = Component.empty();
        for (int i = 0; i < Math.min(3, stuck.size()); i++) names.append(i == 0 ? "" : ", ").append(stuck.get(i).name.copy().withStyle(ChatFormatting.WHITE)).append(" (").append(stuck.get(i).state().text()).append(")");
        if (stuck.size() > 3) names.append(" ...");
        p.sendSystemMessage(Component.translatable(stuck.size() == 1 ? "create_coglings.crew.needs_you" : "create_coglings.crew.need_you", stuck.size(), names).withStyle(ChatFormatting.GOLD));
    }

    public static ResourceKey<Level> key(ResourceLocation dim) { return ResourceKey.create(Registries.DIMENSION, dim); }
}
