package net.coglings.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkPoint;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.Vec3;

/** On the server: its first day, the pal it has found at work, and the little presents it has for its owner. None of it changes its work. */
public final class Friends {
    /** A day in the game. */
    private static final int DAY = 24000;
    /** Side by side is counted every ten seconds; after forty minutes of it two are pals. */
    private static final int COUNT = 200, PALS = 240, NEAR = 8, KNOWN = 12, LONG_GONE = 840;
    /** How long it is glad about a delivery, and how long until the next high five. */
    private static final int GLAD = 200, AGAIN = 1200;
    private static final String NEXT = "create_coglings_present";
    private static final Item[] FLOWERS = {Items.POPPY, Items.DANDELION, Items.CORNFLOWER, Items.OXEYE_DAISY, Items.AZURE_BLUET, Items.ALLIUM, Items.BLUE_ORCHID, Items.LILY_OF_THE_VALLEY, Items.PINK_TULIP, Items.ORANGE_TULIP};
    private static final int GREETINGS = 6;

    private final Cogling c;
    /** What is left of its first day, and whom it has saluted. */
    private int fresh, shy;
    private final Set<UUID> met = new HashSet<>();
    private final Map<UUID, Integer> together = new LinkedHashMap<>();
    /** Who it is to its pals. Unlike the number the game gives it, this stays when it is picked up and put down again. */
    private UUID me = UUID.randomUUID();
    @Nullable private UUID pal;
    /** How often its pal was not around when it looked. */
    private int missed;
    private int glad, fiveShy;

    Friends(Cogling c) { this.c = c; }

    public boolean isPal(Cogling o) { return pal != null && pal.equals(o.friends().me) && CoglingsConfig.WORK_PALS.get(); }

    /** Put down for the very first time. */
    void begin() {
        if (!CoglingsConfig.FIRST_DAY.get()) return;
        fresh = DAY;
        c.showFresh(true);
    }

    void tick() {
        if (fresh > 0) {
            if (--fresh == 0 || !CoglingsConfig.FIRST_DAY.get()) {
                fresh = 0;
                met.clear();
                c.showFresh(false);
            } else if (shy > 0) shy--;
            else if ((c.tickCount + c.getId()) % 10 == 0) hello();
        }
        if (glad > 0 && --glad > 0 && fiveShy <= c.tickCount && pal != null && CoglingsConfig.WORK_PALS.get()) five();
        if ((c.tickCount + c.getId()) % COUNT == 0) {
            if (CoglingsConfig.WORK_PALS.get()) count();
            if (CoglingsConfig.PRESENTS.get()) present();
        }
    }

    /** It salutes everybody it meets, once. */
    private void hello() {
        if (c.status() != CoglingStatus.WALKING && !c.isLoitering() || c.isPassenger() || c.isPaused()) return;
        for (Cogling o : c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(4, 1, 4), o -> o != c && o.tension() > 0 && !met.contains(o.getUUID()))) if (c.hasLineOfSight(o)) {
            met.add(o.getUUID());
            shy = 60;
            c.lookAt(o, 90, 30);
            c.saluteQuietly();
            return;
        }
        for (Player p : c.level().players()) if (!p.isSpectator() && p.distanceToSqr(c) < 25 && !met.contains(p.getUUID()) && c.hasLineOfSight(p)) {
            met.add(p.getUUID());
            shy = 60;
            c.lookAt(p, 90, 30);
            c.saluteQuietly();
            return;
        }
    }

    // ------------------------------------------------------------------------------------------------ pals

    void delivered(Job j) { if (j == Job.HAUL || j == Job.ROUTE) glad = GLAD; }

    @Nullable
    private Cogling find(double within) {
        for (Cogling o : c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(within), o -> o != c && isPal(o))) return o;
        return null;
    }

    /** Past its pal after a delivery. */
    private void five() {
        Cogling o = find(2);
        if (o == null || o.distanceToSqr(c) > 1.5 * 1.5 || Math.abs(o.getY() - c.getY()) > 0.6 || o.friends().fiveShy > o.tickCount || !mayStop(c) || !mayStop(o) || !c.hasLineOfSight(o)) return;
        clap(o);
    }

    private static boolean mayStop(Cogling c) { return c.onGround() && !c.isPassenger() && !c.isPaused() && (c.status() == CoglingStatus.WALKING || c.isLoitering()); }

    private void clap(Cogling o) {
        for (Cogling x : new Cogling[] {c, o}) {
            x.friends().fiveShy = x.tickCount + AGAIN;
            x.friends().glad = 0;
            x.holdStill(18);
            x.getMoveControl().setWantedPosition(x.getX(), x.getY(), x.getZ(), 0); // here and now, not at the next corner of its way
            x.setDeltaMovement(x.getDeltaMovement().multiply(0, 1, 0));
            x.faceMate(x == c ? o : c);
            x.highFive();
        }
    }

    private void count() {
        if (pal != null) {
            missed = find(64) == null ? missed + 1 : 0;
            if (missed < LONG_GONE) return;
            pal = null; // picked up for good, or moved away: there is room for somebody new
            missed = 0;
            c.showPal(Component.empty());
        }
        if (!c.isBusy() || c.getOwnerUUID() == null) return;
        List<Cogling> mates = new ArrayList<>(c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(NEAR, 3, NEAR), o -> o != c && o.isBusy() && Objects.equals(o.getOwnerUUID(), c.getOwnerUUID())));
        mates.sort(Comparator.comparingDouble(o -> o.distanceToSqr(c)));
        for (Cogling o : mates.subList(0, Math.min(3, mates.size()))) {
            if (together.merge(o.friends().me, 1, Integer::sum) < PALS || o.friends().pal != null) continue;
            befriend(o);
            o.friends().befriend(c);
            if (mayStop(c) && mayStop(o) && o.distanceToSqr(c) < 1.8 * 1.8) clap(o);
            if (c.level().getPlayerByUUID(c.getOwnerUUID()) instanceof Player p && p.distanceToSqr(c) < 32 * 32) p.displayClientMessage(Component.translatable("create_coglings.cogling.pals", c.getDisplayName(), o.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
            return;
        }
        while (together.size() > KNOWN) together.remove(together.entrySet().stream().min(Map.Entry.comparingByValue()).orElseThrow().getKey());
    }

    private void befriend(Cogling o) {
        pal = o.friends().me;
        missed = 0;
        together.clear();
        c.showPal(o.getName());
    }

    // ------------------------------------------------------------------------------------------------ presents

    /** Every few days for each player, whoever of theirs has time at that moment. */
    private void present() {
        if (c.getOwnerUUID() == null || fresh > 0 || !c.hasTimeToPlay() || !(c.level().getPlayerByUUID(c.getOwnerUUID()) instanceof Player p) || p.isSpectator() || p.distanceToSqr(c) > 25 || !c.hasLineOfSight(p)) return;
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        long now = c.level().getGameTime(), next = kept.getLong(NEXT);
        boolean due = kept.contains(NEXT) && now >= next;
        if (!due && kept.contains(NEXT) && next - now <= 4 * DAY) return;
        kept.putLong(NEXT, now + (due ? 2 * DAY : DAY) + c.getRandom().nextInt(2 * DAY));
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        if (!due) return; // not from a crew it has only just met
        ItemStack gift = c.firstCard().job() == Job.ROUTE ? postcard() : c.getRandom().nextInt(5) < 2 ? signed(ModRegistry.SHINY_PEBBLE.get().getDefaultInstance(), Component.translatable("create_coglings.present.found", c.getName())) : FLOWERS[c.getRandom().nextInt(FLOWERS.length)].getDefaultInstance();
        if (!c.isPassenger()) c.lookAt(p, 90, 30);
        Vec3 from = c.position().add(0, c.getBbHeight() * 0.7, 0), way = p.position().add(0, 0.6, 0).subtract(from);
        ItemEntity thing = new ItemEntity(c.level(), from.x, from.y, from.z, gift.copy(), way.x * 0.1, 0.18, way.z * 0.1);
        thing.setTarget(p.getUUID()); // for its owner, not for a hopper or whoever runs by
        thing.setPickUpDelay(10);
        c.level().addFreshEntity(thing);
        c.wave();
        p.displayClientMessage(Component.translatable("create_coglings.cogling.present", c.getDisplayName(), gift.getHoverName()).withStyle(ChatFormatting.GREEN), true);
        c.award("present");
    }

    private static ItemStack signed(ItemStack s, Component... lines) {
        List<Component> all = new ArrayList<>();
        for (Component l : lines) all.add(((MutableComponent) l).withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY)));
        s.set(DataComponents.LORE, new ItemLore(all));
        return s;
    }

    /** From the stop that is furthest away. */
    private ItemStack postcard() {
        BlockPos far = c.blockPosition();
        for (WorkPoint w : c.firstCard().points()) if (w.mode() != PointMode.WATCH && w.pos().distSqr(c.blockPosition()) > far.distSqr(c.blockPosition())) far = w.pos();
        ResourceLocation biome = c.level().getBiome(far).unwrapKey().map(k -> k.location()).orElse(null);
        Component place = biome == null ? Component.translatable("create_coglings.present.far") : Component.translatable(biome.toLanguageKey("biome"));
        return signed(ModRegistry.POSTCARD.get().getDefaultInstance(), Component.translatable("create_coglings.present.greetings", place), Component.translatable("create_coglings.present.card." + (1 + c.getRandom().nextInt(GREETINGS))), Component.translatable("create_coglings.present.yours", c.getName()));
    }

    void save(CompoundTag t) {
        if (fresh > 0) t.putInt("FirstDay", fresh);
        t.putUUID("Self", me);
        if (missed > 0) t.putInt("PalMissed", missed);
        if (pal != null) {
            t.putUUID("Pal", pal);
            t.putString("PalName", c.palName().getString());
        }
        ListTag l = new ListTag();
        together.forEach((id, n) -> {
            CompoundTag one = new CompoundTag();
            one.putUUID("Id", id);
            one.putInt("Times", n);
            l.add(one);
        });
        if (!l.isEmpty()) t.put("Together", l);
    }

    void load(CompoundTag t) {
        fresh = Math.clamp(t.getInt("FirstDay"), 0, DAY);
        c.showFresh(fresh > 0);
        if (t.hasUUID("Self")) me = t.getUUID("Self");
        missed = t.getInt("PalMissed");
        pal = t.hasUUID("Pal") ? t.getUUID("Pal") : null;
        c.showPal(pal == null ? Component.empty() : Component.literal(t.getString("PalName")));
        together.clear();
        ListTag l = t.getList("Together", 10);
        for (int i = 0; i < l.size(); i++) if (l.getCompound(i).hasUUID("Id")) together.put(l.getCompound(i).getUUID("Id"), l.getCompound(i).getInt("Times"));
    }
}
