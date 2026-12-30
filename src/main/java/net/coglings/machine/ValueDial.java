package net.coglings.machine;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;

/**
 * Every value box of Create and its add-ons: Rotation Speed Controller, burner and vent output, engine direction, sensor ranges, delays, bearing modes.
 * Uses the same call as Create's own packet. Filters are value boxes too, but they hold items, so they are left out.
 */
class ValueDial implements Dial {
    /** One value box. "number" counts from 1 in the order in which the block made them, which never changes. "face" is where it sits, "exact" when that is the side asked for. */
    private record Box(int number, SmartBlockEntity be, ValueSettingsBehaviour box, Direction face, boolean exact) {
        Setting now() {
            aim();
            int kept = box instanceof ScrollValueBehaviour s ? s.value : 0;
            try {
                ask(box, face, be.getBlockPos()); // Aeronautics' burner only learns the size of its steps in here
                ValueSettings v = box.getValueSettings();
                return Setting.inBox(number, v.row(), v.value());
            } finally {
                if (box instanceof ScrollValueBehaviour s) s.value = kept;
            }
        }
        /** Boxes that show on several sides share one transform, and the Gimbal Sensor keeps another number for each axis. */
        void aim() { if (box.getSlotPositioning() instanceof ValueBoxTransform.Sided s) s.fromSide(face); }
    }

    /** What came out when a machine could not do exactly what was asked (a lower limit, 40 ticks for "2 seconds"), so that nobody tries again and again. */
    private static final Map<BlockEntity, Map<Setting, Setting>> NEAREST = new WeakHashMap<>();

    private static List<ValueSettingsBehaviour> all(@Nullable BlockEntity be) {
        List<ValueSettingsBehaviour> l = new ArrayList<>();
        if (be instanceof SmartBlockEntity smart) for (BlockEntityBehaviour b : smart.getAllBehaviours())
            if (b instanceof ValueSettingsBehaviour v && !(b instanceof FilteringBehaviour)) l.add(v);
        return l;
    }

    /** The side on which the box is, preferably the one asked for. Null when it is not there at the moment. */
    @Nullable
    private static Direction faceOf(ValueSettingsBehaviour v, SmartBlockEntity be, Direction side) {
        if (!v.acceptsValueSettings() || !v.isActive()) return null;
        ValueBoxTransform slot = v.getSlotPositioning();
        BlockPos pos = be.getBlockPos();
        BlockState state = be.getBlockState();
        if (slot instanceof ValueBoxTransform.Sided sided) {
            for (int i = -1; i < 6; i++) {
                Direction d = i < 0 ? side : Direction.values()[i];
                sided.fromSide(d);
                Vec3 at = sided.getLocalOffset(be.getLevel(), pos, state);
                if (at != null && sided.testHit(be.getLevel(), pos, state, at)) return d; // its own centre counts as a hit only on a side in use
            }
            return null;
        }
        Vec3 at = slot.getLocalOffset(be.getLevel(), pos, state);
        return at == null ? null : Direction.getNearest(at.x - 0.5, at.y - 0.5, at.z - 0.5);
    }

    /** Box number n, or for 0 the one on that side, or else the first one there is. */
    @Nullable
    private static Box find(@Nullable BlockEntity be, Direction side, int n) {
        List<ValueSettingsBehaviour> l = all(be);
        Box first = null;
        for (int i = 0; i < l.size(); i++) {
            if (n > 0 && n != i + 1) continue;
            Direction face = faceOf(l.get(i), (SmartBlockEntity) be, side);
            if (face == null) continue;
            Box b = new Box(i + 1, (SmartBlockEntity) be, l.get(i), face, face == side);
            if (b.exact) return b;
            if (first == null) first = b;
        }
        return first;
    }

    /** The value box right under a click, or null. The place is that of the hit result (on a ship: in its plot, like the position). */
    @Nullable
    static Setting under(Level level, BlockPos pos, Direction side, Vec3 click) {
        BlockEntity be = level.getBlockEntity(pos);
        for (int i = all(be).size(); i > 0; i--) {
            Box b = find(be, side, i);
            if (b == null || !b.exact) continue;
            b.aim();
            if (b.box.testHit(click)) return b.now();
        }
        return null;
    }

    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return find(be, Direction.UP, 0) != null; }

    @Override
    public Setting read(Level level, BlockPos pos, Direction side) {
        Box b = find(level.getBlockEntity(pos), side, 0);
        return b == null ? null : b.now();
    }

    @Override
    public boolean slides(Level level, BlockPos pos, Direction side, Setting s) {
        Box b = find(level.getBlockEntity(pos), side, s.box());
        return b != null && !(b.box instanceof ScrollOptionBehaviour<?>);
    }

    @Override
    public Setting read(Level level, BlockPos pos, Direction side, Setting like) {
        Box b = find(level.getBlockEntity(pos), side, like.box());
        return b == null ? null : b.now();
    }

    @Override
    public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) {
        BlockEntity be = level.getBlockEntity(pos);
        Box b = find(be, side, s.box());
        if (b == null) return false;
        Setting now = b.now();
        return now.equals(s) || now.equals(NEAREST.getOrDefault(be, Map.of()).get(s));
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        Box b = find(level.getBlockEntity(pos), side, s.box());
        if (b == null || isAt(level, pos, side, s) || !b.box.mayInteract(hands) || !Touch.allowed(level, pos, b.face, hands)) return false;
        Setting before = b.now();
        ValueSettingsBoard board = board(b.box, b.face, pos);
        int line = board == null ? s.line() : Math.min(s.line(), Math.max(0, board.rows().size() - 1));
        int value = board == null ? s.value() : Math.min(s.value(), Math.max(board.maxValue(), before.value()));
        b.aim();
        b.box.setValueSettings(hands, new ValueSettings(line, value), false);
        Setting after = b.now();
        if (!after.equals(s)) {
            Map<Setting, Setting> m = NEAREST.computeIfAbsent(b.be, x -> new HashMap<>());
            if (m.size() > 32) m.clear();
            m.put(s, after);
        }
        if (after.equals(before)) return false;
        b.be.notifyUpdate(); // the Velocity Sensor doesn't tell anyone when only its direction changes
        return true;
    }

    // ------------------------------------------------------------------------------------------------ words

    /** The table that the player sees while holding the box. Made of texts and numbers only, so it works on a dedicated server; an add-on that thinks otherwise just loses its words. */
    @Nullable
    private static ValueSettingsBoard board(ValueSettingsBehaviour v, Direction side, BlockPos pos) {
        int kept = v instanceof ScrollValueBehaviour s ? s.value : 0;
        try {
            return ask(v, side, pos);
        } finally {
            if (v instanceof ScrollValueBehaviour s) s.value = kept;
        }
    }

    /** New Age's motor extension counts its value in steps from here on, which is meant for the player's screen only. Whoever calls this has to put the value back, or looking at the machine would change it. */
    @Nullable
    private static ValueSettingsBoard ask(ValueSettingsBehaviour v, Direction side, BlockPos pos) {
        try {
            return v.createBoard(null, Touch.hit(pos, side));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The same words as in that table, with the name of the line in front when the value alone would not tell the lines apart. */
    static Component words(ValueSettingsBehaviour v, Direction side, BlockPos pos, Setting s) {
        ValueSettings here = new ValueSettings(s.line(), s.value());
        ValueSettingsBoard board = board(v, side, pos);
        try {
            if (board == null) return here.format();
            Component text = board.formatter().format(here);
            if (board.rows().size() < 2 || s.line() >= board.rows().size()) return text;
            Component other = board.formatter().format(new ValueSettings(s.line() == 0 ? 1 : 0, s.value()));
            return text.equals(other) ? Component.empty().append(board.rows().get(s.line())).append(" ").append(text) : text;
        } catch (RuntimeException | LinkageError e) { // a card from elsewhere with a number that the machine doesn't have
            return here.format();
        }
    }

    @Override
    public Component describe(Level level, BlockPos pos, Direction side, Setting s) {
        Box b = find(level.getBlockEntity(pos), side, s.box());
        if (b == null) return describe(s);
        b.now();
        return words(b.box, b.face, pos, s);
    }

}
