# Releasing Coglings

Nothing here happens by itself, and nothing is published without the owner's yes.

## Where
- **CurseForge:** the place to publish. Its [rules](https://support.curseforge.com/support/solutions/articles/9000197279-moderation-policies) don't bar mods written with AI. They only ask for a note on AI-made showcase images that could mislead. Ours are drawn from the mod's own models or taken in the game.
- **Modrinth:** not possible as a public project. Its [rules](https://modrinth.com/legal/rules), section 6, say that projects "may not be published publicly if the contents are primarily or entirely a product of AI output". Read on 2027-01-02; look again before deciding otherwise.
- **GitHub:** a release with the same jar, for those who don't use either.

## Version numbers
`major.minor.patch`. New features raise the middle number, fixes only the last one. The number stands in one place, `src/main/resources/META-INF/neoforge.mods.toml`; the build names the jar after it. Never upload two different jars under one number.

## Steps
1. All pull requests for this version are merged and played. A world from the last version loads.
2. In `CHANGELOG.md`, rename "Unreleased" to the version. Bring `release-notes-<version>.md` up to date.
3. Look through the pictures in `docs/images` and the text in `curseforge.md`: number of jobs, looks, upgrades, hats.
4. Commit, then build on the desktop: `bash build.sh`. Cloud builds borrow two classes of the Let It Walk support from the 1.0.0 jar, so don't release those.
5. `bash tools/release-check.sh build/create_coglings-<version>.jar`. It stops a jar with the wrong version, without license, or with pictures that are not the repository's own, such as Sphax textures. Those belong to the modpack only.
6. Start the game once with only Create and this jar.
7. Ask the owner. Then upload: file type **Beta** for the first public version, **Release** once it has been out for a while without serious reports.
8. Tag the commit `v<version>` and make the GitHub release with the same jar and notes.
9. Under the next version, start a new "Unreleased" part in the changelog.

## What was tested for 1.1.0
On 2027-01-02, with main at 4b043d4:
- A world made with 1.0.0: all 13 looks, 13 upgrades, 10 jobs, a Cogling with two jobs, a dock, and Coglings, cards and records in a chest. Everything was still there. Settings that were changed are kept. Loaded again on main at 5403174, with the look parts in: all 13 looks are still worn, also the three that are no longer offered.
- Servers with NeoForge 21.1.219 (the oldest allowed) and 21.1.269 (the newest), each with only Create 6.0.10.
- A server and a client with the newest versions of 22 mods at once (Sodium on the client as well), among them JEI, Jade, Sable 2.0.7, Aeronautics, Deep Seas 3.4.10, Create: Enchantment Industry 2.5.5 and Farmer's Delight.

Not tested: a real graphics card with this build, shader packs, and FTB Quests, High Seas and Let It Walk in that mix.
