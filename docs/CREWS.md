# Crews: how it works inside (2026-12-28)
Read from the code of the mods named below (Sable 2.0.6, Aeronautics/Simulated 1.3.3 and Create 6.0.10, Deep Seas 3.4.8, Let It Walk 1.0.0), then measured on test craft.

## Ships
- A ship's blocks sit in a far-away "plot" of the same level; mobs on deck keep world coordinates. Rule: compare in the block's frame, move and turn in the world. `ships/Ships` returns its input unchanged without Sable; only `SableShips` names Sable classes.
- Every assembly gives a new UUID and a new plot. Marks therefore remember their place relative to the nearest Winding Dock (`card/Anchors`), whose own id moves along with the block data. A mark on land stays there; one that is out of sight is decided when it is seen again.
- `Aboard` keeps a Cogling at its place on deck while the ship is not loaded, and lifts it out of the deck after landing (decks snap by up to 0.45).
- Step height is 0.1 higher on ships: a deck is never exactly level, so one block would be too high by a hair.
- Mobs slide from about 37 degrees of tilt and fall from about 53. Seated ones stay (tested at 85), and a Cogling with Grip Soles holds on up to 70 and goes on working what it reaches.
- The game saves a passenger at its vehicle's x and z but its own y. For a seat on a ship that is a mix of two places: after loading it was below the world for a tick and lost 4 health each time, dead after five. `Cogling.addAdditionalSaveData` saves the seat's place, `onBelowWorld` ignores that tick.
- Ships far from every player unload with their crew, unless a pilot with a Route card has them under way: then they stay loaded (see Routes below).

## Machines (`machine/`)
- `Dials.at` finds the control under a click, `Dials.of` the one for a remembered `Setting(row, value)`. Order matters: `OtherLeverDial` knows levers only by their methods and comes late; `StateDial`, which only knows what a click did to the block, is the last resort.
- `Touch` asks the game for permission first. Create moves some levers inside that very event (`ItemUseOverrides`) and cancels it with a consuming result: that is not a refusal, and the value must be read again afterwards.
- Dials for other mods are wrapped (`Dials.guarded`): an unknown version puts only that dial out of use.
- The Steering Wheel is not held. It turns to the wanted angle and stays there.
- Left out on purpose (`not_operable` tag): Physics Assembler (would take the ship apart), walker legs and hinges, engines' hatches, navigation table, control panels as a whole, seats, tents, Scryer's Crystals.
- Keys that a player would hold (Linked Typewriter, Linked Controller on a lectern, Pilot Controls) are renewed every tick by `HeldKeys` and let go on every way out of the job: dock, unload, new card, death, a player who takes over.
- `StateDial` is the net under all this: it notices what a player's own click changes on any block and lets the card remember that state. The Cogling then clicks until the block is in it.
- Hatches (`Hatch`): the mark stays on the hatch, `ItemPort.handler` and `Flow` hand out the storage behind it, wrapped in the hatch's filter. A hatch and its container, both marked, count as one place, or things would go round in circles.

## Orders (`entity/Orders`, `Logbook`, `Claims`)
- One shared order per lookout and card. An order that has begun is finished everywhere before the opposite one is taken (30 seconds at most), so a short signal still gives one round on and one off.
- The Logbook is saved with the world: when each station was last done and which way a valve was turned. It moves with the marks.
- Waiting at a machine is a weak claim: another card's work takes it, a crewmate with the same card doesn't.

- Ordered cards (`Steps`): one running step per card. The Logbook holds where it stands, so a crew shares it and a reload goes on from there. Up in the order of marking, down in reverse. A lookout among the machines is a step that waits.
- `WorkJob.allowed()` asks the lookout for all other jobs. Maintenance has none.

## Submarines (Create: Deep Seas)
- A sealed hull keeps a crew dry; Coglings don't need air and don't drown.
- The ballast needs rotation at the Pump Controller: one Cogling at a crank (32 RPM) is enough. One tank for 75 mass.
- What to teach: Command Sub (speed, depth to hold, autopilot), Pump Controller, throttle and rudder. Good lookouts: the barometer (at half the hull's depth limit there is still time to rise, the alarm comes too late), hydrophone, cracks.
- One Cogling cranking an Electrolyzer feeds two Oxygen Diffusers.
- Hull repair: the Maintenance job hammers cracks out and closes holes with the block that was there, taken from a marked container. In the test a hull at 50 deep that would have ended with 14 crack levels ended with none. Far below the limit (55 in the test) even a mechanic can't keep up: rise.

## Boats (High Seas)
- Sails and anchors: a Hand Crank at the rope winch. A buoy has nothing to operate.
- Boat Engine, Operate: sit at the tiller, hold the keys and right-click with the card; or hold them, leave with Sneak and click the engine within a minute. Without keys it learns "Idle", switched off in its window "Off". The speed limit is part of the setting and can follow a signal.
- Route: one click on the engine teaches all five orders. A click after changing the speed limit takes over the new speed. The engine is switched off at stops longer than 5 seconds.
- Haul: the engine is a place to deliver fuel to, items only. An empty bucket that blocks it is given back first.
- `HighSeas` never makes the Cogling the driver: `BoatEngineBlockEntityMixin` only adds its keys to those of the player. So the seat stays free, and whoever sits down has the helm at once.
- The rudder pushes with speed times depth of the propeller: a boat turns so many degrees for each block it goes, and not at all where it lies. `Helm.rudder` therefore doesn't slow down for turns, and backs off when the bow has run into something. A boat whose propeller barely touches the water hardly moves or turns; ballast helps (107 mass: 1.9 blocks a second, 147: 3.9).

## Walkers (Let It Walk)
- Put a Winding Dock on the hull before writing cards and before assembling: marks only follow a ship that has a dock. Marks on legs are lost, each leg is a ship of its own.
- Pilot Controls: stand the walker up, take the controls, pick a gear, hold a direction, leave with Sneak, then click with the card. Do it again without keys for "stop". This needs the mod's client option `rememberWalkKeys`.
- Or by redstone: Coglings at Analog Levers beside the Connector (12 is a good walk, 15 a run) or at a Control Desk.
- Parking (Walker Core) is a setting too. Riders are safe in all gears.
- Piston hands and winches: a lever for the Redstone Link, or a crank on the winch's shaft.
- `let-it-walk-propulsion-fix` 0.1.1 crashed the test server when a walker with jets switched to flight (missing field `swimming`). `enabled = false` in `config/letitwalkpropulsionfix-server.toml` avoids it.

## Trains and cars
- A Cogling led to a seat with a Lead (before assembling, or straight onto a standing train) stays there. Click it with a Schedule and it is the conductor, whatever its card says.
- Handcars (`entity/Handcar`): a handcar is a train of Create without controls, so nobody counts as its conductor. While a wound Cogling sits there, its seat is entered as a conductor's seat; everything else is Create's own schedule. Far from players the Cogling is only a note inside the carriage, and `Handcar.away` takes the winding from that note once a second. A run-down train coasts up to 35 blocks and could end up behind a station, with no way back to it. So within 40 blocks of its stop it rolls in for free.
- Offroad cars: throttle (analog transmission: signal 0 is full drive, 15 rests) and steering by levers, wheel or a Linked Typewriter.
- Automobility: with a Mob Controller in front, a Cogling led into the car drives between its marks. It backs out of dead ends and goes on foot when nothing helps.
- Loose boats, carts and cars don't catch a Cogling at work.

## Routes (`route/`, `entity/job/DriveJob`, `PilotJob`)
- `Track` turns the recorded places into a line; every place on it is a number of blocks. Both drivers steer for a point ahead on that line, nothing searches for a way.
- Cars: `Fleet` turns a car into a note where chunks stop ticking and back again where they tick, or at a stop, which it has loaded with a ticket of radius 3 while there is something to do. The note moves once a second and pays the same winding. Every change raises a number kept on the car and its riders; `joins` refuses copies with an old number, so a crash can neither lose nor double a car. The small file is written at once. A car that has just come back is still remembered until its chunk has been saved.
- Ships: `Helm` knows six switches and measures how long the ship goes on turning, gliding and rising. The bow is learnt from the first straight run. `Fleet.sails` keeps a Sable force-load ticket while the pilot reports; after 30 seconds of silence it is dropped. On a steep piece of the way the ship waits for its height before it goes on, and arrives only at the right height; one that has risen as far as it can (45 seconds without getting higher) goes on anyway.
- After a restart, cars at a stop far away and ships under way are loaded again and go on without a player nearby.
- A driver only has the first seat, gets out whatever sits there, and leaves the car standing with the brake on when it vanishes or is called off.
- Measured: 24 cars that really drive take 0.8 ms of the 50 ms of a server tick together, unseen ones nothing that shows. An 1800-block round trip loaded chunks only around its two stops. Ships in the test ended 2 to 18 blocks off the line.
- A car turns in one go where there is room, to and fro where there is not, and looks for drops before and behind it.
- Sable waits for a chunk that has to be made first: the way ahead of a ship is asked for 5 seconds early.

## Ideas left out
A captain, jumping walkers, lighting burners with flint and steel (fire risk), Simulated's hand-held handles (they ask for a real player).
