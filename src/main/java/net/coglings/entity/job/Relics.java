package net.coglings.entity.job;

import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * The part of the Harvest job that is about old things in sand and gravel, under water or on land. Its hands have to be empty, and the brush comes from where its harvest goes:
 * a brush held out to a Cogling is for its looks. There is only ever one thing in each of these blocks, so this is a helper for explorers and no farm.
 */
final class Relics {
    private static final int ASK_EVERY = 40;
    private final HarvestJob job;
    private final Cogling c;
    private int asked = -ASK_EVERY, strokes;
    private boolean there, told;

    Relics(HarvestJob job) {
        this.job = job;
        c = job.who();
    }

    void interrupt() { strokes = 0; }

    boolean hasBrush() { return c.tool().is(Tags.Items.TOOLS_BRUSH); }

    private boolean canHaveBrush() {
        if (hasBrush()) return true;
        if (!c.tool().isEmpty()) return false;
        if (c.tickCount - asked < ASK_EVERY && c.tickCount >= asked) return there;
        asked = c.tickCount;
        there = false;
        for (ItemStack s : c.load().getItems()) there |= s.is(Tags.Items.TOOLS_BRUSH);
        for (WorkPoint p : job.stores()) if (!there && job.mayUse(p.pos()) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots(); i++) there |= port.peek(i, 1).is(Tags.Items.TOOLS_BRUSH);
        return there;
    }

    @Nullable
    private static Direction bare(Level level, BlockPos pos) {
        for (Direction d : new Direction[] {Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) if (!level.getBlockState(pos.relative(d)).isSolidRender(level, pos.relative(d))) return d;
        return null;
    }

    /** Something to brush here that it can get at. Without a brush it says so. */
    boolean finds(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BrushableBlock) || !CoglingsConfig.BRUSH.get() || bare(level, pos) == null) return false;
        boolean can = canHaveBrush();
        if (can && told) c.setAt(Component.empty());
        else if (!can && !told) c.setAt(Component.translatable("create_coglings.goggles.needs_brush"));
        told = !can;
        return can;
    }

    /** One tick in front of it. True when that is the end of it. */
    boolean brush(ServerLevel level, BlockPos pos, BlockState state) {
        Direction side = bare(level, pos);
        if (side == null || !(level.getBlockEntity(pos) instanceof BrushableBlockEntity old) || !(state.getBlock() instanceof BrushableBlock kind)) return true;
        if (strokes++ % 10 != 0) return false;
        c.face(pos);
        c.swing(pos);
        level.playSound(null, pos, kind.getBrushSound(), SoundSource.BLOCKS);
        boolean done = old.brush(level.getGameTime(), c.hands(), side);
        if (!done) return strokes > 400; // ten strokes are enough for any of them
        strokes = 0;
        c.tool().hurtAndBreak(1, c, EquipmentSlot.MAINHAND);
        job.collect(level, new net.minecraft.world.phys.AABB(pos).inflate(1));
        c.award("relic");
        return true;
    }

    /** Gets the brush. Null when it has one in its hand. */
    @Nullable
    CoglingStatus fetch(Forester tools) {
        if (hasBrush()) return null;
        CoglingStatus s = tools.fetch(Tags.Items.TOOLS_BRUSH);
        return s == null ? CoglingStatus.WORKING : s;
    }
}
