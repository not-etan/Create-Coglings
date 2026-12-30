package net.coglings.record;

import com.simibubi.create.AllSoundEvents;
import java.util.ArrayList;
import java.util.List;
import net.coglings.compat.Melodies;
import net.coglings.music.Barrel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Everything a blank record in the player's hand can be pressed with. Holds no items; the button number is the place in the list, which the server made and keeps. */
public class RecordMenu extends AbstractContainerMenu {
    /** A song from the game's list, or a melody of another mod. Zero seconds: not known yet. */
    public record Choice(ResourceLocation id, boolean melody, Component title, int seconds) {
        static final StreamCodec<RegistryFriendlyByteBuf, Choice> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Choice::id, ByteBufCodecs.BOOL, Choice::melody,
            ComponentSerialization.STREAM_CODEC, Choice::title, ByteBufCodecs.VAR_INT, Choice::seconds, Choice::new);
    }

    static final int MOST = 4000, AT_ONCE = 200;
    private final Player player;
    private final int slot;
    /** Grows on the client while the list arrives. */
    public final List<Choice> choices = new ArrayList<>();

    public RecordMenu(int id, Inventory inv) {
        super(Records.MENU.get(), id);
        player = inv.player;
        slot = inv.selected;
    }

    static void open(Player p) {
        if (!(p instanceof ServerPlayer sp) || p instanceof FakePlayer) return;
        if (sp.openMenu(new SimpleMenuProvider((id, inv, q) -> new RecordMenu(id, inv), Component.translatable("create_coglings.screen.records"))).isEmpty() || !(sp.containerMenu instanceof RecordMenu m)) return;
        for (Holder<JukeboxSong> h : Records.recordable(sp.registryAccess())) h.unwrapKey().ifPresent(k -> m.choices.add(new Choice(k.location(), false, h.value().description(), Math.round(h.value().lengthInSeconds()))));
        m.choices.addAll(Melodies.list(MOST));
        for (int i = 0; i < m.choices.size(); i += AT_ONCE) PacketDistributor.sendToPlayer(sp, new Tunes.Choices(m.containerId, List.copyOf(m.choices.subList(i, Math.min(m.choices.size(), i + AT_ONCE)))));
    }

    /** How many can still be pressed. */
    public int blanks() { return player.getInventory().getItem(slot).is(Records.BLANK.get()) ? player.getInventory().getItem(slot).getCount() : 0; }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (!(p instanceof ServerPlayer) || id < 0 || id >= choices.size() || !stillValid(p)) return false;
        Choice c = choices.get(id);
        ItemStack made = ItemStack.EMPTY;
        if (c.melody) {
            Barrel b = Melodies.barrel(c.id);
            if (b != null) made = Records.of(new Pressed(c.id, Pressed.shorten(c.title.getString())), b.length());
        } else if (Records.recordable(p.registryAccess()).stream().anyMatch(h -> h.is(c.id))) made = Records.of(c.id);
        if (made.isEmpty()) {
            AllSoundEvents.DENY.playOnServer(p.level(), p.blockPosition(), 0.6F, 1F);
            p.displayClientMessage(Component.translatable("create_coglings.record.gone", c.title).withStyle(ChatFormatting.RED), true);
            return false;
        }
        ItemStack blanks = p.getInventory().getItem(slot);
        blanks.consume(1, p);
        ((ServerPlayer) p).connection.send(new ClientboundContainerSetSlotPacket(-2, 0, slot, blanks.copy())); // this menu has no slots that would tell the client
        p.getInventory().placeItemBackInInventory(made);
        AllSoundEvents.MECHANICAL_PRESS_ACTIVATION.playOnServer(p.level(), p.blockPosition(), 0.6F, 1.3F);
        p.displayClientMessage(Component.translatable("create_coglings.record.pressed", c.title).withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    @Override public ItemStack quickMoveStack(Player p, int slot) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) { return p.isAlive() && p.getInventory().selected == slot && blanks() > 0; }
}
