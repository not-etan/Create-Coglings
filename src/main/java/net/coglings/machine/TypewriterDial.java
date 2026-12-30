package net.coglings.machine;

import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Create: Simulated's Linked Typewriter. The setting is the keys that the player holds down there while marking it; up to four fit, one byte each, lowest first.
 * They are pressed through the typewriter itself, so only bound keys send, on their own frequencies, at strength 15 and from where the typewriter stands.
 */
final class TypewriterDial implements HeldKeys.KeyDial {
    private static final int MOST = 4;

    @Nullable private static LinkedTypewriterBlockEntity typewriter(Level level, BlockPos pos) { return level.getBlockEntity(pos) instanceof LinkedTypewriterBlockEntity be ? be : null; }

    @Override public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof LinkedTypewriterBlockEntity; }
    @Override public boolean isHeld(Level level, BlockPos pos) { return typewriter(level, pos) instanceof LinkedTypewriterBlockEntity be && be.isInUse(); }

    @Override
    public Setting show(Level level, BlockPos pos, Direction side, Player player) {
        LinkedTypewriterBlockEntity be = typewriter(level, pos);
        if (be == null) return null;
        return Setting.of(be.checkUser(player.getUUID()) ? pack(be.getPressedKeys()) : 0);
    }

    @Override
    public void down(ServerLevel level, BlockPos pos, int keys, UUID worker) {
        LinkedTypewriterBlockEntity be = typewriter(level, pos);
        if (be == null) return;
        for (int key : unpack(keys)) if (be.getTypewriterEntries().getEntry(key) != null && !be.getPressedKeys().contains(key)) be.pressKey(key); // an unbound key crashes it with ComputerCraft around
        be.powered = true; // only the look; "in use" stays the player's
    }

    /** The typewriter collects what was pressed and let go in a tick and does the letting go last, so a key that got both in one tick is dead. This puts it right. */
    @Override
    public void renew(ServerLevel level, BlockPos pos, int keys, UUID worker) {
        LinkedTypewriterBlockEntity be = typewriter(level, pos);
        if (be == null) return;
        down(level, pos, keys, worker);
        for (int key : unpack(keys)) be.getTypewriterEntries().activateKey(key, be); // no effect on one that sends already
    }

    @Override
    public void change(ServerLevel level, BlockPos pos, int from, int to, UUID worker) {
        List<Integer> a = unpack(from), b = unpack(to);
        up(level, pos, pack(a.stream().filter(k -> !b.contains(k)).toList()), worker);
        down(level, pos, to, worker);
    }

    @Override
    public void up(ServerLevel level, BlockPos pos, int keys, UUID worker) {
        LinkedTypewriterBlockEntity be = typewriter(level, pos);
        if (be == null) return;
        for (int key : unpack(keys)) be.releaseKey(key);
        if (!be.isInUse()) be.powered = false;
    }

    /** Keyboard codes are 32 to 162 and 256 to 348, which together fit into one byte. */
    static int pack(List<Integer> held) {
        int v = 0, n = 0;
        for (int key : held.stream().distinct().sorted().toList()) {
            int b = key >= 32 && key <= 162 ? key : key >= 256 && key <= 348 ? key - 93 : 0;
            if (b != 0 && n < MOST) v |= b << 8 * n++;
        }
        return v;
    }

    @Override public Setting both(Setting a, Setting b) {
        List<Integer> l = new ArrayList<>(unpack(a.value()));
        l.addAll(unpack(b.value()));
        return a.withValue(pack(l));
    }

    static List<Integer> unpack(int v) {
        List<Integer> l = new ArrayList<>(MOST);
        for (; v != 0; v >>>= 8) l.add((v & 255) <= 162 ? v & 255 : (v & 255) + 93);
        return l;
    }

    private static final Map<Integer, String> NAMED = Map.ofEntries(Map.entry(32, "space"), Map.entry(256, "escape"), Map.entry(257, "enter"), Map.entry(258, "tab"), Map.entry(259, "backspace"), Map.entry(262, "right"), Map.entry(263, "left"),
        Map.entry(264, "down"), Map.entry(265, "up"), Map.entry(280, "caps.lock"), Map.entry(340, "left.shift"), Map.entry(341, "left.control"), Map.entry(342, "left.alt"), Map.entry(344, "right.shift"), Map.entry(345, "right.control"), Map.entry(346, "right.alt"));

    /** Without the client's key names, so it also works on a server. */
    private static Component name(int key) {
        String s = NAMED.get(key);
        if (s != null) return Component.translatable("key.keyboard." + s);
        if (key > 32 && key < 97) return Component.literal(String.valueOf((char) key).toUpperCase(Locale.ROOT));
        if (key >= 290 && key <= 314) return Component.literal("F" + (key - 289));
        if (key >= 320 && key <= 329) return Component.translatable("key.keyboard.keypad." + (key - 320));
        return Component.literal("#" + key);
    }

    @Override public Component describe(Setting s) { return HeldKeys.words(unpack(s.value()).stream().map(TypewriterDial::name).toList()); }
}
