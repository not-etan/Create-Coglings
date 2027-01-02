package net.coglings.card;

import net.coglings.CoglingsConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

/** The instructions on a punch card. Immutable; every change makes a new card. */
public final class WorkCard {
    /** The most a card can hold at all; the config sets lower limits. One more than the strongest signal stands for "follow the signal". */
    public static final int MAX_POINTS = 64, MAX_RADIUS = 16, MAX_INTERVAL = 3600, FOLLOW = 16, MAX_ANCHORS = 4;
    /** Cranking speeds go in steps, up to the fastest that Create allows at all. */
    public static final int SPEED_STEP = 8, USUAL_SPEED = 32, MAX_SPEED = 256;
    /** Animals of each kind that a herder breeds up to. */
    public static final int USUAL_HERD = 8, MAX_HERD = 64;
    public static final WorkCard BLANK = new WorkCard(Job.HAUL, List.of(), Optional.empty(), ItemStack.EMPTY, 4, 5, false, 1, false, List.of(), USUAL_SPEED, USUAL_HERD, Route.NONE, false, false, More.NONE);

    /** What came after the sixteen entries that a codec can have at most: everything new goes in here. */
    private record More(Optional<Trade> trade, boolean night) {
        static final More NONE = new More(Optional.empty(), false);
        static final com.mojang.serialization.MapCodec<More> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Trade.CODEC.lenientOptionalFieldOf("trade").forGetter(More::trade), Codec.BOOL.optionalFieldOf("night", false).forGetter(More::night)).apply(i, More::new));
    }

    public static final Codec<WorkCard> CODEC = RecordCodecBuilder.create(i -> i.group(
        Job.CODEC.optionalFieldOf("job", Job.HAUL).forGetter(WorkCard::job),
        WorkPoint.CODEC.listOf(0, MAX_POINTS).optionalFieldOf("points", List.of()).forGetter(WorkCard::points),
        ResourceKey.codec(Registries.DIMENSION).optionalFieldOf("dimension").forGetter(WorkCard::dimension),
        ItemStack.OPTIONAL_CODEC.lenientOptionalFieldOf("filter", ItemStack.EMPTY).forGetter(c -> c.filter),
        Codec.intRange(1, MAX_RADIUS).optionalFieldOf("radius", 4).forGetter(c -> c.radius),
        Codec.intRange(1, MAX_INTERVAL).optionalFieldOf("interval", 5).forGetter(c -> c.interval),
        Codec.BOOL.optionalFieldOf("reverse", false).forGetter(WorkCard::reverse),
        Codec.intRange(1, FOLLOW).optionalFieldOf("signal", 1).forGetter(WorkCard::signal),
        Codec.BOOL.optionalFieldOf("ordered", false).forGetter(WorkCard::ordered),
        Anchor.CODEC.listOf(0, MAX_ANCHORS).optionalFieldOf("anchors", List.of()).forGetter(WorkCard::anchors),
        Codec.intRange(1, MAX_SPEED).optionalFieldOf("speed", USUAL_SPEED).forGetter(c -> c.speed),
        Codec.intRange(2, MAX_HERD).optionalFieldOf("herd", USUAL_HERD).forGetter(WorkCard::herd),
        Route.CODEC.optionalFieldOf("route", Route.NONE).forGetter(WorkCard::route),
        Codec.BOOL.optionalFieldOf("spare", false).forGetter(WorkCard::isSpare),
        Codec.BOOL.optionalFieldOf("corners", false).forGetter(c -> c.corners),
        More.CODEC.forGetter(c -> new More(Optional.ofNullable(c.trade), c.night))).apply(i, WorkCard::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, WorkCard> STREAM_CODEC = StreamCodec.of((buf, c) -> {
        Job.STREAM_CODEC.encode(buf, c.job);
        buf.writeCollection(c.points, (b, p) -> WorkPoint.STREAM_CODEC.encode(buf, p));
        buf.writeOptional(c.dimension, ResourceKey.streamCodec(Registries.DIMENSION));
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, c.filter);
        buf.writeVarInt(c.radius);
        buf.writeVarInt(c.interval);
        buf.writeBoolean(c.reverse);
        buf.writeVarInt(c.signal);
        buf.writeBoolean(c.ordered);
        buf.writeCollection(c.anchors, Anchor.STREAM_CODEC);
        buf.writeVarInt(c.speed);
        buf.writeVarInt(c.herd);
        Route.STREAM_CODEC.encode(buf, c.route);
        buf.writeBoolean(c.spare);
        buf.writeBoolean(c.corners);
        buf.writeVarInt(c.trade == null ? 0 : c.trade.ordinal() + 1);
        buf.writeBoolean(c.night);
    }, buf -> new WorkCard(Job.STREAM_CODEC.decode(buf), buf.readCollection(atMost(MAX_POINTS), b -> WorkPoint.STREAM_CODEC.decode(buf)),
        buf.readOptional(ResourceKey.streamCodec(Registries.DIMENSION)), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
        buf.readVarInt(), buf.readBoolean(), buf.readCollection(atMost(MAX_ANCHORS), Anchor.STREAM_CODEC), buf.readVarInt(), buf.readVarInt(), Route.STREAM_CODEC.decode(buf), buf.readBoolean(), buf.readBoolean(), new More(Optional.ofNullable(Trade.byNumber(buf.readVarInt() - 1)), buf.readBoolean())));

    private static <T> IntFunction<List<T>> atMost(int max) {
        return n -> {
            if (n > max) throw new DecoderException("Too many entries on a punch card: " + n);
            return new ArrayList<>(n);
        };
    }

    private final Job job;
    private final List<WorkPoint> points;
    private final Optional<ResourceKey<Level>> dimension;
    private final ItemStack filter;
    private final int radius, interval, signal, speed, herd;
    private final boolean reverse, ordered, spare, corners, night;
    private final List<Anchor> anchors;
    private final Route route;
    @Nullable private final Trade trade;

    private WorkCard(Job job, List<WorkPoint> points, Optional<ResourceKey<Level>> dimension, ItemStack filter, int radius, int interval, boolean reverse, int signal, boolean ordered, List<Anchor> anchors, int speed, int herd, Route route, boolean spare, boolean corners, More more) {
        this.job = job;
        this.points = List.copyOf(points);
        this.dimension = points.isEmpty() && route.path().isEmpty() ? Optional.empty() : dimension;
        this.filter = filter;
        this.radius = Math.clamp(radius, 1, MAX_RADIUS);
        this.interval = Math.clamp(interval, 1, MAX_INTERVAL);
        this.reverse = reverse;
        this.signal = Math.clamp(signal, 1, FOLLOW);
        this.ordered = ordered;
        this.speed = Math.clamp(speed, SPEED_STEP, MAX_SPEED) / SPEED_STEP * SPEED_STEP;
        this.anchors = points.isEmpty() ? List.of() : List.copyOf(anchors);
        this.herd = Math.clamp(herd, 2, MAX_HERD);
        this.route = route;
        this.corners = corners;
        night = more.night && job != Job.ROUTE;
        this.spare = spare && job != Job.ROUTE && !night;
        this.trade = more.trade.filter(t -> t.job == job).orElse(null);
    }

    /** A card that is being written: everything on it can be changed until it is done. */
    private static final class Draft {
        Job job; List<WorkPoint> points; Optional<ResourceKey<Level>> dimension; ItemStack filter; int radius, interval, signal, speed, herd; boolean reverse, ordered, spare, corners, night; List<Anchor> anchors; Route route; Trade trade;
    }

    private WorkCard edit(java.util.function.Consumer<Draft> change) {
        Draft d = new Draft();
        d.job = job; d.points = points; d.dimension = dimension; d.filter = filter; d.radius = radius; d.interval = interval; d.signal = signal; d.speed = speed; d.herd = herd;
        d.reverse = reverse; d.ordered = ordered; d.anchors = anchors; d.route = route; d.spare = spare; d.corners = corners; d.trade = trade; d.night = night;
        change.accept(d);
        return new WorkCard(d.job, d.points, d.dimension, d.filter, d.radius, d.interval, d.reverse, d.signal, d.ordered, d.anchors, d.speed, d.herd, d.route, d.spare, d.corners, new More(Optional.ofNullable(d.trade), d.night));
    }

    public Job job() { return job; }
    /** The one chosen on the card, or null where it follows from the marks. */
    @Nullable public Trade trade() { return trade; }
    /** What whoever gets this card is going to be called, as far as the card knows. */
    public Trade calling() { return Trade.of(this, ItemStack.EMPTY, false); }
    /** Writes the card for a trade: its job, and the switches that go without saying. */
    public WorkCard withTrade(Trade t) {
        if (t.job == null) return this;
        WorkCard c = withJob(t.job);
        boolean sorted = c.trade != null && c.trade.sorts();
        return c.edit(d -> {
            d.trade = t;
            if (t.sorts()) d.ordered = true;
            else if (sorted) d.ordered = false;
            if (t.job == Job.ROUTE) d.reverse = t == Trade.RUNNER || t == Trade.PAVER;
            if (t == Trade.PAVER) d.radius = USUAL_ROAD;
            else if (c.trade == Trade.PAVER || trade == Trade.PAVER) d.radius = BLANK.radius;
        });
    }
    public List<WorkPoint> points() { return points; }
    public Optional<ResourceKey<Level>> dimension() { return dimension; }
    /** A wrangler knows its herd. */
    public boolean takesFilter() { return job.usesFilter && trade != Trade.WRANGLER || trade == Trade.POLISHER; }

    /** What its first two keys change. A quartermaster's place is its anvil, and its crew is wherever it is. */
    public Job.Setting setting() { return trade == Trade.QUARTERMASTER || trade == Trade.YARDMASTER || trade == Trade.WRECKER ? Job.Setting.NONE : job.setting; }

    /** Half the width of a paver's road, counted from the middle and with it. It is kept where other jobs keep the size of their area. */
    private static final int USUAL_ROAD = 2, WIDEST_ROAD = 3;
    /** 1, 3 or 5 blocks. */
    public int roadWidth() { return 2 * Math.min(radius, WIDEST_ROAD) - 1; }
    public WorkCard withRoad(int by) { return edit(d -> d.radius = Math.clamp(Math.min(radius, WIDEST_ROAD) + by, 1, WIDEST_ROAD)); }

    /** A copy, because Create's filters change the stack they are given. */
    public ItemStack filter() { return filter.copy(); }
    public int radius() { return Math.min(radius, CoglingsConfig.get(CoglingsConfig.CARD_RADIUS)); }
    public int interval() { return Math.min(interval, longestInterval()); }
    /** Vehicles can wait longer at a stop than machines between two presses. */
    private int longestInterval() { return CoglingsConfig.get(CoglingsConfig.CARD_INTERVAL) * (job == Job.ROUTE ? 5 : 1); }
    public int herd() { return herd; }
    public Route route() { return route; }
    /** A herder that also slaughters what is over the number on the card. */
    public boolean culls() { return ordered && job == Job.HERD; }
    /** Puts each thing first where there is some of it already. */
    public boolean sorts() { return ordered && canSort(); }
    public boolean canSort() { return job == Job.HAUL || job == Job.GATHER; }
    /** Jobs whose area can also lie between two marks, where a square round the middle would take in too much. */
    public boolean canHaveCorners() { return job == Job.HARVEST || job == Job.GATHER || job == Job.HERD; }
    /** Each two marks are the corners of an area. */
    public boolean hasCorners() { return corners && canHaveCorners(); }
    public WorkCard withCorners(boolean c) { return edit(d -> d.corners = c); }

    /** A piece of ground to look after. "at" is the mark it belongs to; both ends are inside. */
    public record Area(WorkPoint at, BlockPos min, BlockPos max) {
        public int wide() { return max.getX() - min.getX() + 1; }
        public int deep() { return max.getZ() - min.getZ() + 1; }
        public net.minecraft.world.phys.AABB box(double below, double above) { return new net.minecraft.world.phys.AABB(min.getX(), min.getY() - below, min.getZ(), max.getX() + 1, max.getY() + 1 + above, max.getZ() + 1); }
        public BlockPos middle() { return BlockPos.containing((min.getX() + max.getX()) / 2.0, (min.getY() + max.getY()) / 2.0, (min.getZ() + max.getZ()) / 2.0); }
    }

    /** How far two corners may be apart: no area gets larger than the largest square. */
    public static int widest() { return 2 * CoglingsConfig.get(CoglingsConfig.CARD_RADIUS); }
    public static final int TALLEST = 8;
    public static boolean isTooLarge(BlockPos a, BlockPos b) { return Math.abs(a.getX() - b.getX()) > widest() || Math.abs(a.getZ() - b.getZ()) > widest() || Math.abs(a.getY() - b.getY()) > TALLEST; }

    /** The areas of a job that has any. A corner without a second one counts for nothing yet. */
    public List<Area> areas() {
        List<WorkPoint> marks = points(PointMode.WORK);
        List<Area> l = new ArrayList<>();
        int r = radius();
        if (!hasCorners()) for (WorkPoint p : marks) l.add(new Area(p, p.pos().offset(-r, 0, -r), p.pos().offset(r, 0, r)));
        else for (int i = 0; i + 1 < marks.size(); i += 2) {
            BlockPos a = marks.get(i).pos(), b = marks.get(i + 1).pos();
            if (!isTooLarge(a, b)) l.add(new Area(marks.get(i), BlockPos.min(a, b), BlockPos.max(a, b)));
        }
        return l;
    }

    /** Maintenance cards put back what was destroyed, unless they are told not to. */
    public boolean rebuilds() { return !ordered && job == Job.MAINTAIN && !(trade != null && trade.isSpecialist()); }
    /** A vehicle that goes on while its owner is not on the server, if the server lets it. */
    public boolean runsAway() { return ordered && job == Job.ROUTE; }
    /** A route that is to be walked even where there are cars. */
    public boolean onFoot() { return reverse && job == Job.ROUTE; }
    public WorkCard withOnFoot(boolean f) { return job == Job.ROUTE ? edit(d -> d.reverse = f) : this; }
    /** A route without a ship's controls is walked when the card says so, and wherever there is nothing to drive. */
    public boolean isWalked() { return job == Job.ROUTE && points(PointMode.WORK).isEmpty() && (reverse || trade == Trade.PAVER || !net.coglings.route.Cars.exist() || !CoglingsConfig.get(CoglingsConfig.DRIVE)); }
    /** For a Duty Roster: what to do when there is nothing to do on the first card. */
    public boolean isSpare() { return spare; }
    public WorkCard withSpare(boolean s) { return edit(d -> { d.spare = s; d.night = false; }); }
    /** For a Cogling with a Precision Duty Roster: its job from dusk to dawn. */
    public boolean isNight() { return night; }
    public WorkCard withNight(boolean n) { return edit(d -> { d.night = n; d.spare = false; }); }
    /** RPM at a Hand Crank. */
    public int speed() { return Math.min(speed, CoglingsConfig.fastestCrank()); }
    public boolean isFull() { return points.size() >= CoglingsConfig.get(CoglingsConfig.CARD_MARKS); }
    public boolean reverse() { return reverse; }
    /** From which signal strength on the watched block counts as "on". */
    public int signal() { return signal; }
    public int threshold() { return signal == FOLLOW || job == Job.HERD ? 1 : signal; }
    public boolean followsSignal() { return signal == FOLLOW && !ordered; }
    /** The machines are worked one after the other, in the order they were marked, and shut down the other way round. */
    public boolean ordered() { return ordered; }
    public boolean inOrder() { return ordered && job == Job.OPERATE && lookout() != null; }
    public List<Anchor> anchors() { return anchors; }

    /** The same for every copy of this card, also after a restart. */
    public int number() {
        int n = 31 * marks() + 61 * interval + signal + (ordered ? 7919 : 0);
        for (WorkPoint p : points) n = 31 * n + (p.isInverted() ? 1 : 0);
        return n;
    }

    /** The same for every card with these marks, however it is set. */
    public int marks() {
        int n = 1;
        for (WorkPoint p : points) n = 31 * (31 * n + Long.hashCode(p.pos().asLong())) + p.mode().ordinal();
        return n;
    }

    public boolean isBlank() { return points.isEmpty() && route.path().isEmpty(); }
    /** The kind of mark without which the job can't be done at all, or null when the card is complete. */
    @Nullable
    public PointMode lacks() {
        for (PointMode m : switch (job) {
            case HAUL -> sorts() ? List.of(PointMode.TAKE) : List.of(PointMode.TAKE, PointMode.DEPOSIT); // packages can go straight to a player
            case ROUTE -> trade == Trade.PAVER ? List.of(PointMode.TAKE) : List.<PointMode>of();
            case GATHER -> List.of(PointMode.WORK, PointMode.DEPOSIT);
            case MAINTAIN -> List.of(trade == Trade.WRECKER ? PointMode.DEPOSIT : PointMode.WORK);
            default -> List.of(PointMode.WORK);
        }) if (points(m).isEmpty() || m == PointMode.WORK && hasCorners() && areas().isEmpty()) return m;
        return null;
    }

    /** Watching or sitting alone is no job. */
    public boolean hasWork() { return job == Job.ROUTE ? !route.isEmpty() : points.stream().anyMatch(p -> p.mode() != PointMode.WATCH && p.mode() != PointMode.POST); }

    /** The marks of each kind, sorted out the first time someone asks: some jobs ask on every tick. */
    @SuppressWarnings("unchecked")
    private final List<WorkPoint>[] byMode = new List[PointMode.values().length];

    public List<WorkPoint> points(PointMode mode) {
        List<WorkPoint> l = byMode[mode.ordinal()];
        if (l == null) byMode[mode.ordinal()] = l = points.stream().filter(p -> p.mode() == mode).toList();
        return l;
    }

    @javax.annotation.Nullable
    public WorkPoint pointAt(BlockPos pos) {
        for (WorkPoint p : points) if (p.pos().equals(pos)) return p;
        return null;
    }

    /** What a card reacts to. Cards that work in order can have more of them, to wait for in between; the first one gives the orders. */
    @javax.annotation.Nullable
    public WorkPoint lookout() {
        for (WorkPoint p : points) if (p.mode() == PointMode.WATCH) return p;
        return null;
    }

    /** Points mean different things in each job, so changing the job clears those that no longer fit. */
    public WorkCard withJob(Job j) {
        if (j == job) return this;
        List<WorkPoint> kept = points.stream().filter(p -> p.mode() == PointMode.DEPOSIT && j.delivers() || p.mode() == PointMode.POST && j.usesSeat()).map(p -> p.with(List.of())).toList(); // amounts are for haulers
        return edit(d -> { d.job = j; d.trade = null; d.points = kept; d.ordered = false; d.route = Route.NONE; if (j == Job.HERD) d.signal = 1; d.corners = false; if (j == Job.ROUTE || job == Job.ROUTE) d.reverse = false; }); // a herder's card shows no strength to set
    }

    /** Adds a mark or changes the one on the same block, which keeps its place in the round. */
    public WorkCard withPoint(ResourceKey<Level> dim, WorkPoint p) {
        List<WorkPoint> l = new ArrayList<>(points);
        int at = -1;
        for (int i = 0; i < l.size(); i++) if (l.get(i).pos().equals(p.pos())) at = i;
        if (at < 0) l.add(p);
        else l.set(at, p);
        return edit(d -> { d.points = l; d.dimension = Optional.of(dim); });
    }

    public WorkCard withoutPoint(BlockPos pos) {
        return withPoints(points.stream().filter(o -> !o.pos().equals(pos)).toList());
    }

    private WorkCard withPoints(List<WorkPoint> l) { return edit(d -> d.points = l); }
    private WorkCard withAnchors(List<Anchor> a) { return edit(d -> d.anchors = a); }
    /** A route may have taken an hour to record: the marks are cleared first, and only the next time the route. */
    public boolean keepsRoute() { return !points.isEmpty() && !route.isEmpty(); }
    public WorkCard withoutPoints() { return edit(d -> d.points = List.of()); }
    public WorkCard cleared() { return edit(d -> { d.points = List.of(); d.route = Route.NONE; }); }
    public WorkCard withFilter(ItemStack f) { return edit(d -> d.filter = f.isEmpty() ? ItemStack.EMPTY : f.copyWithCount(1)); }
    public WorkCard withRadius(int r) { return edit(d -> d.radius = Math.min(r, CoglingsConfig.get(CoglingsConfig.CARD_RADIUS))); }
    public WorkCard withInterval(int s) { return edit(d -> d.interval = Math.min(s, longestInterval())); }
    public WorkCard withSignal(int s) { return edit(d -> d.signal = s); }
    public WorkCard withSpeed(int rpm) { return edit(d -> d.speed = Math.min(rpm, CoglingsConfig.fastestCrank())); }
    public WorkCard reversed() { return edit(d -> d.reverse = !reverse); }
    public WorkCard withOrdered(boolean o) { return edit(d -> d.ordered = o); }
    public WorkCard withHerd(int n) { return edit(d -> d.herd = n); }
    public WorkCard withRoute(Route r, ResourceKey<Level> dim) { return edit(d -> { d.route = r; d.dimension = Optional.of(dim); }); }
    /** What is done in order: the machines, and the signals to wait for in between. */
    public List<WorkPoint> steps() {
        WorkPoint first = lookout();
        return points.stream().filter(p -> p.mode() == PointMode.WORK || p.mode() == PointMode.WATCH && p != first).toList();
    }

    // ------------------------------------------------------------------------------------------------ marks that move

    /** Server side: the same card with its marks where the blocks are now, after their ship was built, taken apart or moved. The same object when nothing changed. */
    public WorkCard follow(Level level) {
        if (points.isEmpty() || dimension.isPresent() && dimension.get() != level.dimension()) return this;
        WorkCard c = this;
        for (Anchor a : anchors) {
            Anchor now = Anchors.now(level, a);
            if (now != null && !now.equals(a)) c = c.moved(level, a, now);
        }
        c = c.anchored(level);
        return c.equals(this) ? this : c;
    }

    /** Ties each mark to the nearest dock or bell beside it. An anchor stays as it was while its marks' ship is not here, and as long as it can't be found anywhere. */
    private WorkCard anchored(Level level) {
        List<Anchor> l = new ArrayList<>();
        for (Anchor a : anchors) for (WorkPoint p : points) if (p.ship().equals(a.ship()) && !p.isHere(level) && !l.contains(a)) l.add(a);
        for (WorkPoint p : points) {
            if (l.size() >= MAX_ANCHORS || !p.isHere(level)) continue;
            Anchor a = Anchors.nearest(level, p.pos(), p.ship());
            if (a != null && !l.contains(a)) l.add(a);
        }
        for (Anchor a : anchors) if (l.size() < MAX_ANCHORS && !l.contains(a) && points.stream().anyMatch(p -> p.ship().equals(a.ship())) && (!level.isLoaded(a.pos()) || Anchors.now(level, a) == null)) l.add(a);
        return l.equals(anchors) ? this : withAnchors(l);
    }

    private Anchor closest(WorkPoint p) {
        Anchor best = null;
        for (Anchor a : anchors) if (a.ship().equals(p.ship()) && (best == null || a.pos().distSqr(p.pos()) < best.pos().distSqr(p.pos()))) best = a;
        return best;
    }

    private boolean holds(Level level, WorkPoint p, BlockPos pos) {
        return p.block().isPresent() && level.isLoaded(pos) && level.getBlockState(pos).is(p.block().get());
    }

    private WorkCard moved(Level level, Anchor from, Anchor to) {
        Rotation turn = Anchors.between(from.facing(), to.facing());
        List<WorkPoint> l = new ArrayList<>();
        boolean unsure = false, inPlace = from.pos().equals(to.pos()) && from.ship().equals(to.ship()); // a dock turned with a wrench
        for (WorkPoint p : points) {
            WorkPoint n = p;
            if (p.ship().equals(from.ship())) {
                BlockPos pos = to.pos().offset(p.pos().subtract(from.pos()).rotate(turn));
                // a chest in the harbour doesn't sail away with the ship that was built next to it
                boolean stayed = p.isHere(level) && holds(level, p, p.pos());
                boolean unseen = p.isHere(level) && !level.isLoaded(p.pos()) && !holds(level, p, pos); // it may well have stayed: decide when it is in sight again
                unsure |= unseen;
                if (!stayed && !unseen && (holds(level, p, pos) || !inPlace && from.equals(closest(p)))) n = p.moved(pos, turn, to.ship());
            }
            WorkPoint add = n;
            if (l.stream().noneMatch(o -> o.pos().equals(add.pos()))) l.add(n);
        }
        List<Anchor> a = new ArrayList<>(anchors);
        if (!unsure || a.size() >= MAX_ANCHORS) a.set(a.indexOf(from), to);
        else if (!a.contains(to)) a.add(to);
        return edit(d -> { d.points = l; d.anchors = a; });
    }

    /** Whether any of the marks is on this ship. */
    public boolean isAbout(UUID ship) {
        for (WorkPoint p : points) if (p.ship().isPresent() && p.ship().get().equals(ship)) return true;
        return false;
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof WorkCard c && job == c.job && radius == c.radius && interval == c.interval && reverse == c.reverse && signal == c.signal && speed == c.speed && ordered == c.ordered && spare == c.spare && night == c.night && corners == c.corners && trade == c.trade && herd == c.herd && route.equals(c.route)
            && points.equals(c.points) && dimension.equals(c.dimension) && anchors.equals(c.anchors) && ItemStack.matches(filter, c.filter);
    }

    @Override
    public int hashCode() {
        return Objects.hash(job, points, dimension, radius, interval, reverse, signal, speed, ordered, spare, night, corners, trade, herd, route, anchors, ItemStack.hashItemAndComponents(filter));
    }
}
