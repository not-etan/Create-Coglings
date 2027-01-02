package net.coglings.entity.job;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Trade;
import net.coglings.card.WorkCard;
import net.coglings.dock.Docks;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.entity.Claims;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.coglings.entity.Travel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The part of the Harvest job that is about stone that grows back: with a pickaxe in its hand, a Cogling keeps the very blocks clear that were marked,
 * which is what a cobblestone or basalt generator, a puddle that freezes or an obsidian maker needs. Crystals are taken off the block that was marked.
 * Only the kinds in the block tags are dug, so a mark in the middle of a field costs nobody their floor. In cobblestone it is slower than a Mechanical Drill at 32 RPM, and the pickaxe wears.
 */
final class Digger {
    /** What is dug out when it turns up at a mark, and what is taken off the sides of a marked block. */
    static final TagKey<Block> DUG = TagKey.create(Registries.BLOCK, Coglings.id("dug")), PICKED_OFF = TagKey.create(Registries.BLOCK, Coglings.id("dug_beside"));
    private static final int LOOK_EVERY = 10, BLOW_EVERY = 9, QUICKEST = 30, SLOWEST = 400;
    private final HarvestJob job;
    private final Cogling c;
    private final List<WorkPoint> work;
    @Nullable private BlockPos spot;
    private int blows, look, next;
    final Ground ground;
    private final Swing swing;
    private final Supply supply;
    /** A quarry, an ore or a relic under the ground: what is dug though it isn't marked itself. */
    private boolean special;
    /** What is still to come of the vein that it is at. */
    private final List<BlockPos> vein = new ArrayList<>();
    private int followed, scan, calm;
    /** The holes it has dug to get at something, the last one first. */
    private final Deque<BlockPos> holes = new ArrayDeque<>();
    private static final int CELLS = 320, VEIN = 32, DEEP = 6, HOLES = 64, HOSE = 6;
    private static final double JACKHAMMER_COST = 2;
    /** Its pickaxe broke at work: it looks for another where the stone goes. */
    private boolean broke;

    Digger(HarvestJob job, List<WorkPoint> work) {
        this.job = job;
        this.work = work;
        c = job.who();
        ground = new Ground(c);
        swing = new Swing(c);
        supply = new Supply(c, job, job.stores());
    }

    static boolean isPick(ItemStack s) { return s.is(ItemTags.PICKAXES); }

    void interrupt() {
        spot = null;
        blows = 0;
    }

    void save(CompoundTag t) {
        if (broke) t.putBoolean("BrokePick", true);
        ground.save(t);
    }
    void load(CompoundTag t) {
        broke = t.getBoolean("BrokePick");
        ground.load(t);
    }

    /** Until somebody gives it another tool. */
    boolean wantsPick() { return !c.is(Specialty.JACKHAMMER) && broke && (broke = c.tool().isEmpty()) && CoglingsConfig.DIG.get(); }

    private boolean digs(ServerLevel level, BlockPos p, boolean beside) {
        BlockState s = level.getBlockState(p);
        return s.is(beside ? PICKED_OFF : DUG) && s.getDestroySpeed(level, p) >= 0 && tool(s).isCorrectToolForDrops(s) && job.mayUse(p) && level.mayInteract(c.hands(), p);
    }

    /** The marks in turn, so that one generator doesn't keep it from the others. */
    @Nullable
    private BlockPos find(ServerLevel level) {
        for (int n = 0; n < work.size(); n++) {
            BlockPos p = work.get((next + n) % work.size()).pos();
            if (!level.isLoaded(p)) continue;
            BlockPos found = digs(level, p, false) ? p : null;
            for (Direction d : Direction.values()) if (found == null && digs(level, p.relative(d), true)) found = p.relative(d);
            if (found != null) {
                next = (next + n + 1) % work.size();
                return found;
            }
        }
        return null;
    }

    /** One tick with a pickaxe in its hand. Null when there is nothing to dig. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        boolean marks = isPick(c.tool()) || c.is(Specialty.JACKHAMMER), more = c.is(Specialty.EARTH_SCOOP) || c.is(Specialty.TREASURE_COMPASS);
        ground.lights(level, job.stores(), spot != null && special);
        if (!CoglingsConfig.DIG.get() || !marks && !more) return null;
        if (spot == null) {
            if (look-- > 0) return null;
            look = LOOK_EVERY;
            special = false;
            spot = marks && !isQuarry() ? find(level) : null;
            blows = 0;
            if (spot == null && more) {
                spot = c.tickCount % 40 < LOOK_EVERY && !c.isPassenger() ? wayOut(level) : null;
                if (spot == null) spot = c.isFull() ? null : c.is(Specialty.TREASURE_COMPASS) && c.trade() == Trade.MINER ? ore(level) : c.trade() == Trade.MINER ? quarry(level) : relic(level);
                if (spot != null && (!Claims.claim(level, spot, c.getUUID()) || !level.mayInteract(c.hands(), spot))) {
                    c.travel().avoid(spot);
                    spot = null;
                }
                if (bared != null) spot = null;
                special = spot != null;
                if (plugged) {
                    plugged = false;
                    return CoglingStatus.WORKING;
                }
            }
            if (spot == null) return null;
        }
        BlockState state = level.getBlockState(spot);
        if (special ? !state.is(Ground.NATURAL) && !state.is(Ground.ORES) || !level.getFluidState(spot).isEmpty() : !state.is(DUG) && !state.is(PICKED_OFF)) { // somebody else was faster
            interrupt();
            return CoglingStatus.WORKING;
        }
        switch (special ? reach(spot) : c.travel().stretch(spot)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { interrupt(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (blows % BLOW_EVERY == 0) {
            c.face(spot);
            c.swing(spot);
            level.levelEvent(2001, spot, Block.getId(state)); // chips fly
        }
        ItemStack pick = tool(state);
        float speed = Math.max(1F, pick.getDestroySpeed(state));
        int ticks = swing.time(Mth.clamp((int) (state.getDestroySpeed(level, spot) * 200F / speed) + 20, QUICKEST, SLOWEST));
        if (c.is(Specialty.JACKHAMMER)) {
            c.spend(JACKHAMMER_COST);
            if (c.knows(Talent.FULL_STEAM)) ticks /= 2;
            if (c.tickCount % 20 == 0) hose(level);
            if (blows % 4 == 0) steam(level, state);
        }
        if (++blows < ticks) return CoglingStatus.WORKING;
        BlockPos at = spot;
        interrupt();
        Claims.release(level, at, c.getUUID());
        boolean gravel = c.knows(Talent.GRAVEL);
        if (!ground.dig(level, at, pick.copy(), special, drop -> job.store(level, at, gravel ? Ground.gravel(drop) : drop))) { // a protection mod said no
            c.travel().refuse(at);
            return CoglingStatus.WORKING;
        }
        swing.blow();
        if (pick == c.tool()) {
            pick.hurtAndBreak(1, c, EquipmentSlot.MAINHAND);
            broke = c.tool().isEmpty();
        }
        if (special) dug(level, at, state);
        if (c.is(Specialty.JACKHAMMER)) c.award("step/jackhammer");
        c.act(at);
        c.service().add(net.coglings.card.Job.HARVEST, 1);
        c.award("digger");
        return CoglingStatus.WORKING;
    }

    // ------------------------------------------------------------------------------------------------ with an Earth Scoop, a Treasure Compass or a Jackhammer

    /** What it digs this with. A scoop and a jackhammer are their own tools, and never wear. */
    private ItemStack tool(BlockState s) {
        if (c.is(Specialty.JACKHAMMER)) return new ItemStack(c.knows(Talent.HARD_BIT) ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE);
        if (special && c.is(Specialty.EARTH_SCOOP)) return Ground.tool(s);
        return isPick(c.tool()) ? c.tool() : ItemStack.EMPTY;
    }

    /** AIR_HOSE: a dock that is this near winds it while it works. */
    private void hose(ServerLevel level) {
        if (!c.knows(Talent.AIR_HOSE) || c.tension() > 0.9 * c.maxTension()) return;
        BlockPos p = Docks.nearest(level, c.position(), HOSE, q -> true, WindingDockBlockEntity::canWind);
        if (p == null || !(Docks.at(level, p) instanceof WindingDockBlockEntity be) || be.isAsked()) return;
        c.setTension(c.tension() + be.wind(c.maxTension() - c.tension(), 400));
        Vec3 from = p.getCenter(), way = c.position().add(0, 0.6, 0).subtract(from);
        for (int i = 1; i < 6; i++) level.sendParticles(ParticleTypes.CLOUD, from.x + way.x * i / 6, from.y + way.y * i / 6, from.z + way.z * i / 6, 1, 0.02, 0.02, 0.02, 0);
    }

    private void steam(ServerLevel level, BlockState s) {
        level.sendParticles(ParticleTypes.POOF, c.getX(), c.getY() + 0.5, c.getZ(), 1, 0.15, 0.1, 0.15, 0.01);
        level.playSound(null, spot, s.getSoundType(level, spot, c).getHitSound(), SoundSource.BLOCKS, 0.5F, 1.4F);
    }

    /** With a scoop, and an area between two corners: all of it goes. */
    private boolean isQuarry() { return c.is(Specialty.EARTH_SCOOP) && job.card.hasCorners() && c.trade() == Trade.MINER; }

    private boolean plugged;
    @Nullable private BlockPos bared;

    /** A relic that is ready for the brush now. */
    @Nullable
    BlockPos bared() {
        BlockPos p = bared;
        bared = null;
        return p;
    }

    /** The highest layer first. Along one long side a stair is left, a step down for each block, so that it always gets out again, and the pit is never deeper than that. */
    @Nullable
    private BlockPos quarry(ServerLevel level) {
        if (!isQuarry()) return null;
        for (WorkCard.Area a : job.areas) {
            boolean along = a.wide() >= a.deep();
            int steps = Math.max(a.wide(), a.deep());
            for (int down = 0; down < Math.min(steps, a.max().getY() - a.min().getY() + 1); down++) {
                BlockPos best = null;
                double least = Double.MAX_VALUE;
                for (int x = 0; x < a.wide(); x++) for (int z = 0; z < a.deep(); z++) {
                    if ((along ? z : x) == 0 && (along ? x : z) < down) continue; // the stair
                    BlockPos p = new BlockPos(a.min().getX() + x, a.max().getY() - down, a.min().getZ() + z);
                    BlockState s = level.getBlockState(p);
                    if (c.knows(Talent.FILL_IN) && !s.getFluidState().isEmpty() && s.canBeReplaced() && supply.held(Ground::isEarth) > 0 && job.mayUse(p) && p.closerThan(c.blockPosition(), 5) && ground.fill(level, p, supply)) { // plugged, and dug out again
                        plugged = true;
                        return null;
                    }
                    if (s.isAir() || !job.mayUse(p) || !Claims.isFree(level, p, c.getUUID()) || !ground.mayDig(level, p) && !(c.knows(Talent.FILL_IN) && isWet(level, p, s))) continue;
                    double d = p.distToCenterSqr(c.position()) + (p.equals(c.blockPosition().below()) ? 100 : 0);
                    if (d < least) {
                        least = d;
                        best = p;
                    }
                }
                if (best != null && !Ground.isDry(level, best)) {
                    plug(level, best);
                    return null;
                }
                if (best != null) return best;
            }
        }
        return null;
    }

    private boolean isWet(ServerLevel level, BlockPos p, BlockState s) { return s.is(Ground.NATURAL) && !Ground.isDry(level, p) && supply.held(Ground::isEarth) > 0; }

    /** What lies down in a hole it gets at from the edge, and what is over its head from below. A quarry has a stair. */
    Travel.Result reach(BlockPos p) {
        int down = c.blockPosition().getY() - p.getY();
        if (down <= -2 && !isQuarry()) return c.travel().above(p);
        return down >= 2 && !isQuarry() ? c.travel().near(p, Math.max(4, down + 3.5)) : c.travel().to(p);
    }

    private static final int ROOM = 24;

    /** Down in a hole with no way out, it cuts itself a step into the side. Null if it isn't in one. */
    @Nullable
    private BlockPos wayOut(ServerLevel level) {
        if (!c.onGround()) return null;
        Deque<BlockPos> next = new ArrayDeque<>(List.of(c.blockPosition()));
        List<BlockPos> seen = new ArrayList<>(next);
        BlockPos step = null;
        while (!next.isEmpty()) {
            BlockPos p = next.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (!isOpen(level, q)) {
                    if (isOpen(level, q.above()) && isOpen(level, p.above())) q = q.above();
                    else {
                        BlockPos wall = !isOpen(level, p.above()) ? p.above() : q.above();
                        if (step == null && ground.mayDig(level, wall) && ground.mayDig(level, q) && c.inWorkRange(wall) && !c.travel().isAvoided(wall) && Claims.isFree(level, wall, c.getUUID())) step = wall;
                        continue;
                    }
                }
                while (isOpen(level, q.below()) && q.getY() > p.getY() - 3) q = q.below();
                if (seen.contains(q)) continue;
                if (seen.size() >= ROOM) return null;
                seen.add(q);
                next.add(q);
            }
        }
        return step;
    }

    private static boolean isOpen(ServerLevel level, BlockPos p) { return level.getBlockState(p).getCollisionShape(level, p).isEmpty(); }

    /** FILL_IN: what would run into its pit is stopped up first. */
    private void plug(ServerLevel level, BlockPos p) {
        plugged = true;
        for (Direction d : Direction.values()) {
            BlockPos q = p.relative(d);
            if (level.getFluidState(q).isEmpty()) continue;
            if (!level.getBlockState(q).canBeReplaced() || c.travel().near(q, 4.5) == Travel.Result.FAILED) {
                c.travel().avoid(p);
                return;
            }
            if (q.distToCenterSqr(c.position()) > 5 * 5) return; // on its way
            if (!ground.fill(level, q, supply)) c.travel().avoid(p);
            return;
        }
    }

    /** The outermost of the blocks of rock before it, from the side with the fewest of them, and of those the nearest that it can get at. Itself if it lies open, null if it is too deep. */
    @Nullable
    private BlockPos way(ServerLevel level, BlockPos pos, int deep) {
        BlockPos best = null;
        int least = Integer.MAX_VALUE;
        for (Direction d : Direction.values()) for (int k = 1; k <= Math.min(deep, least) + 1; k++) {
            BlockPos q = pos.relative(d, k);
            if (!level.getBlockState(q).isSolidRender(level, q)) {
                BlockPos face = pos.relative(d, k - 1);
                if (!level.getFluidState(q).isEmpty() || c.travel().isAvoided(face) || k - 1 == least && face.distSqr(c.blockPosition()) >= best.distSqr(c.blockPosition())) break;
                least = k - 1;
                best = face;
                break;
            }
            if (!level.getBlockState(q).is(Ground.NATURAL) || !Ground.isDry(level, q) || !level.mayInteract(c.hands(), q)) break;
        }
        return best;
    }

    private boolean isOre(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.is(Ground.ORES) && c.tool().isCorrectToolForDrops(s) && job.mayUse(p) && Claims.isFree(level, p, c.getUUID()) && Ground.isDry(level, p) && level.mayInteract(c.hands(), p);
    }

    /** With a compass and a pickaxe: the rest of the vein, or the nearest ore among those it has looked at just now. */
    @Nullable
    private BlockPos ore(ServerLevel level) {
        if (!isPick(c.tool())) return null;
        int deep = c.knows(Talent.TUNNELS) ? 4 : c.knows(Talent.DEEP_NEEDLE) ? 1 : 0;
        vein.removeIf(p -> !isOre(level, p));
        BlockPos best = null;
        for (BlockPos p : vein) if ((best == null || p.distSqr(c.blockPosition()) < best.distSqr(c.blockPosition())) && way(level, p, deep) instanceof BlockPos q) best = q;
        if (best != null) return best;
        followed = 0;
        for (int n = 0; n < CELLS; n++) {
            BlockPos p = cell(3, 1);
            if (p != null && isOre(level, p) && way(level, p, deep) instanceof BlockPos q && (best == null || q.distSqr(c.blockPosition()) < best.distSqr(c.blockPosition()))) best = q;
        }
        if (best != null) c.award("step/compass");
        return best;
    }

    /** One place of its areas after the other, from a few blocks above to a few below. Null where it starts over. */
    @Nullable
    private BlockPos cell(int above, int below) {
        int all = 0;
        for (WorkCard.Area a : job.areas) {
            int size = a.wide() * a.deep() * (a.max().getY() - a.min().getY() + 1 + above + below);
            if (scan < all + size) {
                int i = scan++ - all, floor = a.wide() * a.deep();
                return a.min().offset(i % a.wide(), i / floor - below, i / a.wide() % a.deep());
            }
            all += size;
        }
        scan = 0;
        return null;
    }

    /** What lies over a relic, from the top. With a compass it finds those that aren't so deep, a scoop clears away more. */
    @Nullable
    private BlockPos relic(ServerLevel level) {
        int deep = c.is(Specialty.EARTH_SCOOP) ? DEEP : c.knows(Talent.TUNNELS) ? 2 * DEEP : c.knows(Talent.DEEP_NEEDLE) ? DEEP : DEEP / 2;
        BlockPos best = null;
        boolean any = false, round = false;
        for (int n = 0; n < CELLS; n++) {
            BlockPos p = cell(3, deep + 1);
            round |= p == null;
            if (p == null || !(level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.BrushableBlock)) continue;
            any = true;
            if (Relics.bare(level, p) != null) {
                if (job.mayUse(p) && c.tool().is(net.neoforged.neoforge.common.Tags.Items.TOOLS_BRUSH) && level.mayInteract(c.hands(), p)) bared = p; // further down than it would look for one
                continue;
            }
            BlockPos top = p;
            int k = 0;
            while (k <= deep && level.getBlockState(top.above()).isSolidRender(level, top.above())) {
                top = top.above();
                k++;
            }
            if (k == 0 || k > deep || !job.mayUse(top) || !Claims.isFree(level, top, c.getUUID()) || !ground.mayDig(level, top)) continue;
            if (best == null || top.distSqr(c.blockPosition()) < best.distSqr(c.blockPosition())) best = top;
        }
        calm = any || best != null ? 0 : calm + 1;
        if (best == null && calm > 12 && c.knows(Talent.FILL_IN) && !holes.isEmpty()) return fillUp(level);
        return best;
    }

    /** With nothing left to brush, its holes are filled again, from the bottom. */
    @Nullable
    private BlockPos fillUp(ServerLevel level) {
        BlockPos p = holes.peek();
        if (!Ground.isHole(level, p) || Ground.earthIn(supply) == null) {
            holes.pop();
            return null;
        }
        plugged = true;
        if (supply.fetch(Ground::isEarth, Ground::isEarth, 1, 16) != null) return null;
        if (c.blockPosition().equals(p)) c.travel().near(p.above(2).north(2), 1.5);
        else if (c.travel().near(p, 4) == Travel.Result.FAILED || p.distToCenterSqr(c.position()) < 5 * 5 && !ground.fill(level, p, supply)) holes.pop();
        return null;
    }

    private void dug(ServerLevel level, BlockPos at, BlockState was) {
        if (c.is(Specialty.EARTH_SCOOP)) {
            c.award("step/scoop");
            if (c.knows(Talent.WIDE_SCOOP)) {
                int more = 0;
                for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1))) {
                    if (more >= 2 || c.isFull() || q.equals(at) || q.equals(c.blockPosition().below()) || !isToGo(q) || !ground.mayDig(level, q) || !job.mayUse(q) || !Claims.isFree(level, q, c.getUUID())) continue;
                    BlockPos p = q.immutable();
                    if (!ground.dig(level, p, Ground.tool(level.getBlockState(p)), true, drop -> job.store(level, p, drop))) {
                        c.travel().refuse(p);
                        continue;
                    }
                    more++;
                    c.spend(CoglingsConfig.ACTION_COST.get());
                }
                if (more > 0) c.service().add(net.coglings.card.Job.HARVEST, more);
            }
        }
        if (c.trade() == Trade.RELIC_HUNTER) {
            if (holes.size() < HOLES) holes.push(at);
            return;
        }
        if (!was.is(Ground.ORES) || !c.knows(Talent.FULL_VEIN)) return;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) if (followed < VEIN && !vein.contains(q) && isOre(level, q)) {
            vein.add(q.immutable());
            followed++;
        }
    }

    /** Of the quarry, and not of its stair. Beside a relic nothing more goes than has to. */
    private boolean isToGo(BlockPos q) {
        if (!isQuarry()) return false;
        for (WorkCard.Area a : job.areas) {
            if (q.getX() < a.min().getX() || q.getX() > a.max().getX() || q.getZ() < a.min().getZ() || q.getZ() > a.max().getZ() || q.getY() > a.max().getY() || q.getY() < a.min().getY()) continue;
            boolean along = a.wide() >= a.deep();
            int side = along ? q.getZ() - a.min().getZ() : q.getX() - a.min().getX(), k = along ? q.getX() - a.min().getX() : q.getZ() - a.min().getZ();
            if (side != 0 || k >= a.max().getY() - q.getY()) return true;
        }
        return false;
    }
}
