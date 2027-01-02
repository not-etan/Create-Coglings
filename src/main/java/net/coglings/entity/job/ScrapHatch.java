package net.coglings.entity.job;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.coglings.Upgrade;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.ItemPort;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/** A Scrap Hatch: what is on its list goes up in smoke when no chest has room for it. Everything else waits as always. */
final class ScrapHatch {
    private ScrapHatch() {}

    static boolean takes(WorkJob job, ItemStack s) {
        Cogling c = job.c;
        if (s.isEmpty() || !c.has(Upgrade.SCRAP) || c.scrapList().isEmpty() || !job.onlyGathers()) return false;
        if (c.scrapTest == null || !ItemStack.matches(c.scrapTest.item(), c.scrapList())) c.scrapTest = FilterItemStack.of(c.scrapList());
        return c.scrapTest.test(c.level(), s) && isFull(job, s);
    }

    /** Every chest has been looked into, and none has room. One that is gone, out of reach or not loaded may have some: then it waits. */
    private static boolean isFull(WorkJob job, ItemStack s) {
        for (WorkPoint p : job.deposits) if (!job.usable(p.pos()) || !(job.c.port(p) instanceof ItemPort port) || port.slots() == 0 || WorkJob.accepts(port, s)) return false;
        return !job.deposits.isEmpty();
    }

    /** Whether any of what it carries is gone now. */
    static boolean burns(WorkJob job) {
        Cogling c = job.c;
        int n = 0;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (job.holdBack.test(s) || !takes(job, s)) continue;
            n += s.getCount();
            c.load().setItem(i, ItemStack.EMPTY);
        }
        if (n == 0) return false;
        c.loadChanged();
        c.playSound(SoundEvents.LAVA_EXTINGUISH, 0.3F, 1.8F);
        if (c.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.POOF, c.getX(), c.getY(0.5), c.getZ(), 6, 0.2, 0.1, 0.2, 0.02);
        return true;
    }
}
