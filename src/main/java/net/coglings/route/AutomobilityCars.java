package net.coglings.route;

import io.github.foundationgames.automobility.entity.AutomobileEntity;
import javax.annotation.Nullable;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** Only {@link Cars} may name this class. */
final class AutomobilityCars implements Cars.Bridge {
    @Override public double speed(Entity car) { return ((AutomobileEntity) car).getHSpeed(); }

    @Override
    public void steer(Entity car, boolean go, boolean brake, float steering, boolean horn) {
        AutomobileEntity a = (AutomobileEntity) car;
        if (a.input.setInputs(go, brake, steering, false, horn)) a.markDirty(); // only news is sent on
    }

    @Override
    @Nullable
    public IItemHandler hold(Entity car) {
        Container c = ((AutomobileEntity) car).underlyingContainer();
        return c == null || c.getContainerSize() == 0 ? null : new InvWrapper(c);
    }
}
