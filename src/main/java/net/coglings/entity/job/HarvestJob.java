package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.List;
import com.simibubi.create.AllTags;
import com.simibubi.create.content.contraptions.actors.harvester.HarvesterMovementBehaviour;
import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.Collections;
import net.coglings.Coglings;
import net.coglings.card.WorkCard;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.machine.Touch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Cuts ripe crops in a square around each marked block and replants them, using Create's own idea of what a ripe crop is.
 * With an axe in its hand it is a forester as well: it fells the trees that have grown there, whole, as Create's Mechanical Saw does, and puts a sapling back.
 * See Digger, Reef and Relics for what it does with other tools.
 */
public class HarvestJob extends WorkJob {
    /** Looks ripe, but there is nothing in it. */
    private static final TagKey<Block> IGNORED = TagKey.create(Registries.BLOCK, Coglings.id("not_harvestable"));
    /** Picked by hand instead of cut. */
    private static final TagKey<Block> CLICKED = TagKey.create(Registries.BLOCK, Coglings.id("click_harvest"));
    private static final HarvesterMovementBehaviour RIPENESS = new HarvesterMovementBehaviour();
    private static final int BLOCKS_PER_TICK = 48;
    private BlockPos crop;
    private int field, cursor, rest, fails;
    /** The most that one plant has given so far. */
    private int bounty;
    private boolean foundThisRound, delivering;
    /** A lonely sea pickle that bone meal would do good, and one that is getting some. */
    private BlockPos hungry, feeding;
    /** Whether this round over the marks has come past living coral that could grow more. */
    private boolean bareReef;
    private final Forester forester;
    private final Digger digger;
    private final Reef reef;
    private final Relics relics;
    private final Seeder seeder;
    private final Drum drum;
    private final Basket basket;
    private int byHand;

    public HarvestJob(Cogling c, WorkCard card) {
        super(c, card);
        forester = new Forester(this);
        digger = new Digger(this, work);
        reef = new Reef(this);
        relics = new Relics(this);
        seeder = new Seeder(this);
        drum = new Drum(c, this, new Supply(c, this, deposits));
        basket = new Basket(c);
    }

    @Override
    public void interrupt() {
        super.interrupt();
        crop = null;
        feeding = null;
        rest = 0;
        digger.interrupt();
        relics.interrupt();
        forester.interrupt();
        seeder.interrupt();
        drum.interrupt();
        byHand = 0;
    }

    @Override public void spill() {
        drum.spill();
        digger.ground.spill();
    }

    @Override public void save(net.minecraft.nbt.CompoundTag t) { forester.save(t); digger.save(t); drum.save(t); }
    @Override public void load(net.minecraft.nbt.CompoundTag t) { forester.load(t); digger.load(t); drum.load(t); }
    @Override public int loadLimit() { return Math.max(seeder.loadLimit(), forester.loadLimit()); }
    /** It has a whole tree behind it. */
    public boolean drags() { return forester.drags(); }

    /** What falls beside a plant, and the saplings of leaves that wither. */
    @Override boolean draws(net.minecraft.world.entity.Entity e) { return !Magnet.isThrown(e) && e instanceof ItemEntity i && !i.hasPickUpDelay() && Magnet.isAround(this, e, 4, 8); }

    Cogling who() { return c; }
    boolean brings() { return !deposits.isEmpty(); }
    java.util.List<net.coglings.card.WorkPoint> stores() { return deposits; }
    Basket basket() { return basket; }
    boolean mayUse(BlockPos pos) { return usable(pos); }
    net.coglings.entity.Travel.Result goTo(net.coglings.card.WorkPoint p) { return reach(p); }
    void took(net.coglings.card.WorkPoint p, ItemStack what) { handle(p, what, true); }

    @javax.annotation.Nullable private BlockPos treeAt;
    private boolean treeIs;
    private int treeAsked;

    @Override
    public CoglingStatus tick() {
        forester.letGo();
        drum.warm((ServerLevel) c.level());
        if (forester.isPlanting()) return forester.plant((ServerLevel) c.level());
        if (delivering && c.isCarrying()) return deliver();
        delivering = false;
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        if (!allowed()) {
            crop = null;
            delivering = c.isCarrying() && !deposits.isEmpty();
            return delivering ? deliver() : unreachableOr(CoglingStatus.WATCHING);
        }
        ServerLevel level = (ServerLevel) c.level();
        if (feeding != null) return feed(level);
        if (seeder.isBusy()) {
            CoglingStatus s = seeder.tick(level);
            if (!seeder.isBusy()) delivering = c.isCarrying() && !deposits.isEmpty(); // what is left of the seeds
            return s;
        }
        if (crop == null) { // bone meal out of the drum is for what grows next to it
            CoglingStatus s = drum.feed(level);
            if (s == null && drum.isBusy()) s = drum.leftovers(level);
            if (s != null) return s;
        }
        if (crop == null) { // with a pickaxe: the marked blocks themselves, whenever they have grown back
            CoglingStatus s = digger.tick(level);
            if (s != null) {
                if (!deposits.isEmpty() && c.isFull()) delivering = true;
                return s;
            }
        }
        if (crop == null && digger.bared() instanceof BlockPos p) crop = p;
        if (crop == null && digger.wantsPick()) {
            CoglingStatus s = forester.fetch(net.minecraft.tags.ItemTags.PICKAXES);
            if (s != null) return s;
        }
        if (crop == null && forester.wantsAxe()) {
            CoglingStatus s = forester.fetch(net.minecraft.tags.ItemTags.AXES);
            if (s != null) return s;
        }
        if (crop == null && forester.hasPile()) {
            CoglingStatus s = forester.gather(level);
            if (s == CoglingStatus.WORKING) delivering = true;
            if (s != null) return s;
        }
        if (crop == null) {
            if (rest-- > 0) return unreachableOr(CoglingStatus.NOTHING);
            if (!search(level)) return c.status().isStationed() ? CoglingStatus.NOTHING : c.status();
        }
        // whether something is a tree means following all of its wood: asked twice a second, not with every step towards it
        if (!crop.equals(treeAt) || c.tickCount - treeAsked >= 10) {
            treeAt = crop;
            treeAsked = c.tickCount;
            treeIs = forester.isFoot(level, crop, level.getBlockState(crop));
        }
        boolean tree = treeIs;
        BlockState found = level.getBlockState(crop);
        boolean relic = !tree && relics.finds(level, crop, found), coral = !tree && reef.cuts(level, crop, found);
        boolean wild = !tree && !relic && !coral && basket.finds(level, crop, found);
        if (!tree && !relic && !coral && !wild && !isRipe(level, crop, found)) {
            crop = null;
            return c.status();
        }
        if (relic && relics.fetch(forester) instanceof CoglingStatus s) {
            if (s == CoglingStatus.UNREACHABLE) crop = null;
            return s;
        }
        switch (relic ? digger.reach(crop) : tree ? c.travel().to(crop) : c.travel().stretch(crop)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            // a whole field behind a fence would otherwise mean one hopeless search for a path after another
            case FAILED -> { crop = null; rest = Math.min(200, 20 * ++fails); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> fails = 0;
        }
        if (relic) {
            if (!relics.brush(level, crop, found)) return CoglingStatus.WORKING;
            BlockPos brushed = crop;
            digger.ground.findsRelic(brushed, s -> store(level, brushed, s));
            c.act(crop);
            c.service().add(net.coglings.card.Job.HARVEST, 1);
            crop = null;
            if (!deposits.isEmpty() && c.isFull()) delivering = true;
            return CoglingStatus.WORKING;
        }
        if (tree) {
            if (!forester.chop(level, crop)) return CoglingStatus.WORKING; // a tree takes more than one blow
            crop = c.isFull() ? null : forester.nextFoot(level, crop); // the rest of a thick trunk, before it goes off with a single log
            if (crop == null && !deposits.isEmpty() && c.isCarrying()) delivering = true; // a tree is a load and more
            return CoglingStatus.WORKING;
        }
        if (coral && reef.isByHand(level) && byHand++ < BY_HAND) { // without a tool it has to be careful
            if (byHand % 12 == 1) c.swing(crop);
            return CoglingStatus.WORKING;
        }
        byHand = 0;
        int before = c.carried();
        if (coral) reef.cut(level, crop, found);
        else if (wild) gather(level, crop, found);
        else cut(level, crop);
        c.act(crop);
        c.service().add(net.coglings.card.Job.HARVEST, 1);
        crop = null;
        bounty = Math.max(bounty, c.carried() - before);
        if (!deposits.isEmpty() && c.isCarrying() && (c.isFull() || c.carried() + bounty > c.loadLimit())) delivering = true; // the next plant would no longer fit
        return CoglingStatus.WORKING;
    }

    private static final int BY_HAND = 60;

    /** With a basket: this one, and for those with a knack for it two more that it can reach from here. */
    private void gather(ServerLevel level, BlockPos pos, BlockState kind) {
        pickWild(level, pos, kind);
        if (c.knows(net.coglings.Talent.HANDFUL)) for (int i = 0; i < 2; i++) for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
            BlockState s = level.getBlockState(p);
            if (!basket.finds(level, p, s) || !usable(p) || !level.mayInteract(c.hands(), p)) continue;
            pickWild(level, p.immutable(), s);
            c.spend(net.coglings.CoglingsConfig.ACTION_COST.get());
            break;
        }
    }

    private void pickWild(ServerLevel level, BlockPos pos, BlockState s) {
        int times = basket.times();
        BlockHelper.destroyBlockAs(level, pos, c.hands(), ItemStack.EMPTY, 1F, drop -> store(level, pos, drop.copyWithCount(drop.getCount() * times)));
        if (level.getBlockState(pos) == s) { // a protection mod said no
            c.travel().avoid(pos);
            return;
        }
        basket.picked(level, pos, s);
        c.award("step/forager");
    }

    private boolean search(ServerLevel level) {
        boolean sows = c.is(net.coglings.Specialty.SEED_DRILL);
        for (int n = 0; n < BLOCKS_PER_TICK; n++) {
            if (areas.isEmpty()) return false;
            if (field >= areas.size()) {
                field = cursor = 0;
                boolean sowing = sows && !c.isCarrying() && !deposits.isEmpty() && seeder.begin(level);
                if (!foundThisRound && !sowing) {
                    if (c.isCarrying() && !deposits.isEmpty()) delivering = true;
                    else if (hungry != null && meal() != null) feeding = hungry;
                    else if (!forester.replant(level) && drum.leftovers(level) == null) rest = 100; // nothing ripe anywhere: look again in five seconds
                }
                foundThisRound = false;
                hungry = null;
                bareReef = false;
                seeder.newRound();
                return false;
            }
            // from one block under the lowest mark to three above the highest
            WorkCard.Area a = areas.get(field);
            int i = cursor++, wide = a.wide(), floor = wide * a.deep();
            BlockPos pos = a.min().offset(i % wide, i / floor - 1, i / wide % a.deep());
            if (cursor >= floor * (a.max().getY() - a.min().getY() + 5)) {
                cursor = 0;
                field++;
            }
            if (sows) seeder.look(level, pos, a.at().ship().isPresent());
            if (!bareReef && reef.isBare(level, pos) && usable(pos) && level.mayInteract(c.hands(), pos)) {
                bareReef = true; // coral comes before sea pickles, which would eat all the bone meal while it waits for its next meal
                hungry = null;
            }
            if (hungry == null && (bareReef ? reef.isHungry(level, pos) : isHungry(level, pos)) && usable(pos) && level.mayInteract(c.hands(), pos)) hungry = pos;
            if (usable(pos) && (isRipe(level, pos, level.getBlockState(pos)) || forester.fells(level, pos, level.getBlockState(pos)) || reef.cuts(level, pos, level.getBlockState(pos)) || relics.finds(level, pos, level.getBlockState(pos)) || basket.finds(level, pos, level.getBlockState(pos))) && level.mayInteract(c.hands(), pos)) {
                crop = pos;
                foundThisRound = true;
                return true;
            }
        }
        return false;
    }

    public static boolean isRipe(Level level, BlockPos pos, BlockState state) {
        Block b = state.getBlock();
        HarvestRule rule = HarvestRule.of(state);
        if (rule != null) return rule.isRipe(state);
        if (state.is(CLICKED)) return isLaden(state);
        if (isKelp(state)) return isKelp(level.getBlockState(pos.above())) && isKelp(level.getBlockState(pos.below())) && !isKelp(level.getBlockState(pos.below(2))); // right above the root, once it is worth it
        if (b instanceof SeaPickleBlock) return state.getValue(SeaPickleBlock.PICKLES) > 1; // one stays
        if (state.isAir() || state.is(IGNORED) || state.is(net.minecraft.tags.BlockTags.SAPLINGS) || isUpperHalf(level, pos, state) || b instanceof GrowingPlantHeadBlock || b instanceof LiquidBlock || b instanceof BaseFireBlock) return false; // these only count how far they have spread
        if (AllTags.AllBlockTags.NON_HARVESTABLE.matches(state) || b instanceof StemBlock || b instanceof AttachedStemBlock || b instanceof PitcherCropBlock) return false; // pitcher plants give no pod to replant with
        if (b instanceof BushBlock && isPartOf(level.getBlockState(pos.below()), state)) return false; // the foot is the place to cut a tall plant
        if (b instanceof SugarCaneBlock || b instanceof CactusBlock) return level.getBlockState(pos.below()).is(b) && !level.getBlockState(pos.above()).is(b); // from the top down, never the root
        if (b == Blocks.MELON || b == Blocks.PUMPKIN) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState n = level.getBlockState(pos.relative(d));
                if (n.getBlock() instanceof AttachedStemBlock && n.getValue(AttachedStemBlock.FACING) == d.getOpposite()) return true;
            }
            return false;
        }
        return RIPENESS.isValidCrop(level, pos, state);
    }

    /** Sea pickles only spread with bone meal, and only on living coral. */
    private static boolean isHungry(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof SeaPickleBlock && s.getValue(SeaPickleBlock.PICKLES) == 1 && s.getValue(SeaPickleBlock.WATERLOGGED) && level.getBlockState(pos.below()).is(net.minecraft.tags.BlockTags.CORAL_BLOCKS);
    }

    /** Where its goods go it also finds bone meal, if there is any. */
    @javax.annotation.Nullable
    private net.coglings.card.WorkPoint meal() {
        for (net.coglings.card.WorkPoint p : deposits) if (usable(p.pos()) && c.port(p) instanceof net.coglings.entity.ItemPort port && slotOf(port) >= 0) return p;
        return null;
    }

    private static int slotOf(net.coglings.entity.ItemPort port) {
        for (int i = 0; i < port.slots(); i++) if (port.peek(i, 1).is(Items.BONE_MEAL)) return i;
        return -1;
    }

    private CoglingStatus feed(ServerLevel level) {
        if (!isHungry(level, feeding) && !reef.isHungry(level, feeding)) {
            feeding = null;
            return CoglingStatus.WORKING;
        }
        if (c.load().countItem(Items.BONE_MEAL) == 0) {
            net.coglings.card.WorkPoint p = meal();
            if (p == null) {
                feeding = null;
                rest = 100;
                return unreachableOr(CoglingStatus.NOTHING);
            }
            switch (reach(p)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { feeding = null; rest = 100; return CoglingStatus.UNREACHABLE; }
                case ARRIVED -> { }
            }
            net.coglings.entity.ItemPort port = c.port(p);
            int slot = port == null ? -1 : slotOf(port);
            if (slot < 0) return CoglingStatus.WORKING;
            ItemStack got = port.take(slot, 1), over = c.pickUp(got);
            if (!over.isEmpty()) c.spawnAtLocation(over);
            handle(p, got, true);
            return CoglingStatus.WORKING;
        }
        switch (c.travel().stretch(feeding)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { feeding = null; rest = 100; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        BlockState s = level.getBlockState(feeding);
        c.load().removeItemType(Items.BONE_MEAL, 1);
        c.loadChanged();
        if (s.getBlock() instanceof SeaPickleBlock pickle) pickle.performBonemeal(level, level.random, feeding, s);
        else reef.feed(level, feeding);
        level.levelEvent(1505, feeding, 15);
        c.act(feeding);
        feeding = null;
        return CoglingStatus.WORKING;
    }

    private static boolean isKelp(BlockState s) { return s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT); }

    /** Upper halves are ripe too, but cutting them would tear the plant out. */
    private static boolean isUpperHalf(Level level, BlockPos pos, BlockState s) {
        return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER && level.getBlockState(pos.below()).is(s.getBlock());
    }

    /** Two blocks of one tall plant tell apart which part they are. Vines on a rope are the same all the way up: each of them is a plant of its own. */
    private static boolean isPartOf(BlockState a, BlockState b) { return a.is(b.getBlock()) && !isTwin(a, b); }

    private static boolean isTwin(BlockState a, BlockState b) {
        if (!a.is(b.getBlock())) return false;
        boolean grows = false;
        for (Property<?> p : a.getProperties()) if (p instanceof IntegerProperty && p.getName().equals("age")) grows = true;
            else if (!a.getValue(p).equals(b.getValue(p))) return false;
        return grows;
    }

    /** Plants that give up their fruit at a click and stay as they are. */
    private static boolean isLaden(BlockState s) {
        if (s.hasProperty(BlockStateProperties.BERRIES)) return s.getValue(BlockStateProperties.BERRIES);
        for (Property<?> p : s.getProperties()) if (p instanceof IntegerProperty age && p.getName().equals("age")) return s.getValue(age).equals(Collections.max(age.getPossibleValues()));
        return false;
    }

    private void pick(ServerLevel level, BlockPos pos, BlockState state) {
        FakePlayer hands = c.hands();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var event = CommonHooks.onRightClickBlock(hands, InteractionHand.MAIN_HAND, pos, hit);
        if (!event.isCanceled() && event.getUseBlock() != TriState.FALSE) try {
            if (state.useItemOn(ItemStack.EMPTY, level, hands, InteractionHand.MAIN_HAND, hit) == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) state.useWithoutItem(level, hands, hit);
        } catch (RuntimeException | LinkageError e) { // made for real players only
            Coglings.LOG.warn("{} can't be picked by a Cogling", state, e);
        }
        collect(level, new AABB(pos).inflate(0.5));
        for (int i = 0; i < hands.getInventory().getContainerSize(); i++) { // some hand the fruit over
            ItemStack got = hands.getInventory().removeItemNoUpdate(i), left = got.isEmpty() || deposits.isEmpty() ? got : c.pickUp(got);
            if (!left.isEmpty()) Block.popResource(level, pos, left);
        }
        if (level.getBlockState(pos) == state) c.travel().avoid(pos);
    }

    private void cut(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        HarvestRule rule = HarvestRule.of(state);
        if (rule != null ? rule.click() : state.is(CLICKED)) {
            pick(level, pos, state);
            return;
        }
        if (rule == null && isKelp(state)) { // all of it but the root, from the top down, so that nothing drifts away
            BlockPos end = pos;
            while (isKelp(level.getBlockState(end.above()))) end = end.above();
            for (BlockPos p = end; p.getY() >= pos.getY(); p = p.below()) BlockHelper.destroyBlockAs(level, p, c.hands(), ItemStack.EMPTY, 1F, drop -> store(level, pos, drop));
            if (isKelp(level.getBlockState(pos))) c.travel().avoid(pos);
            return;
        }
        if (rule == null && state.getBlock() instanceof SeaPickleBlock) {
            if (!Touch.allowed(level, pos, Direction.UP, c.hands())) { // on someone else's land
                c.travel().avoid(pos);
                return;
            }
            level.setBlockAndUpdate(pos, state.setValue(SeaPickleBlock.PICKLES, 1));
            level.levelEvent(2001, pos, Block.getId(state));
            store(level, pos, new ItemStack(state.getBlock(), state.getValue(SeaPickleBlock.PICKLES) - 1));
            return;
        }
        BlockState young = rule != null ? rule.rest(state) : replanted(state);
        if (young != null && Tended.knows(c, net.coglings.Talent.SPROUTED)) young = Tended.sprouted(young);
        ItemStack seed = new ItemStack(state.getBlock()), fruit = seed; // what it is grown for
        if (young != null) {
            List<ItemStack> yield = new ArrayList<>(Block.getDrops(state, level, pos, level.getBlockEntity(pos), c.hands(), ItemStack.EMPTY));
            int n = yield.stream().mapToInt(ItemStack::getCount).sum();
            for (ItemStack s : yield) if (!s.isEmpty() && ItemStack.isSameItem(fruit, seed)) fruit = s.copy();
            if (n == 0 || n == 1 && yield.stream().anyMatch(s -> ItemStack.isSameItem(s, seed))) { // still a bud, or only its own seed: it would start over for nothing
                c.travel().avoid(pos);
                return;
            }
            if (isTwin(level.getBlockState(pos.above()), state) || isTwin(level.getBlockState(pos.below()), state)) {
                snip(level, pos, state, young, yield);
                return;
            }
        }
        BlockPos top = pos;
        if (state.getBlock() instanceof BushBlock) while (top.getY() - pos.getY() < 4 && level.getBlockState(top.above()).is(state.getBlock())) top = top.above();
        boolean[] paid = {young == null};
        BlockHelper.destroyBlockAs(level, pos, c.hands(), ItemStack.EMPTY, 1F, drop -> {
            if (!paid[0] && ItemStack.isSameItem(drop, seed)) {
                drop.shrink(1);
                paid[0] = true;
            }
            store(level, pos, drop);
        });
        // the rest of a tall crop falls off by itself, at once or a moment later
        if (!top.equals(pos) && level.getBlockState(pos) != state) {
            for (BlockPos p = top; !p.equals(pos); p = p.below()) if (level.getBlockState(p).is(state.getBlock())) BlockHelper.destroyBlockAs(level, p, c.hands(), ItemStack.EMPTY, 1F, drop -> store(level, pos, drop));
            collect(level, new AABB(pos).minmax(new AABB(top)).inflate(0.5));
        }
        if (level.getBlockState(pos) == state) { // a protection mod said no
            c.travel().avoid(pos);
            return;
        }
        if (young != null && young.canSurvive(level, pos)) level.setBlockAndUpdate(pos, young);
        if (young != null && Tended.knows(c, net.coglings.Talent.WELL_WATERED)) Tended.water(level, pos, c.knows(net.coglings.Talent.WELL_WATERED) ? 1 : 0);
        if (Tended.wasFed(level, pos)) store(level, pos, fruit.copyWithCount(1));
    }

    /** One vine of several on the same rope. If it were gone for only a moment, those above it would fall. */
    private void snip(ServerLevel level, BlockPos pos, BlockState state, BlockState young, List<ItemStack> yield) {
        if (net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level, pos, state, c.hands())).isCanceled()) {
            c.travel().avoid(pos);
            return;
        }
        level.levelEvent(2001, pos, Block.getId(state));
        level.setBlock(pos, young, 2 | 16);
        if (level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS)) for (ItemStack s : yield) store(level, pos, s);
    }

    /** What has dropped there this very moment. */
    void collect(ServerLevel level, AABB where) {
        if (!deposits.isEmpty()) for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, where, e -> e.tickCount == 0 && e.isAlive() && !e.getItem().isEmpty())) {
            ItemStack left = c.pickUp(e.getItem().copy());
            if (left.isEmpty()) e.discard();
            else e.setItem(left);
        }
    }

    void store(ServerLevel level, BlockPos pos, ItemStack drop) {
        if (drop.isEmpty() || drum.takes(drop)) return;
        if (!c.is(net.coglings.Specialty.COMPOST_DRUM)) for (Cogling o : Tended.mates(c)) if (o.isAlive() && !o.isPaused() && o.workJob() instanceof HarvestJob h && h.drum.takes(drop)) return; // seeds for a mate's drum
        ItemStack left = deposits.isEmpty() ? drop : c.pickUp(drop);
        if (!left.isEmpty()) Block.popResource(level, pos, left);
    }

    private static BlockState replanted(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof SugarCaneBlock || b instanceof CactusBlock || b == Blocks.MELON || b == Blocks.PUMPKIN) return null;
        if (b instanceof SweetBerryBushBlock) return s.setValue(SweetBerryBushBlock.AGE, 1);
        if (b instanceof CropBlock crop) {
            BlockState y = crop.getStateForAge(0);
            if (y.is(b)) {
                for (Property<?> p : s.getProperties()) if (!p.getName().equals("age")) y = copy(s, y, p);
                return y;
            }
        }
        for (Property<?> p : s.getProperties())
            if (p instanceof IntegerProperty age && p.getName().equals("age")) return s.setValue(age, age.getPossibleValues().iterator().next());
        return null;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> p) {
        return to.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
    }
}
