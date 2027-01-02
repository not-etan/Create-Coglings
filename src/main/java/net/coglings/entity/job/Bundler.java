package net.coglings.entity.job;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.item.ItemHelper;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.ships.Ships;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * A sweeper with a Folding Box: what it finds goes into one of Create's packages in its arms, so that it needs fewer trips.
 * A chest gets what is in the box. Where only packages go in, at a Frogport or a Postbox, it leaves the box closed, with the name on the sign there.
 */
public final class Bundler {
    private static final int PLACES = 9, QUIET = 100, COST = 20, ASK = 40, RETRY = 20, LOST_WAY = 100;
    private static final double HAND = 2.5;
    /** On a thing that a player has lost by dying, with their name, and on one that is looked after. */
    private static final String LOST = Coglings.ID + ":lost", KEPT = Coglings.ID + ":kept";
    private final Cogling c;
    private final GatherJob job;
    @Nullable private WorkPoint target, post;
    private long last = -QUIET, asked = -ASK, blocked;
    private int turn, missed;

    Bundler(Cogling c, GatherJob job) {
        this.c = c;
        this.job = job;
    }

    private boolean isWorn() { return c.is(Specialty.FOLDING_BOX); }
    /** Packages don't go into packages. */
    boolean packs(ItemStack s) { return isWorn() && !PackageItem.isPackage(s) && s.getItem().canFitInsideContainerItems(); }

    void forget() { target = null; }

    // ------------------------------------------------------------------------------------------------ packing

    /** What a dying player drops has their name on it, for whoever looks after such things. */
    public static void drops(LivingDropsEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) for (ItemEntity i : e.getDrops()) i.getPersistentData().putString(LOST, p.getGameProfile().getName());
    }

    /** Who has lost this, or nothing. */
    static String loser(Cogling c, Entity e) { return c.knows(Talent.LOST_AND_FOUND) && e.getPersistentData().contains(LOST) ? e.getPersistentData().getString(LOST) : ""; }

    /** One that is still being filled. */
    private static boolean isOpen(ItemStack box, String name) { return PackageItem.isPackage(box) && !box.has(AllDataComponents.PACKAGE_ORDER_DATA) && PackageItem.getAddress(box).equals(name); }

    /** Twice what it could carry loose. What somebody has lost goes in as long as there is a place, for one trip is better than ten then. */
    private int most(String name) { return name.isEmpty() ? 2 * c.loadLimit() : Integer.MAX_VALUE; }

    private int room(ItemStackHandler in, ItemStack s, String name) {
        int there = 0;
        for (int i = 0; i < in.getSlots(); i++) there += in.getStackInSlot(i).getCount();
        int n = Math.min(s.getCount(), most(name) - there);
        return n <= 0 ? 0 : n - ItemHandlerHelper.insertItemStacked(in, s.copyWithCount(n), true).getCount();
    }

    private boolean canStart(String name) {
        int own = 0;
        boolean free = false;
        for (ItemStack s : c.load().getItems()) {
            free |= s.isEmpty();
            if (isOpen(s, name)) own++;
        }
        return free && (!name.isEmpty() || own < (c.knows(Talent.TWO_PARCELS) ? 2 : 1));
    }

    boolean hasRoom(ItemStack s, String name) {
        for (ItemStack box : c.load().getItems()) if (isOpen(box, name) && room(PackageItem.getContents(box), s, name) > 0) return true;
        return canStart(name);
    }

    boolean isFull() {
        if (!isWorn() || canStart("")) return false;
        for (ItemStack box : c.load().getItems()) if (isOpen(box, "")) {
            int n = 0;
            ItemStackHandler in = PackageItem.getContents(box);
            for (int i = 0; i < in.getSlots(); i++) n += in.getStackInSlot(i).getCount();
            if (n < most("")) return false;
        }
        return true;
    }

    /** Returns what doesn't fit. */
    ItemStack pack(ItemStack s, String name) {
        for (int i = 0; i < c.load().getContainerSize() && !s.isEmpty(); i++) if (isOpen(c.load().getItem(i), name)) s = put(i, s, name);
        while (!s.isEmpty() && canStart(name)) {
            ItemStack box = PackageItem.containing(new ItemStackHandler(PLACES));
            if (!name.isEmpty()) PackageItem.addAddress(box, name);
            int slot = 0;
            while (!c.load().getItem(slot).isEmpty()) slot++;
            c.load().setItem(slot, box);
            c.spend(COST);
            if (c.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.POOF, c.getX(), c.getY() + 0.8, c.getZ(), 3, 0.15, 0.1, 0.15, 0.02);
            s = put(slot, s, name);
        }
        c.loadChanged();
        last = c.level().getGameTime();
        return s;
    }

    private ItemStack put(int slot, ItemStack s, String name) {
        ItemStack box = c.load().getItem(slot);
        ItemStackHandler in = PackageItem.getContents(box);
        int n = room(in, s, name);
        if (n <= 0) return s;
        ItemHandlerHelper.insertItemStacked(in, s.copyWithCount(n), false);
        c.load().setItem(slot, filled(box, in));
        return s.copyWithCount(s.getCount() - n);
    }

    private static ItemStack filled(ItemStack box, ItemStackHandler in) {
        ItemStack s = box.copy();
        s.set(AllDataComponents.PACKAGE_CONTENTS, ItemHelper.containerContentsFromHandler(in));
        return s;
    }

    /** What a Magnet Coil has put into its arms goes into the box as well. */
    void tidy() {
        if (!isWorn()) return;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty() || !packs(s) || !hasRoom(s, "")) continue;
            c.load().setItem(i, ItemStack.EMPTY);
            ItemStack rest = pack(s, "");
            if (!rest.isEmpty() && !(rest = c.pickUp(rest)).isEmpty()) c.spawnAtLocation(rest);
        }
    }

    /** More may come: it doesn't run off with the first thing. What somebody has lost doesn't wait. */
    boolean waits() {
        if (!isWorn() || c.level().getGameTime() - last >= QUIET) return false;
        boolean open = false;
        for (ItemStack s : c.load().getItems()) if (PackageItem.isPackage(s)) {
            if (!isOpen(s, "")) return false;
            open = true;
        }
        return open;
    }

    // ------------------------------------------------------------------------------------------------ bringing

    /** Where it can leave a closed box: with a name on a sign, and nothing else goes in there. */
    @Nullable
    WorkPoint post() {
        long now = c.level().getGameTime();
        if (now - asked < ASK) return post;
        asked = now;
        post = null;
        for (WorkPoint p : job.deposits) if (post == null && job.usable(p.pos()) && !names(p)[0].isEmpty() && c.port(p) instanceof ItemPort port && !WorkJob.accepts(port, new ItemStack(Items.STONE)) && WorkJob.accepts(port, addressed(PackageItem.containing(new ItemStackHandler(PLACES)), names(p)[0]))) post = p;
        return post;
    }

    private String[] names(WorkPoint p) {
        String says = Mail.address(c.level(), p.pos()).trim();
        String[] all = c.knows(Talent.ADDRESS_BOOK) ? says.split("\\s*[,;]\\s*") : new String[] {says};
        return all.length == 0 ? new String[] {""} : all;
    }

    private static ItemStack addressed(ItemStack box, String name) {
        ItemStack s = box.copy();
        PackageItem.addAddress(s, name);
        return s;
    }

    /** One step on the way with a box. Null when it has none, or one that goes the way of all packages. */
    @Nullable
    CoglingStatus bring() {
        if (!isWorn() || !(c.level() instanceof ServerLevel level)) return null;
        int open = -1;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (!PackageItem.isPackage(s)) continue;
            if (missed < LOST_WAY && c.knows(Talent.LOST_AND_FOUND) && Mail.reader(c, s, null) instanceof ServerPlayer p) return hand(level, p, i);
            if (isOpen(s, "")) open = i;
        }
        if (open < 0) {
            missed = 0;
            return null;
        }
        if (level.getGameTime() < blocked) return job.unreachableOr(CoglingStatus.BLOCKED);
        ItemStack box = c.load().getItem(open);
        ItemStackHandler in = PackageItem.getContents(box);
        if (target == null) target = next(in);
        if (target == null) {
            blocked = level.getGameTime() + RETRY;
            return job.unreachableOr(CoglingStatus.BLOCKED);
        }
        switch (job.reach(target)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                target = null;
                blocked = level.getGameTime() + RETRY;
                return job.unreachableOr(CoglingStatus.UNREACHABLE);
            }
            case ARRIVED -> { }
        }
        WorkPoint at = target;
        target = null;
        if (!(c.port(at) instanceof ItemPort port)) return CoglingStatus.WORKING;
        if (at.equals(post())) {
            String[] names = names(at);
            ItemStack closed = addressed(box, names[turn % names.length]);
            if (port.insert(closed.copy(), true).isEmpty()) {
                turn++;
                port.insert(closed.copy(), false);
                in = new ItemStackHandler(PLACES);
            }
        } else for (int i = 0; i < in.getSlots(); i++) {
            ItemStack s = in.getStackInSlot(i);
            if (s.isEmpty() || !WorkJob.accepts(port, s) || job.sorts() && !at.equals(job.findDeposit(s, null))) continue;
            int n = Math.min(s.getCount(), WorkJob.missing(at, port, s));
            if (n <= 0) continue;
            in.setStackInSlot(i, ItemStack.EMPTY);
            ItemStack rest = port.insert(s.copyWithCount(n), false);
            in.setStackInSlot(i, s.copyWithCount(s.getCount() - n + rest.getCount()));
        }
        job.handle(at, box, false);
        c.load().setItem(open, isEmpty(in) ? ItemStack.EMPTY : filled(box, in));
        c.loadChanged();
        level.playSound(null, c.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 0.5F, 0.7F);
        return CoglingStatus.WORKING;
    }

    private static boolean isEmpty(ItemStackHandler in) { return ItemHelper.getNonEmptyStacks(in).isEmpty(); }

    /** The first place that wants something out of the box, or else the post. */
    @Nullable
    private WorkPoint next(ItemStackHandler in) {
        for (int i = 0; i < in.getSlots(); i++) if (!in.getStackInSlot(i).isEmpty() && job.findDeposit(in.getStackInSlot(i), null) instanceof WorkPoint p) return p;
        return post();
    }

    /** Somebody gets back what they have lost. */
    private CoglingStatus hand(ServerLevel level, ServerPlayer p, int slot) {
        c.setAt(p.getDisplayName());
        if (p.distanceToSqr(c) > HAND * HAND || !c.hasLineOfSight(p)) switch (c.travel().near(Ships.blockAt(p), 2)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED, ARRIVED -> {
                missed++;
                return CoglingStatus.UNREACHABLE;
            }
        }
        c.travel().stop();
        c.lookAt(p, 90, 60);
        ItemStack box = c.load().getItem(slot);
        c.load().setItem(slot, ItemStack.EMPTY);
        c.loadChanged();
        c.act(p.blockPosition());
        if (!p.getInventory().add(box)) p.drop(box, false);
        p.displayClientMessage(Component.translatable("create_coglings.mail.here", c.getDisplayName()), true);
        level.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 1.2F);
        missed = 0;
        return CoglingStatus.WORKING;
    }

    // ------------------------------------------------------------------------------------------------ looking after things

    /** What lies in its area lasts until it has come for it: ten minutes more, and neither fire nor a blast does it any harm. */
    void keep() {
        if (!c.knows(Talent.SAFE_KEEPING) || c.tickCount % 10 != 0 || c.tension() <= 0 || !(c.level() instanceof ServerLevel level)) return;
        for (WorkCard.Area a : job.areas) {
            if (!job.usable(a.at().pos())) continue;
            AABB box = a.box(2, 2);
            double reach = 3 * Math.max(box.getYsize(), Math.max(box.getXsize(), box.getZsize()));
            List<ItemEntity> found = level.getEntitiesOfClass(ItemEntity.class, a.at().ship().isPresent() ? AABB.ofSize(Ships.centre(level, a.middle()), reach, reach, reach) : box, e -> !e.getPersistentData().getBoolean(KEPT) && job.isInArea(e));
            for (ItemEntity e : found) {
                e.getPersistentData().putBoolean(KEPT, true);
                e.setInvulnerable(true);
                e.setExtendedLifetime();
                level.sendParticles(ParticleTypes.WAX_ON, e.getX(), e.getY() + 0.3, e.getZ(), 2, 0.15, 0.1, 0.15, 0);
            }
        }
    }
}
