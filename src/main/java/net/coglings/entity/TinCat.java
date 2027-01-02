package net.coglings.entity;

import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Phantom;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** A Tin Cat on its back: creepers and phantoms take it for a real one. */
public final class TinCat {
    private static final int EACH = 20, PHANTOMS = 16;
    private final Cogling c;
    private int quiet;

    TinCat(Cogling c) { this.c = c; }

    /** Every tick, on the server. A phantom that sees a cat breaks off and goes back to its circles, and so it does here. */
    void tick() {
        if (quiet > 0) quiet--;
        if ((c.tickCount + c.getId()) % EACH != 0 || !c.has(Upgrade.CAT) || !(c.level() instanceof ServerLevel l)) return;
        for (Phantom p : l.getEntitiesOfClass(Phantom.class, c.getBoundingBox().inflate(PHANTOMS), p -> p.isAlive() && p.getTarget() != null)) {
            p.setTarget(null);
            if (quiet > 0) continue;
            quiet = 100;
            l.playSound(null, c.blockPosition(), SoundEvents.CAT_HISS, SoundSource.NEUTRAL, 0.5F, 1.7F);
        }
    }

    /** Creepers keep as far from it as from a cat. They look for one as rarely as for the other. */
    public static void joins(EntityJoinLevelEvent e) {
        if (!(e.getEntity() instanceof Creeper m) || e.getLevel().isClientSide) return;
        float far = CoglingsConfig.CAT_RANGE.get();
        if (far > 0) m.goalSelector.addGoal(3, new AvoidEntityGoal<>(m, Cogling.class, far, 1, 1.2, o -> o instanceof Cogling c && c.has(Upgrade.CAT)));
    }
}
