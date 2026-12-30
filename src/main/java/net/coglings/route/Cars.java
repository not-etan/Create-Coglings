package net.coglings.route;

import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;

/** The cars of the mod Automobility, as far as a driver needs to know them. Without the mod, or with an unknown version of it, there simply are none. */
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

    public static boolean isCar(@Nullable Entity e) { return e != null && !broken && e.isAlive() && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("automobility:automobile"); }
    public static boolean exist() { return !broken && ModList.get().isLoaded("automobility"); }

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

    public static double speed(Entity car) { return ask(b -> b.speed(car), () -> 0.0); }
    public static void steer(Entity car, boolean go, boolean brake, float steering, boolean horn) { ask(b -> { b.steer(car, go, brake, steering, horn); return true; }, () -> false); }
    @Nullable public static IItemHandler hold(Entity car) { return ask(b -> b.hold(car), () -> null); }
}
