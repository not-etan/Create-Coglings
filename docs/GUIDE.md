# Create: Coglings, the full guide

Small wind-up brass workers for Create (Minecraft 1.21.1, NeoForge, Create 6.0.10 or a newer 6.0.x).
Works on its own with Create. Needed on the server and by every player.
Extra support when present: Jade, JEI, Sable with Create: Aeronautics/Simulated (moving ships), Deep Seas (submarines), High Seas (boat engines), Let It Walk (walkers), Dash Panels, Automobility, TFMG, Create: New Age, Steam 'n' Rails, FTB Quests. Other mods' machines work through their levers, buttons, number boxes and block states without special support.

## The Cogling Handbook

You get one with your first Cogling; a lost one is made from a book and a cogwheel. It explains everything below in short steps with pictures, so read that first and come here for the numbers.

- Right-click to open it where you left off. Type on its first page to search.
- Right-click a Cogling with it: it opens at the trouble that one is in, or at its trade.
- The question mark on a Punch Card opens it at the chosen job. Close it, and you are back at the card.
- "Watch it" plays the Ponder scene. "Read more" has the finer points. The third tab is [My crew](#big-crews-the-job-board-and-my-crew).
- Pages about Driver, Captain, Engineer, Deckhand and Grip Soles are there only with the mods they need.
- Setting: `giveHandbook` (on).

## How it works
1. Craft a **Cogling** and place it. It starts wound down.
2. Wind it: hold right-click with an empty hand, or let it use a **Winding Dock** (shaft from behind, or furnace fuel).
3. Right-click the air with a **Punch Card** to choose what it should be, right-click blocks to mark them, then right-click the Cogling with the card.

**Choosing.** The card shows eight groups, and in the chosen group one hat for each trade. The text below says what that trade does and what it needs. A card without marks also takes a hint: the first block you click, such as farmland, a log or a Hand Crank, chooses a trade that fits. A kind of mark that the trade still lacks is named in red. What is rarely needed is behind the button with the three dots, as a list to tick; the button turns gold when something in it is switched on.

Driver and Captain are only on the card when there is a mod with cars or ships for them.

**Marks.** The colour of a mark says what it is for. Blue: things are taken from here. Orange: things are brought here. Green: work is done here, or around here. Red: a signal to watch. Purple: a seat. On Hauler, Herder and route cards the first container you click turns blue and the second orange, and further ones turn blue. Click a mark again to change its colour, and once more to take it off; sneak and click takes it off at once. On the jobs with an area, mark one block in the middle and choose the size on the card; to mark a container as the middle, sneak while you click.

| Group | Trade | What it does |
| --- | --- | --- |
| Farm | Farmer | Cuts and replants ripe crops around a mark, picks berries and leaves the plant, cuts kelp and sea pickles |
| | Herder | Feeds, breeds, shears and milks animals around a mark, keeps as many of each kind as you set |
| | Wrangler | Leads animals that got out back into the pen, and does nothing else |
| | Angler | Fishes with a rod you hand it, from a bank, a dock or a seat. About one bite in three is landed |
| | Forester | With an axe in its hand, fells whole trees and plants a sapling where each stood |
| | Reefkeeper | With a Silk Touch tool, cuts coral where it stands close, and grows more with bone meal |
| Build & Dig | Builder | Builds what a Schematic shows |
| | Wrecker | Takes down what a Schematic shows and sorts the blocks into chests |
| | Miner | With a pickaxe in its hand, digs out marked blocks that grow back |
| | Paver | Turns a way you walked into a road, with lamps and small bridges |
| | Relic Hunter | Brushes suspicious sand and gravel |
| Upkeep | Mechanic | Winds Coglings that ran down, with a Winding Pack also those at work before they run down, repairs damaged ones with andesite alloy, mends a submarine's hull, rebuilds what explosions, monsters and fire destroyed, puts out fires, lights dark corners |
| | Sweeper | Collects dropped items and packages around a mark |
| | Lamplighter | Lights dark corners and does nothing else |
| | Firefighter | Puts out fires and does nothing else |
| | Gardener | Sweeps snow off paths, mends trampled fields, replants flower beds, feeds a Composter |
| | Polisher | Scrapes copper clean and waxes it |
| | Mopper | Dries flooded rooms and does nothing else |
| | Quartermaster | Mends worn tools and armor at an Anvil and keeps the crew around it in tools |
| Serve | Steward | Takes orders at a table and brings food and drink |
| | Cook | Makes what the steward's guests order |
| | Merchant | With an emerald in its hand, sells what it carries to villagers |
| | Stock Keeper | Sits beside a Stock Ticker and hands out what is in stock. Needs no card |
| Transport | Conductor | Runs a train by its Schedule. Needs no card |
| | Driver, Rower | Go from stop to stop along a way you recorded, by car or by boat, with cargo |
| | Captain | Steers a ship along a recorded way |
| | Engineer | An Operator aboard a ship: sets throttles, burners and valves. It is not on the card, because the name comes from where it works |
| | Deckhand | A Hauler aboard a ship. Not on the card either |
| | Yardmaster | Gives cars, boats and ships a free berth and waves them in and out |
| Guard | Guard | Fights monsters around a mark with the weapon you hand it (right-click) or its fists, patches itself up with andesite alloy from a marked chest. Needs Brass Plating |
| | Spudslinger | A guard with a Potato Cannon |
| | Tide Watcher | Brings air to divers and does nothing else |
| | Medic | Heals hurt players, pets and villagers near its mark with potions, food and bandages, and does nothing else |
| Deliver | Hauler | Moves items from "take" marks to "deposit" marks. 16 per trip, 64 with a Cargo Frame |
| | Postie | Brings packages to whoever they are addressed to, and sorts things into the containers that hold them already |
| | Porter | Not on the card: without one, and with a Cargo Frame, comes along with you and carries your things |
| | Runner | Goes from stop to stop along a way you recorded on foot, with cargo in its arms |
| Machines | Operator | Puts machines at the settings you showed it, or presses them, on a timer, on a signal, or step by step |
| | Cranker | Turns a Hand Crank at the speed set on the card: 512 SU at 32 RPM |
| | Stoker | Keeps burners, furnaces and docks fed |
| | Crafter | With a Crafting Kit, makes what you order on an [Order Pad](#orders-and-packages) |

Some trades share one kind of job, so a tool still says more: hand a Farmer an axe and it becomes a Forester. Cards written before the groups existed go on working.

**Amounts.** Hold a Hauler card, sneak and turn the mouse wheel over a mark. On an orange mark the number is how many of each item the Cogling keeps there: it stops at that number and comes back once a quarter of it is gone. On a blue mark it is how many of each item it leaves behind. Down to nothing again means no limit. A chest with 16 coal beside the furnace, or the last stack of wheat left for the bread: that is what it is for.

**Sorting.** Tick "Sort things" behind the three dots of a Hauler or Sweeper card; Postie, Steward, Cook and Crafter always do it. Each item then goes to the marked container that already has some of it, a new kind of item gets an empty container, and only when there is neither does it go wherever there is room.

**Bucket brigade.** Give two or more Haulers copies of one card, and they share the way: each has a place along it, the one at the front fetches, and loads are thrown from one to the next. You have nothing to set up, and when one leaves for a Winding Dock the others close the gap. A line brings about a sixth more than the same Haulers walking alone. It takes at least eight blocks from the "take" mark to the "deposit" mark and four for each Hauler, all on solid ground, and one place to take from and one to bring to (several marks within eight blocks count as one). Sorting cards, Merchants and ships don't form lines, and whoever wears a Catcher's Mitt or a Sorting Satchel works in its own way beside the line. Where a wall keeps two from seeing each other, those that missed a load go on alone for two minutes. Setting: `bucketBrigade`.

**Two corners.** Tick "Area between two marks" behind the three dots of a Farmer, Sweeper or Herder card. Instead of a middle and a size you mark two opposite corners, and the area is exactly what lies between them, even long and narrow. A card can hold several such areas, two marks each. Taking off one corner takes off its partner too.

**Seeing the marks.** Look at a Cogling with Engineer's Goggles on, and the places it works at light up as they do with the card in hand (display setting `goggleMarks`).

**When a Cogling just stands there.** Right-click it with an empty hand, or look at it with Engineer's Goggles on: it says what is wrong and what would help. Most often it is wound down, a mark is more than 48 blocks away, or the place it delivers to is full. A small sign floats over your own Coglings when they need you: a key over one that has run down, an exclamation mark over one that is stuck (display setting `stuckMarks`).

The card stays with you: it copies its job into the Cogling, so one card can brief any number of them. Sneak + card copies a Cogling's job onto the card.

Controls: sneak + empty hand clears the job, wrench pauses, sneak + wrench picks the Cogling up (also out of a seat, a cart or a ship; one on a Lead is let off it first), dye repaints, andesite alloy repairs.

**A Cogling before you have brass.** About half of all abandoned mineshafts have one sitting in them, run down and dented, with a lantern beside it. It is yours as soon as you touch it, and you get the Punch Card it still had. Wind it with an empty hand and mend it with andesite alloy. Nothing can harm it until it is found. Only in parts of the world that are new since this version. Setting: `lostCoglings`.

## Cranking speed
A slider on the card goes from 8 to 64 RPM in steps of 8 (drag, click, mouse wheel or arrow keys). Up to 32 any Cogling can do it, above that it needs a **Crank Speedometer**; without one it turns at 32.

| RPM | SU while cranking | Tension per tick | Cranks per winding | Average of one Cogling after its own dock | Two on one crank |
| --- | --- | --- | --- | --- | --- |
| 8 | 128 | 1 | 16:00 | 108 | |
| 16 | 256 | 2 | 8:00 | 207 | |
| 24 | 384 | 3 | 5:20 | 298 | |
| 32 | 512 | 4 | 4:00 | 380 | 444 |
| 40 | 640 | 5 | 3:12 | 455 | |
| 48 | 768 | 6 | 2:40 | 521 | 653 |
| 56 | 896 | 7 | 2:17 | 616 | |
| 64 | 1024 | 8 | 2:00 | 685 | 867 |

The averages were measured in the game over 21,000 ticks each. None of them ran down.
- **SU grows with the speed, but so does what machines take.** In Create both are "per RPM", so a faster crank drives about the same number of machines, only faster. To drive more machines, gear the shaft down (small cogwheel on the crank, large one on the machines): half the speed, and each machine takes half the SU.
- **Twice the RPM costs twice the winding** (`costOfSpeed` 1): every winding gives the same power at any speed, a fast Cogling only gives it sooner. Set it higher to make speed less worthwhile.
- **A lone fast Cogling is away at the dock more often,** which is why 64 RPM averages 80% more than 32 and not twice as much. Let two share one crank if the shaft should keep turning.
- **On a shaft that already turns,** the fastest source sets the speed and every crank adds its own SU. A crank slower than the shaft still helps with its own share.
- 64 RPM is still a medium speed for Create: machines that need a fast shaft (100 RPM) need gearing up, as before.
- A player who takes over the crank gets the player's 32 RPM and 256 SU.

## Upgrades
Right-click a Cogling with an upgrade to build it in. It has three slots (`slots`), and **one more just for equipment** (`equipmentSlot`).

Equipment is what some trades can't work without, such as Brass Plating for a Guard, so needing it costs nobody an upgrade. A second piece of equipment takes one of the three slots. A Cogling that lacks its equipment stands still and names it, in the goggles, in Jade and when you right-click it with an empty hand.

With an upgrade in your hand, a line above the hotbar says whether it fits the Cogling you look at, and with Shears which one would come off (display setting `cardHints`). Shears take the last one off again and give it back. A pack that isn't empty only comes off while you sneak, and what is in it is lost. A herder without Shears keeps the first pair for the sheep, also when herding is its spare-time job. All of them show on the body, in goggles, Jade and the item's tooltip.

| Upgrade | Effect | Made of |
| --- | --- | --- |
| Mainspring | half as much winding again, and a dock fills it in the same time | 4 iron sheets, andesite alloy |
| Precision Mainspring | twice the winding, and a dock fills it in the same time | Mainspring, Precision Mechanism, 2 brass sheets |
| Cargo Frame | 64 items per trip instead of 16 | wooden barrel, 2 brass sheets, 5 andesite alloy |
| Precision Cargo Frame | 128 items per trip, but with more than 64 it takes 3 seconds longer to load and walks at 60% of its pace. For ways of 16 blocks and more; on short ones a Cargo Frame is quicker. A Porter carries eight stacks. Takes the place of a Cargo Frame or Sorting Rack | Cargo Frame, Precision Mechanism, 2 brass sheets |
| Crank Speedometer | cranks at up to 64 RPM instead of 32 | Speedometer, 3 brass sheets, electron tube |
| Farsight Lens | works up to 96 blocks away instead of 48, looks 64 blocks far for a dock instead of 32; guards notice monsters from half as far again, and a Spudslinger shoots a third farther | spyglass, polished rose quartz, 2 brass sheets |
| Quickstep Gears | walks 50% faster, for 25% more winding per second, so 17% less per block | cogwheel, large cogwheel, copper sheet, brass sheet |
| Flywheel Drive | walks 15% faster each second without a stop, up to 80%; the best legs for ways of 50 blocks and more. Takes the place of Quickstep Gears | flywheel, cogwheel, 2 brass sheets |
| Rail Rollers | rolls along minecart rails twice as fast, for half the winding per block, and takes them where that is quicker. Anywhere else it walks as usual. The best legs for one long way that stays the same. Take the place of Gears, Flywheel Drive or Spring Heels | 2 iron sheets, rail, 2 shafts |
| Hasty Spring | walks and guards 30% faster above half wound, 20% slower below, and goes to a dock sooner. Takes the place of a Mainspring | blaze powder, 2 brass sheets, 2 copper sheets |
| Throwing Arm | throws 16 items at a time up to 16 blocks, where that is quicker than walking, also across a river | Brass Hand, cogwheel, brass and copper sheets |
| Precision Throwing Arm | throws up to 24 blocks, also in a high arc over a wall or a house, where there is room above. Takes the place of a Throwing Arm | Throwing Arm, Precision Mechanism, 2 brass sheets |
| Spring Heels | leaps over fences and up ledges 3 blocks high, for 20 winding a leap. Take the place of Quickstep Gears or a Flywheel Drive | 2 andesite alloy, 2 slimeballs, 2 iron sheets |
| Drop Parasol | floats down from cliffs and roofs up to 32 blocks high instead of walking around. At work only where it also finds a way back up; in a party it follows you down any cliff | 3 wool, feather, stick |
| Sorting Rack | up to 8 kinds of things on one trip, 32 items in all. Takes the place of a Cargo Frame, which carries more of one kind | 6 planks, 2 brass sheets, chest |
| Extendo Arms | reach 4 blocks for levers, plants and blocks, also from a seat | Brass Hand, 2 piston extension poles, 2 brass sheets |
| Crew Toolbox | holds a stack each of four kinds. Mates within 8 blocks take blocks, ammunition or potions from it, and it fills up at marked chests it passes | 2 leather, brass sheet, 2 iron sheets, chest |
| Ender Pouch | what it gathers, harvests or hauls lands in your Ender Chest | 2 string, brass sheet, 3 leather, Ender Chest |
| Precision Ender Pouch | also takes what it needs for its work out of your Ender Chest: blocks for a Builder, ammunition for a Spudslinger, potions for a Medic. Never anything rare, enchanted or named, and only while you are in the game. Takes the place of an Ender Pouch | Ender Pouch, Precision Mechanism, 2 brass sheets |
| Belly Furnace | smelts what it gathers, harvests or hauls before it goes into the chest: 20 things a minute, 8 to a piece of coal. Right-click with coal to fill it. It leaves cobblestone, stone and logs alone | 5 iron sheets, furnace |
| Precision Belly Furnace | does the same without coal, for 150 winding each. Takes the place of a Belly Furnace | Belly Furnace, Precision Mechanism, 2 brass sheets |
| Hand Press | presses nine of a kind into a block before it puts them down, together with those in the chest. Only what can be taken apart again | shaft, 2 andesite alloy, 3 iron sheets |
| Scrap Hatch | throws away what is on its list when no chest has room for it, instead of waiting. Right-click with a List Filter or Attribute Filter to give it the list. What it throws away is gone for good | wooden trapdoor, barrel, 2 iron sheets |
| Lamp Belt | puts up torches where a runner's route or a guard's patrol is dark; holds 32 | 3 torches, 2 leather, iron sheet |
| Magnet Coil | draws in what lies within 4 blocks, if its job has a use for it | iron sheets, copper sheet, redstone |
| Precision Magnet Coil | draws in what lies within 8 blocks, also out of holes and water where nobody can walk. What a player threw down it leaves for ten seconds. Takes the place of a Magnet Coil | Magnet Coil, Precision Mechanism, 2 brass sheets |
| Wrist Shield | stops arrows and tridents that come from the front, for 15 winding each, so nobody behind it is hit either. Nothing against claws and swords | shield, brass sheet, 2 leather |
| Breeze Bellows | blows away monsters within 3 blocks, every four seconds, without hurting them. Whoever stands beside it takes about half the harm. A Guard with a sword saves it for bursting creepers | breeze rod, 3 leather, 5 planks |
| Tin Cat | creepers keep 6 blocks away from its wearer, and phantoms leave everybody within 16 blocks alone | 4 zinc ingots, raw cod, string |
| Signal Whistle | calls guards and mechanics from up to 32 blocks away; in your hand it works like a bell | 3 brass sheets, copper sheet, string |
| Precision Signal Whistle | also calls a Medic when somebody is hurt, a Firefighter when something burns, and a Builder when a creeper has left a hole, within 8 blocks of its wearer. They come even if their own cards say nothing about that place. Takes the place of a Signal Whistle | Signal Whistle, Precision Mechanism, 2 brass sheets |
| Duty Roster | holds a second card, for when there is nothing to do on the first | 2 Punch Cards, Clipboard, brass sheet |
| Precision Duty Roster | also holds a card for the night ([Two jobs](#two-jobs-and-service-pins)). Takes the place of a Duty Roster | Duty Roster, Precision Mechanism, 2 brass sheets |
| Link Antenna | right-click a Redstone Link with it first: all Links with the same two items are on while the Cogling works, or while a Guard fights | electron tube, Redstone Link, brass sheet |
| Throttle Valve | right-click a Redstone Link with it first: the signal sets its pace, from 30% slower to 60% faster. Also turns a Hand Crank slower or faster, and stops it without a signal | red dye, Fluid Valve, Redstone Link, 2 brass nuggets |
| Little Boiler | burns coal when its spring is down to 40%, and winds itself with it: 4,800 a piece, as much as four minutes of walking. Right-click with coal to fill it. One that has run down gets up again | fluid pipe, 4 copper sheets, bucket, campfire |
| Little Water Wheel | winds itself: in the rain as much as walking costs, in or beside flowing water as much as cranking at 32 RPM costs. One that has run down gets up again | 4 planks, 4 wooden slabs, brass sheet |
| Pocket Lightning Rod | under the open sky it draws lightning from 48 blocks around. That does no harm and winds all your Coglings within 12 blocks | Lightning Rod, brass sheet, leather |
| Ender Tether | a Cogling that breaks wakes up at its Winding Dock with everything it had, but nearly run down | Precision Mechanism, ender pearl, 2 popped chorus fruit, brass sheet |
| Sturdy Casing | one more slot, and takes none itself; one fits in each Cogling | on an assembly line: sturdy sheet, then another, a Precision Mechanism, a brass sheet, and a press |
| Pocket Jukebox | plays records, and each has a mood that helps your Coglings within 12 blocks ([Music](#music)) | jukebox, 2 brass sheets, copper sheet, cogwheel |
| Precision Pocket Jukebox | holds a record of each mood and plays the one that fits ([Music](#music)). Takes the place of a Pocket Jukebox | Pocket Jukebox, Precision Mechanism, 2 brass sheets |

**Coal** for a Little Boiler and a Belly Furnace is in the same box, up to 64 pieces of coal or charcoal. It fills up at marked chests it passes, from a mate's Crew Toolbox and from what it carries itself. Shears give the rest back.

**Precision** upgrades are made from the simple one and a Precision Mechanism, and take its place. Each does something the simple one can't.

| Equipment | Effect | Made of |
| --- | --- | --- |
| Brass Plating | +6 hearts, +5 armor; every Guard and Spudslinger needs it | 7 brass sheets, iron sheet |
| Crafting Kit | makes what you order with an [Order Pad](#orders-and-packages), at the benches marked on its card; every Cook and Crafter needs it | Crafting Table, Brass Hand, 2 brass sheets, cogwheel |
| Sealed Joints | swims, up and down as well, as fast as it walks; works at marks in open water; no current moves it; every Mopper and Tide Watcher needs them | 4 dried kelp, 2 copper sheets, slimeball |
| Tank Pack | carries fluids for a Hauler: 12 buckets of one kind | Fluid Tank, 2 copper sheets, 2 leather |
| Winding Pack | for a Mechanic: holds 48,000 winding from a dock and winds others with it where they work, about four of them from half to full | copper ingot, zinc ingot, 4 brass sheets, block of redstone, electron tube |
| Grip Soles (only with Sable) | holds on to a deck tilted up to 70 degrees and works what it reaches from there; no knockback | 2 leather, 2 slimeballs, copper sheet |

There is only room for one pack: Tank or Winding. One spring and one kind of legs fit at a time as well: put in the other one, and the old one comes back to you.

However much you combine, gears, springs, music and talents together make a Cogling walk 2.1 times as fast at most (`fastestWalk`), and what they add is paid for in winding. In a traveling party none of it counts.

Good pairs: Precision Cargo Frame + Quickstep Gears for a Hauler with a long way, Precision Ender Pouch on a Builder who mends things far from any chest, Precision Duty Roster + Brass Plating for a Farmer who stands guard at night, Precision Signal Whistle for a Farmer at the edge of the village, Precision Pocket Jukebox on a guard among its crew, Spring Heels + Drop Parasol for somebody who goes up and down cliffs, Cargo Frame + Rail Rollers from a mine to a store, Breeze Bellows + Glue Pot, or just Bellows on a Spudslinger, who shoots best at a distance, Precision Magnet Coil + Ender Pouch + Scrap Hatch for a Sweeper who cleans up under a big farm, Wrist Shield + Tin Cat for a companion on a journey at night, Belly Furnace + Hand Press, so that a Miner brings home blocks of iron, Belly Furnace + Little Boiler with one load of coal for both, Magnet Coil + Scrap Hatch for a Sweeper who never stands still, Link Antenna + Throttle Valve for a crew that runs on Redstone, Little Water Wheel for a cranker beside a stream, Ender Pouch + Magnet Coil for a Sweeper far from home, Throwing Arm + Cargo Frame for deliveries of up to 24 blocks, Flywheel Drive + Cargo Frame for longer ones, Speedometer + Mainspring for a cranker (half the trips to the dock, about 9% more power on average at 32 RPM and 17% at 64), Frame + Gears for a carrier, Lens + Gears for a big farm, Sealed Joints + Brass Plating for a wet and dangerous place (one of them in the slot for equipment).

**Winding Pack.** It makes a Mechanic the one who keeps a crew running. When there is nothing else to do it goes to a Winding Dock and fills the pack, then winds everyone around its mark who is down to half a spring, whoever has least left first. They go on working meanwhile; someone who is walking stops for a moment. Crankers need not leave the crank for a dock any more: measured in the game over 20 minutes, four crankers with one mechanic and a dock at 64 RPM were at work 98 to 99.9% of the time, and 86% without the pack.
- **What it holds:** 48,000 winding, two full springs (`packWinding`). Four crankers at 32 RPM use that up in a little over 2 minutes, so the mechanic is back at the dock regularly, and a Precision Mainspring takes twice as much to fill.
- **Where it comes from:** all of it is paid for at the dock. A dock at 32 RPM makes enough for two crankers, at 64 RPM for four. The mechanic leaves the last quarter of the dock's spring for others, and goes away when somebody else needs the dock.
- **For its wearer** it is only a reserve: below 10% it winds itself once with up to 3,000, enough for the way to a dock. That much always stays in the pack. On any other job a Cogling takes only this reserve along. To run longer there is the Precision Mainspring.
- It no longer carries FE. Energy left in a pack from before becomes winding, 1 for every 10 FE.

**Sealed Joints.** Four good uses: a kelp farm (a Farmer cuts kelp from three blocks up and leaves the root; dried, it is fuel for your docks), a Sweeper over a pond or a drop farm with water, chests and machines under water, and haulers whose way would lead round a lake. Without them a Cogling sinks and walks along the bottom, and that stays so. With them it takes the straight way through the water, also where there is no floor, picks up things that float, and climbs out by itself at a bank up to one block high. Its winding key is the propeller. Swimming costs as much winding as walking, and one that runs down in the water floats up to where you can reach it. A Cogling that belongs to a ship still climbs back aboard. Setting: `swimSpeed`.

**Signal Whistle.** A Cogling with one blows it when a monster is within 10 blocks. Up to three of your guards within 32 blocks come, also from outside their own area, for at most 30 seconds, and then go back to their posts. A guard with a whistle only calls for help against three or more, or when it is badly hurt. It also whistles when it has run down or is below half its health: one of your Mechanics comes, and if there is none you get a short message with its position. All of them have to be on the same ship, or on the ground. In your own hand the whistle works like a bell on the wall: right-click for a break or back to work, sneak and right-click for roll call. Setting: `whistleRange`. When several of them see the same monster, only one whistles. In a traveling party the whistle calls the bodyguards who came along, and guards near the way.

With a Precision Signal Whistle it looks 8 blocks around itself for more than monsters: players, villagers and pets below 80% of their health, fire, and holes that creepers and other blasts have left. The nearest of your Medics, Firefighters or Builders within the whistle's range comes over and treats that place for 30 seconds as if it were marked on its card, then goes back to its own. They need what they always need, so a Builder brings the blocks from its own chest. You read who is coming, and where to.

### Specialties
A specialty is equipment that makes a Cogling a specialist at its trade, and it gets better the longer it works. It sits in the slot for equipment and counts as the equipment it is made from: a Bulwark is Brass Plating as well.

Right-click a Cogling with a Brush and choose **Upgrades**. Without a specialty you see what its trade can become, with one its talents. Built into a Cogling of another trade it is only what it was made from.

| Trade | Specialty | Becomes | What it does |
| --- | --- | --- | --- |
| Guard | Bulwark | Shieldbearer | Monsters within 8 blocks that are after others of your crew turn to it, and it blocks blows and arrows from the front. Strikes more slowly |
| Guard | Ram Plate | Tackler | Runs at monsters 5 to 16 blocks away, archers first. The blow at the end counts twice and throws them back |
| Guard | Whirligig | Whirler | Spins and hits everything within 2.5 blocks, then is dizzy for a moment |
| Spudslinger | Long Barrel | Sharpshooter | Stays at its post and hits 2.5 times as hard from up to 24 blocks away |
| Spudslinger | Wide Barrel | Scattershot | One shot hits up to four monsters within 7 blocks, with a potato for each |
| Spudslinger | Glue Pot | Gluethrower | Its shots do half the damage and glue a monster to the ground for three seconds |
| Farmer, Forester, Reefkeeper, Gardener | Seed Drill | Sower, Tree Planter, Aquarist, Meadow Maker | Plants bare places with what its chest holds |
| Farmer, Forester, Gardener | Compost Drum | Grower, Tree Nurse, Groundskeeper | Grinds its crew's spare seeds into bone meal for the field |
| Farmer, Reefkeeper, Gardener | Wicker Basket | Forager, Coral Picker, Florist | Picks what grows wild, and always leaves some |
| Herder | Feeding Bottle | Nanny | Feeds the young ones too, so they grow up fast |
| Herder, Wrangler | Hand Bell | Shepherd, Drover | Its animals come when it rings |
| Wrangler | Lasso | Catcher | Catches wild animals until its pen holds a pair |
| Angler | Fishing Net | Net Fisher | Brings up a fish every time, but never treasure |
| Angler | Salvage Hook | Treasure Fisher | Brings up old boots and treasure, but never a fish |
| Forester | Log Tongs | Logger | Drags a whole tree home at once, slowly |
| Builder, Wrecker, Paver | Folding Crane | Rigger, Steeplejack, Bridge Builder | Reaches 18 blocks far, without scaffolding |
| Builder, Miner, Relic Hunter | Earth Scoop | Groundworker, Quarryman, Excavator | Digs away earth and rock that is in its way |
| Miner, Relic Hunter | Treasure Compass | Prospector, Treasure Hunter | Finds ore and relics near its mark and digs them out |
| Miner | Jackhammer | Driller | Digs without a pickaxe, but needs winding more often |
| Wrecker | Wrecking Ball | Smasher | Smashes nine blocks at a blow, but half are lost |
| Wrecker | Pry Bar | Salvager | Takes down a whole row of one kind at once |
| Builder, Paver | Mason's Chisel | Stonemason, Stair Layer | Cuts stairs, slabs and walls itself out of whole blocks |
| Operator, Engineer | Pantograph | Copyist, Throttle Hand | Sets all machines on its card like the first one |
| Operator, Engineer | Signal Book | Dispatcher, Signalman | A signal of 3 turns on machine number 3 only |
| Operator, Engineer, Cranker | Load Gauge | Load Watcher, Engine Watch, Reservist | Helps out when a shaft has too much to do |
| Cranker | Racing Crank | Sprinter | Fast at the crank, and fast to its dock and back |
| Cranker | Flywheel Hub | Flywheeler | The crank keeps turning while its Cogling is at the dock |
| Stoker | Fire Tongs | Smelter | Fills, feeds and empties your furnaces by itself |
| Stoker | Thermometer | Heat Keeper | Lights a burner only when there is something to heat |
| Crafter | Tally Board | Restocker | Keeps as many in stock as you say, without being asked |
| Crafter | Blueprint Roll | Outfitter | Makes what your crew runs out of |
| Mechanic | Field Winder | Winder | Tops up mates from its pack. Counts as a Winding Pack |
| Mechanic | Rivet Gun | Riveter | Patches dented mates from 8 blocks away |
| Mechanic, Firefighter | Rescue Hook | Tow Hand, Rescuer | Pulls mates out of pits, and people out of lava |
| Firefighter | Pump Hose | Pumper | What it has sprayed can't catch fire for a minute |
| Sweeper | Nugget Jar | Gleaner | Sweeps up experience too, as nuggets |
| Sweeper | Folding Box | Bundler | Packs what it finds into a box and carries twice as much |
| Lamplighter | Torch Quiver | Cave Lighter | Follows caves and tunnels into the dark and lights them |
| Lamplighter | Lantern Hook | Street Lighter | Hangs up lanterns and builds lamp posts |
| Mopper | Bung Bag | Caulker | Plugs small holes, then dries. Counts as Sealed Joints |
| Mopper | Canal Rake | Canal Hand | Clears ice and weeds. Counts as Sealed Joints |
| Polisher | Patina Flask | Weatherer | Turns copper green, one shade at a time |
| Polisher | Mason's Trowel | Restorer | Makes cracked, mossy and overgrown walls whole again |
| Quartermaster | Pocket Anvil | Field Smith | Goes to its mates and mends their tools, no anvil needed |
| Quartermaster | Scrap Hammer | Scrapper | Takes worn gear apart in a chest you sneak-click |
| Hauler, Postie, Deckhand | Catcher's Mitt | Catcher, Relay Postie, Catcher | Throws its load to the next one that has a mitt |
| Hauler, Postie, Deckhand, Steward, Merchant | Sorting Satchel | Sorter, Letter Carrier, Sorter, Head Waiter, Peddler | Takes up to four different things on one trip |
| Hauler, Runner, Deckhand, Herder, Stoker | Hose Reel | Tanker, Tank Runner, Tanker, Milker, Boilerman | Also carries fluids along a route. Counts as a Tank Pack |
| Postie | Parcel Twine | Packer | Packs what is in a chest with a name on a sign, and delivers it |
| Postie | Mail Glider | Air Mail Pilot | Sends your package by air when you are outdoors |
| Porter | Tool Roll | Squire | Hands you a new tool or more blocks when yours run out |
| Porter | Trail Compass | Pathfinder | Hold a Compass out to it, and it leads you back the way you came |
| Porter | Camp Stove | Camp Cook | Cooks the raw food it carries while you rest |
| Cook | Camp Stove | Field Cook | A stove of its own, so it cooks wherever it is |
| Runner | Guide's Flag | Guide | Leads you along its route and waits for you |
| Steward | Picnic Basket | Butler | Brings you food when you get hungry, also at work |
| Merchant | Brass Scales | Buyer | Spends your emeralds on what its filter asks for |
| Cook | Recipe Box | Larder Cook | Cooks ahead, so that favourites never run out |
| Stock Keeper | Stock Slate | Stocktaker | Tells you when something in storage runs low |
| Medic | Doctor's Bag | Field Medic | Packs two potions and eight meals from its chests and goes on treating you with them, also in a traveling party |
| Medic | Hot Water Bottle | Nurse | Everybody who stays within 4 blocks slowly gets well, and nobody needs a bandage |
| Medic | Flask Sling | Battle Medic | Packs three potions and throws them to whoever is hurt, up to 8 blocks away. By hand when a monster is too close |
| Tide Watcher | Diving Bell | Bell Diver | Stays beside whoever dives, and everybody within 6 blocks can breathe, also in a traveling party. Needs air from a Backtank |
| Tide Watcher | Life Ring | Lifeguard | Pulls whoever runs out of air up to the surface. Under a roof, or if you sneak, it brings air instead |
| Deckhand | Life Ring | Lifesaver | Brings back on deck whoever falls off the ship, unless they sneak |
| Rower, Driver, Captain | Ticket Punch | Ferryman, Cabbie, Ferry Captain | Waits for passengers, and comes when you want a ride |
| Rower, Driver | Loading List | Bargeman, Trucker | Leaves when it is full, not by the clock |
| Rower, Driver | Plow | Icebreaker, Plow Driver | Pushes animals and ice away, but needs more winding |
| Captain, Deckhand, Engineer | Storm Boots | Storm Captain, Storm Sailor, Storm Engineer | Holds on however steep the deck is, even upside down |
| Conductor | Railway Watch | Timekeeper | Holds the train for whoever comes running |
| Yardmaster | Starting Handle | Stationmaster | Winds up those who lie at its berths, with its own winding |

**Ranks.** Only the time at its own trade counts, short waits included (five minutes for a guard, a driver or an operator, one or two for others). Whoever stands around learns nothing. With the default of ten hours (`minutesToRankFive`, 0 = all at once):

| Rank | After | Brings |
| --- | --- | --- |
| I | at once | what the specialty does |
| II | 20 minutes | a talent for itself |
| III | 1 hour 20 minutes | a talent for its specialty |
| IV | 4 hours | a talent for its crew |
| V | 10 hours | the best talent of the specialty, by itself |

On ranks II, III and IV you choose one of two talents. A green arrow over its head shows that a choice is waiting. For one Precision Mechanism you can choose all of them again; the rank stays.

| Specialty | II | III | IV | V |
| --- | --- | --- | --- | --- |
| Bulwark | Counterblow or Tinkerer | Spiked Rim or Wide Rim | Teacher or To the Rescue | Shield Slam |
| Ram Plate | Hard Head or Light Feet | Long Run-Up or Second Wind | To the Rescue or Watchful | Strike! |
| Whirligig | Free Wheel or Hard to Hit | Long Fins or One More Turn | Teacher or To the Rescue | Arrow Bouncer |
| Long Barrel | Opening Shot or Clear Shot | Long Scope or Spud Saver | Watchful or Teacher | Skewer |
| Wide Barrel | Point Blank or Quick Hands | Full Load or Spud Saver | To the Rescue or Teacher | Blast Back |
| Glue Pot | Gummed Up or Grounded | Thick Glue or Easy Target | Watchful or Teacher | Splash |
| Seed Drill | Sprouted or Straight Rows | Well Watered or Seed Bag | Tidy or Teacher | Wide Drill |
| Compost Drum | Warm Heap or Leftovers | Well Fed or Bone Bag | Tidy or Helping Hand | Green Thumb |
| Wicker Basket | Spreader or Handful | Lucky Find or Deep Pockets | Teacher or Alarm | Bumper Basket |
| Feeding Bottle | Well Raised or Many Spouts | Second Helping or Homebody | Teacher or Helping Hand | Twins |
| Hand Bell | Kind Bell or Warning Bell | Dinner Bell or Lullaby | Teacher or Alarm | Evening Bell |
| Lasso | Sweet Talk or One of Each | Two by Two or Long Rope | Teacher or Alarm | Double Loop |
| Fishing Net | Chum or Ice Hole | Fine Mesh or Set Net | Teacher or Alarm | Full Net |
| Salvage Hook | Take Apart or Getting Warmer | Magnet or Same Spot | Teacher or Helping Hand | Sunken Chest |
| Log Tongs | Shake Down or Easy Load | Nursery or Whole Grove | Tidy or Teacher | Timber! |
| Folding Crane | Hoist or In the Swing | Long Jib or Crane Crew | Tidy or Teacher | Three Hooks |
| Earth Scoop | Fill In or Sifter | Pit Lamps or Pay Dirt | Tidy or Helping Hand | Wide Scoop |
| Treasure Compass | Deep Needle or Full Vein | Pit Lamps or Lucky Strike | Teacher or Alarm | Tunnels |
| Jackhammer | Hard Bit or Gravel | Air Hose or In the Swing | Teacher or Helping Hand | Full Steam |
| Wrecking Ball | Gravel or Clean Break | Stand Back or In the Swing | Tidy or Teacher | Big Swing |
| Pry Bar | Strip Down or Behind the Wall | Fill In or In the Swing | Tidy or Helping Hand | Whole Wall |
| Mason's Chisel | Carpenter or Weathered | Second Cut or Deep Pockets | Teacher or Tidy | Two Hands |
| Pantograph | Filters Too or Long Reach | Last Touch or Mirror Image | Teacher or Speaks Up | All at Once |
| Signal Book | Good Memory or Soft Change | Head Count or Step by Step | Teacher or Alarm | Long Arm |
| Load Gauge | Foresight or Quick Study | Fair Turns or Emergency | Speaks Up or Teacher | Just Enough |
| Racing Crank | Last Drop or Quick Sip | Run-Up or Fresh Start | Teacher or Helping Hand | Flying Change |
| Flywheel Hub | Heavy Wheel or Quick Sip | Peak Power or Two Cranks | Helping Hand or Speaks Up | Long Swing |
| Fire Tongs | Big Batch or Hot Hands | Flying Sparks or Scrap Iron | Teacher or Tidy | Charcoal Burner |
| Thermometer | Odds and Ends or Good Aim | Ash Pan or Hot Spot | Speaks Up or Teacher | Steam Sense |
| Tally Board | On the Dot or Saves Some | Best Sellers or Night Shift | Speaks Up or Teacher | Space Saver |
| Blueprint Roll | Thinks Ahead or Saves Some | Spare Tool or Pattern Book | Teacher or Helping Hand | Hand Delivery |
| Field Winder | Quick Key or Long Key | On Call or Good Start | Teacher or Speaks Up | Two Keys |
| Rivet Gun | Far Shot or Ricochet | Overplate or Golem Smith | Teacher or Watchful | Pin Down |
| Rescue Hook | Winch Cable or Bandages | On Call or Wet Blanket | Watchful or Teacher | Safety Net |
| Pump Hose | High Pressure or Drench | Shower or Water Jet | Teacher or Helping Hand | Fire Watch |
| Nugget Jar | Draws In or Neat Blocks | For You or Mends Tools | Helping Hand or Teacher | Bottles |
| Folding Box | Two Parcels or Express | Address Book or Lost and Found | Teacher or Helping Hand | Safe Keeping |
| Torch Quiver | Deep Caves or Flare | Prospector or Lava Lid | Speaks Up or Helping Hand | Own Torches |
| Lantern Hook | High Ceilings or Tall Posts | Candles or Flower Beds | Teacher or Helping Hand | Searchlight |
| Bung Bag | Wide Plugs or Big Sponge | Air Line or Doorman | Speaks Up or Teacher | Steam Dry |
| Canal Rake | Deep Rake or Ice Saw | Dolphin's Friend or Mudlark | Teacher or Helping Hand | Ice Roads |
| Patina Flask | Drip or Long Brush | Moss or Patchwork | Teacher or Speaks Up | One Stroke |
| Mason's Trowel | Scrapings or Long Brush | Fills Gaps or Mends Anvils | Teacher or Helping Hand | One Stroke |
| Pocket Anvil | Quick Hammer or Dents Too | Your Gear or Nuggets | Helping Hand or Teacher | New for Old |
| Scrap Hammer | Every Screw or Handles | Saves Books or Crew First | Teacher or Speaks Up | Two into One |
| Catcher's Mitt | Spring in Its Step or High Ball | Far Throw or In Stride | Teacher or Good Rhythm | Field Catch |
| Sorting Satchel | Deep Pockets or Light Way Back | Two Stops or Short Way | Teacher or Tidy | Everything in Its Place |
| Hose Reel | Strong Pump or Light Way Back | Big Tank or Wide Nozzle | Teacher or Fire Bucket | Long Hose |
| Parcel Twine | Quick Knot or Express | Two Parcels or Address Book | Teacher or Tidy | Unpacks at the Door |
| Mail Glider | Tailwind or Express | Mail Drop or Clear View | Teacher or Air Rescue | Long Flight |
| Tool Roll | Deep Pockets or Whetstone | Both Hands or Just in Time | Field Repairs or Helping Hand | First Aid |
| Trail Compass | Good Pace or Safety Line | Torch Bearer or Old Camps | Watchful or Helping Hand | Glowing Trail |
| Camp Stove | Quick Flame or Well Seasoned | Big Pan or Keeps Simmering | Pass It Round or Helping Hand | Warm Stove |
| Guide's Flag | Good Pace or Tea Break | Patient or Storyteller | Watchful or Teacher | Tour Group |
| Picnic Basket | Hot Service or Well Seasoned | Room Service or Second Plate | Teacher or Helping Hand | Packed Lunch |
| Brass Scales | Knows Everyone or Regular | Bargain Hunter or Worldly | Teacher or Alarm | Two Prices |
| Recipe Box | Nothing Wasted or Well Seasoned | Dish of the Day or Night Shift | Teacher or Tidy | Full Menu |
| Stock Slate | Forecast or Morning Report | Rush Order or Sharp Eye | Teacher or Helping Hand | Has It Made |
| Doctor's Bag | On the Double or Deep Pockets | Roll of Gauze or Antidote | Helping Hand or Watchful | Smelling Salts |
| Hot Water Bottle | Hot Cocoa or Warm Gears | Warm Room or Deep Rest | Teacher or Helping Hand | Golden Glow |
| Flask Sling | Bitter Pill or Sweet Aftertaste | Strong Arm or Two from One | Teacher or Watchful | Battle Brew |
| Diving Bell | Bubble Curtain or Good Fins | Big Bell or Spare Air | Teacher or Watchful | Clear Water |
| Life Ring | Soft Landing or Fish It Out | Long Line or Warm Towel | Teacher or Helping Hand | Every Soul |
| Ticket Punch | Soft Seats or Hop Off | Non-Stop or Last Call | Teacher or Watchful | Catch a Ride |
| Loading List | Fair Shares or Two at a Time | Full Arms or Rings In | Teacher or Helping Hand | Long Toss |
| Plow | Bull Bar or Road Sweeper | Wide Blade or Clear Way | Teacher or Watchful | Behind Steel |
| Storm Boots | Sea Legs or Bird Scarer | Sea Shanty or Repel Boarders | Teacher or Helping Hand | Hold Fast |
| Railway Watch | Soft Seats or Hop Off | Calls Out or Repel Boarders | Teacher or Watchful | Turning Wheels |
| Starting Handle | First Class or Calls Out | Tune-Up or Rings In | Teacher or Helping Hand | Green Flag |

**What goes well together.** The two talents of a rank are two ways to work, and the ones after it build on them. Point at a talent, and a line says what it goes well with. It lights up with a star once you have both. Some of that is between mates: whoever glues, stuns or lights up a monster makes it an easy mark for a Sharpshooter with Clear Shot, and everybody hits harder what is stuck in the glue of a Gluethrower with Easy Target. However much comes together, a monster never takes more than half as much damage again for it. A stunned monster can't strike for a second and a half.

**What is kept.** Everything, however you move a Cogling: with a Wrench, in a chest or a package, through a portal, on a ship, and also when it is destroyed. What it leaves behind doesn't burn, blow up or vanish with time, and if it falls out of the world you get it back, or it lies where it last stood. Only taking the specialty off costs half of what it has learnt (`rankKeptWhenTakenOff`). The other half stays on the item, for this Cogling or another, and you are warned first. Changing one specialty for another does the same. A Deployer never does it.

**In a fight.** A Whirler, and a Shieldbearer of a high rank, hold out against ten zombies, while a plain guard often falls to seven. A Tackler is the quickest against archers and small groups, and a Sharpshooter fells a vindicator before it arrives. Spudslingers of any kind belong behind a guard: alone, five zombies are too many for them.

**Ferries, trucks and trains.**
- **Ticket Punch.** Its boat, car or ship goes by people and not by the clock. It stays where it is until somebody gets in, and comes to you when you wait within 6 blocks of one of its stops (24 with Last Call). It keeps the wheel when you get in: you sit behind it. With Non-Stop, jump in your seat, or next to the captain of a ship, to get out at the next stop. With Catch a Ride, sneak and look at it as it goes by.
- **Loading List.** Leaves once the chest is full, or when it has waited ten minutes with something aboard.
- **Plow.** Animals step aside, ice breaks, and the boat or car doesn't stop for them. It needs half as much winding again. Clear Way takes away snow, grass and leaves that grew over the way, never a hedge that you planted.
- **Storm Boots.** Hold at any tilt, also upside down, and count as Grip Soles. At rank V the whole crew holds.
- **Railway Watch.** The train waits up to 15 seconds for whoever comes running from within 32 blocks, not for somebody who only stands there. The schedule stays in charge.
- **Starting Handle.** The Yardmaster winds pilots at its berths with its own winding, one for one, and keeps a quarter for itself. It doesn't need to get aboard.

**Machines and workshops.**
- **Signal Book.** Mark a redstone source as what it watches. Its strength is the number of the machine on the card.
- **Load Gauge.** Mark a Stressometer or any shaft as what it watches. The last machine on the card is the first to be switched off.
- **Tally Board.** Put what you want in stock on the card's filter, and set the number on the mark of the Packager (64 if you set none). The Crafter starts again when a quarter is missing.
- **Blueprint Roll.** The Crafter makes what other Coglings at the same chest run out of.

**Kitchens, shops and storage.**
- **Picnic Basket.** The Steward needs its pantry and a table as before. It brings food to you and your teammates when you get hungry within its range, and leaves golden apples alone. What you ordered last is what you like best.
- **Recipe Box.** The Cook remembers what guests order or take and keeps 16 of it ready. It always leaves eight of every ingredient.
- **Brass Scales.** Put what you want to buy into the filter slot of the Merchant's card. Without a filter it buys nothing and says so.
- **Stock Slate.** Right-click a Stock Keeper with it while it sits at its Stock Ticker. It writes to its owner when something runs low.

**Upkeep.**
- **Scrap Hammer.** Sneak-click the chest for old gear with the Punch Card. Give what you want to keep a name.
- **Patina Flask.** Put a piece of copper in the card's filter to choose the shade. Waxed copper stays as it is. To keep a shade for good, let a plain Polisher with the same copper in its filter wax it.
- **Folding Box.** Put a sign on a Postbox or Frogport, and the Bundler leaves its packages there closed, with that name on them. With Lost and Found it looks after what you drop when you die, as long as it lies in its area.
- **Torch Quiver.** It follows a cave up to 48 blocks from its mark. Under the open sky it stays in its area.

**On the farm.** Crops in rows of different kinds grow faster. That is a rule of Minecraft, and a Sower with Straight Rows makes use of it. A Seed Drill and a Compost Drum in one field help each other.

**Letters and guests.** A Parcel Twine turns a chest with a name on its sign into an outbox. Whoever stands beside a Guide when it leaves a stop is its guest. For a quarry, a Miner with an Earth Scoop needs the card's corners switched on and two marks.

**What you can see.** Upgrades show on the body. A pack is a pair of cylinders on its back, with the winding key between them (on top of the shell of a Scuttler): the tank shows its fluid and how full it is, the Winding Pack shows two steel springs, which are pressed together as they are wound. The Cargo Frame is an open crate on its back with the load looking out, covered with a cloth while it is empty. The Speedometer is worn on the right wrist, the Lens over the right eye. Under a low ceiling a Cogling ducks, so its hat fits through where it does. With a Duty Roster, the card that waits for its turn sticks out of a belt pocket, with a stripe in the colour of its job. A Pocket Jukebox is a little box with a brass horn, and its record turns while it plays.

## Two jobs and service pins
**Spare-time job.** Tick "Only in spare time" behind the three dots of a Punch Card, and give it to a Cogling with a Duty Roster that already has a first card. When there has been nothing to do on the first for 5 seconds, it turns to the second. It comes back as soon as it is called, and otherwise every 30 seconds to have a look. What calls it: the signal on its first card, a machine that is due, an order or a guest at the table, somebody hungry a Picnic Basket is for, a package to deliver, a fire, a monster, a mate's whistle, or somebody who is hurt or runs out of air. Its kitchen or workshop stays on the Order Pad meanwhile. If it can't do anything about a call, it doesn't listen for 10 seconds. What it has in its arms is put away and taken out again with the card it belongs to, and a guard who also herds has a tool for each job. The two jobs must lie within its range of each other (48 blocks). If both cards carry fluids, it stays at one until its tank is empty, because it has only one tank. A sneaking, empty hand clears the spare-time card first. A Route can't be combined with another job.

**Night job.** Tick "Only at night" on a card and give it to a Cogling with a Precision Duty Roster. From dusk to dawn that job takes the place of the one on its first card: a Farmer guards the village, a Hauler sweeps the market. It finishes what it is at first, and it changes its tool as well, so hand it both, an axe and a sword. A spare-time card still works, by day and by night. Sneak and right-click with an empty hand to take its cards away one after the other, the one for the night before the first.

**Service record.** Each Cogling counts what it has done in each job, also when you carry it around as an item. Pins on an enamel plate show it, on its chest or on the sides of a shell, in iron, gold or diamond (say 1,000, 10,000 and 100,000 items hauled); it wears its best three. Sneak while you look at it with goggles to read the record. Pins change nothing about its work.

## Music

**Pocket Jukebox.** Build it into a Cogling, then right-click the Cogling with any music disc, also one from another mod. It plays the disc while it works, over and over, and goes on through short breaks. The music follows it and can be heard about 24 blocks away. Another disc swaps the old one out. Sneak and right-click with an empty hand to take it out. If two of your jukeboxes are within 16 blocks of each other, only one plays.

**Precision Pocket Jukebox.** Right-click with up to three discs, one of each mood. It plays the stirring one while somebody within 12 blocks fights or a monster hits you, the calm one when your crew around it is below 40% of its winding, until it is back at 60%, and the lively one the rest of the time. A disc of a mood it already has swaps that one out.

**Work goes better with music.** While one of your Coglings plays, or while your crew sings a work song, it helps all your Coglings within 12 blocks. How depends on the mood of the record, which is written on each disc:

| Mood | What it does | Which |
| --- | --- | --- |
| Lively | walk 20% faster | all others, work songs and discs of other mods too |
| Calm | use 20% less winding | cat, far, mellohi, Relic, Creator (Music Box), Waterwheel Waltz, Last Lamp Lit |
| Stirring | hit 20% harder and take 20% less harm from mobs and players | 5, 11, 13, ward, Pigstep, Precipice, Heave Brass Heave |

A crew follows one tune at a time. Settings: `musicRange`, `livelySpeed`, `calmSaving`, `stirringBlows`, `stirringGuard`. Data packs can sort more songs with the `jukebox_song` tags `create_coglings:calm` and `create_coglings:stirring`.

**Blank Records.** Four from 3 dried kelp, a sheet of paper and a copper sheet. Right-click with one to see everything that can be pressed onto it: search, listen, press. Records play in the Pocket Jukebox and in a normal Jukebox. A record in the crafting grid becomes blank again.

- **Our own five:** Keep in Step; Heave, Brass, Heave; Waterwheel Waltz; The Loose Screw; Last Lamp Lit. There are no sound files for them: a small street organ in the mod plays them from their notes.
- **Ribbits:** with that mod installed, its whole band. The five players come in one after the other, for a little over two minutes.
- **Immersive Melodies:** with that mod installed, all melodies on the server, also those that players uploaded, played by the street organ.

Music of other mods is only read from those mods while it plays; none of it is part of this mod. If a melody is deleted there, its record stays silent. Records of melodies don't work in portable jukeboxes of other mods, such as those in backpacks.

Data packs can add songs to the list with the `jukebox_song` tag `create_coglings:recordable`. Vanilla discs are not in it on purpose, so that they stay worth finding.

Balance: what a calm record saves also counts for cranking. Winding that a Mechanic gives away is not made cheaper by music.

## Routes
A Route card holds a way through the world and its stops. Choose Runner, Rower, Driver or Captain on the card, press record on its screen, go along the way once (on foot, by boat, by car, by ship), add stops with the small button where you like, and press again to finish. If you end near the start it is a round trip, otherwise the way is taken there and back. Both ends are stops anyway. Your walk to the vehicle isn't recorded, nor is what you do after getting out. Another job for the card deletes the route, so that takes a second click. The wait at each stop is set on the card; a signal marked with a sneaking click must also be on before it leaves.

**On foot (rounds).** Needs nothing but Create. Record the way on foot, and mark chests within reach of the stops (blue = load here, orange = unload here). The Cogling walks the way you walked, stop after stop, takes what it can carry at the loading stops and leaves it at the others: 16 items, 64 with a Cargo Frame. It follows your line, so lead it where it can walk: up stairs and ladders, through doors it can open. If something is built across the way it tries to get round, then waits there, tells you once, and tries again after a minute, then after ever longer. It winds itself at a Winding Dock near the way. Nothing is loaded for it: where the world stands still it waits at the edge, so a round that must run while you are away belongs in chunks that stay loaded. A small button on the card (a boot or a car) says whether the way is walked or taken by boat or car: a way you walked starts as one to walk, a way you rowed or drove as one to row or drive.

**Boats.** Needs nothing but Create, too. Record the way in a boat, mark chests within reach of the stops, put a boat on the water near the way and give the card to a Cogling beside it. It gets in and rows from stop to stop, a little slower than you would. With a Boat with Chest it fills the chest at the loading stops and empties it at the others; in a plain boat it carries what fits in its arms. It keeps to the water, rows round another boat on the right, backs out when it is stuck and gets out at a stop to wind itself at a dock near it. Rafts and the boats of other mods work as long as they are built on the game's own boat. Everything below about cars far from players holds for boats as well. Setting: `rowBoats`.

**Taking a building down (Wrecker).** Save the building with Create's Schematic and Quill, and put the Schematic exactly where the building stands. Mark orange chests on the card, hand the Cogling the card and then the Schematic. It works from the top down and takes only blocks that are the same as in the Schematic, whole, as with Silk Touch. What is in a chest is carried off first. Each kind of block goes to the chest that has some of it already, then into a free slot. The chests on its card and Winding Docks stay. Put Scaffolding into one of the chests for walls that are higher than it can toss. Water and entities such as paintings and minecarts stay.

**Roads (Paver).** Choose Paver on the card, press record, walk where the road should go, and press again. Set how wide it is (1, 3 or 5) and mark blue chests with the blocks to pave with. The Cogling lays them in place of the top layer of the ground, follows hills a step at a time, and mends holes later on.
- **Paving:** any full blocks, and several kinds are mixed. Put one in the card's filter slot to use only that kind. Gravel, sand, dirt and dirt paths count as ground to dig up, so a road of those needs the filter.
- **What it takes away:** only natural ground, such as dirt, sand, gravel and plain stone, and what it digs up goes into the chest. Whatever somebody has built stays. Block tag: `paver_ground`.
- **Bridges:** with planks in a chest it bridges water and ditches up to 8 blocks wide (`longestBridge`). Anything wider is a job for a Builder.
- **Lamps:** with lanterns or torches in a chest, one goes up beside the road every 12 blocks (`lampEvery`), on a fence post if there are fences too. Item tag: `paver_lamps`.
- **Long roads:** it works its way along, so put a chest and a Winding Dock beside the road about every 40 blocks. Most of its time goes into walking for more blocks: more chests, or a Cargo Frame, make it faster.

**Cars (Automobility).** Mark chests within reach of the stops (blue = load here, orange = unload here). Put a car on the route, give the card to a Cogling beside it. It gets in, drives, tosses the cargo between the chests and the car's own chest (or carries it in its arms), sounds the horn at whoever is in the way, passes other cars on the right, and backs out when it gets stuck. A Winding Dock near a stop is used by itself.

**Ships (Sable: Create: Aeronautics, submarines, walkers).** Teach it the controls instead: set a control, click it with the card, in the order the card asks for: ahead, stop, left, straight, right, and if you like up, level, down. Keys and levers need only the first click, "let go" is filled in. It steers with exactly those controls, learns how quickly your ship turns and how far it glides, and stops within about a ship's length of each stop. Crewmates with Hauler cards load and unload: they toss cargo between ship and shore. Where the way leads up, the ship first climbs and then goes on, so a start between tall buildings is fine if you rose straight up there while recording. Keep a Winding Dock aboard. With two pilots on copies of one card, one relieves the other. Pause the pilot with a wrench, or ring the bell, and it brings the ship to a halt before it lets go of the controls. Pick it up at the helm and it sets the controls back to stop, straight and level first, but the ship still glides to a halt.

**Dive team.** Crew with Sealed Joints also works outside, once the ship has lain still for two seconds: a Farmer cuts kelp beside your submarine, a Hauler empties a chest on the sea floor. Mark what is in the water, or right beside it, and a chest aboard, with a Winding Dock on the ship as for all crew. They go over the side on a safety line, so a closed hull needs no door, and work up to 40 blocks from the ship. They come back aboard with each load, when they run low, when there is nothing left to do, and when you ring a bell or blow the Signal Whistle. At the end of a stop the Captain rings for them and waits up to 15 seconds. Should the ship move all the same, the line is hauled in and nobody is left behind. Give the stop a pause on the Route card that is long enough for the work. Setting: `diveTeam` (needs `climbBackAboard`).

**Far from players** a car is only a note that is moved along once a second, like Create's trains, so no chunks are loaded for it. It turns up again wherever someone can see it and at its stops, where the chunks around it are loaded for as long as it has something to do. A ship is made of real blocks and really flies, so it is kept loaded while it is under way (about as much as a player with a view distance of 3). At a stop where it only waits, it is let go too. While you are not on the server, a vehicle waits at its next stop, unless you press the small button on its Route card: then it goes on without you, also with nobody on the server at all. The server can rule that out or turn it on for all (`whileOwnerIsAway`). A vehicle leaves only with enough winding for the next leg. Limits: 8 cars and 2 ships per player under way (`carsPerPlayer`, `shipsPerPlayer`). `/coglings routes` lists where your cars are that nobody can see. If one runs down on the road, or something has been built over its place, you are told, also the next time you log in.

**Several vehicles at one stop (Yardmaster).** Without one they all come to the same spot, and get in each other's way there. A Yardmaster gives each car, boat or ship that comes a berth of its own and waves to it. While a berth is free, nobody has to stop and wait outside. Choose Yardmaster on the card and click the ground or the quay beside each berth, up to 8, always at the same spot as seen from the vehicle: the distance between two marks is how far the next berth is from the recorded stop. Vehicles need no extra card. A stop within 32 blocks of a mark belongs to the yard.
- **Where to put it:** the next stop has to be at least 64 blocks away, and the road, water or air in front of all berths has to be open, since the way leads over to the other berths there. A berth with something in the way is left out. Several ships on one route do best on a round one, where they don't meet head-on. Two quays should lie at least twice the length of a ship apart, so that there is room to turn round between them. Chests have to be within a throw of every berth they serve, so mark a chest at each berth on the crew's or the driver's card.
- **All berths taken?** Then vehicles wait outside, and whoever came first goes in first. Of ships, only one at a time comes up to the berths or leaves them. A ship that waits pulls over to the right, so that one on its way out can pass.
- **Quicker loading:** at a berth drivers and rowers toss their cargo faster, and haulers who serve a ship there walk faster, by half (`yardSpeed`, 50%).
- **Crews:** the haulers ashore and aboard see to the vehicles at the berths before anything else. At a dock, a pilot or driver whose vehicle lies at a berth is wound first.
- **Nobody gets stuck:** if the Yardmaster is paused, run down or gone, everyone drives on as without one. A vehicle that is still being loaded after 5 minutes may go anyway (`yardHold`).

## Guards, herds, fishing and repairs
**Guard.** Mark the place to watch, build in Brass Plating and hand it a sword or an axe. It goes for monsters up to twice as far as the area on the card, comes back to its post, and mends itself with andesite alloy from a marked chest. It leaves players, villagers, pets, golems, bosses, named mobs and other Coglings alone, and fights neutral mobs only when they go for one of its own. In tests, one guard with a sword beat 4 zombies at once every time, 7 almost every time, 10 more often than not and 13 almost never. With bare fists, 4 are a gamble. More than that needs a second guard. With Create's Potato Cannon in its hand and potatoes (or anything else the cannon takes) in a chest marked for taking, it shoots from up to ten blocks away instead, a third as fast as you would, and not while someone else stands in the line of fire. A blade stays the stronger choice; the cannon is for a wall to stand on. Each shot wears the cannon. Out of potatoes it uses the cannon as a club. Setting: `potatoCannonGuards`. Tags for pack makers: `guard_always`, `guard_never` (entity types), `guard_weapons` (items).

**Herd.** Mark the pen, a container with feed (blue) and one for what it collects (orange). It feeds pairs until there are as many of each kind as the card says. Animals that have walked out of the area lately still count, and so do frogspawn, tadpoles and turtle eggs. With Shears it shears, with a Tank Pack it milks. The small button lets it slaughter grown animals beyond that number; such a herd may hold half as many again while the extra ones are young. Pets, saddled, leashed and named animals are safe. Any mod's animals that breed like vanilla ones will do. Tags: `herd_never`, `herd_not_shorn`, `herd_milked`, `herd_untamed`.

**Wrangler.** Mark a block in the middle of the pen and choose the size on the card, as for a Herder. It remembers who was in the pen within the last day of the game. Whoever gets out is walked back on a rope, one at a time, through the gate. It opens the gate, waits for the animal and shuts it again. It needs no Lead. Pets, and animals with a name, a saddle or a Lead of yours, are left alone.

**Medic.** Mark the place to look after, and blue chests with potions and food if you like. Below half of its health a patient gets a potion of healing or regeneration, and a hungry player a plain meal. Everyone else who is hurt gets a bandage, which costs only winding: about 3 hearts over 15 seconds, then 15 seconds until the next one. It treats players, tamed animals, villagers and wandering traders. Coglings are for the Mechanic. Settings: `bandageHearts`, `bandageWait` and `bandageCost`.

**Gardener.** Mark the middle of an area (green) and a blue chest with flowers and plant scraps. In that area it
- sweeps snow off floors and paths that somebody built. On grass, sand, stone and leaves it stays (block tag `gardener_leaves_snow`),
- turns trampled farmland back into a field, if there is water near it, and sows again what grew there, if the chest has the seeds,
- puts back flowers that were picked or trampled, if the chest has some (block tag `gardener_flowers`). It remembers what grew where, so it never plants where nothing grew before. To move a bed, put a block there for a moment or take the flower out of the chest,
- fills a Composter with leaves, grass and seeds (item tag `gardener_compost`) and puts the bone meal into the chest. Of each kind 16 stay in the chest.

**Polisher.** Mark the middle of an area (green) and a blue chest with honeycomb. It scrapes old copper one age at a time until it is fresh, then waxes it, so that it is done for good. Want it green? Put a block of copper of the age you like into the card's filter slot: it then scrapes only what is older, waxes copper of that age, and leaves younger copper alone until it gets there. Copper that is waxed already stays as it is. Without honeycomb it only scrapes. For high roofs put Scaffolding into the chest.

**Quartermaster.** Mark an Anvil (green) and blue chests with spare tools and with material, such as iron, diamonds or leather. Right-click it with a worn tool or piece of armor and it takes it to the anvil, mends it and brings it back. Worn gear that lies in its chests is mended too. Crewmates within 32 blocks whose tool is nearly used up get it mended or swapped, and who lacks the tool for its job is brought one. One material mends a quarter, as at an anvil, and costs winding. Enchantments stay, it takes no experience and the anvil doesn't wear. Settings: `mendCost`, `mendTime` and `mendRange`.

**Squid.** A herder with Sealed Joints also tickles the squid and glow squid in its area. Each lets go of one ink sac and swims off unhurt, and can be tickled again after ten minutes. It needs a container for what it collects. Settings: `tickleSquid`, `tickleEvery`.
- **Honey:** a herder also looks after hives and bee nests in its area. When one is full it bottles the honey, if there are glass bottles in a container marked for taking, or else cuts the combs with its shears. It lets no bee out and makes none angry, so no campfire is needed. Setting: `tendHives`.

**Fish.** Mark a block by open water (or on a ship's deck) and a container for the catch, and hand it a fishing rod, from any mod. With a seat marked as well it fishes sitting down, and gets up only to bring the catch away. It also casts over the railing of a ship. It casts within the area on the card, waits about 20 seconds for a bite (`fishSeconds`; Lure and rain help) and lands about one in three (`fishChance`): roughly one catch a minute, a quarter of what a player gets, so nets, contraptions and farms are still worth building. It catches what a player would catch there, treasure only in open water. With Tide installed, it catches Tide's fish for that place, depth and time, but no crates. Each catch wears the rod; when it breaks, it takes another from the container.

**Sea pickles.** A harvester takes all but one of each cluster. With bone meal in the container for its harvest, it also feeds single pickles that stand on living coral, and they spread. Under water it needs Sealed Joints.

**Coral.** Hand a Farmer an axe or a pickaxe with Silk Touch, and it cuts living coral and coral fans, but only where at least three others stand close, so a reef never goes bare. With bone meal in the container for its harvest it also grows more, around living coral blocks in a warm ocean: one bone meal every 20 seconds, and none where enough grows already. Sea pickles get bone meal only once the coral has had enough. It weeds the seagrass that comes up on the coral blocks. Under water it needs Sealed Joints. Setting: `tendReefs`.

**Suspicious sand and gravel.** A Farmer with empty hands brushes out what is hidden in the suspicious sand and gravel of its area, on land or, with Sealed Joints, in ocean ruins. Put a brush into the container for its harvest (held out to a Cogling, a brush opens its looks). It only gets at blocks with an open side. Setting: `brushRelics`.

**Rebuilding.** A Mechanic remembers what explosions, fire, the Wither, zombies at doors, Ravagers and Endermen destroy within twice the area on its card and up to 32 blocks above it, for `rebuildDays` (7), and puts it back block by block from marked chests: doors, beds, stairs, signs with their text, Create machines with their settings. Every block has to be paid for. Containers come back empty, because what was in them lies on the ground. Grass comes back as dirt and rock as rubble when there is nothing better; wild plants and trees are left to grow back. Belts and the curves of train tracks have to be laid again by hand. What your own TNT breaks stays broken. It only knows of damage done while it was there.

**Building from a Schematic.** Hand a Mechanic a Schematic that you have put in its place (the same one you would put into a Schematicannon; right-click the Cogling with it). It builds what the Schematic shows, block by block from the bottom up, with material from the chests marked "take from" on its card, and says in the goggles what it is placing, how much is left and what it is missing. It needs no gunpowder, and it is slower than a Schematicannon.
- It only fills in. Where something else stands already, that stays, and it says at the end how many blocks it left out.
- The building site has to be within its work range. Belts, fluids and entities are left out, as with rebuilding.
- Hold a Clipboard out to it (right-click) and it writes down what the plan still takes, as a Schematicannon does. What its chests already hold is ticked off.
- A finished plan earns the advancement "To the Letter". Hand it another tool or Schematic to get the old one back.
- Setting: `buildSchematics`.

**Scaffolding.** A Cogling tosses blocks about nine blocks far. Where it builds or rebuilds higher than that, it takes Scaffolding from its chests, puts up a column beside the spot, climbs it and goes on from the top. The column is in nobody's plan and never stands where the plan wants a block. When all the work is done it takes every piece down again and carries it back. Without Scaffolding in its chests it tells you that the rest is too high up. It only builds columns upwards, so a spot far out over nothing stays out of reach; give it a floor to start from. Setting: `buildScaffolds`.

**Lamplighter.** Put torches into one of its chests marked "take from", and it puts one wherever the floor of its area is dark enough for monsters, by day as well, since the night comes. A torch lights fourteen blocks around, so they end up that far apart. What is left of its armful goes back into the chest. Without torches in its chests it leaves the dark alone. Other lights can be added to the item tag `lamplighter_lights`. Setting: `lightUp`.
- **Under water:** with Sealed Joints it also lights the sea floor in its area, where the Drowned turn up, if its chests hold sea lanterns, sea pickles or lanterns. Of sea pickles it puts up to four in one place. Item tag: `lamplighter_sea_lights`.
- **Flooded rooms:** choose Mopper on the card of a Cogling with Sealed Joints, or hand a Mechanic that has them a Sponge. The Mechanic wears it on its head, and that tells it to dry out the room at its mark, from the top down. It takes more sponges from its marked chest and wrings them out there. Mark the floor of the room. All of the water has to lie inside its area (from three blocks below the mark to five above). If some reaches further, such as through an open door to the sea, it leaves the room alone and its goggles text says so. A Mechanic without a sponge on its head never touches water. Setting: `dryRooms`.
- **Air for divers:** choose Tide Watcher to have one do only this. With Sealed Joints and a Backtank standing in its area, it keeps some air with it. It hurries to any player in the area who is running out of breath under water, and tops up a Backtank that is less than half full. Setting: `bringAir`.

All of them ask land claims in their owner's name, as harvesting does.

## The party: Coglings that travel with you
Hold a Lead out to a Cogling, and it comes along with you. No rope: to tie the rope on as before, sneak while you click. Hold the Lead out again and it stays where it is. Up to four come along at once (`partySize`). One that has a job keeps its cards, and the job waits: let it stay near its marks, and it goes back to work. A new Punch Card takes one out of the party, too.

- **On the way:** they walk at your heels and run when they fall behind, as fast as you sprint. They go through doors, climb what Coglings climb, swim with Sealed Joints, and the first one beside your boat gets in with you. They don't appear out of thin air: one that loses you (at about 56 blocks) stays there and tells you where it is, so that you can go back for it.
- **Winding:** running costs no more than walking, and standing costs nothing, so a full spring is good for 20 minutes on the move. Turn the key of one, and all of the party within 5 blocks line up, each with its hands on the key of the next. Each one after the first makes it take a quarter longer, so four take less than twice as long as one. Settings: `partyWindRange`, `partyWindMore`.
- **At camp:** stay within a few blocks for 5 seconds, and they wind themselves at Winding Docks nearby. As soon as you move on, so do they.
- **Porter:** the one with a Cargo Frame carries for you. Hand it things with a right-click, up to four full stacks; sneak-click it with an empty hand and you get them back. When your own inventory is full, it picks up what you walk over and have no room for. Without a Cargo Frame a Cogling carries 16 things.
- **Bodyguard:** one with a Guard card and Brass Plating. Its marks don't count on the way. It fights whatever attacks you or the party, and what you attack yourself, but it leaves monsters alone that mind their own business, and it never goes further than 14 blocks from you. Two fight at a time. Give it a weapon, or a Potato Cannon and something to shoot in its arms.
- **Mechanic:** one with a Maintenance card. One whose card makes it a Lamplighter, Firefighter, Mopper or Tide Watcher only does that, so on the way it just comes along. When you stand still and nobody is fighting, it winds whoever is less than half wound from its Winding Pack, itself last of all. A full pack holds nearly two springs, and it fills it again at the dock in your camp. With andesite alloy in its arms it also mends dents. A second card in a Duty Roster counts as well.
- **Ships:** go aboard, and they walk to where you stepped over and swing themselves across, up to 8 blocks, so a gangway, a ladder or a jump down to the quay will do. Go ashore and they come after you the same way. If the ship leaves without them, or with them, they stay where they are and tell you.
- **In your bag:** sneak + wrench picks them up as always. Put down again, they remember that they belong to your party. For a flight, a ride on horseback or a portal that is the way to take them.

Your wrench (without sneaking) makes one stay put for a while. Settings: section `party`, and `porters` to switch the whole thing off.

## Stokers, conductors, shopkeepers and merchants
All of these need only Create.

**Blaze Burners.** Give a Cogling a Hauler card, mark a container with fuel and then the Blaze Burner, so that the burner is orange. It brings more whenever the burner has room for it, and never so much that fuel is wasted. One card can hold several burners. Blaze Cakes are delivered as well, so keep them out of that container if the burner shouldn't be superheated. Winding Docks are fed the same way.

**Trains.** Lead a Cogling with a Lead (sneak to tie the rope on) onto the seat at the train's controls, before the train is assembled or while it stands at a station. Once it is assembled, click the Cogling with a Create Schedule. It conducts like any other mob, whatever its card says, and that uses none of its winding. Handcars are different, see [other mods](#what-works-with-other-mods-and-what-doesnt).

**Stock Keeper.** Lead a Cogling (sneak to tie the rope on) onto a seat right next to a Stock Ticker, and right-click it to see and order what is in stock. It stays there and needs no winding for it. Your wrench, a brush and Punch Cards still work on it as on any other Cogling, and every other click opens the stock. Sneak + wrench picks it up, so the seat can stay.

**Merchant.** Choose Merchant on the card and hand the Cogling an emerald (right-click; sneak-click with an empty hand takes it back). Until it has one, it waits. A Hauler with an emerald trades, too. With the emerald in its hand it first offers what it carries to the villagers within 8 blocks of the containers it delivers to, and delivers the emeralds instead. It only sells: one kind of thing for emeralds, at the plain price, without your discounts. What nobody around buys at all is delivered as always. So keep its customers within those 8 blocks: when they stroll further off, the goods are delivered unsold. While its customers are asleep, busy or sold out it waits with its load, and when it has too little left for one more trade it keeps that, brings the emeralds away and goes back for more. A trade for more than it can carry (20 wheat, say, with 16 in its arms) needs a Cargo Frame: without one it delivers the goods like any hauler, and its goggles line says so. Its custom uses up a villager's stock like yours, but the villager learns nothing from it and no experience is left lying about: new trades still take a visit from you. Setting: `tradeWithVillagers`.

## Orders and packages
**Order Pad** (Punch Card, Transmitter, paper, brass nugget). Right-click a Stock Link, Stock Ticker or Redstone Requester with it, and it is linked to that stock network. From then on a right-click in the air shows what is in stock, wherever you are, as long as the storage is in a loaded place. Click for one item, hold Ctrl for ten or Shift for a stack; right-click takes back, and the wheel over your order counts up and down. `@create` in the search finds the items of one mod. An order holds up to nine kinds of items. The address is your own name, unless you write another. Locked networks stay closed to others.

**Having it brought.** Give a Cogling a Postie card and mark the Packager once (or the chest or port where the packages arrive). That is all:
- A package with a player's name as its address is brought to that player, on foot, or with a throw if they stand on a ledge or across a ditch. They have to be within the Cogling's work range (`workRange`, 48 blocks, twice that with a Farsight Lens) of the place it comes from. If they leave, it takes the package back.
- A marked container (twice) with a sign on it gets the packages whose address is on the sign. `*` stands for anything, as on a Packager's sign.
- Whatever else turns up goes to a marked container without a sign, if there is one. Otherwise it stays where it is.

**Sending things back.** The Order Pad's second tab, "Send back", shows what you have with you. Pick items as for an order, and press Send. They stay in your pockets until a Cogling comes for them: a Postie that has the Packager of this stock network marked, no further away than for a delivery. It packs them up, takes them to the Packager, and the Packager puts them into the storage. If there is no room there, you get the package back. If nobody has come after a minute, you are told, and nothing has left your pockets.

**Always on you.** On the Order Pad's fourth tab, "Always", you choose what you never want to run out of, such as 64 torches: up to nine kinds and nine stacks of each. Press Save, and keep the pad with you. When less than half of something is left, a Postie that has the Packager of this stock network marked and has nothing else to do orders what is missing and brings it to you. It only does so while you are as near as for a delivery and have a free slot, so nothing piles up while you are away. What is in the packages you carry counts as well. To end it, take everything off the list and press Save.

**Having something made.** Build a Crafting Kit into a Cogling and give it a Crafter card. Mark the Packager, and then the benches it may use, with one click each:
- a crafting table
- a furnace, blast furnace or smoker (further clicks mark it as a place to take from or deliver to)
- a Depot with a turning Mechanical Press above it

The Order Pad's tab "Craft" shows what can be made there from the stock behind that Packager. Click one, and the pad says in how many steps it goes and what it takes; point at it to see each step. What is missing in between is made first. For a Chute, with only raw iron and coal in stock, the Cogling smelts ingots, presses sheets and then crafts. Search for something else to see what is missing for it, in red.

It carries everything as one package, and puts what comes out of each step back into the storage, so nothing is lost if you call it away. In the end it is sent to the address on the pad like any other order. It does one thing after the other, up to a stack at a time, and doesn't deliver packages while it waits at a furnace: a second Cogling for the mail helps. If something runs out halfway, you are told. Enchanted, damaged and named items are never used up.

It sticks to simple work. Mixing, anything with fluids or heat, sequenced assembly, Mechanical Crafters and recipes that depend on luck stay with your machines.

Without sorting, packages are carried like any other item.

## A kitchen and its guests
Two Coglings run a small restaurant, and all they need to share is a pantry: a chest, or a Packager on one. Nothing has to be linked.

**Steward.** Choose Steward on the card, mark the pantry once, and then mark one or more tables. A table is any block that holds nothing and isn't a bench: a fence with a pressure plate, a slab, a bar top. Whoever comes within about four blocks of it, standing or sitting, is a guest. The steward walks over once per visit, and a right-click on it opens the menu: first what is ready in the pantry, with its number, then what can be made from what is there. A guest can order up to 16 things at a time and have three orders open. The steward brings what is ready first and the rest as it gets done. Guests don't have to own the steward, also with `ownerOnly`. If a guest leaves, their food goes back to the pantry after a moment. A steward that has run down is wound by a right-click, as always, and sneaking does what it does on any Cogling.

**Cook.** Build in a Crafting Kit, choose Cook on the card, mark the same pantry once and then the benches: crafting table, smoker, furnace. It makes what the steward's guests order and puts it into the pantry. If something runs out in the meantime, the steward says sorry. A cook can take orders from an Order Pad as well, if its pantry is a Packager. It is no wizard: suspicious stew and anything brewed or mixed with fluids stay with you.

**Farmer's Delight.** Mark a Cooking Pot over a fire as a bench. The cook puts in the ingredients and the bowls, and brings empty buckets and bottles back to the pantry. It doesn't use the Cutting Board.

What counts as food is whatever can be eaten or drunk, without raw meat and fish and without what makes you ill. Item tags: `create_coglings:on_menu` for more (cakes, for example), `create_coglings:not_on_menu` for less.

## Lookouts
Sneak-click a redstone source or gauge with the card. Most trades then only work while it is on. Sneak-click it again for "while it is off", a third time removes it. Operator: on is the first setting, off the second. The card's -/+ sets how strong the signal must be (a Herder card takes any signal), or "follow" slides between both settings. A short signal still gives one full round on and one off (not on a card that works one machine at a time: there the pauses stop with the signal).

## Operators
- **Teach:** set the machine by hand, click it with an Operator card, and the card holds that setting. Change it and click again for a second one. The same click again removes the mark.
- **Known controls:** levers, Analog Levers and lookalikes, doors, valve handles, clutches, every Create number box, Simulated's Throttle Lever and Steering Wheel, Dash Panels, Deep Seas' Command Sub, High Seas' Boat Engine (keys held at the tiller, speed limit, on and off), walkers' Pilot Controls, engine controllers, train switches, Linked Typewriters and Linked Controllers on a lectern (which keys are held).
- **Any other block:** if your own click just changed its state (a repeater's delay, a comparator's mode), the card remembers that state. Blocks that only react to a click are pressed, at the spot where you clicked; plain blocks are refused.
- **One machine at a time:** a choice behind the three dots, once the card watches a signal. Machines are set in the order you marked them, with a pause between. A signal marked among them is a step that waits. When the orders end, everything is set back in reverse.
- **Crew:** Coglings with copies of one card share its machines and orders. One that only waits at a machine gives way to a Cogling with another card.
- **Seat:** mark a Create seat (one per card) for a fixed post; it works what it reaches from there. Or lead a Cogling to a seat with a Lead: there it stays until it gets a card or a tap with a wrench.
- **Roll call:** sneak while ringing (with empty hands) and they line up in front of you, salute and report in the chat what is wrong, who stayed behind and who is low on winding. After `rollCallSeconds` (15), or at the next ring, they go back to what they did. Whoever is seated, driving, holding on in a storm, paused, run down or on a Lead stays put. Take a Create Clipboard in your hand while they line up, and the report is written on it instead, as a list to tick off, behind what is on it already.
- **Bell:** ringing calls everyone on that ship (on the ground: your own within `bellRange`, 32) off duty, again sends them back. On a ship they take a free seat within 8 blocks or crouch. Redstone rings a bell on the ground in the name of whoever last rang it by hand.
- **Steam Whistle:** on a heated boiler it does what a bell does, every time it starts to blow: off duty, and back with the next blast. It calls in the name of whoever placed it or last clicked it. With a clock on its redstone that makes shifts. Setting: `steamWhistleCalls`.
- A player holding the wheel, throttle or keys comes first.
- Cost: 10 tension per action, 4 per tick while a wheel or valve turns, 1 per tick for a held key. Waiting and watching are free.

## Big crews: the Job Board and My crew
**Job Board.** A board for up to six Punch Cards (three wooden slabs over slab, card, slab, over two andesite alloy). Right-click it with a card to pin it. Any of your Coglings that stands within 24 blocks (`boardRange`) with no job, nothing in its arms and some spring left takes a card by itself, the nearest first. The card stays on the board and the Cogling works from a copy, so work belongs to the place: hand that Cogling another card, pick it up or lose it, and the next free one takes over. Right-click the board with an empty hand to see the cards and set how many hands each one asks for, none to eight. Fewer hands, and the last to come is let go; take the card down, and all who worked on it are free within a few seconds and put down what they carried. Goggles show how many are at work on each card.
- A Cogling only takes a job it is fit for: Guard needs Brass Plating, a Hauler card with nothing but tanks to take from needs a Tank Pack, every mark has to be within its work range, and jobs turned off in the settings are not handed out. One that turns out not to be up to a card gives it back, and the next one gets it.
- Every card gets one hand before any card gets a second, so a small crew is spread over all the cards.
- One whose job you clear by hand (sneak + empty hand) keeps away from boards for a minute, so you can hand it something else or pick it up. A paused one is never hired.
- One that is out of sight for five minutes, because its chunk went to sleep, loses its place to the next. When it wakes up it finds that out and is free again.
- **0 hands:** the board only keeps the card, and whoever worked on it is free. That pauses a job until you need it again, or keeps a spare card in sight. Cards for spare time and routes for a car, a boat or a ship are always only kept, because someone has to be handed those.
- **A name:** type it at the top of the board's screen, or name the board on an anvil before you place it: "Sawmill". It shows in the goggles and heads its crew in My crew.
- **Shifts:** the button with the sun and the moon sets when a card is worked on: day and night, day or night. Evening is when beds can be used, morning when they can't any more, by the clock of the world, in the Nether too. When its shift ends, a Cogling first brings away what it has in its arms. Then it is off shift: it takes a free Create seat within 8 blocks of the board, or else a campfire or a Cubby, or stands by the board. It keeps its place, other boards leave it alone, and it comes back by itself when its shift begins.
  - If the night card has nobody, those who are off the day shift take it after their break, so a small crew can do both. With enough Coglings each has its own shift.
  - One with a Duty Roster and a second card does that second job while it is off shift.
  - Hand it a card, ask it along or take the card off the board, and its place is free.
- **Lending a hand:** when nobody is free for a card, a Cogling within `boardRange` that has a job, a Duty Roster and no second card takes it as its spare-time job, if its own marks and those of the card are near each other. It has to be fit for it, like anybody else. The screen shows it as "+1" behind the count. As soon as a free Cogling takes the card for a job, or you hand that one a second card of your own, it gives the card back.
- **Tea break:** right after their shift two who are off together hold up tiny oil cans, clink them and take a sip, four times. Only a picture, at most four pairs at once (`teaBreaks`).
- A board takes only its owner's Coglings. One that a Schematicannon or a command placed belongs to whoever uses it first. With `ownerOnly` it can also only be changed by its owner and the owner's team.

**My crew.** The third tab of the Cogling Handbook: one line for each Cogling you own, with its name, job, what it is doing, its spring, and how far away it is and which way. Those that need you come first, and a button shows only those. If you have Job Boards, the list goes workplace by workplace: "Sawmill, 2 of 3, needs Tank Pack", with its crew below, also those who are off shift; everyone else comes at the end. Click a line and that Cogling glows through walls for a quarter of a minute; if something is wrong with it, another button opens the page that says what to do. Coglings where the world is not loaded are listed as they were last seen, in gray, and can't be pointed out.
- When you log in, you are told in one line which of your Coglings are stuck or run down.
- `/coglings crew` prints the same list into the chat.

**Named cards.** A Punch Card named on an anvil shows that name wherever cards are listed: on the Job Board and in its goggles text.

**Number plates.** On the look screen (right-click a Cogling with a Brush), the button left of the hats gives it a small enamel plate on its chest, beside the gauge: 1 to 9, 0, or one of six signs. A click is the next one, a right-click the one before, and the empty one takes it off again. Two low looks wear it elsewhere, the Paddler on its deck and the Coiler below its gauge. The plate stays on when the Cogling is picked up.

**Cubby.** A little home (planks around a block of wool, andesite alloy below). A Cogling of yours with no job within 16 blocks walks up to a free one and tucks in. You see two eyes in the dark, its goggles text says who is in, and My crew lists it as tucked in. Asleep it is out of the way, keeps its winding and costs the server next to nothing. It comes out by itself when a Job Board nearby has a card for it or when you call the roll, and a right-click on the Cubby knocks it out: then it stays out for a minute, so you can hand it a card or pick it up. One Cubby holds one Cogling. Cubbies don't work aboard ships. Setting: `cubbies`.

**Paint is the team.** Paint a Cogling with a dye, and that colour is its team. Rub the same dye onto a Job Board, a Bell or a Steam Whistle (right-click; the dye is not used up) and it speaks only to the Coglings painted that colour: the blue board hires the blue ones, the red bell sends the red ones on their break and leaves the others at work. The same dye once more and it speaks to everyone again. With a dye in your other hand, a Signal Whistle or a bell you ring by hand calls that colour for this one call, and the roll call lines up only that colour. A little cloud in the colour shows whom a call was for, and goggles show a board's colour. Unpainted Coglings are in no team. Setting: `paintTeams`.

**Coglings off the line.** For a big crew, build them by Sequenced Assembly instead of by hand: a brass sheet on a belt or Depot, then Deployers with a Cogwheel, Andesite Alloy, a Golden Sheet and an Electron Tube, in that order, and a Mechanical Press at the end. That is half the brass, cogwheels and alloy of the crafting recipe, and one gold instead of the four in a clock. Every Cogling comes off the line, none is lost. They arrive wound down and with the first look; pick another on the look screen. Further down the line, Deployers can fit upgrades to them, and one with a Punch Card gives them their job. A Deployer only puts in what has room and never takes anything out.

## Crews
All jobs work on moving Sable craft: airships, submarines, walkers, cars. Marks are tied to the nearest Winding Dock (within 64 blocks; a Bell does not do) and follow it when the craft is assembled, taken apart or lands. Coglings are drawn at the angle of the deck. Coglings slide from about 37 degrees of tilt unless seated. They don't step between ship and shore, but Haulers toss items across: its marks may be ashore and on a ship, or on two ships. The Cogling stays on its own side and throws, or catches, up to `tossRange` (9) blocks far; while the ship is away it waits. The same goes for a ditch it can't cross. Only items fly: fluids have to be carried.
How to crew each kind of craft, what to watch and what to avoid: [CREWS.md](CREWS.md).

## What works with other mods, and what doesn't
Coglings use the interfaces that mods share: item storage, block states, Create's value boxes, redstone, vanilla crops and interaction. A mod that uses these needs no special support.
- Fluids need a Tank Pack. It uses the interface every NeoForge mod shares, so any mod's fluid will do. Chemicals and gases that aren't fluids, and FE, are not carried.
- A setting that exists only inside a block's data or its screen can't be read or set. The block can still be pressed, or its mod can offer a `CoglingControl`.
- A few blocks ask for a real player and refuse the hands of a machine. In Create: seats, taking off a backtank or a toolbox, and the screens of Frogports, Postboxes and Redstone Requesters. In addons: the seat of a buoy, handles that have to be held. Anything that is only set in its own screen, or needs a held mouse button or an exact look direction, doesn't work either, unless it is on the list under Operate.
- **Hatches:** mark an Item Hatch, or the Fluid Hatch (Create: Dragons Plus) or Experience Hatch (Create: Enchantment Industry), and the card means the chest, vault or tank it hangs on, both for taking and for delivering. Handy when the container itself is walled in. A filter on the hatch counts for Coglings, too. Fluids need a Tank Pack; an Experience Hatch only passes liquid experience.
- **Handcars (Steam 'n' Rails):** lead a Cogling onto the seat of a handcar with a Lead and click it with a Create Schedule. It pumps from station to station for the price of driving (2 tension per tick, about 8,000 blocks on a full spring), also far from players. Run down it stands still until it is wound; close to a station it still rolls in. A Winding Dock within 4 blocks of a stop winds it while it stands there, and with less than a fifth left it waits for that.
- **Open Parties and Claims:** with `ownerOnly` on, the members of your party may handle your Coglings, as players on your scoreboard team may.
- **CC: Tweaked:** a Winding Dock is a peripheral of the type `cogling_dock`, beside a computer or on a wired modem. `getCrew()` gives one table for each Cogling within 24 blocks of the dock, the one with the least spring first: `name`, `job` (`none` without a card), `status` and `statusText`, `spring` in percent, `needsOwner`, and `x`, `y`, `z`. `needsOwner()` is true while one of them is stuck in a way that doesn't pass by itself, the same as the dock's lamp. To call a crew off from a program, let the computer power a Bell.
- **Xaero's Minimap and JourneyMap:** Coglings show on the map with a little picture of their own look. Xaero's shows dots for everything until its entity icons are set to always.
- **Create Big Cannons:** a gun crew needs nothing built for it. A Hauler with a Cannon Mount as its drop-off loads the gun the way a Mechanical Arm does: it swaps a full ammo container into an autocannon and takes the empty one away, to another drop-off that has room for it or down at the mount's foot. A big cannon with a Quick-Firing Breech is loaded the same way, a shell and then a cartridge, and the spent cartridge comes out with the next shell. Give it two haulers, one that brings shells and one that brings cartridges, each from a chest of its own: a single hauler with its arms full of shells would wait for good for someone else to bring the cartridge. An Operator pulls the levers that assemble and fire, and a Cranker at a Hand Crank on the yaw or pitch shaft aims.
- **Trees:** hand a Farmer an axe (right-click). When the axe breaks, it takes another from the chests its wood goes to, if there is one. Around its mark it then fells whole trees, the way a Mechanical Saw does, carries the wood to its chests and plants a sapling where the tree stood, from what the tree dropped or from a chest marked for taking. Thick trunks are cut one foot at a time. It chops for a few seconds, longer for a big tree, and the axe wears by one use per log. What it can't carry lies at the stump until the next trip. It only takes what is a tree: a trunk that stands in the ground, is at most two logs thick and has leaves that grew there. Log walls, posts and leaves you placed are left alone. Without an axe it harvests crops as before. Huge nether fungi count as trees.
- **Stone that grows back:** hand a Farmer a pickaxe instead, and mark the block itself that a cobblestone or basalt generator makes, the puddle that freezes, or the obsidian. Whenever the marked block is there again it digs it out and brings it in; from a marked block of budding amethyst it takes the grown crystals. With an iron pickaxe a block of cobblestone takes it about five seconds, longer than a Mechanical Drill at 32 RPM, and obsidian takes it 20 seconds. The pickaxe wears; when it breaks, it takes another from the chests the stone goes to, if there is one. Only the blocks in the tags `dug` and `dug_beside` are touched, so a mark in the middle of a field costs you nothing. Setting: `digMarks`.
- A plant that isn't a normal crop needs a line in the `harvest` data map. Plants that would give nothing are left alone. So are pitcher plants and torchflowers (cutting them gives nothing to replant with) and bamboo.
- If another mod's block fails while a Cogling works it, the failure goes to the log, the Cogling takes a short break and the game goes on.
- Only Sable craft count as ships. Other moving contraptions are served through a Portable Storage Interface.
- They walk around portals.

## Good to know
- The filter of Hauler and Sweeper cards takes an item or a Create filter, also dragged over from JEI.
- They open wooden doors and fence gates and close them again. Doors that need redstone or a key stay shut for them (netherite, gold and iron gates of Supplementaries too). They climb ladders, scaffolding and the Brass Pole, up and down, wherever their way leads over one. A Brass Pole (three brass ingots in a column make eight) stands free through a hole in a floor, and they slide down it faster than they come down a ladder. Let it reach one block above the upper floor. Every look can climb: those on wheels and tracks fold out hooks for it.
- Haulers work with chest minecarts and carts on a marked rail, and feed machines that only take items by hand (`hand_fed` data map).
- **Chain Conveyors:** on a way of 24 blocks or more, a Cogling takes the chain if one goes most of it. It walks under the nearest wheel, takes hold, hangs on from wheel to wheel at the speed of the chain and lets go over the wheel closest to where it is going. Hanging costs its spring nothing, and dropping off doesn't hurt. It needs a chain that turns at 32 RPM or more (at 64 RPM it is faster than walking), and wheels it can get on and off at: a floor two to five blocks below them, with nothing in between. Its goggles text says "Riding the chain". Not aboard ships. Setting: `rideChains`.
- **Elevators:** where no stairs, ladders or poles lead to the floor a Cogling has to get to, it takes a Create elevator within 24 blocks that stops at both floors. It walks to where the cabin stops, calls it the way a redstone signal on the Elevator Contact would, steps in, sends it to the other floor and steps out. The next time it goes there it doesn't look for stairs first. One Cogling has the elevator at a time and the others wait their turn ("Waiting for the elevator"). The cabin needs a floor block with two blocks of room above it, next to a floor of the building on each level, and not under the rope. Doors that need a signal stay shut for Coglings, so leave the way in open. Not aboard ships. Setting: `rideElevators`.
- A Winding Dock gives a comparator signal and can be read by a Display Link: its spring, its crew with the least wound first, and with a row to spare the crew's best worker by service pins.
- A Redstone Lamp or a Nixie Tube on top of a Winding Dock is lit while a Cogling within 24 blocks of it needs you: stuck, blocked, out of reach of its work, run down, or left behind. Nothing else beside the dock gets a signal from it. Setting: `dockAlarm`.
- A Deployer holding a Punch Card briefs every Cogling that comes in front of it, like a hand would, and leaves alone whoever has that job already. The card stays in the Deployer.
- Ponder a Cogling for fourteen scenes, a Punch Card for eleven of them. With JEI both have an information page.
- Coglings far from players only work in loaded chunks. ServerCore: leave `create_coglings:cogling` out of its activation range.
- Pack makers: Mindful Darkness needs `!create_coglings:textures/gui/punch_card.png`, `!create_coglings:textures/gui/player_inventory.png` and font blacklist `item.create_coglings.punch_card` and `create_coglings.screen.records`. Mob Plaques: `create_coglings:cogling` in `no_plaque_mobs`. Better Combat: `"create_coglings:cogling": "NEUTRAL"` in `player_relations`.

## The chapter in FTB Quests
With FTB Quests installed, its quest book gets a chapter "Create: Coglings": six first steps, and then eight kinds of work to choose from, with the upgrades where they come in handy, and a few things to do with a big crew. Only the first steps are in sight at the start, and the rest turns up as you go. Most quests notice by themselves that something has been done. The two about crews on ships are only there with Sable. Without FTB Quests nothing changes.

For pack makers:
- The chapter comes from the mod's jar and is not written into `config/ftbquests`, so it grows with the mod. It stands behind your own chapters.
- Edit it in the game like any other (`/ftbquests editing_mode`). From then on your book has its own copy, `chapters/create_coglings.snbt`, and that is the one that counts. Delete the file to get the mod's chapter back.
- To do without it, turn off `questChapter`, and delete that file if there is one. The setting is in `config/create_coglings-server.toml` and goes for every world of the pack.
- For quests of your own there is an advancement for each job, given when one of a player's Coglings has done something in it: `create_coglings:job/haul`, `crank`, `harvest`, `gather`, `operate`, `maintain`, `guard`, `herd`, `route` and `fish`, and for some trades `serve`, `cook`, `craft`, `tickle` (squid), `air`, `dry`, `carry` (Porter), `medic`, `wrangler`, `quartermaster`, `paver`, `yardmaster`, `gardener`, `polisher`, `wrecker`, `stoker`, `conductor`, `stock_keeper` and `buyer`. `create_coglings:step/ride` is for riding a Chain Conveyor, and `step/specialty`, `step/rank` and `step/talent` are for the first specialty built in, rank and talent. Some are for what one upgrade or specialty does: `step/sower`, `step/crane`, `step/mitt`, `step/smelter` (empties a furnace), `step/ferryman` (somebody gets on board), `step/toolbox`, `step/water_wheel`, `step/lightning`, `step/tether`, `step/caves` (lights a cave), `step/calm` (a calm record for a crew), `step/on_call` (called back from a spare-time job) and `step/fitting` (a Deployer builds in an upgrade). Players don't see them.

## For other mods and data packs
- Block capabilities `create_coglings:control` (`CoglingControl`) and `create_coglings:gauge` (`CoglingGauge`) in `net.coglings.api`: a machine offers its own settings or a value to watch.
- Data maps for blocks: `create_coglings:controls` (which state properties a click changes, and whether it takes a sneaking click), `create_coglings:hand_fed` (see Chores below), `create_coglings:harvest` (which property shows that a plant is ripe, from which value, what it goes back to, and whether it is picked with a click).
- **Chores:** a line in `data/create_coglings/data_maps/block/hand_fed.json` teaches Haulers a task at a block that has no inventory: click this block with that item. `{"values": {"mymod:engine": {"items": "#mymod:oils"}}}` makes the block a place to drop off on a Hauler card, and the Cogling holds out one item at a time. With `"property"` and `"when"` the chore is only done while the block looks like it needs it, and the click is a player's whole click, so the item does what it does in your hand: `{"values": {"minecraft:candle": {"items": ["minecraft:flint_and_steel"], "property": "lit", "when": ["false"]}}}` has a hauler relight candles that went out. What the click gives back (an empty bucket, a filled bottle) goes back into its load.
- Block tags `create_coglings:airship_parts`, `submarine_parts`, `ship_parts`, `car_parts` and `propellers`: what tells one kind of vehicle from another, for the neck gear of its crew.
- Item tag `create_coglings:worn_on_head`: what a Cogling puts on its head when handed it.
- Block tags: `not_operable`, `press_only`, `locked_gates`, `click_harvest`, `not_harvestable`, `not_storage`, `remote_receivers`, `item_hatches`, `fluid_hatches` (blocks that face the container they fill) in `data/create_coglings/tags/block`.

## Hats and spare time
- **Names:** type one at the top of the screen where you choose a look. No name tag needed. Empty the field to take the name away.
- **Hats:** a Cogling wears the hat of its trade, so you can see what it does from across the room. The trade follows from its card, its tool and where it works (the table below), and it is also what Engineer's Goggles, Jade and My crew in the handbook call it. Dye colors the trim of most hats along with the body. The Operator's two lamps are red while it waits and green while it works.
- **Vehicle crews:** whoever works aboard something that moves, and whose ship has a Winding Dock, wears something round its neck: a cream flying scarf on an airship, a brass diving collar on a submarine, a sailor collar on a ship or boat, a checked cloth in a car. It is known by the blocks it is built from (block tags `airship_parts`, `submarine_parts`, `ship_parts`, `car_parts` and `propellers`). Without one of those, what floats is a ship. Stepping ashore for a moment changes nothing. `crewGear` hides it for you.
- **Another hat:** a Brush opens the looks, with a row of hats below: no hat, the hat of its trade (the default), straw hat, hard hat, captain's cap, watchman's helmet, top hat or engineer's cap. One you choose stays, whatever the job.
- **Anything else on its head:** hand it a flower, a sapling, a flower pot, a pumpkin, a cake, a lantern, a bucket or another small thing (item tag `worn_on_head`), and it wears that instead of its hat. Sneak + empty hand takes it off again; picked up or destroyed, it gives it back. `wornItems` hides them for you.
- **Holidays:** from 24 to 26 December those without a hat you chose wear a red cap, from 29 to 31 October a carved pumpkin. It goes by your computer's date and only you see it (`holidayHats`).
- **Duck and cover:** while a creeper is within a few blocks, a Cogling that is no guard has a cardboard box over itself and looks out of the slot. That is only a picture: it goes on working, and the box saves it from nothing (`duckAndCover`).
- **Build day:** every Cogling remembers the day of the year it was made (one that is older than this version takes the day it first wakes up in it). On that day it wears a striped paper hat, unless you chose a hat for it, and its goggles text says so. Picking it up and putting it down again doesn't change the day. It goes by your computer's date (`buildDayHats`).
- **Rain:** one that stands about in the rain with nothing to do puts up a little umbrella, out of its head or its hat. The cloth has the color of its paint, red without paint (`umbrellas`).
- **A pat on the head:** an empty hand on a fully wound Cogling makes it wiggle, and a few little cogs fly up (`pats`).
- **Overwound:** go on winding a full Cogling, ten times in a row, and it runs in circles for three seconds with its arms flung out, then sits on the floor for three more while the stars go round its head. It loses nothing by it, and you can only do it to one that is not at a ship's controls (`overwinding`).
- **Hat tips:** two that meet face to face on their way lift their hats to each other, at most every 30 seconds (`hatTips`).
- **Welcome back:** when you have been away from a Cogling for a day of the game or more, it waves the first time it sees you within 12 blocks, if it has nothing to do. That takes the place of its usual salute, and makes no noise (`welcomeBack`).
- **Catch:** two with nothing to do that stand 2 to 5 blocks apart throw a cog back and forth six times now and then. No cogwheel is used up, and a Cogling that gets work stops at once (`gamesOfCatch`).
- **Round the fire:** at night, and in a thunderstorm, a Cogling with no job sits down two blocks from a lit campfire within 6 blocks and holds its hands out to it. In the morning, when the fire goes out or when it is given a card, it gets up again. A campfire comes before a Cubby (`campfires`).
- **First day:** a Cogling put down for the very first time wears an "L" plate on its chest for a day and salutes every Cogling and player it meets, once each. A number plate takes the place of the "L" (`firstDay`).
- **Work pals:** two Coglings of the same owner that have worked side by side for about 40 minutes become pals. After a delivery they stop for a high five when they pass each other, at most once a minute, and after their shift they pick neighboring seats and have their tea together. Goggles show the name of the pal. Each has one pal; if the two are far apart for more than two hours of play, there is room for a new one (`workPals`).
- **Little presents:** every two to four days a Cogling with nothing to do that is near you hands you something small: a flower, a Shiny Pebble, or from a Cogling with a Route card a Postcard from its furthest stop. They are only keepsakes, and nothing is taken out of your chests (`littlePresents`).
- **Pool day:** by day a Cogling with Sealed Joints and no work now and then runs to a bank or dock up to three blocks above still water (two deep, with a block of water all around) within 8 blocks, jumps in like a cannonball, floats there for one or two minutes and swims back to where it stood. At most three do it at once, and a card or any other call ends it. Every swimmer with nothing to do lies down on its back in a rubber ring when it floats at the top, and spouts water now and then. The ring has the color of its dye (`poolDay`).
- **At ease** for a while, they look round, polish their key, stretch, sit down and nod off, and they dance when a jukebox starts nearby.
- **Work songs:** three or more of one owner's Coglings working within 10 blocks hum a short tune every few minutes. The volume of Jukebox/Note Blocks turns it down.
- **Noises:** each Cogling has a voice of its own, a little higher or lower than the others. It sounds like a small, cheerful computer that talks through its nose, and babbles in syllables of its own. Everything else it does sounds like that too, only softer: its key when it is wound, its steps, its head when it looks round, and its arms at work.
  - A puzzled "boo-weh?" or "moo-beep?", going up at the end, means that something keeps it from its job: a full chest, a mark that is gone or out of reach, a missing tool or upgrade. It asks after a few seconds (10 for a full chest) and then ever more rarely, at most every 5 minutes. Goggles show what is wrong.
  - A happy "ba-dee-wah!" means that there is nothing left to do after at least half a minute of work, and at most every 2 minutes. One that always has something to carry never cheers.
  - It ticks in the last fifth of its spring, slower and slower. Only the nearest three can be heard, from 6 blocks. One that stands around doesn't use its spring and is quiet.
  - Steps are heard from 6 blocks, and only those of the nearest three.
  - Each player sets how loud they are with `noiseVolume` (0 = silent), `ticking` turns only the ticking off and `footsteps` only the steps.

### Trades
A Cogling is called what its card says, and wears that hat. Where the card leaves it open, such as on a card from an older version, what it holds and does decides: a guard with a Potato Cannon is a Spudslinger, a hauler that fills burners a Stoker, one that works aboard a ship a Deckhand.

## Settings
In the game: Mods, Create: Coglings, Config. Or edit the files: `create_coglings-server.toml` (rules, the same for everyone; also per world in `serverconfig`) and `create_coglings-client.toml` (what you see). Changes work right away, also for Coglings that are already there. Only the stress of a dock or crank on a shaft that is already turning changes when that shaft starts again.

| Group | What can be set (default) |
| --- | --- |
| `power` | Strength at a crank `crankOutput` (2 = 512 SU at 32 RPM, a player makes 256), cost of cranking (4), fastest speed without a Speedometer (32), how quickly the cost grows with speed `costOfSpeed` (1) |
| `upgrades` | Slots (3), one more for equipment (on), minutes of work until rank V (600) and how much of it is kept when a specialty is taken off (0.5), and what each upgrade does: winding (x2), items per trip (64), fastest cranking (64), range (x2), walking speed (x1.5) and its cost (x1.25), tank (12,000 mB), Winding Pack (48,000 winding), extra health (12) and armor (5), steepest deck (70), how far music reaches (12) and what each mood does (20%), how far the whistle calls (32), swimming speed (x1) |
| `windingDock` | Winding time `windingTime` (45 seconds), stress `stressImpact` (2 SU per RPM), what rotation (0.25) and fuel (12, 0 = no fuel) store, the dock's own spring (48,000) |
| `spring` | Full spring (24,000), when they look for a dock (20%), winding by hand (240 per turn, so 20 seconds for a full spring; 0 = docks only) and its hunger, cost of walking (1), driving (2), steering (1) and each action (10), what Maintenance gives (3,000) |
| `body` | Items per trip (16), walking speed (0.25), health (20), armor (8), repair per alloy (5) |
| `range` | Work (48), dock search (32), Job Board (24), bell (32), roll call (15 s), marks per card (16), largest area (8), longest pause (60 s) |
| `jobs` | Each of the ten jobs on or off |
| `trades` | Guards' damage (4) and its cost, how often an animal is milked (300 s), how long a bite takes (20 s) and how often it is landed (35%), rebuilding (on) and how long damage is remembered (7 days), putting out fires (on), how far they toss (9), a Medic's bandage: hearts `bandageHearts` (3), wait `bandageWait` (15 s) and winding `bandageCost` (100), the longest a Yardmaster keeps a vehicle `yardHold` (300 s) and how much faster cargo moves at a berth `yardSpeed` (50%), a Quartermaster's winding `mendCost` (500) and seconds `mendTime` (3) per material and its range `mendRange` (32), a Paver's lamps `lampEvery` (12) and widest gap `longestBridge` (8) |
| `routes` | Longest route (20,000 blocks), cars (8) and ships (2) per player under way, cars travel unseen (on), going on while the owner is away (as the card says) |
| `party` | How many come along `partySize` (4), how fast they run `partyPace` (x2.1), how near they have to be to wind together `partyWindRange` (5) and how much longer that takes for each after the first `partyWindMore` (a quarter) |
| `behavior` | Open doors and gates (on), drive vehicles (on), climb back aboard (on), owners only `ownerOnly` (off; whoever is on the owner's scoreboard team or in their party of Open Parties and Claims, and operators, may too), Coglings per player (0 = no limit), work songs (on), the handbook with the first Cogling `giveHandbook` (on), a chapter in FTB Quests `questChapter` (on), and the small things they do for fun, each with a switch: `pats`, `firstDay`, `workPals`, `littlePresents`, `poolDay`, `overwinding`, `hatTips`, `welcomeBack`, `gamesOfCatch`, `campfires`, `teaBreaks` (all on), riding Chain Conveyors `rideChains` and elevators `rideElevators` (on), how many mineshafts of a hundred have a lost Cogling `lostCoglings` (50) |
| Display (client) | Goggle information, outlines and hints of the card, a Cogling's marks seen through goggles `goggleMarks` (on), signs over stuck Coglings `stuckMarks` (on), idle poses, service pins on the chest (on), how loud Coglings are `noiseVolume` (100%), ticking of low springs `ticking` (on), footsteps `footsteps` (on), things worn on the head `wornItems`, holiday hats `holidayHats`, cardboard boxes `duckAndCover`, neck gear of crews `crewGear`, build day hats `buildDayHats` and umbrellas `umbrellas` (all on) |

All costs at 0 means they never need winding again.

## Balance of the defaults
- Full spring: 24,000 tension (36,000 with a Mainspring, 48,000 with a Precision Mainspring). Walking costs 1 per tick, cranking 4 per tick.
- Dock on rotation: 64 SU at 32 RPM, always drawn, puts 1/4 tension per RPM per tick into the dock's own spring. It hands over 27 per tick, so a full wind takes 45 seconds. A Precision Mainspring takes 54 per tick and is full after the same time.
- Every speed on the slider keeps one Cogling and its own dock going for good.
- If the only dock is taken, or someone stands in front of it, a Cogling stops working at 5% and waits with its last bit of spring. A Cogling with a Mechanic card winds it meanwhile.
- Dock on fuel: 12 tension per burn tick. One coal gives 16 minutes of walking or 4 minutes of cranking. In a Little Boiler, which needs no dock, it gives a quarter of that.
- Cranking at 32 RPM makes 512 SU, twice what a player makes (`crankOutput`). Measured in the game after paying for the dock: one Cogling averages 380 SU (a Starbuncle Wheel with gold makes 384), but its power pauses for about 37 seconds every 4 minutes. Two sharing one crank give 444 SU with the shaft turning 96% of the time. Two with a crank each and one dock give 822 SU.
- This is net free power, like Create's water wheels. The price is the build cost: brass, an electron tube and a clock per Cogling, plus the dock (about half of that off an assembly line).
- Maintenance is not free winding: a gift of 3,000 tension comes out of the mechanic's own spring, and what a Winding Pack gives comes from a dock. It fills at 108 per tick.

