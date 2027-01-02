package net.coglings.entity;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Upgrade;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/**
 * A Precision Ender Pouch: what its wearer needs for its work and doesn't have, it takes out of its owner's Ender Chest, from wherever it stands.
 * It keeps its hands off everything precious: what is rare, enchanted, named, or a box with something in it. Only while its owner is there, as with the other way.
 */
final class Stash {
    private Stash() {}

    @Nullable
    private static Container of(Cogling c) {
        if (!c.has(Upgrade.PRECISION_POUCH) || c.getOwnerUUID() == null || !(c.level() instanceof ServerLevel l)) return null;
        return l.getServer().getPlayerList().getPlayer(c.getOwnerUUID()) instanceof ServerPlayer p && p.isAlive() ? p.getEnderChestInventory() : null;
    }

    private static boolean isPlain(ItemStack s) {
        return !s.isEmpty() && s.getRarity() == Rarity.COMMON && !s.isEnchanted() && !s.has(DataComponents.CUSTOM_NAME) && !s.has(DataComponents.CONTAINER) && !s.has(DataComponents.BUNDLE_CONTENTS);
    }

    /** One of the first kind that there are at least so many of in one place, or nothing. */
    static ItemStack find(Cogling c, Predicate<ItemStack> what, int least) {
        Container all = of(c);
        if (all != null) for (int i = 0; i < all.getContainerSize(); i++) {
            ItemStack s = all.getItem(i);
            if (isPlain(s) && s.getCount() >= least && what.test(s)) return s.copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }

    static void count(Cogling c, Object2IntMap<Item> into) {
        Container all = of(c);
        if (all != null) for (int i = 0; i < all.getContainerSize(); i++) if (isPlain(all.getItem(i))) into.mergeInt(all.getItem(i).getItem(), all.getItem(i).getCount(), Integer::sum);
    }

    /** Up to so many of one kind, out of the chest. */
    static List<ItemStack> take(Cogling c, Predicate<ItemStack> what, int most) {
        List<ItemStack> got = new ArrayList<>();
        Container all = of(c);
        if (all == null) return got;
        for (int i = 0; i < all.getContainerSize() && most > 0; i++) {
            ItemStack s = all.getItem(i);
            if (!isPlain(s) || !what.test(s) || !got.isEmpty() && !ItemStack.isSameItemSameComponents(s, got.get(0))) continue;
            int room = got.isEmpty() ? Math.min(most, Math.max(1, c.roomFor(s))) : most;
            most = Math.min(most, got.isEmpty() ? room : most);
            ItemStack out = all.removeItem(i, most);
            most -= out.getCount();
            got.add(out);
        }
        if (got.isEmpty()) return got;
        all.setChanged();
        if (c.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.getX(), c.getY(0.5), c.getZ(), 8, 0.25, 0.15, 0.25, 0.04);
        c.playSound(SoundEvents.ENDER_EYE_DEATH, 0.25F, 1.7F);
        c.award("step/stash");
        return got;
    }
}
