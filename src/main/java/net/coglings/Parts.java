package net.coglings;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * The heads, torsos, legs and arms that fit together, and the complete bodies drawn in the same way. All of it is in assets/create_coglings/cogling/parts.json,
 * written by tools/parts/pack.py. A server needs it too, to know which parts there are. The order within a slot goes over the network, not to disk.
 */
public final class Parts {
    private Parts() {}

    public enum Slot {
        HEAD("head"), TORSO("torso"), LEGS("legs"), ARMS("arms");
        public static final List<Slot> ALL = List.of(values());
        public final String id;
        Slot(String id) { this.id = id; }
        public Component title() { return Component.translatable("create_coglings.slot." + id); }
    }

    /** A box of w by h by d pixels, and where its picture is on the sheet. It is grown by gx, gy and gz on its sides, which draws the picture out with it. */
    public record Box(int u, int v, float x, float y, float z, int w, int h, int d, float gx, float gy, float gz) {}
    /** It turns as the Cogling rolls along, or with its key. */
    public record Spin(boolean key, char axis, float k) {}
    /** Something that moves as one. The rotation is in degrees. */
    public record Joint(String name, @Nullable String parent, float[] at, float[] turn, List<Spin> spins, List<Box> boxes) {}

    /**
     * @param slot null for a complete body
     * @param fit torso: height of the neck, half its width, height of the shoulders, all from its lower end; legs: height of the hips; arms: half the width of one
     * @param lift how far the origin of a torso is above its lower end
     * @param hat on a head: how far up a hat stands, its size, how far back
     * @param eye on a head: the middle of the right eye, and half its width
     */
    public record Part(@Nullable Slot slot, int index, String id, float[] fit, float lift, float[] hat, float[] eye, List<Joint> joints) {
        public Component title() { return Component.translatable("create_coglings.part." + (slot == null ? "look" : slot.id) + "." + id); }
        public float fit(int i) { return i < fit.length ? fit[i] : 0; }
        @Nullable public Joint joint(String name) {
            for (Joint j : joints) if (j.name.equals(name)) return j;
            return null;
        }
    }

    private static final Map<Slot, List<Part>> SLOTS = new EnumMap<>(Slot.class);
    private static final Map<String, Part> WHOLE = new HashMap<>();
    /** The size of the sheet, in which each part is there once; that of the metals is as wide and {@link Build.Metal} times as high. */
    public static final int WIDTH, HEIGHT;

    static {
        for (Slot s : Slot.ALL) SLOTS.put(s, new ArrayList<>());
        try (Reader in = new InputStreamReader(Parts.class.getResourceAsStream("/assets/create_coglings/cogling/parts.json"), StandardCharsets.UTF_8)) {
            JsonObject file = JsonParser.parseReader(in).getAsJsonObject();
            WIDTH = file.get("width").getAsInt();
            HEIGHT = file.get("height").getAsInt();
            for (var e : file.getAsJsonArray("all")) {
                Part p = read(e.getAsJsonObject());
                if (p.slot == null) WHOLE.put(p.id, p);
                else SLOTS.get(p.slot).add(p);
            }
        } catch (IOException | NullPointerException e) {
            throw new IllegalStateException("The parts of the Coglings are missing from the jar", e);
        }
        SLOTS.replaceAll((s, l) -> List.copyOf(l));
    }

    private static Part read(JsonObject o) {
        Slot slot = null;
        for (Slot s : Slot.ALL) if (s.id.equals(o.get("slot").getAsString())) slot = s;
        List<Joint> joints = new ArrayList<>();
        for (var e : o.getAsJsonArray("parts")) {
            JsonObject j = e.getAsJsonObject();
            List<Box> boxes = new ArrayList<>();
            for (var b : j.getAsJsonArray("c")) {
                JsonArray a = b.getAsJsonArray();
                boxes.add(new Box(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsFloat(), a.get(3).getAsFloat(), a.get(4).getAsFloat(), a.get(5).getAsInt(), a.get(6).getAsInt(), a.get(7).getAsInt(),
                    a.get(8).getAsFloat(), a.get(a.size() > 9 ? 9 : 8).getAsFloat(), a.get(a.size() > 9 ? 10 : 8).getAsFloat()));
            }
            List<Spin> spins = new ArrayList<>();
            if (j.has("a")) for (var s : j.getAsJsonArray("a")) {
                JsonArray a = s.getAsJsonArray();
                spins.add(new Spin(a.get(0).getAsString().equals("key"), a.get(1).getAsString().charAt(0), a.get(2).getAsFloat()));
            }
            joints.add(new Joint(j.get("n").getAsString(), j.has("p") ? j.get("p").getAsString() : null, floats(j, "o", 3), floats(j, "r", 3), List.copyOf(spins), List.copyOf(boxes)));
        }
        return new Part(slot, slot == null ? -1 : SLOTS.get(slot).size(), o.get("id").getAsString(), floats(o, "joint", 0), o.has("lift") ? o.get("lift").getAsFloat() : 0, floats(o, "hat", 3), floats(o, "eye", 4), List.copyOf(joints));
    }

    private static float[] floats(JsonObject o, String key, int least) {
        JsonArray a = o.has(key) ? o.getAsJsonArray(key) : new JsonArray();
        float[] f = new float[Math.max(least, a.size())];
        for (int i = 0; i < a.size(); i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    public static List<Part> of(Slot s) { return SLOTS.get(s); }

    /** The first one for anything unknown. */
    public static Part of(Slot s, int index) {
        List<Part> l = SLOTS.get(s);
        return l.get(index >= 0 && index < l.size() ? index : 0);
    }

    public static Part of(Slot s, String id) {
        for (Part p : SLOTS.get(s)) if (p.id.equals(id)) return p;
        return SLOTS.get(s).get(0);
    }

    /** A complete body, or "fine": the fine key that goes with every torso. */
    public static Part whole(String id) { return WHOLE.get(id); }
}
