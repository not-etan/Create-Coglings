package net.coglings.entity;

import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Training;
import net.coglings.card.Job;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** The talents for its crew that any trade can have. Looked at once a second, and only for specialists that have one. */
final class CrewTalents {
    private final Cogling c;

    CrewTalents(Cogling c) { this.c = c; }

    /** Once a second, on the server. */
    void look() {
        Specialty s = c.specialist();
        Training t = c.training();
        if (s == null) return;
        if (c.knows(Talent.TINKERER) && c.workCard().job() != Job.GUARD && c.getHealth() < c.getMaxHealth() && c.tickCount - c.getLastHurtByMobTimestamp() > 100) c.heal(0.25F); // fighters see to that in their own time
        if (t.pick(4) == 0) return;
        switch (s.talent(4, t.pick(4))) {
            case HELPING_HAND -> helpingHand();
            case TIDY -> tidy();
            case ALARM -> alarm();
            case SPEAKS_UP -> speaksUp();
            default -> {} // those of fighters are looked at in job/Moves, a teacher's by whoever learns
        }
    }

    /** A little of its own winding for a run-down mate nearby, enough for the way to a dock. */
    private void helpingHand() {}

    /** It takes along what lies around, if its card has a place for that. */
    private void tidy() {}

    /** It calls its owner's guards when a monster comes near. */
    private void alarm() {}

    /** It tells its owner when something has kept it from working for a while. */
    private void speaksUp() {
        boolean stands = switch (c.status()) { case BLOCKED, UNREACHABLE, STUCK, GONE, UNFIT, DRY, NO_ROD, WAITING, FORBIDDEN -> true; case NOTHING -> !c.at().getString().isEmpty(); default -> false; }; // nothing to do, and for a reason: the chest it fills is full, say
        idle = stands ? idle + 1 : 0;
        long now = c.level().getGameTime();
        if (idle < PATIENCE || now < quiet || c.getOwnerUUID() == null || c.level().getServer() == null || !(c.level().getServer().getPlayerList().getPlayer(c.getOwnerUUID()) instanceof ServerPlayer p)) return;
        quiet = now + SILENCE;
        MutableComponent why = c.status().text();
        if (!c.at().getString().isEmpty()) why = Component.translatable("create_coglings.speaks_up.about", why, c.at());
        p.sendSystemMessage(Component.translatable("create_coglings.speaks_up", c.getDisplayName(), c.calling(), why, c.blockPosition().getX(), c.blockPosition().getY(), c.blockPosition().getZ()));
        c.say(Noise.WORK);
    }

    private static final int PATIENCE = 60, SILENCE = 20 * 600;
    private int idle;
    private long quiet;
}
