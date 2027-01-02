import java.io.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** Writes the small structure files used by the Ponder scenes. Run: java tools/SceneGen.java <project> */
public class SceneGen {
    static List<String> palette = new ArrayList<>(); static List<Object[]> blocks = new ArrayList<>();
    static void plate() { palette.clear(); blocks.clear(); for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) put(x, 0, z, (x + z) % 2 == 0 ? "minecraft:snow_block" : "minecraft:white_concrete", null); }
    /** state: name[key=value,...]; be: block entity id or null */
    static void put(int x, int y, int z, String state, String be) { if (!palette.contains(state)) palette.add(state); blocks.add(new Object[]{x, y, z, palette.indexOf(state), be}); }
    /** Something else in place of a block that is there already. */
    static void swap(int x, int y, int z, String state) { blocks.removeIf(b -> (int) b[0] == x && (int) b[1] == y && (int) b[2] == z); put(x, y, z, state, null); }
    static void tag(DataOutputStream o, int type, String name) throws IOException { o.writeByte(type); o.writeUTF(name); }
    static void ints(DataOutputStream o, String name, int... v) throws IOException { tag(o, 9, name); o.writeByte(3); o.writeInt(v.length); for (int i : v) o.writeInt(i); }
    static void save(String f, int height) throws IOException {
        File out = new File(f); out.getParentFile().mkdirs();
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(out)))) {
            tag(o, 10, ""); ints(o, "size", 5, height, 5); tag(o, 9, "entities"); o.writeByte(0); o.writeInt(0); tag(o, 3, "DataVersion"); o.writeInt(3955);
            tag(o, 9, "palette"); o.writeByte(10); o.writeInt(palette.size());
            for (String s : palette) { int b = s.indexOf('['); tag(o, 8, "Name"); o.writeUTF(b < 0 ? s : s.substring(0, b)); if (b > 0) { tag(o, 10, "Properties"); for (String kv : s.substring(b + 1, s.length() - 1).split(",")) { String[] p = kv.split("="); tag(o, 8, p[0]); o.writeUTF(p[1]); } o.writeByte(0); } o.writeByte(0); }
            tag(o, 9, "blocks"); o.writeByte(10); o.writeInt(blocks.size());
            for (Object[] b : blocks) { ints(o, "pos", (int) b[0], (int) b[1], (int) b[2]); tag(o, 3, "state"); o.writeInt((int) b[3]); if (b[4] != null) { tag(o, 10, "nbt"); tag(o, 8, "id"); o.writeUTF((String) b[4]); if (!((String) b[4]).startsWith("minecraft:")) { tag(o, 5, "Speed"); o.writeFloat(0); } o.writeByte(0); } o.writeByte(0); }
            o.writeByte(0); } }
    public static void main(String[] a) throws IOException {
        String dir = a[0] + "/src/main/resources/assets/create_coglings/ponder/";
        plate(); put(3, 1, 2, "create_coglings:winding_dock[facing=west,lit=false]", "create_coglings:winding_dock"); put(4, 1, 2, "create:shaft[axis=x,waterlogged=false]", "create:simple_kinetic"); save(dir + "winding.nbt", 3);
        plate(); put(0, 1, 2, "minecraft:barrel[facing=up,open=false]", "minecraft:barrel"); put(4, 1, 2, "create:depot[waterlogged=false]", "create:depot"); save(dir + "hauling.nbt", 3);
        plate(); put(2, 1, 2, "create:hand_crank[facing=west]", "create:hand_crank"); put(3, 1, 2, "create:shaft[axis=x,waterlogged=false]", "create:simple_kinetic"); put(4, 1, 2, "create:encased_fan[facing=east]", "create:encased_fan"); save(dir + "cranking.nbt", 3);
        plate(); put(3, 1, 3, "create:analog_lever[face=floor,facing=north]", "create:analog_lever"); put(1, 1, 3, "minecraft:stone_button[face=floor,facing=north,powered=false]", null); put(3, 1, 4, "minecraft:redstone_lamp[lit=false]", null); save(dir + "operating.nbt", 3);
        plate(); put(4, 1, 1, "minecraft:lever[face=floor,facing=north,powered=false]", null); put(2, 1, 3, "create:analog_lever[face=floor,facing=north]", "create:analog_lever"); put(2, 1, 4, "minecraft:redstone_lamp[lit=false]", null); put(4, 1, 3, "create:redstone_link[facing=up,powered=false,receiver=true]", "create:redstone_link"); save(dir + "lookout.nbt", 3);
        plate(); for (int x = 0; x < 5; x += 2) { put(x, 1, 3, "minecraft:lever[face=floor,facing=north,powered=false]", null); put(x, 1, 4, "minecraft:redstone_lamp[lit=false]", null); } put(1, 1, 1, "create:red_seat[waterlogged=false]", null); put(4, 1, 0, "minecraft:bell[attachment=floor,facing=north,powered=false]", "minecraft:bell"); save(dir + "crew.nbt", 3);
        plate(); for (int x = 0; x < 5; x += 2) { put(x, 1, 3, "minecraft:lever[face=floor,facing=north,powered=false]", null); put(x, 1, 4, "minecraft:redstone_lamp[lit=false]", null); } put(4, 1, 1, "minecraft:lever[face=floor,facing=north,powered=false]", null); save(dir + "steps.nbt", 3);
        plate(); put(4, 1, 2, "minecraft:barrel[facing=up,open=false]", "minecraft:barrel"); save(dir + "maintain.nbt", 3);
        plate(); put(1, 3, 2, "create:spout", "create:spout"); put(4, 1, 2, "create:fluid_tank[bottom=true,light_level=0,shape=window,top=true]", "create:fluid_tank"); save(dir + "fluids.nbt", 4);
        plate(); put(0, 1, 3, "minecraft:barrel[facing=up,open=false]", "minecraft:barrel"); put(4, 1, 3, "minecraft:chest[facing=north,type=single,waterlogged=false]", "minecraft:chest"); save(dir + "trades.nbt", 3);
        plate(); for (int x = 1; x < 4; x++) for (int z = 1; z < 4; z++) { swap(x, 0, z, "minecraft:farmland[moisture=7]"); put(x, 1, z, "minecraft:wheat[age=7]", null); } put(4, 1, 2, "minecraft:barrel[facing=up,open=false]", "minecraft:barrel"); save(dir + "fields.nbt", 3);
        plate(); put(0, 1, 2, "minecraft:barrel[facing=up,open=false]", "minecraft:barrel"); put(4, 1, 2, "create:blaze_burner[blaze=smouldering]", "create:blaze_heater"); put(4, 2, 2, "create:basin[facing=down]", "create:basin"); save(dir + "stoking.nbt", 3);
        plate(); put(1, 1, 1, "create:stock_ticker[facing=north]", "create:stock_ticker"); put(1, 1, 2, "create:red_seat[waterlogged=false]", null); for (int z = 0; z < 5; z++) put(3, 1, z, "create:track[shape=zo,turn=false,waterlogged=false]", null);
        put(3, 2, 2, "create:small_bogey[axis=z,waterlogged=false]", "create:bogey"); put(3, 2, 3, "create:railway_casing", null); put(3, 3, 2, "create:controls[facing=south,open=false,virtual=false,waterlogged=false]", null); put(3, 3, 3, "create:red_seat[waterlogged=false]", null); save(dir + "seats.nbt", 5);
        plate(); put(2, 1, 4, "create_coglings:job_board[facing=north,cards=0]", "create_coglings:job_board"); put(4, 1, 1, "minecraft:spruce_planks", null); put(4, 2, 1, "minecraft:spruce_planks", null); put(3, 2, 1, "create_coglings:card_rack[facing=west,card_0=false,card_1=false,card_2=false,card_3=false,card_4=false,card_5=false,card_6=false,card_7=false]", "create_coglings:card_rack"); save(dir + "board.nbt", 4);
        plate(); put(2, 1, 4, "create_coglings:cubby[facing=north,occupied=false]", "create_coglings:cubby"); save(dir + "cubby.nbt", 3);
        plate(); put(4, 1, 1, "minecraft:barrel[facing=up,open=false]", "minecraft:barrel"); /* a Ponder scene ignores blocks above the highest one in its file: the finished top row, shown only once it is built */ for (int x = 1; x <= 3; x++) put(x, 4, 4, "minecraft:bricks", null); save(dir + "builder.nbt", 5);
        plate(); put(0, 3, 2, "create:chain_conveyor", "create:chain_conveyor"); put(4, 3, 2, "create:chain_conveyor", "create:chain_conveyor"); put(4, 1, 4, "minecraft:barrel[facing=up,open=false]", "minecraft:barrel"); save(dir + "rides.nbt", 5);
        System.out.println("scenes written"); }
}
