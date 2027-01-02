package net.coglings.entity;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlockEntity;
import com.simibubi.create.content.logistics.stockTicker.StockTickerInteractionHandler;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.entity.job.Crafting;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A Stock Slate: the one at the Stock Ticker keeps an eye on what there once was plenty of, and says so before it is gone. It moves and makes nothing by itself. */
final class Stocktaker {
    private static final int EVERY = 200, PLENTY = 128, SOME = 48, LOW = 16, AGAIN = 64, KINDS = 64, SILENCE = 1200, PAST = 6, SOON = 600, MORE = 64, RUSH = 32, DAY = 24000, LISTED = 3;
    /** Of two keepers with the same owner in one network only one has the say. */
    private record Say(UUID who, long until) {}
    private record Desk(UUID network, @Nullable UUID owner) {}
    private static final Map<Desk, Say> SAYS = new HashMap<>();

    private record Key(ItemStack s) {
        @Override public boolean equals(Object o) { return o instanceof Key k && ItemStack.isSameItemSameComponents(s, k.s); }
        @Override public int hashCode() { return ItemStack.hashItemAndComponents(s); }
    }

    private static final class Mark {
        /** What there was a minute ago and since. */
        final List<Integer> past = new ArrayList<>();
        int most, now;
        boolean told, warned;
    }

    private final Cogling c;
    private final Map<Key, Mark> marks = new LinkedHashMap<>();
    private final Map<Key, Integer> yesterday = new HashMap<>();
    private long quiet, day = -1;
    private int total = -1;
    private boolean low, shows;
    /** Something is low, or is about to be. */
    private boolean presses;

    Stocktaker(Cogling c) { this.c = c; }

    /** Every tick, on the server. */
    void tick() {
        if (c.tickCount % 20 != 0) return;
        if (!c.is(Specialty.STOCK_SLATE)) {
            if (shows || low) rest();
            return;
        }
        if (presses && c.knows(Talent.RUSH_ORDER)) for (Cogling o : c.level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(RUSH), o -> Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()) && o.trade() != null && o.trade().job == Job.HAUL)) o.pace().keep();
        if ((c.tickCount + c.getId() / 20 * 20) % EVERY != 0) return;
        BlockPos at = StockTickerInteractionHandler.getStockTickerPosition(c);
        if (at == null || !(c.level().getBlockEntity(at) instanceof StockTickerBlockEntity t) || t.behaviour == null || t.behaviour.freqId == null) return;
        long now = c.level().getGameTime();
        Desk desk = new Desk(t.behaviour.freqId, c.getOwnerUUID());
        Say says = SAYS.get(desk);
        if (says != null && !says.who.equals(c.getUUID()) && says.until > now && says.until <= now + 2 * EVERY) {
            rest();
            return;
        }
        SAYS.put(desk, new Say(c.getUUID(), now + 2 * EVERY));
        look(t.getRecentSummary().getStacks(), t.behaviour.freqId, now);
    }

    private void rest() {
        low = presses = false;
        show(ItemStack.EMPTY);
        c.setAt(Component.empty());
    }

    private void show(ItemStack s) {
        if (!c.isCarrying() && (shows || !s.isEmpty()) && !ItemStack.matches(c.shownItem(), s)) c.showItem(s);
        shows = !s.isEmpty();
    }

    private void look(List<BigItemStack> stock, UUID network, long now) {
        Map<Key, Integer> all = new HashMap<>();
        int sum = 0;
        for (BigItemStack b : stock) if (b.count < BigItemStack.INF) { // a creative crate never runs out
            all.merge(new Key(b.stack.copyWithCount(1)), b.count, Integer::sum);
            sum += b.count;
        }
        if (total >= 0 && sum != total) c.mastery().learn(Job.HAUL);
        total = sum;
        int plenty = c.knows(Talent.SHARP_EYE) ? SOME : PLENTY;
        all.forEach((k, n) -> { if (n >= plenty && !marks.containsKey(k)) marks.put(k, new Mark()); });
        List<BigItemStack> out = new ArrayList<>(), tell = new ArrayList<>();
        Map<Mark, Integer> soon = new LinkedHashMap<>();
        List<BigItemStack> ends = new ArrayList<>();
        Map<Mark, Key> names = new HashMap<>();
        marks.forEach((k, m) -> {
            m.now = all.getOrDefault(k, 0);
            m.most = Math.max(m.most, m.now);
            m.past.add(m.now);
            if (m.past.size() > PAST + 1) m.past.remove(0);
            if (m.now >= Math.min(AGAIN, m.most)) m.told = false;
            if (m.now > m.past.get(0)) m.warned = false;
            if (m.now <= LOW) {
                out.add(new BigItemStack(k.s, m.now));
                if (!m.told) tell.add(new BigItemStack(k.s, m.now));
            } else if (c.knows(Talent.FORECAST) && m.past.size() > PAST) {
                int gone = m.past.get(0) - m.now, left = gone <= 0 ? SOON : (int) ((long) m.now * PAST * EVERY / 20 / gone);
                if (left < SOON) ends.add(new BigItemStack(k.s, m.now));
                if (left < SOON && !m.warned) {
                    soon.put(m, Math.max(1, left / 60));
                    names.put(m, k);
                }
            }
        });
        if (marks.size() > KINDS) marks.entrySet().stream().sorted(Comparator.comparingInt(e -> e.getValue().now <= LOW ? Integer.MAX_VALUE : e.getValue().most)).limit(marks.size() - KINDS).map(Map.Entry::getKey).toList().forEach(marks::remove);
        low = !out.isEmpty();
        presses = low || !ends.isEmpty();
        show(low ? out.get(0).stack.copyWithCount(1) : ItemStack.EMPTY);
        c.setAt(low ? Component.translatable("create_coglings.stock.out", Crafting.names(out)) : Component.empty());
        if (c.knows(Talent.HAS_IT_MADE)) for (BigItemStack b : java.util.stream.Stream.concat(out.stream(), ends.stream()).toList()) if (Crafting.more(c, network, b.stack, MORE)) {
            c.act(c.blockPosition().above());
            break; // one thing at a time
        }
        if (!(c.getOwnerUUID() != null && c.level().getServer() != null && c.level().getServer().getPlayerList().getPlayer(c.getOwnerUUID()) instanceof ServerPlayer p)) return;
        report(p, all);
        if (now < quiet && quiet <= now + SILENCE || tell.isEmpty() && soon.isEmpty()) return;
        quiet = now + SILENCE;
        if (!tell.isEmpty()) say(p, Component.translatable("create_coglings.stock.low", Crafting.names(tell)));
        for (BigItemStack b : tell) marks.get(new Key(b.stack)).told = true;
        soon.forEach((m, min) -> {
            say(p, Component.translatable("create_coglings.stock.soon", names.get(m).s.getHoverName(), min));
            m.warned = true;
        });
        c.say(Noise.WORK);
    }

    private void say(ServerPlayer p, Component what) { p.sendSystemMessage(Component.translatable("create_coglings.stock.says", c.getDisplayName(), what)); }

    /** Once every morning: what has become more, and what less. */
    private void report(ServerPlayer p, Map<Key, Integer> all) {
        long today = c.level().getDayTime() / DAY;
        if (today == day) return;
        if (day >= 0 && c.knows(Talent.MORNING_REPORT)) {
            Map<Key, Integer> change = new HashMap<>();
            all.forEach((k, n) -> change.merge(k, n, Integer::sum));
            yesterday.forEach((k, n) -> change.merge(k, -n, Integer::sum));
            MutableComponent more = list(change, 1), less = list(change, -1);
            if (more != null) say(p, Component.translatable("create_coglings.stock.more", more.withStyle(ChatFormatting.GREEN)));
            if (less != null) say(p, Component.translatable("create_coglings.stock.less", less.withStyle(ChatFormatting.GOLD)));
        }
        day = today;
        yesterday.clear();
        yesterday.putAll(all);
    }

    @Nullable
    private static MutableComponent list(Map<Key, Integer> change, int sign) {
        List<BigItemStack> l = change.entrySet().stream().filter(e -> e.getValue() * sign > 0).sorted(Comparator.comparingInt(e -> -sign * e.getValue())).limit(LISTED).map(e -> new BigItemStack(e.getKey().s, sign * e.getValue())).toList();
        return l.isEmpty() ? null : Component.empty().append(Crafting.names(l));
    }

    // ------------------------------------------------------------------------------------------------ after a restart

    void save(CompoundTag t) {
        if (marks.isEmpty() && day < 0) return;
        CompoundTag all = new CompoundTag();
        ListTag l = new ListTag();
        marks.forEach((k, m) -> {
            CompoundTag o = write(k, m.most);
            if (m.told) o.putBoolean("Told", true);
            l.add(o);
        });
        all.put("Marks", l);
        if (c.knows(Talent.MORNING_REPORT)) {
            ListTag y = new ListTag();
            yesterday.entrySet().stream().sorted(Comparator.comparingInt(e -> -e.getValue())).limit(KINDS).forEach(e -> y.add(write(e.getKey(), e.getValue())));
            all.put("Yesterday", y);
            if (yesterday.size() <= KINDS) all.putLong("Day", day);
        }
        t.put("Stock", all);
    }

    private CompoundTag write(Key k, int n) {
        CompoundTag o = new CompoundTag();
        o.put("What", k.s.save(c.registryAccess()));
        o.putInt("Count", n);
        return o;
    }

    void load(CompoundTag t) {
        marks.clear();
        yesterday.clear();
        CompoundTag all = t.getCompound("Stock");
        for (Tag x : all.getList("Marks", Tag.TAG_COMPOUND)) if (x instanceof CompoundTag o) ItemStack.parse(c.registryAccess(), o.getCompound("What")).ifPresent(s -> {
            Mark m = new Mark();
            m.most = o.getInt("Count");
            m.told = o.getBoolean("Told");
            marks.put(new Key(s), m);
        });
        for (Tag x : all.getList("Yesterday", Tag.TAG_COMPOUND)) if (x instanceof CompoundTag o) ItemStack.parse(c.registryAccess(), o.getCompound("What")).ifPresent(s -> yesterday.put(new Key(s), o.getInt("Count")));
        day = all.contains("Day") ? all.getLong("Day") : -1;
    }
}
