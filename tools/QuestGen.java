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
        final String key; final double x, y; String shape = "", icon = "", size = ""; boolean optional, shown, apart;
        final List<String> after = new ArrayList<>(), tasks = new ArrayList<>(), rewards = new ArrayList<>(), needs = new ArrayList<>();
        Quest(String key, double x, double y, String title, String subtitle, String... text) {
            this.key = key; this.x = x; this.y = y;
            for (String t : (title + subtitle + String.join("", text)).split("")) if ("&{}".contains(t) && !t.isEmpty()) throw new IllegalStateException(key + ": FTB Quests reads " + t + " as formatting");
            String k = "quest." + id(key) + ".";
            words.put(k + "title", title); words.put(k + "quest_subtitle", subtitle); words.put(k + "quest_desc", List.of(text));
        }
        Quest after(String... keys) { for (String k : keys) { if (!QuestGen.keys.contains(k)) throw new IllegalStateException(key + " comes after " + k + ", which is not there yet"); after.add(k); } return this; }
        Quest shape(String shape, double size) { this.shape = shape; this.size = size + "d"; return this; }
        Quest icon(String item) { icon = item; return this; }
        /** In sight from the start. The others turn up once what they come after is done. */
        Quest shown() { shown = true; return this; }
        Quest optional() { optional = true; return this; }
        /** Far from what it comes after: no line leads there, it would cross half the chapter. */
        Quest apart() { apart = true; return this; }
        /** Only if one of these mods is there. No quest without that need may come after it. */
        Quest needs(String... mods) { needs.addAll(List.of(mods)); return this; }
        private String task(String type) { return "{ id: " + q(id(key + "/task" + tasks.size())) + ", type: " + q(type); }
        private void name(String title) { words.put("task." + id(key + "/task" + tasks.size()) + ".title", title); }
        Quest have(String item) { if (item.startsWith("create_coglings:")) exists("assets/create_coglings/models/item/" + item.substring(16) + ".json"); tasks.add(task("item") + ", item: " + item(item) + ", count: 1L }"); return this; }
        Quest deed(String advancement, String title) { exists("data/create_coglings/advancement/" + advancement + ".json"); name(title); tasks.add(task("advancement") + ", advancement: " + q("create_coglings:" + advancement) + ", criterion: \"\"" + (advancement.contains("/") ? ", icon: " + item(icon) : "") + " }"); return this; } // a hidden one has no picture of its own
        Quest tick(String title) { name(title); tasks.add(task("checkmark") + " }"); return this; }
        Quest xp(int n) { rewards.add("{ id: " + q(id(key + "/reward" + rewards.size())) + ", type: \"xp\", xp: " + n + " }"); return this; }
        Quest gift(String item, int n) { rewards.add("{ id: " + q(id(key + "/reward" + rewards.size())) + ", type: \"item\", item: " + item(item) + ", count: " + n + " }"); return this; }
        void add() {
            if (!keys.add(key)) throw new IllegalStateException("two quests with the key " + key);
            StringBuilder s = new StringBuilder("\t\t{\n");
            if (!needs.isEmpty()) s.append("\t\t\tcreate_coglings_needs: [").append(String.join(", ", needs.stream().map(QuestGen::q).toList())).append("],\n");
            if (!after.isEmpty()) s.append("\t\t\tdependencies: [").append(String.join(", ", after.stream().map(k -> q(id(k))).toList())).append("],\n");
            if (apart) s.append("\t\t\thide_dependency_lines: true,\n");
            if (!shown) s.append("\t\t\thide_until_deps_complete: true,\n");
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
        // The order a new player learns in, the same as in the Handbook: six first steps, then eight kinds of work with a plain trade to open each, then big crews, then looks and fun.
        // Only the first steps are in sight at the start. Everything else turns up once what it comes after is done.

        // ---- first steps, one new thing each, from the top down
        quest("cogling", 0, -6, "Wind-Up Workforce", "Step 1: build a Cogling.",
            "Coglings are small brass workers that run on a spring. Craft one and place it on the ground.",
            "", "You also get a Cogling Handbook. It explains everything in this chapter at more length.", "", "Hold W over a Cogling or a Punch Card to Ponder it, if you would rather watch than read.")
            .shown().icon("create_coglings:cogling").shape("gear", 2).deed("root", "Build a Cogling").gift("create:andesite_alloy", 8).xp(50).add();
        quest("wind", 0, -4.25, "Turn the Key", "Step 2: wind it up.",
            "Hold right-click on your Cogling with an empty hand. The gauge on its chest shows how far it is wound. When the spring has run down, it stops and waits for you.")
            .after("cogling").shown().icon("minecraft:clock").deed("wound", "Wind a Cogling by hand").xp(25).add();
        quest("punch_card", 0, -2.75, "Clocking In", "Step 3: make a Punch Card.",
            "A Punch Card tells a Cogling what to do. A new one makes a Hauler, which is just right for a first job.",
            "", "The card stays with you, so one card can brief a whole crew.")
            .after("wind").shown().shape("square", 1.25).have("create_coglings:punch_card").gift("create_coglings:punch_card", 2).gift("minecraft:chest", 2).xp(50).add();
        quest("haul", 0, -1.25, "Fetch and Carry", "Step 4: the first job.",
            "Put two chests down. With the card, right-click the one to take from, then the one to deliver to. Blue is where things come from, orange is where they go. Another click on a mark changes it.",
            "", "Then right-click the Cogling with the card, and it sets off. To take its job away again, sneak and right-click it with an empty hand.")
            .after("punch_card").shown().icon("minecraft:chest").deed("first_job", "Have a Cogling do its first work").gift("minecraft:bread", 4).xp(50).add();
        quest("lost", 2.25, -6, "Lost and Found", "No brass yet?",
            "About half of all abandoned mineshafts have a Cogling sitting in them, run down and dented, with a lantern beside it. Right-click it, and it is yours, along with the Punch Card it still had.",
            "", "Finding one is pure luck, and only happens in new parts of your world. You don't need it to go on.")
            .shown().optional().icon("minecraft:lantern").deed("lost_and_found", "Find a Cogling somebody left behind").gift("create:andesite_alloy", 8).xp(75).add();
        quest("party", -1.5, -1.25, "Come Along!", "Take up to four Coglings with you.",
            "Hold a Lead out to a Cogling, and it follows you. Hold it out again, and it stays. Turn the key of one, and the others close by line up and are wound along with it.",
            "", "Later on, a Guard looks after you on the way, and a Mechanic looks after the party.")
            .after("haul").optional().icon("minecraft:lead").deed("porter", "Have a Cogling come along with you").gift("minecraft:lead", 1).xp(50).add();
        quest("goggles", 1.5, -1.25, "See What They See", "Step 5: if something looks wrong.",
            "Right-click a Cogling with an empty hand, and it tells you what keeps it from its work. With Engineer's Goggles on, a look is enough, and the places it works at light up.")
            .after("haul").optional().have("create:goggles").xp(25).add();
        quest("winding_dock", 0, 0.25, "Union Break Room", "Step 6: no more turning keys.",
            "A Winding Dock winds Coglings all by itself. Put coal or any other furnace fuel in it, that is all it needs. Coglings within 32 blocks go there on their own when their spring runs low.",
            "", "Now pick any trade you like from below, in any order. For a new one, right-click the air with a Punch Card and choose first a group, then a hat. Then mark the blocks. Choose first: another kind of work wipes the marks.")
            .after("haul").shown().shape("square", 1.25).have("create_coglings:winding_dock").gift("minecraft:coal", 16).gift("create_coglings:punch_card", 2).xp(50).add();

        // ---- deliver
        quest("cargo_frame", -9, 3, "Deliver: Heavy Lifting", "64 items per trip instead of 16.",
            "A Cargo Frame is an upgrade for your Hauler. Right-click a Cogling with an upgrade to build it in. There is room for three, and equipment such as Brass Plating has a slot of its own. Shears take the last one off again.")
            .after("winding_dock").have("create_coglings:cargo_frame").xp(75).add();
        quest("porter", -10.25, 3, "Carry That for You?", "The Porter comes along with you.",
            "Hold a Lead out to a Cogling with a Cargo Frame, and it follows you. Hand it things with a right-click, up to four stacks, and sneak-click it with an empty hand to get them back. When your pockets are full, it picks up the rest.",
            "", "Hold out the Lead once more to send it off duty.")
            .after("cargo_frame").icon("minecraft:bundle").deed("job/carry", "Hand a Cogling something to carry for you").xp(75).add();
        quest("amounts", -10, 4.5, "Just Enough", "How much to bring, how much to leave.",
            "Hold a Hauler card, sneak and turn the mouse wheel over a mark. On an orange mark, the number is how many of each item to keep there. On a blue one, it is how many to leave behind.")
            .after("cargo_frame").optional().icon("minecraft:paper").tick("Set an amount on a Hauler card").xp(25).add();
        quest("tank_pack", -9, 4.5, "Liquid Assets", "Hauling fluids.",
            "With a Tank Pack, a Cogling carries up to 12 buckets of one fluid at a time. Mark tanks on the card just like chests.")
            .after("cargo_frame").have("create_coglings:tank_pack").xp(75).add();
        quest("sorting", -8, 4.5, "Everything in Its Place", "Let them sort your chests.",
            "Open the three dots on a Hauler or Sweeper card and tick \"Sort things\". Each item then goes to the marked chest that already has some of it, and a new kind of item gets an empty chest.")
            .after("cargo_frame").optional().icon("minecraft:barrel").tick("Have a Cogling sort your things").xp(25).add();
        quest("order_pad", -8, 6, "One of Those, Please", "Your storage in your pocket.",
            "Right-click a Stock Link or Stock Ticker with an Order Pad to link the two. After that, a right-click in the air shows what is in stock, wherever you are, and you can order from it.")
            .after("sorting").have("create_coglings:order_pad").xp(75).add();
        quest("postman", -8, 7.5, "Special Delivery", "The Postie brings your order.",
            "Choose Postie on a card, and mark the Packager of your storage in blue. It brings each package to the player whose name is on it, if they are within 48 blocks.")
            .after("order_pad").icon("create:cardboard_package_12x12").deed("postman", "Have a Cogling bring a package").xp(100).add();
        quest("crafting_kit", -8, 9, "Made to Order", "Order what isn't there yet.",
            "Build a Crafting Kit into a Cogling. Choose Crafter on its card, mark the Packager and then a crafting table, a furnace or a press with a Depot below it. The Craft tab of your Order Pad shows what it can make from your stock.")
            .after("postman").icon("create_coglings:crafting_kit").deed("job/craft", "Have a Cogling make something you ordered").xp(100).add();

        // ---- farm
        quest("harvest", -5.9, 3, "Farm: Green Brass Thumb", "Farm, then Farmer, on the card.",
            "Mark a spot in your field and a chest. The Farmer cuts what is ripe around the mark, plants it again and brings the harvest to the chest.")
            .after("winding_dock").icon("minecraft:wheat").deed("job/harvest", "Have a Cogling harvest a plant").gift("minecraft:bone_meal", 16).xp(50).add();
        quest("corners", -7.1, 3, "From Corner to Corner", "An area that fits.",
            "Open the three dots on a Farmer, Sweeper or Herder card and tick \"Area between two marks\", then mark two opposite corners. The Cogling works on exactly what lies between them, however long and narrow.")
            .after("harvest").optional().icon("minecraft:oak_fence").tick("Mark an area by its corners").xp(25).add();
        quest("forester", -6.9, 4.5, "Timber!", "The Forester fells trees.",
            "Hand a Cogling with a Farmer card an axe, and it becomes a Forester: it fells whole trees around its mark, brings the wood to its chest and plants a sapling where each tree stood.")
            .after("harvest").icon("minecraft:iron_axe").deed("forester", "Have a Cogling fell a tree").gift("minecraft:oak_sapling", 4).xp(75).add();
        quest("farsight_lens", -6.9, 6, "Long Sighted", "Work up to 96 blocks away.",
            "The Farsight Lens doubles the range for work, and for finding a dock. Made for large farms.")
            .after("forester").have("create_coglings:farsight_lens").xp(75).add();
        quest("herd", -5.9, 4.5, "Clockwork Shepherd", "Farm, then Herder, on the card.",
            "Mark the pen, a chest with feed in blue and a chest for wool in orange. The Herder breeds your animals up to the number on the card. Hand it Shears and it shears as well.")
            .after("harvest").icon("minecraft:shears").deed("herder", "Have a Cogling breed two animals").gift("minecraft:wheat", 16).xp(75).add();
        quest("beekeeper", -5.9, 6, "Bee Kind", "Honey without stings.",
            "A Herder looks after full hives around its mark as well. It bottles the honey if there are glass bottles in a blue chest, or cuts the combs with its Shears. The bees stay calm, even without a campfire.")
            .after("herd").icon("minecraft:honeycomb").deed("beekeeper", "Have a Cogling empty a full hive").gift("minecraft:glass_bottle", 8).xp(75).add();
        quest("wrangler", -4.7, 3, "Home on the Range", "Farm, then Wrangler, on the card.",
            "Mark a block in the middle of a pen, and set the size of the pen on the card. Animals that get out are walked home on a rope, one by one. The Wrangler shuts the gate behind them, too.",
            "", "It only knows animals that were in the pen within the last day, so let it settle in first.")
            .after("harvest").icon("minecraft:hay_block").deed("job/wrangler", "Have a Cogling bring a stray animal home").gift("minecraft:oak_fence", 8).xp(75).add();
        quest("fish", -4.9, 4.5, "Gone Fishing", "Farm, then Angler, on the card.",
            "Hand a Cogling a fishing rod, mark a block by open water and a chest for the catch. It lands about one bite in three, and never gets bored.")
            .after("harvest").icon("minecraft:fishing_rod").deed("fisher", "Have a Cogling land a fish").xp(75).add();

        // ---- under water, for whoever comes that far
        quest("sealed_joints", -4.9, 6, "Clockwork Duck", "Coglings that can swim.",
            "Without Sealed Joints a Cogling sinks and walks along the bottom. With them it swims as fast as it walks, and can take on work under water.")
            .after("fish").icon("create_coglings:sealed_joints").deed("swim", "Watch a Cogling go for a swim").gift("minecraft:dried_kelp", 16).xp(75).add();
        quest("reef", -6.4, 7.5, "Coral Fixation", "The Reefkeeper tends coral.",
            "Hand a swimmer with a Reefkeeper card an axe or a pickaxe with Silk Touch, and mark a reef. It only cuts where enough coral stands. With bone meal in its chest it grows new coral in a warm ocean.")
            .after("sealed_joints").icon("minecraft:tube_coral").deed("reef", "Have a Cogling tend a reef").gift("minecraft:bone_meal", 16).xp(75).add();
        quest("squid", -5.4, 7.5, "Tickled Ink", "Ink without harm.",
            "A Herder that can swim tickles the squid around its mark. Each lets go of an ink sac and swims off unhurt. Give it a chest in orange to put the ink in.")
            .after("sealed_joints").icon("minecraft:ink_sac").deed("job/tickle", "Have a Cogling tickle a squid").xp(75).add();
        quest("air", -4.4, 7.5, "A Breath of Fresh Air", "Air for divers.",
            "Stand a Backtank in the area of a Mechanic that can swim. It brings air to players who are running out of breath, and tops up the Backtank on your back.")
            .after("sealed_joints").icon("create:copper_backtank").deed("job/air", "Have a Cogling bring a diver air").xp(75).add();
        quest("dry", -3.4, 7.5, "Mop-Up Crew", "The Mopper dries flooded rooms.",
            "Hand a Mechanic that can swim a Sponge, which it wears on its head. Mark the floor of a flooded room with no way out for the water, and it soaks the room dry.")
            .after("sealed_joints").icon("minecraft:sponge").deed("job/dry", "Have a Cogling soak up water").xp(75).add();

        // ---- machines
        quest("crank", -3, 3, "Machines: Round and Round", "Machines, then Cranker, on the card.",
            "Mark a Hand Crank, and a Cogling turns it: 512 SU at 32 RPM, twice what you can do. It uses up its spring for that, so have a Winding Dock nearby.",
            "", "To drive more machines, gear the shaft down.")
            .after("winding_dock").icon("create:hand_crank").deed("job/crank", "Have a Cogling turn a Hand Crank").gift("create:cogwheel", 4).xp(50).add();
        quest("stoker", -2, 3, "Feed the Fire", "Machines, then Stoker, on the card.",
            "Mark a chest with coal or other fuel in blue, and what burns it in orange: furnaces, Blaze Burners, boilers or Winding Docks. The Stoker brings more whenever there is room, and never wastes any.")
            .after("crank").icon("create:blaze_burner").deed("job/stoker", "Have a Cogling bring fuel to a fire").gift("minecraft:coal", 16).xp(75).add();
        quest("crank_speedometer", -3.5, 4.5, "Overtime", "Cranking at up to 64 RPM.",
            "A Crank Speedometer adds a slider for the speed to the card. Twice the speed makes twice the SU and uses up the spring twice as fast.")
            .after("crank").have("create_coglings:crank_speedometer").xp(75).add();
        quest("mainspring", -3.5, 6, "Double Shift", "Twice the winding.",
            "A Precision Mainspring holds twice as much, so a Cogling stays at work twice as long.")
            .after("crank_speedometer").have("create_coglings:precision_mainspring").xp(100).add();
        quest("operate", -2.5, 4.5, "Show, Don't Tell", "Machines, then Operator, on the card.",
            "Set a lever, valve or number box the way you want it, and click it with the card. Change it and click again, and the card knows a second setting.",
            "", "The Operator then sets the machine for you: on a timer, on a redstone signal, or step by step.")
            .after("crank").icon("create:analog_lever").deed("taught", "Have a Cogling set a machine the way you showed it").gift("create:andesite_alloy", 8).xp(75).add();
        quest("lookout", -2.5, 6, "Crow's Nest", "Work on a signal.",
            "Sneak and right-click a redstone source or a gauge with the card. The Cogling then only works while it is on. Sneak-click it again for the opposite.",
            "", "Nearly every job can have such a lookout.")
            .after("operate").icon("minecraft:spyglass").deed("lookout", "Give a Cogling something to keep an eye on").gift("minecraft:redstone", 16).xp(75).add();
        quest("specialist", -2, 7.75, "Specialist", "Build three upgrades into one Cogling.",
            "Three upgrades fit into a Cogling, and one piece of equipment besides. Good pairs: Speedometer and Mainspring for a Cranker, Cargo Frame and Quickstep Gears for a Hauler, Farsight Lens and Quickstep Gears for a big farm.")
            .after("mainspring").shape("hexagon", 1.5).icon("create_coglings:cogling").deed("specialist", "Build three upgrades into one Cogling").gift("create:brass_ingot", 4).xp(150).add();

        // ---- upkeep
        quest("gather", 0, 3, "Upkeep: Finders Keepers", "Upkeep, then Sweeper, on the card.",
            "The Sweeper picks up everything that lies around a mark and puts it into the chest you marked. Good below a mob farm, or wherever things get dropped.")
            .after("winding_dock").icon("minecraft:hopper").deed("job/gather", "Have a Cogling pick something up").xp(75).add();
        quest("gardener", -1.1, 3, "Neat and Tidy", "Upkeep, then Gardener, on the card.",
            "Mark the middle of your grounds, and a blue chest with flowers and plant scraps. The Gardener sweeps snow off paths, mends trampled fields and replants flowers that were picked. With a Composter in its area it makes bone meal, too.")
            .after("gather").icon("minecraft:composter").deed("job/gardener", "Have a Cogling tidy the grounds").gift("minecraft:poppy", 8).xp(75).add();
        quest("polisher", 1.1, 3, "Rise and Shine", "Upkeep, then Polisher, on the card.",
            "Mark the middle of an area with copper in it, and a blue chest with honeycomb. The Polisher scrapes old copper clean and waxes it, so that it stays that way.",
            "", "Do you like it green? Put copper of the color you want into the filter slot of the card.")
            .after("gather").icon("minecraft:exposed_copper").deed("job/polisher", "Have a Cogling scrape or wax copper").gift("minecraft:honeycomb", 8).xp(75).add();
        quest("quickstep_gears", 1, 4.5, "Quick March", "Walks half as fast again.",
            "With Quickstep Gears, each second of walking costs 25% more winding, but a Cogling gets so much further that every block is cheaper.")
            .after("gather").have("create_coglings:quickstep_gears").xp(75).add();
        quest("quartermaster", -1, 4.5, "Mend and Make Do", "Upkeep, then Quartermaster, on the card.",
            "Mark an Anvil, and a blue chest with iron or whatever your gear is made of. Hand the Quartermaster a worn tool or piece of armor, and it brings it back mended. Enchantments stay, and it costs you no experience.",
            "", "It also brings tools from its chest to Coglings nearby that lack one for their job.")
            .after("gather").icon("minecraft:anvil").deed("job/quartermaster", "Have a Cogling mend worn gear").gift("minecraft:iron_ingot", 4).xp(75).add();
        quest("maintain", 0, 4.5, "Turn the Key for a Friend", "Upkeep, then Mechanic, on the card.",
            "The Mechanic winds Coglings that ran down around its mark, and repairs damaged ones with andesite alloy from a blue chest. It puts out fires, too.")
            .after("gather").icon("create:wrench").deed("job/maintain", "Have a Cogling help another, or mend something").gift("create:andesite_alloy", 8).xp(75).add();
        quest("lamplighter", -1, 6, "Lights Out? Lights On!", "Torches in dark corners.",
            "Put torches in a Mechanic's blue chest. Wherever the floor around its mark is dark enough for monsters, it puts one.")
            .after("maintain").icon("minecraft:torch").deed("lamplighter", "Have a Cogling light a dark corner").gift("minecraft:torch", 16).xp(75).add();
        quest("builder", 0, 6, "Good as New", "Rebuild what was blown up.",
            "A Mechanic remembers what Creepers, fire and other monsters destroy around its mark, and puts it back block by block from blue chests. What your own TNT breaks stays broken.")
            .after("maintain").icon("minecraft:bricks").deed("builder", "Have a Cogling put back a block that was destroyed").xp(100).add();
        quest("winding_pack", 1, 6, "Delivery Service", "Winding that comes to the crew.",
            "Built into a Mechanic, the Winding Pack is filled at a dock and winds the others where they stand. Crankers no longer have to leave the crank.")
            .after("maintain").have("create_coglings:battery_pack").xp(100).add();

        // ---- guard
        quest("brass_plating", 3, 3, "Guard: Dressed for Trouble", "Armor comes first.",
            "Brass Plating gives a Cogling six more hearts and 5 more armor. It needs that before it takes a Guard card.")
            .after("winding_dock").have("create_coglings:brass_plating").xp(75).add();
        quest("guard", 3, 4.5, "Night Watch", "Guard, then Guard again, on the card.",
            "Mark the place to watch and hand the Guard a sword or an axe. One with a sword beats four zombies at once. It patches itself up with andesite alloy from a blue chest.")
            .after("brass_plating").icon("minecraft:iron_sword").deed("guard", "Have a Cogling defeat a monster").gift("create:andesite_alloy", 16).xp(100).add();
        quest("spudslinger", 2.5, 6, "Hot Potato", "The Spudslinger shoots from afar.",
            "Hand a Guard a Potato Cannon and keep potatoes in a blue chest. It shoots from up to ten blocks away, so it does best on top of a wall.")
            .after("guard").have("create:potato_cannon").gift("minecraft:potato", 32).xp(75).add();
        quest("signal_whistle", 3.5, 6, "All Hands!", "Call for help.",
            "A Cogling with a Signal Whistle blows it when a monster comes close, and up to three Guards within 32 blocks come running. It also calls a Mechanic when it has run down.")
            .after("guard").icon("create_coglings:signal_whistle").deed("whistle", "Have a Cogling call for help").xp(100).add();

        quest("specialty", 3, 7.5, "One Trade, Done Well", "Give a Cogling a specialty.",
            "Right-click your Guard with a Brush and click Upgrades. You see what it can become: a Shieldbearer, a Tackler or a Whirler. Craft one of the three and right-click the Guard with it. It sits in the slot for equipment and counts as Brass Plating.",
            "", "From then on it gets better at its trade the longer it works. However you move it, it forgets nothing.")
            .after("guard").icon("create_coglings:bulwark").deed("step/specialty", "Build a specialty into a Cogling").gift("minecraft:brush", 1).xp(100).add();
        quest("rank", 3, 8.75, "On-the-Job Training", "Reach rank II.",
            "A specialist learns by working, and reaches rank II after about 20 minutes. Waiting for a monster or the next delivery counts for a while, but whoever just stands around learns nothing.",
            "", "Taking the specialty off costs half of what its wearer has learnt. You are warned first.")
            .after("specialty").icon("minecraft:experience_bottle").deed("step/rank", "Have a specialist reach a new rank").gift("create:andesite_alloy", 16).xp(150).add();
        quest("talent", 1.9, 8.75, "Hidden Talents", "Pick its first talent.",
            "A green arrow over its head means that a Cogling can learn something. Right-click it with a Brush and pick one of the two talents. Rank II is for itself, rank III for its specialty and rank IV for its crew.",
            "", "Changed your mind? For a Precision Mechanism you can pick them all again.")
            .after("rank").icon("minecraft:writable_book").deed("step/talent", "Pick a talent for a specialist").gift("minecraft:experience_bottle", 4).xp(75).add();
        quest("master", 3, 10, "Old Hand", "Reach rank V.",
            "It takes ten hours of work to become a master. Each specialty keeps its best trick for that day.")
            .after("rank").shape("hexagon", 1.5).icon("create_coglings:cogling").deed("master", "Have a Cogling reach rank V").gift("create:precision_mechanism", 2).xp(500).add();

        quest("medic", 4.1, 3, "Just a Scratch", "Guard, then Medic, on the card.",
            "Mark a place you often come home to. Hurt players, pets and villagers near it get a bandage, which heals about three hearts and costs only winding. With healing potions and food in a blue chest, the Medic can do more.",
            "", "It needs no Brass Plating, because it doesn't fight.")
            .after("brass_plating").icon("minecraft:glistering_melon_slice").deed("job/medic", "Have a Cogling treat somebody who is hurt").gift("minecraft:bread", 8).xp(75).add();

        // ---- build and dig
        quest("digger", 5.1, 3, "Build and Dig: It Grows Back", "Build and Dig, then Miner, on the card.",
            "Hand a Cogling with a Miner card a pickaxe, and mark the block that a cobblestone or basalt generator makes. Each time it is there again, the Miner digs it out and brings it in.",
            "", "It works for ice, obsidian and budding amethyst, too.")
            .after("winding_dock").icon("minecraft:iron_pickaxe").deed("digger", "Have a Cogling dig out a marked block").xp(75).add();
        quest("architect", 4.6, 4.5, "To the Letter", "The Builder follows your Schematic.",
            "Give a Cogling a Builder card with a blue chest full of material. Put a Schematic in its place, then hand it over with a right-click. Hold out a Clipboard, and the Builder writes down what is still missing.",
            "", "Put Scaffolding in the chest for tall buildings. It climbs up on it and takes it down again.")
            .after("digger").icon("create:schematic").deed("architect", "Have a Cogling finish a building").gift("minecraft:scaffolding", 16).xp(100).add();
        quest("relic", 5.5, 4.5, "Brush With History", "The Relic Hunter finds old things.",
            "Mark suspicious sand or gravel on a Relic Hunter card, and put a brush into the orange chest. With empty hands, the Cogling brushes out what is hidden. With Sealed Joints it searches ocean ruins, too.")
            .after("digger").icon("minecraft:brush").deed("relic", "Have a Cogling brush out a find").xp(75).add();

        quest("paver", 5.05, 6, "Paved With Good Intentions", "Build and Dig, then Paver, on the card.",
            "Press record on the card, walk where the road should go, and press it again. Mark a blue chest with blocks to pave with, and hand over the card at the start. Lanterns and fences in the chest become lamps, and planks become small bridges.",
            "", "It only digs up natural ground. What somebody has built stays.")
            .after("digger").icon("minecraft:stone_bricks").deed("job/paver", "Have a Cogling lay a piece of road").gift("minecraft:lantern", 2).xp(100).add();

        quest("wrecker", 4.2, 7.5, "Wrecking Crew", "Build and Dig, then Wrecker, on the card.",
            "Save a building with a Schematic and Quill, and put the Schematic right where the building stands. Mark orange chests on a Wrecker card, and hand over first the card, then the Schematic. The Cogling takes the building down from the top, and every block lands in your chests.",
            "", "It only takes blocks that are the same as in the Schematic.")
            .after("architect").icon("minecraft:cracked_stone_bricks").deed("job/wrecker", "Have a Cogling take down a building").gift("minecraft:scaffolding", 16).xp(100).add();

        // ---- transport
        quest("route", 7.4, 3, "Transport: Next Stop", "Deliver, then Runner, on the card.",
            "Press record on the card, walk the way once and add stops. Mark chests by the stops: blue to load there, orange to unload. The Runner then walks its round with the cargo in its arms.",
            "", "With Automobility it can also drive a car, and on ships of Create: Aeronautics it takes the controls.")
            .after("winding_dock").icon("minecraft:compass").deed("route", "Have a Cogling reach the next stop on its route").xp(100).add();
        quest("ferry", 6.4, 4.5, "Row, Row, Row Your Bot", "The Rower takes the boat.",
            "Record a way in a boat, put a boat on the water near its start, and give the card to a Cogling beside it. With a Boat with Chest, the Rower loads and unloads at the stops.")
            .after("route").icon("minecraft:oak_chest_boat").deed("ferry", "Have a Cogling row to the next stop").xp(75).add();
        quest("brass_pole", 7.4, 4.5, "Going Down", "Ladders, scaffolding and the Brass Pole.",
            "Coglings climb wherever their way leads over a ladder or scaffolding. A Brass Pole stands free through a hole in the floor, and they slide down it faster. Let it reach one block above the upper floor.")
            .after("route").have("create_coglings:brass_pole").xp(75).add();
        quest("chain", 8.4, 4.5, "Hang On!", "Chains and elevators.",
            "On a long way, a Cogling takes hold of a Chain Conveyor and rides along. The chain has to turn at 32 RPM or more, with a floor two to five blocks below its wheels. Where there are no stairs, Coglings call a Create elevator.")
            .after("route").optional().icon("create:chain_conveyor").deed("step/ride", "Have a Cogling ride a Chain Conveyor").xp(75).add();
        quest("yardmaster", 7.9, 6, "Right This Way", "Transport, then Yardmaster, on the card.",
            "When several cars, boats or ships come to the same stop, they get in each other's way. Mark the ground beside each berth on a Yardmaster card, always at the same spot. Whoever comes gets a free berth, and is waved in and out again.",
            "", "One of the berths has to be at the recorded stop.")
            .after("ferry").icon("create:track_signal").deed("yardmaster", "Have a Yardmaster wave in a vehicle").xp(100).add();
        quest("conductor", 8.5, 3, "All Aboard!", "The Conductor drives your train.",
            "Put a seat in front of the Train Controls. Sneak and right-click a Cogling with a Lead to tie it, and lead it onto the seat. Once the train is assembled, click the Cogling with a Schedule.",
            "", "It needs no card for that, and no winding.")
            .after("route").icon("create:schedule").deed("job/conductor", "Have a Cogling drive a train by its Schedule").xp(100).add();
        quest("crew", 6.4, 6.25, "All Hands on Deck", "A crew for your ship.",
            "All jobs work aboard moving ships. Keep a Winding Dock on board: the marks on the cards are tied to it and move along with the ship.")
            .after("ferry").needs("sable").shape("hexagon", 1.5).icon("minecraft:bell").deed("crew", "Have three Coglings at work on the same ship").xp(150).add();
        quest("grip_soles", 6.4, 8, "Sea Legs", "Hold on to a tilted deck.",
            "Without Grip Soles a Cogling starts to slide when the deck tilts by about 37 degrees. With them it holds on up to 70.")
            .after("crew").needs("sable").have("create_coglings:grip_soles").xp(75).add();

        // ---- serve
        quest("steward", 9.75, 3, "Serve: Table for One", "The Steward waits on your guests.",
            "Choose Steward on a card. Mark a chest with food in blue, then a table: any block that holds nothing, such as a slab. Stand by the table, and right-click the Steward when it comes to see the menu.")
            .after("winding_dock").icon("minecraft:cooked_chicken").deed("job/serve", "Have a Cogling serve a meal").gift("minecraft:cookie", 8).xp(75).add();
        quest("stock_keeper", 10.85, 3, "Minding the Shop", "The Stock Keeper shows what is in stock.",
            "Put a seat right next to a Stock Ticker. Sneak and right-click a Cogling with a Lead to tie it, and lead it onto the seat. Right-click it there to see what your storage holds, and to order.",
            "", "It needs no card for that, and no winding.")
            .after("steward").icon("create:stock_ticker").deed("job/stock_keeper", "Seat a Cogling beside a Stock Ticker").xp(75).add();
        quest("cook", 9.3, 4.5, "Compliments to the Chef", "The Cook makes what is ordered.",
            "Build a Crafting Kit into a second Cogling. Choose Cook on its card, mark the same food chest in blue and then a crafting table or smoker. Now the Steward's menu also shows what the Cook can make from what is there.")
            .after("steward").icon("minecraft:smoker").deed("job/cook", "Have a Cogling make a dish for a guest").xp(100).add();
        quest("merchant", 10.25, 4.5, "Hrmm. Deal", "The Merchant sells to villagers.",
            "Hand a Cogling with a Merchant card an emerald. It sells what it carries to villagers within 8 blocks of the orange chest, and puts the emeralds in there.")
            .after("steward").icon("minecraft:emerald").deed("merchant", "Have a Cogling sell something to a villager").xp(100).add();

        // ---- big crews
        quest("job_board", -3, -1.5, "Help Wanted", "Big crews: work for whoever is free.",
            "Pin up to six Punch Cards to a Job Board. Any of your Coglings within 24 blocks that has no job takes one by itself. If you lose that Cogling, the next free one takes over.",
            "", "Right-click the board with an empty hand to set how many hands each card asks for.")
            .after("winding_dock").icon("create_coglings:job_board").deed("job_board", "Have a Cogling take a card from a Job Board").gift("create_coglings:punch_card", 4).xp(75).add();
        quest("duty_roster", -3, 0, "Something on the Side", "A second job for spare time.",
            "With a Duty Roster built in, a Cogling takes a second card. Open the three dots on a Punch Card and tick \"Only in spare time\". It turns to that whenever there is nothing to do on the first.")
            .after("job_board").optional().have("create_coglings:duty_roster").xp(75).add();
        quest("on_call", -1.5, 0, "Coming!", "Called back from a second job.",
            "Whoever is busy with a spare-time job comes back as soon as it is needed: when a guest wants to order, when somebody is hurt, when something burns or when a monster shows up. So a Medic can sweep the yard until you need a bandage.")
            .after("duty_roster").optional().icon("minecraft:bell").deed("step/on_call", "Have a Cogling called back from its spare-time job").xp(75).add();
        quest("card_rack", -3, -3, "Cards on the Table", "Keep your spare cards on the board.",
            "Set a card on the Job Board to 0 hands, and the board only keeps it. Name your cards on an anvil, and you can read on the board which is which.")
            .after("job_board").optional().icon("create_coglings:punch_card").tick("Keep a card on the Job Board").xp(50).add();
        quest("crew_ledger", -4.5, -1.5, "Everyone Accounted For", "Your whole crew on one page.",
            "My crew, the third tab of the Cogling Handbook, lists every Cogling you own: what it does, how far its spring is wound and where it is. Those that need you come first. Click a line, and that Cogling glows through walls for a while.")
            .after("job_board").icon("create_coglings:handbook").tick("Look at My crew in the handbook").xp(75).add();
        quest("cubby", -4.5, -3, "Home Sweet Cubby", "A bed for whoever has no work.",
            "A Cogling without a job walks up to a free Cubby within 16 blocks and tucks in. It comes out when a Job Board nearby has a card for it. Right-click the Cubby to knock it out of bed.")
            .after("crew_ledger").optional().have("create_coglings:cubby").xp(50).add();
        quest("teams", -4.5, 0, "True Colors", "Paint is the team.",
            "Paint some Coglings with a dye, then rub the same dye onto a Job Board or a Bell. From now on it speaks only to the Coglings of that color. The same dye once more, and it speaks to everyone again.")
            .after("crew_ledger").optional().icon("minecraft:blue_dye").tick("Give a team a board or a bell of its own").gift("minecraft:blue_dye", 8).xp(50).add();
        quest("roll_call", -6, -1.5, "All Present", "Line up and report.",
            "Ring a Bell to send your Coglings on a break, and again to send them back to work. Sneak while you ring it with empty hands, and they line up in front of you and report what is wrong.")
            .after("crew_ledger").icon("minecraft:bell").deed("roll_call", "Have three Coglings line up and report").xp(75).add();
        quest("off_the_line", -6, -3, "Off the Line", "Coglings at half the cost.",
            "For a big crew, build Coglings by Sequenced Assembly: a brass sheet on a belt, four Deployers and a Mechanical Press. Your recipe viewer shows the steps, and it takes half the brass.")
            .after("roll_call").optional().icon("create:deployer").tick("Build a Cogling on an assembly line").xp(100).add();
        quest("fitting", -7.75, -3, "Factory Fitted", "Upgrades straight off the line.",
            "A Deployer that holds an upgrade builds it into every Cogling that comes by on a belt or lies on a Depot, if there is room. One that holds a Punch Card gives them their job and keeps the card.")
            .after("off_the_line").optional().icon("create:brass_hand").deed("step/fitting", "Have a Deployer build an upgrade into a Cogling").xp(75).add();
        quest("pin", -7.75, -1.5, "Long Service", "A first service pin.",
            "Each Cogling counts what it has done, and wears pins of iron, gold and diamond for it. Sneak while you look at it with Engineer's Goggles to read its record. The first pin for hauling takes 1,000 items.")
            .after("roll_call").shape("hexagon", 1.5).icon("minecraft:gold_nugget").deed("pin", "Have a Cogling earn its first service pin").gift("create:brass_ingot", 4).xp(150).add();

        // ---- looks and fun
        quest("looks", 3, -1.5, "Dressed for Work", "Just for fun: names, looks and colors.",
            "Right-click a Cogling with a Brush to choose a ready-made look, or build your own from heads, torsos, legs and arms. A name, a hat and a number plate are chosen there too. Dye repaints it.",
            "", "They all work the same, so choose the one you like.")
            .after("winding_dock").optional().icon("minecraft:brush").tick("Give a Cogling a look of its own").gift("minecraft:orange_dye", 4).xp(25).add();
        quest("headwear", 3, -3, "Flowerpot Fashion", "Nearly anything can be a hat.",
            "Hand a Cogling a flower, a flower pot, a cake, a lantern or a bucket, and it wears that on its head. Sneak and right-click it with an empty hand to get it back.")
            .after("looks").optional().icon("minecraft:flower_pot").tick("Put something silly on a Cogling's head").xp(25).add();
        quest("pat", 3, 0, "Good Work, You", "They like a pat on the head.",
            "Right-click a fully wound Cogling with an empty hand, and it wiggles. Just don't overdo it: after ten in a row it runs in circles until it is dizzy.",
            "", "With time on their hands they also play catch, and sit down by a campfire at night.")
            .after("looks").optional().icon("minecraft:poppy").tick("Pat a Cogling on the head").xp(25).add();
        quest("jukebox", 4.5, -1.5, "Music to Work By", "A Pocket Jukebox and a record.",
            "Build a Pocket Jukebox into a Cogling and hand it any music disc. It plays while it works, and your Coglings around it work in time with the music.",
            "", "Right-click with a Blank Record to press a tune onto it. Five of them are the Coglings' own.")
            .after("looks").have("create_coglings:pocket_jukebox").have("create_coglings:blank_record").xp(75).add();
        quest("music", 6, -1.5, "Whistle While They Work", "Play a record to a crew.",
            "Three Coglings or more should be working close by.")
            .after("jukebox").icon("minecraft:music_disc_cat").deed("music", "Play a record to a crew of three or more").xp(100).add();
        quest("calm", 7.5, -1.5, "Mood Music", "Every record has a mood.",
            "It is written on each disc. To a lively record your Coglings walk faster, to a stirring one they hit harder, and to a calm one they use less winding. A crew that is often at its dock likes the calm ones.",
            "", "Cat, Far, Mellohi, Relic and Creator (Music Box) are calm.")
            .after("music").optional().icon("minecraft:music_disc_far").deed("step/calm", "Play a calm record to a crew of three or more").xp(75).add();

        // ---- plain upgrades that do something of their own, next to those who use them
        quest("toolbox", 0, 7.5, "Pass the Bricks", "One of the crew carries supplies for all.",
            "Build a Crew Toolbox into a Cogling and right-click it with blocks, food, potions or ammunition. It carries four kinds, a stack of each, and the others within 8 blocks take what they need from it.",
            "", "It fills up again by itself when it comes past a marked chest with more of the same.")
            .after("builder").icon("create_coglings:crew_toolbox").deed("step/toolbox", "Have a Cogling fetch something out of a mate's toolbox").gift("minecraft:bricks", 32).xp(75).add();
        quest("water_wheel", 1, 7.5, "Singing in the Rain", "A spring that winds itself.",
            "A Little Water Wheel winds its Cogling in the rain, and four times as fast in or right beside flowing water. Put a Cranker next to a stream, and at 32 RPM it never has to stop.")
            .after("winding_pack").icon("create_coglings:little_water_wheel").deed("step/water_wheel", "Have water wind a Cogling").xp(75).add();
        quest("lightning", 0.5, 8.75, "Storm Catcher", "Wound by lightning.",
            "Build a Pocket Lightning Rod into a Cogling and let it stand under the open sky. In a thunderstorm it draws the lightning from 48 blocks around. Nobody gets hurt, and every one of your Coglings within 12 blocks is fully wound.")
            .after("water_wheel").optional().icon("create_coglings:lightning_rod").deed("step/lightning", "Wind your Coglings with a bolt of lightning").gift("minecraft:copper_ingot", 8).xp(150).add();
        quest("casing", -3.3, 8.75, "Room for One More", "A fourth slot for upgrades.",
            "A Sturdy Casing takes no slot itself and makes room for one more upgrade. Each Cogling can have one. It is made on an assembly line, from two Sturdy Sheets, a Precision Mechanism and a Brass Sheet, and your recipe viewer shows the steps.")
            .after("specialist").have("create_coglings:sturdy_casing").xp(150).add();
        quest("tether", 4.2, 8.75, "Home Again", "For those you don't want to lose.",
            "A Cogling with an Ender Tether doesn't stay broken. Ten seconds later it wakes up at the Winding Dock where it was last wound, with everything it had and nearly run down.",
            "", "Good for a specialist with a dangerous job.")
            .after("rank").icon("create_coglings:ender_tether").deed("step/tether", "Have a broken Cogling wake up at its dock").gift("minecraft:ender_pearl", 2).xp(100).add();

        // ---- one specialty for each group, in a row of their own. Guard has its own at "specialty"
        quest("mitt", -4.5, 10.25, "Catch!", "A specialty for Haulers.",
            "Build a Catcher's Mitt into two or more Haulers with the same card. Whoever carries something throws it to the next one and turns back for more, so each of them only walks a part of the way.",
            "", "Like every specialty, it gets better the longer its wearer works.")
            .after("cargo_frame").apart().icon("create_coglings:catchers_mitt").deed("step/mitt", "Have a Cogling throw its load to another one").xp(100).add();
        quest("sower", -3.4, 10.25, "Filling the Gaps", "A specialty for Farmers.",
            "A Farmer only plants again what it has cut. With a Seed Drill it becomes a Sower, and plants every bare place in its area with the seeds from its chest.",
            "", "Foresters, Reefkeepers and Gardeners can use a Seed Drill, too.")
            .after("harvest").apart().icon("create_coglings:seed_drill").deed("step/sower", "Have a Cogling plant a bare place").gift("minecraft:beetroot_seeds", 16).xp(100).add();
        quest("smelter", -2.3, 10.25, "Hot Off the Tongs", "A specialty for Stokers.",
            "With Fire Tongs a Stoker becomes a Smelter and looks after your furnaces by itself. Mark a chest with ore and coal in blue, and the furnaces and a chest for what comes out in orange.")
            .after("stoker").apart().icon("create_coglings:fire_tongs").deed("step/smelter", "Have a Cogling empty a furnace").gift("minecraft:raw_iron", 16).xp(100).add();
        quest("crane", -1.2, 10.25, "Up, Up and in Place", "A specialty for Builders.",
            "With a Folding Crane a Cogling reaches 18 blocks far and puts up whole towers without any scaffolding.",
            "", "It helps a Wrecker take them down again, and a Paver with long bridges.")
            .after("architect").apart().icon("create_coglings:folding_crane").deed("step/crane", "Have a Cogling work with a Folding Crane").xp(100).add();
        quest("ferryman", -0.1, 10.25, "Tickets, Please!", "A specialty for Rowers.",
            "A Rower with a Ticket Punch is a Ferryman and goes by people, not by the clock. Wait at one of its stops, and it comes to you. Get in, and it takes you along. You sit behind it, and it keeps the oars.",
            "", "The same works for the Driver of a car and the Captain of a ship.")
            .after("ferry").apart().icon("create_coglings:ticket_punch").deed("step/ferryman", "Get on board with a Ferryman, Cabbie or Ferry Captain").gift("minecraft:paper", 8).xp(100).add();
        quest("caves", -5.6, 10.25, "Light at the End of the Tunnel", "A specialty for Lamplighters.",
            "With a Torch Quiver a Lamplighter becomes a Cave Lighter. Mark the floor at the mouth of a cave and a blue chest full of torches. It follows the cave up to 48 blocks into the dark and lights its way.")
            .after("lamplighter").apart().icon("create_coglings:torch_quiver").deed("step/caves", "Have a Cogling light a cave").gift("minecraft:torch", 32).xp(100).add();
        quest("buyer", 1, 10.25, "Sent to the Shops", "A specialty for Merchants.",
            "With Brass Scales a Merchant becomes a Buyer and spends your emeralds instead of earning them. Put emeralds in the blue chest and what you want into the filter slot of the card. It buys that from villagers within 8 blocks of the orange chest and puts it in there.")
            .after("merchant").apart().icon("create_coglings:brass_scales").deed("job/buyer", "Have a Cogling buy something from a villager").gift("minecraft:emerald", 4).xp(100).add();

        String chapter = id("chapter:coglings");
        words.put("chapter." + chapter + ".title", "Create: Coglings");
        words.put("chapter." + chapter + ".chapter_subtitle", List.of("Small wind-up workers, and how to keep them busy."));
        Path out = Path.of(root, "src/main/resources/data/create_coglings/ftbquests");
        Files.createDirectories(out.resolve("chapters")); Files.createDirectories(out.resolve("lang"));
        // from the first job in the middle, both the first Cogling and the eight trades are in sight
        // a high order_index puts it after the pack's own chapters
        Files.writeString(out.resolve("chapters/create_coglings.snbt"), "{\n\tautofocus_id: " + q(id("haul")) + ",\n\tdefault_hide_dependency_lines: false,\n\tdefault_quest_shape: \"\",\n\tfilename: \"create_coglings\",\n\tgroup: \"\",\n\ticon: " + item("create_coglings:cogling")
            + ",\n\tid: " + q(chapter) + ",\n\timages: [],\n\torder_index: 1000,\n\tquest_links: [],\n\tquests: [\n" + quests + "\n\t]\n}\n");
        StringBuilder s = new StringBuilder("{\n");
        for (var e : words.entrySet()) s.append(s.length() > 2 ? ",\n" : "").append('\t').append(q(e.getKey())).append(": ").append(e.getValue() instanceof List<?> l ? "[" + String.join(", ", l.stream().map(t -> q((String) t)).toList()) + "]" : q((String) e.getValue()));
        Files.writeString(out.resolve("lang/en_us.snbt"), s + "\n}\n");
        System.out.println(keys.size() + " quests");
    }
}
