package net.coglings.entity.job;

import com.simibubi.create.AllItems;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.Trade;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.Tags;

/**
 * The quartermaster: mends worn tools and armor at its anvil with what its marked inventories hold, as a player would, only without experience and without wear on the anvil.
 * It sees to what players hand it, to what lies worn in those inventories, and to the tools of the crew around it, which it mends in their hands so that nobody has to stop.
 * Whoever lacks the tool for its trade gets one out of the same inventories.
 */
final class Smithy {
    static final TagKey<Item> WEAPONS = TagKey.create(Registries.ITEM, Coglings.id("guard_weapons"));
    private static final int LOOK_EVERY = 20, CHESTS_EVERY = 60, BLOW = 15, HANDOVER = 15, PATIENCE = 500, MISSED = 400;
    /** One material mends a quarter, as at any anvil. A crewmate's tool is worn when less than this is left of it. */
    private static final double WORN = 0.25, REACH = 0.9;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work, stores;
    private final Supply supply;
    private final Approach approach;
    private final java.util.Map<UUID, Long> missed = new java.util.HashMap<>();
    /** Whoever gave it what it has in its arms. It sees to one customer at a time. */
    @Nullable private UUID customer;
    /** A crewmate that it is after: to mend its tool, or to bring it the one in its arms. */
    @Nullable private Cogling mate;
    private boolean brings;
    /** What it wants to get out of an inventory first. */
    private ItemStack wanted = ItemStack.EMPTY;
    private int look, chests, hands, age;

    Smithy(Cogling c, WorkJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        work = card.points(PointMode.WORK);
        stores = card.points(PointMode.TAKE);
        supply = new Supply(c, job, stores);
        approach = new Approach(c);
    }

    void save(CompoundTag t) { if (customer != null) t.putUUID("Customer", customer); }
    void load(CompoundTag t) { customer = t.hasUUID("Customer") ? t.getUUID("Customer") : null; }

    void interrupt() {
        letGo();
        wanted = ItemStack.EMPTY;
        hands = 0;
        supply.forget();
    }

    private void letGo() {
        if (mate != null) Claims.release(c.level(), key(mate), c.getUUID());
        mate = null;
        if (brings) wanted = ItemStack.EMPTY;
        brings = false;
        hands = age = 0;
        approach.stop();
    }

    private static BlockPos key(Cogling m) { return new BlockPos(m.getId(), -100002, 0); }

    // ------------------------------------------------------------------------------------------------ what can be mended

    static boolean isAnvil(Level level, BlockPos p) { return level.getBlockState(p).is(BlockTags.ANVIL); }

    private static boolean isGear(ItemStack s) { return !s.isEmpty() && s.isDamageableItem(); }
    private static boolean mends(ItemStack gear, ItemStack s) { return !s.isEmpty() && !s.isDamageableItem() && gear.getItem().isValidRepairItem(gear, s); }
    private static int quarter(ItemStack gear) { return Math.max(1, gear.getMaxDamage() / 4); }
    private static int pieces(ItemStack gear) { return Math.min(4, (gear.getDamageValue() + quarter(gear) - 1) / quarter(gear)); }
    private static boolean isWorn(ItemStack s) { return isGear(s) && s.getMaxDamage() - s.getDamageValue() < WORN * s.getMaxDamage(); }

    private boolean hasFor(ItemStack gear) { return supply.held(s -> mends(gear, s)) > 0 || supply.with(s -> mends(gear, s)) != null; }

    /** One blow after the other, for three seconds. True when the piece is in. */
    private boolean hammer(ServerLevel level, ItemStack gear, BlockPos at) {
        if (hands % BLOW == 0) {
            c.swing(at);
            level.playSound(null, at, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.15F, 1.6F);
        }
        if (++hands < CoglingsConfig.MEND_TIME.get() * 20) return false;
        hands = 0;
        supply.use(s -> mends(gear, s), 1);
        int left = gear.getDamageValue() - quarter(gear);
        gear.setDamageValue(left * 10 < gear.getMaxDamage() ? 0 : left); // the last few scratches aren't worth another piece
        c.spend(CoglingsConfig.MEND_COST.get());
        c.service().add(Job.MAINTAIN, 1);
        c.award("quartermaster");
        c.award("job/quartermaster");
        return true;
    }

    /** What a crewmate needs for its trade, if it is one that works with a tool. */
    @Nullable
    private static Predicate<ItemStack> kit(Cogling m) {
        WorkCard w = m.workCard();
        if (w.trade() != null) switch (w.trade()) {
            case FORESTER: return s -> s.is(ItemTags.AXES);
            case MINER: return s -> s.is(ItemTags.PICKAXES);
            case HERDER: return s -> s.is(Tags.Items.TOOLS_SHEAR);
            case SPUDSLINGER: return m.has(Upgrade.PLATING) ? AllItems.POTATO_CANNON::isIn : null;
            default: break;
        }
        return switch (w.job()) {
            case GUARD -> m.has(Upgrade.PLATING) ? s -> s.is(WEAPONS) && !s.is(ItemTags.AXES) && !AllItems.POTATO_CANNON.isIn(s) : null;
            case FISH -> FishJob::isRod;
            default -> null;
        };
    }

    // ------------------------------------------------------------------------------------------------ players

    /** A player holds something worn out to it. */
    void accept(Player p, ItemStack held) {
        String say;
        if (customer != null && !customer.equals(p.getUUID())) say = "busy";
        else if (anvil((ServerLevel) c.level()) == null) say = "no_anvil";
        else if (!hasFor(held)) say = "nothing_for";
        else if (c.tension() <= 0) say = "unwound";
        else if (c.roomFor(held) < 1) say = "busy";
        else {
            letGo();
            wanted = ItemStack.EMPTY;
            customer = p.getUUID();
            p.displayClientMessage(Component.translatable("create_coglings.smithy.takes", c.getDisplayName(), held.getHoverName()).withStyle(ChatFormatting.GREEN), true);
            c.pickUp(held.split(1));
            c.level().playSound(null, c.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.3F, 1.2F);
            return;
        }
        p.displayClientMessage(Component.translatable("create_coglings.smithy." + say, c.getDisplayName(), held.getHoverName()).withStyle(ChatFormatting.RED), true);
    }

    // ------------------------------------------------------------------------------------------------ the work

    @Nullable
    private WorkPoint anvil(ServerLevel level) {
        WorkPoint best = null;
        for (WorkPoint p : work) if (job.usable(p.pos()) && isAnvil(level, p.pos()) && (best == null || c.distanceToSqr(p.pos().getCenter()) < c.distanceToSqr(best.pos().getCenter()))) best = p;
        return best;
    }

    /** The first worn piece in its arms that there is something for, or else any. */
    private ItemStack gear(boolean worn) {
        for (ItemStack s : c.load().getItems()) if (isGear(s) && (!worn || s.isDamaged() && hasFor(s))) return s;
        return ItemStack.EMPTY;
    }

    /** Null with nothing to do. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        WorkPoint anvil = anvil(level);
        if (anvil == null) {
            c.setAt(Component.translatable("create_coglings.goggles.needs_anvil"));
            return c.travel().isAvoided(work.get(0).pos()) ? CoglingStatus.UNREACHABLE : CoglingStatus.STUCK;
        }
        if (mate != null && !(mate.isAlive() && mate.level() == level && Claims.claim(level, key(mate), c.getUUID()))) letGo();
        if (mate != null) return serve(level);
        ItemStack worn = gear(true);
        if (!worn.isEmpty()) return mend(level, worn, anvil.pos());
        if (!gear(false).isEmpty()) return handBack(level);
        customer = null;
        if (!wanted.isEmpty()) {
            CoglingStatus s = supply.fetch(i -> ItemStack.isSameItemSameComponents(i, wanted), i -> true, 1, 1);
            if (s == null || s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) wanted = ItemStack.EMPTY;
            return s == null ? CoglingStatus.WORKING : s;
        }
        if (look-- <= 0) {
            look = LOOK_EVERY;
            choose(level, anvil.pos());
            if (mate != null || !wanted.isEmpty()) return CoglingStatus.WORKING;
            c.setAt(Component.empty());
        }
        return supply.giveBack(s -> true);
    }

    private CoglingStatus mend(ServerLevel level, ItemStack gear, BlockPos anvil) {
        c.setAt(Component.translatable("create_coglings.goggles.mends", gear.getHoverName()));
        if (supply.held(s -> mends(gear, s)) == 0) {
            hands = 0;
            CoglingStatus s = supply.fetch(i -> mends(gear, i), i -> true, 1, pieces(gear));
            return s == null ? CoglingStatus.WORKING : s;
        }
        switch (c.travel().to(anvil)) {
            case MOVING -> { hands = 0; return CoglingStatus.WALKING; }
            case FAILED -> { return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (hands == 0) c.face(anvil);
        if (hammer(level, gear, anvil)) c.loadChanged();
        return CoglingStatus.WORKING;
    }

    /** To whoever it is from if they are near, otherwise into an inventory. */
    private CoglingStatus handBack(ServerLevel level) {
        Player p = customer == null ? null : level.getPlayerByUUID(customer);
        if (p != null && p.isAlive() && !p.isSpectator() && p.distanceTo(c) <= CoglingsConfig.MEND_RANGE.get() && ++age < PATIENCE) {
            c.setAt(Component.translatable("create_coglings.goggles.brings_back", gear(false).getHoverName()));
            switch (approach.to(p, 1.5)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> age = PATIENCE;
                case ARRIVED -> {
                    c.lookAt(p, 90, 60);
                    for (int i = 0; i < c.load().getContainerSize(); i++) {
                        ItemStack s = c.load().getItem(i);
                        if (!isGear(s)) continue;
                        c.load().setItem(i, ItemStack.EMPTY);
                        p.displayClientMessage(Component.translatable(s.isDamaged() ? "create_coglings.smithy.partly" : "create_coglings.smithy.done", c.getDisplayName(), s.getHoverName()).withStyle(s.isDamaged() ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
                        if (!p.getInventory().add(s)) p.drop(s, false);
                    }
                    c.loadChanged();
                    level.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 1.2F);
                    c.act(Ships.blockAt(p));
                    customer = null;
                    age = 0;
                    return CoglingStatus.WORKING;
                }
            }
        }
        Component what = gear(false).getHoverName();
        CoglingStatus s = supply.giveBack(Smithy::isGear);
        if (s == null) {
            c.setAt(Component.translatable("create_coglings.goggles.keeps_gear", what));
            age = 0; // whoever it is from may come by again
            return CoglingStatus.BLOCKED;
        }
        if (gear(false).isEmpty()) {
            if (customer != null && level.getServer().getPlayerList().getPlayer(customer) instanceof Player q) q.displayClientMessage(Component.translatable("create_coglings.smithy.in_chest", c.getDisplayName(), what), false);
            customer = null;
            age = 0;
        }
        return s;
    }

    // ------------------------------------------------------------------------------------------------ the crew

    private CoglingStatus serve(ServerLevel level) {
        ItemStack theirs = mate.tool();
        if (brings && gear(false).isEmpty() && !wanted.isEmpty()) {
            CoglingStatus s = supply.fetch(i -> ItemStack.isSameItemSameComponents(i, wanted), i -> true, 1, 1);
            if (s == null) wanted = ItemStack.EMPTY;
            else if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) letGo();
            return s == null ? CoglingStatus.WORKING : s;
        }
        if (brings ? gear(false).isEmpty() : !isGear(theirs) || !theirs.isDamaged() || !hasFor(theirs)) {
            letGo();
            return CoglingStatus.WORKING;
        }
        if (++age > PATIENCE) {
            missed.put(mate.getUUID(), level.getGameTime() + MISSED);
            letGo();
            return CoglingStatus.WORKING;
        }
        c.setAt(Component.translatable(brings ? "create_coglings.goggles.hands_out" : "create_coglings.goggles.mends_for", brings ? gear(false).getHoverName() : theirs.getHoverName(), mate.getDisplayName()));
        if (!brings && hands == 0) {
            CoglingStatus s = supply.fetch(i -> mends(theirs, i), i -> true, 1, pieces(theirs));
            if (s != null) {
                if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) letGo();
                return s;
            }
        }
        if (c.distanceToSqr(mate) < 9) mate.holdStill();
        switch (approach.to(mate, REACH)) {
            case MOVING -> { if (brings) hands = 0; return CoglingStatus.WALKING; }
            case FAILED -> {
                missed.put(mate.getUUID(), level.getGameTime() + MISSED);
                letGo();
                return CoglingStatus.UNREACHABLE;
            }
            case ARRIVED -> { }
        }
        c.lookAt(mate, 90, 60);
        if (!brings) {
            age--; // not while it is at it
            hammer(level, theirs, Ships.blockAt(mate));
            return CoglingStatus.WORKING;
        }
        if (++hands < HANDOVER) return CoglingStatus.WORKING;
        for (int i = 0; i < c.load().getContainerSize(); i++) if (isGear(c.load().getItem(i))) {
            mate.setTool(c.load().getItem(i).split(1));
            break;
        }
        if (!theirs.isEmpty()) c.pickUp(theirs); // there is room: a hand was just emptied
        c.loadChanged();
        c.act(Ships.blockAt(mate));
        level.playSound(null, mate.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 0.5F, 1.2F);
        c.service().add(Job.MAINTAIN, 1);
        letGo();
        return CoglingStatus.WORKING;
    }

    private void choose(ServerLevel level, BlockPos anvil) {
        missed.values().removeIf(t -> t < level.getGameTime());
        double r = CoglingsConfig.MEND_RANGE.get(), least = Double.MAX_VALUE;
        Cogling best = null;
        ItemStack tool = ItemStack.EMPTY;
        for (Cogling m : level.getEntitiesOfClass(Cogling.class, new AABB(anvil).inflate(r), m -> m != c && m.isAlive() && m.canGetTool() && Objects.equals(m.getOwnerUUID(), c.getOwnerUUID()))) {
            double d = m.distanceToSqr(c);
            if (d >= least || missed.containsKey(m.getUUID()) || !Claims.isFree(level, key(m), c.getUUID()) || !job.usable(Ships.blockAt(m))) continue;
            ItemStack theirs = m.tool(), spare = ItemStack.EMPTY;
            if (theirs.isEmpty()) {
                Predicate<ItemStack> kit = kit(m);
                spare = kit == null ? ItemStack.EMPTY : find(s -> kit.test(s) && !isWorn(s));
                if (spare.isEmpty()) continue;
            } else if (!isWorn(theirs)) continue;
            else if (!hasFor(theirs)) {
                spare = find(s -> s.is(theirs.getItem()) && s.getDamageValue() * 2 < s.getMaxDamage());
                if (spare.isEmpty()) continue;
            }
            least = d;
            best = m;
            tool = spare;
        }
        if (best != null && Claims.claim(level, key(best), c.getUUID())) {
            mate = best;
            age = hands = 0;
            brings = !tool.isEmpty();
            wanted = tool;
            return;
        }
        if (--chests > 0) return;
        chests = CHESTS_EVERY / LOOK_EVERY;
        wanted = find(s -> isGear(s) && s.getDamageValue() >= quarter(s) && hasFor(s));
    }

    private ItemStack find(Predicate<ItemStack> what) {
        for (WorkPoint p : stores) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int k = 0; k < port.slots(); k++) {
            ItemStack s = port.peek(k, 1);
            if (!s.isEmpty() && what.test(s)) return s.copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }
}
