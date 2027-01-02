package net.coglings.entity.job;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.speedController.SpeedControllerBlockEntity;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockBehaviour;
import java.util.concurrent.ConcurrentHashMap;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.CoglingsConfig;
import net.coglings.card.PointMode;
import net.coglings.card.PunchCardItem;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Logbook;
import net.coglings.entity.Orders;
import net.coglings.entity.Roll;
import net.coglings.entity.Steps;
import net.coglings.machine.Dial;
import net.coglings.machine.Dials;
import net.coglings.machine.Setting;
import net.coglings.machine.Touch;
import net.coglings.card.Words;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Runs machines. A station with settings is put at them, one without is simply clicked.
 * Without a lookout everything happens at the interval on the card, and two settings take turns. With one, its signal decides: on means the first setting, off the second.
 * Copies of a card make a crew: every station is worked by one Cogling at a time, and the logbook tells the others what is done.
 */
public class OperateJob extends WorkJob {
    public static final TagKey<Block> IGNORED = TagKey.create(Registries.BLOCK, Coglings.id("not_operable"));
    /** What to do at a station. Without a dial: click it, or give it the filter of the model. */
    private record Task(WorkPoint at, @Nullable Dial dial, @Nullable Setting to, int which) {}

    private static final int FILTER = 2, FAR = 16, NEAR = 6, LOOK_EVERY = 5, FINISH = 8, GRACE = 60, TRIES = 40, STEP_ASIDE = 60, PATIENCE = 20 * 20;
    private static final long LONG_AGO = Long.MIN_VALUE / 4;
    private final int number, marks;
    /** For cards that work in order; empty otherwise. */
    private final List<Stage> stages;
    private boolean stuck;

    /** What the lookout says. Null without one, or as long as it can't be seen. */
    @Nullable private Orders.Order order;
    private long settledFor;
    /** Stations that have been at their setting since the last order. When a player changes one of those, they get a moment before it is put back. */
    private final Map<BlockPos, Long> settled = new HashMap<>();
    /** Stations that a player has their hands on. */
    private final Map<BlockPos, Long> yielded = new HashMap<>();

    @Nullable private Task task;
    /** Where to wait for the next order. */
    @Nullable private BlockPos stand;
    private Direction standSide = Direction.UP;
    private int index, look, pace, tries;
    private boolean started;

    public OperateJob(Cogling c, WorkCard card) {
        super(c, card);
        stages = card.inOrder() ? card.steps().stream().map(Stage::new).toList() : List.of();
        number = card.number();
        marks = card.marks();
    }

    @Override
    public void interrupt() {
        super.interrupt();
        left = c.level().getGameTime();
        drop();
        settleAt(null);
    }

    @Override
    public void save(CompoundTag t) {
        if (model > 0) t.putInt("Model", model);
        if (isRolled()) t.put("Roll", order.roll().save());
    }

    @Override
    public void load(CompoundTag t) {
        model = Math.clamp(t.getInt("Model"), 0, Math.max(0, work.size() - 1));
        if (t.contains("Roll")) kept = t.getCompound("Roll");
    }

    private void drop() {
        if (task != null && !task.at.pos().equals(stand)) Claims.release(c.level(), task.at.pos(), c.getUUID());
        task = null;
        started = false;
        pace = tries = 0;
        c.setCrank(null);
    }

    private void settleAt(@Nullable BlockPos pos) {
        if (stand != null && !stand.equals(pos)) Claims.release(c.level(), stand, c.getUUID());
        stand = pos;
    }

    // ------------------------------------------------------------------------------------------------ the lookout

    /** The signal of the lookout, or -1 without one. */
    public int signal() { return order == null ? -1 : order.signal(); }

    @Override
    public Component sees() {
        if (lookout == null || order == null) return Component.empty();
        if (watch != null && watch.last != null && c.is(Specialty.LOAD_GAUGE) && isRolled()) return Component.translatable("create_coglings.goggles.load" + (order.roll().lowered() > 0 ? "_low" : ""), Math.round(watch.last.stress()), Math.round(watch.last.capacity()), order.roll().lowered());
        return Component.translatable("create_coglings.goggles.signal", Words.name(c.level(), lookout), order.signal());
    }

    /** Every tick, also on the way to a dock: a bell rings for only a second. */
    @Override
    public void observe() {
        if (c.tickCount % 10 == 0 && copies()) findModel();
        if (lookout == null) return;
        ServerLevel level = (ServerLevel) c.level();
        long now = level.getGameTime();
        Orders.Order heard = Orders.of(level, lookout.pos(), number);
        if (!heard.isHeard(now)) {
            int signal = sight(lookout);
            if (signal < 0) return;
            boolean on = says(lookout, signal);
            Logbook.Entry then = Logbook.last(level, lookout.pos(), marks);
            // a restart in the middle of an order; and a list that has to be worked off is worked off from the start for a new crew
            if (heard.isNew()) heard.resume(then != Logbook.NEVER && then.which() == 0 == on ? then.when() : on && !stages.isEmpty() ? now : Long.MIN_VALUE);
            heard.hear(now, signal, on, lookout.isInverted());
            if (heard.since() == now) Logbook.write(level, lookout.pos(), marks, heard.isOn() ? 0 : 1);
        }
        order = heard;
        if (order.since() != settledFor) { // a new order
            settledFor = order.since();
            settled.clear();
            look = 0;
            if (task != null && !started) drop(); // chosen for the order before
        }
        if (stages.isEmpty()) roll(level, now);
    }

    // ------------------------------------------------------------------------------------------------ each machine by itself

    @Nullable private LoadWatch watch;
    @Nullable private CompoundTag kept;
    private long rolled = Long.MIN_VALUE;

    private boolean isRolled() { return order != null && order.roll().isRuled(c.level().getGameTime()); }

    /** A Signal Book or a Load Gauge: not one order for all of them, but one for each. */
    private void roll(ServerLevel level, long now) {
        Roll roll = order.roll();
        boolean book = c.is(Specialty.SIGNAL_BOOK), gauge = !book && c.is(Specialty.LOAD_GAUGE) && now % 20 == 0 && ticking(lookout.pos()) && level.getBlockEntity(lookout.pos()) instanceof KineticBlockEntity;
        if (book || gauge) {
            if (kept != null) roll.load(kept);
            boolean fresh = kept == null && !roll.isRuled(now);
            kept = null;
            if (roll.rule(now, c.getUUID(), work.size())) {
                if (book) call(roll, now, fresh);
                else {
                    if (watch == null) watch = new LoadWatch(c);
                    watch.second(Shafts.at(level, lookout.pos(), null), roll, work, task == null && work.stream().allMatch(p -> want(p) == null));
                }
            }
        }
        if (roll.changed() != rolled && roll.isRuled(now)) {
            rolled = roll.changed();
            settled.clear();
            look = 0;
            if (task != null && !started) drop();
        }
    }

    /** The signal is a number, and that machine on the card is meant. On a card that follows the signal it can also mean so many of them. */
    private void call(Roll roll, long now, boolean fresh) {
        int n = order.steadySignal();
        if (c.knows(Talent.STEP_BY_STEP)) {
            boolean next = n > 0 && !roll.high;
            roll.high = n > 0;
            if (next) roll.turn = roll.turn % work.size() + 1;
            if (n > 0) n = roll.turn;
        }
        if (n == 0 && c.knows(Talent.GOOD_MEMORY)) n = roll.called;
        roll.called = n;
        boolean many = card.signal() == WorkCard.FOLLOW && c.knows(Talent.FIRST_TO_LAST);
        boolean waits = false; // the new one has to run before the old one stops
        for (int i = 0; i < work.size(); i++) if (many ? i < n : i + 1 == n) {
            roll.set(i, 0, now, fresh);
            waits |= c.knows(Talent.SOFT_CHANGE) && !fresh && usable(work.get(i).pos()) && (task != null && task.at == work.get(i) || want(work.get(i)) != null) && now - roll.since(i) < PATIENCE;
        }
        for (int i = 0; i < work.size(); i++) if (!(many ? i < n : i + 1 == n) && !waits) roll.set(i, Roll.LOW, now, fresh);
    }

    private boolean isOn(WorkPoint p) { return isRolled() ? order.roll().level(work.indexOf(p)) < Roll.LOW : order.isOn(); }
    private long since(WorkPoint p) { return isRolled() ? order.roll().since(work.indexOf(p)) : order.since(); }

    // ------------------------------------------------------------------------------------------------ with a Pantograph

    /** How a machine is set, filter and all. */
    private record Look(@Nullable Setting at, ItemStack filter) {
        boolean isLike(Look o) { return java.util.Objects.equals(at, o.at) && ItemStack.matches(filter, o.filter); }
    }

    /** Which of the marks the others are set like. */
    private int model;
    private final Map<BlockPos, Look> looks = new HashMap<>();
    @Nullable private Look goal;

    /** The first machine on the card is the model for all others of its kind. */
    private boolean copies() { return stages.isEmpty() && work.size() > 1 && c.is(Specialty.PANTOGRAPH); }

    private boolean isThere(WorkPoint p) { return ticking(p.pos()) && c.isWhereMarked(p.pos()); }

    private Look lookAt(WorkPoint p) {
        ServerLevel level = (ServerLevel) c.level();
        Dial d = p.settings().isEmpty() ? null : Dials.of(level, p.pos(), p.settings().get(0));
        FilteringBehaviour f = c.knows(Talent.FILTER_COPY) ? BlockEntityBehaviour.get(level, p.pos(), FilteringBehaviour.TYPE) : null;
        return new Look(d == null || d.isTurn() ? null : d.read(level, p.pos(), p.side(), p.settings().get(0)), f == null ? ItemStack.EMPTY : f.getFilter(p.side()).copyWithCount(Math.max(1, f.count)));
    }

    private void findModel() {
        if (!c.knows(Talent.LAST_TOUCH)) model = 0;
        else for (int i = 0; i < work.size(); i++) {
            WorkPoint p = work.get(i);
            if (!isThere(p) || started && p == task.at) continue;
            Dial d = p.settings().isEmpty() ? null : Dials.of(c.level(), p.pos(), p.settings().get(0));
            if (d != null && (d.isHeld(c.level(), p.pos()) || d.isBusy(c.level(), p.pos()))) continue; // until it is let go
            Look now = lookAt(p), was = looks.put(p.pos().immutable(), now);
            if (was != null && !was.isLike(now)) model = i;
        }
        WorkPoint m = work.get(model);
        if (!isThere(m)) return;
        Look now = lookAt(m);
        if (goal != null && goal.isLike(now)) return;
        goal = now;
        settled.clear();
        look = 0;
        if (task != null && !started) drop();
    }

    @Nullable
    private Task copy(ServerLevel level, WorkPoint p, long now) {
        WorkPoint m = work.get(model);
        BlockPos pos = p.pos();
        if (p.equals(m) || !isThere(m) || lookout != null && !order.isOn() || yielded.getOrDefault(pos, 0L) > now || level.getBlockState(pos).getBlock().getClass() != level.getBlockState(m.pos()).getBlock().getClass()) return null;
        boolean same = true;
        if (!p.settings().isEmpty() && !m.settings().isEmpty()) {
            Setting its = p.settings().get(0), like = m.settings().get(0);
            Dial dial = Dials.of(level, pos, its);
            if (dial != null && dial == Dials.of(level, m.pos(), like) && !dial.isTurn() && its.box() == like.box() && dial.read(level, m.pos(), m.side(), like) instanceof Setting there) {
                Setting to = c.knows(Talent.MIRROR) ? mirrored(level, pos, dial, there) : there;
                same = dial.isAt(level, pos, p.side(), to);
                if (!same && now - settled.getOrDefault(pos, LONG_AGO) >= GRACE) return new Task(p, dial, to, 0);
            }
        }
        if (isOtherFilter(level, m, p) && now - settled.getOrDefault(pos, LONG_AGO) >= GRACE) return new Task(p, null, null, FILTER);
        if (same) settled.put(pos.immutable(), now);
        return null;
    }

    /** The other way round: off for on, left for right. What has no other way is set the same. */
    private static Setting mirrored(ServerLevel level, BlockPos pos, Dial dial, Setting s) {
        if (level.getBlockEntity(pos) instanceof SpeedControllerBlockEntity) return new Setting(s.row() ^ 1, s.value()); // its two lines are the two ways it can turn
        return dial.slides(level, pos, Direction.UP, s) || !(dial.opposite(s) instanceof Setting o) ? s : o;
    }

    /** Only plain things: a list or attribute filter is an item that someone has made, and there is only one of it. */
    private boolean isOtherFilter(ServerLevel level, WorkPoint m, WorkPoint p) {
        if (!c.knows(Talent.FILTER_COPY)) return false;
        FilteringBehaviour from = BlockEntityBehaviour.get(level, m.pos(), FilteringBehaviour.TYPE), to = BlockEntityBehaviour.get(level, p.pos(), FilteringBehaviour.TYPE);
        if (from == null || to == null) return false;
        ItemStack a = from.getFilter(m.side()), b = to.getFilter(p.side());
        return !(a.getItem() instanceof FilterItem) && !(b.getItem() instanceof FilterItem) && (!ItemStack.isSameItemSameComponents(a, b) || !a.isEmpty() && from.isCountVisible() && (from.count != to.count || from.upTo != to.upTo));
    }

    private void copyFilter(ServerLevel level, WorkPoint p) {
        WorkPoint m = work.get(model);
        if (!isThere(m) || !isOtherFilter(level, m, p)) return;
        if (!Touch.allowed(level, p.pos(), p.side(), c.hands())) {
            c.travel().avoid(p.pos());
            return;
        }
        FilteringBehaviour from = BlockEntityBehaviour.get(level, m.pos(), FilteringBehaviour.TYPE), to = BlockEntityBehaviour.get(level, p.pos(), FilteringBehaviour.TYPE);
        ItemStack a = from.getFilter(m.side());
        if (!ItemStack.isSameItemSameComponents(a, to.getFilter(p.side())) && !to.setFilter(p.side(), a.copy())) {
            c.travel().avoid(p.pos());
            return;
        }
        to.count = from.count;
        to.upTo = from.upTo;
        to.blockEntity.setChanged();
        to.blockEntity.sendData();
    }

    /** The masterstroke of a Copyist: one movement, and all of them are done. */
    private void others(ServerLevel level) {
        if (!copies() || !c.knows(Talent.ALL_AT_ONCE)) return;
        for (WorkPoint p : work) {
            if (!isInSight(p.pos()) || !(want(p) instanceof Task t) || t.dial != null && (t.dial.notch() > 0 || t.dial.isHeld(level, p.pos())) || !Claims.claim(level, p.pos(), c.getUUID())) continue;
            c.spend(CoglingsConfig.ACTION_COST.get());
            if (t.dial == null) copyFilter(level, p);
            else if (!t.dial.write(level, p.pos(), p.side(), t.to, c.hands())) yielded.put(p.pos(), level.getGameTime() + STEP_ASIDE);
            looks.put(p.pos().immutable(), lookAt(p));
            Claims.release(level, p.pos(), c.getUUID());
        }
        emptyPockets(c.hands());
    }

    /** Some masters needn't walk up to a machine. */
    private boolean isInSight(BlockPos pos) {
        int far = c.knows(Talent.ALL_AT_ONCE) || c.knows(Talent.LONG_ARM) ? FAR : c.knows(Talent.LONG_REACH) ? NEAR : 0;
        return far > 0 && c.travel().seenFrom(pos).distanceToSqr(Vec3.atCenterOf(pos)) < far * far;
    }

    // ------------------------------------------------------------------------------------------------ what to do

    /** An order it has not carried out yet, or a machine whose time has come. */
    @Override
    public boolean calls() {
        if (lookout != null && !copies()) return order != null && (order.since() > left || isRolled() && order.roll().changed() > left);
        for (WorkPoint p : work) if (want(p) != null) return true;
        return false;
    }

    /** What is done in order is seen through to its end. */
    @Override public boolean mayLeave() { return stages.isEmpty() || order == null || !order.isOn(); }

    /** Up to when it knows what was ordered. */
    private long left = Long.MIN_VALUE;

    /** Out of reach for someone in a seat, or holding on to a steep deck. */
    private boolean cannotGet(BlockPos pos) { return !isInSight(pos) && (c.isPassenger() || c.aboard().isHeld()) && !c.travel().inReach(pos) && !c.travel().stretchesTo(pos); }

    /** What this station needs right now, or null. */
    @Nullable
    private Task want(WorkPoint p) {
        BlockPos pos = p.pos();
        if (!usable(pos) || cannotGet(pos)) return null;
        ServerLevel level = (ServerLevel) c.level();
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return null;
        long now = level.getGameTime();
        if (copies()) return copy(level, p, now);
        Logbook.Entry last = Logbook.last(level, pos, marks);
        boolean due = lookout != null ? last.when() < since(p) : now - last.when() >= card.interval() * 20L;
        if (p.settings().isEmpty()) {
            if (!due || lookout != null && !isOn(p)) return null;
            return canPress(level, pos, state, p.side()) ? new Task(p, null, null, 0) : null;
        }
        Setting a = p.settings().get(0), b = p.settings().size() > 1 ? p.settings().get(1) : null;
        Dial dial = Dials.of(level, pos, a);
        if (dial == null) return null;
        if (dial.isTurn()) {
            int which = lookout != null ? isOn(p) ? 0 : 1 : last.which() == 0 && b != null ? 1 : 0;
            boolean needed = lookout == null || b == null ? due : last.which() != which; // which way it was turned last is what counts, or it would end up one turn too far
            return needed && (which == 0 || b != null) ? new Task(p, dial, which == 0 ? a : b, which) : null;
        }
        if (yielded.getOrDefault(pos, 0L) > now) return null;
        Setting to;
        if (lookout == null) {
            if (!due) return null;
            to = b != null && dial.isAt(level, pos, p.side(), a) ? b : a;
        } else if (isRolled()) {
            int low = order.roll().level(work.indexOf(p));
            to = low == 0 ? a : low == Roll.LOW ? b != null ? b : dial.released(a) : a.withValue(Math.round(a.value() + ((b != null ? b.value() : 0) - a.value()) * low / (float) Roll.LOW));
        } else if (card.followsSignal()) to = between(level, p, dial, a, b != null ? b : a.withValue(0));
        else to = order.isOn() ? a : b != null ? b : dial.released(a);
        if (to == null) return null;
        if (dial.isAt(level, pos, p.side(), to)) {
            if (lookout != null) settled.put(pos.immutable(), now);
            return null;
        }
        if ((!card.followsSignal() || isRolled()) && now - settled.getOrDefault(pos, LONG_AGO) < GRACE) return null;
        return new Task(p, dial, to, to.equals(a) ? 0 : 1);
    }

    /** Following a signal: 15 is the first setting, 0 the second. */
    private Setting between(ServerLevel level, WorkPoint p, Dial dial, Setting full, Setting empty) {
        if (full.row() != empty.row() || !dial.slides(level, p.pos(), p.side(), full)) return order.steadySignal() >= 8 ? full : empty;
        return full.withValue(Math.round(empty.value() + (full.value() - empty.value()) * order.steadySignal() / 15F));
    }

    private void choose() {
        for (int i = 0; i < work.size(); i++) {
            int at = (index + i) % work.size();
            WorkPoint p = work.get(at);
            Task t = want(p);
            if (t == null) continue;
            if (lookout != null) order.busy(c.level().getGameTime()); // even if someone else is at it
            if (!begin(t)) continue;
            index = at;
            return;
        }
    }

    private boolean begin(Task t) {
        WorkPoint p = t.at;
        if (!Claims.claim(c.level(), p.pos(), c.getUUID(), number)) return false;
        if (c.status() == CoglingStatus.STANDBY) c.salute(); // taking over from a crewmate
        task = t;
        Component name = t.dial == null ? Words.name(c.level(), p) : t.dial.name(c.level(), p.pos(), p.side(), t.to);
        c.setAt(t.dial == null ? name : Component.translatable("create_coglings.card.set", name, t.dial.describe(c.level(), p.pos(), p.side(), t.to)));
        return true;
    }

    // ------------------------------------------------------------------------------------------------ in order

    /** One mark of a card that works in order, as the order sees it. */
    private final class Stage implements Steps.Step {
        private final WorkPoint p;

        Stage(WorkPoint p) { this.p = p; }

        @Nullable private Dial dial() { return Dials.of(c.level(), p.pos(), p.settings().get(0)); }
        /** Where it belongs going that way; null for nowhere. */
        @Nullable
        private Setting goal(Dial d, boolean up) {
            return up ? p.settings().get(0) : p.settings().size() > 1 ? p.settings().get(1) : d.released(p.settings().get(0));
        }

        @Override public boolean isCheckpoint() { return p.mode() == PointMode.WATCH; }

        @Override
        public boolean isUsable() {
            if (!ticking(p.pos()) || !p.isHere(c.level())) return false;
            BlockState s = c.level().getBlockState(p.pos());
            return !s.isAir() && (isCheckpoint() || (p.settings().isEmpty() ? canPress(c.level(), p.pos(), s, p.side()) : dial() != null));
        }

        @Override
        public boolean hasWork(boolean up) {
            if (up || isCheckpoint() || p.settings().isEmpty()) return up;
            Dial d = ticking(p.pos()) ? dial() : null;
            return d == null || goal(d, false) != null;
        }

        @Override
        public boolean isDone(boolean up) {
            if (isCheckpoint()) return says(p, sight(p));
            Logbook.Entry last = Logbook.last((ServerLevel) c.level(), p.pos(), marks);
            boolean now = last.when() >= order.since();
            if (p.settings().isEmpty()) return now;
            Dial d = dial();
            if (d == null) return false;
            if (d.isTurn()) return p.settings().size() > 1 ? last.which() == (up ? 0 : 1) : now;
            Setting to = goal(d, up);
            return to == null || d.isAt(c.level(), p.pos(), p.side(), to);
        }
    }

    /** The next step, if it is this Cogling that can do it. */
    private void chooseStep() {
        Steps steps = order.steps();
        stuck = false;
        if (!steps.isStarted()) {
            for (Stage s : stages) if (!ticking(s.p.pos())) return; // the machines tell how far the crew was, but only when all of them are there
            steps.start(stages);
        }
        Steps.Now next = steps.next(stages, order.isOn(), c.level().getGameTime(), card.interval() * 20);
        if (next.say() != Steps.Say.FINISHED) {
            WorkPoint p = stages.get(next.at()).p;
            if (next.say() == Steps.Say.WORK && want(p) instanceof Task t && begin(t)) {
                tellStep(next, "step", c.at());
                return;
            }
            stuck = next.say() == Steps.Say.STUCK;
            tellStep(next, stuck ? "step_missing" : next.say() == Steps.Say.WAIT ? "step_wait" : "step_next", Words.name(c.level(), p));
        } else c.setAt(Component.empty());
        // what has had its turn stays as it was set
        for (int i = 0; i < stages.size(); i++) {
            WorkPoint p = stages.get(i).p;
            if (stages.get(i).isCheckpoint() || p.settings().isEmpty() || !steps.mayRepair(i) || !stages.get(i).isUsable()) continue;
            if (want(p) instanceof Task t && !t.dial.isTurn() && begin(t)) return;
        }
    }

    private void tellStep(Steps.Now now, String key, Component what) { c.setAt(Component.translatable("create_coglings.goggles." + key, now.at() + 1, stages.size(), what)); }

    // ------------------------------------------------------------------------------------------------ doing it

    @Override
    public CoglingStatus tick() {
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        if (lookout != null && order == null) return unreachableOr(CoglingStatus.UNREACHABLE);
        if (stand != null && !Claims.wait(c.level(), stand, c.getUUID(), number)) stand = null;
        if (task == null) {
            if (look-- > 0) return waiting();
            look = LOOK_EVERY;
            if (stages.isEmpty()) choose();
            else chooseStep();
            if (task == null) return waiting();
        }
        if (lookout != null) order.busy(c.level().getGameTime());
        BlockPos pos = task.at.pos();
        if (!usable(pos) || !Claims.claim(c.level(), pos, c.getUUID())) {
            drop();
            return CoglingStatus.WALKING;
        }
        if (!started && stages.isEmpty() && c.aboard().isHeld() && cannotGet(pos)) {
            drop();
            return waiting();
        }
        if (!started && !isInSight(pos) && !c.travel().stretchesTo(pos)) switch (c.travel().beside(pos, task.at.side())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { drop(); advance(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        ServerLevel level = (ServerLevel) c.level();
        if (task.dial == null && task.which == FILTER) {
            c.act(pos);
            copyFilter(level, task.at);
            return finished(level);
        }
        if (task.dial == null) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                c.act(pos);
                use(level, task.at, state);
            }
            return finished(level);
        }
        CoglingStatus s = task.dial.isTurn() ? turn(level) : set(level);
        if (started && !stages.isEmpty()) order.steps().moved(level.getGameTime()); // or a crewmate would go on while the hand is still on it
        return s;
    }

    private CoglingStatus finished(ServerLevel level) {
        BlockPos pos = task.at.pos();
        if (copies()) looks.put(pos.immutable(), lookAt(task.at));
        else if (task.dial == null || !task.dial.isTurn()) Logbook.write(level, pos, marks, task.which);
        if (task.dial != null) c.taught();
        c.service().add(net.coglings.card.Job.OPERATE, 1);
        if (!stages.isEmpty()) order.steps().moved(level.getGameTime());
        if (lookout != null) {
            settled.put(pos, LONG_AGO);
            if (!isInSight(pos)) {
                settleAt(pos);
                standSide = task.at.side();
            }
        }
        others(level);
        CoglingStatus s = c.status() == CoglingStatus.STEERING ? CoglingStatus.STEERING : CoglingStatus.WORKING;
        drop();
        advance();
        look = 0;
        return s;
    }

    private void advance() { index = (index + 1) % work.size(); }

    private CoglingStatus set(ServerLevel level) {
        WorkPoint p = task.at;
        BlockPos pos = p.pos();
        Dial dial = Dials.of(level, pos, task.to);
        if (dial != task.dial) { // replaced under its hands
            drop();
            return CoglingStatus.WORKING;
        }
        if (dial.isHeld(level, pos)) { // whoever holds it knows better
            yielded.put(pos, level.getGameTime() + STEP_ASIDE);
            drop();
            return CoglingStatus.YIELDING;
        }
        if (c.travel().inReach(pos)) c.setCrank(pos); // long arms only push it
        c.face(pos);
        boolean turning = dial.isBusy(level, pos);
        if (turning) c.spend(CoglingsConfig.CRANK_COST.get()); // as hard as cranking, for as long as it moves
        CoglingStatus busy = turning ? CoglingStatus.STEERING : c.status() == CoglingStatus.STEERING ? CoglingStatus.STEERING : CoglingStatus.WORKING;
        if (pace-- > 0) return busy;
        if (dial.isAt(level, pos, p.side(), task.to)) {
            if (turning) return busy;
            if (started) return finished(level);
            drop(); // someone else was faster
            return CoglingStatus.WORKING;
        }
        Setting now = dial.read(level, pos, p.side(), task.to), step = task.to;
        if (dial.notch() > 0 && now != null && now.row() == step.row()) step = step.withValue(now.value() + Integer.signum(step.value() - now.value()));
        if (!started) c.act(pos);
        started = true;
        boolean moved = dial.write(level, pos, p.side(), step, c.hands());
        emptyPockets(c.hands());
        if (!moved && !dial.isAt(level, pos, p.side(), task.to) && ++tries > 5) { // locked, or not allowed
            c.travel().avoid(pos);
            drop();
            advance();
            return CoglingStatus.STUCK;
        }
        pace = dial.isAt(level, pos, p.side(), task.to) ? FINISH : Math.max(1, dial.notch() - 1);
        return busy;
    }

    private CoglingStatus turn(ServerLevel level) {
        WorkPoint p = task.at;
        c.face(p.pos());
        boolean turning = task.dial.isBusy(level, p.pos());
        if (started) {
            if (!turning || ++tries > 200) return finished(level); // its own turn takes a few seconds at most; after that something else drives the shaft
            c.spend(CoglingsConfig.CRANK_COST.get());
            if (c.travel().inReach(p.pos())) c.setCrank(p.pos());
            return CoglingStatus.STEERING;
        }
        if (!turning && task.dial.write(level, p.pos(), p.side(), task.to, c.hands())) {
            c.act(p.pos());
            started = true;
            tries = 0;
            Logbook.write(level, p.pos(), marks, task.which); // it turns to the end by itself, whatever happens to the Cogling
        } else if (++tries > TRIES) {
            c.travel().avoid(p.pos());
            drop();
            advance();
            return CoglingStatus.STUCK;
        }
        return CoglingStatus.WORKING;
    }

    /** Nothing to do. With a lookout, wait where the next order will be carried out. */
    private CoglingStatus waiting() {
        if (lookout == null) return unreachableOr(CoglingStatus.RESTING);
        if (stand != null && c.aboard().isHeld() && cannotGet(stand)) settleAt(null); // a mate may be closer
        if (stand == null) for (WorkPoint p : work) if (usable(p.pos()) && !cannotGet(p.pos()) && Claims.wait(c.level(), p.pos(), c.getUUID(), number)) {
            stand = p.pos();
            standSide = p.side();
            break;
        }
        if (stand != null && !c.isPassenger() && !c.travel().isSettled(stand)) switch (c.travel().beside(stand, standSide)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> settleAt(null);
            case ARRIVED -> c.travel().settle(stand);
        }
        if (stand != null && c.level().getGameTime() < yielded.getOrDefault(stand, 0L)) return CoglingStatus.YIELDING;
        if (stuck) return unreachableOr(CoglingStatus.STUCK);
        if (stand != null && Dials.isHeldBy(c.level(), stand, c.getUUID())) { // nothing new to do, but its hands are full
            c.setCrank(stand);
            c.face(stand);
            return unreachableOr(CoglingStatus.STEERING);
        }
        c.setCrank(null);
        return unreachableOr(stand == null ? CoglingStatus.STANDBY : CoglingStatus.WATCHING);
    }

    /** Hand Cranks have their own job, at the proper price. An empty hand on something that holds items would only take them out. */
    public static boolean canPress(Level level, BlockPos pos, BlockState state, Direction side) {
        return !state.is(IGNORED) && !PunchCardItem.isCrank(state) && !isBed(state) && !PunchCardItem.holdsItems(level, pos, state, side, false) && (state.hasBlockEntity() || REACTS.computeIfAbsent(state.getBlock().getClass(), OperateJob::reacts));
    }

    /** Beds of any kind explode in some worlds, and the stand-in would lie in them for good in the others. */
    private static boolean isBed(BlockState s) { return s.getBlock() instanceof net.minecraft.world.level.block.BedBlock || s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART); }

    private static final Map<Class<?>, Boolean> REACTS = new ConcurrentHashMap<>();

    /** Stone, planks and the like do nothing when clicked. Marking them would only be a slip of the hand. */
    private static boolean reacts(Class<?> block) {
        for (Class<?> k = block; k != null; k = k.getSuperclass()) if (k.getSimpleName().equals("AbstractChair") || k.getSimpleName().equals("SittableBlock")) return false; // a press would only leave an empty seat behind
        for (Class<?> k = block; k != null && k != BlockBehaviour.class; k = k.getSuperclass())
            try {
                for (Method m : k.getDeclaredMethods()) if (m.getName().equals("useWithoutItem") || m.getName().equals("useItemOn")) return true;
            } catch (LinkageError e) {
                return true;
            }
        return false;
    }

    private void use(ServerLevel level, WorkPoint p, BlockState state) {
        FakePlayer hands = c.hands();
        try {
            click(level, p, state, hands);
        } catch (RuntimeException | LinkageError e) { // a machine that can't cope with a stand-in shouldn't stop the game
            Coglings.LOG.warn("{} can't be operated by a Cogling", state, e);
            c.travel().avoid(p.pos());
        } finally {
            hands.setShiftKeyDown(false);
            Touch.letGo(hands);
            emptyPockets(hands);
        }
    }

    private static void click(ServerLevel level, WorkPoint p, BlockState state, FakePlayer hands) {
        BlockPos pos = p.pos();
        BlockHitResult hit = new BlockHitResult(p.spotOn(), p.side(), pos, false);
        // Create takes any click of a stand-in on a side with a filter or number box as meant for that box, and an empty hand would clear it. It ignores sneaking players.
        hands.setShiftKeyDown(true);
        var event = CommonHooks.onRightClickBlock(hands, InteractionHand.MAIN_HAND, pos, hit);
        hands.setShiftKeyDown(false);
        if (event.isCanceled() || event.getUseBlock() == TriState.FALSE || level.getBlockState(pos) != state) return;
        if (state.getBlock() instanceof BellBlock bell) { // it only sounds when struck on the right side, and at the right height
            bell.attemptToRing(hands, level, pos, null);
            return;
        }
        // the same order as for a player's empty hand: much of Create answers only to the first of the two
        if (state.useItemOn(ItemStack.EMPTY, level, hands, InteractionHand.MAIN_HAND, hit) == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) state.useWithoutItem(level, hands, hit);
    }

    /** Some blocks hand out an item (depots, pedestals), and nobody would ever empty the stand-in's pockets. */
    private void emptyPockets(FakePlayer hands) {
        var pockets = hands.getInventory();
        for (int i = 0; i < pockets.getContainerSize(); i++) {
            ItemStack got = pockets.removeItemNoUpdate(i);
            if (!got.isEmpty()) c.spawnAtLocation(got);
        }
    }
}
