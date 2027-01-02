package net.coglings.entity;

import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerRecipeSearchEvent;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import java.util.Optional;
import javax.annotation.Nullable;
import net.coglings.Channel;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Specialty;
import net.coglings.Training;
import net.coglings.Upgrade;
import net.coglings.card.PunchCardItem;
import net.coglings.card.WorkCard;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Finished workers off the line: a Deployer builds upgrades into Coglings that come past on a belt or lie on a Depot, and one with a Punch Card gives them their job.
 * It only puts in what fits, and never takes anything out: what a player has built in stays.
 */
public final class Fitting {
    private Fitting() {}

    public static void onDeployer(DeployerRecipeSearchEvent e) {
        ItemStack one = e.getInventory().getItem(0), held = e.getInventory().getItem(1);
        if (!(one.getItem() instanceof CoglingItem) || held.isEmpty()) return;
        if (e.getBlockEntity().getLevel() == null) return;
        HolderLookup.Provider all = e.getBlockEntity().getLevel().registryAccess();
        boolean card = held.getItem() instanceof PunchCardItem;
        ItemStack done = card ? brief(one, held, all) : Upgrade.of(held) instanceof Upgrade u ? fit(one, held, u, all) : null;
        if (done == null) return;
        if (!card && e.getBlockEntity().getLevel() instanceof ServerLevel l && e.getBlockEntity() instanceof DeployerBlockEntity d && d.getPlayer() != null) Awards.give(l, d.getPlayer().getUUID(), "step/fitting"); // it goes to work at once
        var recipe = new ItemApplicationRecipe.Builder<>(DeployerApplicationRecipe::new, Coglings.id("fitting")).require(Ingredient.of(one)).require(Ingredient.of(held)).output(done);
        if (card) recipe.toolNotConsumed();
        e.addRecipe(() -> Optional.of(new RecipeHolder<>(Coglings.id("fitting"), recipe.build())), 200);
    }

    /** With this built in, or null if it doesn't fit beside the others. */
    @Nullable
    private static ItemStack fit(ItemStack one, ItemStack held, Upgrade u, HolderLookup.Provider all) {
        CompoundTag t = data(one);
        long now = Upgrade.load(t);
        Upgrade rival = u.rival();
        if (!u.isOfUse() || u.isIn(now) || !u.replaces(now).isEmpty() || rival != null && rival.isIn(now) || !u.fitsBeside(now, Upgrade.slots(now))) return null;
        Channel tuned = held.get(ModRegistry.CHANNEL.get());
        if (u.isTuned()) {
            if (tuned == null) return null; // it would be deaf for ever
            Channel.CODEC.encodeStart(all.createSerializationContext(NbtOps.INSTANCE), tuned).ifSuccess(x -> t.put(Cogling.channelOf(u), x));
        }
        t.put("Upgrades", Upgrade.save(u.addTo(now)));
        if (Specialty.of(u) != null) held.getOrDefault(ModRegistry.TRAINING.get(), Training.NONE).save(t);
        return with(one, t);
    }

    /** With this job, or null if it has one already, or the card is no good. */
    @Nullable
    private static ItemStack brief(ItemStack one, ItemStack held, HolderLookup.Provider all) {
        CompoundTag t = data(one);
        WorkCard w = PunchCardItem.read(held);
        if (t.contains("Card") || !w.hasWork() || w.isSpare() || w.isNight() || w.lacks() != null || !CoglingsConfig.allows(w.job())) return null;
        t.put("Card", held.copyWithCount(1).save(all));
        return with(one, t);
    }

    private static CompoundTag data(ItemStack one) { return one.getOrDefault(ModRegistry.COGLING_DATA.get(), CustomData.EMPTY).copyTag(); }

    private static ItemStack with(ItemStack one, CompoundTag t) {
        ItemStack done = one.copyWithCount(1);
        done.set(ModRegistry.COGLING_DATA.get(), CustomData.of(t));
        return done;
    }
}
