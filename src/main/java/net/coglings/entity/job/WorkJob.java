package net.coglings.entity.job;

import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.card.Words;
import net.coglings.machine.Hatch;
import net.coglings.machine.Signals;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.entity.Travel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** What a Cogling does with its card. tick() runs on the server while it is wound, unpaused and not on its way to a dock. */
public abstract class WorkJob {
    protected final Cogling c;
    protected final WorkCard card;
    protected final List<WorkPoint> work, deposits;
    protected final List<WorkCard.Area> areas;
    /** What it waits for; null means it just works. */
    @Nullable protected final WorkPoint lookout;
    private int seen = -1;
    private WorkPoint dropOff;
    private int nextDeposit, retryIn;
    /** What it carries goes in there, however much there is already. */
    private boolean tooMany;

    protected WorkJob(Cogling c, WorkCard card) { this(c, card, PointMode.DEPOSIT); }

    protected WorkJob(Cogling c, WorkCard card, PointMode to) { this(c, card, to, card.points(PointMode.WORK), card.job().hasArea() ? card.areas() : List.of()); }

    /** With other places to work at than those on its card. */
    protected WorkJob(Cogling c, WorkCard card, PointMode to, List<WorkPoint> work, List<WorkCard.Area> areas) {
        this.c = c;
        this.card = card;
        this.work = work;
        this.deposits = card.points(to);
        this.areas = areas;
        this.lookout = card.lookout();
        this.arm = new Slinger(this, c);
    }

    public static WorkJob create(Cogling c, WorkCard card) {
        return switch (card.job()) {
            case HAUL -> new HaulJob(c, card);
            case CRANK -> new CrankJob(c, card);
            case HARVEST -> new HarvestJob(c, card);
            case GATHER -> new GatherJob(c, card);
            case OPERATE -> new OperateJob(c, card);
            case MAINTAIN -> card.trade() == net.coglings.card.Trade.YARDMASTER ? new YardJob(c, card) : card.trade() == net.coglings.card.Trade.WRECKER ? new WreckJob(c, card) : new MaintainJob(c, card);
            case GUARD -> new GuardJob(c, card);
            case HERD -> new HerdJob(c, card);
            case FISH -> new FishJob(c, card);
            case ROUTE -> card.trade() == net.coglings.card.Trade.PAVER ? new PaveJob(c, card) : !card.points(PointMode.WORK).isEmpty() ? new PilotJob(c, card) : card.isWalked() ? new WalkJob(c, card) : new DriveJob(c, card);
        };
    }

    public abstract CoglingStatus tick();

    /** Every tick while the Cogling is awake, also when something else keeps it from working. */
    public void observe() {
        if (lookout != null && c.tickCount % 5 == 0) seen = sight(lookout);
    }

    /** The signal there, or -1 if it can't be seen from here. */
    protected int sight(WorkPoint p) {
        return ticking(p.pos()) && c.inWorkRange(p.pos()) && p.isHere(c.level()) ? Signals.read(c.level(), p.pos(), p.side()) : -1;
    }

    protected boolean says(WorkPoint p, int signal) { return signal >= 0 && signal >= card.threshold() != p.isInverted(); }

    /** Whether the lookout lets it begin something new. What it has begun is finished either way. */
    protected boolean allowed() { return lookout == null || says(lookout, seen); }

    /** False while it can't let go of its work, not even for a dock or the bell: a ship under way has to be stopped first. */
    public boolean isAtRest() { return true; }

    /** It is about to be picked up, whatever it is in the middle of. */
    public void abandon() {}

    /** It is picked up or broken: what it has about it apart from its armful goes into its arms, or to the ground if they are full. */
    public void spill() {}

    /** There is something to do on this card, as far as that can be told without working on it: someone at a spare-time job drops it at once. */
    public boolean calls() {
        boolean now = lookout != null && allowed(), news = now && !wasAllowed;
        wasAllowed &= now;
        return news;
    }

    /** The signal was already there when it last let go of its work. */
    private boolean wasAllowed;

    /** Whether someone with nothing to do may see to a spare-time job. */
    public boolean mayLeave() { return true; }

    /** How much it can carry for what it is doing just now, if that is more than usual. */
    public int loadLimit() { return 0; }

    /** True in a tick in which it drives. */
    public boolean steers() { return false; }

    /** Whether it should have all the winding it can get before it goes on. */
    public boolean wantsFull() { return false; }

    /** Whether now is the time to fill its Winding Pack at a dock. */
    public boolean wantsPack() { return false; }

    /** What it has to know after a restart, or after its card was only brought up to date. */
    /** For a Clipboard held out to it: what its work still takes, as the list a Schematicannon writes. Null when it has no such list. */
    @javax.annotation.Nullable public net.minecraft.world.item.ItemStack checklist() { return null; }
    public void save(CompoundTag t) {}
    public void load(CompoundTag t) {}

    /** Called when the job is interrupted (dock trip, pause, pickup) or replaced. */
    public void interrupt() {
        dropOff = sent = null;
        wasAllowed = lookout != null && allowed();
    }

    protected boolean usable(BlockPos pos) {
        return !c.travel().isAvoided(pos) && ticking(pos) && c.inWorkRange(pos) && c.isWhereMarked(pos);
    }

    /** Loaded is not enough: at the edge of the loaded area a Cogling would freeze, and asking about neighbours would load more chunks. */
    protected boolean ticking(BlockPos pos) {
        return c.level() instanceof ServerLevel s && s.isPositionEntityTicking(pos);
    }

    /** Whether a Magnet Coil may take this from the ground for it. Where it can be put is asked afterwards. */
    boolean draws(net.minecraft.world.entity.Entity lying) { return false; }
    /** So many items came in that way. */
    void drew(int items) {}

    /** An item and its components, whatever the count. */
    protected record ItemKey(ItemStack stack) {
        @Override public boolean equals(Object o) { return o instanceof ItemKey k && ItemStack.isSameItemSameComponents(stack, k.stack); }
        @Override public int hashCode() { return ItemStack.hashItemAndComponents(stack); }
    }

    /** For goggles: what it keeps an eye on, in words. */
    public Component sees() {
        return lookout == null || seen < 0 ? Component.empty() : Component.translatable("create_coglings.goggles.signal", Words.name(c.level(), lookout), seen);
    }

    /** In a field or a wood the marked block itself comes and goes. */
    private boolean isGone(WorkPoint p) {
        return !(p.mode() == PointMode.WORK && card.job().hasArea()) && p.block().isPresent() && ticking(p.pos()) && (c.level().getBlockState(p.pos()).isAir() || Hatch.isBare(c.level(), p.pos()));
    }

    /** The first mark that is away, gone or out of reach, in the order of unreachableOr. */
    @Nullable
    public WorkPoint trouble() {
        for (WorkPoint p : card.points()) if (!p.isHere(c.level())) return p;
        for (WorkPoint p : card.points()) if (isGone(p)) return p;
        for (WorkPoint p : card.points()) if (c.travel().isAvoided(p.pos()) || !c.inWorkRange(p.pos())) return p;
        return null;
    }

    /** On its way to a mark, near enough to put something in or take something out. */
    /** Has left its seat to bring or get something, and doesn't want to be sat down again yet. */
    public boolean isUp() { return false; }

    protected Travel.Result reach(WorkPoint p) { return c.travel().to(p.pos()); }

    /** The movement that goes with it. */
    protected void handle(WorkPoint p, ItemStack what, boolean taken) { c.act(p.pos()); }

    /** On another ship than the Cogling, or it is aboard and the mark ashore. */
    protected boolean isAcross(WorkPoint p) { return !Objects.equals(p.ship().orElse(null), c.travel().side()); }

    protected CoglingStatus unreachableOr(CoglingStatus other) {
        boolean gone = false;
        for (WorkPoint p : card.points()) gone |= !p.isHere(c.level());
        if (gone) return CoglingStatus.ADRIFT;
        for (WorkPoint p : card.points()) if (isGone(p)) return CoglingStatus.GONE;
        for (WorkPoint p : card.points()) if (c.travel().isAvoided(p.pos()) || !c.inWorkRange(p.pos())) return CoglingStatus.UNREACHABLE;
        return other;
    }

    /** Whether it is worth a way to bring this there. */
    protected boolean wants(WorkPoint p, ItemPort port, ItemStack stack) { return true; }

    /** Begins with this one of its deposits. */
    protected void startWith(WorkPoint p) { nextDeposit = Math.max(0, deposits.indexOf(p)); }

    /** A deposit that would accept at least part of the stack right now, starting after the one used last. Any of them when an Ender Pouch or a Scrap Hatch would take it. */
    protected WorkPoint findDeposit(ItemStack stack, BlockPos except) {
        BlockPos place = except == null ? null : Hatch.place(c.level(), except);
        ItemPort from = except != null && card.pointAt(except) instanceof WorkPoint s ? c.port(s) : null; // two marks on one storage, say a hatch and the chest behind it, are one place
        for (int i = 0; i < deposits.size(); i++) {
            WorkPoint p = deposits.get((nextDeposit + i) % deposits.size());
            if (p.pos().equals(except) || !usable(p.pos()) || Hatch.place(c.level(), p.pos()).equals(place)) continue;
            ItemPort port = c.port(p);
            if (port != null && (from == null || !port.store().equals(from.store())) && accepts(port, stack) && wants(p, port, stack) && mail(p, stack) >= 0) return p;
        }
        if (!deposits.isEmpty() && (Pouch.takes(this, stack) || ScrapHatch.takes(this, stack))) return deposits.get(0);
        return null;
    }

    /** What it brings is only to be put away somewhere: it gathers things, or is a hauler who takes whatever there is. Not for whoever needs just this for its work, or keeps so many of something in stock. */
    public boolean onlyGathers() {
        net.coglings.card.Job j = card.job();
        boolean gathers = switch (j) { case GATHER, HARVEST, HERD, FISH -> true; case HAUL -> c.trade() == net.coglings.card.Trade.HAULER && !card.sorts(); default -> false; };
        if (gathers) for (WorkPoint p : deposits) if (p.amount() > 0) return false;
        return gathers && !deposits.isEmpty();
    }

    public boolean hasPlaceFor(ItemStack s) { return findDeposit(s, null) != null; }

    /** When it last stood at a chest and waited for what is in its Belly Furnace. */
    private int atFire = -100;
    public boolean waitsForFire() { return c.tickCount - atFire < 20; }

    /** How many more of this a marked place should get: what is missing to the amount on its mark, or any number if it has none. */
    protected static int missing(WorkPoint p, ItemPort port, ItemStack stack) { return p.amount() == 0 ? Integer.MAX_VALUE : Math.max(0, p.amount() - count(port, stack, p.amount())); }

    /** How many of an item are in there, but no more than it needs to know. */
    protected static int count(ItemPort port, ItemStack stack, int enough) {
        int n = 0;
        for (int i = 0; i < port.slots() && n < enough; i++) {
            ItemStack s = port.look(i);
            if (ItemStack.isSameItemSameComponents(s, stack)) n += s.getCount();
        }
        return Math.min(n, enough);
    }

    /** On a card that sorts, packages go by their address: 1 where it is this one, -1 where it is not, 0 where there is none. */
    private int mail(WorkPoint p, ItemStack stack) {
        if (!card.sorts() || !com.simibubi.create.content.logistics.box.PackageItem.isPackage(stack)) return 0;
        int fits = Mail.fits(c.level(), p.pos(), stack);
        return fits == 0 && isForSomeone(stack) ? -1 : fits;
    }

    /** A package for a player who is here, and whom it can bring it to. */
    protected boolean isForSomeone(ItemStack box) { return false; }

    /** Whether each kind of thing goes where there is some of it already. */
    protected boolean sorts() { return card.sorts(); }
    /** Of so many delivered: how many count as its own work. */
    protected int ownShare(int n) { return n; }
    /** Where it is bringing what it carries. */
    @Nullable protected WorkPoint dropOff() { return dropOff; }
    void dropNothing() { dropOff = null; }

    /** Where it has to go with what it carries, whatever else would take it. */
    @Nullable WorkPoint sent;

    /** Where it is going with what it carries, if it has chosen already. */
    @Nullable WorkPoint heading() { return dropOff != null && usable(dropOff.pos()) ? dropOff : null; }

    /** It has something else in its arms now. */
    void forget() { dropOff = sent = null; }

    /** For a parcel that is opened where it is delivered: what doesn't fit, or all of it if it stays closed. */
    protected ItemStack open(WorkPoint at, ItemStack box) { return box; }

    private final Slinger arm;
    /** Whether the way it is on leads right up to this place, and not only to where it can toss something over. */
    boolean walksTo(WorkPoint p) { return true; }

    private double way(WorkPoint p) { return c.distanceToSqr(net.coglings.ships.Ships.centre(c.level(), p.pos())); }

    @Nullable
    private WorkPoint nearest(ItemStack stack, boolean counts) {
        WorkPoint best = null;
        for (WorkPoint p : deposits) if (usable(p.pos()) && c.port(p) instanceof ItemPort port && accepts(port, stack) && !(counts && missing(p, port, stack) == 0) && (best == null || way(p) < way(best))) best = p;
        return best;
    }

    /** Where to bring what it carries. On a card that sorts: where there is some of it, then into something empty, then wherever there is room. */
    @Nullable
    protected WorkPoint choose(ItemStack stack, boolean counts) {
        WorkPoint same = null, empty = null, other = null;
        if (sent != null && usable(sent.pos()) && c.port(sent) instanceof ItemPort port && accepts(port, stack)) return sent;
        if (c.knows(net.coglings.Talent.SHORT_WAY) && !sorts()) return nearest(stack, counts);
        boolean box = com.simibubi.create.content.logistics.box.PackageItem.isPackage(stack); // the right address may be on the last of them
        for (int i = 0; i < deposits.size(); i++) {
            WorkPoint p = deposits.get((nextDeposit + i) % deposits.size());
            ItemPort port = usable(p.pos()) ? c.port(p) : null;
            if (port == null || !accepts(port, stack) || counts && missing(p, port, stack) == 0) continue;
            if (!sorts()) return p;
            int mail = mail(p, stack);
            if (mail > 0) return p;
            if (mail < 0) continue;
            boolean bare = true;
            for (int k = 0; k < port.slots(); k++) {
                ItemStack s = port.look(k);
                if (s.is(stack.getItem()) && same == null) same = p;
                bare &= s.isEmpty();
            }
            if (same != null && !box) return same;
            if (bare && empty == null) empty = p;
            if (other == null) other = p;
        }
        return same != null ? same : empty != null ? empty : other;
    }

    protected static boolean accepts(ItemPort port, ItemStack stack) {
        ItemStack rest = port.insert(stack, true);
        return rest.getCount() < stack.getCount() || !ItemStack.isSameItemSameComponents(rest, stack);
    }

    /** Whether what it carries can go anywhere. A deposit that is out of sight gets the benefit of the doubt. */
    public boolean canDeliver() {
        for (WorkPoint p : deposits) if (!usable(p.pos())) return true;
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty() && choose(s, false) == null && !filled(s) && !ScrapHatch.takes(this, s)) return false;
        return true;
    }

    /** Some deposit holds this kind already: it is only full at the moment. */
    protected boolean filled(ItemStack stack) {
        for (WorkPoint p : deposits) {
            ItemPort port = p.amount() > 0 ? null : c.port(p); // there is enough in it, and that is as it should be
            if (port != null) for (int i = 0; i < port.slots(); i++) if (ItemStack.isSameItemSameComponents(port.peek(i, 1), stack)) return true;
        }
        return false;
    }

    /** Not one free slot in any deposit. */
    protected boolean isAllFull() {
        for (WorkPoint p : deposits) {
            ItemPort port = usable(p.pos()) && p.amount() == 0 ? c.port(p) : null;
            if (port == null || port.slots() == 0) return false;
            for (int i = 0; i < port.slots(); i++) {
                ItemStack s = port.peek(i, 64);
                if (s.isEmpty() || port.slots() < 5 && s.getCount() < s.getMaxStackSize()) return false; // what a machine has in its one slot may just be the wrong thing
            }
        }
        return true;
    }

    /** It looks as if there were nothing to do, but there is only no room for what there is. */
    public boolean lacksRoom() { return false; }

    /** Carries everything in the Cogling's arms to the deposits. */
    /** What stays in its arms when the rest is delivered: a merchant's goods while it saves up for a trade. */
    protected java.util.function.Predicate<ItemStack> holdBack = s -> false;

    /** So many of this went in there. */
    protected void given(WorkPoint at, ItemStack what, int n) {}

    protected CoglingStatus deliver() {
        if (!(this instanceof HaulJob) && Mitt.passOn(this)) return CoglingStatus.WORKING;
        boolean smelts = c.firebox().isBusy(this);
        if (smelts && c.load().getItems().stream().anyMatch(s -> !s.isEmpty() && Pouch.takes(this, s))) { // it goes away from here
            atFire = c.tickCount;
            c.firebox().waits();
            return CoglingStatus.WORKING;
        }
        if (!smelts && Pouch.sends(this)) {
            if (!c.isCarrying()) dropOff = sent = null;
            return CoglingStatus.WORKING;
        }
        if (dropOff == null || !usable(dropOff.pos())) {
            if (retryIn-- > 0) return unreachableOr(CoglingStatus.BLOCKED);
            dropOff = null;
            // a place that has enough by now takes it all the same when there is no other: better a few too many than a Cogling with its arms full for good
            boolean shortest = c.knows(net.coglings.Talent.SHORT_WAY);
            for (boolean counts : new boolean[]{true, false}) if (dropOff == null) for (ItemStack s : c.load().getItems()) if (!s.isEmpty() && (dropOff == null || shortest) && !holdBack.test(s)) {
                WorkPoint p = choose(s, counts);
                if (p == null || dropOff != null && way(p) >= way(dropOff)) continue;
                dropOff = p;
                tooMany = !counts;
            }
            if (dropOff == null && (smelts || ScrapHatch.burns(this))) return CoglingStatus.WORKING;
            if (dropOff == null) {
                retryIn = 20;
                return unreachableOr(CoglingStatus.BLOCKED);
            }
        }
        boolean far = arm.throwsTo(dropOff);
        if (!far) switch (reach(dropOff)) {
            case MOVING -> {
                if (walksTo(dropOff)) arm.walks(dropOff);
                return CoglingStatus.WALKING;
            }
            case FAILED -> {
                if (!(far = arm.throwsAnyway(dropOff))) {
                    dropOff = null;
                    return unreachableOr(CoglingStatus.UNREACHABLE);
                }
            }
            case ARRIVED -> { }
        }
        if (smelts) {
            atFire = c.tickCount;
            c.firebox().waits();
            return CoglingStatus.WORKING;
        }
        int atOnce = far ? Slinger.LOAD : Integer.MAX_VALUE;
        ItemPort port = c.port(dropOff);
        boolean moved = false;
        ItemStack gave = ItemStack.EMPTY;
        int before = c.carried();
        if (port != null) Press.at(this, dropOff, port);
        if (port != null) for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty() || holdBack.test(s) || far && !gave.isEmpty() && !ItemStack.isSameItemSameComponents(gave, s) || !accepts(port, s)) continue;
            int most = Math.min(atOnce, tooMany ? s.getCount() : Math.min(s.getCount(), missing(dropOff, port, s)));
            if (most == 0 || sorts() && !dropOff.equals(choose(s, !tooMany))) continue;
            if (gave.isEmpty()) gave = s.copy();
            ItemStack closed = open(dropOff, s);
            if (closed.isEmpty() || closed != s) {
                moved = true;
                c.load().setItem(i, s = closed);
                if (s.isEmpty() || !accepts(port, s)) continue;
                most = s.getCount();
            }
            ItemStack kept = s.copyWithCount(s.getCount() - most);
            ItemStack rest = port.insert(s.copyWithCount(most), back -> { // something that can be put away is, the rest is litter anyway
                ItemStack over = findDeposit(back, null) != null ? c.pickUp(back) : back;
                if (!over.isEmpty()) c.spawnAtLocation(over);
            });
            if (far) atOnce -= most - Math.min(most, rest.getCount());
            moved |= rest.getCount() != most || !ItemStack.isSameItemSameComponents(rest, s);
            // an empty bucket from a Blaze Burner, say: with nowhere to put it, it would block the job for good.
            // The same for what a machine hands back in exchange, as a cannon does with its empty ammo container
            boolean swapped = port instanceof ItemPort.Arm && !ItemStack.isSameItemSameComponents(rest, s);
            if (!rest.isEmpty() && (swapped || !ItemStack.isSameItem(rest, s)) && findDeposit(rest, null) == null) {
                c.spawnAtLocation(rest);
                rest = ItemStack.EMPTY;
            }
            if (rest.isEmpty()) rest = kept;
            else if (ItemStack.isSameItemSameComponents(rest, kept)) rest.grow(kept.getCount());
            else if (!kept.isEmpty()) { // something else came back for a part of it
                ItemStack over = c.pickUp(rest);
                if (!over.isEmpty()) c.spawnAtLocation(over);
                rest = kept;
            }
            c.load().setItem(i, rest);
        }
        c.loadChanged();
        if (moved && far) arm.fling(dropOff, gave);
        else if (moved) handle(dropOff, gave, false);
        if (card.job() == net.coglings.card.Job.HAUL) c.service().add(card.job(), ownShare(before - c.carried()));
        if (moved) given(dropOff, gave, before - c.carried());
        if (moved && far && hasMoreFor(dropOff, port)) return CoglingStatus.WORKING;
        nextDeposit = (deposits.indexOf(dropOff) + 1) % deposits.size();
        dropOff = sent = null;
        return CoglingStatus.WORKING;
    }

    /** One throw is not all of it. */
    private boolean hasMoreFor(WorkPoint p, ItemPort port) {
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty() && !holdBack.test(s) && accepts(port, s) && (tooMany || missing(p, port, s) > 0) && (!sorts() || p.equals(choose(s, !tooMany)))) return true;
        return false;
    }
}
