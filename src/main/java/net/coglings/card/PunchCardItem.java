package net.coglings.card;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import com.simibubi.create.content.kinetics.crank.ValveHandleBlock;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.entity.job.OperateJob;
import net.coglings.machine.Dial;
import net.coglings.machine.Dials;
import net.coglings.machine.Hatch;
import net.coglings.machine.HighSeas;
import net.coglings.machine.Setting;
import net.coglings.machine.Signals;
import net.coglings.route.Order;
import net.coglings.ships.Ships;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.coglings.ModRegistry;
import net.coglings.entity.Advice;
import net.coglings.entity.Flow;
import net.coglings.entity.ItemPort;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Right-click blocks to mark them, right-click the air to choose the job, then hand the card to a Cogling. */
public class PunchCardItem extends Item {
    public PunchCardItem(Properties p) {
        super(p);
    }

    /** Machines with a number of their own that should be clicked all the same, such as bearings. */
    public static final TagKey<Block> PRESS_ONLY = TagKey.create(Registries.BLOCK, Coglings.id("press_only"));
    private static final int TOLD = 6;

    /** A card in the hand notices when its marks have moved with a ship. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (level.isClientSide || (holder.tickCount + slot) % 20 != 0) return;
        WorkCard old = read(stack), now = old.follow(level);
        if (now == old) return;
        write(stack, now);
        if (!now.points().equals(old.points()) && selected && holder instanceof Player p) p.displayClientMessage(Component.translatable("create_coglings.card.moved").withStyle(ChatFormatting.GRAY), true);
    }

    /** What a card is called where cards are listed: the name it got on an anvil, with its job behind it, or just the job. */
    public static net.minecraft.network.chat.MutableComponent label(ItemStack card) {
        net.minecraft.network.chat.MutableComponent job = read(card).calling().title();
        Component name = card.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return name == null ? job : Component.empty().append(name).append(Component.literal(" (").append(job).append(")").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** The short form, for where there is room for one word. */
    public static Component shortLabel(ItemStack card) {
        Component name = card.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return name == null ? read(card).calling().title() : name;
    }

    public static WorkCard read(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.WORK_CARD.get(), WorkCard.BLANK);
    }

    public static void write(ItemStack stack, WorkCard card) {
        if (card.equals(WorkCard.BLANK)) stack.remove(ModRegistry.WORK_CARD.get());
        else stack.set(ModRegistry.WORK_CARD.get(), card);
    }

    /** Writes on one card of a pile and puts the others away. */
    public static void writeOne(Player player, InteractionHand hand, ItemStack pile, WorkCard card) {
        if (pile.getCount() > 1) {
            ItemStack rest = pile.copyWithCount(pile.getCount() - 1);
            player.setItemInHand(hand, pile.copyWithCount(1)); // a new stack: creative mode would fill the old one up again
            int free = player.getInventory().getFreeSlot(); // the usual way of giving back would merge them into the hand again
            if (free >= 0) player.getInventory().setItem(free, rest);
            else player.drop(rest, false);
        }
        write(player.getItemInHand(hand), card);
    }

    /** Runs before the block's own right-click, so chests don't open while they are being marked. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Player player = ctx.getPlayer();
        Level level = ctx.getLevel();
        if (player == null || !player.mayBuild()) return InteractionResult.PASS;
        // a Job Board is not marked but pinned to, and that is the board's business. Sneaking still marks it, as a signal like any block
        // the same for the front of a Deployer, which takes what is held out to it
        net.minecraft.world.level.block.state.BlockState clicked = level.getBlockState(ctx.getClickedPos());
        if (!player.isShiftKeyDown() && (clicked.getBlock() instanceof net.coglings.board.JobBoardBlock || com.simibubi.create.AllBlocks.DEPLOYER.has(clicked) && clicked.getValue(com.simibubi.create.content.kinetics.deployer.DeployerBlock.FACING) == ctx.getClickedFace())) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (HighSeas.tillerOf(player) instanceof BlockPos tiller) mark(stack, level, tiller, Direction.UP, null, player, ctx.getHand()); // whatever they are looking at
        else mark(stack, level, ctx.getClickedPos(), ctx.getClickedFace(), ctx.getClickLocation(), player, ctx.getHand());
        return InteractionResult.CONSUME;
    }

    private static void mark(ItemStack stack, Level level, BlockPos pos, Direction side, @Nullable Vec3 click, Player player, InteractionHand hand) {
        if (!level.mayInteract(player, pos)) return;
        ItemStack target = stack;
        if (stack.getCount() > 1) target = stack.copyWithCount(1); // write on one card of the pile
        Component message = mark(target, level, pos, side, click, player);
        boolean done = target != stack || !message.getString().isEmpty();
        if (target != stack && !read(target).equals(read(stack))) {
            stack.shrink(1);
            ItemStack rest = stack.copy();
            player.setItemInHand(hand, target);
            if (!rest.isEmpty()) player.getInventory().placeItemBackInInventory(rest);
        }
        if (done) player.displayClientMessage(message, true);
    }

    private static Component mark(ItemStack stack, Level level, BlockPos pos, Direction side, @Nullable Vec3 click, Player player) {
        boolean sneaking = player.isShiftKeyDown();
        WorkCard card = read(stack).follow(level);
        BlockState state = level.getBlockState(pos);
        if (card.dimension().isPresent() && card.dimension().get() != level.dimension()) return deny(level, pos, "create_coglings.card.other_dimension");
        UUID ship = Ships.of(level, pos); // haulers toss things from one ship to another, everyone else stays on one
        if (card.job() != Job.HAUL) for (WorkPoint p : card.points()) if (!Objects.equals(p.ship().orElse(null), ship) && !(p.ship().isEmpty() && p.isHere(level) && p.pos().equals(pos)))
            return deny(level, pos, ship == null ? "create_coglings.card.aboard" : p.ship().isEmpty() ? "create_coglings.card.ashore" : "create_coglings.card.other_ship");
        if (!sneaking && card.isBlank() && card.trade() == null && card.job() == Job.HAUL && suggested(level, pos, state, side, click, player) instanceof Trade t && CoglingsConfig.allows(t.job)) {
            Component said = mark(stack, card.withTrade(t), level, pos, state, side, click, player, ship, false);
            return read(stack).trade() == t ? Component.empty().append(t.title()).append(". ").append(said).withStyle(said.getStyle()) : said;
        }
        return mark(stack, card, level, pos, state, side, click, player, ship, sneaking);
    }

    /** What a card that says nothing yet is probably going to be for. Null for carrying things, which is what it does anyway. */
    @Nullable
    private static Trade suggested(Level level, BlockPos pos, BlockState state, Direction side, @Nullable Vec3 click, Player player) {
        if (isCrank(state)) return Trade.CRANKER;
        if (state.getBlock() instanceof net.minecraft.world.level.block.FarmBlock || state.getBlock() instanceof net.minecraft.world.level.block.CropBlock) return Trade.FARMER;
        if (state.getBlock() instanceof net.minecraft.world.level.block.BrushableBlock) return Trade.RELIC_HUNTER;
        if (state.is(net.minecraft.tags.BlockTags.LOGS)) return Trade.FORESTER;
        if (state.is(net.minecraft.tags.BlockTags.ANVIL)) return Trade.QUARTERMASTER;
        if (state.getBlock() instanceof net.minecraft.world.level.block.BeehiveBlock) return Trade.HERDER;
        if (state.is(net.minecraft.tags.BlockTags.CORAL_BLOCKS) || state.is(net.minecraft.tags.BlockTags.CORALS)) return Trade.REEFKEEPER;
        if (holdsItems(level, pos, state, side) || Flow.isAt(level, pos, side) || HandFed.of(state) != null || HighSeas.fuelSlot(level, pos) != null || Hatch.at(level, pos, state) != null || net.coglings.order.Cookbook.Bench.at(level, pos) != null || state.getBlock() instanceof SeatBlock) return null;
        return !state.is(PRESS_ONLY) && Dials.at(level, pos, side, click, player) != null || OperateJob.canPress(level, pos, state, side) ? Trade.OPERATOR : null;
    }

    private static Component mark(ItemStack stack, WorkCard card, Level level, BlockPos pos, BlockState state, Direction side, @Nullable Vec3 click, Player player, @Nullable UUID ship, boolean sneaking) {
        WorkPoint old = card.pointAt(pos);
        if (card.job() == Job.OPERATE) return teach(stack, card, level, pos, state, side, click, player);
        if (old == null && card.job().usesSeat() && state.getBlock() instanceof SeatBlock) return seat(stack, card, level, pos, side);
        if (card.job() == Job.ROUTE && (old == null ? !sneaking || !Signals.gives(level, pos, state) : old.mode() == PointMode.WORK) && !(card.points(PointMode.WORK).isEmpty() && ship == null && holdsItems(level, pos, state, side)))
            return order(stack, card, level, pos, state, side, click, player);
        if (old != null && old.mode() == PointMode.WATCH) return watchAgain(stack, card, level, pos, state, old, sneaking);
        // on the other jobs, too, a signal says when; but in an area the same click picks an inventory as the middle
        if (old == null && sneaking && card.job() != Job.MAINTAIN && Signals.gives(level, pos, state) && !(card.job().hasArea() && holdsItems(level, pos, state, side)) && !(card.job() == Job.CRANK && isCrank(state)))
            return watch(stack, card, level, pos, side, state);
        PointMode next;
        switch (card.job()) {
            case ROUTE -> next = card.trade() == Trade.PAVER ? old == null ? PointMode.TAKE : null : old != null && old.mode() == PointMode.WORK ? null : turn(card, old);
            // food and tools come from the first kind of inventory, wool and milk go to the second
            case HERD -> next = old == null ? !sneaking && holdsItems(level, pos, state, side) ? turn(card, null) : PointMode.WORK : old.mode() == PointMode.WORK ? null : turn(card, old);
            case HAUL -> {
                if (card.sorts() && (old == null || old.mode() != PointMode.WORK) && net.coglings.order.Cookbook.Bench.at(level, pos) != null) { // somewhere to make what is ordered, first of all
                    next = old == null ? PointMode.WORK : old.mode() == PointMode.TAKE ? PointMode.DEPOSIT : null;
                    break;
                }
                if (!card.sorts() && old == null && net.coglings.order.Cookbook.Bench.at(level, pos) == net.coglings.order.Cookbook.Bench.TABLE) return deny(level, pos, "create_coglings.card.needs_sorting");
                if (old != null && old.mode() == PointMode.WORK) { // a furnace can be a place to take from as well
                    next = holdsItems(level, pos, state, side) ? PointMode.TAKE : null;
                    break;
                }
                boolean goods = old != null || holdsItems(level, pos, state, side) || Flow.isAt(level, pos, side), fed = !goods && (HandFed.of(state) != null || HighSeas.fuelSlot(level, pos) != null); // there is nothing to take out of those
                if (!goods && !fed && card.sorts() && Hatch.at(level, pos, state) == null) { // nothing in it and nothing to work with: a table, for a steward
                    next = PointMode.WORK;
                    break;
                }
                if (!goods && !fed) return deny(level, pos, Hatch.at(level, pos, state) != null ? "create_coglings.card.hatch_bare" : "create_coglings.card.needs_inventory");
                if (card.trade() == Trade.STOKER && Trade.burnsFuel(state)) { // fuel goes there; a furnace that makes charcoal can still be a place to take from, one click further
                    next = old == null ? PointMode.DEPOSIT : old.mode() == PointMode.DEPOSIT ? PointMode.TAKE : null;
                    break;
                }
                next = fed ? PointMode.DEPOSIT : turn(card, old);
            }
            case CRANK -> {
                if (old == null && !isCrank(state)) return deny(level, pos, "create_coglings.card.needs_crank");
                next = old == null ? PointMode.WORK : null;
            }
            // with an area job, inventories are where the goods go; sneak to use one as the centre of the area instead
            case HARVEST, GATHER, FISH -> next = old != null ? null : !sneaking && holdsItems(level, pos, state, side) ? PointMode.DEPOSIT : PointMode.WORK;
            // what it needs for repairs comes from the marked inventories
            case MAINTAIN, GUARD -> next = card.trade() == Trade.WRECKER ? old == null ? PointMode.DEPOSIT : null : old != null ? null : card.trade() != Trade.YARDMASTER && !sneaking && holdsItems(level, pos, state, side) ? PointMode.TAKE : PointMode.WORK;
            default -> next = old == null ? PointMode.WORK : null;
        }
        if (old != null && sneaking) next = null;
        if (next == PointMode.DEPOSIT && card.trade() == Trade.WRECKER && !holdsItems(level, pos, state, side)) return deny(level, pos, "create_coglings.card.needs_inventory");
        if (next == PointMode.WORK && card.trade() == Trade.QUARTERMASTER && !sneaking && !state.is(net.minecraft.tags.BlockTags.ANVIL)) return deny(level, pos, "create_coglings.card.needs_anvil");
        if (next == PointMode.WORK && card.trade() == Trade.YARDMASTER && card.points(PointMode.WORK).size() >= net.coglings.route.Yards.MOST) return deny(level, pos, "create_coglings.card.berths_full");
        if (next == null) {
            if (old.mode() == PointMode.WORK && card.hasCorners()) { // its partner goes too, or the corners of all later areas would pair up anew
                List<WorkPoint> corners = card.points(PointMode.WORK);
                int other = corners.indexOf(old) ^ 1;
                if (other < corners.size()) card = card.withoutPoint(corners.get(other).pos());
            }
            return remove(stack, card, level, pos, state);
        }
        if (old == null && card.isFull()) return deny(level, pos, "create_coglings.card.full");
        if (next == PointMode.WORK && card.hasCorners()) {
            List<WorkPoint> corners = card.points(PointMode.WORK);
            boolean second = corners.size() % 2 == 1;
            if (second && WorkCard.isTooLarge(corners.get(corners.size() - 1).pos(), pos)) {
                AllSoundEvents.DENY.playOnServer(level, pos, 0.6F, 1F);
                return Component.translatable("create_coglings.card.corner_far", WorkCard.widest() + 1, WorkCard.TALLEST + 1).withStyle(ChatFormatting.RED);
            }
            put(stack, card, level, WorkPoint.at(level, pos, side, next), true);
            List<WorkCard.Area> all = read(stack).areas();
            return (second && !all.isEmpty() ? Component.translatable("create_coglings.card.corner_2", all.get(all.size() - 1).wide(), all.get(all.size() - 1).deep()) : Component.translatable("create_coglings.card.corner_1")).withColor(PointMode.WORK.color);
        }
        // what goes into the top of a furnace is to be smelted, and a stoker only brings fuel
        Direction at = next == PointMode.DEPOSIT && side == Direction.UP && card.trade() == Trade.STOKER && level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity ? Direction.NORTH : side;
        Component said = put(stack, card, level, WorkPoint.at(level, pos, at, next), next != PointMode.DEPOSIT);
        return Advice.isNew(player) ? Component.empty().append(said).append(". ").append(nextStep(read(stack)).withStyle(ChatFormatting.GOLD)) : said;
    }

    /** Route cards for ships: each click shows how the next order is carried out. What goes without saying, such as keys let go, is filled in. */
    private static Component order(ItemStack stack, WorkCard card, Level level, BlockPos pos, BlockState state, Direction side, @Nullable Vec3 click, Player player) {
        WorkPoint old = card.pointAt(pos);
        if (old != null && (player.isShiftKeyDown() || old.block().isPresent() && old.block().get() != state.getBlock())) return remove(stack, card, level, pos, state);
        if (!card.points(PointMode.TAKE).isEmpty() || !card.points(PointMode.DEPOSIT).isEmpty()) return deny(level, pos, "create_coglings.card.route_is_for_car");
        if (holdsItems(level, pos, state, side)) return deny(level, pos, "create_coglings.card.route_no_cargo");
        Order order = Order.next(card);
        Dials.Found found = Dials.at(level, pos, old == null ? side : old.side(), click, player);
        List<Setting> all = found == null ? null : found.dial().helm(level, pos);
        if (order == null && all == null) return deny(level, pos, "create_coglings.card.route_knows_all");
        if (old == null && card.isFull()) return deny(level, pos, "create_coglings.card.full");
        if (all != null) return helm(stack, card, level, pos, old == null ? side : old.side(), found.dial(), all);
        if (found == null || found.dial().isTurn()) return deny(level, pos, "create_coglings.card.route_no_control");
        Setting now = found.setting();
        // it can hold down the keys of one keyboard at a time, and those are held for as long as the ship is to go ahead
        if (found.dial().released(now) != null && holdsKeysElsewhere(card, level, pos)) return deny(level, pos, "create_coglings.card.route_one_keyboard");
        for (Order o : Order.values()) if (o.axis == order.axis && o.on(card) instanceof Order.Way w && w.at().pos().equals(pos) && w.to().equals(now)) return deny(level, pos, "create_coglings.card.route_same");
        WorkPoint p = (old == null ? WorkPoint.at(level, pos, side, PointMode.WORK) : old).withOrder(order.ordinal(), now);
        MutableComponent said = Component.empty().append(order.title()).append(": ").append(found.dial().describe(level, pos, side, now));
        Order rest = order.rest();
        Setting back = rest == order || rest.on(card) != null ? null : found.dial().opposite(now);
        if (back != null && !back.equals(now)) {
            p = p.withOrder(rest.ordinal(), back);
            said.append(", ").append(rest.title()).append(": ").append(found.dial().describe(level, pos, side, back));
        }
        put(stack, card, level, p, true);
        Order next = Order.next(read(stack));
        said.withColor(PointMode.WORK.color).append(". ");
        return next == null ? said.append(Component.translatable("create_coglings.card.route_done")) : next == Order.UP ? said.append(Component.translatable("create_coglings.card.route_enough")) : said.append(next.ask());
    }

    /**
     * What the next click makes of a container on a Haul, Route or Herd card. The first container is where things come from and the second where they go, which is all that most
     * cards need. More clicks on a mark go through the other colour and then take it off. Null: it comes off.
     */
    @Nullable
    private static PointMode turn(WorkCard card, @Nullable WorkPoint old) {
        boolean elsewhere = card.points(PointMode.TAKE).stream().anyMatch(p -> p != old), only = card.points(PointMode.DEPOSIT).stream().allMatch(p -> p == old);
        if (old == null) return elsewhere && only ? PointMode.DEPOSIT : PointMode.TAKE;
        if (elsewhere && only) return old.mode() == PointMode.DEPOSIT ? PointMode.TAKE : null; // this one began as the place to deliver to
        return old.mode() == PointMode.TAKE ? PointMode.DEPOSIT : null;
    }

    /** For a first card: what to click now. */
    private static MutableComponent nextStep(WorkCard card) {
        PointMode lacks = card.lacks();
        if (lacks == null) return Advice.line("next.give");
        if (lacks == PointMode.DEPOSIT) return Advice.line(card.job() != Job.HAUL ? "next.store" : "next.deposit");
        return Advice.line(lacks == PointMode.TAKE ? "next.take" : "next.work");
    }

    private static boolean holdsKeysElsewhere(WorkCard card, Level level, BlockPos pos) {
        for (Order.Way w : Order.all(card)) if (!w.at().pos().equals(pos) && Dials.of(level, w.at().pos(), w.to()) instanceof Dial d && d.released(w.to()) != null) return true;
        return false;
    }

    /** A helm that does it all: one click shows every order that the card doesn't know from another control. One more click takes over what has changed, such as the speed. */
    private static Component helm(ItemStack stack, WorkCard card, Level level, BlockPos pos, Direction side, Dial dial, List<Setting> all) {
        if (holdsKeysElsewhere(card, level, pos)) return deny(level, pos, "create_coglings.card.route_one_keyboard");
        WorkPoint p = WorkPoint.at(level, pos, side, PointMode.WORK);
        MutableComponent said = Component.empty();
        for (int i = 0; i < all.size(); i++) {
            Order o = Order.values()[i];
            if (o.on(card) instanceof Order.Way w && !w.at().pos().equals(pos)) continue;
            p = p.withOrder(i, all.get(i));
            if (!o.isRest()) said.append(said.getSiblings().isEmpty() ? "" : "; ").append(dial.describe(level, pos, side, all.get(i)));
        }
        if (p.settings().isEmpty()) return deny(level, pos, "create_coglings.card.route_knows_all");
        if (p.equals(card.pointAt(pos))) return deny(level, pos, "create_coglings.card.route_same");
        put(stack, card, level, p, true);
        Order next = Order.next(read(stack));
        said.withColor(PointMode.WORK.color).append(". ");
        return said.append(next == null ? Component.translatable("create_coglings.card.route_done") : next.ordinal() >= Order.NEEDED ? Component.translatable("create_coglings.card.route_enough") : next.ask());
    }

    /** Operate cards: the machine shows what it should be set to. */
    private static Component teach(ItemStack stack, WorkCard card, Level level, BlockPos pos, BlockState state, Direction side, @Nullable Vec3 click, Player player) {
        boolean sneaking = player.isShiftKeyDown();
        WorkPoint old = card.pointAt(pos);
        if (old != null && old.block().isPresent() && old.block().get() != state.getBlock()) { // something else stands there now
            card = card.withoutPoint(pos);
            old = null;
        }
        if (old != null && old.mode() == PointMode.WATCH) return watchAgain(stack, card, level, pos, state, old, sneaking);
        if (old != null && (sneaking || old.mode() != PointMode.WORK || old.settings().isEmpty())) return remove(stack, card, level, pos, state);
        if (sneaking) return Signals.gives(level, pos, state) ? watch(stack, card, level, pos, side, state) : deny(level, pos, "create_coglings.card.no_signal");
        if (state.getBlock() instanceof SeatBlock) return seat(stack, card, level, pos, side);
        if (isCrank(state)) return deny(level, pos, "create_coglings.card.use_crank_job");
        Dials.Found found = state.is(PRESS_ONLY) ? null : Dials.at(level, pos, old == null ? side : old.side(), click, player);
        if (found == null && !OperateJob.canPress(level, pos, state, side)) return deny(level, pos, "create_coglings.card.not_operable");
        if (old == null) {
            if (card.isFull()) return deny(level, pos, "create_coglings.card.full");
            WorkPoint p = WorkPoint.at(level, pos, side, PointMode.WORK);
            return put(stack, card, level, found == null ? p.withSpot(click) : p.with(List.of(found.setting())), true);
        }
        List<Setting> known = old.settings();
        if (found == null) return remove(stack, card, level, pos, state);
        Setting now = found.setting(), last = known.get(known.size() - 1);
        if (found.dial().isTurn()) {
            if (known.size() > 1) return remove(stack, card, level, pos, state);
            return put(stack, card, level, old.with(List.of(last, new Setting(1 - last.row(), last.value()))), false); // and back
        }
        if (now.box() != last.box() || found.dial().read(level, pos, old.side(), last) instanceof Setting same && !same.equals(now)) return put(stack, card, level, old.with(List.of(now)), true); // another number on the same machine
        if (now.equals(last)) return remove(stack, card, level, pos, state);
        return known.size() == 1 ? put(stack, card, level, old.with(List.of(last, now)), false) : put(stack, card, level, old.with(List.of(now)), true);
    }

    private static Component watch(ItemStack stack, WorkCard card, Level level, BlockPos pos, Direction side, BlockState state) {
        boolean instead = card.lookout() != null && !(card.ordered() && card.job() == Job.OPERATE);
        if (instead) for (WorkPoint p : card.points(PointMode.WATCH)) card = card.withoutPoint(p.pos());
        if (card.isFull()) return deny(level, pos, "create_coglings.card.full");
        Component message = put(stack, card, level, WorkPoint.at(level, pos, side, PointMode.WATCH), true);
        return instead ? Component.translatable("create_coglings.card.watch_instead", state.getBlock().getName()).withColor(PointMode.WATCH.color) : message;
    }

    /** While it is on, while it is off, not at all. */
    private static Component watchAgain(ItemStack stack, WorkCard card, Level level, BlockPos pos, BlockState state, WorkPoint old, boolean sneaking) {
        return old.isInverted() || !sneaking ? remove(stack, card, level, pos, state) : put(stack, card, level, old.inverted(), false);
    }

    private static Component seat(ItemStack stack, WorkCard card, Level level, BlockPos pos, Direction side) {
        if (!card.points(PointMode.POST).isEmpty()) return deny(level, pos, "create_coglings.card.one_seat");
        if (card.isFull()) return deny(level, pos, "create_coglings.card.full");
        return put(stack, card, level, WorkPoint.at(level, pos, side, PointMode.POST), true);
    }

    private static Component put(ItemStack stack, WorkCard card, Level level, WorkPoint p, boolean high) {
        WorkCard next = card.withPoint(level.dimension(), p).follow(level);
        write(stack, next);
        AllSoundEvents.CONTROLLER_CLICK.playOnServer(level, p.pos(), 0.8F, high ? 1.2F : 0.9F);
        MutableComponent said = Words.about(level, next, p).withColor(p.mode().color);
        if (p.ship().isPresent() && next.anchors().isEmpty()) said.append(Component.translatable("create_coglings.card.no_dock").withStyle(ChatFormatting.RED)); // landing would leave the marks behind
        return said;
    }

    private static Component remove(ItemStack stack, WorkCard card, Level level, BlockPos pos, BlockState state) {
        write(stack, card.withoutPoint(pos));
        AllSoundEvents.SCROLL_VALUE.playOnServer(level, pos, 0.6F, 0.7F);
        return Component.translatable("create_coglings.card.removed", state.getBlock().getName()).withStyle(ChatFormatting.GRAY);
    }

    private static Component deny(Level level, BlockPos pos, String key) {
        AllSoundEvents.DENY.playOnServer(level, pos, 0.6F, 1F);
        return Component.translatable(key).withStyle(ChatFormatting.RED);
    }

    /** From the mouse wheel: how many things stay behind at a mark, or are kept there. */
    public static void amount(Player player, BlockPos pos, boolean up) {
        InteractionHand hand = player.getMainHandItem().getItem() instanceof PunchCardItem ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack stack = player.getItemInHand(hand);
        Level level = player.level();
        if (!(stack.getItem() instanceof PunchCardItem) || stack.getCount() > 1 || !player.mayBuild() || !player.canInteractWithBlock(pos, 2) || !level.isLoaded(pos)) return;
        WorkCard card = read(stack);
        if (!countsAt(level, card, pos) || !level.mayInteract(player, pos)) return;
        WorkPoint now = card.pointAt(pos).stepped(up);
        write(stack, card.withPoint(level.dimension(), now));
        AllSoundEvents.SCROLL_VALUE.playOnServer(level, pos, 0.4F, up ? 1.1F : 0.9F);
        player.displayClientMessage(Words.about(level, card, now).withColor(now.mode().color), true);
    }

    /** Whether the card has a mark there on which things can be counted. */
    public static boolean countsAt(Level level, WorkCard card, BlockPos pos) {
        return card.job() == Job.HAUL && card.dimension().isPresent() && card.dimension().get() == level.dimension() && card.pointAt(pos) instanceof WorkPoint p
            && (p.mode() == PointMode.TAKE || p.mode() == PointMode.DEPOSIT) && p.isHere(level) && holdsItems(level, pos, level.getBlockState(pos), p.side());
    }

    public static boolean isCrank(BlockState state) {
        return state.getBlock() instanceof HandCrankBlock && !(state.getBlock() instanceof ValveHandleBlock);
    }

    public static boolean holdsItems(Level level, BlockPos pos, BlockState state, Direction side) { return holdsItems(level, pos, state, side, true); }

    public static boolean holdsItems(Level level, BlockPos pos, BlockState state, Direction side, boolean anySide) {
        return !state.is(ItemPort.NOT_STORAGE) && (ArmInteractionPoint.isInteractable(level, pos, state) || ItemPort.handler(level, pos, side, anySide) != null) || state.getBlock() instanceof BaseRailBlock; // carts come and go
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer sp && player.mayBuild() && HighSeas.tillerOf(player) instanceof BlockPos tiller) {
            mark(stack, level, tiller, Direction.UP, null, player, hand);
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }
        if (player instanceof ServerPlayer sp) {
            if (stack.getCount() > 1) { // the menu writes on a single card
                ItemStack rest = stack.split(stack.getCount() - 1);
                int free = player.getInventory().getFreeSlot(); // the usual way of giving back would merge them into the hand again
                if (free >= 0) player.getInventory().setItem(free, rest);
                else player.drop(rest, false);
            }
            int slot = player.getInventory().selected;
            sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new PunchCardMenu(id, inv, slot), getDescription()), b -> b.writeVarInt(slot));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        WorkCard card = stack.get(ModRegistry.WORK_CARD.get());
        if (card == null) {
            tip.add(Component.translatable("create_coglings.card.blank").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        tip.add(card.calling().title().withStyle(ChatFormatting.GOLD));
        if (card.isSpare()) tip.add(Component.literal(" ").append(Component.translatable("create_coglings.card.spare")).withStyle(ChatFormatting.AQUA));
        if (card.isNight()) tip.add(Component.literal(" ").append(Component.translatable("create_coglings.card.night")).withStyle(ChatFormatting.AQUA));
        if (card.runsAway()) tip.add(Component.literal(" ").append(Component.translatable("create_coglings.card.runs_away")).withStyle(ChatFormatting.AQUA));
        if (card.job() == Job.OPERATE) {
            WorkPoint lookout = card.lookout();
            if (lookout != null) tip.add(Component.literal(" ").append(Words.about(ctx.level(), card, lookout)).withColor(lookout.mode().color));
            int shown = 0, others = card.points().size() - (lookout == null ? 0 : 1);
            for (WorkPoint p : card.points()) if (p != lookout && shown < TOLD) {
                int step = card.inOrder() ? card.steps().indexOf(p) + 1 : 0;
                tip.add(Component.literal(step > 0 ? " " + step + ". " : " ").append(Words.about(ctx.level(), card, p)).withColor(p.mode().color));
                shown++;
            }
            if (others > shown) tip.add(Component.literal(" ").append(Component.translatable("create_coglings.card.more", others - shown)).withStyle(ChatFormatting.GRAY));
        } else for (PointMode m : PointMode.values()) {
            int n = card.points(m).size();
            if (n > 0) tip.add(Component.literal(" ").append(m.title()).append(": " + n).withColor(m.color));
            int told = 0;
            for (WorkPoint p : card.points(m)) if (p.amount() > 0 && told++ < TOLD) tip.add(Component.literal("  ").append(Words.about(ctx.level(), card, p)).withStyle(ChatFormatting.GRAY));
        }
        if (card.sorts()) tip.add(Component.literal(" ").append(Component.translatable("create_coglings.card.sorts")).withStyle(ChatFormatting.GRAY));
        if (card.job() == Job.ROUTE && !card.points(PointMode.WORK).isEmpty() && !Order.isEnough(card)) tip.add(Component.literal(" ").append(Order.next(card).ask()).withStyle(ChatFormatting.YELLOW));
        if (card.job() == Job.ROUTE) tip.add(Component.literal(" ").append(card.route().isEmpty() ? Component.translatable("create_coglings.route.none") : card.route().summary()).withStyle(ChatFormatting.GRAY));
        if (card.isWalked() && !card.route().isEmpty()) tip.add(Component.literal(" ").append(Component.translatable("create_coglings.card.on_foot")).withStyle(ChatFormatting.GRAY));
        if (card.job() == Job.HERD) tip.add(Component.literal(" ").append(Component.translatable("create_coglings.screen.herd", card.herd())).withStyle(ChatFormatting.GRAY));
        if (card.job() == Job.CRANK) tip.add(Component.literal(" ").append(Component.translatable("create_coglings.card.speed", card.speed())).withStyle(ChatFormatting.GRAY));
        if (card.takesFilter() && !card.filter().isEmpty())
            tip.add(Component.literal(" ").append(Component.translatable("create_coglings.card.filter", card.filter().getHoverName())).withStyle(ChatFormatting.GRAY));
    }
}
