package net.coglings.entity.job;

import com.simibubi.create.content.logistics.box.PackageItem;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Glide;
import net.coglings.entity.ItemPort;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** A Mail Glider: whoever works outdoors gets their package by air. It saves the time of the way, and hardly any winding. The package stays in its arms until the glider has landed, so none is ever lost. */
final class Glider {
    private static final int LEAST = 10, LONG = 192, LOOK_EVERY = 10, COST = 100, EACH = 10, DOOR = 12;
    private final HaulJob job;
    private final Cogling c;
    private int left, slot = -1;
    private ItemStack box = ItemStack.EMPTY;
    @Nullable private UUID reader;
    @Nullable private WorkPoint chest;
    /** Where it stood under open sky last. */
    @Nullable private BlockPos open;

    Glider(HaulJob job, Cogling c) {
        this.job = job;
        this.c = c;
    }

    void interrupt() {
        if (left > 0) c.loadChanged(); // it is back in its arms
        left = 0;
        box = ItemStack.EMPTY;
    }

    boolean isFlying() { return left > 0; }

    static boolean isOutdoors(ServerPlayer p) { return p.level().canSeeSky(BlockPos.containing(p.getEyePosition())); }
    private boolean isOutdoors() { return c.level().canSeeSky(BlockPos.containing(c.position().add(0, 1, 0))); }

    /** Farther than it would walk, but not too far for the best of them. */
    static boolean reaches(Cogling c, ServerPlayer p) { return c.knows(Talent.LONG_FLIGHT) && p.distanceToSqr(c) < LONG * LONG && isOutdoors(p); }

    private boolean mayFly(Vec3 to) {
        double far = Math.sqrt(c.distanceToSqr(to));
        return c.is(Specialty.MAIL_GLIDER) && (c.tickCount + c.getId()) % LOOK_EVERY == 0 && far > LEAST && c.isSteady() && c.tension() > cost(far);
    }

    private double cost(double far) { return (COST + EACH * far) * (c.knows(Talent.TAILWIND) ? 0.5 : 1); }

    /** Off it goes, to a player. */
    boolean flies(ServerPlayer p, int slot) {
        if (!mayFly(p.position())) return false;
        boolean sky = isOutdoors();
        if (sky) open = c.blockPosition();
        if (!(sky && isOutdoors(p)) && !(c.knows(Talent.CLEAR_VIEW) && c.hasLineOfSight(p))) return false;
        reader = p.getUUID();
        chest = null;
        start(slot, p.position().add(0, 1, 0), p);
        return true;
    }

    /** Off it goes, to a chest with a name that stands under open sky. */
    boolean drops(@Nullable WorkPoint to) {
        if (to == null || !c.knows(Talent.MAIL_DROP) || !isOutdoors()) return false;
        Vec3 there = Ships.centre(c.level(), to.pos());
        if (!mayFly(there) || !c.level().canSeeSky(BlockPos.containing(there).above())) return false;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (!PackageItem.isPackage(s) || Mail.fits(c.level(), to.pos(), s) <= 0 || !(c.port(to) instanceof ItemPort port) || !WorkJob.accepts(port, s)) continue;
            reader = null;
            chest = to;
            start(i, there.add(0, 0.5, 0), null);
            return true;
        }
        return false;
    }

    private void start(int slot, Vec3 to, @Nullable ServerPlayer p) {
        double far = Math.sqrt(c.distanceToSqr(to));
        this.slot = slot;
        box = c.load().getItem(slot);
        left = 10 + (int) (c.knows(Talent.TAILWIND) ? far / 2 : far);
        c.travel().stop();
        c.faceTo(to);
        c.swing(BlockPos.containing(to));
        c.spend(cost(far));
        Glide.show((ServerLevel) c.level(), c.position().add(0, 1, 0), to, p, left);
        c.level().playSound(null, c.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.4F, 1.6F);
        c.showItem(ItemStack.EMPTY);
    }

    CoglingStatus fly() {
        if (--left > 0) return CoglingStatus.WORKING;
        c.loadChanged();
        if (slot >= c.load().getContainerSize() || c.load().getItem(slot) != box || box.isEmpty()) return CoglingStatus.WORKING; // somebody took it out of its arms
        ServerLevel level = (ServerLevel) c.level();
        if (chest != null) {
            if (!(job.usable(chest.pos()) && c.port(chest) instanceof ItemPort port)) return CoglingStatus.WORKING;
            ItemStack closed = job.open(chest, box), rest = closed.isEmpty() ? closed : port.insert(closed, false);
            c.load().setItem(slot, rest);
            if (rest.isEmpty()) c.service().add(Job.HAUL, 1);
            land(level, Ships.centre(level, chest.pos()).add(0, 0.6, 0));
        } else {
            if (!(level.getServer().getPlayerList().getPlayer(reader) instanceof ServerPlayer p) || p.level() != level || !p.isAlive() || p.isSpectator()) return CoglingStatus.WORKING; // gone meanwhile: then it is ordinary mail again
            c.load().setItem(slot, ItemStack.EMPTY);
            land(level, p.position().add(0, 1, 0));
            job.receive(p, box);
        }
        c.loadChanged();
        box = ItemStack.EMPTY;
        job.forget();
        return CoglingStatus.WORKING;
    }

    private static void land(ServerLevel l, Vec3 v) {
        l.sendParticles(ParticleTypes.CLOUD, v.x, v.y, v.z, 4, 0.2, 0.1, 0.2, 0.02);
        l.playSound(null, v.x, v.y, v.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 0.6F, 1.2F);
    }

    /** Its reader is farther off than it walks: it only steps out of the door. Null if they are near enough to go after. */
    @Nullable
    CoglingStatus stepOut(ServerPlayer p) {
        if (!c.is(Specialty.MAIL_GLIDER) || Mail.isWithin(c, p, job.from == null ? null : job.from.pos())) return null;
        c.setAt(p.getDisplayName());
        if (isOutdoors()) {
            c.travel().stop();
            return CoglingStatus.WORKING;
        }
        if (open == null || c.travel().isAvoided(open)) open = door();
        if (open == null || c.travel().onto(open) == Travel.Result.FAILED) {
            job.missed += 20;
            return CoglingStatus.UNREACHABLE;
        }
        return CoglingStatus.WALKING;
    }

    /** The nearest place with nothing above it. */
    @Nullable
    private BlockPos door() {
        if (c.tickCount % 20 != 0) return null;
        BlockPos here = c.blockPosition(), best = null;
        for (BlockPos p : BlockPos.betweenClosed(here.offset(-DOOR, 0, -DOOR), here.offset(DOOR, 0, DOOR))) {
            if (!c.level().isLoaded(p)) continue;
            BlockPos top = c.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            if (Math.abs(top.getY() - here.getY()) > 4 || c.travel().isAvoided(top) || !Travel.canStand(c.level(), top) || best != null && top.distSqr(here) >= best.distSqr(here)) continue;
            best = top;
        }
        return best;
    }
}
