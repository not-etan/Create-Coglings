package net.coglings.route;

import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What a Cogling can drive along a route: the cars of the mod Automobility, and boats.
 * Without that mod, or with an unknown version of it, there are only the boats.
 */
public final class Cars {
    /** Everything that names the mod's classes is behind this. */
    interface Bridge {
        /** In blocks per tick, negative backwards. */
        double speed(Entity car);
        /** Steering is from -1 (left) to 1 (right). */
        void steer(Entity car, boolean go, boolean brake, float steering, boolean horn);
        /** The chest at its back, if it has one. */
        @Nullable IItemHandler hold(Entity car);
    }

    private static boolean broken;
    @Nullable private static Bridge bridge;
    private static final Bridge BOATS = new BoatCars();

    private Cars() {}

    private static <T> T ask(java.util.function.Function<Bridge, T> what, Supplier<T> otherwise) {
        if (!broken) try {
            if (bridge == null) bridge = new AutomobilityCars();
            return what.apply(bridge);
        } catch (LinkageError e) {
            broken = true;
            Coglings.LOG.warn("This version of Automobility is not known, Coglings can't drive its cars along routes", e);
        }
        return otherwise.get();
    }

    private static boolean isAutomobile(Entity e) { return !broken && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("automobility:automobile"); }
    /** Rafts and the boats of other mods are boats, too, as long as they are built on the game's own. */
    public static boolean isBoat(@Nullable Entity e) { return e instanceof net.minecraft.world.entity.vehicle.Boat && e.isAlive() && net.coglings.CoglingsConfig.get(net.coglings.CoglingsConfig.FERRY); }
    public static boolean isCar(@Nullable Entity e) { return e != null && e.isAlive() && (isBoat(e) || isAutomobile(e)); }
    public static boolean exist() { return net.coglings.CoglingsConfig.get(net.coglings.CoglingsConfig.FERRY) || areThere(); }
    /** Real cars, not boats. */
    public static boolean areThere() { return !broken && ModList.get() != null && ModList.get().isLoaded("automobility"); }

    /** On the car itself: whose Cogling drives it. */
    public static final String DRIVER = "create_coglings:driver";

    /** Comes to rest and stays there. Has to be asked every tick, because the brake is the reverse gear, too. */
    public static void park(Entity car) { steer(car, false, speed(car) > 0.03, 0, false); }

    /** For someone at the wheel who gets off or is gone: nobody presses anything any more. */
    public static void letGo(Entity who) {
        if (isCar(who.getVehicle()) && who.getVehicle().getFirstPassenger() == who) steer(who.getVehicle(), false, false, 0, false);
    }

    /** A player who takes the wheel may give the car to whomever they like. */
    public static void mounts(net.neoforged.neoforge.event.entity.EntityMountEvent e) {
        if (e.isMounting() && !e.getLevel().isClientSide && e.getEntityMounting() instanceof net.minecraft.world.entity.player.Player && isCar(e.getEntityBeingMounted())) e.getEntityBeingMounted().getPersistentData().remove(DRIVER);
    }

    public static double speed(Entity car) { return car instanceof net.minecraft.world.entity.vehicle.Boat ? BOATS.speed(car) : ask(b -> b.speed(car), () -> 0.0); }

    public static void steer(Entity car, boolean go, boolean brake, float steering, boolean horn) {
        if (car instanceof net.minecraft.world.entity.vehicle.Boat) BOATS.steer(car, go, brake, steering, horn);
        else ask(b -> { b.steer(car, go, brake, steering, horn); return true; }, () -> false);
    }

    @Nullable public static IItemHandler hold(Entity car) { return car instanceof net.minecraft.world.entity.vehicle.Boat ? BOATS.hold(car) : ask(b -> b.hold(car), () -> null); }
}
