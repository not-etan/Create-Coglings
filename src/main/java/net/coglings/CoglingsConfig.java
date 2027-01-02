package net.coglings;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.infrastructure.config.AllConfigs;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Tension is the Coglings' energy: 1 tension is roughly one tick of walking.
 * The target: one Cogling with its own dock makes as much as a Starbuncle Wheel with gold, 384 SU.
 * A cranking Cogling uses 4 tension per tick and makes 512 SU, for four minutes per winding. A dock at 32 RPM draws 64 SU, puts
 * 8 tension per tick into its own spring and hands that over at 27 per tick: 45 seconds for a full wind, 36 from the 20% at
 * which a Cogling goes there. Measured in the game: one Cogling averages 388 SU after its dock, two sharing a crank 446 SU, two
 * with a crank each and one dock 822 SU. The dock needs its own spring because a Cogling that powers its own dock
 * stops the shaft whenever it lets go of the crank. Create's water wheels are free power too, so what limits Coglings is what
 * they cost to build, not the loop.
 */
public final class CoglingsConfig {
    /** Rules of the world, the same for everyone on a server. */
    public static final ModConfigSpec SPEC;
    /** Under water, mostly. */
    public static final ModConfigSpec.BooleanValue REEF, BRUSH, SPONGES, BREATH, INK;
    public static final ModConfigSpec.IntValue MAX_TENSION, HAND_WIND, WALK_COST, DRIVE_COST, CRANK_COST, CRANK_FASTEST, CRANK_PLAIN, SLOTS, SOLES_HOLD, STEER_COST, ACTION_COST, GIFT, LOAD, LOAD_FRAME, LOAD_BIG, BIG_TIME, LOAD_RACK, DOCK_STORE,
        WORK_RANGE, DOCK_RANGE, BOARD_RANGE, BELL_RANGE, ROLL_CALL, CARD_MARKS, CARD_RADIUS, CARD_INTERVAL, MOST_EACH, TANK_SIZE, PACK_WINDING, MUSIC_RANGE, WHISTLE_RANGE, MAGNET_RANGE, ARM_RANGE, PRECISION_MAGNET_RANGE, PRECISION_ARM_RANGE, PARASOL_HEIGHT, SHIELD_COST, BELLOWS_RANGE, BELLOWS_COST, CAT_RANGE, ARM_COST, POUCH_COST, WHEEL_RAIN, WHEEL_STREAM, BOILER_WINDING, FURNACE_TIME, FURNACE_WINDING, PRESS_COST, ROD_RANGE, ROD_CREW, TOOLBOX_RANGE, HEELS_HEIGHT, HEELS_COST, EXTENDO_RANGE;
    public static final ModConfigSpec.DoubleValue SPRING_FACTOR, SPRING_PLAIN, HAND_EXHAUSTION, LOW_TENSION, CRANK_OUTPUT, CRANK_HASTE, DOCK_IMPACT, DOCK_SECONDS, DOCK_PER_RPM, DOCK_FUEL, HEALTH, ARMOR, SPEED, REPAIR, LENS_RANGE, LENS_SIGHT, GEARS_SPEED, GEARS_COST, ROLLERS_SPEED, BIG_SPEED, PLATING_HEALTH, PLATING_ARMOR, LIVELY_SPEED, CALM_SAVING, STIRRING_BLOWS, STIRRING_GUARD, FLYWHEEL_SPEED, HASTY_SPEED, HASTY_SLOW, FASTEST_WALK, THROTTLE_SLOW, THROTTLE_FAST, SWIM_SPEED, FISH_CHANCE;
    public static final ModConfigSpec.BooleanValue OPEN_GATES, DRIVE, CLIMB_BACK, OWNER_ONLY, QUESTS, REBUILD, DOUSE, AS_DATA, SONGS, PLANS, SCAFFOLDS, LAMPS, DIG, HIVES, FERRY, PORTER, TRADE, WHISTLE_BELL, ALARM, POTATO, TEAMS, CUBBIES, CHAINS, LIFTS, PATS, OVERWIND, HAT_TIPS, WELCOME, CATCH, FIRESIDE, TEA, FIRST_DAY, BRIGADE, DIVE_TEAM, WORK_PALS, PRESENTS, POOL_DAY, GIVE_HANDBOOK, EQUIPMENT_SLOT;
    /** Little things to look at. Each is only a picture, and each can be turned off by itself. */
    public static final ModConfigSpec.BooleanValue WORN_ITEMS, HOLIDAY_HATS, DUCK_AND_COVER, BUILD_DAY, UMBRELLAS, CREW_GEAR;
    /** Whether vehicles go on while their owner is not there: never, if their Route card says so, or always. */
    public enum Away { NEVER, CARD, ALWAYS }
    public static final ModConfigSpec.EnumValue<Away> AWAY;
    public static final ModConfigSpec.IntValue LOST, BLOW_COST, MILK_EVERY, INK_EVERY, FISH_SECONDS, REBUILD_DAYS, TOSS, PARTY_SIZE, PARTY_WIND_RANGE, MASTERY, ROUTE_LENGTH, MOST_CARS, MOST_SHIPS;
    public static final ModConfigSpec.DoubleValue BLOW, KEPT, PARTY_PACE, PARTY_WIND_MORE;
    public static final ModConfigSpec.IntValue BANDAGE_WAIT, BANDAGE_COST;
    public static final ModConfigSpec.DoubleValue BANDAGE;
    public static final ModConfigSpec.IntValue YARD_HOLD;
    public static final ModConfigSpec.IntValue YARD_SPEED;
    public static final ModConfigSpec.IntValue MEND_COST, MEND_TIME, MEND_RANGE, LAMP_EVERY, LONGEST_BRIDGE;
    private static final Map<Job, ModConfigSpec.BooleanValue> JOBS = new EnumMap<>(Job.class);

    /** What only the player at this computer sees. */
    public static final ModConfigSpec CLIENT;
    public static final ModConfigSpec.BooleanValue GOGGLE_INFO, GOGGLE_MARKS, STUCK_MARKS, CARD_OUTLINES, CARD_HINTS, IDLE_POSES, SERVICE_PINS, TICKING, FOOTSTEPS, BATCHES;
    public static final ModConfigSpec.IntValue NOISES;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("How much power a Cogling makes at a Hand Crank.").push("power");
        CRANK_OUTPUT = b.comment("How many times as strong a Hand Crank is while a Cogling turns it, compared to a player. A player makes 256 SU at 32 RPM, so 2 means 512 SU at that speed and 1 means 256 SU. Like all generators of Create, a crank makes twice as much at twice the speed.").defineInRange("crankOutput", 2.0, 0.125, 64.0);
        CRANK_COST = b.comment("Tension used per tick while turning a valve, or a Hand Crank at 32 RPM. With 4 and a full spring of 24000, a Cogling cranks for 5 minutes before it is empty.").defineInRange("crankCost", 4, 0, 100_000);
        CRANK_PLAIN = b.comment("The highest speed in RPM at which a Cogling without a Crank Speedometer turns a Hand Crank, in steps of 8. 32 = as fast as a player.").defineInRange("fastestCrank", 32, 8, 256);
        CRANK_HASTE = b.comment("How quickly the cost of cranking grows with the speed. 1 = twice the speed costs twice the tension, so the power per winding stays the same. 2 = it costs four times as much.").defineInRange("costOfSpeed", 1.0, 0.0, 4.0);

        b.pop().comment("The Winding Dock.").push("windingDock");
        DOCK_SECONDS = b.comment("Seconds a Winding Dock needs to wind a Cogling from empty to full, also one with a Precision Mainspring: it takes its winding faster.").defineInRange("windingTime", 45.0, 0.05, 86_400.0);
        DOCK_IMPACT = b.comment("Stress the dock puts on its shaft, in SU per RPM. 2 means 64 SU at 32 RPM.").defineInRange("stressImpact", 2.0, 0.0, 1024.0);
        DOCK_PER_RPM = b.comment("Tension the dock's own spring gains per tick for each RPM. With less, the dock needs longer until it can wind the next Cogling.").defineInRange("tensionPerRpm", 0.25, 0.0, 1000.0);
        DOCK_FUEL = b.comment("Tension the dock's own spring gains per tick while it burns fuel. One coal burns for 1600 ticks. 0 = docks don't use fuel.").defineInRange("tensionPerFuelTick", 12.0, 0.0, 100_000.0);
        DOCK_STORE = b.comment("Tension the dock's own spring can hold. The default is enough to wind two Coglings.").defineInRange("storedTension", 48000, 200, 100_000_000);

        b.pop().comment("The spring that Coglings run on. Its energy is counted in tension: walking for one tick uses 1. Set all costs to 0 and they never need winding again.").push("spring");
        MAX_TENSION = b.comment("Tension held by a fully wound Cogling. 1200 = one minute of walking.").defineInRange("maxTension", 24000, 200, 10_000_000);
        LOW_TENSION = b.comment("Below this share of its tension a Cogling looks for a Winding Dock.").defineInRange("lowTension", 0.2, 0.0, 0.9);
        HAND_WIND = b.comment("Tension added by each turn of the key by hand. 0 = only docks can wind them.").defineInRange("handWind", 240, 0, 1_000_000);
        HAND_EXHAUSTION = b.comment("How hungry each turn of the key by hand makes a player. Create's Hand Crank costs 0.32.").defineInRange("handWindExhaustion", 0.3, 0.0, 40.0);
        WALK_COST = b.comment("Tension used per tick while walking.").defineInRange("walkCost", 1, 0, 100_000);
        DRIVE_COST = b.comment("Tension used per tick while driving a vehicle or pumping a handcar.").defineInRange("driveCost", 2, 0, 100_000);
        STEER_COST = b.comment("Tension used per tick while holding down the controls of a ship or walker.").defineInRange("steerCost", 1, 0, 100_000);
        ACTION_COST = b.comment("Tension used by each harvest, pickup, delivery or button press. Hull repairs use 5 times as much, climbing back aboard 10 times as much.").defineInRange("actionCost", 10, 0, 100_000);
        GIFT = b.comment("Tension a Mechanic gives to one that ran down. It comes out of its own spring, and is never more than an eighth of a full one.").defineInRange("maintainGift", 3000, 50, 10_000_000);

        b.pop().comment("What can be built into a Cogling. Each upgrade takes one slot, and Shears take the last one off again. No more than 8 fit in all.").push("upgrades");
        SLOTS = b.comment("How many upgrades fit into one Cogling. 0 = none. Those already built in stay.").defineInRange("slots", 3, 0, 8);
        EQUIPMENT_SLOT = b.comment("Whether every Cogling has one more slot that only takes equipment: Brass Plating, Crafting Kit, Sealed Joints, Tank Pack, Winding Pack, Grip Soles, and everything that makes a specialist. None with 0 slots.").define("equipmentSlot", true);
        MASTERY = b.comment("Specialists: how many minutes one has to work to get from rank I to rank V. Rank II takes a thirtieth of that, rank III two fifteenths, rank IV two fifths. 0 = everyone is on rank V from the start.").defineInRange("minutesToRankFive", 600, 0, 100_000);
        KEPT = b.comment("Specialists: the share of that work that is left once their equipment has been taken off them. 1 = nothing is lost.").defineInRange("rankKeptWhenTakenOff", 0.5, 0.0, 1.0);
        SPRING_FACTOR = b.comment("Precision Mainspring: how many times as much tension the spring holds.").defineInRange("mainspringFactor", 2.0, 1.0, 100.0);
        LOAD_FRAME = b.comment("Cargo Frame: items carried per trip.").defineInRange("carryLimitWithCargoFrame", 64, 1, 256);
        CRANK_FASTEST = b.comment("Crank Speedometer: the highest speed in RPM at a Hand Crank, in steps of 8. This is also as far as the slider on a Punch Card goes.").defineInRange("fastestCrankWithSpeedometer", 64, 8, 256);
        LENS_RANGE = b.comment("Farsight Lens: how many times as far a Cogling goes for work and for a Winding Dock, up to 96 blocks.").defineInRange("lensRange", 2.0, 1.0, 12.0);
        LENS_SIGHT = b.comment("Farsight Lens: how many times as far from its marks a guard notices monsters.").defineInRange("lensSight", 1.5, 1.0, 3.0);
        GEARS_SPEED = b.comment("Quickstep Gears: how many times as fast it walks.").defineInRange("gearsSpeed", 1.5, 1.0, 4.0);
        GEARS_COST = b.comment("Quickstep Gears: how many times as much tension walking costs.").defineInRange("gearsWalkCost", 1.25, 0.0, 100.0);
        PLATING_HEALTH = b.comment("Brass Plating: extra health. 12 = six hearts.").defineInRange("platingHealth", 12.0, 0.0, 1024.0);
        PLATING_ARMOR = b.comment("Brass Plating: extra armor.").defineInRange("platingArmor", 5.0, 0.0, 30.0);
        SOLES_HOLD = b.comment("Grip Soles: up to how many degrees of tilt a Cogling holds on to a ship's deck. Without them it starts to slide at about 37.").defineInRange("solesHold", 70, 30, 89);

        TANK_SIZE = b.comment("Tank Pack: how much fluid it holds, in mB. 1000 = one bucket.").defineInRange("tankSize", 12_000, 1, 1_000_000);
        PACK_WINDING = b.comment("Winding Pack: how much tension it holds. A Mechanic fills it at a Winding Dock and winds others with it. The default winds four Coglings from half to full.").defineInRange("packWinding", 48_000, 200, 100_000_000);
        MUSIC_RANGE = b.comment("Pocket Jukebox: how many blocks around the one who plays a record its owner's Coglings work in time with the music. 0 = the music is only for the ears.").defineInRange("musicRange", 12, 0, 48);
        LIVELY_SPEED = b.comment("Pocket Jukebox with a lively record: how many times as fast they walk. More than one jukebox doesn't add up. Which records are calm or stirring is set by the jukebox song tags create_coglings:calm and create_coglings:stirring, all others are lively.").defineInRange("livelySpeed", 1.2, 1.0, 3.0);
        CALM_SAVING = b.comment("Pocket Jukebox with a calm record: the share of the winding they save, whatever they do. 0.2 = a fifth.").defineInRange("calmSaving", 0.2, 0.0, 0.9);
        STIRRING_BLOWS = b.comment("Pocket Jukebox with a stirring record: how many times as hard their blows and shots hit.").defineInRange("stirringBlows", 1.2, 1.0, 3.0);
        STIRRING_GUARD = b.comment("Pocket Jukebox with a stirring record: the share of the harm from mobs and players that doesn't reach them. 0.2 = a fifth.").defineInRange("stirringGuard", 0.2, 0.0, 0.9);
        WHISTLE_RANGE = b.comment("Signal Whistle: how many blocks around the one who blows it guards and mechanics come to help. 0 = nobody comes. In a player's hand it reaches as far as a Bell.").defineInRange("whistleRange", 32, 0, 96);
        MAGNET_RANGE = b.comment("Magnet Coil: how many blocks around it a Cogling draws in what lies there.").defineInRange("magnetRange", 4, 1, 8);
        ARM_RANGE = b.comment("Throwing Arm: how many blocks away a Cogling can be from the place it throws to.").defineInRange("throwingArmRange", 16, 3, 32);
        ARM_COST = b.comment("Throwing Arm: tension used by each throw of up to 16 items.").defineInRange("throwingArmCost", 40, 0, 100_000);
        PRECISION_MAGNET_RANGE = b.comment("Precision Magnet Coil: how many blocks around it a Cogling draws in what lies there.").defineInRange("precisionMagnetRange", 8, 1, 16);
        PRECISION_ARM_RANGE = b.comment("Precision Throwing Arm: how many blocks away a Cogling can be from the place it throws to, also over a wall.").defineInRange("precisionThrowingArmRange", 24, 3, 32);
        PARASOL_HEIGHT = b.comment("Drop Parasol: how many blocks down a way may lead at once.").defineInRange("dropParasolHeight", 32, 4, 128);
        SHIELD_COST = b.comment("Wrist Shield: tension used by each arrow that it stops.").defineInRange("wristShieldCost", 15, 0, 100_000);
        BELLOWS_RANGE = b.comment("Breeze Bellows: how many blocks around it a Cogling blows away monsters.").defineInRange("breezeBellowsRange", 3, 1, 8);
        BELLOWS_COST = b.comment("Breeze Bellows: tension used by each gust.").defineInRange("breezeBellowsCost", 40, 0, 100_000);
        CAT_RANGE = b.comment("Tin Cat: how many blocks creepers keep away from it. 0 = they don't mind it. A creeper that is there already only notices a change after the world was loaded again.").defineInRange("tinCatRange", 6, 0, 16);
        ROLLERS_SPEED = b.comment("Rail Rollers: how many times as fast it rolls along rails. A block costs as many times less.").defineInRange("railRollersSpeed", 2.0, 1.0, 4.0);
        POUCH_COST = b.comment("Ender Pouch: tension used each time it sends away what it carries.").defineInRange("enderPouchCost", 120, 0, 100_000);
        LOAD_BIG = b.comment("Precision Cargo Frame: items carried per trip. With more than a Cargo Frame holds it is slower.").defineInRange("carryLimitWithPrecisionCargoFrame", 128, 1, 256);
        BIG_TIME = b.comment("Precision Cargo Frame: ticks it takes to load more than a Cargo Frame holds.").defineInRange("bigLoadTime", 70, 0, 1200);
        BIG_SPEED = b.comment("Precision Cargo Frame: how fast it walks with more than a Cargo Frame holds, as a share of its usual pace.").defineInRange("bigLoadSpeed", 0.6, 0.1, 1.0);
        LOAD_RACK = b.comment("Sorting Rack: items carried per trip, of up to 8 kinds.").defineInRange("carryLimitWithSortingRack", 32, 1, 256);
        HEELS_HEIGHT = b.comment("Spring Heels: how many blocks high a Cogling leaps, onto a ledge or over a fence.").defineInRange("springHeelsHeight", 3, 2, 3);
        HEELS_COST = b.comment("Spring Heels: tension used by each leap.").defineInRange("springHeelsCost", 20, 0, 100_000);
        EXTENDO_RANGE = b.comment("Extendo Arms: how many blocks away a Cogling can be from a lever, a plant or a block that it works on. Builders reach a little further up. Without them it is not quite 2.").defineInRange("extendoArmsRange", 4, 2, 8);
        FLYWHEEL_SPEED = b.comment("Flywheel Drive: how many times as fast it walks at most. It gets there by 0.15 each second without a stop. The cost rises with the speed.").defineInRange("flywheelSpeed", 1.8, 1.0, 4.0);
        HASTY_SPEED = b.comment("Hasty Spring: how many times as fast it walks and guards while more than half wound. The cost of walking rises with the speed.").defineInRange("hastySpeed", 1.3, 1.0, 4.0);
        HASTY_SLOW = b.comment("Hasty Spring: how many times as fast it walks and guards when half wound or less.").defineInRange("hastySlow", 0.8, 0.1, 1.0);
        THROTTLE_SLOW = b.comment("Throttle Valve: how many times as fast it walks without any signal. Each block costs as many times as much.").defineInRange("throttleSlowest", 0.7, 0.1, 1.0);
        THROTTLE_FAST = b.comment("Throttle Valve: how many times as fast it walks at signal 15. Each block costs as many times as much.").defineInRange("throttleFastest", 1.6, 1.0, 4.0);
        WHEEL_RAIN = b.comment("Little Water Wheel: tension it gives each tick in the rain. Walking uses 1.").defineInRange("waterWheelRain", 1, 0, 1000);
        WHEEL_STREAM = b.comment("Little Water Wheel: tension it gives each tick in flowing water or right beside it. Cranking at 32 RPM uses 4.").defineInRange("waterWheelStream", 4, 0, 1000);
        SPRING_PLAIN = b.comment("Mainspring: how many times as much tension the spring holds.").defineInRange("plainMainspringFactor", 1.5, 1.0, 100.0);
        BOILER_WINDING = b.comment("Little Boiler: tension it gives each tick while a piece of coal burns, which takes 1600 ticks. Walking uses 1.").defineInRange("littleBoilerWinding", 3, 0, 1000);
        FURNACE_TIME = b.comment("Belly Furnace: ticks it needs for each item. A furnace needs 200.").defineInRange("bellyFurnaceTime", 60, 20, 12_000);
        FURNACE_WINDING = b.comment("Precision Belly Furnace: tension used for each item that it smelts.").defineInRange("precisionBellyFurnaceCost", 150, 0, 100_000);
        PRESS_COST = b.comment("Hand Press: tension used for each block that it presses.").defineInRange("handPressCost", 10, 0, 100_000);
        ROD_RANGE = b.comment("Lightning Rod: from how many blocks around it a Cogling under the open sky draws lightning. 0 = never.").defineInRange("lightningRodRange", 48, 0, 128);
        ROD_CREW = b.comment("Lightning Rod: how many blocks around it the strike winds its owner's Coglings.").defineInRange("lightningRodCrew", 12, 0, 48);
        TOOLBOX_RANGE = b.comment("Crew Toolbox: from how many blocks away its mates take things out.").defineInRange("crewToolboxRange", 8, 1, 32);
        FASTEST_WALK = b.comment("How many times as fast as a plain Cogling one walks at most, whatever makes it faster. Quickstep Gears set to more than this still count in full. A party has a pace of its own.").defineInRange("fastestWalk", 2.1, 1.0, 10.0);
        SWIM_SPEED = b.comment("Sealed Joints: how many times as fast as it walks a Cogling swims.").defineInRange("swimSpeed", 1.0, 0.1, 4.0);

        b.pop().comment("What Coglings can carry and take.").push("body");
        LOAD = b.comment("Items carried per trip.").defineInRange("carryLimit", 16, 1, 256);
        SPEED = b.comment("Walking speed, on the scale the game uses for mobs. A zombie has 0.23.").defineInRange("walkSpeed", 0.25, 0.05, 1.0);
        HEALTH = b.comment("Health. 20 = ten hearts.").defineInRange("health", 20.0, 1.0, 1024.0);
        ARMOR = b.comment("Armor. A full set of iron gives a player 15.").defineInRange("armor", 8.0, 0.0, 30.0);
        REPAIR = b.comment("Health restored by each andesite alloy.").defineInRange("repairPerAlloy", 5.0, 0.5, 1024.0);

        b.pop().comment("How far their work reaches.").push("range");
        WORK_RANGE = b.comment("Coglings ignore work further away than this many blocks.").defineInRange("workRange", 48, 8, 96);
        DOCK_RANGE = b.comment("How far a Cogling looks for a Winding Dock.").defineInRange("dockRange", 32, 4, 96);
        BOARD_RANGE = b.comment("A Job Board hands its cards to Coglings without a job that stand within this many blocks of it.").defineInRange("boardRange", 24, 4, 64);
        BELL_RANGE = b.comment("A ringing Bell on the ground calls the ringer's Coglings within this many blocks off their work, and back again. 0 = never. On a ship it always reaches the whole crew.").defineInRange("bellRange", 32, 0, 96);
        ROLL_CALL = b.comment("Whoever sneaks while ringing a Bell has the Coglings line up and report. They stay in line for this many seconds, or until the Bell rings again.").defineInRange("rollCallSeconds", 15, 5, 120);
        CARD_MARKS = b.comment("Blocks that can be marked on one Punch Card.").defineInRange("marksPerCard", 16, 2, 64);
        CARD_RADIUS = b.comment("Largest area for harvesting, gathering and maintenance, counted from the marked block. 8 means 17x17 blocks.").defineInRange("largestRadius", 8, 1, 16);
        CARD_INTERVAL = b.comment("Longest pause in seconds that can be chosen on a card for running machines.").defineInRange("longestInterval", 60, 1, 3600);

        b.pop().comment("Which jobs Coglings can have. Cards for a job that is turned off stay as they are, but Coglings don't work on them.").push("jobs");
        for (Job j : Job.values()) JOBS.put(j, b.comment(switch (j) {
            case HAUL -> "Moving items from one place to another.";
            case CRANK -> "Turning Hand Cranks.";
            case HARVEST -> "Harvesting and replanting crops.";
            case GATHER -> "Picking up dropped items.";
            case OPERATE -> "Running machines, ships, submarines and walkers.";
            case MAINTAIN -> "Maintenance: winding and repairing other Coglings, mending submarines, and rebuilding what an explosion has destroyed.";
            case GUARD -> "Fighting monsters. Only with Brass Plating.";
            case HERD -> "Breeding, shearing and milking animals.";
            case ROUTE -> "Taking cars and ships along a route.";
            case FISH -> "Fishing with a rod.";
        }).define(j.getSerializedName().toLowerCase(Locale.ROOT), true));

        b.pop().comment("Guards, herders, anglers and builders.").push("trades");
        BLOW = b.comment("Damage a guard does with its bare fists, once a second. A weapon it was handed adds to that. An iron golem does 7 to 21.").defineInRange("guardDamage", 4.0, 0.0, 1024.0);
        BLOW_COST = b.comment("Tension used by each blow of a guard.").defineInRange("guardBlowCost", 30, 0, 100_000);
        MILK_EVERY = b.comment("Seconds before a herder milks the same animal again.").defineInRange("milkEvery", 300, 1, 1_000_000);
        INK_EVERY = b.comment("Seconds before the same squid can be tickled again.").defineInRange("tickleEvery", 600, 1, 1_000_000);
        FISH_CHANCE = b.comment("How often a Cogling lands what has taken its bait. 0.35 = about one bite in three.").defineInRange("fishChance", 0.35, 0.0, 1.0);
        FISH_SECONDS = b.comment("How long a Cogling waits for a bite, on average, in seconds. Lure and rain make it shorter.").defineInRange("fishSeconds", 20, 3, 3600);
        BANDAGE = b.comment("Hearts that a Medic's bandage heals, one every five seconds. It is made of nothing but winding. 0 = no bandages, only what its marked inventories hold.").defineInRange("bandageHearts", 3.0, 0.0, 100.0);
        BANDAGE_WAIT = b.comment("Seconds after a bandage has done its work before the same patient can get another one, from whichever Medic.").defineInRange("bandageWait", 15, 0, 3600);
        BANDAGE_COST = b.comment("Tension used by each bandage.").defineInRange("bandageCost", 100, 0, 100_000);
        YARD_HOLD = b.comment("Seconds after which a Yardmaster lets a vehicle go even though it is still being loaded or unloaded.").defineInRange("yardHold", 300, 10, 36_000);
        YARD_SPEED = b.comment("How much faster cargo moves at a Yardmaster's berth, in percent: what a driver tosses, and how fast a ship's haulers walk. 50 takes a third off the time.").defineInRange("yardSpeed", 50, 0, 900);
        MEND_COST = b.comment("Tension a Quartermaster uses for each material that it mends with. One material mends a quarter of a tool or a piece of armor, as at an anvil.").defineInRange("mendCost", 500, 0, 100_000);
        MEND_TIME = b.comment("Seconds a Quartermaster hammers for each material.").defineInRange("mendTime", 3, 1, 60);
        MEND_RANGE = b.comment("How many blocks around its anvil a Quartermaster looks after the tools of its crew, and how far it goes to bring a player something back.").defineInRange("mendRange", 32, 4, 96);
        LAMP_EVERY = b.comment("A Paver with lamps in its chests puts one beside the road every so many blocks. 0 = none.").defineInRange("lampEvery", 12, 0, 64);
        LONGEST_BRIDGE = b.comment("The widest gap a Paver bridges, in blocks. Whatever is wider is left to a Builder. 0 = no bridges.").defineInRange("longestBridge", 8, 0, 64);
        REBUILD = b.comment("Mechanics rebuild what explosions, monsters and fire destroy around their marks, for the same material a player would need. Turning this off also forgets the damage that is still to be repaired.").define("rebuild", true);
        REBUILD_DAYS = b.comment("After this many days in the game, damage nobody has repaired is forgotten.").defineInRange("rebuildDays", 7, 1, 10_000);
        PLANS = b.comment("A Mechanic that is handed a Schematic which has been put in its place builds it, block by block, from the inventories marked on its card.").define("buildSchematics", true);
        SCAFFOLDS = b.comment("Where a Cogling can't reach a spot it is building at, it puts up scaffolding from the marked inventories beside it and takes it down again when all the work is done.").define("buildScaffolds", true);
        POTATO = b.comment("A guard with Create's Potato Cannon shoots what its marked inventories hold for it. Slower than a player, and weaker than a blade.").define("potatoCannonGuards", true);
        WHISTLE_BELL = b.comment("A Steam Whistle on a heated boiler calls the Coglings of whoever placed it off their work when it starts to blow, and back with the next blast, as a Bell does. The range is bellRange.").define("steamWhistleCalls", true);
        TEAMS = b.comment("A dye rubbed onto a Bell, a Steam Whistle or a Job Board makes it speak only to the Coglings painted that colour. A dye in the other hand does the same for a Signal Whistle or a bell rung by hand.").define("paintTeams", true);
        LOST = b.comment("How many of a hundred abandoned mineshafts have a run-down Cogling in them that somebody left behind. Counts for places that are generated from now on. 0 = none.").defineInRange("lostCoglings", 50, 0, 100);
        CUBBIES = b.comment("A Cogling with no job walks to a free Cubby of its owner's within 16 blocks and sleeps in it until it gets work. Asleep it costs the server next to nothing.").define("cubbies", true);
        ALARM = b.comment("A Winding Dock powers a Redstone Lamp or a Nixie Tube on top of it while a Cogling within 24 blocks is stuck, blocked, run down or otherwise needs its owner.").define("dockAlarm", true);
        FERRY = b.comment("A Cogling with a Route that was recorded in a boat rows a boat along it, and loads and unloads a boat with a chest at its stops. Needs driveVehicles.").define("rowBoats", true);
        PORTER = b.comment("A Cogling with no job comes along with its owner when they hold a Lead out to it, and carries what it is handed.").define("porters", true);
        DIVE_TEAM = b.comment("While their ship lies still, Coglings with Sealed Joints leave it to work on marks of their card that are in the water, and come back before it sails. Needs climbBackAboard.").define("diveTeam", true);
        BRIGADE = b.comment("Haulers of one owner on copies of one card pass loads on to each other when they meet, so that each of them walks a part of the way.").define("bucketBrigade", true);
        TRADE = b.comment("A Hauler with an emerald in its hand sells what it carries to the villagers around the place it delivers to, and delivers the emeralds.").define("tradeWithVillagers", true);
        LAMPS = b.comment("A Mechanic puts torches from its marked inventories wherever the floor of its area is dark enough for monsters.").define("lightUp", true);
        REEF = b.comment("A Farmer with a Silk Touch tool cuts living coral where it stands close. In warm oceans it also grows more, with bone meal from where its harvest goes.").define("tendReefs", true);
        BRUSH = b.comment("A Farmer with empty hands brushes suspicious sand and gravel, if there is a brush where its harvest goes.").define("brushRelics", true);
        SPONGES = b.comment("A Mechanic with Sealed Joints and a sponge on its head dries out the flooded room at its mark with sponges from its marked inventories.").define("dryRooms", true);
        BREATH = b.comment("A Mechanic with Sealed Joints takes air from a Backtank that stands in its area to players who are running out of it under water.").define("bringAir", true);
        INK = b.comment("A Herder with Sealed Joints tickles the squid in its area, which each let go of an ink sac.").define("tickleSquid", true);
        DIG = b.comment("A Farmer with a pickaxe digs out the blocks that were marked whenever they have grown back: cobblestone, basalt, obsidian, ice, and crystals on a marked block. Which blocks is in the block tags dug and dug_beside.").define("digMarks", true);
        HIVES = b.comment("A Herder takes the honey from full hives in its area: into glass bottles from its marked inventories, or as combs with its shears.").define("tendHives", true);
        DOUSE = b.comment("Mechanics put out fires around their marks.").define("putOutFires", true);
        TOSS = b.comment("How many blocks far a Cogling can toss items: from the shore onto a ship, from a ship ashore, over a ditch it can't cross, and to where it is building.").defineInRange("tossRange", 9, 2, 32);

        b.pop().comment("Coglings that come along with a player. Whether they do at all is the setting porters.").push("party");
        PARTY_SIZE = b.comment("How many Coglings come along with one player at the same time.").defineInRange("partySize", 4, 1, 64);
        PARTY_PACE = b.comment("How many times as fast as it walks one runs that has fallen behind. 2.1 = as fast as a player sprints. It costs no more than walking.").defineInRange("partyPace", 2.1, 1.0, 6.0);
        PARTY_WIND_RANGE = b.comment("Turning the key of one in a party winds all of the party within this many blocks: they line up, each with its hands on the key of the next. 0 = everyone is wound by itself.").defineInRange("partyWindRange", 5, 0, 16);
        PARTY_WIND_MORE = b.comment("How much longer it takes to wind a party for each Cogling after the first. 0.25 = a quarter, so four take 1.75 times as long as one. 1 = as long as one after the other.").defineInRange("partyWindMore", 0.25, 0.0, 1.0);

        b.pop().comment("Cars and ships that Coglings take along a route.").push("routes");
        ROUTE_LENGTH = b.comment("The longest route that can be written on a card, in blocks.").defineInRange("longestRoute", 20_000, 16, 1_000_000);
        MOST_CARS = b.comment("How many cars of each player can be on their way at the same time. The others wait at a stop. 0 = no limit.").defineInRange("carsPerPlayer", 8, 0, 10_000);
        MOST_SHIPS = b.comment("How many ships of each player can be on their way at the same time. A ship under way keeps the part of the world around it loaded, about as much as a player standing there with a view distance of 3. 0 = no limit.").defineInRange("shipsPerPlayer", 2, 0, 10_000);
        AS_DATA = b.comment("Cars with nobody near them travel as a mere note, like Create's trains, and only turn up where someone can see them and at their stops. That takes next to no time from the server. Off: they really drive all the way and keep the world around them loaded.").define("carsTravelUnseen", true);
        AWAY = b.comment("Whether vehicles go on while their owner is not on the server. CARD: each Route card has a button for it. NEVER: they wait at their next stop until the owner is back, whatever the card says. ALWAYS: they all go on.").defineEnum("whileOwnerIsAway", Away.CARD);

        b.pop().comment("Rules for how Coglings behave in the world.").push("behavior");
        SONGS = b.comment("Three or more Coglings that work close together sometimes hum a tune. Everyone can turn it down with the volume of Note Blocks.").define("workSongs", true);
        QUESTS = b.comment("With FTB Quests installed, its book gets a chapter about Coglings. Takes effect when the world is opened the next time, or with /ftbquests reload quests. If the chapter has been edited in the game, the quest book has its own copy of it, which stays until it is deleted there.").define("questChapter", true);
        OPEN_GATES = b.comment("Coglings open doors and fence gates in their way, and close them again.").define("openGates", true);
        DRIVE = b.comment("Coglings can drive vehicles of other mods that let mobs drive them, and pump handcars.").define("driveVehicles", true);
        CLIMB_BACK = b.comment("Coglings that fall off a moving ship climb back aboard.").define("climbBackAboard", true);
        OWNER_ONLY = b.comment("Only the player who placed a Cogling, and whoever is on the same scoreboard team or in the same party of Open Parties and Claims, can give it work, change it, pick it up or hurt it. Operators always can.").define("ownerOnly", false);
        MOST_EACH = b.comment("How many Coglings each player can have in the loaded part of the world. 0 = no limit. Those that are there already stay.").defineInRange("mostPerPlayer", 0, 0, 10_000);
        CHAINS = b.comment("On a way of 24 blocks or more, a Cogling takes hold of a Chain Conveyor that turns at 32 RPM or more and goes most of it, where it can get on and off: at wheels with a floor two to five blocks below. Hanging on the chain costs its spring nothing.").define("rideChains", true);
        LIFTS = b.comment("Where no stairs lead to the floor a Cogling has to get to, it takes a Create elevator within 24 blocks that stops at both floors: it calls the cabin, steps in, sends it on and steps out.").define("rideElevators", true);
        PATS = b.comment("An empty hand on a fully wound Cogling pats it on the head: it wiggles and a few little cogs fly up. Changes nothing about its work.").define("pats", true);
        OVERWIND = b.comment("Whoever goes on winding a full Cogling, ten times in a row, overwinds it: it runs in circles for three seconds and sits down dizzy for three more. It loses nothing by it.").define("overwinding", true);
        HAT_TIPS = b.comment("Two Coglings that pass each other on their way tip their hats.").define("hatTips", true);
        WELCOME = b.comment("Coglings with nothing to do wave when their owner comes back after a day or more in the game away from them.").define("welcomeBack", true);
        CATCH = b.comment("Two Coglings with nothing to do that stand near each other throw a cog back and forth now and then. Only a picture: no cogwheel is used.").define("gamesOfCatch", true);
        FIRESIDE = b.comment("At night a Cogling with no job sits down at a lit campfire within 6 blocks, and gets up again in the morning or when it is given work.").define("campfires", true);
        TEA = b.comment("Coglings whose shift at a Job Board has just ended have a tea break together: they clink tiny oil cans. Only a picture.").define("teaBreaks", true);
        FIRST_DAY = b.comment("A Cogling that is put down for the very first time wears an L plate for a day in the game and salutes everybody it meets.").define("firstDay", true);
        WORK_PALS = b.comment("Two Coglings that have worked side by side for forty minutes become pals: now and then they give each other a high five after a delivery, and they sit together off shift.").define("workPals", true);
        PRESENTS = b.comment("Every two to four days in the game a Cogling with time to spare hands its owner a flower, a shiny pebble or a postcard from its route.").define("littlePresents", true);
        POOL_DAY = b.comment("By day a Cogling with Sealed Joints and no work now and then jumps into water nearby, floats there for a minute or two and comes back. Work ends it at once.").define("poolDay", true);
        GIVE_HANDBOOK = b.comment("Players get a Cogling Handbook together with their first Cogling.").define("giveHandbook", true);
        b.pop();
        SPEC = b.build();

        b = new ModConfigSpec.Builder();
        GOGGLE_INFO = b.comment("Show a Cogling's job, spring and load when you look at it with Engineer's Goggles.").define("goggleInfo", true);
        GOGGLE_MARKS = b.comment("Light up the places a Cogling works at when you look at it with Engineer's Goggles.").define("goggleMarks", true);
        STUCK_MARKS = b.comment("Show a small sign over a Cogling of yours that needs you, because it has run down or is stuck.").define("stuckMarks", true);
        CARD_OUTLINES = b.comment("Outline the marked blocks while you hold a Punch Card.").define("cardOutlines", true);
        CARD_HINTS = b.comment("Show what the card says about a machine when you look at it with a Punch Card in hand, and what is built into a Cogling when you look at it with an upgrade or Shears.").define("cardHints", true);
        IDLE_POSES = b.comment("Coglings with nothing to do sit down, look around, stretch, nod off, or dance to a jukebox. Only a picture: it changes nothing about their work.").define("idlePoses", true);
        SERVICE_PINS = b.comment("Coglings wear their best three service pins on the chest.").define("servicePins", true);
        NOISES = b.comment("How loud Coglings are, in percent: winding, steps, whirrs at work, and what they say for themselves. 0 = silent. Work songs and records go by the volume of Jukebox/Note Blocks instead.").defineInRange("noiseVolume", 100, 0, 100);
        TICKING = b.comment("Coglings tick quietly while the last fifth of their spring runs out. Only the nearest three can be heard, from a few blocks away.").define("ticking", true);
        FOOTSTEPS = b.comment("Coglings make a soft little whirr with each step. Only the nearest three can be heard, from a few blocks away.").define("footsteps", true);
        BATCHES = b.comment("Coglings that stand together are sent to the graphics card together, which is a good deal faster with a large crew. The picture is the same. Turn it off if Coglings ever look wrong with shaders or another graphics mod.").define("drawInBatches", true);
        CREW_GEAR = b.comment("Show what the crews of vehicles wear round the neck: a scarf on airships, a diving collar on submarines, a sailor collar on ships and a checked cloth in cars.").define("crewGear", true);
        WORN_ITEMS = b.comment("Show the flower, pumpkin or flower pot that a Cogling was handed to wear on its head.").define("wornItems", true);
        HOLIDAY_HATS = b.comment("On a few days of the year Coglings without a hat of their own turn up in season: red caps from 24 to 26 December, pumpkins from 29 to 31 October. It goes by the date of your computer.").define("holidayHats", true);
        DUCK_AND_COVER = b.comment("A Cogling that is no guard pulls a cardboard box over itself while a creeper is close. Only a picture: it goes on working underneath, and the box protects it from nothing.").define("duckAndCover", true);
        BUILD_DAY = b.comment("Every Cogling remembers the day it was made. On that day of the year it wears a party hat, unless it has a hat of its own. It goes by the date of your computer.").define("buildDayHats", true);
        UMBRELLAS = b.comment("A Cogling with nothing to do puts up a little umbrella while it stands in the rain. Only a picture.").define("umbrellas", true);
        CLIENT = b.build();
    }

    private CoglingsConfig() {}

    /** Falls back to the default while no world is loaded, for example when tooltips are indexed early. */
    public static <T> T get(ModConfigSpec.ConfigValue<T> v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static boolean allows(Job job) { return get(JOBS.get(job)); }

    /** Tension in a full spring. */
    public static int spring(long upgrades) {
        double more = Upgrade.MAINSPRING.isItselfIn(upgrades) ? get(SPRING_FACTOR) : Upgrade.SPRING.isItselfIn(upgrades) ? get(SPRING_PLAIN) : 1;
        return (int) Math.min(1e9, get(MAX_TENSION) * more);
    }

    /** Blocks. */
    public static int workRange(boolean lens) { return reach(get(WORK_RANGE), lens); }
    public static int dockRange(boolean lens) { return reach(get(DOCK_RANGE), lens); }
    /** How many times as far a guard looks. */
    public static double sight(boolean lens) { return lens ? get(LENS_SIGHT) : 1; }
    private static int reach(int blocks, boolean lens) { return lens ? Math.max(blocks, (int) Math.min(96, blocks * get(LENS_RANGE))) : blocks; }

    /** As far as the slider goes. */
    public static int fastestCrank() { return fastestCrank(true); }

    /** RPM; never more than Create lets any shaft turn, and always a step of the slider. */
    public static int fastestCrank(boolean speedometer) {
        int most = speedometer ? Math.max(get(CRANK_FASTEST), get(CRANK_PLAIN)) : get(CRANK_PLAIN);
        if (AllConfigs.server().specification.isLoaded()) most = Math.min(most, AllConfigs.server().kinetics.maxRotationSpeed.get());
        return Math.max(WorkCard.SPEED_STEP, most / WorkCard.SPEED_STEP * WorkCard.SPEED_STEP);
    }

    /** Tension per tick for turning a Hand Crank this fast. */
    public static double crankCost(int rpm) { return get(CRANK_COST) * Math.pow(rpm / 32.0, get(CRANK_HASTE)); }

    /** SU that a Cogling makes at a Hand Crank at this speed. */
    public static int crankPower(int rpm) { return (int) Math.round(rpm * BlockStressValues.getCapacity(AllBlocks.HAND_CRANK.get()) * get(CRANK_OUTPUT)); }

    /** Seconds that an ordinary Cogling cranks at this speed before it goes to a dock, or -1 when it never has to. */
    public static int crankSeconds(int rpm) { double cost = crankCost(rpm) * 20; return cost <= 0 ? -1 : (int) Math.min(1e6, get(MAX_TENSION) * (1 - get(LOW_TENSION)) / cost); }

    /** What Maintenance gives to one that ran down, and what a Winding Pack keeps for the one who wears it. Less where the config makes springs small. */
    public static int gift() { return Math.max(50, Math.min(get(GIFT), get(MAX_TENSION) / 8)); }

    /** Tension per tick from a dock into a Winding Pack: more than into a spring, or a mechanic would stand there for minutes. */
    public static int packRate() { return 4 * windingRate(); }

    /** Tension that a dock hands over per tick, so that an ordinary Cogling is full after the time set. */
    public static int windingRate() { return windingRate(0); }

    /** A Mainspring holds more and takes it faster, so that it is full after the same time. */
    public static int windingRate(long upgrades) { return (int) Math.max(1, Math.ceil(spring(upgrades) / (get(DOCK_SECONDS) * 20))); }
}
