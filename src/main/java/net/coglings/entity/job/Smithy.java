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
import net.coglings.Specialty;
import net.coglings.Talent;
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
import net.minecraft.world.item.Items;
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
    private static final double WORN = 0.25, REACH = 0.9, HALF = 0.5, LORD = 12;
    private static final int STILL = 40, QUICKER = 3;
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
    private final Scrap scrap;
    /** With a Pocket Anvil: a dented crewmate, and whoever stands still with something worn on them. */
    private boolean dents;
    @Nullable private Player lord;
    @Nullable private net.minecraft.world.phys.Vec3 stood;
    private int still;

    Smithy(Cogling c, WorkJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        work = card.points(PointMode.WORK);
        stores = card.points(PointMode.TAKE);
        supply = new Supply(c, job, stores);
        approach = new Approach(c);
        scrap = new Scrap(c, job, work, stores, supply);
    }

    private boolean isField() { return c.is(Specialty.POCKET_ANVIL); }

    void save(CompoundTag t) { if (customer != null) t.putUUID("Customer", customer); }
    void load(CompoundTag t) { customer = t.hasUUID("Customer") ? t.getUUID("Customer") : null; }

    void interrupt() {
        letGo();
        wanted = ItemStack.EMPTY;
        hands = 0;
        supply.forget();
        scrap.interrupt();
    }

    private void letGo() {
        if (mate != null) Claims.release(c.level(), key(mate), c.getUUID());
        mate = null;
        if (brings) wanted = ItemStack.EMPTY;
        brings = dents = false;
        lord = null;
        hands = age = 0;
        approach.stop();
    }

    private static BlockPos key(Cogling m) { return new BlockPos(m.getId(), -100002, 0); }

    // ------------------------------------------------------------------------------------------------ what can be mended

    static boolean isAnvil(Level level, BlockPos p) { return level.getBlockState(p).is(BlockTags.ANVIL); }

    private static boolean isGear(ItemStack s) { return !s.isEmpty() && s.isDamageableItem(); }
    private boolean mends(ItemStack gear, ItemStack s) { return !s.isEmpty() && !s.isDamageableItem() && (newer(gear) instanceof Newer n ? s.is(Items.IRON_INGOT) : gear.getItem().isValidRepairItem(gear, s) || nugget(gear) == s.getItem()); }

    /** Nuggets mend as well, for those who know how: nine are as good as an ingot, and fewer will do for a scratch. */
    private Item nugget(ItemStack gear) { return !c.knows(Talent.NUGGETS) || !isGear(gear) ? null : gear.getItem().isValidRepairItem(gear, new ItemStack(Items.IRON_INGOT)) ? Items.IRON_NUGGET : gear.getItem().isValidRepairItem(gear, new ItemStack(Items.GOLD_INGOT)) ? Items.GOLD_NUGGET : null; }

    /** What a worn stone tool comes back as, and how much iron that takes. */
    private record Newer(Item item, int iron) {}
    @Nullable
    private Newer newer(ItemStack gear) {
        if (!c.knows(Talent.NEW_FOR_OLD) || gear.getDamageValue() * 2 < gear.getMaxDamage()) return null;
        Newer n = gear.is(Items.STONE_PICKAXE) ? new Newer(Items.IRON_PICKAXE, 3) : gear.is(Items.STONE_AXE) ? new Newer(Items.IRON_AXE, 3) : gear.is(Items.STONE_SWORD) ? new Newer(Items.IRON_SWORD, 2) : gear.is(Items.STONE_HOE) ? new Newer(Items.IRON_HOE, 2) : gear.is(Items.STONE_SHOVEL) ? new Newer(Items.IRON_SHOVEL, 1) : null;
        return n != null && iron(n.iron) ? n : null;
    }
    private boolean iron(int n) {
        int has = supply.held(s -> s.is(Items.IRON_INGOT));
        if (has >= n) return true;
        it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<Item> all = new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<>();
        supply.count(all);
        return all.getInt(Items.IRON_INGOT) >= n;
    }
    private static int quarter(ItemStack gear) { return Math.max(1, gear.getMaxDamage() / 4); }
    private int pieces(ItemStack gear) { return newer(gear) instanceof Newer n ? n.iron : nugget(gear) instanceof Item i && supply.held(s -> gear.getItem().isValidRepairItem(gear, s)) == 0 && supply.with(s -> gear.getItem().isValidRepairItem(gear, s)) == null ? Math.min(36, 9 * quarters(gear)) : Math.min(4, (gear.getDamageValue() + quarter(gear) - 1) / quarter(gear)); }
    private static int quarters(ItemStack gear) { return Math.min(4, (gear.getDamageValue() + quarter(gear) - 1) / quarter(gear)); }
    private boolean isWorn(ItemStack s) { return isGear(s) && s.getMaxDamage() - s.getDamageValue() < (isField() ? HALF : WORN) * s.getMaxDamage(); }

    private boolean hasFor(ItemStack gear) { return supply.held(s -> mends(gear, s)) > 0 || supply.with(s -> mends(gear, s)) != null; }

    /** One blow after the other, for three seconds. True when the piece is in. */
    private boolean hammer(ServerLevel level, ItemStack gear, BlockPos at) { return hammer(level, gear, at, s -> {}); }

    /** The piece may come back as another one. */
    private boolean hammer(ServerLevel level, ItemStack gear, BlockPos at, java.util.function.Consumer<ItemStack> put) {
        if (hands % BLOW == 0) {
            c.swing(at);
            level.playSound(null, at, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.15F, 1.6F);
        }
        if (++hands < CoglingsConfig.MEND_TIME.get() * 20 / (c.knows(Talent.QUICK_HAMMER) ? QUICKER : 1)) return false;
        hands = 0;
        if (newer(gear) instanceof Newer n && supply.held(s -> s.is(Items.IRON_INGOT)) >= n.iron) {
            supply.use(s -> s.is(Items.IRON_INGOT), n.iron);
            ItemStack better = gear.transmuteCopy(n.item, 1);
            better.setDamageValue(0);
            put.accept(better);
            level.playSound(null, at, SoundEvents.SMITHING_TABLE_USE, SoundSource.NEUTRAL, 0.5F, 1.2F);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, c.getX(), c.getY() + 0.9, c.getZ(), 8, 0.4, 0.3, 0.4, 0);
            c.spend(CoglingsConfig.MEND_COST.get());
            c.service().add(Job.MAINTAIN, 1);
            return true;
        }
        int share = quarter(gear);
        Predicate<ItemStack> whole = s -> !s.isEmpty() && !s.isDamageableItem() && gear.getItem().isValidRepairItem(gear, s);
        if (supply.held(whole) > 0) supply.use(whole, 1);
        else {
            Item small = nugget(gear);
            int n = Math.min(Math.min(9, supply.held(s -> s.is(small))), (9 * gear.getDamageValue() + share - 1) / share);
            supply.use(s -> s.is(small), n);
            share = Math.max(1, share * n / 9);
        }
        int left = gear.getDamageValue() - share;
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
        else if (anvil((ServerLevel) c.level()) == null && !isField()) say = "no_anvil";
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
        if (anvil == null && (isField() || scrap.isSet(level))) anvil = work.get(0); // its own is on its belt
        else if (anvil == null) {
            c.setAt(Component.translatable("create_coglings.goggles.needs_anvil"));
            return c.travel().isAvoided(work.get(0).pos()) ? CoglingStatus.UNREACHABLE : CoglingStatus.STUCK;
        }
        if (mate != null && !(mate.isAlive() && mate.level() == level && Claims.claim(level, key(mate), c.getUUID()))) letGo();
        if (mate != null) return serve(level);
        if (lord != null) return wait(level);
        ItemStack worn = gear(true);
        if (!worn.isEmpty() && (isField() || isAnvil(level, anvil.pos()))) return mend(level, worn, anvil.pos());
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
            if (mate == null && c.knows(Talent.YOUR_GEAR)) greet(level);
            if (mate != null || lord != null || !wanted.isEmpty()) return CoglingStatus.WORKING;
            c.setAt(Component.empty());
        }
        CoglingStatus s = scrap.tick(level);
        return s != null ? s : supply.giveBack(x -> true);
    }

    // ------------------------------------------------------------------------------------------------ its owner

    private static final net.minecraft.world.entity.EquipmentSlot[] WORN_ON = net.minecraft.world.entity.EquipmentSlot.values();

    /** What on them is most worn and can be mended with what there is. */
    private ItemStack worst(Player p) {
        ItemStack worst = ItemStack.EMPTY;
        for (net.minecraft.world.entity.EquipmentSlot s : WORN_ON) {
            ItemStack i = p.getItemBySlot(s);
            if (isGear(i) && i.getDamageValue() >= quarter(i) && !(newer(i) instanceof Newer) && (worst.isEmpty() || i.getDamageValue() / (double) i.getMaxDamage() > worst.getDamageValue() / (double) worst.getMaxDamage()) && hasFor(i)) worst = i;
        }
        return worst;
    }

    /** Its owner, when they have stood still beside it for a moment. */
    private void greet(ServerLevel level) {
        if (!(c.getOwner() instanceof Player p) || p.level() != level || p.isSpectator() || p.isCreative() || p.distanceTo(c) > LORD) {
            stood = null;
            return;
        }
        still = stood != null && stood.distanceToSqr(p.position()) < 0.25 ? still + LOOK_EVERY : 0;
        stood = p.position();
        if (still >= STILL && !worst(p).isEmpty()) {
            lord = p;
            hands = age = 0;
        }
    }

    private CoglingStatus wait(ServerLevel level) {
        ItemStack theirs = lord.isAlive() && lord.level() == level && stood != null && stood.distanceToSqr(lord.position()) < 1 ? worst(lord) : ItemStack.EMPTY;
        if (theirs.isEmpty() || ++age > PATIENCE) {
            letGo();
            stood = null;
            return CoglingStatus.WORKING;
        }
        c.setAt(Component.translatable("create_coglings.goggles.mends_for", theirs.getHoverName(), lord.getDisplayName()));
        if (hands == 0) {
            CoglingStatus s = supply.fetch(i -> mends(theirs, i), i -> true, 1, pieces(theirs));
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) letGo();
            if (s != null) return s;
        }
        switch (approach.to(lord, 1.5)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { letGo(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        c.lookAt(lord, 90, 60);
        age--;
        hammer(level, theirs, Ships.blockAt(lord));
        return CoglingStatus.WORKING;
    }

    /** Dents out of a crewmate, with the same hammer. */
    private CoglingStatus beat(ServerLevel level) {
        Predicate<ItemStack> alloy = AllItems.ANDESITE_ALLOY::isIn;
        if (mate.getHealth() >= mate.getMaxHealth() || ++age > PATIENCE) {
            if (age > PATIENCE) missed.put(mate.getUUID(), level.getGameTime() + MISSED);
            letGo();
            return CoglingStatus.WORKING;
        }
        if (hands == 0) {
            CoglingStatus s = supply.fetch(alloy, i -> true, 1, 2);
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) letGo();
            if (s != null) return s;
        }
        if (c.distanceToSqr(mate) < 9) mate.holdStill();
        switch (approach.to(mate, REACH)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                missed.put(mate.getUUID(), level.getGameTime() + MISSED);
                letGo();
                return CoglingStatus.UNREACHABLE;
            }
            case ARRIVED -> { }
        }
        c.lookAt(mate, 90, 60);
        if (hands++ % BLOW == 0) {
            c.swing(Ships.blockAt(mate));
            level.playSound(null, mate.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.15F, 1.9F);
        }
        if (hands < 2 * BLOW) return CoglingStatus.WORKING;
        hands = 0;
        supply.use(alloy, 1);
        mate.patch(CoglingsConfig.REPAIR.get().floatValue());
        c.spend(CoglingsConfig.ACTION_COST.get());
        c.service().add(Job.MAINTAIN, 1);
        return CoglingStatus.WORKING;
    }

    private CoglingStatus mend(ServerLevel level, ItemStack gear, BlockPos anvil) {
        c.setAt(Component.translatable("create_coglings.goggles.mends", gear.getHoverName()));
        if (supply.held(s -> mends(gear, s)) == 0) {
            hands = 0;
            CoglingStatus s = supply.fetch(i -> mends(gear, i), i -> true, 1, pieces(gear));
            return s == null ? CoglingStatus.WORKING : s;
        }
        if (!isField()) switch (c.travel().to(anvil)) {
            case MOVING -> { hands = 0; return CoglingStatus.WALKING; }
            case FAILED -> { return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        else c.travel().stop();
        BlockPos at = isField() ? c.blockPosition().relative(c.getDirection()) : anvil;
        if (hands == 0) c.face(at);
        if (hammer(level, gear, at, n -> { for (int i = 0; i < c.load().getContainerSize(); i++) if (c.load().getItem(i) == gear) c.load().setItem(i, n); })) c.loadChanged();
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
        if (dents) return beat(level);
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
            hammer(level, theirs, Ships.blockAt(mate), mate::setTool);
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
        double r = CoglingsConfig.MEND_RANGE.get() * (isField() ? 1.5 : 1), least = Double.MAX_VALUE;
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
        if (c.knows(Talent.DENTS) && hasAlloy()) for (Cogling m : level.getEntitiesOfClass(Cogling.class, new AABB(anvil).inflate(r), m -> m != c && m.isAlive() && m.getHealth() < 0.75F * m.getMaxHealth() && Objects.equals(m.getOwnerUUID(), c.getOwnerUUID()))) if (mate == null && !missed.containsKey(m.getUUID()) && job.usable(Ships.blockAt(m)) && Claims.claim(level, key(m), c.getUUID())) {
            mate = m;
            dents = true;
            age = hands = 0;
            return;
        }
        if (--chests > 0) return;
        chests = CHESTS_EVERY / LOOK_EVERY;
        wanted = find(s -> isGear(s) && s.getDamageValue() >= quarter(s) && hasFor(s));
    }

    private boolean hasAlloy() { return supply.held(AllItems.ANDESITE_ALLOY::isIn) > 0 || supply.with(AllItems.ANDESITE_ALLOY::isIn) != null; }

    private ItemStack find(Predicate<ItemStack> what) {
        for (WorkPoint p : stores) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int k = 0; k < port.slots(); k++) {
            ItemStack s = port.peek(k, 1);
            if (!s.isEmpty() && what.test(s)) return s.copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }
}
