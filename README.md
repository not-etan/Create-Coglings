# Create: Coglings

Small wind-up brass workers for [Create](https://modrinth.com/mod/create). Show a Cogling its job with a Punch Card and it hauls, cranks, farms, fishes, guards and even flies your airship, until its spring runs down.

**Minecraft 1.21.1 · NeoForge 21.1.219 or newer · Create 6.0.10 or a newer 6.0.x**
Needed on the server and by every player. Create is the only mod it requires.

## Getting started
1. Craft a **Cogling** and place it. It starts wound down.
2. Wind it: hold right-click with an empty hand, or build a **Winding Dock**. The dock runs on rotation or furnace fuel, and Coglings walk to it on their own.
3. Right-click the air with a **Punch Card** to choose the job, then right-click blocks to mark them.
4. Right-click the Cogling with the card. You keep the card, so one can brief a whole crew.

Ponder scenes in the game show how everything works, and Engineer's Goggles show what each Cogling is doing.

## What they can do
- **Ten jobs:** haul, crank, harvest, gather, operate machines, maintenance, guard, herd, fish, and drive or sail a route.
- **Thirteen upgrades, three slots:** more winding, bigger loads, faster cranking, a tank or battery pack, swimming, a second job and more. Three slots don't fit everything, so you build specialists.
- **Fair power:** one Cogling at a Hand Crank makes 512 SU at 32 RPM, twice what a player does, and has to be wound in return.
- **Thirteen looks, six hats, any dye:** right-click the air with a Cogling in your hand, or a placed one with a Brush.
- **Music:** a Pocket Jukebox, records you press yourself, and five tunes of their own.
- **Settings for nearly everything:** Mods, Create: Coglings, Config.

Recipes, numbers, every job and every setting are in the [full guide](docs/GUIDE.md).

## Works well with
None of these are needed. JEI and Jade; Sable with Create: Aeronautics and Simulated (moving ships); Deep Seas; High Seas; Let It Walk; Dash Panels; Automobility; TFMG; Create: New Age; Steam 'n' Rails; Create: Enchantment Industry; Immersive Melodies; Ribbits; Tide. Machines of other mods mostly work without special support, through their levers, buttons, number boxes and block states.

How they crew airships, submarines, boats and walkers: [docs/CREWS.md](docs/CREWS.md).

## For other mods and data packs
Machines can offer their own settings to Coglings through the capabilities in `net.coglings.api`. Data maps and block tags cover the rest, see the [guide](docs/GUIDE.md#for-other-mods-and-data-packs).

## Building
The build is a Bash script (Git Bash on Windows) and downloads nothing. It needs JDK 21 and a Prism Launcher installation with NeoForge 21.1.268, plus a mods folder with Create and the supported mods it is compiled against. The exact jars are listed in `tools/env.sh`.

1. Write the path of that mods folder into `tools/env.local.sh`: `MODS="C:/path/to/minecraft/mods"`
2. Run `bash build.sh`. The jar ends up in `build/`.

Textures, models and Ponder scenes are drawn by the Java programs in `tools/`. Change them there, not in the pictures: the build writes the Cogling's models and sheets and the Ponder scenes again each time.

## License
[MIT](LICENSE). Coglings is an add-on and is not affiliated with the Create team.
