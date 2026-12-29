# Divine Relics

A God of War mod for Minecraft 1.19.2 (Forge 43.3, GeckoLib 3.1.40, Java 17). Several agents work on it, often at the same time.
These rules keep it readable. Where a rule and the user's word differ, the user's word counts.

## Commands

Gradle needs Java 17. If the computer uses another version, put `JAVA_HOME=<folder of Java 17>` in front.

| What | Command |
|---|---|
| Compile the mod and the arena tests | `sh gradlew --offline compileJava compileGametestJava` |
| Unit tests | `sh gradlew --offline test` |
| One unit test class | `sh gradlew --offline test --tests '*FlightPathTest'` |
| All unit and arena tests | `sh src/gametest/run-gently.sh --offline` |
| Only the tests your changes can affect | `sh /c/divine-relics/blockbench/remodel/tools/check.sh <name>` |
| Before a merge: whatever has not passed yet | `sh /c/divine-relics/blockbench/remodel/tools/check.sh <name> merge` |
| Start the game | `sh gradlew --offline runClient` |

Run only one of these at a time across all sessions, and none that compiles while the user's game is open. Look for a running
Gradle or Minecraft first. Never stop a program that another session or the user started. `check.sh` waits for its turn by itself;
`<name>` is the name of your session. While it waits you may go on writing, while it runs leave your files alone.

## Rules

1. **Commit every approved step.** One feature or fix per commit, and only when it compiles and the tests it touches pass.
   Build a whole piece before you check it, and collect all corrections from a review before you check again: no run for one small
   change. `check.sh <name>` runs the tests your changes can affect; before a merge, `check.sh <name> merge` runs whatever has not
   passed yet for this content. Stage the files by name, never with `git add -A`: other people's work may lie next to yours. Push, or
   merge into `master`, only when the user says so.
2. **One agent per area.** Work on your own branch, in your own worktree, and say which files you will change. Shared files
   (`event/`, `init/`, `core/networking/`, the config, `en_us.json`, `sounds.json`) get the smallest possible change. Merge into `dev`
   one branch at a time, and run `check.sh <name> merge` after each merge: it only repeats what the two branches can break in each
   other. Several finished branches may be joined on a trial branch and checked there once.
3. **Search before you build.** Look for an existing class or method that does the job, and extend it. No second version of something
   that is already there.
4. **One package per relic, boss or feature**, as in `flight/`. Shared event classes only pass things on: the logic belongs to the
   feature.
5. **Split by job, not by length.** A class keeps its decisions and what Minecraft expects from it. If it does several separate jobs,
   the next new job gets a class of its own, even if only this one class uses it (`HammerFlight` and `BreakThrough`). 500 lines are
   a reminder to take a look, not a limit. Don't scatter logic that belongs together.
6. **No leftovers.** A removed feature goes completely: code, sounds, texts, settings, guidebook. No commented-out code, no debug
   messages, no test helpers in `src/main`. If the user wants something kept for later, say so in a comment.
7. **Every behaviour gets a test.** Write the promise into `src/gametest/INTENDED_BEHAVIOUR.md` first, then the test, and keep the lists
   in `OVERVIEW.md` and `README.md` up to date. A test for a bug must fail without the fix. Change an existing test only when the
   intended behaviour changed, never to make it pass.
8. **The server decides** hits, damage and broken blocks. Effects and drawing run on the player's side only. Balance numbers belong
   in `DivineRelicsCommonConfig`, each with an explanation.
9. **"Done" means checked:** it compiles, the tests pass, and anything visible was looked at in the real game. Say plainly what you
   did not check.
10. **A fresh agent reviews** every feature before it is merged, one that did not write it.

Don't mix tidying up with a change in behaviour: make two commits.

## What the code doesn't tell you

- **The tests run without graphics.** All of them can pass while the game crashes at startup, so start the game after changing
  anything in `client` packages, particles or event subscribers.
- **Nested `@EventBusSubscriber` classes** need different names within one package. With the same name, Forge runs one of them twice
  and the other never.
- **Players are moved by their own game.** The server works out their movement too and is a step ahead, so a landing only counts once
  the player's game reports it. `moved wrongly!` in the log is the sign of getting this wrong.
- **Network packets:** raise `PROTOCOL_VERSION` in `DRMessages` whenever a packet is added, removed or changed.
- **Registry names are stored in players' worlds.** Don't rename them. If one has to go, handle it in `DRGameEvents.onMissingMappings`.
- **Settings are read when the game starts**, so a changed value needs a restart.

## Models, textures and animations

- Read `blockbench/remodel/STYLE.md` before touching any of them. It holds the style, the export scripts and the user's feedback.
- Show the user the old and the new version side by side. Nothing goes into `src/` before they approve it.
- The user edits models by hand. Compare with your own last version first, and build on their changes.
- `blockbench/` is ignored by git, so a worktree doesn't have it. Use the one in the main folder.

## Leave alone

- `run/saves` holds the user's own worlds. Test in a world of your own, or in a copy.
- Files and changes that aren't yours: don't revert, move or delete them. Ask first.
