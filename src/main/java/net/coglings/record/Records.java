package net.coglings.record;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.music.WorkTunes;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.EitherHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Records: our own five, and blank ones for any other music. */
public final class Records {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Coglings.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Coglings.ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Coglings.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Coglings.ID);

    public static final Supplier<DataComponentType<Pressed>> MELODY = COMPONENTS.register("melody", () ->
        DataComponentType.<Pressed>builder().persistent(Pressed.CODEC).networkSynchronized(Pressed.STREAM_CODEC).cacheEncoding().build());
    public static final DeferredItem<BlankRecordItem> BLANK = ITEMS.registerItem("blank_record", BlankRecordItem::new, new Item.Properties());
    public static final DeferredItem<RecordItem> RECORD = ITEMS.registerItem("record", RecordItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final Supplier<MenuType<RecordMenu>> MENU = MENUS.register("records", () -> IMenuTypeExtension.create((id, inv, buf) -> new RecordMenu(id, inv)));

    /** What a blank record can be pressed with. */
    static final TagKey<JukeboxSong> RECORDABLE = TagKey.create(Registries.JUKEBOX_SONG, Coglings.id("recordable"));
    /** Sounds that are made on the spot: ours are "music." and the name of the tune. */
    public static final String SOUND = "music.", RIBBITS = "music.ribbits", MELODIES = "music.melody";
    static {
        for (String name : WorkTunes.ALL.keySet()) sound(SOUND + name);
        sound(RIBBITS);
        sound(MELODIES);
    }

    private static void sound(String name) { SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Coglings.id(name))); }

    private Records() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        SOUNDS.register(bus);
        COMPONENTS.register(bus);
        MENUS.register(bus);
        bus.addListener(Tunes::register);
    }

    /** For the creative tab. */
    public static void show(Consumer<ItemStack> out) {
        out.accept(new ItemStack(BLANK.get()));
        for (String name : WorkTunes.ALL.keySet()) out.accept(of(Coglings.id(name)));
    }

    public static ItemStack of(ResourceLocation song) {
        ItemStack s = new ItemStack(RECORD.get());
        s.set(DataComponents.JUKEBOX_PLAYABLE, new JukeboxPlayable(new EitherHolder<>(ResourceKey.create(Registries.JUKEBOX_SONG, song)), true));
        return s;
    }

    /** Jukeboxes need a song from the game's list, with its length. For melodies there is one for each half minute up to ten. */
    static ItemStack of(Pressed melody, int milliseconds) {
        ItemStack s = of(Coglings.id("melody_" + 30 * Mth.clamp((milliseconds + 1500 + 29_999) / 30_000, 1, 20)));
        s.set(DataComponents.JUKEBOX_PLAYABLE, s.get(DataComponents.JUKEBOX_PLAYABLE).withTooltip(false));
        s.set(MELODY.get(), melody);
        return s;
    }

    /** Whether a Pocket Jukebox takes it: discs of any mod. */
    public static boolean isRecord(ItemStack s) { return s.has(DataComponents.JUKEBOX_PLAYABLE); }

    /** Compared by name: a song that was saved and loaded is written down in another way than one that was just made. */
    public static boolean isSame(ItemStack a, ItemStack b) {
        if (a == b) return true;
        JukeboxPlayable x = a.get(DataComponents.JUKEBOX_PLAYABLE), y = b.get(DataComponents.JUKEBOX_PLAYABLE);
        return x != null && y != null && x.song().key().equals(y.song().key()) && java.util.Objects.equals(a.get(MELODY.get()), b.get(MELODY.get()));
    }

    @Nullable
    public static JukeboxSong song(HolderLookup.Provider lookup, ItemStack s) { return s.isEmpty() ? null : JukeboxSong.fromStack(lookup, s).map(Holder::value).orElse(null); }

    public static Component title(@Nullable HolderLookup.Provider lookup, ItemStack s) {
        Pressed p = s.get(MELODY.get());
        if (p != null) return Component.literal(p.title());
        return Optional.ofNullable(lookup == null ? null : song(lookup, s)).map(JukeboxSong::description).orElseGet(s::getHoverName);
    }

    /** The same music always has a label of the same colour. */
    public static int colour(ItemStack s) {
        Pressed p = s.get(MELODY.get());
        JukeboxPlayable j = s.get(DataComponents.JUKEBOX_PLAYABLE);
        String name = p != null ? p.id().toString() : j != null ? j.song().key().location().toString() : "";
        int h = name.hashCode() * 0x9E3779B1;
        return name.isEmpty() ? 0xB0B0B0 : Mth.hsvToRgb((h >>> 8 & 1023) / 1024F, 0.45F + (h >>> 20 & 15) / 50F, 0.95F) & 0xFFFFFF;
    }

    static List<Holder<JukeboxSong>> recordable(HolderLookup.Provider lookup) {
        return lookup.lookupOrThrow(Registries.JUKEBOX_SONG).get(RECORDABLE).map(t -> t.stream().toList()).orElse(List.of());
    }
}
