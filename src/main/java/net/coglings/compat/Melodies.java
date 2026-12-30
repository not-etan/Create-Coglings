package net.coglings.compat;

import immersive_melodies.resources.Melody;
import immersive_melodies.resources.MelodyDescriptor;
import immersive_melodies.resources.Note;
import immersive_melodies.resources.ServerMelodyManager;
import immersive_melodies.resources.Track;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.music.Barrel;
import net.coglings.music.Voice;
import net.coglings.record.RecordMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/** The melodies of Immersive Melodies, when it is there: its own, those of data packs and those players uploaded. They are only read, on the server, at the moment they are needed. */
public final class Melodies {
    private static final boolean THERE = ModList.get() != null && ModList.get().isLoaded("immersive_melodies");
    private static final int KEPT = 32;
    private static boolean failed;

    private Melodies() {}

    /** For the list of what can be pressed, by title. */
    public static List<RecordMenu.Choice> list(int most) {
        if (!THERE || failed) return List.of();
        try {
            return Reader.list(most);
        } catch (RuntimeException | LinkageError e) {
            return fail(e, List.of());
        }
    }

    /** Set for our organ. Null when there is no such melody. */
    @Nullable
    public static Barrel barrel(ResourceLocation id) {
        if (!THERE || failed) return null;
        try {
            return Reader.barrel(id);
        } catch (LinkageError e) {
            return fail(e, null);
        } catch (RuntimeException e) { // a broken one doesn't spoil the others
            Coglings.LOG.warn("Can't read the melody {}", id, e);
            return null;
        }
    }

    private record Kept(MelodyDescriptorKey key, byte[] bytes) {}
    /** Tells a melody from another one that was uploaded under the same name later. */
    private record MelodyDescriptorKey(Object descriptor) {
        @Override public boolean equals(Object o) { return o instanceof MelodyDescriptorKey k && k.descriptor == descriptor; }
        @Override public int hashCode() { return System.identityHashCode(descriptor); }
    }
    private static final Map<ResourceLocation, Kept> PACKED = new LinkedHashMap<>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<ResourceLocation, Kept> e) { return size() > KEPT; }
    };

    /** As it is sent to clients. */
    @Nullable
    public static byte[] packed(ResourceLocation id) {
        if (!THERE || failed) return null;
        MelodyDescriptorKey key;
        try {
            key = new MelodyDescriptorKey(Reader.find(id));
        } catch (RuntimeException | LinkageError e) {
            return fail(e, null);
        }
        if (key.descriptor == null) return null;
        Kept k = PACKED.get(id);
        if (k == null || !k.key.equals(key)) {
            Barrel b = barrel(id);
            if (b == null) return null;
            PACKED.put(id, k = new Kept(key, b.pack()));
        }
        return k.bytes;
    }

    private static <T> T fail(Throwable e, T instead) {
        failed = true;
        Coglings.LOG.error("Immersive Melodies is not as expected; its melodies can't be put on records", e);
        return instead;
    }

    /** Only loaded with that mod. */
    private static final class Reader {
        static List<RecordMenu.Choice> list(int most) {
            List<RecordMenu.Choice> l = new ArrayList<>();
            ServerMelodyManager.getDatapackMelodies().forEach((id, m) -> l.add(choice(id, m.getDescriptor())));
            ServerMelodyManager.getIndex().getMelodies().forEach((id, m) -> l.add(choice(id, m)));
            l.sort(Comparator.comparing(c -> c.title().getString(), String.CASE_INSENSITIVE_ORDER));
            return l.size() > most ? List.copyOf(l.subList(0, most)) : l;
        }

        private static RecordMenu.Choice choice(ResourceLocation id, MelodyDescriptor m) {
            String name = m.getName() == null || m.getName().isBlank() ? id.getPath() : m.getName().strip();
            return new RecordMenu.Choice(id, true, Component.literal(name.length() > 80 ? name.substring(0, 77) + "..." : name), 0);
        }

        @Nullable
        static Object find(ResourceLocation id) {
            Object own = ServerMelodyManager.getDatapackMelodies().get(id);
            return own != null ? own : ServerMelodyManager.getIndex().getMelodies().get(id);
        }

        /** Asked for one it doesn't have, that mod would try to delete it. */
        @Nullable
        static Barrel barrel(ResourceLocation id) {
            if (find(id) == null) return null;
            Melody m = ServerMelodyManager.getMelody(id);
            if (m == null) return null;
            List<Barrel.Line> lines = new ArrayList<>();
            int n = 0;
            for (Track t : m.getTracks()) {
                List<Barrel.Pin> pins = new ArrayList<>();
                for (Note q : t.getNotes()) if (n++ < 8 * Barrel.MOST_PINS) pins.add(new Barrel.Pin(q.getTime(), q.getLength(), q.getNote(), q.getVelocity(), Voice.PIPE));
                lines.add(new Barrel.Line(String.valueOf(t.getName()), pins));
            }
            Barrel b = Barrel.arrange(lines);
            return b.pins().isEmpty() ? null : b;
        }
    }
}
