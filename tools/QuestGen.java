import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Writes the chapter for FTB Quests: src/main/resources/data/create_coglings/ftbquests. Run: java tools/QuestGen.java <project>
 * The id of a quest comes from its key, and players' progress hangs on it: never change a key, write over the texts instead.
 * A quest asks for an item, for one of our advancements (advancement/job/* are there for this) or only for a tick.
 */
public class QuestGen {
    static final StringBuilder quests = new StringBuilder();
    static final Map<String, Object> words = new TreeMap<>();
    static final Set<String> keys = new HashSet<>();
    static final Map<String, String> ids = new HashMap<>();
    static String root;

    /** 16 hex digits that start with 4C06, so that they stay positive and apart from everybody else's. */
    static String id(String of) {
        long h = 0xcbf29ce484222325L;
        for (char c : of.toCharArray()) h = (h ^ c) * 0x100000001b3L;
        String id = String.format("4C06%012X", (h ^ h >>> 48) & 0xFFFFFFFFFFFFL);
        if (!of.equals(ids.getOrDefault(id, of))) throw new IllegalStateException("same id for " + of + " and " + ids.get(id));
        ids.put(id, of);
        return id;
    }
    static String q(String s) { return '"' + s.replace("\\", "\\\\").replace("\"", "\\\"") + '"'; }
    static String item(String id) { return "{ count: 1, id: " + q(id) + " }"; }
    static void exists(String path) { if (!Files.exists(Path.of(root, "src/main/resources", path))) throw new IllegalStateException("there is no " + path); }

    static class Quest {
        final String key; final double x, y; String shape = "", icon = "", size = ""; boolean optional;
        final List<String> after = new ArrayList<>(), tasks = new ArrayList<>(), rewards = new ArrayList<>(), needs = new ArrayList<>();
        Quest(String key, double x, double y, String title, String subtitle, String... text) {
            this.key = key; this.x = x; this.y = y;
            String k = "quest." + id(key) + ".";
            words.put(k + "title", title); words.put(k + "quest_subtitle", subtitle); words.put(k + "quest_desc", List.of(text));
        }
        Quest after(String... keys) { for (String k : keys) { if (!QuestGen.keys.contains(k)) throw new IllegalStateException(key + " comes after " + k + ", which is not there yet"); after.add(k); } return this; }
        Quest shape(String shape, double size) { this.shape = shape; this.size = size + "d"; return this; }
        Quest icon(String item) { icon = item; return this; }
        Quest optional() { optional = true; return this; }
        /** Only if one of these mods is there. No quest without that need may come after it. */
        Quest needs(String... mods) { needs.addAll(List.of(mods)); return this; }
        private String task(String type) { return "{ id: " + q(id(key + "/task" + tasks.size())) + ", type: " + q(type); }
        private void name(String title) { words.put("task." + id(key + "/task" + tasks.size()) + ".title", title); }
        Quest have(String item) { if (item.startsWith("create_coglings:")) exists("assets/create_coglings/models/item/" + item.substring(16) + ".json"); tasks.add(task("item") + ", item: " + item(item) + ", count: 1L }"); return this; }
        Quest deed(String advancement, String title) { exists("data/create_coglings/advancement/" + advancement + ".json"); name(title); tasks.add(task("advancement") + ", advancement: " + q("create_coglings:" + advancement) + ", criterion: \"\" }"); return this; }
        Quest tick(String title) { name(title); tasks.add(task("checkmark") + " }"); return this; }
        Quest xp(int n) { rewards.add("{ id: " + q(id(key + "/reward" + rewards.size())) + ", type: \"xp\", xp: " + n + " }"); return this; }
        Quest gift(String item, int n) { rewards.add("{ id: " + q(id(key + "/reward" + rewards.size())) + ", type: \"item\", item: " + item(item) + ", count: " + n + " }"); return this; }
        void add() {
            if (!keys.add(key)) throw new IllegalStateException("two quests with the key " + key);
            StringBuilder s = new StringBuilder("\t\t{\n");
            if (!needs.isEmpty()) s.append("\t\t\tcreate_coglings_needs: [").append(String.join(", ", needs.stream().map(QuestGen::q).toList())).append("],\n");
            if (!after.isEmpty()) s.append("\t\t\tdependencies: [").append(String.join(", ", after.stream().map(k -> q(id(k))).toList())).append("],\n");
            if (!icon.isEmpty()) s.append("\t\t\ticon: ").append(item(icon)).append(",\n");
            s.append("\t\t\tid: ").append(q(id(key))).append(",\n");
            if (optional) s.append("\t\t\toptional: true,\n");
            if (!shape.isEmpty()) s.append("\t\t\tshape: ").append(q(shape)).append(",\n\t\t\tsize: ").append(size).append(",\n");
            s.append("\t\t\ttasks: [").append(String.join(", ", tasks)).append("],\n\t\t\trewards: [").append(String.join(", ", rewards)).append("],\n");
            s.append("\t\t\tx: ").append(x).append("d,\n\t\t\ty: ").append(y).append("d\n\t\t}");
            quests.append(quests.isEmpty() ? "" : ",\n").append(s);
        }
    }
    static Quest quest(String key, double x, double y, String title, String subtitle, String... text) { return new Quest(key, x, y, title, subtitle, text); }

    public static void main(String[] a) throws IOException {
        root = a[0];
        // ---- the first hour
        quest("cogling", 0, 0, "Wind-Up Workforce", "Build your first Cogling.",
            "Coglings are small brass workers that run on a spring. Place one on the ground, then hold right-click on it with an empty hand to wind it up.",
            "", "Hold W over a Cogling or a Punch Card to Ponder it: there are scenes for nearly everything in this chapter. Engineer's Goggles show what a Cogling is doing, and what keeps it from its work.")
            .icon("create_coglings:cogling").shape("gear", 2).deed("root", "Build a Cogling").gift("create:andesite_alloy", 8).xp(50).add();
        quest("punch_card", 0, 2, "Clocking In", "A Punch Card tells a Cogling what to do.",
            "Right-click the air with the card to choose a job. Right-click blocks to mark them. Then right-click the Cogling with the card.",
            "", "The card stays with you, so one card can brief a whole crew. Sneak and right-click a Cogling with an empty hand to take its job away again.")
            .after("cogling").shape("square", 1.5).have("create_coglings:punch_card").gift("create_coglings:punch_card", 2).xp(50).add();
        quest("goggles", 1.25, 1, "See What They See", "Marks through goggles.",
            "Put on Engineer's Goggles and look at a Cogling. The places it works at light up, and you can read how it is doing.")
            .after("punch_card").optional().have("create:goggles").xp(25).add();
        quest("winding_dock", -2.5, 0, "Union Break Room", "So nobody has to turn keys any more.",
            "A Winding Dock winds Coglings all by itself. Drive it with a shaft from behind, or put furnace fuel in it. Coglings go there on their own when their spring runs low, from up to 32 blocks away.")
            .after("cogling").shape("square", 1.5).have("create_coglings:winding_dock").gift("minecraft:coal", 16).xp(50).add();

        // ---- jobs
        quest("haul", -6, 4, "Fetch and Carry", "The Haul job.",
            "Mark a chest once to take from it, and another one twice to deliver there. A Cogling carries 16 items per trip.",
            "", "A filter on the card makes it carry only what you want.")
            .after("punch_card").icon("minecraft:chest").deed("job/haul", "Have a Cogling deliver something").gift("minecraft:chest", 4).xp(50).add();
        quest("amounts", -8, 3.5, "Just Enough", "How much to bring, how much to leave.",
            "Hold a Haul card, sneak and turn the mouse wheel over a mark. On an orange mark, the number is how many of each item to keep there. On a blue one, it is how many to leave behind.")
            .after("haul").optional().icon("minecraft:bundle").tick("Set an amount on a Haul card").xp(25).add();
        quest("sorting", -8.5, 4.75, "Everything in Its Place", "Let them sort your chests.",
            "Press the small drawer button on a Haul or Gather card. Each item then goes to the marked chest that already has some of it, and a new kind of item gets an empty chest.")
            .after("haul").optional().icon("minecraft:barrel").tick("Have a Cogling sort your things").xp(25).add();
        quest("crank", -3, 4, "Round and Round", "The Crank job.",
            "Mark a Hand Crank, and a Cogling turns it: 512 SU at 32 RPM, twice what you can do. It has to be wound in return, so give it a Winding Dock nearby.",
            "", "To drive more machines, gear the shaft down. Two Coglings can take turns at one crank.")
            .after("punch_card").icon("create:hand_crank").deed("job/crank", "Have a Cogling turn a Hand Crank").gift("create:cogwheel", 4).xp(50).add();
        quest("harvest", -1, 4, "Green Brass Thumb", "The Harvest job.",
            "Mark a spot in your field and a chest for the harvest. The Cogling cuts what is ripe around the mark and plants it again.")
            .after("punch_card").icon("minecraft:wheat").deed("job/harvest", "Have a Cogling harvest a plant").gift("minecraft:bone_meal", 16).xp(50).add();
        quest("gather", 1, 4, "Finders Keepers", "The Gather job.",
            "A Cogling picks up everything that lies around a mark and puts it into the chest you marked. Good below a mob farm, or wherever things get dropped.")
            .after("punch_card").icon("minecraft:hopper").deed("job/gather", "Have a Cogling pick something up").xp(75).add();
        quest("corners", 2, 5, "From Corner to Corner", "An area that fits.",
            "Press the small square button on a Harvest, Gather or Herd card, then mark two opposite corners. The Cogling works on exactly what lies between them, however long and narrow.")
            .after("gather").optional().icon("minecraft:oak_fence").tick("Mark an area by its corners").xp(25).add();
        quest("operate", 3, 4, "Show, Don't Tell", "The Operate job.",
            "Set a lever, valve or number box the way you want it, and click it with an Operate card. Change it and click again, and the card knows a second setting.",
            "", "The Cogling then sets the machine for you: on a timer, on a redstone signal, or step by step.")
            .after("punch_card").icon("create:analog_lever").deed("taught", "Have a Cogling set a machine the way you showed it").gift("create:andesite_alloy", 8).xp(75).add();
        quest("herd", 5, 4, "Clockwork Shepherd", "The Herd job.",
            "Mark the pen, a chest with feed once and a chest for wool twice. It breeds your animals up to the number on the card. Hand it Shears and it shears as well.")
            .after("punch_card").icon("minecraft:shears").deed("herder", "Have a Cogling breed two animals").gift("minecraft:wheat", 16).xp(75).add();
        quest("beekeeper", 7, 5.5, "Bee Kind", "Honey without stings.",
            "A herder looks after full hives around its mark as well. It bottles the honey if there are glass bottles in a chest marked to take from, or cuts the combs with its Shears. The bees stay calm, even without a campfire.")
            .after("herd").icon("minecraft:honeycomb").deed("beekeeper", "Have a Cogling empty a full hive").gift("minecraft:glass_bottle", 8).xp(75).add();
        quest("fish", 7, 4, "Gone Fishing", "The Fish job.",
            "Hand a Cogling a fishing rod, mark a block by open water and a chest for the catch. It lands about one bite in three, and never gets bored.")
            .after("punch_card").icon("minecraft:fishing_rod").deed("fisher", "Have a Cogling land a fish").xp(75).add();
        quest("duty_roster", 2.5, 2, "Something on the Side", "A second job for spare time.",
            "With a Duty Roster built in, a Cogling takes a second card. Press the small card button on a Punch Card to make it a spare-time card. It turns to that whenever there is nothing to do on the first.")
            .after("punch_card").optional().have("create_coglings:duty_roster").xp(75).add();

        // ---- upgrades for the jobs, each below its own
        quest("cargo_frame", -7, 5.5, "Heavy Lifting", "64 items per trip instead of 16.",
            "Right-click a Cogling with an upgrade to build it in. There is room for three. Shears take the last one off again and give it back.")
            .after("haul").have("create_coglings:cargo_frame").xp(75).add();
        quest("tank_pack", -5, 5.5, "Liquid Assets", "Hauling fluids.",
            "With a Tank Pack, a Cogling carries up to 12 buckets of one fluid at a time. Mark tanks on the card just like chests.")
            .after("haul").have("create_coglings:tank_pack").xp(75).add();
        quest("crank_speedometer", -3, 5.5, "Overtime", "Cranking at up to 64 RPM.",
            "A slider on the card sets the speed. Twice the speed makes twice the SU and uses up the spring twice as fast, so a Precision Mainspring goes well with it.")
            .after("crank").have("create_coglings:crank_speedometer").xp(75).add();
        quest("farsight_lens", -1.75, 5.5, "Long Sighted", "Work up to 96 blocks away.",
            "Twice the range for work, and for finding a dock. Made for large farms.")
            .after("harvest").have("create_coglings:farsight_lens").xp(75).add();
        quest("sealed_joints", -0.25, 5.5, "Clockwork Duck", "Coglings that can swim.",
            "Without Sealed Joints a Cogling sinks and walks along the bottom. With them it swims as fast as it walks: for kelp farms, ponds, and chests under water.")
            .after("harvest").icon("create_coglings:sealed_joints").deed("swim", "Watch a Cogling go for a swim").gift("minecraft:dried_kelp", 16).xp(75).add();
        quest("quickstep_gears", 1, 5.5, "Quick March", "Walks half as fast again.",
            "Each second of walking costs 25% more winding, but it gets so much further that every block is cheaper.")
            .after("gather").have("create_coglings:quickstep_gears").xp(75).add();
        quest("lookout", 3, 5.5, "Crow's Nest", "Work on a signal.",
            "Sneak and right-click a redstone source or a gauge with the card. The Cogling then only works while it is on. Sneak-click it again for the opposite.",
            "", "Nearly every job can have such a lookout.")
            .after("operate").icon("minecraft:spyglass").deed("lookout", "Give a Cogling something to keep an eye on").gift("minecraft:redstone", 16).xp(75).add();

        // ---- guards
        quest("brass_plating", 9, 4, "Dressed for Trouble", "Armor for a guard.",
            "Six more hearts and 5 more armor. A Cogling needs Brass Plating before it takes a Guard card.")
            .after("punch_card").have("create_coglings:brass_plating").xp(75).add();
        quest("guard", 9, 5.5, "Night Watch", "The Guard job.",
            "Mark the place to watch and hand the guard a sword or an axe. One with a sword beat four zombies at once every time we tried. It patches itself up with andesite alloy from a marked chest.")
            .after("brass_plating").icon("minecraft:iron_sword").deed("guard", "Have a Cogling defeat a monster").gift("create:andesite_alloy", 16).xp(100).add();
        quest("signal_whistle", 9, 7, "All Hands!", "Call for help.",
            "A Cogling with a Signal Whistle blows it when a monster comes close, and up to three guards within 32 blocks come running. It also calls a mechanic when it has run down.",
            "", "In your own hand the whistle works like a bell: right-click for a break, and again to go back to work.")
            .after("guard").icon("create_coglings:signal_whistle").deed("whistle", "Have a Cogling call for help").xp(100).add();

        // ---- springs and mechanics
        quest("mainspring", -5, -1, "Double Shift", "Twice the winding.",
            "A Precision Mainspring holds twice as much, so a Cogling stays at work twice as long.")
            .after("winding_dock").have("create_coglings:precision_mainspring").xp(100).add();
        quest("specialist", -7, -1, "Specialist", "Fill every slot of one Cogling.",
            "Three upgrades fit into a Cogling. Good pairs: Speedometer and Mainspring for a cranker, Cargo Frame and Quickstep Gears for a carrier, Farsight Lens and Quickstep Gears for a big farm.")
            .after("mainspring").shape("hexagon", 1.5).icon("create_coglings:cogling").deed("specialist", "Fill every upgrade slot of a Cogling").gift("create:brass_ingot", 4).xp(150).add();
        quest("maintain", -5, 1, "Turn the Key for a Friend", "The Maintenance job.",
            "A mechanic winds Coglings that ran down around its mark, and repairs damaged ones with andesite alloy from a marked chest. It puts out fires, too.")
            .after("winding_dock").icon("create:wrench").deed("job/maintain", "Have a Cogling help another, or mend something").gift("create:andesite_alloy", 8).xp(75).add();
        quest("lamplighter", -5.75, 2.75, "Lights Out? Lights On!", "Torches in dark corners.",
            "Put torches in a mechanic's chest marked to take from. Wherever the floor around its mark is dark enough for monsters, it puts one.")
            .after("maintain").icon("minecraft:torch").deed("lamplighter", "Have a Cogling light a dark corner").gift("minecraft:torch", 16).xp(75).add();
        quest("winding_pack", -7, 0.5, "Delivery Service", "Winding that comes to the crew.",
            "Built into a mechanic, the Winding Pack is filled at a dock and winds the others where they stand. Crankers no longer have to leave the crank.")
            .after("maintain").have("create_coglings:battery_pack").xp(100).add();
        quest("builder", -7, 2, "Good as New", "Rebuild what was blown up.",
            "A mechanic remembers what Creepers, fire and other monsters destroy around its mark, and puts it back block by block from marked chests. What your own TNT breaks stays broken.")
            .after("maintain").icon("minecraft:bricks").deed("builder", "Have a Cogling put back a block that was destroyed").xp(100).add();
        quest("architect", -9, 2, "To the Letter", "Build from a Schematic.",
            "Put a Schematic in its place, then hand it to a mechanic by right-clicking. It builds block by block from the chests marked to take from, and needs no gunpowder. Hold out a Clipboard, and it writes down what is still missing.",
            "", "Put Scaffolding in its chests for tall buildings. It climbs up on it and takes it down again.")
            .after("builder").icon("create:schematic").deed("architect", "Have a Cogling finish a building").gift("minecraft:scaffolding", 16).xp(100).add();

        // ---- a crew with character
        quest("looks", 2.5, 0, "Dressed for Work", "Names, looks, hats and colours.",
            "Right-click a Cogling with a Brush to choose one of 16 looks or build your own from heads, torsos, legs and arms. Put a hat on it and give it a name there too. No name tag needed. Dye repaints it.",
            "", "They all work the same, so choose the one you like.")
            .after("cogling").optional().icon("minecraft:brush").tick("Give a Cogling a look of its own").gift("minecraft:orange_dye", 4).xp(25).add();
        quest("roll_call", 5, 1, "All Present", "Line up and report.",
            "Ring a Bell to send your Coglings on a break, and again to send them back to work. Sneak while you ring it with empty hands, and they line up in front of you and report what is wrong.")
            .after("looks").icon("minecraft:bell").deed("roll_call", "Have three Coglings line up and report").xp(75).add();
        quest("jukebox", 5, -1, "Music to Work By", "A Pocket Jukebox and a record.",
            "Build a Pocket Jukebox into a Cogling and hand it any music disc. It plays while it works, and your Coglings around it walk a little faster and use less winding.",
            "", "Right-click with a Blank Record to press a tune onto it. Five of them are the Coglings' own.")
            .after("looks").have("create_coglings:pocket_jukebox").have("create_coglings:blank_record").xp(75).add();
        quest("music", 7, -1, "Whistle While They Work", "Play a record to a crew.",
            "Three Coglings or more should be working close by.")
            .after("jukebox").icon("minecraft:music_disc_cat").deed("music", "Play a record to a crew of three or more").xp(100).add();
        quest("pin", 7, 1, "Long Service", "A first service pin.",
            "Each Cogling counts what it has done, and wears pins of iron, gold and diamond for it. Sneak while you look at it with Engineer's Goggles to read its record. The first pin for hauling takes 1,000 items.")
            .after("roll_call").shape("hexagon", 1.5).icon("create:goggles").deed("pin", "Have a Cogling earn its first service pin").gift("create:brass_ingot", 4).xp(150).add();

        // ---- going places
        quest("route", 5, 5.5, "Next Stop", "The Route job.",
            "Press record on a Route card, go along the way once and add stops. Mark chests by the stops: once to load there, twice to unload. The Cogling then walks its round with the cargo in its arms.",
            "", "With Automobility it can drive the way in a car, and on ships of Create: Aeronautics it takes the controls.")
            .after("operate").icon("minecraft:compass").deed("route", "Have a Cogling reach the next stop on its route").xp(100).add();
        quest("brass_pole", 1, 7, "Going Down", "Ladders, scaffolding and the Brass Pole.",
            "Coglings climb wherever their way leads over a ladder or scaffolding. A Brass Pole stands free through a hole in the floor, and they slide down it faster than they come down a ladder. Let it reach one block above the upper floor.")
            .after("quickstep_gears").have("create_coglings:brass_pole").xp(75).add();

        // ---- big crews
        quest("job_board", -2.5, 2, "Help Wanted", "Work for whoever is free.",
            "Pin up to six Punch Cards to a Job Board. Any of your Coglings within 24 blocks that has no job takes one by itself. If you lose that Cogling, the next free one takes over.",
            "", "Right-click the board with an empty hand to set how many hands each card asks for.")
            .after("punch_card").icon("create_coglings:job_board").deed("job_board", "Have a Cogling take a card from a Job Board").gift("create_coglings:punch_card", 4).xp(75).add();
        quest("crew_ledger", -4.25, 2, "Everyone Accounted For", "A book about your crew.",
            "The Crew Ledger lists every Cogling you own: what it does, how far its spring is wound and where it is. Those that need you come first. Click a line, and that Cogling glows through walls for a while.")
            .after("job_board").have("create_coglings:crew_ledger").xp(75).add();

        // ---- extras
        quest("forester", -1, 7, "Timber!", "Felling trees.",
            "Hand a Cogling with a Harvest card an axe, and it fells whole trees around its mark, brings the wood to its chest and plants a sapling where each tree stood.")
            .after("harvest").icon("minecraft:iron_axe").deed("forester", "Have a Cogling fell a tree").gift("minecraft:oak_sapling", 4).xp(75).add();
        quest("digger", -3, 7, "It Grows Back", "Stone without end.",
            "Hand a Cogling with a Harvest card a pickaxe, and mark the block that a cobblestone or basalt generator makes. Each time it is there again, the Cogling digs it out and brings it in.",
            "", "It works for ice, obsidian and budding amethyst, too.")
            .after("forester").icon("minecraft:iron_pickaxe").deed("digger", "Have a Cogling dig out a marked block").xp(75).add();
        quest("headwear", 2.5, -1.5, "Flowerpot Fashion", "Nearly anything can be a hat.",
            "Hand a Cogling a flower, a flower pot, a cake, a lantern or a bucket, and it wears that on its head. Sneak and right-click it with an empty hand to get it back.")
            .after("looks").optional().icon("minecraft:flower_pot").tick("Put something silly on a Cogling's head").xp(25).add();

        // ---- with other mods
        quest("crew", 3, 7, "All Hands on Deck", "A crew for your ship.",
            "All jobs work aboard moving ships. Keep a Winding Dock on board: the marks on the cards are tied to it and move along with the ship.")
            .after("lookout").needs("sable").shape("hexagon", 1.5).icon("minecraft:bell").deed("crew", "Have three Coglings at work on the same ship").xp(150).add();
        quest("grip_soles", 5, 7, "Sea Legs", "Hold on to a tilted deck.",
            "Without Grip Soles a Cogling starts to slide when the deck tilts by about 37 degrees. With them it holds on up to 70.")
            .after("crew").needs("sable").have("create_coglings:grip_soles").xp(75).add();

        String chapter = id("chapter:coglings");
        words.put("chapter." + chapter + ".title", "Create: Coglings");
        words.put("chapter." + chapter + ".chapter_subtitle", List.of("Small wind-up workers, and how to keep them busy."));
        Path out = Path.of(root, "src/main/resources/data/create_coglings/ftbquests");
        Files.createDirectories(out.resolve("chapters")); Files.createDirectories(out.resolve("lang"));
        // a high order_index puts it after the pack's own chapters
        Files.writeString(out.resolve("chapters/create_coglings.snbt"), "{\n\tdefault_hide_dependency_lines: false,\n\tdefault_quest_shape: \"\",\n\tfilename: \"create_coglings\",\n\tgroup: \"\",\n\ticon: " + item("create_coglings:cogling")
            + ",\n\tid: " + q(chapter) + ",\n\timages: [],\n\torder_index: 1000,\n\tquest_links: [],\n\tquests: [\n" + quests + "\n\t]\n}\n");
        StringBuilder s = new StringBuilder("{\n");
        for (var e : words.entrySet()) s.append(s.length() > 2 ? ",\n" : "").append('\t').append(q(e.getKey())).append(": ").append(e.getValue() instanceof List<?> l ? "[" + String.join(", ", l.stream().map(t -> q((String) t)).toList()) + "]" : q((String) e.getValue()));
        Files.writeString(out.resolve("lang/en_us.snbt"), s + "\n}\n");
        System.out.println(keys.size() + " quests");
    }
}
