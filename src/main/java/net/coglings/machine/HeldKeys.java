package net.coglings.machine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.card.Job;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Keys only work as long as somebody holds them. This remembers who holds which, once per station and one station per Cogling, and lets go
 * as soon as that Cogling steps back, goes to its dock, runs down, is called off its work or is gone, or when a player sits down at the station.
 * The setting of such a station is the set of keys that are down, packed into one number; 0 means hands off. Server thread only.
 */
final class HeldKeys {
    /** Holding costs as much as walking: 20 minutes on a full spring. */
    private static final int RENEW = 5;

    private record Hold(KeyDial dial, int keys, UUID worker) {}
    private static final Map<Level, Map<BlockPos, Hold>> HOLDS = new WeakHashMap<>();

    static { NeoForge.EVENT_BUS.addListener(HeldKeys::tick); }

    private HeldKeys() {}

    /** The keys that a Cogling holds there now, 0 for none. */
    static int at(Level level, BlockPos pos) {
        Hold h = HOLDS.getOrDefault(level, Map.of()).get(pos);
        return h == null ? 0 : h.keys;
    }

    static boolean isBy(Level level, BlockPos pos, UUID worker) { return HOLDS.getOrDefault(level, Map.of()).get(pos) instanceof Hold h && h.worker.equals(worker); }

    /** Takes the place of whatever was held there before. */
    static boolean press(ServerLevel level, BlockPos pos, KeyDial dial, int keys, FakePlayer hands) {
        Cogling worker = null;
        for (Cogling c : level.getEntitiesOfClass(Cogling.class, new AABB(hands.position(), hands.position()).inflate(0.1))) if (c.position().equals(hands.position())) worker = c;
        if (worker == null) return false;
        Map<BlockPos, Hold> m = HOLDS.computeIfAbsent(level, l -> new HashMap<>());
        Hold was = m.get(pos);
        if (was != null && was.dial == dial && was.worker.equals(worker.getUUID()) && keys != 0) { // keys that stay down are not let go in between
            dial.change(level, pos, was.keys, keys, was.worker);
            m.put(pos.immutable(), new Hold(dial, keys, was.worker));
            return true;
        }
        for (Map.Entry<BlockPos, Hold> e : List.copyOf(m.entrySet())) if (e.getValue().worker.equals(worker.getUUID()) || e.getKey().equals(pos)) { // two hands, one keyboard
            e.getValue().dial.up(level, e.getKey(), e.getValue().keys, e.getValue().worker);
            m.remove(e.getKey());
        }
        if (keys == 0) return true;
        dial.down(level, pos, keys, worker.getUUID());
        m.put(pos.immutable(), new Hold(dial, keys, worker.getUUID()));
        return true;
    }

    private static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Map<BlockPos, Hold> m = HOLDS.get(level);
        if (m == null || m.isEmpty()) return;
        try {
            tend(level, m);
        } catch (LinkageError e) { // an unknown version of the station's mod
            m.clear();
            Coglings.LOG.warn("Coglings can't hold these keys", e);
        }
    }

    private static void tend(ServerLevel level, Map<BlockPos, Hold> m) {
        for (Iterator<Map.Entry<BlockPos, Hold>> it = m.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Hold> e = it.next();
            BlockPos pos = e.getKey();
            Hold h = e.getValue();
            if (!level.isLoaded(pos) || !h.dial.handles(level, pos, level.getBlockState(pos), level.getBlockEntity(pos))) {
                it.remove(); // the block lets go by itself when it unloads or breaks
                continue;
            }
            if (h.dial.isHeld(level, pos) || !(level.getEntity(h.worker) instanceof Cogling c) || !attends(c, pos)) {
                h.dial.up(level, pos, h.keys, h.worker);
                it.remove();
                continue;
            }
            if (c.workCard().job() != Job.ROUTE) c.spend(net.coglings.CoglingsConfig.STEER_COST.get()); // a pilot pays for steering as a whole
            if (level.getGameTime() % RENEW == 0) h.dial.renew(level, pos, h.keys, h.worker);
        }
    }

    private static boolean attends(Cogling c, BlockPos pos) {
        CoglingStatus s = c.status();
        return c.isAlive() && c.tension() > 0 && (c.workCard().job() == Job.OPERATE || c.workCard().job() == Job.ROUTE) && c.workCard().pointAt(pos) != null && c.travel().inReach(pos)
            && s != CoglingStatus.PAUSED && s != CoglingStatus.UNWOUND && s != CoglingStatus.DOCKED && s != CoglingStatus.BRACED && s != CoglingStatus.AT_EASE && s != CoglingStatus.OFF_SHIFT && s != CoglingStatus.ADRIFT && s != CoglingStatus.WAITING && s != CoglingStatus.ROLL_CALL;
    }

    /** A station with keys. The keys must be ones that the station itself has bound; up and down are only asked for those that were packed by show. */
    interface KeyDial extends Dial {
        void down(ServerLevel level, BlockPos pos, int keys, UUID worker);
        default void renew(ServerLevel level, BlockPos pos, int keys, UUID worker) {}
        void up(ServerLevel level, BlockPos pos, int keys, UUID worker);
        /** From one set of keys to another; without a gap for the ones that are in both. */
        void change(ServerLevel level, BlockPos pos, int from, int to, UUID worker);

        @Nullable @Override default Setting read(Level level, BlockPos pos, Direction side) { return Setting.of(at(level, pos)); }
        /** Only marking asks this, to see whether a remembered setting is about the same knob. What a Cogling holds just now says nothing about what the player shows. */
        @Nullable @Override default Setting read(Level level, BlockPos pos, Direction side, Setting like) { return null; }
        @Override default boolean isAt(Level level, BlockPos pos, Direction side, Setting s) { return at(level, pos) == s.value(); }
        @Override default boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }
        @Override default Setting released(Setting s) { return s.withValue(0); }
        @Override default Setting both(Setting a, Setting b) { return a.withValue(a.value() | b.value()); }

        @Override
        default boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
            return !isAt(level, pos, side, s) && !isHeld(level, pos) && Touch.allowed(level, pos, side, hands) && press(level, pos, this, s.value(), hands);
        }
    }

    static Component words(List<Component> keys) {
        if (keys.isEmpty()) return Component.translatableWithFallback("create_coglings.setting.hands_off", "Nothing held");
        var c = Component.empty();
        for (int i = 0; i < keys.size(); i++) c.append(i == 0 ? "" : " + ").append(keys.get(i));
        return Component.translatableWithFallback("create_coglings.setting.held", "%s held", c);
    }
}
