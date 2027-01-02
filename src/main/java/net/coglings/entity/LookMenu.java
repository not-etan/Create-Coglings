package net.coglings.entity;

import net.coglings.Build;
import net.coglings.Hat;
import net.coglings.Look;
import net.coglings.ModRegistry;
import net.coglings.card.PunchCardItem;
import net.coglings.card.Trade;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;

/**
 * Picks the look of a Cogling standing nearby, or of the one in the player's hand, and for one that stands nearby also its talents.
 * Holds no items; the button number is the look, from HATS on the hat, and so on.
 */
public class LookMenu extends AbstractContainerMenu {
    private static final double REACH = 32; // it may walk on while the player is choosing
    public static final int HATS = 50, BADGES = 100;
    /** Two for each rank from II to IV; pick them all again; then one to take off each upgrade. */
    public static final int TALENTS = 150, AGAIN = 160, TAKE_OFF = 200;
    private final Player player;
    @Nullable private final Cogling cogling;
    private final int slot;

    /** A target of 0 or more is an entity, a negative one is hotbar slot -1 - target. */
    private LookMenu(int id, Inventory inv, int target, @Nullable Cogling cogling) {
        super(ModRegistry.LOOK_MENU.get(), id);
        player = inv.player;
        this.cogling = cogling;
        slot = target < 0 ? -1 - target : -1;
    }

    public LookMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readVarInt());
    }

    private LookMenu(int id, Inventory inv, int target) {
        this(id, inv, target, target >= 0 && inv.player.level().getEntity(target) instanceof Cogling c ? c : null);
    }

    static void open(Player p, Cogling c) { open(p, c.getId(), c); }
    static void openHeld(Player p) { open(p, -1 - p.getInventory().selected, null); }

    private static void open(Player p, int target, @Nullable Cogling c) {
        if (p instanceof ServerPlayer sp && !(p instanceof FakePlayer))
            sp.openMenu(new SimpleMenuProvider((id, inv, q) -> new LookMenu(id, inv, target, c), Component.translatable("create_coglings.screen.looks")), b -> b.writeVarInt(target));
    }

    boolean isFor(Cogling c) { return cogling == c; }
    /** The one that stands nearby, or null for one in the hand. */
    @Nullable public Cogling cogling() { return cogling; }

    private ItemStack held() { return slot < 0 ? ItemStack.EMPTY : player.getInventory().getItem(slot); }

    public Look look() {
        return cogling != null ? cogling.look() : held().getOrDefault(ModRegistry.LOOK.get(), Look.ORIGINAL);
    }

    /** The parts it has, or had when it last was made of parts. */
    public Build build() {
        return cogling != null ? cogling.build() : held().getOrDefault(ModRegistry.BUILD.get(), Build.FIRST);
    }

    /** Puts it together from these parts. */
    public void build(Build b) {
        if (!stillValid(player) || look() == Look.MIXED && build().equals(b)) return;
        if (cogling != null) {
            cogling.setBuild(b);
            cogling.setLook(Look.MIXED);
        } else {
            Cogling.setLook(held(), Look.MIXED);
            held().set(ModRegistry.BUILD.get(), b.checked());
        }
        brush(player);
    }

    private static void brush(Player p) {
        if (!p.level().isClientSide) p.level().playSound(null, p.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** Makes a copy for the screen wear the same paint and parts. */
    public void dress(Cogling copy) {
        copy.setBadge(badge());
        if (cogling != null) {
            copy.setPaint(cogling.paint());
            copy.setUpgrades(cogling.upgrades());
            copy.showPacks(cogling.shownFluid(), cogling.tankShare(), cogling.batteryShare());
            copy.showLights(cogling.lights());
            copy.setTool(cogling.tool());
            copy.setHat(cogling.hat());
            copy.showTrade(cogling.trade());
            copy.showCraft(cogling.craft());
        } else {
            CustomData d = held().get(ModRegistry.COGLING_DATA.get());
            if (d == null) return;
            var t = d.copyTag();
            copy.setPaint(t.contains("Paint") ? t.getInt("Paint") : Cogling.COPPER);
            copy.setUpgrades(net.coglings.Upgrade.load(t));
            Packs.show(copy, t);
            copy.setTool(ItemStack.parseOptional(player.registryAccess(), t.getCompound("Tool")));
            ItemStack card = ItemStack.parseOptional(player.registryAccess(), t.getCompound("Card"));
            copy.setHat(hat());
            copy.showTrade(card.isEmpty() ? null : Trade.of(PunchCardItem.read(card), copy.tool(), false));
        }
    }

    public Hat hat() {
        if (cogling != null) return cogling.hat();
        CustomData d = held().get(ModRegistry.COGLING_DATA.get());
        return d == null ? Hat.USUAL : Hat.byName(d.copyTag().getString("Hat"));
    }

    /** The name it has, not that of its kind. */
    public String name() {
        Component n = cogling != null ? cogling.getCustomName() : held().get(DataComponents.CUSTOM_NAME);
        return n == null ? "" : n.getString();
    }

    public void rename(String typed) {
        if (!stillValid(player)) return;
        String n = NamePacket.clean(typed);
        if (n.equals(name())) return;
        if (cogling != null) cogling.setCustomName(n.isEmpty() ? null : Component.literal(n));
        else if (n.isEmpty()) held().remove(DataComponents.CUSTOM_NAME);
        else held().set(DataComponents.CUSTOM_NAME, Component.literal(n));
    }

    /** The number plate on its chest, 0 for none. */
    public int badge() {
        if (cogling != null) return cogling.badge();
        CustomData d = held().get(ModRegistry.COGLING_DATA.get());
        return d == null ? 0 : Math.clamp(d.copyTag().getInt("Badge"), 0, Cogling.BADGES);
    }

    private void mark(int n) {
        if (cogling != null) {
            cogling.setBadge(n);
            return;
        }
        ItemStack s = held();
        var t = s.getOrDefault(ModRegistry.COGLING_DATA.get(), CustomData.EMPTY).copyTag();
        if (n == 0) t.remove("Badge");
        else t.putInt("Badge", n);
        if (t.isEmpty()) s.remove(ModRegistry.COGLING_DATA.get());
        else s.set(ModRegistry.COGLING_DATA.get(), CustomData.of(t));
    }

    private void wear(Hat h) {
        if (cogling != null) {
            cogling.setHat(h);
            return;
        }
        ItemStack s = held();
        var t = s.getOrDefault(ModRegistry.COGLING_DATA.get(), CustomData.EMPTY).copyTag();
        if (h == Hat.USUAL) t.remove("Hat");
        else t.putString("Hat", h.id);
        if (t.isEmpty()) s.remove(ModRegistry.COGLING_DATA.get());
        else s.set(ModRegistry.COGLING_DATA.get(), CustomData.of(t));
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id >= TALENTS) {
            if (cogling == null || !stillValid(p)) return false;
            if (p.level().isClientSide) return true;
            if (id >= TAKE_OFF) {
                if (id - TAKE_OFF < net.coglings.Upgrade.values().length) cogling.takeOff(p, net.coglings.Upgrade.values()[id - TAKE_OFF], false);
            } else if (id == AGAIN) cogling.relearn(p);
            else if (id < TALENTS + 6) cogling.pickTalent(2 + (id - TALENTS) / 2, 1 + (id - TALENTS) % 2);
            return true;
        }
        if (id >= BADGES && id <= BADGES + Cogling.BADGES && stillValid(p)) {
            if (id - BADGES == badge()) return true;
            mark(id - BADGES);
            brush(p);
            return true;
        }
        if (id < 0 || id >= HATS + Hat.values().length || id >= Look.values().length && id < HATS || !stillValid(p)) return false;
        if (id >= HATS) {
            Hat next = Hat.byId(id - HATS);
            if (next == hat()) return true;
            wear(next);
        } else {
            Look next = Look.byId(id);
            if (next == look()) return true;
            if (!Look.OFFERED.contains(next)) return false;
            if (cogling != null) cogling.setLook(next);
            else Cogling.setLook(held(), next);
        }
        brush(p);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        return cogling != null ? !cogling.isRemoved() && p.level() == cogling.level() && p.distanceToSqr(cogling) < REACH * REACH
            : slot >= 0 && p.getInventory().selected == slot && held().getItem() instanceof CoglingItem;
    }
}
