# Arena tests

Small arenas inside Minecraft in which one thing at a time is tried out: a player throws Mjölnir at a husk, somebody falls 100 blocks with
the Guardian Shield, Thor hits a raised shield, and so on. The game then says green (as intended) or not.

The tests check **what the mod is supposed to do, not what its code does**. What it is supposed to do is written down in
[INTENDED_BEHAVIOUR.md](INTENDED_BEHAVIOUR.md), with a source for every line: the guidebook, the settings, the texts, the changelog and your own
decisions. All tests are listed in [OVERVIEW.md](OVERVIEW.md).

| | |
|---|---|
| Tests | 852, in 41 classes |
| Promises covered | 456 of 490. Missing: LA-9, the axe's return speed setting, because settings are only read when the game starts, and RU-6, how calm the body stays, because that is up to the player's own game (RunicMotionTest and PlayerPoseTest check it). Also MB-4: how long every move lasts (BossMovesTest compares it with the animations). Also GS-11: how the shield unfolds and parries (ShieldSignalsTest, ShieldMovesTest, ShieldPartsTest, ShieldInFrontTest). Also GS-13: the fall behind the shield (ShieldFallTest). Also DS-12: the thrust as one sees it (SpearPoseTest, OwnSpearTest). Also DS-14: the spear in the hand (SpearInHandTest). Also MO-10: the pose with the fork (ForkPoseTest, OwnStrikeTest, ForkGlowTest). Also LA-22: what one hears of the ice (FrostSoundsTest, SoundFilesTest; that every sound comes once and at the right moment was only checked in the game). Also SO-1: how sounds in stereo fade (StereoSoundsTest). Also SO-2: the same. Also SO-3: the same. Also SO-6: how loops come and go (HeldSoundTest, WeaponSoundsTest, StereoSoundsTest). Also SO-10: how loud the thunder is (QuietLightningTest). Also SO-11: how far hammer and axe are heard (SoundFilesTest). Also SO-12: what is louder than its recording (StereoSoundsTest). Also SO-14: when the blades are heard (BladesRulesTest). Also SO-15: when the shield is heard to fold (ShieldFoldsAloudTest). Also SO-4: how long music is read (LongRecordingsTest). Also RS-1: how creatures are drawn (SolidBoneTest, KeyTrackTest, WatchedPlacesTest, CanvasTest). Also RS-2: long animations (KeyTrackTest). Also RS-3: what stays in the memory (FrostGroundTest, LeftWorldTest). Also RS-4: when the movements are made (RunicMotionTest). Also MO-11: the strike through one's own eyes (OwnStrikeTest; that the view jolts was only looked at in the game). Also MO-15: what a staggering player sees and hears (StaggerLookTest; the picture itself can only be looked at in the game). Also YB-7: how the branch looks (BranchLookTest). Also MB-19: only one fight music at a time (MusicTurnsTest; what really sounds in a fight was only checked in the game). Also SO-18: how loud the music is (MusicLoudnessTest). Also SO-17: when it is heard to be knocked down (ShieldSoundsTest). Also SO-23: when the burning pieces are heard (BurningPiecesTest). Also RS-5: the picture of a paused game (PausedGameTest; that Thor does not turn was only looked at in the game).. Also BC-22: KickedAwayTest checks it, because it is about the screen of the player who has kicked somebody away. Also KH-28: it is only drawn, and was looked at in the real game. Also GS-15: it is only drawn (ShieldWindTest; looked at in the real game). Also MG-8: that every new shop has a gateway (ShopFileTest; what one sees was looked at in the game). Also MG-12: what one hears of it (SoundFilesTest; nobody has listened to it in the game yet). Also VP-5: every weapon but the hammer (tried out in the game). |
| As intended | all 852 |
| Known mismatches | none |

None of this is part of the released mod file.

## Running them

**Without opening the game** (about two and a half minutes for everything): run the Gradle task `runGameTestServer` in your IDE, or

```bash
sh gradlew runGameTestServer
```

If the computer gets hot or runs on battery, use the gentle way. It runs all unit tests and all arena tests on the efficient cores only:

```bash
sh src/gametest/run-gently.sh
```

Gradle needs Java 17 for this project. If your computer uses a newer one by default, put `JAVA_HOME=<folder of Java 17>` in front.

It ends with a summary. *"required tests failed"* means something broke. *"optional tests failed"* are the known mismatches; each one says in
plain words what went wrong. Every run starts in a new, flat world in `build/gametest-run`; your own worlds are never touched.

**Inside the game**, to watch:

1. Start the development client (`runClient`) and create a **creative, superflat** world with cheats. Not a normal world: there the arenas end up
   underground and gravel falls into them.
2. `/function divinerelics:gametest/prepare` switches off weather, night and natural mobs.
3. Stay in creative mode, or Thor will come for you.

| Command | What it does |
|---|---|
| `/test run <name>` | runs one test, for example `/test run thorkick_throwsfurtherthanhammer` |
| `/test runthis` | runs the nearest arena again |
| `/test runfailed` | repeats everything that failed |
| `/test runall` | runs everything. Takes long, because the game runs at normal speed |
| `/test clearall` | removes the arenas |

Beacon colours: **green** = as intended, **red** = something broke, **orange** = known mismatch.

**The showroom** is for things only a person can judge, such as animations and particles. Signs say what you should see:
`showroom_thorattacks`, `showroom_weaponsflyingoutandback`, `showroom_stuckspears`, `showroom_draugrandhelwalkerattacks`, `showroom_brokandsindri`.

## Known mismatches

None at the moment: the mod does everything these tests check as promised.

If a test ever shows that the mod does something else than promised, and you cannot decide right away which one is right, give the test
`required = false` and add a line `KNOWN MISMATCH:` to its comment. It is then reported, with an orange beacon, without failing the whole run. **Once you
have decided:** change either the mod, or the promise and the test, and remove both marks again.

## Questions that came up, without a test

- Draugr and Hel Walkers hit from about 3.2 blocks away (middle to middle), also up a pillar three blocks high. Is that the right reach?
- Light hardly keeps them away: they appear on lit ground too, except right next to a torch. Other monsters need complete darkness.
- In snowy taigas both kinds are at home, so there a player meets twice as many groups.

## Hidden on purpose

The gauntlet and Motosignir need longer to recover when used from the off hand (HG-7, MO-6). Players are not told; please keep it out of the guidebook.

## How a test looks

Every test has a comment with three parts, so you can understand it without reading the code:

- **WHAT** should happen for the player,
- **WHY**: the number of the promise,
- **HOW** the test tries it out and what it measures.

To write a new one, add the promise to INTENDED_BEHAVIOUR.md first, then copy a similar test. Always build in a comparison, such as a second husk
outside the radius: a test that would also pass without the feature is worth nothing.

| Folder `support` | |
|---|---|
| `Arena` | a stone floor with invisible walls; (0, 0, 0) is its middle. Spawns mobs and players, runs things later, cleans up |
| `TestPlayer` | a realistic player: throws, blocks, falls, dies, respawns, reconnects, and records what their own game would be told |
| `ClientCopy` | what a player sees of an entity on their screen: a copy that only knows what the server tells the client |
| `OwnGame` | the game on a player's own computer, which moves them through the world as it knows it (`OwnWorld`), at the end of a line that may be slow and may stutter |
| `Chains` | what a player's own game knows of the Blades of Chaos of everybody else, and how one of them pulls the player |
| `TestServerSetup` | rules for the headless server, which runs faster than normal time |

## What these tests cannot see

They run on the server side of the game. Animations, particles, how something sounds, and the shield key itself need your own eyes and ears: use the
showroom. What the server tells each player's game (sounds, boss bars, stuck spears, knockback) is checked.
