package net.coglings.compat;

import com.li64.tide.data.fishing.CatchResult;
import com.li64.tide.registries.TideEntityTypes;
import com.li64.tide.registries.entities.misc.fishing.TideFishingHook;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** With Tide there are far more fish, and which ones depends on the place, the depth, the time and the rod. Tide is asked for one, as for a player. */
public final class Tide {
    private static final boolean THERE = ModList.get() != null && ModList.get().isLoaded("tide");
    private static boolean failed;

    private Tide() {}

    /** Null when Tide isn't there or has no say in what this rod catches: then the usual loot table decides. */
    @Nullable
    public static List<ItemStack> fish(ServerLevel level, Player hands, ItemStack rod, Vec3 at, int luck) {
        if (!THERE || failed) return null;
        try {
            return Asker.fish(level, hands, rod, at, luck);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            Coglings.LOG.warn("Can't ask Tide for fish, Coglings catch the usual ones", e);
            return null;
        } finally {
            hands.fishing = null; // the hook has made itself known to whoever threw it
        }
    }

    private static final class Asker {
        @Nullable
        static List<ItemStack> fish(ServerLevel level, Player hands, ItemStack rod, Vec3 at, int luck) throws ReflectiveOperationException {
            if (rod.is(Items.FISHING_ROD) && !takesPlainRods()) return null;
            TideFishingHook hook = new TideFishingHook(TideEntityTypes.FISHING_BOBBER, hands, level, luck, 0, 0F, rod.copy());
            hook.setPos(at);
            CatchResult r = com.li64.tide.Tide.FISHING_MANAGER.selectCatch(hook.getContext());
            hook.discard();
            // a crate is a block that comes up out of the water at a player: here the usual table has something instead
            return r == null || r.isEmpty() || r.isCrate() ? null : r.items().stream().filter(s -> !s.isEmpty()).map(ItemStack::copy).toList();
        }

        /** Its config is made with a library that this mod is not built against. */
        private static boolean takesPlainRods() throws ReflectiveOperationException {
            Object config = Class.forName("com.li64.tide.Tide").getField("SERVER_CONFIG").get(null);
            if (config == null) return true;
            Object general = config.getClass().getField("general").get(config);
            return general.getClass().getField("overrideVanillaRod").getBoolean(general);
        }
    }
}
