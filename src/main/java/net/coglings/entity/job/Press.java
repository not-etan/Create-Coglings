package net.coglings.entity.job;

import com.simibubi.create.AllSoundEvents;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.Firebox;
import net.coglings.entity.ItemPort;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** A Hand Press: nine of a kind become one block before they go into the chest, together with those that lie there already. Only what comes apart again. */
final class Press {
    private static final int NINE = 9;
    /** What nine of them make, or nothing. Reloaded data makes a new map. */
    private static final Map<RecipeManager, Map<Item, ItemStack>> MAKES = Collections.synchronizedMap(new WeakHashMap<>());

    private Press() {}

    private static ItemStack block(Level l, ItemStack s) {
        if (s.isEmpty() || !s.isComponentsPatchEmpty()) return ItemStack.EMPTY;
        return MAKES.computeIfAbsent(l.getRecipeManager(), x -> new HashMap<>()).computeIfAbsent(s.getItem(), i -> {
            ItemStack made = craft(l, 3, new ItemStack(i));
            if (made.getCount() != 1 || !made.isComponentsPatchEmpty()) return ItemStack.EMPTY;
            ItemStack apart = craft(l, 1, made);
            return apart.is(i) && apart.getCount() == NINE ? made : ItemStack.EMPTY;
        });
    }

    private static ItemStack craft(Level l, int size, ItemStack of) {
        CraftingInput in = CraftingInput.of(size, size, Collections.nCopies(size * size, of));
        return l.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, l).map(r -> r.value().assemble(in, l.registryAccess())).orElse(ItemStack.EMPTY);
    }

    /** Of exactly this kind: one with a name is something else. */
    private static int count(Cogling c, ItemStack kind) {
        int n = 0;
        for (ItemStack s : c.load().getItems()) if (ItemStack.isSameItemSameComponents(s, kind)) n += s.getCount();
        return n;
    }

    /** At the chest, before it puts anything in. Nuggets may go all the way to a block. */
    static void at(WorkJob job, WorkPoint p, ItemPort port) {
        Cogling c = job.c;
        if (!c.has(Upgrade.PRESS) || !(port instanceof ItemPort.Storage) || port.slots() < 5 || !job.onlyGathers()) return;
        ItemStack last = ItemStack.EMPTY;
        int all = 0;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i), made = block(c.level(), s);
            if (made.isEmpty() || job.holdBack.test(s) || Firebox.burns(c) && Firebox.isFuel(s) || !WorkJob.accepts(port, made)) continue;
            int have = count(c, s), short_ = (NINE - have % NINE) % NINE;
            if (short_ > 0 && WorkJob.count(port, s, short_) < short_) short_ = 0;
            int n = (have + short_) / NINE;
            if (n == 0) continue;
            ItemStack kind = s.copyWithCount(1);
            for (int k = 0; k < port.slots() && short_ > 0; k++) if (ItemStack.isSameItemSameComponents(port.peek(k, 1), kind)) {
                int got = port.take(k, short_).getCount();
                short_ -= got;
                have += got;
            }
            n = have / NINE;
            for (int k = 0; k < c.load().getContainerSize(); k++) if (ItemStack.isSameItemSameComponents(c.load().getItem(k), kind)) c.load().setItem(k, ItemStack.EMPTY);
            for (ItemStack back : new ItemStack[] {made.copyWithCount(n), kind.copyWithCount(have % NINE)}) {
                ItemStack over = back.isEmpty() ? back : c.load().addItem(back);
                if (!over.isEmpty()) c.spawnAtLocation(over);
            }
            last = made;
            all += n;
            i = -1; // from the top: ingots that it has just made from nuggets
        }
        if (all == 0) return;
        c.loadChanged();
        c.spend(all * CoglingsConfig.PRESS_COST.get());
        AllSoundEvents.MECHANICAL_PRESS_ACTIVATION.playOnServer(c.level(), c.blockPosition(), 0.5F, 1.4F);
        if (c.level() instanceof ServerLevel l) l.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, last), c.getX(), c.getY(0.7), c.getZ(), 8, 0.2, 0.1, 0.2, 0.05);
        c.award("step/hand_press");
    }
}
