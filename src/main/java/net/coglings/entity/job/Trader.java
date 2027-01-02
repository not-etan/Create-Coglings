package net.coglings.entity.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.phys.AABB;

/**
 * The merchant in a hauler: with an emerald in its hand, it offers what it carries to the villagers around the places it delivers to,
 * and delivers the emeralds instead. It only sells, one thing for emeralds, at the price anyone gets who is neither hero nor friend.
 * Its custom uses up a villager's stock like a player's, but teaches the villager nothing and leaves no experience lying about.
 */
final class Trader {
    private static final int AROUND = 8, LOOK_EVERY = 40, HAGGLE = 30, SHY = 1200;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> deposits;
    /** Villagers it found no way to, and until when it leaves them be. */
    private final Map<UUID, Long> shy = new HashMap<>();
    @Nullable private Villager customer;
    private int haggle, look;

    Trader(Cogling c, WorkJob job, List<WorkPoint> deposits) {
        this.c = c;
        this.job = job;
        this.deposits = deposits;
    }

    static boolean isPurse(ItemStack s) { return s.is(Items.EMERALD); }

    void interrupt() {
        customer = null;
        haggle = 0;
    }

    private CoglingStatus waiting() {
        c.getNavigation().stop();
        c.setAt(net.minecraft.network.chat.Component.translatable("create_coglings.goggles.no_customers"));
        return CoglingStatus.NOTHING;
    }

    /** What this villager gives emeralds for, out of what is in its arms. @param soldOut also what it has no emeralds left for today */
    @Nullable
    private MerchantOffer offer(Villager v, boolean soldOut) {
        for (MerchantOffer o : v.getOffers()) {
            if (o.isOutOfStock() && !soldOut || !o.getResult().is(Items.EMERALD) || !o.getCostB().isEmpty()) continue;
            ItemStack price = o.getCostA();
            if (held(o) >= price.getCount() && price.getCount() > 0) return o;
        }
        return null;
    }

    private int held(MerchantOffer o) {
        int n = 0;
        for (ItemStack s : c.load().getItems()) if (o.getItemCostA().test(s)) n += s.getCount();
        return n;
    }

    private boolean serves(Villager v, long now) {
        return v.isAlive() && !v.isBaby() && !v.isSleeping() && !v.isTrading() && shy.getOrDefault(v.getUUID(), 0L) < now && offer(v, false) != null;
    }

    @Nullable
    private Villager search(ServerLevel level) {
        long now = level.getGameTime();
        Villager best = null;
        double least = Double.MAX_VALUE;
        for (WorkPoint p : deposits) {
            if (!job.usable(p.pos())) continue;
            for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(p.pos()).inflate(AROUND, 4, AROUND), v -> serves(v, now))) {
                double d = v.distanceToSqr(c);
                if (d < least) {
                    least = d;
                    best = v;
                }
            }
        }
        return best;
    }

    /** Someone around buys this, only not now: asleep, busy, or out of emeralds until the next visit to the workbench. */
    private boolean waits;
    /** It has too little of something for one trade, though it could carry enough. */
    private boolean isShort;
    /** What someone around buys, now or later: that stays in its arms. */
    private final List<net.minecraft.world.item.trading.ItemCost> shortOf = new java.util.ArrayList<>();

    /** With nobody to sell to right now: what to do with the load. */
    private void weigh(ServerLevel level) {
        long now = level.getGameTime();
        boolean tooDear = false;
        waits = isShort = false;
        shortOf.clear();
        for (WorkPoint p : deposits) {
            if (!job.usable(p.pos())) continue;
            for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(p.pos()).inflate(AROUND, 4, AROUND), v -> v.isAlive() && !v.isBaby() && shy.getOrDefault(v.getUUID(), 0L) < now)) for (MerchantOffer o : v.getOffers()) {
                if (!o.getResult().is(Items.EMERALD) || !o.getCostB().isEmpty()) continue;
                int held = held(o), price = o.getCostA().getCount();
                if (held == 0 || price <= 0) continue;
                if (held < price && price > c.loadLimit()) {
                    tooDear = true;
                    continue;
                }
                if (held >= price) waits = true;
                else isShort = true;
                shortOf.add(o.getItemCostA());
            }
        }
        if (tooDear && !waits && shortOf.isEmpty()) c.setAt(net.minecraft.network.chat.Component.translatable("create_coglings.goggles.too_dear", net.coglings.Upgrade.FRAME.item().getDescription()));
    }

    /** It keeps what it has and goes back for more, instead of delivering goods where emeralds belong. */
    boolean isSavingUp() { return customer == null && !waits && isShort && CoglingsConfig.TRADE.get() && isPurse(c.tool()); }

    /** Its customers are away for now: it waits, and only what they don't buy goes to the chests. */
    boolean isWaiting() { return customer == null && waits && CoglingsConfig.TRADE.get() && isPurse(c.tool()); }

    boolean keeps(ItemStack s) {
        for (net.minecraft.world.item.trading.ItemCost k : shortOf) if (k.test(s)) return true;
        return false;
    }

    private final List<net.minecraft.world.item.trading.ItemCost> asked = new java.util.ArrayList<>();
    private long askedAt = -1;

    /** Whether anyone around gives emeralds for this, now or later. */
    boolean isAsked(ItemStack s) {
        long now = c.level().getGameTime();
        if (askedAt < 0 || now - askedAt >= LOOK_EVERY) {
            askedAt = now;
            asked.clear();
            for (WorkPoint p : deposits) if (job.usable(p.pos())) for (Villager v : c.level().getEntitiesOfClass(Villager.class, new AABB(p.pos()).inflate(AROUND, 4, AROUND), v -> v.isAlive() && !v.isBaby()))
                for (MerchantOffer o : v.getOffers()) if (o.getResult().is(Items.EMERALD) && o.getCostB().isEmpty()) asked.add(o.getItemCostA());
        }
        for (var k : asked) if (k.test(s)) return true;
        return false;
    }

    /** How many of this make one trade, as far as it can carry that, or 0. */
    int lot(ItemStack s) {
        int least = 0;
        if (isAsked(s)) for (var k : asked) if (k.test(s) && k.count() <= c.loadLimit() && (least == 0 || k.count() < least)) least = k.count();
        return least;
    }

    /** Its arms have changed. */
    void lookAgain() { look = 0; }

    /** Null when nobody around wants what it has: then it is delivered like anything else. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (!CoglingsConfig.TRADE.get() || !isPurse(c.tool()) || deposits.isEmpty()) {
            waits = isShort = false;
            shortOf.clear();
            return null;
        }
        if (customer == null) {
            if (look-- > 0) return waits ? waiting() : null;
            look = LOOK_EVERY;
            customer = search(level);
            if (customer == null) {
                weigh(level);
                return waits ? waiting() : null;
            }
            look = 0;
            waits = isShort = false;
            shortOf.clear();
        }
        Villager v = customer;
        if (!serves(v, level.getGameTime())) {
            interrupt();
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
        if (v.distanceToSqr(c) > 5 * 5) { // wandered off in the middle of it
            haggle = 0;
            return CoglingStatus.WALKING;
        }
        v.getNavigation().stop();
        v.getLookControl().setLookAt(c, 30F, 30F);
        c.getLookControl().setLookAt(v, 30F, 30F);
        if (haggle == 0) c.swing(v.blockPosition().above());
        if (++haggle < HAGGLE) return CoglingStatus.WORKING;
        haggle = 0;
        MerchantOffer o = offer(v, false);
        if (o == null) {
            interrupt();
            return CoglingStatus.WORKING;
        }
        int owed = o.getCostA().getCount();
        for (int i = 0; i < c.load().getContainerSize() && owed > 0; i++) {
            ItemStack s = c.load().getItem(i);
            if (!o.getItemCostA().test(s)) continue;
            int n = Math.min(owed, s.getCount());
            c.load().removeItem(i, n);
            owed -= n;
        }
        c.loadChanged();
        ItemStack over = c.pickUp(o.getResult().copy());
        if (!over.isEmpty()) c.spawnAtLocation(over);
        o.increaseUses();
        v.setVillagerXp(v.getVillagerXp() + o.getXp());
        level.playSound(null, v, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.8F, v.getVoicePitch());
        c.act(v.blockPosition().above()); // which also costs what any action costs
        c.service().add(net.coglings.card.Job.HAUL, 1);
        c.award("merchant");
        return CoglingStatus.WORKING;
    }
}
