package net.coglings.entity.job;

import com.simibubi.create.content.logistics.box.PackageItem;
import javax.annotation.Nullable;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.coglings.card.Trade;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** An Ender Pouch: what it would carry to its chest goes into its owner's Ender Chest instead, from wherever it stands. That chest is only there while its owner is; otherwise, and when it is full, it walks as always. */
final class Pouch {
    private Pouch() {}

    /** Those who gather something, and haulers who take whatever there is. Not whoever keeps something stocked, and no mail. */
    @Nullable
    private static ServerPlayer owner(WorkJob job) {
        Cogling c = job.c;
        if (!c.has(Upgrade.POUCH) || c.getOwnerUUID() == null || !(c.level() instanceof ServerLevel l) || job.card.job() == Job.HAUL && c.trade() != Trade.HAULER) return null;
        for (WorkPoint p : job.deposits) if (p.amount() > 0) return null;
        return l.getServer().getPlayerList().getPlayer(c.getOwnerUUID()) instanceof ServerPlayer p && p.isAlive() ? p : null;
    }

    private static boolean fits(ItemStack s) { return !PackageItem.isPackage(s); }

    static boolean takes(WorkJob job, ItemStack s) { return fits(s) && owner(job) instanceof ServerPlayer p && p.getEnderChestInventory().canAddItem(s); }

    /** Whether any of what it carries is over there now. */
    static boolean sends(WorkJob job) {
        ServerPlayer p = owner(job);
        if (p == null) return false;
        Cogling c = job.c;
        int before = c.carried();
        boolean any = false;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty() || job.holdBack.test(s) || !fits(s)) continue;
            ItemStack rest = p.getEnderChestInventory().addItem(s.copy());
            any |= rest.getCount() < s.getCount();
            c.load().setItem(i, rest);
        }
        if (!any) return false;
        c.loadChanged();
        c.pocket();
        if (job.card.job() == Job.HAUL) c.service().add(Job.HAUL, before - c.carried());
        return true;
    }
}
