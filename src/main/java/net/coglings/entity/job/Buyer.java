package net.coglings.entity.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.phys.AABB;

/**
 * Brass Scales: the merchant the other way round. It takes emeralds from where it collects, buys what its filter asks for, or what lies as a sample where it delivers, and never more than that place is to hold.
 * What is money and what are goods is seen from the things themselves, so nothing has to be remembered: money only ever goes back to where it came from.
 */
final class Buyer {
    private static final int AROUND = 8, WIDE = 16, HAGGLE = 30, LOOK_EVERY = 40, SHY = 1200, ENOUGH = 64, FEW = 8, REGULAR = 4;
    private final HaulJob job;
    private final Cogling c;
    private final List<WorkPoint> sources, deposits;
    private final Map<UUID, Long> shy = new HashMap<>();
    @Nullable private AbstractVillager seller;
    @Nullable private MerchantOffer deal;
    /** It is on its way to get the money for this deal, and how often it wants to make it. */
    private int times;
    private int haggle, look, deals;

    Buyer(HaulJob job, Cogling c, List<WorkPoint> sources, List<WorkPoint> deposits) {
        this.job = job;
        this.c = c;
        this.sources = sources;
        this.deposits = deposits;
    }

    void interrupt() {
        seller = null;
        deal = null;
        times = haggle = deals = 0;
    }

    boolean isOn() { return c.is(Specialty.BRASS_SCALES) && CoglingsConfig.TRADE.get() && Trader.isPurse(c.tool()); }

    // ------------------------------------------------------------------------------------------------ what it is after

    private boolean isGoods(ItemStack s) {
        if (s.isEmpty() || s.is(Items.EMERALD)) return false;
        if (!job.card.filter().isEmpty()) return job.lets(s);
        for (WorkPoint p : deposits) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots(); i++) if (ItemStack.isSameItemSameComponents(port.peek(i, 1), s)) return true;
        return false;
    }

    /** Whether anything tells it what to buy. */
    private boolean isTold() {
        if (!job.card.filter().isEmpty()) return true;
        for (WorkPoint p : deposits) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots(); i++) if (!port.peek(i, 1).isEmpty()) return true;
        return false;
    }

    /** How many of this are still missing: up to the amount on the mark, or else one stack, or a few of what doesn't stack. */
    private int need(ItemStack s) {
        int most = 0;
        for (WorkPoint p : deposits) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port && WorkJob.accepts(port, s)) {
            int all = p.amount() > 0 ? p.amount() : Math.clamp(s.getMaxStackSize(), FEW, ENOUGH);
            most = Math.max(most, all - WorkJob.count(port, s, all));
        }
        for (ItemStack l : c.load().getItems()) if (ItemStack.isSameItemSameComponents(l, s)) most -= l.getCount();
        return most;
    }

    private int emeralds(MerchantOffer o) { return Math.max(1, o.getCostA().getCount() - (deals >= REGULAR && c.knows(Talent.REGULAR) ? 1 : 0)); }

    private boolean isSold(MerchantOffer o) {
        return !o.isOutOfStock() && o.getCostA().is(Items.EMERALD) && (o.getCostB().isEmpty() || c.knows(Talent.TWO_PRICES)) && isGoods(o.getResult()) && need(o.getResult()) > 0;
    }

    private int carried(MerchantOffer o, boolean second) {
        int n = 0;
        for (ItemStack s : c.load().getItems()) if (second ? o.getItemCostB().isPresent() && o.getItemCostB().get().test(s) : s.is(Items.EMERALD)) n += s.getCount();
        return n;
    }

    private boolean pays(MerchantOffer o) { return carried(o, false) >= emeralds(o) && (o.getCostB().isEmpty() || carried(o, true) >= o.getCostB().getCount()); }

    private boolean hasRoom(MerchantOffer o) { return c.roomFor(o.getResult()) + emeralds(o) + o.getCostB().getCount() >= o.getResult().getCount(); }

    private int stored(MerchantOffer o, boolean second) {
        int n = 0;
        for (WorkPoint p : sources) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots(); i++) {
            ItemStack s = port.peek(i, 64);
            if (second ? o.getItemCostB().get().test(s) : s.is(Items.EMERALD)) n += s.getCount();
        }
        return n;
    }

    private boolean isOpen(AbstractVillager v, long now) {
        return v.isAlive() && !v.isBaby() && !v.isSleeping() && !v.isTrading() && shy.getOrDefault(v.getUUID(), 0L) < now && (v instanceof Villager || v instanceof WanderingTrader && c.knows(Talent.WANDERERS));
    }

    private boolean sells;

    /** The nearest one who sells something of it, or whoever asks least. @param paid with what it has in its arms, or else with what lies in the chest */
    private boolean find(boolean paid) {
        long now = c.level().getGameTime();
        double r = c.knows(Talent.KNOWS_EVERYONE) ? WIDE : AROUND, least = Double.MAX_VALUE;
        boolean cheap = c.knows(Talent.BARGAIN_HUNTER);
        seller = null;
        sells = false;
        java.util.Set<AbstractVillager> all = new java.util.HashSet<>();
        for (WorkPoint p : deposits) if (job.usable(p.pos())) all.addAll(c.level().getEntitiesOfClass(AbstractVillager.class, new AABB(p.pos()).inflate(r, 4, r), v -> isOpen(v, now)));
        for (AbstractVillager v : all) for (MerchantOffer o : v.getOffers()) {
            if (!isSold(o)) continue;
            sells = true;
            if (paid ? !pays(o) || !hasRoom(o) : stored(o, false) < emeralds(o) || !o.getCostB().isEmpty() && stored(o, true) < o.getCostB().getCount()) continue;
            double far = v.distanceToSqr(c), is = cheap ? 1e6 * emeralds(o) / o.getResult().getCount() + far : far;
            if (is >= least) continue;
            least = is;
            seller = v;
            deal = o;
        }
        return seller != null;
    }

    // ------------------------------------------------------------------------------------------------ work

    CoglingStatus tick() {
        if (times > 0) return collect();
        if (seller != null) return trade((ServerLevel) c.level());
        if (c.isCarrying()) {
            if (look-- <= 0) {
                look = LOOK_EVERY;
                if (find(true)) return CoglingStatus.WORKING;
            }
            for (ItemStack s : c.load().getItems()) if (isGoods(s)) {
                job.holdBack = l -> !isGoods(l);
                return job.deliver();
            }
            return bringBack();
        }
        if (!job.allowed()) return CoglingStatus.WATCHING;
        if (look-- > 0) return CoglingStatus.NOTHING;
        look = LOOK_EVERY;
        if (!find(false)) {
            c.setAt(Component.translatable("create_coglings.goggles." + (!isTold() ? "buy_what" : sells ? "no_emeralds" : "nobody_sells")));
            return CoglingStatus.NOTHING;
        }
        int most = Math.max(emeralds(deal) + deal.getCostB().getCount(), deal.getResult().getCount()); // what it pays and what it gets both have to fit
        times = Math.min(deal.getMaxUses() - deal.getUses(), Math.ceilDiv(need(deal.getResult()), deal.getResult().getCount()));
        times = Math.max(1, Math.min(times, c.loadLimit() / most));
        c.setAt(Component.empty());
        return CoglingStatus.WORKING;
    }

    /** The money, from one chest to the next. */
    private CoglingStatus collect() {
        int coins = Math.min(times * emeralds(deal), stored(deal, false) + carried(deal, false)) - carried(deal, false), others = deal.getCostB().isEmpty() ? 0 : times * deal.getCostB().getCount() - carried(deal, true);
        if (coins > 0 || others > 0) for (WorkPoint p : sources) {
            if (!job.usable(p.pos()) || !(c.port(p) instanceof ItemPort port)) continue;
            boolean any = false;
            for (int i = 0; i < port.slots() && !any; i++) any = owes(port.peek(i, 1), coins, others) > 0;
            if (!any) continue;
            switch (job.reach(p)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { continue; }
                case ARRIVED -> { }
            }
            for (int i = 0; i < port.slots(); i++) {
                ItemStack seen = port.peek(i, 64);
                int n = Math.min(owes(seen, coins, others), c.roomFor(seen));
                if (n <= 0) continue;
                ItemStack got = port.take(i, n);
                if (got.is(Items.EMERALD)) coins -= got.getCount();
                else others -= got.getCount();
                ItemStack over = c.pickUp(got);
                if (!over.isEmpty()) c.spawnAtLocation(over);
            }
            job.from = p;
            job.handle(p, new ItemStack(Items.EMERALD), true);
            if (coins <= 0 && others <= 0) times = 0;
            return CoglingStatus.WORKING;
        }
        times = 0; // that is all there is
        if (!c.isCarrying()) seller = null;
        return CoglingStatus.WORKING;
    }

    private int owes(ItemStack s, int coins, int others) { return s.isEmpty() ? 0 : s.is(Items.EMERALD) ? coins : others > 0 && deal.getItemCostB().get().test(s) ? others : 0; }

    private void pay(java.util.function.Predicate<ItemStack> what, int n) {
        for (int i = 0; i < c.load().getContainerSize() && n > 0; i++) if (what.test(c.load().getItem(i))) n -= c.load().removeItem(i, n).getCount();
    }

    private CoglingStatus trade(ServerLevel level) {
        AbstractVillager v = seller;
        if (!isOpen(v, level.getGameTime()) || !v.getOffers().contains(deal) || !isSold(deal) || !pays(deal) || !hasRoom(deal)) {
            interrupt();
            look = 0;
            return CoglingStatus.WORKING;
        }
        if (haggle == 0) switch (c.travel().near(v.blockPosition(), 2)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                shy.put(v.getUUID(), level.getGameTime() + SHY);
                interrupt();
                return CoglingStatus.WORKING;
            }
            case ARRIVED -> { }
        }
        if (v.distanceToSqr(c) > 5 * 5) {
            haggle = 0;
            return CoglingStatus.WALKING;
        }
        v.getNavigation().stop();
        v.getLookControl().setLookAt(c, 30F, 30F);
        c.getLookControl().setLookAt(v, 30F, 30F);
        if (haggle == 0 && !net.coglings.machine.Touch.allowed(v, c.hands(), false)) { // on someone else's land
            shy.put(v.getUUID(), level.getGameTime() + SHY);
            interrupt();
            return CoglingStatus.WORKING;
        }
        if (haggle == 0) c.swing(v.blockPosition().above());
        if (++haggle < HAGGLE) return CoglingStatus.WORKING;
        haggle = 0;
        pay(s -> s.is(Items.EMERALD), emeralds(deal));
        if (!deal.getCostB().isEmpty()) pay(deal.getItemCostB().get()::test, deal.getCostB().getCount());
        ItemStack got = deal.getResult().copy(), over = c.pickUp(got);
        c.loadChanged();
        if (!over.isEmpty()) c.spawnAtLocation(over);
        deal.increaseUses();
        deals++;
        if (v instanceof Villager w) w.setVillagerXp(w.getVillagerXp() + deal.getXp());
        level.playSound(null, v, v instanceof Villager ? SoundEvents.VILLAGER_YES : SoundEvents.WANDERING_TRADER_YES, SoundSource.NEUTRAL, 0.8F, v.getVoicePitch());
        c.act(v.blockPosition().above());
        c.service().add(Job.HAUL, 1);
        c.award("job/buyer");
        return CoglingStatus.WORKING;
    }

    /** What it hasn't spent, to where the money lies. */
    private CoglingStatus bringBack() {
        CoglingStatus said = CoglingStatus.BLOCKED;
        for (WorkPoint p : sources) {
            if (!job.usable(p.pos()) || !(c.port(p) instanceof ItemPort port)) continue;
            boolean fits = false;
            for (ItemStack s : c.load().getItems()) fits |= !s.isEmpty() && WorkJob.accepts(port, s);
            if (!fits) continue;
            switch (job.reach(p)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { said = CoglingStatus.UNREACHABLE; continue; }
                case ARRIVED -> { }
            }
            for (int i = 0; i < c.load().getContainerSize(); i++) if (!c.load().getItem(i).isEmpty()) c.load().setItem(i, port.insert(c.load().getItem(i), false));
            c.loadChanged();
            job.handle(p, new ItemStack(Items.EMERALD), false);
            return CoglingStatus.WORKING;
        }
        return said;
    }
}
