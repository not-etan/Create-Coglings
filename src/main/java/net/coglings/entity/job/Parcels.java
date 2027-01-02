package net.coglings.entity.job;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.foundation.item.ItemHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Upgrade;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Parcel Twine: a chest it takes from that has a name on a sign is an outbox. What lies in there is made into a package for that name, and from then on it is mail like any other.
 * It waits until nobody puts anything in any more, so that it doesn't run off with the first thing.
 */
final class Parcels {
    private static final int PLACES = 9, ITEMS = 64, QUIET = 100, LOOK_EVERY = 20, TIME = 20, COST = 20;
    private record Seen(int sum, long since) {}
    private record Sign(String says, long until) {}
    private final HaulJob job;
    private final Cogling c;
    private final List<WorkPoint> sources;
    private final Map<BlockPos, Seen> seen = new HashMap<>();
    private final Map<BlockPos, Sign> signs = new HashMap<>();
    /** Whose turn it is where a sign has several names. */
    private final Map<BlockPos, Integer> turns = new HashMap<>();
    @Nullable private WorkPoint at;
    private String name = "";
    private int timer, packed;
    /** On the sign of an outbox, and nobody is called that. */
    @Nullable private String nobody;

    Parcels(HaulJob job, Cogling c, List<WorkPoint> sources) {
        this.job = job;
        this.c = c;
        this.sources = sources;
    }

    void interrupt() {
        at = null;
        timer = packed = 0;
    }

    private boolean isOn() { return c.is(Specialty.PARCEL_TWINE) && job.sorts(); }
    boolean isBusy() { return at != null; }
    /** What is wrong with an outbox, or null. */
    @Nullable Component trouble() { return nobody == null || !isOn() ? null : Component.translatable("create_coglings.goggles.nobody_called", nobody); }

    private String address(WorkPoint p) {
        long now = c.level().getGameTime();
        Sign s = signs.get(p.pos());
        if (s == null || now >= s.until) signs.put(p.pos(), s = new Sign(job.usable(p.pos()) && !(c.level().getBlockEntity(p.pos()) instanceof PackagerBlockEntity) ? Mail.address(c.level(), p.pos()).trim() : "", now + LOOK_EVERY));
        return s.says;
    }

    /** A loose thing in an outbox: nobody brings that anywhere by itself. */
    boolean isFor(WorkPoint p, ItemStack s) { return isOn() && !PackageItem.isPackage(s) && !address(p).isEmpty(); }

    // ------------------------------------------------------------------------------------------------ packing

    /** Null when there is nothing to pack. */
    @Nullable
    CoglingStatus tick() {
        if (!isOn()) {
            at = null;
            return null;
        }
        if (at == null) {
            if (c.tickCount % LOOK_EVERY != 0) return null;
            packed = 0;
            look(null);
            if (at == null) return null;
        }
        switch (job.reach(at)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                at = null;
                return c.isCarrying() ? CoglingStatus.WORKING : null;
            }
            case ARRIVED -> { }
        }
        if (timer++ % 5 == 0) c.swing(at.pos());
        if (timer < (c.knows(Talent.QUICK_KNOT) ? TIME / 4 : TIME)) return CoglingStatus.WORKING;
        timer = 0;
        WorkPoint here = at;
        at = null;
        if (pack(here) && c.knows(Talent.TWO_PARCELS) && ++packed < 2 && hasPlace()) look(here);
        return CoglingStatus.WORKING;
    }

    private boolean hasPlace() {
        for (ItemStack s : c.load().getItems()) if (s.isEmpty()) return !c.isFull();
        return false;
    }

    /** The next outbox that is ready. @param again one that it has just packed from, where it needn't wait */
    private void look(@Nullable WorkPoint again) {
        long now = c.level().getGameTime();
        nobody = null;
        for (WorkPoint p : sources) {
            String says = address(p);
            if (says.isEmpty() || !(c.port(p) instanceof ItemPort port)) continue;
            int sum = 1, places = 0;
            for (int i = 0; i < port.slots(); i++) {
                ItemStack s = port.look(i);
                if (s.isEmpty() || PackageItem.isPackage(s)) continue;
                places++;
                sum = 31 * sum + ItemStack.hashItemAndComponents(s) * 31 + s.getCount();
            }
            Seen was = seen.get(p.pos());
            if (was == null || was.sum != sum) seen.put(p.pos(), was = new Seen(sum, now));
            if (at != null || places == 0 || places < PLACES && now - was.since < (c.knows(Talent.QUICK_KNOT) ? LOOK_EVERY : QUIET) && !p.equals(again) || !hasSpare(p, port)) continue;
            String who = recipient(p, says);
            if (who == null) {
                nobody = says;
                continue;
            }
            at = p;
            name = who;
            timer = 0;
        }
    }

    private boolean hasSpare(WorkPoint p, ItemPort port) {
        if (p.amount() == 0) return true;
        for (int i = 0; i < port.slots(); i++) if (!port.look(i).isEmpty() && !PackageItem.isPackage(port.look(i)) && spare(p, port, port.look(i)) > 0) return true;
        return false;
    }

    /** "Leave 16 here" counts for outboxes too. */
    private static int spare(WorkPoint p, ItemPort port, ItemStack s) { return p.amount() == 0 ? Integer.MAX_VALUE : WorkJob.count(port, s, Integer.MAX_VALUE) - p.amount(); }

    /** The first name on the sign that somebody has, be it a player or a chest. Whoever knows addresses by heart takes them in turn. */
    @Nullable
    private String recipient(WorkPoint p, String says) {
        String[] all = c.knows(Talent.ADDRESS_BOOK) ? says.split("\\s*[,;]\\s*") : new String[]{says};
        int from = turns.getOrDefault(p.pos(), 0);
        for (int i = 0; i < all.length; i++) {
            String who = all[(from + i) % all.length].trim();
            if (who.isEmpty()) continue;
            ItemStack box = PackageItem.containing(new ItemStackHandler(PLACES));
            PackageItem.addAddress(box, who);
            boolean known = Mail.reader(c, box, p.pos()) != null;
            for (WorkPoint d : job.deposits) known |= !d.equals(p) && job.usable(d.pos()) && Mail.fits(c.level(), d.pos(), box) > 0 && c.port(d) instanceof ItemPort port && WorkJob.accepts(port, box);
            if (!known) continue;
            turns.put(p.pos(), (from + i + 1) % all.length);
            return who;
        }
        return null;
    }

    private boolean pack(WorkPoint p) {
        if (!(c.port(p) instanceof ItemPort port) || !hasPlace()) return false;
        ItemStackHandler in = new ItemStackHandler(PLACES);
        int left = c.has(Upgrade.FRAME) ? PLACES * ITEMS : ITEMS; // by hand no more than it could carry loose with a crate on its back
        for (int i = 0; i < port.slots() && left > 0; i++) {
            ItemStack s = port.look(i);
            if (s.isEmpty() || PackageItem.isPackage(s)) continue;
            int n = Math.min(Math.min(left, s.getCount()), spare(p, port, s));
            if (n > 0) n -= ItemHandlerHelper.insertItemStacked(in, s.copyWithCount(Math.min(n, s.getMaxStackSize())), true).getCount() + Math.max(0, n - s.getMaxStackSize());
            if (n <= 0) continue;
            ItemStack got = port.take(i, n);
            left -= got.getCount();
            ItemStack over = ItemHandlerHelper.insertItemStacked(in, got, false);
            if (!over.isEmpty()) c.spawnAtLocation(over);
        }
        if (ItemHelper.getNonEmptyStacks(in).isEmpty()) return false;
        ItemStack box = PackageItem.containing(in);
        PackageItem.addAddress(box, name);
        ItemStack over = c.pickUp(box);
        if (!over.isEmpty()) c.spawnAtLocation(over);
        job.from = p;
        job.forget();
        seen.remove(p.pos());
        c.spend(COST);
        job.handle(p, box, true);
        ((ServerLevel) c.level()).sendParticles(ParticleTypes.POOF, c.getX(), c.getY() + 0.8, c.getZ(), 3, 0.15, 0.1, 0.15, 0.02);
        return true;
    }

    // ------------------------------------------------------------------------------------------------ at the door

    /** What is left of a package after it was opened over the chest it is for. The same one if it stays closed: it has another address, or is part of an order that is put together later. */
    ItemStack open(WorkPoint to, ItemStack box) {
        if (!PackageItem.isPackage(box) || !c.knows(Talent.UNPACKS) || box.has(AllDataComponents.PACKAGE_ORDER_DATA) || Mail.fits(c.level(), to.pos(), box) <= 0
            || c.level().getBlockEntity(to.pos()) instanceof PackagerBlockEntity || !(ItemPort.handler(c.level(), to.pos(), to.side()) instanceof IItemHandler h)) return box;
        List<ItemStack> over = new ArrayList<>();
        boolean any = false;
        for (ItemStack s : ItemHelper.getNonEmptyStacks(PackageItem.getContents(box))) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(h, s.copy(), false);
            any |= rest.getCount() < s.getCount();
            if (!rest.isEmpty()) over.add(rest);
        }
        if (!any && !over.isEmpty()) return box;
        if (over.isEmpty()) return ItemStack.EMPTY;
        ItemStackHandler in = new ItemStackHandler(PLACES);
        for (int i = 0; i < over.size(); i++) in.setStackInSlot(i, over.get(i));
        ItemStack rest = box.copyWithCount(1);
        rest.set(AllDataComponents.PACKAGE_CONTENTS, ItemHelper.containerContentsFromHandler(in));
        return rest;
    }
}
