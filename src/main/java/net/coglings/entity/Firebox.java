package net.coglings.entity;

import java.util.Optional;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.job.WorkJob;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;

/** The fire in a Cogling: a Little Boiler winds it with it, and a Belly Furnace smelts what it carries. Both burn the same coal, which is in a box of its own and not in its arms. Server side. */
public final class Firebox {
    public static final int ROOM = 64;
    /** So many from a chest or its own load at once, and when it has as few as this. */
    private static final int FILL = 32, FEW = 8, HANDFUL = 8, LOOK = 20;
    /** As long as a piece of coal burns in a furnace, and how many things that smelts there. */
    private static final int BURNS = 1600, SMELTS = 8;
    private static final int ENOUGH = 1200;
    private static final float COLD = 0.4F;
    private static final TagKey<Item> FUEL = TagKey.create(Registries.ITEM, Coglings.id("firebox_fuel")), LEFT = TagKey.create(Registries.ITEM, Coglings.id("belly_furnace_leaves"));
    private static final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> CHECK = RecipeManager.createCheck(RecipeType.SMELTING);
    private final Cogling c;
    private ItemStack coal = ItemStack.EMPTY;
    /** How long the boiler is hot, how many more things the fire in its belly will do, and how far it is with the next. */
    private int steam, heat, done, kept;
    /** What is in its arms can be smelted, and is going to be. */
    private boolean busy, told, changed;

    Firebox(Cogling c) { this.c = c; }

    public static boolean isFuel(ItemStack s) { return s.is(FUEL); }
    /** Whether it has any use for coal. Available on both sides. */
    public static boolean burns(Cogling c) { return c.has(Upgrade.BOILER) || c.has(Upgrade.FURNACE) && !c.has(Upgrade.PRECISION_FURNACE); }

    private boolean takes(ItemStack s) { return isFuel(s) && (coal.isEmpty() || ItemStack.isSameItemSameComponents(coal, s)) && coal.getCount() < ROOM; }

    private int add(ItemStack from, int most) {
        int n = Math.min(Math.min(most, from.getCount()), ROOM - coal.getCount());
        coal = from.copyWithCount(coal.getCount() + n);
        from.shrink(n);
        show();
        return n;
    }

    /** From a player's hand. Another kind takes the place of the one before. False when it has enough. */
    boolean put(Player p, ItemStack held) {
        if (!coal.isEmpty() && !ItemStack.isSameItemSameComponents(coal, held)) take(p);
        if (!takes(held)) return false;
        add(p.hasInfiniteMaterials() ? held.copy() : held, ROOM);
        c.playSound(SoundEvents.GRAVEL_PLACE, 0.5F, 1.4F);
        p.displayClientMessage(Component.translatable("create_coglings.firebox.filled", c.getDisplayName(), coal.getCount(), ROOM).withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    /** All of it back to the player. */
    void take(Player p) {
        if (!coal.isEmpty()) p.getInventory().placeItemBackInInventory(coal);
        coal = ItemStack.EMPTY;
        show();
    }

    private void show() { c.showFire(coal.getCount(), steam > 0, busy); }

    private boolean light() {
        WorkJob job = c.workJob();
        if (coal.isEmpty() && job != null && job.onlyGathers()) for (ItemStack s : c.load().getItems()) if (takes(s)) { // nothing that somebody has ordered or counts on
            add(s, HANDFUL);
            c.loadChanged();
            break;
        }
        if (coal.isEmpty()) return false;
        coal.shrink(1);
        show();
        c.playSound(SoundEvents.FIRECHARGE_USE, 0.25F, 1.6F);
        return true;
    }

    // ------------------------------------------------------------------------------------------------ winding

    /** Every tick on the server, also for one that has run down: with coal left it gets up again. */
    void tick() {
        if ((c.tickCount + c.getId()) % LOOK != 0) return;
        if (!c.has(Upgrade.BOILER) && steam == 0) return;
        if (steam <= 0 && c.tension() < COLD * c.maxTension() && !c.isPaused() && light()) steam = BURNS;
        if (steam <= 0) return;
        steam -= LOOK;
        int got = LOOK * CoglingsConfig.BOILER_WINDING.get();
        if (c.tension() > 0) c.rewind(got + kept);
        else if (kept + got >= ENOUGH) {
            c.rewind(kept + got);
            c.say(Noise.WOUND);
        } else {
            kept += got;
            got = 0;
        }
        if (c.tension() > 0) kept = 0;
        if (c.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.CLOUD, c.getX(), c.getY() + c.getBbHeight() + 0.15, c.getZ(), 2, 0.05, 0.05, 0.05, 0.01);
        if (steam <= 0) show();
    }

    // ------------------------------------------------------------------------------------------------ smelting

    /** Every tick in which it works. */
    void work(WorkJob job, WorkCard card) {
        if ((c.tickCount + c.getId()) % LOOK != 0) return;
        if (burns(c) && coal.getCount() <= FEW) refill(card);
        boolean was = busy;
        changed = false;
        busy = c.has(Upgrade.FURNACE) && smelt(job);
        if (was != busy) show();
        if (!busy) done = 0;
        if (told && !job.waitsForFire()) {
            told = false;
            c.setAt(Component.empty());
        }
    }

    /** Whether there is something in its arms that it should wait for. */
    public boolean isBusy(WorkJob job) {
        if (!changed) return busy;
        changed = false; // it has just picked something up, and may be about to send it away
        boolean was = busy;
        busy = c.has(Upgrade.FURNACE) && next(job) >= 0 && hot();
        if (was != busy) show();
        return busy;
    }

    void loadChanged() { changed = true; }

    /** Where the next thing for the fire is in its arms, or -1. */
    private int next(WorkJob job) {
        if (c.isCarrying() && job.onlyGathers()) for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack made = result(c.load().getItem(i));
            if (!made.isEmpty() && job.hasPlaceFor(made)) return i;
        }
        return -1;
    }

    /** It stands at the chest and waits for the rest. */
    public void waits() {
        if (c.tickCount % 10 != 0) return;
        int n = 0;
        for (ItemStack s : c.load().getItems()) if (!result(s).isEmpty()) n += s.getCount();
        c.setAt(Component.translatable("create_coglings.goggles.smelting", n));
        told = true;
    }

    /** What a furnace would make of one of these, or nothing. */
    private ItemStack result(ItemStack s) {
        if (s.isEmpty() || s.is(LEFT) || s.isDamageableItem()) return ItemStack.EMPTY;
        SingleRecipeInput in = new SingleRecipeInput(s.copyWithCount(1));
        Optional<ItemStack> made = CHECK.getRecipeFor(in, c.level()).map(r -> r.value().assemble(in, c.level().registryAccess()));
        return made.orElse(ItemStack.EMPTY);
    }

    private boolean smelt(WorkJob job) {
        int at = next(job);
        if (at < 0 || !hot()) return false;
        done += LOOK;
        if (done < CoglingsConfig.FURNACE_TIME.get()) return true;
        done = 0;
        if (c.has(Upgrade.PRECISION_FURNACE)) c.spend(CoglingsConfig.FURNACE_WINDING.get());
        else heat--;
        ItemStack s = c.load().getItem(at), made = result(s);
        s.shrink(1);
        ItemStack over = c.load().addItem(made);
        if (!over.isEmpty()) c.spawnAtLocation(over);
        c.loadChanged();
        if (c.level() instanceof ServerLevel l) {
            double a = Math.toRadians(c.yBodyRot);
            l.sendParticles(ParticleTypes.SMALL_FLAME, c.getX() - Math.sin(a) * 0.35, c.getY(0.4), c.getZ() + Math.cos(a) * 0.35, 2, 0.04, 0.04, 0.04, 0.005);
            l.sendParticles(ParticleTypes.SMOKE, c.getX(), c.getY() + c.getBbHeight(), c.getZ(), 1, 0.05, 0.05, 0.05, 0.005);
        }
        if (c.getRandom().nextInt(3) == 0) c.playSound(SoundEvents.FURNACE_FIRE_CRACKLE, 0.4F, 1.2F);
        c.award("step/belly_furnace");
        return true;
    }

    /** With a Precision Belly Furnace the spring does it, as long as there is enough for the way to a dock. */
    private boolean hot() {
        if (c.has(Upgrade.PRECISION_FURNACE)) return c.tension() > CoglingsConfig.LOW_TENSION.get() * c.maxTension();
        if (heat <= 0 && light()) heat = SMELTS;
        return heat > 0;
    }

    /** From a mate's toolbox, or a marked chest that it comes past. Not out of a machine, which has its coal for itself. */
    private void refill(WorkCard card) {
        ItemStack theirs = Toolbox.find(c, this::takes, 1);
        if (!theirs.isEmpty()) {
            int n = Toolbox.pass(c, theirs, FILL);
            coal = theirs.copyWithCount(coal.getCount() + n);
            show();
            return;
        }
        double r = CoglingsConfig.TOSS.get();
        for (WorkPoint p : card.points()) {
            if (p.amount() > 0 || !p.isHere(c.level()) || Ships.centre(c.level(), p.pos()).distanceToSqr(c.position()) > r * r || !(c.port(p) instanceof ItemPort.Storage port) || port.slots() < 5) continue;
            for (int i = 0; i < port.slots() && coal.getCount() < FILL; i++) {
                if (!takes(port.peek(i, 1))) continue;
                ItemStack got = port.take(i, FILL - coal.getCount());
                if (got.isEmpty()) continue;
                c.toss(p.pos(), got.copyWithCount(1), true);
                add(got, ROOM);
                if (!got.isEmpty()) c.spawnAtLocation(got);
            }
            if (coal.getCount() > FEW) return;
        }
    }

    // ------------------------------------------------------------------------------------------------ saved

    void save(CompoundTag to) {
        if (!coal.isEmpty()) to.put("Coal", coal.save(c.registryAccess()));
        if (steam > 0) to.putInt("Steam", steam);
        if (heat > 0) to.putInt("Heat", heat);
    }

    void load(CompoundTag from) {
        coal = ItemStack.parseOptional(c.registryAccess(), from.getCompound("Coal"));
        steam = Math.clamp(from.getInt("Steam"), 0, BURNS);
        heat = Math.clamp(from.getInt("Heat"), 0, SMELTS);
        show();
    }
}
