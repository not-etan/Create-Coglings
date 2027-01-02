package net.coglings.entity.job;

import com.simibubi.create.content.logistics.box.PackageEntity;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Picks up dropped items around the marked blocks and puts them away. */
public class GatherJob extends WorkJob {
    private final FilterItemStack filter;
    private Entity item;
    private boolean delivering;
    private int rest, fails;
    /** With a Precision Magnet Coil: how often it has gone closer to see what it came for, and ticks that it has waited for that to come flying. */
    private int closer, waits;
    private final Gleaner gleaner;
    private final Bundler bundler;
    /** How far around a chest it looks, for someone whose job has no area. */
    private static final int AROUND = 4;

    public GatherJob(Cogling c, WorkCard card) { this(c, card, PointMode.DEPOSIT); }

    private GatherJob(Cogling c, WorkCard card, PointMode to) {
        super(c, card, to);
        filter = CardFilter.of(card);
        gleaner = new Gleaner(c, this);
        bundler = new Bundler(c, this);
    }

    private GatherJob(Cogling c, WorkCard card, PointMode to, List<WorkPoint> at) {
        super(c, card, to, at, at.stream().map(p -> new WorkCard.Area(p, p.pos().offset(-AROUND, 0, -AROUND), p.pos().offset(AROUND, 0, AROUND))).toList());
        filter = CardFilter.of(card);
        gleaner = new Gleaner(c, this);
        bundler = new Bundler(c, this);
    }

    /** For someone with another job, who picks up what lies around it. What gets sorted goes back to where it comes from, and is then sorted like everything else. */
    public static GatherJob beside(Cogling c, WorkCard card) {
        PointMode to = card.points(PointMode.DEPOSIT).isEmpty() || card.sorts() ? PointMode.TAKE : PointMode.DEPOSIT;
        if (card.job().hasArea()) return new GatherJob(c, card, to);
        List<WorkPoint> at = new java.util.ArrayList<>(card.points(PointMode.TAKE));
        at.addAll(card.points(PointMode.DEPOSIT));
        return new GatherJob(c, card, to, at);
    }

    @Override
    public void interrupt() {
        super.interrupt();
        item = null;
        gleaner.forget();
        bundler.forget();
    }

    @Override public void save(net.minecraft.nbt.CompoundTag t) { gleaner.save(t); }
    @Override public void load(net.minecraft.nbt.CompoundTag t) { gleaner.load(t); }

    @Override
    public void observe() {
        super.observe();
        if (work.isEmpty() || deposits.isEmpty() || !allowed()) return;
        gleaner.tick();
        bundler.keep();
    }

    boolean isDelivering() { return delivering; }
    /** Whether it has picked something up, or is about to. */
    public boolean isBusy() { return item != null || c.isCarrying(); }

    @Override
    public CoglingStatus tick() {
        bundler.tidy();
        if (delivering && c.isCarrying()) return bring();
        delivering = false;
        if (work.isEmpty() || deposits.isEmpty()) return CoglingStatus.NOTHING;
        if (!allowed()) {
            item = null;
            delivering = c.isCarrying();
            return delivering ? bring() : unreachableOr(CoglingStatus.WATCHING);
        }
        if (item != null && !wanted(item)) item = null;
        if (item == null) {
            CoglingStatus fills = rest > 0 && !c.isCarrying() ? gleaner.idle() : null;
            if (fills != null) return fills;
            if (rest > 0) {
                rest--;
                return unreachableOr(CoglingStatus.NOTHING);
            }
            if (c.tickCount % 10 != 0) return c.status().isStationed() ? CoglingStatus.NOTHING : c.status();
            item = nearest();
            closer = waits = 0;
            if (item == null) {
                if (c.isCarrying()) {
                    if (bundler.waits()) return CoglingStatus.NOTHING;
                    delivering = true;
                    return bring();
                }
                rest = 30;
                return unreachableOr(CoglingStatus.NOTHING);
            }
        }
        BlockPos place = place(item);
        if (c.has(net.coglings.Upgrade.PRECISION_MAGNET) && draws(item) && !Magnet.isFresh(item)) { // from as far away as it can, and a step closer if it can't see it from there
            double far = Magnet.range(c);
            if (item.distanceTo(c) < far - 0.5 && waits < 3 * Magnet.EVERY && c.hasLineOfSight(item)) {
                waits++;
                c.travel().stop();
                return CoglingStatus.WORKING;
            }
            while (closer < 2) switch (c.travel().near(place, closer == 0 ? Math.max(3.5, far - 1.5) : 3.5)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { item = null; rest = Math.min(200, 20 * ++fails); return CoglingStatus.UNREACHABLE; }
                case ARRIVED -> closer++;
            }
        }
        if (c.distanceToSqr(item) > 1.3 * 1.3) switch (c.travel().to(place)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { item = null; rest = Math.min(200, 20 * ++fails); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        fails = 0;
        c.travel().stop();
        boolean more = take(item);
        c.act(place);
        if (more || c.isFull() || bundler.isFull()) delivering = true;
        item = null;
        return CoglingStatus.WORKING;
    }

    private CoglingStatus bring() {
        CoglingStatus s = bundler.bring();
        return s != null ? s : c.isCarrying() ? deliver() : CoglingStatus.WORKING;
    }

    /** True when it couldn't take all of it. */
    boolean take(Entity e) {
        if (e instanceof ExperienceOrb o) {
            gleaner.sweep(o);
            return false;
        }
        ItemStack all = stack(e), left = bundler.packs(all) ? bundler.pack(all.copy(), Bundler.loser(c, e)) : c.pickUp(all.copy());
        if (left.getCount() < all.getCount()) {
            if (left.isEmpty()) e.discard();
            else if (e instanceof ItemEntity i) i.setItem(left);
            c.playSound(SoundEvents.ITEM_PICKUP, 0.2F, 1.4F);
            c.service().add(net.coglings.card.Job.GATHER, all.getCount() - left.getCount());
        }
        return !left.isEmpty();
    }

    /** Whether something lies in one of its areas, on a ship as well. */
    boolean isInArea(Entity e) {
        for (WorkCard.Area a : areas) if (a.box(2, 2).contains(a.at().ship().isPresent() ? Ships.toLocal(c.level(), a.at().pos(), e.position().add(0, 0.1, 0)) : e.position())) return true;
        return false;
    }

    /** Dropped items on a deck have a place in the world, but the way to them is on the ship. */
    private BlockPos place(Entity e) {
        UUID ship = Ships.under(c);
        Vec3 local = ship == null ? null : Ships.aboard(c.level(), ship, e.position());
        return local == null ? e.blockPosition() : BlockPos.containing(local.x, local.y + 0.05, local.z);
    }

    /** A package lies around as something of its own, not as an item. */
    static ItemStack stack(Entity e) { return e instanceof ExperienceOrb ? Gleaner.nugget() : e instanceof PackageEntity p ? p.getBox() : e instanceof ItemEntity i ? i.getItem() : ItemStack.EMPTY; }

    boolean wanted(Entity e) {
        if (e instanceof ExperienceOrb o && !gleaner.isLitter(o)) return false;
        ItemStack s = stack(e);
        return e.isAlive() && !s.isEmpty() && !(e instanceof ItemEntity i && i.hasPickUpDelay()) && !e.isPassenger() && (bundler.packs(s) ? bundler.hasRoom(s, Bundler.loser(c, e)) : c.roomFor(s) > 0) && (filter.test(c.level(), s) || !Bundler.loser(c, e).isEmpty());
    }

    @Override boolean draws(Entity e) { return wanted(e) && Magnet.isAround(this, e, 0, 2); }
    @Override void drew(int items) { c.service().add(net.coglings.card.Job.GATHER, items); }

    private Entity nearest() {
        Entity best = null;
        double dist = Double.MAX_VALUE;
        Map<ItemKey, Boolean> storable = new HashMap<>(); // asking every deposit is slow, so ask once per kind of item
        for (WorkCard.Area a : areas) {
            WorkPoint p = a.at();
            if (!usable(p.pos())) continue;
            AABB area = a.box(2, 2);
            double reach = 3 * Math.max(area.getYsize(), Math.max(area.getXsize(), area.getZsize()));
            boolean moving = p.ship().isPresent(); // a leaning ship: look in a cube in the world, then measure on the ship
            AABB search = moving ? AABB.ofSize(Ships.centre(c.level(), a.middle()), reach, reach, reach) : area;
            List<Entity> found = c.level().getEntities(c, search, this::wanted);
            for (Entity e : found) {
                if (moving && !area.contains(Ships.toLocal(c.level(), p.pos(), e.position().add(0, 0.1, 0)))) continue;
                double d = c.distanceToSqr(e);
                // something nobody could store would only be carried around
                if (d < dist && usable(place(e)) && storable.computeIfAbsent(new ItemKey(stack(e)), k -> findDeposit(k.stack(), null) != null || bundler.packs(k.stack()) && bundler.post() != null)) {
                    best = e;
                    dist = d;
                }
            }
        }
        return best;
    }
}
