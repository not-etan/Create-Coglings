package net.coglings.entity.job;

import com.simibubi.create.content.logistics.box.PackageEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.entity.Cogling;
import net.coglings.ships.Ships;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A Magnet Coil: what lies around a Cogling at work comes to it, if it is something for its card. Nothing is pushed through the world, it is in the Cogling's arms at once and only seen to fly. */
public final class Magnet {
    static final int EVERY = 8;
    private static final int MOST = 3, FRESH = 200;

    private Magnet() {}

    /** Every tick in which it works. */
    public static void tick(Cogling c, WorkJob job) {
        if ((c.tickCount + c.getId()) % EVERY != 0 || !c.has(Upgrade.MAGNET) || !job.allowed() || c.isFull() || job.deposits.isEmpty()) return;
        double r = range(c);
        List<Entity> near = c.level().getEntities(c, c.getBoundingBox().inflate(r), e -> (e instanceof ItemEntity || e instanceof PackageEntity) && e.distanceToSqr(c) <= r * r && job.draws(e) && c.hasLineOfSight(e) && !isFresh(c, e));
        Map<WorkJob.ItemKey, Boolean> storable = new HashMap<>();
        int n = 0;
        for (Entity e : near) {
            ItemStack all = GatherJob.stack(e);
            if (c.roomFor(all) == 0 || !storable.computeIfAbsent(new WorkJob.ItemKey(all.copy()), k -> job.findDeposit(k.stack(), null) != null)) continue;
            ItemStack left = c.pickUp(all.copy());
            int got = all.getCount() - left.getCount();
            if (got == 0) continue;
            c.toss(e.blockPosition(), all, true);
            if (left.isEmpty()) e.discard();
            else if (e instanceof ItemEntity i) i.setItem(left);
            job.drew(got);
            if (++n >= MOST) break;
        }
        if (n > 0) c.playSound(SoundEvents.ITEM_PICKUP, 0.2F, 0.9F);
    }

    public static int range(Cogling c) { return c.has(Upgrade.PRECISION_MAGNET) ? CoglingsConfig.PRECISION_MAGNET_RANGE.get() : CoglingsConfig.MAGNET_RANGE.get(); }

    /** A Precision Magnet Coil reaches far, so what somebody has only just thrown down stays where it is for a while, also for its hands. */
    static boolean isFresh(Cogling c, Entity e) { return e.tickCount < FRESH && isThrown(e) && c.has(Upgrade.PRECISION_MAGNET); }

    /** Whoever threw this away can have it back. */
    static boolean isThrown(Entity e) { return e instanceof ItemEntity i && i.getOwner() instanceof Player; }

    /** Inside what a card marks, and a little around it. */
    static boolean isAround(WorkJob job, Entity e, double more, double above) {
        for (var a : job.areas) if (a.box(2, above).inflate(more, 0, more).contains(Ships.toLocal(e.level(), a.at().pos(), e.position().add(0, 0.1, 0)))) return true;
        return false;
    }
}
