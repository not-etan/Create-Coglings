package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
import net.coglings.ModRegistry;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Training;
import net.coglings.card.Job;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

/** A specialist gets better by doing its work. What counts is the time from one deed to the next, so nobody is quicker for doing many small things, and whoever stands around learns nothing. */
public final class Mastery {
    private static final int OFTEN = 100;
    private static final double CLASSROOM = 16;
    private final Cogling c;
    /** The game time of its last deed, or -1 before the first one since it was put down. */
    private long last = -1;

    Mastery(Cogling c) { this.c = c; }

    /** How many seconds without a deed still count as work: some jobs are mostly waiting. */
    private static int patience(Job j) {
        return switch (j) { case GUARD, ROUTE, OPERATE -> 300; case MAINTAIN, FISH, HERD -> 120; default -> 60; };
    }

    /** It has just done something for this job. */
    public void learn(Job j) {
        if (!(c.level() instanceof ServerLevel s)) return;
        Specialty what = c.specialist();
        if (what == null || c.trade().job != null && c.trade().job != j) return;
        long now = s.getGameTime(), since = last < 0 ? 0 : now - last;
        if (last >= 0 && since < OFTEN) return;
        last = now;
        if (since <= 0) return;
        Training before = c.training();
        if (before.rank() == Training.RANKS && before.worked() >= Training.until(Training.RANKS)) return;
        int seconds = (int) Math.min(since / 20, patience(j));
        boolean taught = !s.getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(CLASSROOM), o -> o != c && o.knows(Talent.TEACHER) && o.trade() == c.trade() && java.util.Objects.equals(o.getOwnerUUID(), c.getOwnerUUID())).isEmpty();
        Training after = before.plus(taught ? 2 * seconds : seconds);
        c.setTraining(after);
        if (after.rank() > before.rank()) rises(s, what, after);
    }

    /** A new rank: a salute for whoever is near, and a word to its owner. */
    private void rises(ServerLevel s, Specialty what, Training now) {
        c.cheer();
        AllSoundEvents.CONFIRM.playOnServer(s, c.blockPosition(), 0.6F, 1.2F);
        s.sendParticles(ParticleTypes.WAX_ON, c.getX(), c.getY() + 0.7, c.getZ(), 12, 0.3, 0.4, 0.3, 0.5);
        if (c.getOwnerUUID() != null && s.getServer().getPlayerList().getPlayer(c.getOwnerUUID()) instanceof Player p) {
            MutableComponent said = Component.translatable("create_coglings.rank.reached", c.getDisplayName(), Training.numeral(now.rank()), what.calling(c.trade()));
            p.sendSystemMessage(said.append(" ").append(now.rank() == Training.RANKS ? Component.translatable("create_coglings.rank.master", what.talent(Training.RANKS, 1).title()) : Component.translatable("create_coglings.rank.pick")));
        }
        c.award(now.rank() == Training.RANKS ? "master" : "step/rank");
    }

    /** What comes off goes back to the player with what is left of its training. */
    static net.minecraft.world.item.ItemStack asItem(net.coglings.Upgrade u, Training t) {
        net.minecraft.world.item.ItemStack s = new net.minecraft.world.item.ItemStack(u.item());
        if (Specialty.of(u) != null && !t.equals(Training.NONE)) s.set(ModRegistry.TRAINING.get(), t);
        return s;
    }
}
