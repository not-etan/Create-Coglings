package net.coglings.entity;

import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.machine.Touch;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A Trail Compass: it remembers where its player went since it came along, and leads them back when a Compass is held out to it.
 * Whoever comes back to a place they were at before has walked in a circle, and that circle is forgotten. So the way back is never longer than it has to be.
 */
public final class Trail {
    private static final int ROPE = 12, EVERY = 6, CLOSE = 5, MOST = 512, AHEAD = 10, WAVE = 60, TRIES = 5, GLOW = 24, DARK = 3;
    private final Cogling c;
    private final LongArrayList points = new LongArrayList();
    private String world = "";
    /** Where on the trail its player rested last, or -1. */
    private int camp = -1;
    private boolean leads, told;
    /** The point it walks to, and the one where it is done. */
    private int at, until, failed, waited;

    Trail(Cogling c) { this.c = c; }

    boolean isLeading() { return leads; }

    /** It holds the other end of a rope: a fall is only half as bad. */
    public static void falls(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getDistance() <= 3) return;
        for (Cogling c : p.level().getEntitiesOfClass(Cogling.class, p.getBoundingBox().inflate(ROPE), c -> c.knows(Talent.SAFETY_LINE) && p.getUUID().equals(c.getOwnerUUID()) && c.party().isIn())) {
            e.setDamageMultiplier(e.getDamageMultiplier() * 0.5F);
            c.toss(p.blockPosition(), new ItemStack(Items.LEAD), false);
            c.level().playSound(null, p.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.NEUTRAL, 0.8F, 0.9F);
            c.mastery().learn(Job.HAUL);
            return;
        }
    }

    void forget() {
        points.clear();
        camp = -1;
        stop();
    }

    private void stop() {
        if (leads) c.setAt(Component.empty());
        leads = told = false;
        failed = waited = 0;
    }

    void save(CompoundTag t) {
        if (points.isEmpty()) return;
        t.putLongArray("Trail", points.toLongArray());
        t.putString("TrailWorld", world);
        t.putInt("TrailCamp", camp);
        if (leads) t.putIntArray("TrailLeads", new int[]{at, until});
    }

    void load(CompoundTag t) {
        forget();
        for (long p : t.getLongArray("Trail")) points.add(p);
        world = t.getString("TrailWorld");
        camp = t.contains("TrailCamp") ? Math.min(t.getInt("TrailCamp"), points.size() - 1) : -1;
        int[] l = t.getIntArray("TrailLeads");
        leads = l.length == 2 && l[0] < points.size() && l[0] >= 0;
        if (!leads) return;
        at = l[0];
        until = Math.clamp(l[1], 0, at);
    }

    // ------------------------------------------------------------------------------------------------ on the way out

    private BlockPos point(int i) { return BlockPos.of(points.getLong(i)); }

    /** Once a second, also when its spring has run down: it can still see where its player goes. On a ship nothing stays where it is, so that part is left out. */
    void watch(Player p, boolean rests) {
        if (!c.is(Specialty.TRAIL_COMPASS)) return;
        String here = c.level().dimension().location().toString();
        if (!here.equals(world)) { // through a portal: that is where this trail begins
            forget();
            world = here;
        }
        if (leads || Ships.under(p) != null || !p.onGround() && !p.isInWater() && !p.onClimbable()) return;
        BlockPos now = p.blockPosition();
        for (int i = 0; i < points.size() - 1; i++) if (point(i).distSqr(now) < CLOSE * CLOSE) {
            points.size(i + 1);
            if (camp > i) camp = -1;
            break;
        }
        if (points.isEmpty() || point(points.size() - 1).distSqr(now) >= EVERY * EVERY) {
            if (points.size() >= MOST) {
                points.removeLong(0);
                camp = Math.max(-1, camp - 1);
            }
            points.add(now.asLong());
        }
        if (rests) camp = points.size() - 1;
    }

    // ------------------------------------------------------------------------------------------------ and back

    /** A Compass held out to it. Sneaking asks for the last place where they rested. */
    void ask(Player p) {
        if (leads) {
            stop();
            c.tell(p, "leads_no_more");
            return;
        }
        int last = points.size() - 1, near = nearest(p);
        boolean toCamp = p.isShiftKeyDown() && c.knows(Talent.OLD_CAMPS) && camp >= 0 && point(camp).distSqr(p.blockPosition()) > 16 * 16;
        if (last < 1 || point(0).distSqr(p.blockPosition()) < 12 * 12 && !toCamp) {
            c.tell(p, "leads_nowhere");
            return;
        }
        until = toCamp ? Math.min(camp, near) : 0;
        at = near;
        leads = true;
        told = false;
        failed = waited = 0;
        c.salute();
        c.tell(p, toCamp ? "leads_to_camp" : "leads_back");
    }

    private int nearest(Player p) {
        int best = 0;
        for (int i = 1; i < points.size(); i++) if (point(i).distSqr(p.blockPosition()) <= point(best).distSqr(p.blockPosition())) best = i;
        return best;
    }

    /** Along the trail, a little ahead of its player. */
    CoglingStatus lead(ServerPlayer p) {
        if (at >= points.size()) {
            stop();
            return CoglingStatus.FOLLOWING;
        }
        if (c.tickCount % 20 == 0) {
            int near = nearest(p);
            if (near < at) at = Math.max(until, near); // they ran ahead
            c.setAt(Component.translatable("create_coglings.goggles.leads_back", Math.max(1, at - until + 1) * EVERY / 10 * 10 + 10));
        }
        if (c.tickCount % 20 == 0) Pace.share(c, p);
        if (c.knows(Talent.GLOWING_TRAIL) && c.tickCount % 10 == 0) glow(p);
        if (at == until && p.blockPosition().distSqr(point(until)) < 7 * 7) {
            c.salute();
            c.tell(p, until == 0 ? "trail_ends" : "trail_camp");
            stop();
            points.size(until + 1);
            return CoglingStatus.FOLLOWING;
        }
        if (p.distanceToSqr(c) > AHEAD * AHEAD) return linger(p);
        waited = 0;
        switch (c.travel().near(point(at), 2)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case ARRIVED -> {
                failed = 0;
                c.mastery().learn(Job.HAUL);
                if (at > until) at--;
                else return linger(p);
                return CoglingStatus.WALKING;
            }
            case FAILED -> {
                if (at > until && ++failed < TRIES) {
                    at--;
                    return CoglingStatus.WALKING;
                }
                failed = 0;
                if (!told) { // a cliff that they jumped down, perhaps
                    told = true;
                    BlockPos there = point(at);
                    p.displayClientMessage(Component.translatable("create_coglings.cogling.came_from", c.getDisplayName(), there.getX(), there.getY(), there.getZ()), false);
                }
                return linger(p);
            }
        }
        return CoglingStatus.WALKING;
    }

    /** Waits, looks back and waves. If its player has gone off another way for good, it gives up and follows them as always. */
    private CoglingStatus linger(ServerPlayer p) {
        c.travel().stop();
        c.getLookControl().setLookAt(p, 30F, 30F);
        if (waited++ % WAVE == WAVE / 2) c.salute();
        if (waited > 1200 || p.distanceToSqr(c) > 40 * 40) {
            stop();
            c.tell(p, "leads_no_more");
        }
        return CoglingStatus.FOLLOWING;
    }

    /** Small lights along the next part of the way, for its player alone. */
    private void glow(ServerPlayer p) {
        int from = nearest(p);
        for (int i = from; i > Math.max(until, from - GLOW); i--) {
            Vec3 a = Vec3.atCenterOf(point(i)), b = Vec3.atCenterOf(point(i - 1));
            for (int k = 0; k < 3; k++) {
                Vec3 v = a.lerp(b, k / 3.0);
                ((ServerLevel) c.level()).sendParticles(p, ParticleTypes.END_ROD, true, v.x, v.y - 0.2, v.z, 1, 0.05, 0.05, 0.05, 0);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ torches

    /** Once a second on the way: a torch from its arms where it is dark enough for monsters. */
    void light() {
        if (!c.knows(Talent.TORCH_BEARER) || !c.onGround() || Ships.under(c) != null) return;
        ServerLevel l = (ServerLevel) c.level();
        BlockPos p = c.blockPosition();
        if (l.canSeeSky(p) || l.getBrightness(LightLayer.BLOCK, p) > DARK || !l.getBlockState(p).isAir() || !Blocks.TORCH.defaultBlockState().canSurvive(l, p)) return;
        for (int i = 0; i < c.load().getContainerSize(); i++) if (c.load().getItem(i).is(Items.TORCH)) {
            BlockState torch = Blocks.TORCH.defaultBlockState();
            if (!l.mayInteract(c.hands(), p) || !Touch.allowed(l, p.below(), Direction.UP, c.hands())) return;
            BlockSnapshot before = BlockSnapshot.create(l.dimension(), l, p);
            l.setBlock(p, torch, 3);
            if (EventHooks.onBlockPlace(c.hands(), before, Direction.UP)) {
                l.restoringBlockSnapshots = true;
                before.restore(net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE | net.minecraft.world.level.block.Block.UPDATE_SUPPRESS_DROPS);
                l.restoringBlockSnapshots = false;
                return;
            }
            c.load().getItem(i).shrink(1);
            c.loadChanged();
            c.act(p);
            l.playSound(null, p, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
            c.mastery().learn(Job.HAUL);
            return;
        }
    }
}
