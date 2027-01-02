<h1 align="center">Create: Coglings</h1>

<p align="center"><img src="docs/images/banner.png" alt="Brass and copper Coglings lined up under the title: Coglings, little wind-up workers for your Create builds"></p>

<p align="center">
<b>Minecraft 1.21.1 · NeoForge 21.1.219 or newer · Create 6.0.10 or a newer 6.0.x</b><br>
<a href="docs/GUIDE.md">Full guide</a> · <a href="docs/CREWS.md">Crewing ships and machines</a> · <a href="CHANGELOG.md">Changelog</a>
</p>

Show a Cogling its job with a Punch Card and it hauls, cranks, farms, fishes, guards and even flies your airship, until its spring runs down. [Create](https://modrinth.com/mod/create) is the only mod it requires. It is needed on the server and by every player.

## Getting started

<img src="docs/images/start.png" alt="Four steps with the recipes: craft a Cogling, wind it up, punch a card, hand it over">

1. Craft a **Cogling** and place it. It starts wound down.
2. Wind it: hold right-click with an empty hand, or build a **Winding Dock**. The dock runs on rotation or furnace fuel, and Coglings walk to it on their own.
3. Right-click the air with a **Punch Card** to choose the job, then right-click blocks to mark them.
4. Right-click the Cogling with the card. You keep the card, so one can brief a whole crew.

The Cogling Handbook, a picture book you get with your first Cogling, explains every job in short steps. Ponder scenes show how everything works, and Engineer's Goggles show what each Cogling is doing.

## Ten jobs

<img src="docs/images/jobs.jpg" alt="A picture of each job: haul, crank, harvest, gather, maintenance, guard, herd, fish, operate and route">

**Fair power:** one Cogling at a Hand Crank makes 512 SU at 32 RPM, twice what a player does, and has to be wound in return. Coglings also bring you what you order from a stock network, feed Blaze Burners, conduct trains and mind a Stock Ticker, [all with nothing but Create](docs/GUIDE.md#stokers-conductors-shopkeepers-and-merchants), and up to four [travel with you](docs/GUIDE.md#the-party-coglings-that-travel-with-you). What each job can do and what it needs is [in the guide](docs/GUIDE.md#how-it-works).

## Upgrades and specialists

<img src="docs/images/upgrades.png" alt="The thirteen upgrades and what each does, shown on a Cogling: Precision Mainspring, Cargo Frame, Crank Speedometer, Farsight Lens, Quickstep Gears, Brass Plating, Grip Soles, Sealed Joints, Tank Pack, Winding Pack, Signal Whistle, Duty Roster and Pocket Jukebox">

Forty-eight upgrades: three of any kind fit into one Cogling, and the equipment its trade needs, such as Brass Plating for a Guard, has a slot of its own. Not in the picture yet are the Crafting Kit, with which a Cogling makes what you order on an Order Pad, and the newest: a Throwing Arm that tosses deliveries across a river, Spring Heels for hopping fences, a Little Water Wheel that winds its wearer in the rain, and some thirty more. Recipes and exact numbers: [upgrades in the guide](docs/GUIDE.md#upgrades). The Pocket Jukebox also plays records you press yourself, with [five tunes of the Coglings' own](docs/GUIDE.md#music).

**Specialists.** Craft a special tool for a trade, and your Cogling becomes a specialist, almost seventy kinds so far. A Guard with a Bulwark is a Shieldbearer. A Medic with a Flask Sling throws you potions in the middle of a fight. A Farmer turns into a Sower or a Forager, a Miner into a Prospector, a Builder into a Stonemason. A Postie sends you paper gliders, a Porter hands you a new pickaxe when yours breaks, a Butler brings you lunch at work, a Stocktaker tells you what runs low, a Ferryman comes when you wait at the landing, and a Conductor holds the train while you run for it. Specialists get better by working: five ranks, a choice of two talents on most of them, and a move of their own on the last. Talents build on each other, and the screen says what goes well together. However you move a Cogling, it forgets nothing. [Specialties in the guide](docs/GUIDE.md#specialties)

## Build your own look

<img src="docs/images/look-menu.png" alt="The look screen: a Cogling dressed as a squire beside a choice of heads, and the same Cogling beside the dyes and metals">

Pick one of 16 ready-made looks or 106 sets, or mix your own from 106 heads, 106 torsos, 106 legs and 106 arms. Each part takes its own dye and metal, or Sync colors keeps them all in step.

Right-click the air with a Cogling in your hand, or a placed one with a Brush, to open the screen. Looks cost nothing, and they all work the same.

## Crews and vehicles

<img src="docs/images/crews.jpg" alt="Coglings crewing an airship, driving a car, steering a boat and pumping a handcar">

Apart from trains, vehicles come from other mods, listed under [Works well with](#works-well-with). Coglings also crew submarines and walkers. How to crew each kind of craft: [docs/CREWS.md](docs/CREWS.md).

## Settings
Nearly everything can be changed in the game: Mods, Create: Coglings, Config. All of it is listed [in the guide](docs/GUIDE.md#settings).

## Works well with
None of these are needed. JEI and Jade; Sable with Create: Aeronautics and Simulated (moving ships); Deep Seas; High Seas; Let It Walk; Dash Panels; Automobility; TFMG; Create: New Age; Steam 'n' Rails; Create: Enchantment Industry; Create Big Cannons; CC: Tweaked; Farmer's Delight; Open Parties and Claims; Xaero's Minimap and JourneyMap; Immersive Melodies; Ribbits; Tide. With FTB Quests, the quest book gets a [chapter about Coglings](docs/GUIDE.md#the-chapter-in-ftb-quests). Machines of other mods mostly work without special support, through their levers, buttons, number boxes and block states.

## Updating
Worlds from 1.0.0 load as they are: Coglings keep their cards, looks, upgrades and cargo. Energy left in a Battery Pack becomes winding, and two settings start over under a new name (see the [changelog](CHANGELOG.md)). Make a backup first, as with any mod. The server and every player need the same version.

## Something wrong?
Please [open an issue](https://github.com/not-etan/Create-Coglings/issues) with the version of this mod, of NeoForge and of Create, what you did, and `logs/latest.log`.

## For other mods and data packs
Machines can offer their own settings to Coglings through the capabilities in `net.coglings.api`. Data maps and block tags cover the rest, see the [guide](docs/GUIDE.md#for-other-mods-and-data-packs).

## Building
The build is a Bash script (Git Bash on Windows) and downloads nothing. It needs JDK 21 and a Prism Launcher installation with NeoForge 21.1.268, plus a mods folder with Create and the supported mods it is compiled against. The exact jars are listed in `tools/env.sh`.

1. Write the path of that mods folder into `tools/env.local.sh`: `MODS="C:/path/to/minecraft/mods"`
2. Run `bash build.sh`. The jar ends up in `build/`.

Textures, models and Ponder scenes are drawn by the Java programs in `tools/`, and `tools/QuestGen.java` writes the quest chapter. Change them there, not in the pictures: the build writes the Cogling's models and sheets and the Ponder scenes again each time.

## License and credits
[MIT](LICENSE): use it in any modpack, change it, share it. All textures, models, sounds and tunes were made for this mod by the programs in `tools/` and the code itself; nothing is taken from Create, from other mods or from resource packs.

The mod was written with the help of Claude, an AI model. Coglings is an add-on and is not affiliated with the Create team.
