package net.coglings.route;

import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/**
 * A boat, rowed by whoever sits in front. The game moves a boat with a mob at the oars on the server and asks nobody where to,
 * so the oars are pulled here: a little push along the bow every tick, as a player's keys would give it.
 */
final class BoatCars implements Cars.Bridge {
    /** A player turns faster and pushes harder. Nobody has to be afraid of a ferry. */
    private static final float TURN = 4F, PULL = 0.034F, BACK = 0.014F;

    private static Vec3 bow(Entity boat) { return Vec3.directionFromRotation(0, boat.getYRot()); }

    @Override
    public double speed(Entity boat) {
        Vec3 v = boat.getDeltaMovement(), bow = bow(boat);
        return v.x * bow.x + v.z * bow.z;
    }

    @Override
    public void steer(Entity car, boolean go, boolean brake, float steering, boolean horn) {
        Boat boat = (Boat) car;
        double h = speed(boat);
        float turn = Mth.clamp(steering, -1F, 1F) * TURN;
        if (turn != 0) boat.setYRot(boat.getYRot() + turn);
        float pull = go ? PULL : 0;
        Vec3 v = boat.getDeltaMovement();
        if (brake) {
            if (h > 0.03) v = new Vec3(v.x * 0.86, v.y, v.z * 0.86); // oars held into the water
            else pull -= BACK;
        }
        if (turn != 0 && !go && !brake) pull += 0.005F;
        Vec3 bow = bow(boat);
        boat.setDeltaMovement(v.add(bow.x * pull, 0, bow.z * pull));
        boolean right = steering > 0.1F, left = steering < -0.1F, rows = go || brake && h <= 0.03;
        boat.setPaddleState(right && !left || rows, left && !right || rows);
    }

    @Override
    @Nullable
    public IItemHandler hold(Entity boat) {
        return boat instanceof Container c && c.getContainerSize() > 0 ? new InvWrapper(c) : null;
    }
}
