package net.coglings.entity.job;

import com.simibubi.create.content.logistics.BigItemStack;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.PointMode;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.order.Dishes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A Picnic Basket: a steward who also looks after those at work. Whoever gets hungry within its range is brought something, and what they ordered last is what they like best. */
final class Picnic {
    private static final int LOOK_EVERY = 100, HUNGRY = 14, MOST = 4, REST = 20 * 120, KNOWN = 8, LUNCH = 16;
    /** Until when somebody has enough, whichever steward it was. */
    private static final Map<UUID, Long> FED = new HashMap<>();
    private final HaulJob job;
    private final Cogling c;
    private final Serving serving;
    private final List<WorkPoint> pantry;
    private final Map<UUID, ItemStack> likes = new LinkedHashMap<>();

    Picnic(HaulJob job, Cogling c, Serving serving) {
        this.job = job;
        this.c = c;
        this.serving = serving;
        pantry = job.card.points(PointMode.TAKE);
    }

    /** Somewhere in its range, seen from the pantry. */
    @Nullable
    ServerPlayer near(UUID id) {
        ServerPlayer p = c.level().getServer() == null ? null : c.level().getServer().getPlayerList().getPlayer(id);
        return p != null && p.level() == c.level() && isNear(p) ? p : null;
    }

    private boolean isNear(Player p) { return p instanceof ServerPlayer s && p.isAlive() && !p.isSpectator() && !pantry.isEmpty() && Mail.isWithin(c, s, pantry.get(0).pos()); }

    void likes(Player p, ItemStack what) {
        likes.remove(p.getUUID());
        likes.put(p.getUUID(), what.copyWithCount(1));
        if (likes.size() > KNOWN) likes.remove(likes.keySet().iterator().next());
    }

    void served(Player p) { FED.put(p.getUUID(), c.level().getGameTime() + (c.knows(Talent.SECOND_PLATE) ? REST / 2 : REST)); }

    /** Who is hungry out there? */
    void look(List<BigItemStack> known) {
        if (!c.is(Specialty.PICNIC_BASKET) || c.tickCount % LOOK_EVERY >= 10) return; // it is asked every ten ticks
        long now = c.level().getGameTime();
        List<BigItemStack> stock = null;
        for (Player q : c.level().players()) {
            if (!(q instanceof ServerPlayer p) || !isNear(p) || p.hasInfiniteMaterials() || serving.isGuest(p) || serving.hasTicket(p) || !Cogling.isFriend(c.level(), c.getOwnerUUID(), p) || p.getInventory().getFreeSlot() < 0) continue;
            long fed = FED.getOrDefault(p.getUUID(), 0L);
            if (now < fed && fed - now <= REST) continue; // a clock that was set back doesn't count
            ItemStack best = likes.getOrDefault(p.getUUID(), ItemStack.EMPTY);
            int packs = Math.min(LUNCH, best.getMaxStackSize()); // one slot and no more: sixteen cakes would fill every pocket
            boolean hungry = p.getFoodData().getFoodLevel() <= HUNGRY, lunch = !best.isEmpty() && c.knows(Talent.FAVOURITES) && p.getInventory().countItem(best.getItem()) < (packs + 1) / 2;
            if (!hungry && !lunch) continue;
            if (stock == null) stock = Crafting.stock(job, null);
            boolean there = !best.isEmpty() && count(stock, best) > 0;
            if (!there && !hungry) continue;
            if (!there && (best.isEmpty() || Crafting.fresh(job).stream().noneMatch(f -> ItemStack.isSameItemSameComponents(f, likes.get(p.getUUID()))))) best = filling(stock, 20 - p.getFoodData().getFoodLevel());
            if (best.isEmpty()) continue;
            var food = best.get(DataComponents.FOOD);
            int n = food == null || food.nutrition() <= 0 ? 1 : Math.clamp(Math.ceilDiv(20 - p.getFoodData().getFoodLevel(), food.nutrition()), 1, MOST);
            if (c.knows(Talent.SECOND_PLATE)) n *= 2;
            if (lunch && there) n = Math.max(hungry ? n : 0, packs - p.getInventory().countItem(best.getItem()));
            if (there) n = Math.min(n, count(stock, best));
            served(p); // nobody else needs to come, and if this comes to nothing it asks again in a while
            serving.bring(p, best, n);
            return;
        }
    }

    private static int count(List<BigItemStack> stock, ItemStack what) {
        for (BigItemStack b : stock) if (ItemStack.isSameItemSameComponents(b.stack, what)) return b.count;
        return 0;
    }

    /** What fills best without waste. No potions: those are for whoever asks for them. */
    private static ItemStack filling(List<BigItemStack> stock, int missing) {
        ItemStack best = ItemStack.EMPTY;
        int most = Integer.MIN_VALUE;
        for (BigItemStack b : stock) {
            var food = b.stack.get(DataComponents.FOOD);
            if (food == null || !Dishes.is(b.stack) || b.stack.has(DataComponents.POTION_CONTENTS) || food.canAlwaysEat()) continue; // golden apples are not for every day
            int is = food.nutrition() <= missing ? food.nutrition() : missing - food.nutrition();
            if (is <= most) continue;
            most = is;
            best = b.stack;
        }
        return best;
    }

    void save(CompoundTag t) {
        if (likes.isEmpty()) return;
        ListTag l = new ListTag();
        likes.forEach((id, s) -> {
            CompoundTag one = new CompoundTag();
            one.putUUID("Who", id);
            one.put("What", s.save(c.registryAccess()));
            l.add(one);
        });
        t.put("Likes", l);
    }

    void load(CompoundTag t) {
        likes.clear();
        for (Tag e : t.getList("Likes", Tag.TAG_COMPOUND)) if (e instanceof CompoundTag one && one.hasUUID("Who")) ItemStack.parse(c.registryAccess(), one.getCompound("What")).ifPresent(s -> likes.put(one.getUUID("Who"), s));
    }
}
