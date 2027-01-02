package net.coglings.board;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.card.Job;
import net.coglings.card.PunchCardItem;
import net.coglings.card.WorkCard;
import net.coglings.entity.Cogling;
import net.coglings.entity.Roster;
import net.createmod.catnip.lang.Lang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Work that belongs to a place. Cards are pinned here with a number of hands wanted for each, and any Cogling of the owner that stands around
 * nearby without a card takes one. It keeps a copy and the card stays pinned, so the next one can take over when it is sent elsewhere or breaks.
 * The board knows who works for it, and each of them asks now and then whether it still does: take the card down, and they are free again.
 */
public class JobBoardBlockEntity extends SmartBlockEntity implements MenuProvider, IHaveGoggleInformation, net.minecraft.world.Clearable {
    public static final int SLOTS = 6, MOST = 8;
    /** One that nobody has seen for this long has gone to sleep with its chunk, or is lost: someone else may have its place. */
    private static final int UNSEEN = 6000;

    final ItemStackHandler cards = new ItemStackHandler(SLOTS) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack s) { return refusal(s) == null; }
        @Override protected void onContentsChanged(int slot) {
            helpers.get(slot).clear();
            hands.get(slot).clear(); // another card is other work
            shift[slot] = 0;
            counted.values().removeIf(i -> i == slot);
            wanted[slot] = isOnlyKept(getStackInSlot(slot)) ? 0 : Math.max(wanted[slot], 1); // and a pause was meant for the last one
            changed();
        }
    };
    private final int[] wanted = new int[SLOTS];
    /** When each card is worked on: round the clock, by day or by night. */
    public static final int ALWAYS = 0, DAY = 1, NIGHT = 2;
    private final int[] shift = new int[SLOTS];
    /** Who is off shift now, and which card each of them comes back to. */
    private final Map<UUID, Integer> counted = new LinkedHashMap<>();
    /** What its owner calls this workplace; empty without a name. */
    private String name = "";
    public static final int LONGEST = 30;
    /** For each card, who took it and when each was last seen at it. */
    private final List<Map<UUID, Long>> hands = new ArrayList<>();
    /** Who does this card in the spare time that a Duty Roster leaves, as long as nobody has it for a job of its own. */
    private final List<Map<UUID, Long>> helpers = new ArrayList<>();
    /** What the other side knows of the above: only how many. */
    private final int[] taken = new int[SLOTS];
    @Nullable private UUID owner;
    /** Who turned out not to be up to a card, and until when that is held against it. Not saved: after a restart it may try again. */
    private final List<Map<UUID, Long>> misfits = new ArrayList<>();
    private final Map<UUID, Integer> strikes = new HashMap<>();
    private static final int MISFIT = 6000;

    final ContainerData data = new ContainerData() {
        @Override public int get(int i) { return i < SLOTS ? wanted[i] : i < 2 * SLOTS ? hands.get(i - SLOTS).size() : i < 3 * SLOTS ? shift[i - 2 * SLOTS] : helpers.get(i - 3 * SLOTS).size(); }
        @Override public void set(int i, int v) { if (i < SLOTS) wanted[i] = v; }
        @Override public int getCount() { return 4 * SLOTS; }
    };

    public JobBoardBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.JOB_BOARD_BE.get(), pos, state);
        for (int i = 0; i < SLOTS; i++) {
            wanted[i] = 1;
            hands.add(new LinkedHashMap<>());
            helpers.add(new LinkedHashMap<>());
            misfits.add(new HashMap<>());
        }
        setLazyTickRate(40);
    }

    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** Why this can't be pinned here, as the end of a language key; null if it can. */
    @Nullable
    public static String refusal(ItemStack s) {
        if (!(s.getItem() instanceof PunchCardItem)) return "not_a_card";
        WorkCard w = PunchCardItem.read(s);
        if (!w.hasWork()) return w.job() == Job.ROUTE ? "no_route" : "blank_card";
        if (w.lacks() != null) return "lacks_" + w.lacks().getSerializedName();
        return null;
    }

    /** Nobody can take this by themselves: a card for spare time has to be handed over, and a car or a ship needs someone who is led to it. The board still keeps such a card. */
    public static boolean isOnlyKept(ItemStack s) {
        if (s.isEmpty()) return false;
        WorkCard w = PunchCardItem.read(s);
        return w.isSpare() || w.isNight() || w.job() == Job.ROUTE && !w.isWalked();
    }

    /** Only Coglings painted this colour take cards here. Null: anyone of the owner's. */
    @Nullable private net.minecraft.world.item.DyeColor team;
    @Nullable public net.minecraft.world.item.DyeColor team() { return CoglingsConfig.get(CoglingsConfig.TEAMS) ? team : null; }

    public void setTeam(@Nullable net.minecraft.world.item.DyeColor c) {
        team = c;
        setChanged();
        sendData();
    }

    public void setOwner(@Nullable UUID id) { owner = id; }
    @Nullable public UUID owner() { return owner; }
    /** A board that nobody placed, from a Schematicannon or a command, belongs to whoever uses it first. */
    public void adopt(Player p) {
        if (owner != null) return;
        owner = p.getUUID();
        setChanged();
    }

    public boolean mayUse(Player p) { return !CoglingsConfig.get(CoglingsConfig.OWNER_ONLY) || net.coglings.entity.Cogling.isFriend(p.level(), owner, p); }

    /** The first free place, or -1. */
    public int pin(ItemStack card) {
        for (int i = 0; i < SLOTS; i++) if (cards.getStackInSlot(i).isEmpty()) {
            cards.setStackInSlot(i, card.copyWithCount(1));
            return i;
        }
        return -1;
    }

    public int pinned() {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) if (!cards.getStackInSlot(i).isEmpty()) n++;
        return n;
    }

    public void want(int slot, int more) {
        if (slot < 0 || slot >= SLOTS) return;
        int now = isOnlyKept(cards.getStackInSlot(slot)) ? 0 : Math.clamp(wanted[slot] + more, 0, MOST); // none: the card is only kept here
        if (now == wanted[slot]) return;
        wanted[slot] = now;
        review();
        changed();
    }

    public String name() { return name; }

    public void rename(String typed) {
        String n = net.coglings.entity.NamePacket.clean(typed);
        if (n.length() > LONGEST) n = n.substring(0, LONGEST).strip();
        if (n.equals(name)) return;
        name = n;
        setChanged();
        sendData();
    }

    /** Evening and morning come when beds can be used and can't any more, by the clock of the world, also where no sun shines. */
    public static boolean isNight(Level level) {
        long t = Math.floorMod(level.getDayTime(), 24000L);
        return t >= 12500 && t < 23500;
    }

    public int shift(int slot) { return shift[slot]; }
    public static boolean isOn(int shift, Level level) { return shift == ALWAYS || level == null || shift == NIGHT == isNight(level); }

    /** Round the clock, by day, by night, and round again. */
    public void turnShift(int slot) {
        if (slot < 0 || slot >= SLOTS || cards.getStackInSlot(slot).isEmpty() || isOnlyKept(cards.getStackInSlot(slot))) return;
        shift[slot] = (shift[slot] + 1) % 3;
        if (shift[slot] == ALWAYS) counted.values().removeIf(i -> i == slot);
        changed();
    }

    /** How many a card asks for at this time of the day. */
    private int needed(int slot) { return isOn(shift[slot], level) ? wanted[slot] : 0; }

    /** Whether this one still lends a hand here. */
    public boolean helps(UUID who) {
        for (Map<UUID, Long> m : helpers) if (m.containsKey(who)) return true;
        return false;
    }

    /** Whether this one is off shift and comes back. */
    public boolean countsOn(UUID who) { return counted.containsKey(who); }

    /** The end of the shift for this one. False if it is not one of those whose shift is over. */
    public boolean knocksOff(UUID who) {
        for (int i = 0; i < SLOTS; i++) if (!isOn(shift[i], level) && hands.get(i).remove(who) != null) {
            counted.put(who, i);
            changed();
            return true;
        }
        return false;
    }

    /** Whether this one still has a card of this board. */
    public boolean employs(UUID who) {
        for (Map<UUID, Long> m : hands) if (m.containsKey(who)) return true;
        return false;
    }

    /** It was sent elsewhere, picked up or broken: its place is free at once. */
    public static void release(Level level, BlockPos board, UUID who) {
        if (level.isLoaded(board) && level.getBlockEntity(board) instanceof JobBoardBlockEntity b) {
            boolean any = false;
            for (Map<UUID, Long> m : b.hands) any |= m.remove(who) != null;
            any |= b.counted.remove(who) != null;
            if (any) b.changed();
        }
    }

    /** It no longer does a card here in its spare time. */
    public static void letGo(Level level, BlockPos board, UUID who) {
        if (!level.isLoaded(board) || !(level.getBlockEntity(board) instanceof JobBoardBlockEntity b)) return;
        boolean any = false;
        for (Map<UUID, Long> m : b.helpers) any |= m.remove(who) != null;
        if (any) b.changed();
    }

    private void changed() {
        if (level == null || level.isClientSide) return;
        setChanged();
        BlockState s = getBlockState();
        if (s.hasProperty(JobBoardBlock.CARDS) && s.getValue(JobBoardBlock.CARDS) != pinned()) level.setBlockAndUpdate(worldPosition, s.setValue(JobBoardBlock.CARDS, pinned()));
        sendData();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!(level instanceof ServerLevel s)) return;
        boolean any = follow();
        any |= review();
        any |= recruit();
        Roster.note(s, this);
        if (any) changed();
    }

    /**
     * Keeps the pinned cards up to date when their marks have moved with a ship, as a Cogling does with its own copy.
     * Otherwise a board aboard would go on offering places that lie where the ship used to be. Written onto the card itself: a new card in the slot would send the crew away.
     */
    private boolean follow() {
        boolean any = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack card = cards.getStackInSlot(i);
            if (card.isEmpty()) continue;
            WorkCard old = PunchCardItem.read(card), now = old.follow(level);
            if (now == old) continue;
            PunchCardItem.write(card, now);
            any = true;
        }
        return any;
    }

    /** Strikes out whoever has left, and those who are too many since fewer were asked for. */
    private boolean review() {
        if (!(level instanceof ServerLevel s)) return false;
        boolean any = false;
        long now = s.getGameTime();
        for (int i = 0; i < SLOTS; i++) {
            Map<UUID, Long> m = hands.get(i);
            if (cards.getStackInSlot(i).isEmpty()) {
                any |= !m.isEmpty();
                m.clear();
                continue;
            }
            for (Iterator<Map.Entry<UUID, Long>> it = m.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Long> e = it.next();
                if (s.getEntity(e.getKey()) instanceof Cogling c) {
                    boolean unfit = c.status() == net.coglings.entity.CoglingStatus.UNFIT; // the card asks for something it hasn't got, and that shows only at work
                    if (!unfit) strikes.remove(e.getKey());
                    if (unfit && strikes.merge(e.getKey(), 1, Integer::sum) >= 3) {
                        strikes.remove(e.getKey());
                        misfits.get(i).put(e.getKey(), now + MISFIT); // somebody else gets the place; it may ask again later, with an upgrade perhaps
                        it.remove();
                        any = true;
                    } else if (c.isAlive() && worldPosition.equals(c.board())) {
                        e.setValue(now);
                        c.setOffDuty(!isOn(shift[i], level)); // it leaves by itself, once its arms are empty
                    }
                    else {
                        it.remove();
                        any = true;
                    }
                } else if (now - e.getValue() > UNSEEN || now < e.getValue()) {
                    it.remove();
                    any = true;
                }
            }
            while (m.size() > wanted[i]) { // the last to come is the first to go
                UUID last = null;
                for (UUID id : m.keySet()) last = id;
                m.remove(last);
                any = true;
            }
        }
        for (int i = 0; i < SLOTS; i++) {
            Map<UUID, Long> m = helpers.get(i);
            any |= m.entrySet().removeIf(e -> {
                if (!(s.getEntity(e.getKey()) instanceof Cogling c)) return now - e.getValue() > UNSEEN || now < e.getValue();
                e.setValue(now);
                return !worldPosition.equals(c.lentBy()) || c.party().isIn();
            });
            while (!m.isEmpty() && hands.get(i).size() + m.size() > Math.max(needed(i), 0)) { // somebody has it for a job now
                UUID last = null;
                for (UUID id : m.keySet()) last = id;
                m.remove(last);
                any = true;
            }
        }
        any |= counted.keySet().removeIf(id -> s.getEntity(id) instanceof Cogling c && !worldPosition.equals(c.offShift().board()));
        return any;
    }

    /** Those who are off shift and whose card is needed again: wherever they are, they come back first. */
    private boolean callBack(ServerLevel s, long now) {
        boolean any = false;
        for (Map.Entry<UUID, Integer> e : List.copyOf(counted.entrySet())) {
            int i = e.getValue();
            ItemStack card = cards.getStackInSlot(i);
            if (card.isEmpty() || hands.get(i).size() >= needed(i) || !(s.getEntity(e.getKey()) instanceof Cogling c) || !c.mayStart(worldPosition, true) || misfits.get(i).containsKey(e.getKey()) || !c.fits(PunchCardItem.read(card))) continue;
            hire(c, i, now);
            any = true;
        }
        return any;
    }

    private void hire(Cogling c, int slot, long now) {
        counted.remove(c.getUUID());
        c.hire(worldPosition, cards.getStackInSlot(slot));
        hands.get(slot).put(c.getUUID(), now);
    }

    /**
     * Hands a card to whoever of the owner's stands around nearby with nothing to do, the nearest first. Every card gets one hand before any gets a second,
     * so a small crew is spread over all of the cards. A board that nobody placed takes only Coglings that are nobody's.
     */
    private boolean recruit() {
        if (!(level instanceof ServerLevel s)) return false;
        boolean open = false;
        for (int i = 0; i < SLOTS; i++) open |= !cards.getStackInSlot(i).isEmpty() && hands.get(i).size() < needed(i);
        if (!open) return false;
        long now = s.getGameTime();
        boolean any = !counted.isEmpty() && callBack(s, now);
        int r = CoglingsConfig.get(CoglingsConfig.BOARD_RANGE);
        net.minecraft.world.item.DyeColor only = team();
        int paint = only == null ? 0 : Cogling.dyeColor(only);
        List<Cogling> free = s.getEntitiesOfClass(Cogling.class, new AABB(worldPosition).inflate(r, Math.min(r, 12), r), c -> (c.offShift().isOn() ? c.mayStart(worldPosition, false) : c.isFree()) && (only == null || c.paint() == paint) && java.util.Objects.equals(owner, c.getOwnerUUID()));
        if (free.isEmpty()) return any | borrow(s, now, r);
        free.sort(Comparator.<Cogling, Boolean>comparing(c -> c.offShift().isOn()).thenComparingDouble(c -> c.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5)));
        for (Map<UUID, Long> m : misfits) m.values().removeIf(until -> until <= now || until > now + MISFIT);
        WorkCard[] read = new WorkCard[SLOTS];
        boolean round = true;
        while (round && !free.isEmpty()) {
            round = false;
            for (int i = 0; i < SLOTS && !free.isEmpty(); i++) {
                ItemStack card = cards.getStackInSlot(i);
                if (card.isEmpty() || hands.get(i).size() >= needed(i)) continue;
                if (read[i] == null) read[i] = PunchCardItem.read(card);
                for (Iterator<Cogling> it = free.iterator(); it.hasNext(); ) {
                    Cogling c = it.next();
                    if (misfits.get(i).containsKey(c.getUUID()) || !c.fits(read[i])) continue;
                    it.remove();
                    hire(c, i, now);
                    any = round = true;
                    break;
                }
            }
        }
        return any | borrow(s, now, r);
    }

    /** What nobody free could take is offered to those with a Duty Roster, for their spare time. */
    private boolean borrow(ServerLevel s, long now, int r) {
        List<Cogling> spare = null;
        boolean any = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack card = cards.getStackInSlot(i);
            if (card.isEmpty() || hands.get(i).size() + helpers.get(i).size() >= needed(i)) continue;
            WorkCard w = PunchCardItem.read(card);
            if (spare == null) {
                net.minecraft.world.item.DyeColor only = team();
                spare = s.getEntitiesOfClass(Cogling.class, new AABB(worldPosition).inflate(r, Math.min(r, 12), r), c -> c.hasSpareTime() && (only == null || c.paint() == Cogling.dyeColor(only)) && java.util.Objects.equals(owner, c.getOwnerUUID()));
                spare.sort(Comparator.comparingDouble(c -> c.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5)));
            }
            for (Iterator<Cogling> it = spare.iterator(); it.hasNext() && hands.get(i).size() + helpers.get(i).size() < needed(i); ) {
                Cogling c = it.next();
                if (misfits.get(i).containsKey(c.getUUID()) || !c.mayLend(w)) continue;
                it.remove();
                c.lend(worldPosition, card);
                helpers.get(i).put(c.getUUID(), now);
                any = true;
            }
        }
        return any;
    }

    /** Moved with a ship or by a command: the copy has the cards, so nothing falls out of this one. */
    @Override
    public void clearContent() {
        for (int i = 0; i < SLOTS; i++) {
            cards.setStackInSlot(i, ItemStack.EMPTY);
            hands.get(i).clear();
            helpers.get(i).clear();
        }
    }

    /** Broken: the cards fall out, and nobody works for it any more. */
    void scatter() {
        if (level == null) return;
        if (level instanceof ServerLevel s) Roster.drop(s, this);
        counted.clear();
        for (int i = 0; i < SLOTS; i++) {
            net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), cards.getStackInSlot(i));
            hands.get(i).clear();
            helpers.get(i).clear();
        }
    }

    /** One line about this workplace for "My crew", or null if there is no work here. */
    @Nullable
    public Roster.Place place() {
        int have = 0, want = 0;
        boolean off = false;
        long asked = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack card = cards.getStackInSlot(i);
            if (card.isEmpty()) continue;
            int here = hands.get(i).size(), need = needed(i);
            have += Math.min(here, need);
            want += need;
            off |= wanted[i] > 0 && need == 0;
            if (here < need && net.coglings.card.Trade.part(PunchCardItem.read(card)) instanceof net.coglings.Upgrade u) asked |= 1L << u.ordinal();
        }
        return pinned() == 0 || level == null ? null : new Roster.Place(worldPosition, level.dimension().location(), name, have, want, off, asked);
    }

    public ItemStack card(int slot) { return cards.getStackInSlot(slot); }
    public int wanted(int slot) { return wanted[slot]; }
    public int taken(int slot) { return level != null && level.isClientSide ? taken[slot] : hands.get(slot).size(); }

    @Override
    protected void write(CompoundTag t, HolderLookup.Provider reg, boolean clientPacket) {
        super.write(t, reg, clientPacket);
        t.put("Cards", cards.serializeNBT(reg));
        t.putIntArray("Wanted", wanted);
        t.putIntArray("Shift", shift);
        if (!name.isEmpty()) t.putString("Name", name);
        if (team != null) t.putInt("Team", team.getId());
        if (clientPacket) {
            int[] n = new int[SLOTS];
            for (int i = 0; i < SLOTS; i++) n[i] = hands.get(i).size();
            t.putIntArray("Taken", n);
            return;
        }
        if (owner != null) t.putUUID("Owner", owner);
        ListTag all = new ListTag();
        for (int i = 0; i < SLOTS; i++) for (Map.Entry<UUID, Long> e : hands.get(i).entrySet()) {
            CompoundTag h = new CompoundTag();
            h.putInt("Card", i);
            h.putUUID("Id", e.getKey());
            h.putLong("Seen", e.getValue());
            all.add(h);
        }
        for (int i = 0; i < SLOTS; i++) for (Map.Entry<UUID, Long> e : helpers.get(i).entrySet()) {
            CompoundTag h = new CompoundTag();
            h.putInt("Card", i);
            h.putUUID("Id", e.getKey());
            h.putLong("Seen", e.getValue());
            h.putBoolean("Helps", true);
            all.add(h);
        }
        t.put("Hands", all);
        ListTag off = new ListTag();
        counted.forEach((id, i) -> {
            CompoundTag h = new CompoundTag();
            h.putInt("Card", i);
            h.putUUID("Id", id);
            off.add(h);
        });
        t.put("OffShift", off);
    }

    @Override
    protected void read(CompoundTag t, HolderLookup.Provider reg, boolean clientPacket) {
        super.read(t, reg, clientPacket);
        cards.deserializeNBT(reg, t.getCompound("Cards"));
        if (cards.getSlots() != SLOTS) cards.setSize(SLOTS);
        int[] w = t.getIntArray("Wanted");
        for (int i = 0; i < SLOTS; i++) wanted[i] = i < w.length ? Math.clamp(w[i], 0, MOST) : 1;
        int[] when = t.getIntArray("Shift");
        for (int i = 0; i < SLOTS; i++) shift[i] = i < when.length ? Math.clamp(when[i], 0, 2) : ALWAYS;
        name = t.getString("Name");
        team = t.contains("Team") ? net.minecraft.world.item.DyeColor.byId(t.getInt("Team")) : null;
        if (clientPacket) {
            int[] n = t.getIntArray("Taken");
            for (int i = 0; i < SLOTS; i++) taken[i] = i < n.length ? n[i] : 0;
            return;
        }
        owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
        counted.clear();
        ListTag off = t.getList("OffShift", 10);
        for (int i = 0; i < off.size(); i++) if (off.getCompound(i).hasUUID("Id")) counted.put(off.getCompound(i).getUUID("Id"), Math.clamp(off.getCompound(i).getInt("Card"), 0, SLOTS - 1));
        for (Map<UUID, Long> m : hands) m.clear();
        for (Map<UUID, Long> m : helpers) m.clear();
        ListTag all = t.getList("Hands", 10);
        for (int i = 0; i < all.size(); i++) {
            CompoundTag h = all.getCompound(i);
            int card = h.getInt("Card");
            if (card >= 0 && card < SLOTS && h.hasUUID("Id")) (h.getBoolean("Helps") ? helpers : hands).get(card).put(h.getUUID("Id"), h.getLong("Seen"));
        }
    }

    @Override public Component getDisplayName() { return name.isEmpty() ? Component.translatable("block.create_coglings.job_board") : Component.literal(name); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) { return new JobBoardMenu(id, inv, this); }

    @Override
    public boolean addToGoggleTooltip(List<Component> tip, boolean sneaking) {
        Lang.builder(Coglings.ID).add(name.isEmpty() ? Component.translatable("create_coglings.board.title") : Component.literal(name + ":")).style(ChatFormatting.WHITE).forGoggles(tip);
        if (team() != null) Lang.builder(Coglings.ID).add(Component.translatable("create_coglings.team.board_line", net.coglings.entity.CrewBell.name(team()))).style(ChatFormatting.GRAY).forGoggles(tip, 1);
        boolean any = false;
        for (int i = 0; i < SLOTS; i++) {
            if (cards.getStackInSlot(i).isEmpty()) continue;
            any = true;
            int have = taken(i);
            Lang.builder(Coglings.ID).add(PunchCardItem.label(cards.getStackInSlot(i)).withStyle(ChatFormatting.GRAY)).space()
                .add(wanted[i] > 0 && !isOn(shift[i], level) ? Component.translatable(shift[i] == DAY ? "create_coglings.board.back_by_day" : "create_coglings.board.back_by_night").withStyle(ChatFormatting.DARK_GRAY) : wanted[i] == 0 ? Component.translatable("create_coglings.board.kept").withStyle(ChatFormatting.DARK_GRAY)
                    : Component.translatable("create_coglings.board.hands", have, wanted[i]).withStyle(have >= wanted[i] ? ChatFormatting.GREEN : ChatFormatting.GOLD)).forGoggles(tip, 1);
        }
        if (!any) Lang.builder(Coglings.ID).translate("board.empty").style(ChatFormatting.GRAY).forGoggles(tip, 1);
        return true;
    }
}
