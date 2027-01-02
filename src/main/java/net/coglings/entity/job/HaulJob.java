package net.coglings.entity.job;

import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Upgrade;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Flow;
import net.coglings.entity.ItemPort;
import net.coglings.entity.Toss;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.coglings.order.Returns;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import javax.annotation.Nullable;

/** Moves items from the "take" blocks to the "deposit" blocks, one kind of item per trip. */
public class HaulJob extends WorkJob {
    private static final int SLOTS_PER_TICK = 32;
    private final List<WorkPoint> sources;
    private final FilterItemStack filter;
    private final Set<ItemKey> refused = new HashSet<>();
    private WorkPoint source;
    private ItemStack wanted = ItemStack.EMPTY;
    private int point, slot, sincePoint, rest;
    /** What goes into a Tank Pack. */
    private final Pouring pack;
    /** What is ordered from it to be made. */
    private final Crafting kit;
    private final Serving serving;
    private final Trader trader;
    /** A smelter's furnaces. */
    private final Furnaces tongs;
    private final Mitt mitt;
    private final Parcels parcels;
    private final Glider glider;
    private final Buyer buyer;
    private final Satchel satchel;
    /** A merchant with too little in its arms for a trade. */
    private boolean saving;
    /** With a Thermometer: what it carries isn't needed anywhere any more. */
    private boolean tooHot;

    public HaulJob(Cogling c, WorkCard card) {
        super(c, card);
        sources = card.points(PointMode.TAKE);
        filter = CardFilter.of(card);
        mixed = card.points().stream().map(WorkPoint::ship).distinct().count() > 1;
        pack = new Pouring(this, c, sources, deposits, filter);
        kit = new Crafting(this, c);
        serving = new Serving(this, c);
        trader = new Trader(c, this, deposits);
        brigade = new Brigade(c, this, card);
        tongs = new Furnaces(this, c, sources, deposits);
        mitt = new Mitt(this, c);
        parcels = new Parcels(this, c, sources);
        glider = new Glider(this, c);
        buyer = new Buyer(this, c, sources, deposits);
        satchel = new Satchel(this, c, sources, deposits);
    }

    @Override
    public void interrupt() {
        super.interrupt();
        source = null;
        refused.clear();
        sincePoint = slot = rest = throwing = 0;
        poured = false;
        aim = null;
        if (wish != null) Returns.release(c, wish);
        wish = null;
        pack.interrupt();
        serving.interrupt();
        trader.interrupt();
        tongs.interrupt();
        parcels.interrupt();
        glider.interrupt();
        buyer.interrupt();
        satchel.interrupt();
    }

    @Override
    public CoglingStatus tick() {
        if (throwing > 0) {
            throwing--;
            return CoglingStatus.WORKING;
        }
        if (buyer.isOn()) return buyer.tick();
        if (c.is(Specialty.FIRE_TONGS) && source == null && tongs.tick(allowed()) instanceof CoglingStatus s) return s;
        kit.isHere();
        if (serving.holds()) return serving.tick();
        if (c.isCarrying() && sender != null) return putAway();
        sender = null;
        if (kit.isBusy()) return kit.tick();
        if (glider.isFlying()) return glider.fly();
        if (parcels.isBusy()) return parcels.tick();
        if (c.isCarrying() && satchel.wantsMore(source)) {
            if (source == null) source = satchel.next(from);
            if (source != null) {
                wanted = satchel.found();
                return fetch();
            }
        }
        if (c.isCarrying()) {
            if (carriesMail()) return bringMail();
            if (c.is(Specialty.THERMOMETER) && (tooHot || c.tickCount % 10 == 0)) { // fuel that no fire needs goes back, or the wrong kind would be in its arms when one does
                int slot = -1;
                for (int i = 0; i < c.load().getContainerSize(); i++) if (!c.load().getItem(i).isEmpty()) {
                    slot = i;
                    if (findDeposit(c.load().getItem(i), null) == null) continue;
                    slot = -1;
                    break;
                }
                tooHot = slot >= 0;
                if (tooHot) return bringBack(slot, c.load().getItem(slot));
            }
            if (mitt.pass(heading(), null)) return CoglingStatus.WORKING;
            if (lacksPurse()) return CoglingStatus.UNFIT;
            CoglingStatus sold = trader.tick((net.minecraft.server.level.ServerLevel) c.level()); // with an emerald in its hand, villagers come before chests
            saving = trader.isSavingUp() && !c.isFull(); // too little for a trade: the goods stay in its arms and it goes back for more
            boolean holds = saving || trader.isWaiting();
            holdBack = holds ? trader::keeps : s -> false;
            if (holds) for (ItemStack s : c.load().getItems()) if (!s.isEmpty() && !trader.keeps(s)) return deliver(); // emeralds and the like don't wait
            if (sold != null) return sold;
            if (!saving) return dropOff() != null && brigade.pass(dropOff()) ? CoglingStatus.WORKING : deliver();
        } else {
            saving = false;
            if (lacksPurse()) return CoglingStatus.UNFIT;
        }
        if (pack.isBusy()) return pack.tick();
        if (source == null && !poured) { // items and fluid take turns; what is in a pack already goes out even when the lookout says stop
            poured = true;
            if (pack.begin(allowed())) {
                flows = true;
                return pack.tick();
            }
        }
        if (!allowed()) {
            source = null;
            if (rest-- <= 0) pause(20);
            return unreachableOr(CoglingStatus.WATCHING);
        }
        if (sources.isEmpty() || deposits.isEmpty() && !card.sorts()) return CoglingStatus.NOTHING;
        if (source == null && card.sorts() && !c.isCarrying()) {
            CoglingStatus s = fetchBack();
            if (s == null) s = parcels.tick();
            if (s == null) s = serving.tick();
            if (s == null) s = kit.tick();
            if (s != null) return s;
        }
        if (source == null) {
            if (rest > 0 && !saving && !c.isCarrying() && satchel.tidiesUp()) return satchel.putRight();
            if (rest-- > 0) return unreachableOr(needs != null ? CoglingStatus.UNFIT : stuck ? CoglingStatus.BLOCKED : CoglingStatus.NOTHING);
            if (!search()) {
                if (rest > 0 && !saving && !c.isCarrying() && satchel.tidiesUp()) return satchel.putRight();
                if (saving) c.setAt(Component.translatable("create_coglings.goggles.saving_up"));
                return c.status().isStationed() || saving ? CoglingStatus.NOTHING : c.status();
            }
        }
        CoglingStatus line = brigade.line(source, deposits);
        if (line != null) return line;
        return fetch();
    }

    /** Goes to the place it has chosen and takes from there what it wants, and with a satchel more. */
    private CoglingStatus fetch() {
        switch (reach(source)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { source = null; satchel.interrupt(); return unreachableOr(CoglingStatus.UNREACHABLE); }
            case ARRIVED -> { }
        }
        ItemPort port = c.port(source);
        boolean took = false;
        int most = port == null ? 0 : satchel.lots(wanted, spare(source, port, wanted), false);
        // leave behind what no deposit has room for, so nothing gets stuck in the Cogling's arms
        if (port != null && (findDeposit(wanted, source.pos()) != null || reader(wanted, source) != null)) for (int i = 0; i < port.slots() && Math.min(most, c.roomFor(wanted)) > 0; i++) {
            ItemStack seen = port.peek(i, Math.min(most, c.roomFor(wanted)));
            if (seen.isEmpty() || !ItemStack.isSameItemSameComponents(seen, wanted)) continue;
            ItemStack got = port.take(i, Math.min(most, c.roomFor(wanted)));
            if (got.isEmpty()) continue;
            most -= got.getCount();
            ItemStack over = c.pickUp(got);
            if (!over.isEmpty()) c.spawnAtLocation(over);
            took = true;
            from = source;
        }
        if (took) satchel.fill(source, port);
        else satchel.interrupt();
        if (took) {
            brigade.loaded();
            c.strapUp();
            trader.lookAgain();
            noRoom = false;
            rounds = 0;
            handle(source, wanted, true);
        }
        source = null;
        slot = sincePoint = 0;
        poured = false;
        return CoglingStatus.WORKING;
    }

    // ------------------------------------------------------------------------------------------------ bucket brigade

    private final Brigade brigade;
    Brigade brigade() { return brigade; }
    /** The place it is on its way to, to fetch something. */
    @Nullable WorkPoint source() { return source; }
    @Override protected int ownShare(int n) { return brigade.own(n); }

    /** Its load has gone to the other one, whose errand is its own now. */
    void turnBack(HaulJob other) {
        dropNothing();
        source = other.source;
        wanted = other.wanted;
        other.source = null;
        other.poured = false;
        other.throwing = Toss.TIME;
        throwing = Toss.TIME / 3;
        c.getNavigation().stop();
        other.c.getNavigation().stop();
    }

    // ------------------------------------------------------------------------------------------------ over the rail

    private static final int GAP_KNOWN = 20 * 60, AIM = 8, ASH = 8;
    /** Marks with no way to them, but within a throw, and until when that is taken for granted. */
    private final Map<BlockPos, Long> gaps = new HashMap<>();
    /** The marks are on more than one side: ship and shore, or two ships. */
    private final boolean mixed;
    private int throwing;

    /** Whether a ship that it serves lies at a berth of a yard. */
    public boolean isAtBerth() { return mixed && card.points().stream().anyMatch(p -> net.coglings.route.Yards.isServed(p.ship().orElse(null))); }

    @Override protected boolean isAcross(WorkPoint p) { return mixed && super.isAcross(p); }

    /** It never changes ships. What is on the other side is tossed over, or caught. */
    @Override
    protected Travel.Result reach(WorkPoint p) {
        int range = CoglingsConfig.TOSS.get();
        if (c.knows(Talent.GOOD_AIM) && p.mode() == PointMode.DEPOSIT && c.isCarrying() && c.travel().canToss(p.pos(), AIM)) return Travel.Result.ARRIVED;
        if (isAcross(p)) return c.travel().across(p.pos(), range);
        long now = c.level().getGameTime();
        if (gaps.getOrDefault(p.pos(), 0L) < now) {
            Travel.Result r = c.travel().to(p.pos());
            if (r != Travel.Result.FAILED) return r;
            gaps.put(p.pos(), now + GAP_KNOWN);
        }
        Travel.Result r = c.travel().across(p.pos(), range);
        if (r == Travel.Result.FAILED) gaps.remove(p.pos());
        return r;
    }

    @Override boolean walksTo(WorkPoint p) { return !isAcross(p) && gaps.getOrDefault(p.pos(), 0L) < c.level().getGameTime(); }

    @Override
    protected void handle(WorkPoint p, ItemStack what, boolean taken) {
        if (c.travel().inReach(p.pos())) super.handle(p, what, taken);
        else {
            c.toss(p.pos(), what, taken);
            throwing = isAtBerth() ? net.coglings.route.Yards.quick(Toss.TIME) : Toss.TIME; // one thing in the air at a time
        }
    }

    @Override
    protected CoglingStatus unreachableOr(CoglingStatus other) {
        if (mixed) for (WorkPoint p : card.points()) if (p.mode() != PointMode.WATCH && isAcross(p) && !usable(p.pos())) return CoglingStatus.AWAY;
        return super.unreachableOr(other);
    }

    private boolean penniless;

    /** A merchant without its emerald can't trade, and would only put the goods where the emeralds belong. */
    private boolean lacksPurse() {
        boolean was = penniless;
        penniless = card.trade() == net.coglings.card.Trade.MERCHANT && CoglingsConfig.TRADE.get() && !Trader.isPurse(c.tool());
        if (penniless) {
            c.getNavigation().stop();
            source = null;
            c.setAt(Component.translatable("create_coglings.goggles.needs", net.minecraft.world.item.Items.EMERALD.getDescription()));
        } else if (was) c.setAt(Component.empty());
        return penniless;
    }

    // ------------------------------------------------------------------------------------------------ what its specialty asks

    /** Could begin with something new. */
    boolean isFree() { return throwing == 0 && sender == null && wish == null && !kit.isBusy() && !serving.holds() && !pack.isBusy() && !glider.isFlying() && !parcels.isBusy(); }

    /** Something came flying into its arms. */
    void caught(int still) {
        source = null;
        slot = sincePoint = 0;
        forget();
        throwing = Math.max(throwing, still);
        trader.lookAgain();
        satchel.interrupt();
    }

    void threw(int still) {
        forget();
        throwing = Math.max(throwing, still);
        if (!c.isCarrying()) from = null;
    }

    /** Lets this through, and has a place for it. */
    boolean hasUseFor(ItemStack s) { return filter.test(c.level(), s) && findDeposit(s, null) != null; }
    boolean lets(ItemStack s) { return filter.test(c.level(), s); }
    /** A merchant who keeps everything in its place leaves in the chest what nobody would buy. */
    boolean isUnsold(ItemStack s) { return c.trade() == net.coglings.card.Trade.MERCHANT && c.knows(net.coglings.Talent.PUTS_RIGHT) && !trader.isAsked(s); }
    /** How many of this make one trade for a merchant. */
    int lot(ItemStack s) { return c.trade() == net.coglings.card.Trade.MERCHANT && Trader.isPurse(c.tool()) ? trader.lot(s) : 0; }
    boolean keepsForPost(WorkPoint p, ItemStack s) { return parcels.isFor(p, s); }

    /** Whether it delivers all of this to the same place. */
    boolean takesTo(WorkPoint goal, List<ItemStack> what) {
        if (!(card.pointAt(goal.pos()) instanceof WorkPoint p) || !deposits.contains(p) || !usable(p.pos())) return false;
        for (ItemStack s : what) if (!s.isEmpty() && !hasUseFor(s)) return false;
        return true;
    }

    boolean brings(List<ItemStack> what, ServerPlayer reader) {
        for (ItemStack s : what) if (!s.isEmpty() && reader(s, null) != reader) return false;
        return true;
    }

    @Override protected ItemStack open(WorkPoint at, ItemStack box) { return parcels.open(at, box); }

    @Override
    protected CoglingStatus deliver() { return glider.drops(heading()) ? CoglingStatus.WORKING : super.deliver(); }

    private boolean poured, flows, stuck;
    @Nullable private Upgrade needs;

    /** Then every source is asked again. */
    private void pause(int ticks) {
        rest = ticks;
        poured = false;
    }

    /** The part without which nothing on this card can be hauled. */
    @Nullable
    private Upgrade lacks() {
        boolean fluid = false;
        for (WorkPoint p : sources) if (usable(p.pos())) {
            if (c.port(p) != null) return null;
            fluid |= Flow.fluids(c.level(), p.pos(), p.side()) != null;
        }
        return fluid && !c.has(Upgrade.TANK) ? Upgrade.TANK : null;
    }

    /** Looks through a few slots per tick, so huge storages cost no more than small ones. True once a source was chosen. */
    private boolean search() {
        if (mixed && sincePoint == 0 && slot == 0) { // a ship at a berth of a yard comes first
            for (WorkPoint p : deposits) if (net.coglings.route.Yards.isDocked(p.ship().orElse(null))) startWith(p);
            for (int i = 0; i < sources.size(); i++) if (net.coglings.route.Yards.isDocked(sources.get(i).ship().orElse(null))) point = i;
        }
        for (int budget = SLOTS_PER_TICK; budget > 0; budget--) {
            if (sincePoint >= sources.size()) { // every source looked at: nothing to do for a second
                sincePoint = 0;
                List<ItemKey> kept = List.copyOf(refused);
                refused.clear();
                pause(flows ? 1 : 20);
                flows = false;
                stuck = pack.isStuck();
                needs = lacks();
                noRoom = !kept.isEmpty() && !tongs.isOn() && (noRoom || rounds++ % 5 == 0 && isNoRoom(kept));
                c.setAt(needs != null ? needs.needed() : noRoom ? Component.translatable("create_coglings.goggles.no_room", kept.get(0).stack().getHoverName()) : parcels.trouble() != null ? parcels.trouble() : Component.empty());
                return false;
            }
            WorkPoint p = sources.get(point % sources.size());
            ItemPort port = usable(p.pos()) ? c.port(p) : null;
            if (port == null || slot >= port.slots()) {
                nextPoint();
                continue;
            }
            ItemStack seen = port.peek(slot++, c.loadLimit());
            if (seen.isEmpty() || !filter.test(c.level(), seen) || parcels.isFor(p, seen) || isUnsold(seen)) continue;
            ItemKey key = new ItemKey(seen);
            if (refused.contains(key)) continue;
            if (p.amount() > 0) {
                budget -= 7;
                if (count(port, seen, p.amount() + 1) <= p.amount()) continue; // only from this place: another may have more of it
            }
            if (findDeposit(seen, p.pos()) == null && reader(seen, p) == null) {
                refused.add(key);
                budget -= 7; // asking every deposit is the expensive part
                continue;
            }
            source = p;
            wanted = c.knows(Talent.ODDS_AND_ENDS) ? poorest(p, port, seen) : seen.copy();
            refused.clear();
            nextPoint();
            sincePoint = 0;
            return true;
        }
        return false;
    }

    private int ash;

    /** What is left of a fire grows plants. The poorer the fuel, the more there is of it. */
    @Override
    protected void given(WorkPoint at, ItemStack fed, int n) {
        if (n <= 0 || !c.knows(Talent.ASHES) || fed.getBurnTime(null) <= 0 || !fed.getCraftingRemainingItem().isEmpty()) return;
        ash += n;
        if (ash < ASH) return;
        ItemStack over = c.pickUp(new ItemStack(Items.BONE_MEAL, ash / ASH));
        if (!over.isEmpty()) c.spawnAtLocation(over);
        ash %= ASH;
    }

    /** Of all that would burn there, what is of least use for it. */
    private ItemStack poorest(WorkPoint p, ItemPort port, ItemStack first) {
        ItemStack best = first;
        if (first.getBurnTime(null) > 0) for (int i = 0; i < port.slots(); i++) {
            ItemStack s = port.peek(i, c.loadLimit());
            if (!s.isEmpty() && s.getBurnTime(null) > 0 && s.getBurnTime(null) < best.getBurnTime(null) && filter.test(c.level(), s) && findDeposit(s, p.pos()) != null) best = s;
        }
        return best.copy();
    }

    /** At the end of a round: there would be something to bring, and it is only that everything is full. */
    private boolean noRoom;
    private int rounds;
    @Override public boolean lacksRoom() { return noRoom; }

    private boolean isNoRoom(List<ItemKey> kept) {
        for (ItemKey k : kept.subList(0, Math.min(4, kept.size()))) if (filled(k.stack())) return true;
        return isAllFull();
    }

    /** It doesn't go for every single piece that is used up, only when a quarter is gone. */
    @Override
    protected boolean wants(WorkPoint p, ItemPort port, ItemStack stack) {
        if (tongs.keeps(p) || c.is(Specialty.THERMOMETER) && !Heat.wants(c, deposits, p, stack)) return false;
        return isMissing(p, port, stack);
    }

    /** A stoker that knows which burner needs it goes there and nowhere else. */
    @Nullable
    @Override
    protected WorkPoint choose(ItemStack stack, boolean counts) {
        if (c.is(Specialty.FIRE_TONGS) && tongs.isOn() || c.is(Specialty.THERMOMETER)) return findDeposit(stack, null);
        return super.choose(stack, counts);
    }

    private static boolean isMissing(WorkPoint p, ItemPort port, ItemStack stack) { return p.amount() == 0 || 4 * (long) missing(p, port, stack) >= p.amount(); }

    /** How many it may take with it: what the place can do without, and no more than is missing where it goes. */
    int spare(WorkPoint from, ItemPort port, ItemStack what) {
        int most = c.roomFor(what), there = from.amount();
        if (there > 0) most = Math.min(most, count(port, what, there + most) - there);
        if (reader(what, from) != null) return most;
        long room = 0;
        boolean exact = c.is(Specialty.THERMOMETER);
        for (WorkPoint p : deposits) {
            if (!usable(p.pos()) || !(c.port(p) instanceof ItemPort to) || !accepts(to, what)) continue;
            if (exact && !wants(p, to, what)) continue;
            if (exact && Heat.isBurner(c.level(), p.pos())) { // takes one at a time
                room++;
                continue;
            }
            if (p.amount() == 0) return most;
            room += missing(p, to, what);
        }
        if (room == 0 && (Pouch.takes(this, what) || ScrapHatch.takes(this, what))) return most; // not into a chest
        return (int) Math.min(most, room);
    }

    // ------------------------------------------------------------------------------------------------ packages

    private static final int AWAY = 20 * 30;
    private static final double HAND = 2.6;
    /** Where the package in its arms was taken, and where its reader was when it set out for them. */
    @Nullable WorkPoint from;
    @Nullable private BlockPos aim;
    /** The ship its reader stands on. */
    @Nullable private UUID deck;
    int missed;

    /** Whoever a package is for, unless a marked container has that address. They come before any container without one. */
    @Nullable
    ServerPlayer reader(ItemStack box, @Nullable WorkPoint from) { return card.sorts() ? Mail.reader(c, box, from == null ? null : from.pos()) : null; }

    @Override protected boolean isForSomeone(ItemStack box) { return reader(box, from != null ? from : source) != null; }

    /** What it carries is a package that none of the marked containers wants. */
    private boolean carriesMail() {
        if (!card.sorts()) return false;
        ItemStack first = ItemStack.EMPTY;
        for (ItemStack s : c.load().getItems()) if (first.isEmpty()) first = s;
        if (!PackageItem.isPackage(first)) return false;
        if (first != judged || c.tickCount % 10 == 0) isMail = choose(first, false) == null; // reading all the signs takes a while
        judged = first;
        return isMail;
    }

    private ItemStack judged = ItemStack.EMPTY;
    private boolean isMail;

    /** After its reader, wherever they go. If they are away for good, or can't be got at, the package goes back to where it was. */
    private CoglingStatus bringMail() {
        int slot = satchel.first();
        ItemStack box = c.load().getItem(slot);
        ServerPlayer p = reader(box, from);
        if (p == null || missed > AWAY) return bringBack(slot, box);
        if (mitt.pass(null, p) || glider.flies(p, slot)) return CoglingStatus.WORKING;
        CoglingStatus s = glider.stepOut(p);
        if (s == null) s = after(p);
        if (s != null) return s;
        hand(p, slot, box);
        return CoglingStatus.WORKING;
    }

    /** Goes where a player is. Null as soon as it is near enough to hand something over, or to throw it: up on a ledge, or across a ditch. */
    @Nullable
    CoglingStatus after(ServerPlayer p) {
        c.setAt(p.getDisplayName());
        if (p.distanceToSqr(c) <= HAND * HAND && c.hasLineOfSight(p)) return null;
        if (p.onGround() || p.isInWater()) deck = Ships.under(p);
        if (!Objects.equals(deck, c.travel().side())) { // one of them is on a ship, and the other isn't
            if (p.onGround() || aim == null) aim = Ships.blockAt(p);
            if (c.travel().isAvoided(aim)) {
                missed++;
                return CoglingStatus.UNREACHABLE;
            }
            return switch (c.travel().across(aim, CoglingsConfig.TOSS.get())) {
                case MOVING -> CoglingStatus.WALKING;
                case ARRIVED -> null;
                case FAILED -> { missed++; yield CoglingStatus.WORKING; }
            };
        }
        BlockPos at = deck == null || p.onGround() || aim == null ? Ships.blockAt(p) : aim; // aboard, the ship's own coordinates are the ones to walk by
        for (int i = 0; i < 4 && !p.onGround() && c.level().getBlockState(at.below()).getCollisionShape(c.level(), at.below()).isEmpty(); i++) at = at.below(); // in the middle of a jump
        if (aim == null || aim.distSqr(at) > 2 * 2) aim = at;
        if (c.travel().isAvoided(aim)) {
            missed++;
            return CoglingStatus.UNREACHABLE;
        }
        switch (c.travel().to(aim)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case ARRIVED -> { // near, and yet not near enough
                missed++;
                aim = null;
            }
            case FAILED -> { if (c.travel().across(aim, CoglingsConfig.TOSS.get()) == Travel.Result.ARRIVED) return null; }
        }
        return CoglingStatus.WORKING;
    }

    /** The movement for it. */
    void give(ServerPlayer p, ItemStack shown) {
        if (p.distanceToSqr(c) <= HAND * HAND) c.act(p.blockPosition());
        else {
            c.toss(p.blockPosition(), shown, false);
            throwing = Toss.TIME;
        }
    }

    /** Done with whoever it was after. */
    void leave() {
        missed = 0;
        aim = null;
        c.setAt(Component.empty());
    }

    /** Takes orders at the tables on its card. */
    public boolean isSteward() { return serving.isOn(); }
    /** Has the tools and the benches to make things. */
    public boolean isCook() { return kit.isFitted(); }
    public Serving serving() { return serving; }

    private void hand(ServerPlayer p, int slot, ItemStack box) {
        ItemStack shown = box.copy();
        c.load().setItem(slot, ItemStack.EMPTY);
        c.loadChanged();
        give(p, shown);
        receive(p, box);
    }

    /** It is theirs now. */
    void receive(ServerPlayer p, ItemStack box) {
        net.coglings.order.Stocked.arrived(p, box.copy());
        if (!p.getInventory().add(box)) p.drop(box, false);
        p.displayClientMessage(Component.translatable("create_coglings.mail.here", c.getDisplayName()), true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 1.2F);
        c.service().add(card.job(), 1);
        c.award("postman");
        missed = 0;
        aim = null;
        if (!c.isCarrying()) from = null;
        c.setAt(Component.empty());
    }

    // ------------------------------------------------------------------------------------------------ back to the storage

    private static final int FULL = 200;
    /** What a player would like to have put away, while it is on its way to them. */
    @Nullable private Returns.Wish wish;
    /** Whose things it is taking to the storage, and for how long that has had no room for them. */
    @Nullable private String sender;
    private int stuffed, waited;

    /** A Packager with a package in it that nobody has fetched yet takes nothing in. */
    boolean holdsBox(WorkPoint p) { return c.level().getBlockEntity(p.pos()) instanceof PackagerBlockEntity b && (!b.heldBox.isEmpty() || b.animationTicks > 0); }

    /** Gets what a player sends back with an Order Pad. Null when nobody has anything for it. */
    @Nullable
    private CoglingStatus fetchBack() {
        if (wish == null) {
            if (c.tickCount % 10 != 0) return null;
            for (WorkPoint p : sources) {
                if (wish != null || !usable(p.pos()) || !(c.level().getBlockEntity(p.pos()) instanceof PackagerBlockEntity)) continue;
                net.coglings.order.Stocked.look(c, p.pos(), r -> Mail.isWithin(c, r, p.pos()) && !c.travel().isAvoided(Ships.blockAt(r)));
                wish = Returns.find(c, p.pos(), r -> Mail.isWithin(c, r, p.pos()) && !c.travel().isAvoided(Ships.blockAt(r)));
                if (wish != null) from = p;
            }
            missed = 0;
            if (wish == null) return null;
        }
        ServerPlayer p = Returns.player(c, wish);
        if (p == null || !Mail.isWithin(c, p, from.pos()) || missed > AWAY / 3 || !Returns.hold(c, wish)) {
            Returns.release(c, wish);
            wish = null;
            aim = null;
            missed = 0;
            c.setAt(Component.empty());
            return null;
        }
        CoglingStatus s = after(p);
        if (s != null) return s;
        ItemStack box = Returns.take(p, wish);
        Returns.release(c, wish);
        wish = null;
        aim = null;
        c.setAt(Component.empty());
        if (box.isEmpty()) return CoglingStatus.WORKING;
        sender = p.getGameProfile().getName();
        stuffed = waited = 0;
        if (p.distanceToSqr(c) <= HAND * HAND) c.act(p.blockPosition());
        else {
            c.toss(p.blockPosition(), box, true);
            throwing = Toss.TIME;
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 0.9F);
        ItemStack over = c.pickUp(box);
        if (!over.isEmpty()) c.spawnAtLocation(over);
        return CoglingStatus.WORKING;
    }

    /** What it has in its arms goes back to the storage. */
    void sendBack(String owner) {
        waited = 0;
        sender = owner;
        stuffed = 0;
    }

    /** To the Packager, which unpacks it. If there is no room for it, its owner gets it back like any other package. */
    private CoglingStatus putAway() {
        int slot = 0;
        while (c.load().getItem(slot).isEmpty()) slot++;
        ItemStack box = c.load().getItem(slot);
        boolean kitchen = sender.isEmpty(); // nobody in particular, so it waits until there is room
        Travel.Result r = from == null || !usable(from.pos()) || stuffed > FULL && !kitchen ? Travel.Result.FAILED : reach(from);
        if (r == Travel.Result.MOVING) return CoglingStatus.WALKING;
        if (kitchen && r == Travel.Result.FAILED) {
            if (from == null && !sources.isEmpty()) from = sources.get(0);
            return unreachableOr(CoglingStatus.UNREACHABLE);
        }
        if (r == Travel.Result.ARRIVED && kitchen && !(c.level().getBlockEntity(from.pos()) instanceof PackagerBlockEntity)) {
            if (!kit.unpack(from, slot)) return CoglingStatus.BLOCKED;
            handle(from, box, false);
            sender = null;
            from = null;
            return CoglingStatus.WORKING;
        }
        if (r == Travel.Result.ARRIVED) {
            if (!(c.port(from) instanceof ItemPort port) || !accepts(port, box)) { // it may only be busy with a package of its own
                if (!holdsBox(from) || ++waited > 1200) stuffed++; // one that is on its way out is not for it to wait out
                return CoglingStatus.BLOCKED;
            }
            c.load().setItem(slot, port.insert(box, false));
            c.loadChanged();
            handle(from, box, false);
            c.service().add(card.job(), 1);
            sender = null;
            from = null;
            return CoglingStatus.WORKING;
        }
        kit.noRoom();
        PackageItem.addAddress(box, sender);
        if (reader(box, from) instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("create_coglings.order.full").withStyle(net.minecraft.ChatFormatting.GOLD), true);
        sender = null;
        missed = 0;
        judged = ItemStack.EMPTY;
        return CoglingStatus.WORKING;
    }

    @Override
    public void save(CompoundTag t) {
        String back = kit.holds() ? kit.owner() : sender; // work that is broken off goes back where it came from
        if (back != null) t.putString("Sender", back);
        if (from != null) t.putInt("From", card.points().indexOf(from)); // not where it is: that may be on a ship
        kit.save(t);
        serving.save(t);
        if (ash > 0) t.putInt("Ash", ash);
    }

    @Override
    public void load(CompoundTag t) {
        sender = t.contains("Sender") ? t.getString("Sender") : null;
        int i = t.contains("From") ? t.getInt("From") : -1;
        from = i >= 0 && i < card.points().size() ? card.points().get(i) : null;
        kit.load(t);
        serving.load(t);
        ash = Math.clamp(t.getInt("Ash"), 0, ASH);
    }

    // ------------------------------------------------------------------------------------------------ in its spare time

    private static final int LISTEN = 4, LOOK_IN = 54;
    private int listen;

    /** An order from a pad or a table, a guest, a package to bring, or something to be put away. The shop stays open meanwhile. */
    @Override
    public boolean calls() {
        kit.isHere();
        if (super.calls()) return true;
        if (!card.sorts() || listen-- > 0) return false; // asked every five ticks
        listen = LISTEN - 1;
        return allowed() && (kit.isCalled() || serving.isCalled() || hasPost());
    }

    /** With a guest waiting it stays, even if there is nothing to do but wait for the cook. */
    @Override public boolean mayLeave() { return !serving.isAwaited(); }

    private boolean hasPost() {
        for (WorkPoint p : sources) if (usable(p.pos())) {
            boolean packs = c.level().getBlockEntity(p.pos()) instanceof PackagerBlockEntity;
            if (packs && Returns.find(c, p.pos(), r -> Mail.isWithin(c, r, p.pos()) && !c.travel().isAvoided(Ships.blockAt(r))) != null) return true;
            if (!packs && card.trade() != net.coglings.card.Trade.POSTIE || !(c.port(p) instanceof ItemPort port)) continue;
            for (int i = 0; i < Math.min(LOOK_IN, port.slots()); i++) {
                ItemStack box = port.peek(i, 1);
                if (PackageItem.isPackage(box) && filter.test(c.level(), box) && (reader(box, p) != null || findDeposit(box, p.pos()) != null)) return true;
            }
        }
        return false;
    }

    /** Somebody picks it up, or has other work for it. */
    @Override public void abandon() { kit.abandon(); }

    private CoglingStatus bringBack(int slot, ItemStack box) {
        aim = null;
        c.setAt(Component.empty());
        for (WorkPoint p : sources) {
            if (!usable(p.pos()) || from != null && !p.equals(from) && usable(from.pos()) && c.port(from) instanceof ItemPort old && accepts(old, box)) continue;
            if (!(c.port(p) instanceof ItemPort port) || !accepts(port, box)) continue;
            switch (reach(p)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { continue; }
                case ARRIVED -> { }
            }
            c.load().setItem(slot, port.insert(box, false));
            c.loadChanged();
            handle(p, box, false);
            missed = 0;
            if (!c.isCarrying()) from = null;
            pause(100); // or it would be off again at once, after someone it can't get to
            return CoglingStatus.WORKING;
        }
        if (missed > AWAY) missed = AWAY / 2; // nowhere to put it: then it may as well try again
        return CoglingStatus.BLOCKED;
    }

    @Override
    public boolean canDeliver() { return sender != null || kit.isBusy() || serving.holds() || carriesMail() || super.canDeliver(); }

    private void nextPoint() {
        point = (point + 1) % sources.size();
        slot = 0;
        sincePoint++;
    }

}
