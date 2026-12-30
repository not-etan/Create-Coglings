package net.coglings.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.card.Words;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Everyone lines up in front of the player who rang, salutes and says what is wrong. Nothing of this is saved: after a restart they are simply back at work. */
final class RollCall {
    private static final int GATHER = 20 * 20, BETWEEN_SALUTES = 8, WAY_BACK = 20 * 30, LISTED = 12;
    private static final float LOW = 0.25F, TOO_LOW = 0.1F;
    private final ServerLevel level;
    private final ServerPlayer ringer;
    private final List<Member> members = new ArrayList<>();
    private final List<Component> troubles = new ArrayList<>();
    private final MutableComponent low = Component.empty(), stayed = Component.empty();
    private final int crew;
    private final long begun;
    private long nextSalute, until = Long.MAX_VALUE;
    private boolean reported;

    private RollCall(ServerLevel level, ServerPlayer ringer, int crew) {
        this.level = level;
        this.ringer = ringer;
        this.crew = crew;
        begun = level.getGameTime();
    }

    static void hold(ServerLevel level, BlockPos bell, List<? extends Cogling> crew, ServerPlayer ringer) {
        RollCall call = new RollCall(level, ringer, crew.size());
        List<Cogling> coming = new ArrayList<>();
        for (Cogling c : crew) {
            call.note(c);
            if (canLeave(c)) coming.add(c);
            else call.stays(c, isTrouble(c.status()) ? Component.empty() : c.status().text()); // the reason is in the list already
        }
        List<BlockPos> places = places(level, bell, ringer, coming.size());
        for (int i = places.size(); i < coming.size(); i++) call.stays(coming.get(i), Component.translatable("create_coglings.roll_call.no_room"));
        List<Cogling> left = new ArrayList<>(coming.subList(0, Math.min(coming.size(), places.size())));
        for (BlockPos p : places) { // whoever is nearest takes the place, so that nobody has to cross the line
            if (left.isEmpty()) break;
            Vec3 there = Ships.centre(level, p);
            Cogling c = left.stream().min(java.util.Comparator.comparingDouble(o -> o.position().distanceToSqr(there))).get();
            left.remove(c);
            Member m = call.new Member(c, p, call.members.size());
            call.members.add(m);
            c.join(m);
        }
        ringer.displayClientMessage(Component.translatable("create_coglings.cogling.bell_roll_call"), true);
        call.check(level.getGameTime());
    }

    /** Whoever steers, drives, holds on or has no spring left is of more use where it is. */
    private static boolean canLeave(Cogling c) {
        if (c.tension() <= 0 || c.wound() < TOO_LOW || c.isAtHelm() || c.isPassenger() || c.isLeashed() || c.aboard().isHeld() || c.aboard().isWaiting() || c.crank() != null && c.shownJob() == Job.OPERATE) return false;
        return switch (c.status()) { case PAUSED, UNWOUND, WAITING, DOCKED, STEERING, BRACED, FIGHTING, ADRIFT -> false; default -> true; };
    }

    /** What is wrong with it, as long as it is still where that happened. */
    private void note(Cogling c) {
        CoglingStatus s = c.status();
        if (c.wound() < LOW && c.tension() > 0) add(low, Component.empty().append(name(c)).append(" " + Math.round(100 * c.wound()) + "%"));
        if (!isTrouble(s)) return;
        MutableComponent line = Component.empty().append(name(c)).append(": ").append(s.text());
        WorkPoint p = c.trouble();
        Component what = s == CoglingStatus.BLOCKED && c.isCarrying() ? Component.translatable("create_coglings.roll_call.holds", c.shownItem().getHoverName())
            : !c.at().getString().isEmpty() && s != CoglingStatus.UNWOUND ? c.at() : p != null ? Component.translatable("create_coglings.roll_call.mark", Words.name(c.level(), p), p.pos().getX(), p.pos().getY(), p.pos().getZ()) : null;
        if (what != null) line.append(Component.literal(" (").append(what).append(")").withStyle(ChatFormatting.GRAY));
        troubles.add(line);
    }

    private static boolean isTrouble(CoglingStatus s) {
        return switch (s) { case PAUSED, BLOCKED, UNREACHABLE, UNWOUND, ADRIFT, UNFIT, STUCK, FORBIDDEN, GONE, WAITING, DRY, NO_ROD -> true; default -> false; };
    }

    /** Someone who stays behind can be far away, so the report says where. */
    private void stays(Cogling c, Component why) {
        BlockPos at = c.blockPosition();
        MutableComponent where = Component.translatable("create_coglings.roll_call.at", at.getX(), at.getY(), at.getZ());
        add(stayed, Component.empty().append(name(c)).append(" (").append(why.getString().isEmpty() ? where : Component.empty().append(why).append(" ").append(where)).append(")"));
    }

    /** Most of them have no name of their own, so the job tells them apart. */
    private static MutableComponent name(Cogling c) {
        Job j = c.shownJob();
        return (c.hasCustomName() || j == null ? Component.empty().append(c.getDisplayName()) : Component.translatable("create_coglings.roll_call.with_job", c.getDisplayName(), j.title())).withStyle(ChatFormatting.WHITE);
    }
    private static void add(MutableComponent list, Component one) { list.append(list.getSiblings().isEmpty() ? "" : ", ").append(one); }

    /** The report is due when everyone who comes has saluted, or has taken too long. */
    private void check(long now) {
        if (!reported && (now >= begun + GATHER || members.stream().noneMatch(m -> !m.done && m.isIn()))) report(now);
    }

    private void report(long now) {
        reported = true;
        until = now + 20L * CoglingsConfig.ROLL_CALL.get();
        int fine = crew - troubles.size();
        MutableComponent text = Component.translatable(fine == crew ? "create_coglings.roll_call.all_fine" : "create_coglings.roll_call.some_fine", fine, crew).withStyle(fine == crew ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        for (int i = 0; i < Math.min(LISTED, troubles.size()); i++) text.append("\n").append(Component.literal("- ").withStyle(ChatFormatting.GRAY).append(troubles.get(i)));
        if (troubles.size() > LISTED) text.append("\n").append(Component.translatable("create_coglings.roll_call.more", troubles.size() - LISTED).withStyle(ChatFormatting.GRAY));
        if (!stayed.getSiblings().isEmpty()) text.append("\n").append(Component.translatable("create_coglings.roll_call.stayed", stayed).withStyle(ChatFormatting.GRAY));
        if (!low.getSiblings().isEmpty()) text.append("\n").append(Component.translatable("create_coglings.roll_call.low", low).withStyle(ChatFormatting.GRAY));
        ringer.sendSystemMessage(text);
        if (members.stream().filter(m -> m.done && m.isIn()).count() >= 3) Awards.give(level, ringer.getUUID(), "roll_call");
    }

    // ------------------------------------------------------------------------------------------------ where they stand

    /** Rows of up to seven in front of the ringer. When there is a wall or a ledge, they line up behind, or beside. All in the ship's own coordinates. */
    private static List<BlockPos> places(ServerLevel level, BlockPos bell, ServerPlayer ringer, int n) {
        Vec3 here = Ships.toLocal(level, bell, ringer.position()), eye = Ships.toLocal(level, bell, ringer.getEyePosition());
        Vec3 look = Ships.turnedBack(level, bell, ringer.getViewVector(1));
        Direction front = Direction.getNearest(look.x, 0, look.z);
        if (front.getAxis().isVertical()) front = Direction.NORTH;
        List<BlockPos> best = List.of();
        for (Direction d : new Direction[] {front, front.getOpposite(), front.getClockWise(), front.getCounterClockWise()}) {
            List<BlockPos> found = rows(level, bell, BlockPos.containing(here.x, here.y + 0.1, here.z), eye, d, n);
            if (found.size() > best.size()) best = found;
            if (best.size() >= n) break;
        }
        return best;
    }

    private static List<BlockPos> rows(ServerLevel level, BlockPos bell, BlockPos feet, Vec3 eye, Direction ahead, int n) {
        List<BlockPos> out = new ArrayList<>();
        int half = n <= 5 ? 2 : 3;
        for (int row = 0; row < 6 && out.size() < n; row++) for (int i = 0; i <= 2 * half && out.size() < n; i++) {
            int side = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1);
            BlockPos flat = feet.relative(ahead, 3 + 2 * row).relative(ahead.getClockWise(), side);
            for (int up : new int[] {0, 1, -1, 2, -2}) {
                BlockPos p = flat.above(up);
                if (!Travel.canStand(level, p) || !level.getFluidState(p).isEmpty() || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) continue;
                BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(p).add(0, 0.3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(bell)) out.add(p);
                break;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------------ one of them

    final class Member {
        private final Cogling c;
        private final BlockPos place, home;
        /** Whoever was in the middle of something finds its way by itself afterwards. */
        private final boolean returns;
        private final int turn;
        private boolean set, done, leaving;
        private long left;

        private Member(Cogling c, BlockPos place, int turn) {
            this.c = c;
            this.place = place;
            this.turn = turn;
            home = Ships.blockAt(c);
            returns = !c.isBusy();
        }

        private boolean isIn() { return c.member() == this; }

        /** On its way back already, so it isn't standing in line any more. */
        boolean isLeaving() { return leaving; }

        /** Broken, run down, off to a dock or back at work: whoever is last in line may not leave the ringer without a report. */
        void left() { check(level.getGameTime()); }

        /** Null while it goes on with what it does: before its turn, and when it is all over. */
        @Nullable
        CoglingStatus tick() {
            long now = level.getGameTime();
            if (leaving) return goBack(now);
            if (now >= until) return dismiss();
            if (!set) {
                if (now < begun + turn) return null; // looking for the way takes time, so one after the other
                if (!c.isSteady()) return null;
                set = true;
                if (!isThereAndBack()) {
                    stays(c, Component.translatable("create_coglings.roll_call.no_way"));
                    c.join(null);
                    return null;
                }
            }
            CoglingStatus s = CoglingStatus.ROLL_CALL;
            if (!done) switch (c.travel().onto(place)) {
                case MOVING -> s = CoglingStatus.WALKING;
                case FAILED -> { // someone shut a door on it
                    if (!reported) stays(c, Component.translatable("create_coglings.roll_call.no_way"));
                    c.join(null);
                    return null;
                }
                case ARRIVED -> {
                    c.getNavigation().stop();
                    if (now >= nextSalute) {
                        nextSalute = now + BETWEEN_SALUTES;
                        done = true;
                        faceRinger();
                        c.salute();
                    }
                }
            }
            if (s == CoglingStatus.ROLL_CALL && c.tickCount % 5 == 0) faceRinger();
            check(now);
            return s;
        }

        private void faceRinger() {
            double x = ringer.getX() - c.getX(), z = ringer.getZ() - c.getZ();
            if (ringer.level() == level && x * x + z * z > 0.25) c.faceYaw((float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90F);
        }

        /** A ledge can be jumped down but not up again, and nobody should be stuck because of a bell. */
        private boolean isThereAndBack() {
            Path way = c.getNavigation().createPath(java.util.Set.of(place), 0);
            if (way == null || !way.canReach()) return false;
            for (int i = 1; i < way.getNodeCount(); i++) if (way.getNodePos(i - 1).getY() - way.getNodePos(i).getY() > 1) return false;
            return true;
        }

        /** Null when it is back at work at once. */
        @Nullable
        CoglingStatus dismiss() {
            if (!reported) report(level.getGameTime()); // rung again before everyone was there
            until = Math.min(until, level.getGameTime());
            c.travel().stop();
            if (!returns || !set) {
                c.join(null);
                return null;
            }
            leaving = true;
            left = level.getGameTime();
            return goBack(left);
        }

        @Nullable
        private CoglingStatus goBack(long now) {
            if (now < left + WAY_BACK && c.travel().onto(home) == Travel.Result.MOVING) return CoglingStatus.WALKING;
            c.travel().stop();
            c.join(null);
            return null;
        }
    }
}
