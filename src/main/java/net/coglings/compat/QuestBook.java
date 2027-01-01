package net.coglings.compat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Our chapter in the book of FTB Quests. That mod only knows quests from its config folder, so while it reads that folder it is handed our files from the jar as well.
 * It also writes the whole book back after every start, changed or not. Ours is kept out of that for as long as nobody has edited it, so that a newer version of this mod brings its newer
 * chapter. Once somebody has, the copy in the folder is the one that counts, and the pack can change it as it likes. Of the texts, only changed ones are saved.
 * The files are made by tools/QuestGen.java. This class touches no class of FTB Quests, so it does no harm without it.
 */
public final class QuestBook {
    private static final String CHAPTER = "create_coglings.snbt", WORDS = "en_us.snbt";
    /** In our chapter only: a quest is there if at least one of these mods is. */
    private static final String NEEDS = "create_coglings_needs";
    @Nullable private static CompoundTag words;
    /** Our chapter as FTB Quests would write it right after reading it from the jar; null if it came from the book. */
    @Nullable private static CompoundTag unchanged;
    private static boolean fromJar, comparing;

    private QuestBook() {}

    private static boolean isOn() { return CoglingsConfig.get(CoglingsConfig.QUESTS); }

    private static Path book() { return FMLPaths.CONFIGDIR.get().resolve("ftbquests/quests"); }

    private static Path ours(String... path) {
        String[] full = new String[path.length + 3];
        full[0] = "data"; full[1] = Coglings.ID; full[2] = "ftbquests";
        System.arraycopy(path, 0, full, 3, path.length);
        return ModList.get().getModFileById(Coglings.ID).getFile().findResource(full);
    }

    /** With no book at all, FTB Quests would not even look. Then there is an empty one for our chapter to stand in. */
    public static void open() {
        Path book = book();
        if (!isOn() || Files.exists(book)) return;
        try {
            Files.createDirectories(book.resolve("chapters"));
            Files.copy(ours("data.snbt"), book.resolve("data.snbt"));
        } catch (IOException e) {
            Coglings.LOG.warn("Could not start a quest book for FTB Quests", e);
        }
    }

    /** The chapters in the book, and ours, unless the book already has its own copy. */
    public static Stream<Path> chapters(Stream<Path> there) {
        fromJar = false;
        unchanged = null;
        List<Path> all = all(there);
        Path ours = ours("chapters", CHAPTER);
        if (!isOn() || has(all, CHAPTER) || !Files.exists(ours)) return all.stream();
        fromJar = true;
        return Stream.concat(all.stream(), Stream.of(ours));
    }

    /** Runs FTB Quests' own saving right after it has read the book, without writing anything, to know what our chapter looks like when nobody has touched it. */
    public static void compare(Runnable save) {
        if (!fromJar) return;
        comparing = true;
        try {
            save.run();
        } finally {
            comparing = false;
        }
    }

    /** Whether a chapter is to be written into the book. */
    public static boolean writes(Path file, CompoundTag chapter) {
        boolean ours = fromJar && file.equals(book().resolve("chapters").resolve(CHAPTER)); // not when a player exports the book to some other place
        if (comparing) {
            if (ours) unchanged = chapter.copy();
            return false;
        }
        return !ours || !chapter.equals(unchanged);
    }

    /** The languages of the book. Ours is added if there is no English one; otherwise {@link #fill} adds our texts to it. */
    public static Stream<Path> languages(Stream<Path> there) {
        List<Path> all = all(there);
        Path ours = ours("lang", WORDS);
        return !isThere() || has(all, WORDS) || !Files.exists(ours) ? all.stream() : Stream.concat(all.stream(), Stream.of(ours));
    }

    private static List<Path> all(Stream<Path> there) { try (there) { return there.toList(); } }
    private static boolean has(List<Path> all, String name) { return all.stream().anyMatch(p -> p.getFileName().toString().equalsIgnoreCase(name)); }
    /** With the setting off, a chapter that was saved with the book still needs its texts. */
    private static boolean isThere() { return isOn() || Files.exists(book().resolve("chapters").resolve(CHAPTER)); }

    private static CompoundTag words() {
        if (words == null) try {
            words = TagParser.parseTag(Files.readString(ours("lang", WORDS)));
        } catch (Exception e) {
            Coglings.LOG.warn("Could not read the texts of the quest chapter", e);
            words = new CompoundTag();
        }
        return words;
    }

    /** Adds our texts to a language of the book, where it has none of its own for them. */
    public static CompoundTag fill(CompoundTag book) {
        if (isThere()) for (String k : words().getAllKeys()) if (!book.contains(k)) book.put(k, words().get(k).copy());
        return book;
    }

    /** Takes them out again before the language is saved, except those that were changed. */
    public static void strip(CompoundTag book) {
        for (String k : words().getAllKeys()) if (words().get(k).equals(book.get(k))) book.remove(k);
    }

    /** Leaves out quests for mods that are not there. */
    public static ListTag quests(ListTag quests) {
        quests.removeIf(t -> t instanceof CompoundTag q && q.contains(NEEDS, Tag.TAG_LIST)
            && q.getList(NEEDS, Tag.TAG_STRING).stream().noneMatch(m -> ModList.get().isLoaded(m.getAsString())));
        return quests;
    }
}
