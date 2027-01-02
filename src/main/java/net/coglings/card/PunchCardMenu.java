package net.coglings.card;

import net.coglings.ModRegistry;
import net.coglings.route.Recorder;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Edits the card in the player's hand. All buttons go through vanilla's menu button packet, so the mod needs no packets of its own. */
public class PunchCardMenu extends AbstractContainerMenu {
    public static final int ROW = 17, CARD_HEIGHT = 118 + ROW;
    public static final int BUTTON_LESS = 10, BUTTON_MORE = 11, BUTTON_CLEAR = 12, BUTTON_ORDER = 13, BUTTON_LESS_2 = 14, BUTTON_MORE_2 = 15, BUTTON_RECORD = 16, BUTTON_STOP = 17, BUTTON_DROP = 18, BUTTON_SPARE = 19, BUTTON_FOOT = 20, BUTTON_CORNERS = 21, BUTTON_TRADE = 30, BUTTON_SPEED = 100;
    /** Synced: how far the player has recorded a route, -1 when they don't; and its stops. */
    private final DataSlot recorded = DataSlot.standalone(), stops = DataSlot.standalone();
    private final Player player;
    private final int cardSlot;
    private final SimpleContainer ghost = new SimpleContainer(1);

    public PunchCardMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readVarInt());
    }

    public PunchCardMenu(int id, Inventory inv, int cardSlot) {
        super(ModRegistry.PUNCH_CARD_MENU.get(), id);
        this.player = inv.player;
        this.cardSlot = cardSlot;
        addDataSlot(recorded).set(-1);
        addDataSlot(stops);
        ghost.setItem(0, card().filter());
        addSlot(new Slot(ghost, 0, 165, 44 + ROW) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
            @Override public boolean mayPickup(Player p) { return false; }
            @Override public boolean isActive() { return card().job().usesFilter; }
            @Override public boolean isFake() { return true; }
        });
        int x = 9 + 8, y = CARD_HEIGHT + 4 + 18;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, x + c * 18, y + r * 18));
        for (int c = 0; c < 9; c++) {
            boolean locked = c == cardSlot;
            addSlot(new Slot(inv, c, x + c * 18, y + 58) {
                @Override public boolean mayPickup(Player p) { return !locked; }
                @Override public boolean mayPlace(ItemStack s) { return !locked; }
            });
        }
    }

    public int recorded() { return recorded.get(); }
    public int stops() { return stops.get(); }

    @Override
    public void broadcastChanges() {
        if (player instanceof ServerPlayer p) {
            recorded.set(Math.min(Recorder.length(p), Short.MAX_VALUE)); // that is all a slot can send
            stops.set(Recorder.stops(p));
        }
        super.broadcastChanges();
    }

    private boolean record(ServerPlayer p, WorkCard c, int id) {
        if (id == BUTTON_DROP) Recorder.drop(p);
        else if (id == BUTTON_STOP) Recorder.mark(p);
        else if (!c.points().isEmpty() && c.dimension().isPresent() && c.dimension().get() != p.level().dimension()) p.displayClientMessage(Component.translatable("create_coglings.card.other_dimension").withStyle(ChatFormatting.RED), true); // a recording goes on until there is a card for it
        else if (!Recorder.isOn(p)) Recorder.start(p);
        else {
            boolean walked = Recorder.isOnFoot(p);
            Route r = Recorder.finish(p);
            if (r == null) p.displayClientMessage(Component.translatable("create_coglings.route.too_short").withStyle(ChatFormatting.RED), true);
            else {
                WorkCard next = c.withRoute(r, p.level().dimension()).withOnFoot(walked);
                save(next);
                p.displayClientMessage(Component.translatable(next.isWalked() ? "create_coglings.route.written_on_foot" : "create_coglings.route.written", r.summary()).withStyle(ChatFormatting.GREEN), true);
            }
        }
        return true;
    }

    /** Waiting times at a stop go up to many minutes, one second at a time would take forever. */
    private static int step(WorkCard c, int d) {
        int now = c.interval();
        if (c.job() != Job.ROUTE) return now + d;
        int by = now + (d < 0 ? -1 : 0) < 10 ? 1 : now + (d < 0 ? -1 : 0) < 60 ? 5 : 30;
        return Math.max(1, now + d * by);
    }

    /** Whether vehicles that go on without their owner are up to the card on this server. */
    public static boolean mayRunAway() { return net.coglings.CoglingsConfig.get(net.coglings.CoglingsConfig.AWAY) == net.coglings.CoglingsConfig.Away.CARD; }

    /** Where there are cars, the card says whether its route is driven or walked. Everywhere else it is walked anyway. */
    public static boolean mayChooseFoot(WorkCard c) { return c.job() == Job.ROUTE && c.points(PointMode.WORK).isEmpty() && net.coglings.route.Cars.exist() && net.coglings.CoglingsConfig.get(net.coglings.CoglingsConfig.DRIVE); }

    private ItemStack stack() {
        return player.getInventory().getItem(cardSlot);
    }

    public WorkCard card() {
        return PunchCardItem.read(stack());
    }

    private void save(WorkCard card) {
        if (stillValid(player)) PunchCardItem.write(stack(), card);
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (!stillValid(p)) return false;
        WorkCard c = card();
        if (id >= 0 && id < Job.values().length) {
            if (!net.coglings.CoglingsConfig.allows(Job.values()[id])) return false;
            save(c.withJob(Job.values()[id]));
        }
        else if (id >= BUTTON_TRADE && Trade.byNumber(id - BUTTON_TRADE) instanceof Trade t) {
            if (t.job == null || !net.coglings.CoglingsConfig.allows(t.job)) return false;
            save(c.withTrade(t));
        }
        else if (id > BUTTON_SPEED && id <= BUTTON_SPEED + net.coglings.CoglingsConfig.fastestCrank() / WorkCard.SPEED_STEP) { // each step of the slider is a button of its own
            if (c.job() != Job.CRANK) return false;
            save(c.withSpeed((id - BUTTON_SPEED) * WorkCard.SPEED_STEP));
        }
        else if (id == BUTTON_CLEAR) save(c.keepsRoute() ? c.withoutPoints() : c.cleared());
        else if (id >= BUTTON_RECORD && id <= BUTTON_DROP) return c.job() == Job.ROUTE && p instanceof ServerPlayer s && record(s, c, id);
        else if (id == BUTTON_ORDER && (c.canSort() || c.job() == Job.OPERATE && c.lookout() != null || c.job() == Job.HERD || c.job() == Job.MAINTAIN || c.job() == Job.ROUTE && mayRunAway())) save(c.withOrdered(!c.ordered()));
        else if (id == BUTTON_SPARE && c.job() != Job.ROUTE) save(c.withSpare(!c.isSpare()));
        else if (id == BUTTON_FOOT && mayChooseFoot(c)) save(c.withOnFoot(!c.onFoot()));
        else if (id == BUTTON_CORNERS && c.canHaveCorners()) save(c.withCorners(!c.hasCorners()));
        else if (id == BUTTON_LESS_2 || id == BUTTON_MORE_2) { // the second line: time between two steps, or the signal that other jobs wait for
            int d = id == BUTTON_MORE_2 ? 1 : -1;
            if (c.inOrder()) save(c.withInterval(c.interval() + d));
            else if (c.job() == Job.HERD) save(c.withHerd(c.herd() + d));
            else if (c.job() != Job.OPERATE && c.lookout() != null) save(c.withSignal(Math.min(c.threshold() + d, 15)));
            else return false;
        } else if (id == BUTTON_LESS || id == BUTTON_MORE) {
            int d = id == BUTTON_MORE ? 1 : -1;
            switch (c.job().setting) {
                case RADIUS -> { if (c.hasCorners()) return false; save(c.withRadius(c.radius() + d)); }
                case INTERVAL -> save(c.job() == Job.ROUTE ? c.withInterval(step(c, d)) : c.inOrder() ? c.withSignal(Math.min(c.threshold() + d, 15)) : c.lookout() != null ? c.withSignal(c.signal() + d) : c.withInterval(c.interval() + d));
                case DIRECTION -> save(c.reversed());
                default -> { return false; }
            }
        } else return false;
        return true;
    }

    private static final int MAX_DEPTH = 24;

    private static int depth(Tag t) {
        int d = 0;
        if (t instanceof CompoundTag c) for (String k : c.getAllKeys()) d = Math.max(d, depth(c.get(k)));
        else if (t instanceof ListTag l) for (Tag i : l) d = Math.max(d, depth(i));
        return d + 1;
    }

    void setFilter(ItemStack s) {
        if (!card().job().usesFilter) return;
        ItemStack f = s.copyWithCount(Math.min(1, s.getCount()));
        f.remove(ModRegistry.WORK_CARD.get()); // a card within a card within a card: at some depth the game can't load it any more
        f.remove(ModRegistry.COGLING_DATA.get());
        if (!player.level().isClientSide && depth(f.saveOptional(player.registryAccess())) > MAX_DEPTH) return;
        if (!player.level().isClientSide && !f.isEmpty() && f.saveOptional(player.registryAccess()).sizeInBytes() > FilterPacket.MAX_SIZE) f = new ItemStack(f.getItem()); // a box full of books would be sent to everyone who sees the card
        WorkCard next = card().withFilter(f);
        ghost.setItem(0, next.filter());
        if (!player.level().isClientSide) save(next);
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player p) {
        if (slot == 0) {
            if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) setFilter(getCarried());
            return;
        }
        if (type == ClickType.SWAP && button == cardSlot) return; // number key would pull the card out of the hand
        super.clicked(slot, button, type, p);
    }

    /** Shift-clicking an item uses it as the filter; nothing moves. */
    @Override
    public ItemStack quickMoveStack(Player p, int slot) {
        if (slot > 0 && slot < slots.size() && slots.get(slot).mayPickup(p)) setFilter(slots.get(slot).getItem());
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack s, Slot slot) {
        return slot.container != ghost && slot.mayPickup(player);
    }

    @Override
    public boolean stillValid(Player p) {
        return p.getInventory().selected == cardSlot && stack().getItem() instanceof PunchCardItem;
    }
}
