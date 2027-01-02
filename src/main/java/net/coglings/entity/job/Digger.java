package net.coglings.entity.job;

import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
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
    /** Its pickaxe broke at work: it looks for another where the stone goes. */
    private boolean broke;

    Digger(HarvestJob job, List<WorkPoint> work) {
        this.job = job;
        this.work = work;
        c = job.who();
    }

    static boolean isPick(ItemStack s) { return s.is(ItemTags.PICKAXES); }

    void interrupt() {
        spot = null;
        blows = 0;
    }

    void save(CompoundTag t) { if (broke) t.putBoolean("BrokePick", true); }
    void load(CompoundTag t) { broke = t.getBoolean("BrokePick"); }

    /** Until somebody gives it another tool. */
    boolean wantsPick() { return broke && (broke = c.tool().isEmpty()) && CoglingsConfig.DIG.get(); }

    private boolean digs(ServerLevel level, BlockPos p, boolean beside) {
        BlockState s = level.getBlockState(p);
        return s.is(beside ? PICKED_OFF : DUG) && s.getDestroySpeed(level, p) >= 0 && c.tool().isCorrectToolForDrops(s) && job.mayUse(p) && level.mayInteract(c.hands(), p);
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
        if (!CoglingsConfig.DIG.get() || !isPick(c.tool())) return null;
        if (spot == null) {
            if (look-- > 0) return null;
            look = LOOK_EVERY;
            spot = find(level);
            blows = 0;
            if (spot == null) return null;
        }
        BlockState state = level.getBlockState(spot);
        if (!state.is(DUG) && !state.is(PICKED_OFF)) { // somebody else was faster
            interrupt();
            return CoglingStatus.WORKING;
        }
        switch (c.travel().stretch(spot)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { interrupt(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (blows % BLOW_EVERY == 0) {
            c.face(spot);
            c.swing(spot);
            level.levelEvent(2001, spot, Block.getId(state)); // chips fly
        }
        ItemStack pick = c.tool();
        float speed = Math.max(1F, pick.getDestroySpeed(state));
        if (++blows < Mth.clamp((int) (state.getDestroySpeed(level, spot) * 200F / speed) + 20, QUICKEST, SLOWEST)) return CoglingStatus.WORKING;
        BlockPos at = spot;
        interrupt();
        BlockHelper.destroyBlockAs(level, at, c.hands(), pick.copy(), 1F, drop -> job.store(level, at, drop));
        if (level.getBlockState(at) == state) { // a protection mod said no
            c.travel().avoid(at);
            return CoglingStatus.WORKING;
        }
        pick.hurtAndBreak(1, c, EquipmentSlot.MAINHAND);
        broke = c.tool().isEmpty();
        c.act(at);
        c.service().add(net.coglings.card.Job.HARVEST, 1);
        c.award("digger");
        return CoglingStatus.WORKING;
    }
}
