# Changelog

## Unreleased
- Rounds: the Route job now works with only Create installed. A Cogling walks a way you recorded on foot, stop after stop, and carries cargo between the chests marked at the stops. With Automobility a button on the card says whether such a way is walked or driven
- Forester: a Harvest Cogling with an axe fells whole trees around its mark, brings in the wood and plants a sapling where each stood. Log walls and trees without grown leaves are left alone
- A Cogling wears a flower, a flower pot, a pumpkin, a cake and other small things on its head when handed one (item tag `worn_on_head`). Small things stand on its own cap, and a bucket is worn upside down like a helmet
- On a few days in December and October, Coglings without a hat of their own turn up in season
- Duck and cover: a cardboard box while a creeper is close. Only a picture: it ducks until all of it fits, and only its feet show when it walks
- Job Board: pin up to six Punch Cards to it, and your Coglings without a job nearby take one by themselves. Each card asks for one to eight hands. The card stays pinned, so the next free Cogling takes over when one is sent elsewhere
- Crew Ledger: a book with one line for each Cogling you own, also those in places that aren't loaded. Those that need you come first, and a click makes one glow through walls
- At login you are told which of your Coglings are stuck or run down
- `/coglings crew` prints the crew list into the chat
- Coglings climb ladders and scaffolding, up and down, wherever their way leads over one
- Brass Pole: a pole through a hole in a floor that Coglings climb and slide down. Players climb it like a ladder
- New setting: `boardRange`
- Fixed: a Punch Card could not be pinned to a Job Board by hand
- Fixed: a Job Board on a ship dropped copies of its cards when the ship was assembled
- The cards on a Job Board follow their ship, as a Cogling's own card does
- A Job Board gives every card one hand before any card gets a second, takes only Coglings that are up to the card, and a board without an owner no longer hires other players' Coglings
- A forester whose axe breaks takes another from the chests its wood goes to
- Saplings are no longer cut as if they were ripe crops
- New display settings: `wornItems`, `holidayHats`, `duckAndCover`
- Coglings can be named without a name tag, at the top of the screen where you choose a look
- With FTB Quests installed, its quest book gets a chapter about Coglings, with up to 39 quests. Setting: `questChapter`
- Coglings can be heard: the key ratchets up as the spring tightens, a low spring ticks slower and slower until it runs down, a new card is greeted, a name is celebrated, and one that can't do its job asks "mwah?"
- Three new Ponder scenes: jobs that are done in an area, feeding Blaze Burners, and Coglings as Stock Keepers and train conductors. The guide covers them too
- A pilot that is picked up at the helm puts the controls back to rest, so the ship no longer goes on without it
- Tank Pack, Winding Pack and Duty Roster have information pages of their own in JEI
- A Cogling without Brass Plating says so when you offer it a weapon
- One with a Duty Roster no longer clicks each time it has a look at its other card
- The settings for the whistle's range and for swimming show their names
- Their voice slides and goes "wah" like a toy with a rubber mouth, and what they say most comes in two to four versions
- A Cogling cheers once when a long stretch of work is done, never for each delivery, and no longer has footsteps
- The Battery Pack is now the Winding Pack and holds winding instead of FE: a Maintenance Cogling fills it at a Winding Dock and winds the others where they work. Energy can no longer be hauled; what is left in a pack becomes winding. The settings `batterySize` and `windingEnergy` are replaced by `packWinding`
- It has two springs instead of lamps, in the world and as an item: the tighter they are, the more is in it
- A Winding Dock fills a Precision Mainspring in the same time as an ordinary spring, so its wearer spends half as much time at the dock
- New settings for each player: `noiseVolume` and `ticking`
- Surfaces that lay in the same place no longer flicker through each other, on nine of the looks and several upgrades
- Coglings that are low and long no longer sink their heads and claws into the floor when they run down, nod off or brace, and stay on their wheels while they do
- Under a low ceiling a Mantel and a Kettle keep their faces clear, and a folded hat no longer lets the head show through
- The Grip Soles item has the colors of the soles that a Cogling wears
- Large crews cost the server far less. A hauler that cannot reach its chest waits longer before each new try, up to two minutes, instead of trying again every 14 seconds for ever; searches for a way take turns instead of all falling into the same tick; and each search does less work
- A thousand Coglings at cranks take well under half the server time they did, and every other job a little less
- Coglings are drawn with far less work: paint and eyes no longer draw the whole body a second and third time, and Coglings that stand together go to the graphics card together. New setting for each player: `drawInBatches`
- Items thrown between Coglings no longer make the shine of enchantments and see-through things in hands draw too early

## 1.0.0
First release, for Minecraft 1.21.1, NeoForge and Create 6.0.10 or a newer 6.0.x.
- Coglings with ten jobs, given to them with Punch Cards
- Winding Dock, powered by rotation or furnace fuel
- Thirteen upgrades, thirteen looks, six hats
- Pocket Jukebox and records
- Crews on moving ships, cars and trains, when the mods for them are installed
