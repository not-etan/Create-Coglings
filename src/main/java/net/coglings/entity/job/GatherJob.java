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
    /** How far around a chest it looks, for someone whose job has no area. */
    private static final int AROUND = 4;

    public GatherJob(Cogling c, WorkCard card) { this(c, card, PointMode.DEPOSIT); }

    private GatherJob(Cogling c, WorkCard card, PointMode to) {
        super(c, card, to);
        filter = CardFilter.of(card);
    }

    private GatherJob(Cogling c, WorkCard card, PointMode to, List<WorkPoint> at) {
        super(c, card, to, at, at.stream().map(p -> new WorkCard.Area(p, p.pos().offset(-AROUND, 0, -AROUND), p.pos().offset(AROUND, 0, AROUND))).toList());
        filter = CardFilter.of(card);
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
    }

    boolean isDelivering() { return delivering; }
    /** Whether it has picked something up, or is about to. */
    public boolean isBusy() { return item != null || c.isCarrying(); }

    @Override
    public CoglingStatus tick() {
        if (delivering && c.isCarrying()) return deliver();
        delivering = false;
        if (work.isEmpty() || deposits.isEmpty()) return CoglingStatus.NOTHING;
        if (!allowed()) {
            item = null;
            delivering = c.isCarrying();
            return delivering ? deliver() : unreachableOr(CoglingStatus.WATCHING);
        }
        if (item != null && !wanted(item)) item = null;
        if (item == null) {
            if (rest > 0) {
                rest--;
                return unreachableOr(CoglingStatus.NOTHING);
            }
            if (c.tickCount % 10 != 0) return c.status().isStationed() ? CoglingStatus.NOTHING : c.status();
            item = nearest();
            if (item == null) {
                if (c.isCarrying()) {
                    delivering = true;
                    return deliver();
                }
                rest = 30;
                return unreachableOr(CoglingStatus.NOTHING);
            }
        }
        BlockPos place = place(item);
        if (c.distanceToSqr(item) > 1.3 * 1.3) switch (c.travel().to(place)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { item = null; rest = Math.min(200, 20 * ++fails); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        fails = 0;
        c.travel().stop();
        ItemStack all = stack(item), left = c.pickUp(all.copy());
        if (left.getCount() < all.getCount()) {
            if (left.isEmpty()) item.discard();
            else if (item instanceof ItemEntity e) e.setItem(left);
            c.playSound(SoundEvents.ITEM_PICKUP, 0.2F, 1.4F);
            c.act(place);
            c.service().add(net.coglings.card.Job.GATHER, all.getCount() - left.getCount());
        }
        if (!left.isEmpty() || c.isFull()) delivering = true;
        item = null;
        return CoglingStatus.WORKING;
    }

    /** Dropped items on a deck have a place in the world, but the way to them is on the ship. */
    private BlockPos place(Entity e) {
        UUID ship = Ships.under(c);
        Vec3 local = ship == null ? null : Ships.aboard(c.level(), ship, e.position());
        return local == null ? e.blockPosition() : BlockPos.containing(local.x, local.y + 0.05, local.z);
    }

    /** A package lies around as something of its own, not as an item. */
    static ItemStack stack(Entity e) { return e instanceof PackageEntity p ? p.getBox() : e instanceof ItemEntity i ? i.getItem() : ItemStack.EMPTY; }

    private boolean wanted(Entity e) {
        ItemStack s = stack(e);
        return e.isAlive() && !s.isEmpty() && !(e instanceof ItemEntity i && i.hasPickUpDelay()) && !e.isPassenger() && c.roomFor(s) > 0 && filter.test(c.level(), s);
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
                if (d < dist && usable(place(e)) && storable.computeIfAbsent(new ItemKey(stack(e)), k -> findDeposit(k.stack(), null) != null)) {
                    best = e;
                    dist = d;
                }
            }
        }
        return best;
    }
}
