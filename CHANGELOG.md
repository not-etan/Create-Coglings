# Changelog

## Unreleased
- Coglings can be named without a name tag, at the top of the screen where you choose a look
- Coglings can be heard: the key ratchets up as the spring tightens, a low spring ticks slower and slower until it runs down, a new card is greeted, a name is celebrated, and one that can't do its job asks "mwah?"
- Their voice slides and goes "wah" like a toy with a rubber mouth, and what they say most comes in two to four versions
- A Cogling cheers once when a long stretch of work is done, never for each delivery, and no longer has footsteps
- The Battery Pack is now the Winding Pack and holds winding instead of FE: a Maintenance Cogling fills it at a Winding Dock and winds the others where they work. Energy can no longer be hauled; what is left in a pack becomes winding. The settings `batterySize` and `windingEnergy` are replaced by `packWinding`
- It has two springs instead of lamps, in the world and as an item: the tighter they are, the more is in it
- New settings for each player: `noiseVolume` and `ticking`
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
