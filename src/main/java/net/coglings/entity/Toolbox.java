package net.coglings.entity;

import com.simibubi.create.api.equipment.potatoCannon.PotatoCannonProjectileType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;

/** A Crew Toolbox: four kinds of things that its mates take out as they pass, when they need them for their work. Whoever wears it doesn't. It remembers the kinds, and fills up at the marked chests that it comes past. Server side. */
public final class Toolbox {
    public static final int PLACES = 4;
    /** So many of what doesn't stack, such as potions. */
    private static final int SINGLE = 8, LOOK = 20;
    private static final TagKey<Item> KINDS = TagKey.create(Registries.ITEM, Coglings.id("crew_toolbox"));
    /** All that are about, so that nobody has to look for one where there is none. */
    private static final Set<Cogling> WEARERS = Collections.newSetFromMap(new WeakHashMap<>());

    /** One kind of thing, and how many there are. None is a place that waits for more. */
    private static final class Place {
        final ItemStack kind;
        int n;
        Place(ItemStack kind, int n) { this.kind = kind; this.n = n; }
        int room() { return most(kind) - n; }
        boolean is(ItemStack s) { return ItemStack.isSameItemSameComponents(kind, s); }
    }

    private final Cogling c;
    private final List<Place> places = new ArrayList<>(PLACES);

    Toolbox(Cogling c) { this.c = c; }

    private static int most(ItemStack kind) { return kind.getMaxStackSize() == 1 ? SINGLE : kind.getMaxStackSize(); }

    /** Whether a player means the toolbox when they hold this out to its wearer. Available on both sides. */
    static boolean isFor(Cogling c, ItemStack s) {
        return !s.isEmpty() && (s.getItem() instanceof BlockItem || s.getItem() instanceof PotionItem || s.has(net.minecraft.core.component.DataComponents.FOOD) || s.is(KINDS) || PotatoCannonProjectileType.getTypeForItem(c.level().registryAccess(), s.getItem()).isPresent());
    }

    /** Out of a player's hand. False when nothing of it fits. */
    boolean put(Player p, ItemStack held) {
        Place at = places.stream().filter(x -> x.is(held)).findFirst().orElse(null);
        if (at == null) {
            if (places.size() == PLACES) places.stream().filter(x -> x.n == 0).findFirst().ifPresent(places::remove); // what has run out makes room
            if (places.size() == PLACES) return false;
            places.add(at = new Place(held.copyWithCount(1), 0));
        }
        int n = Math.min(at.room(), held.getCount());
        if (n <= 0) return false;
        at.n += n;
        held.consume(n, p);
        c.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.5F, 1.5F);
        p.displayClientMessage(Component.translatable("create_coglings.toolbox.filled", c.getDisplayName(), contents()).withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    /** "12 Potatoes, 64 Oak Planks". */
    public Component contents() { return places.isEmpty() ? Component.translatable("create_coglings.goggles.empty") : ComponentUtils.formatList(places, x -> Component.literal(x.n + " ").append(x.kind.getHoverName())); }

    /** All of it back to the player. */
    void empty(Player p) {
        for (Place x : places) while (x.n > 0) {
            int n = Math.min(x.n, x.kind.getMaxStackSize());
            p.getInventory().placeItemBackInInventory(x.kind.copyWithCount(n));
            x.n -= n;
        }
        places.clear();
    }

    /** In any tick in which it works. */
    void tick(WorkCard card) {
        if ((c.tickCount + c.getId()) % LOOK != 0 || !c.has(Upgrade.TOOLBOX)) return;
        double r = CoglingsConfig.TOSS.get();
        for (Place x : places) if (x.n * 2 <= most(x.kind)) for (WorkPoint p : card.points()) {
            if (!p.isHere(c.level()) || Ships.centre(c.level(), p.pos()).distanceToSqr(c.position()) > r * r || !(c.port(p) instanceof ItemPort port)) continue;
            for (int i = 0; i < port.slots() && x.room() > 0; i++) {
                if (!x.is(port.peek(i, 1))) continue;
                ItemStack got = port.take(i, x.room());
                if (got.isEmpty()) continue;
                x.n += got.getCount();
                c.toss(p.pos(), got.copyWithCount(1), true);
            }
        }
    }

    /** Every second, whatever it does. */
    void show() { if (c.has(Upgrade.TOOLBOX)) WEARERS.add(c); else WEARERS.remove(c); }

    // ------------------------------------------------------------------------------------------------ its mates

    /** The box of a mate nearby that has this in it. */
    @Nullable
    private static Toolbox near(Cogling to, Predicate<ItemStack> what) {
        for (Toolbox t : all(to)) for (Place x : t.places) if (x.n > 0 && what.test(x.kind) && to.hasLineOfSight(t.c)) return t;
        return null;
    }

    private static List<Toolbox> all(Cogling to) {
        if (WEARERS.isEmpty()) return List.of();
        List<Toolbox> l = new ArrayList<>();
        double r = CoglingsConfig.TOOLBOX_RANGE.get();
        for (Cogling o : WEARERS) if (o != to && o.isAlive() && !o.isRemoved() && o.level() == to.level() && o.distanceToSqr(to) <= r * r && o.has(Upgrade.TOOLBOX) && Objects.equals(o.getOwnerUUID(), to.getOwnerUUID())) l.add(o.toolbox());
        return l;
    }

    /** One of the first kind nearby that there are at least so many of, or nothing. */
    public static ItemStack find(Cogling to, Predicate<ItemStack> what, int least) {
        for (Toolbox t : all(to)) for (Place x : t.places) if (x.n >= least && what.test(x.kind) && to.hasLineOfSight(t.c)) return x.kind.copy();
        return Stash.find(to, what, least);
    }

    public static void count(Cogling to, it.unimi.dsi.fastutil.objects.Object2IntMap<Item> into) {
        for (Toolbox t : all(to)) if (to.hasLineOfSight(t.c)) for (Place x : t.places) if (x.n > 0) into.mergeInt(x.kind.getItem(), x.n, Integer::sum);
        Stash.count(to, into);
    }

    /** Whether a mate nearby has it, or it lies within reach of its own pouch. */
    public static boolean has(Cogling to, Predicate<ItemStack> what) { return near(to, what) != null || !Stash.find(to, what, 1).isEmpty(); }

    /** Up to so many of this kind, straight to where they belong. Returns how many. */
    static int pass(Cogling to, ItemStack kind, int most) {
        for (Toolbox t : all(to)) for (Place x : t.places) if (x.n > 0 && x.is(kind)) {
            int n = Math.min(x.n, most);
            x.n -= n;
            to.toss(t.c.blockPosition(), kind, true);
            return n;
        }
        return Stash.take(to, s -> ItemStack.isSameItemSameComponents(s, kind), most).stream().mapToInt(ItemStack::getCount).sum();
    }

    /** Up to so many into the arms of this one. Returns how many. */
    public static int give(Cogling to, Predicate<ItemStack> what, int most) {
        int all = 0;
        for (Toolbox t; most > all && (t = near(to, what)) != null; ) {
            int before = all;
            for (Place x : t.places) {
                if (x.n <= 0 || !what.test(x.kind)) continue;
                int n = Math.min(Math.min(most - all, x.n), to.roomFor(x.kind));
                if (n <= 0) continue;
                x.n -= n;
                all += n;
                for (int left = n; left > 0; ) {
                    ItemStack s = x.kind.copyWithCount(Math.min(left, x.kind.getMaxStackSize()));
                    left -= s.getCount();
                    ItemStack over = to.pickUp(s);
                    if (!over.isEmpty()) to.spawnAtLocation(over);
                }
                to.toss(t.c.blockPosition(), x.kind, true);
            }
            if (all == before) break;
            t.c.award("step/toolbox");
        }
        if (all < most) for (ItemStack s : Stash.take(to, s -> what.test(s) && to.roomFor(s) > 0, most - all)) {
            all += s.getCount();
            ItemStack over = to.pickUp(s);
            if (!over.isEmpty()) to.spawnAtLocation(over);
        }
        return all;
    }

    // ------------------------------------------------------------------------------------------------ saved

    void save(CompoundTag to) {
        if (places.isEmpty()) return;
        ListTag l = new ListTag();
        for (Place x : places) {
            CompoundTag t = new CompoundTag();
            t.put("Kind", x.kind.save(c.registryAccess()));
            t.putInt("Count", x.n);
            l.add(t);
        }
        to.put("Toolbox", l);
    }

    void load(CompoundTag from) {
        places.clear();
        for (Tag t : from.getList("Toolbox", Tag.TAG_COMPOUND)) {
            ItemStack kind = ItemStack.parseOptional(c.registryAccess(), ((CompoundTag) t).getCompound("Kind"));
            if (!kind.isEmpty() && places.size() < PLACES) places.add(new Place(kind.copyWithCount(1), Math.clamp(((CompoundTag) t).getInt("Count"), 0, most(kind))));
        }
    }
}
