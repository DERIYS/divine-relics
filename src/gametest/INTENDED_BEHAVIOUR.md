# What Divine Relics is supposed to do

This list is the yardstick for the arena tests. It was written from what players are **told**, never from the Java code:

| Short name | Source |
|---|---|
| Guide | the in-game guidebook |
| Setting | the explanation and default value of an option in `divinerelics-common.toml` |
| Text | item tooltips, chat messages, names and advancement texts |
| Changes | the descriptions of released changes (git history) |
| Decision | said by the mod's author while the tests were written |
| Minecraft | what every player expects from the normal game (vanilla rules) |

If a test and the mod disagree, either the mod has a bug or this list is wrong. Decide which one, then change that one.
All numbers are for the default settings.

## Mjölnir (MJ)

- **MJ-1** Thrown, it strikes and knocks back all living creatures within a 5 block radius and brings down lightning. *(Guide)*
- **MJ-2** Thrown, it hits all creatures in its path while flying. *(Guide)*
- **MJ-3** Right-clicking with an empty main hand calls the hammer back to its owner. *(Guide)*
- **MJ-4** Letting go of a charged hammer always throws it, also while sneaking. It carries its owner only by pulling them after it (MJ-28). *(Decision)*
- **MJ-5** Coming down after such a pull damages everything around the landing spot; the faster the dive, the greater the damage. In survival mode only. *(Guide)*
- **MJ-6** That landing does not hurt the owner. *(Minecraft: riding a weapon's own flight should not kill you; Guide: "dive")*
- **MJ-7** It is loyal: no other player can pick it up from the ground, neither thrown nor as a dropped item. *(Guide)*
- **MJ-8** It has to be charged for 13 ticks before it can be thrown. *(Setting)*
- **MJ-9** After a thrown hammer hits, it cannot be thrown again for 141 ticks. *(Setting)*
- **MJ-10** A melee hit deals 25 damage on top of the bare hand, a direct hit with the thrown hammer 25, the surrounding strike 10 right at the impact and less further away, about 7.5 four blocks away. *(Setting, Decision)*
- **MJ-11** Four lightning bolts are summoned when it hits a lonely target or the ground. *(Setting)*
- **MJ-12** On its way back it smashes blocks in its path, but leaves unbreakable blocks, chests and shulker boxes alone, and hits each creature once. *(Changes)*
- **MJ-13** Each creature takes the lightning strike at most once per flight direction. *(Changes)*
- **MJ-14** The owner is never hurt by their own hammer or its lightning. *(Minecraft: your own weapon's magic does not turn on you)*
- **MJ-15** The hammer is never lost: not when its owner dies, disconnects, goes through a portal or walks far away (over 100 blocks it returns by itself). *(Guide: "always loyal"; Changes; Decision)*
- **MJ-16** Mjölnir, like the other relics, survives lightning, fire and lava as a dropped item. *(Text: relics are fire resistant; item tag "can't be destroyed by lightning")*
- **MJ-17** In creative mode the hammer stays in the hand when thrown, and the thrown copy cannot be collected for free. *(Minecraft: tridents)*
- **MJ-18** A landing from 20 blocks or less strikes as well, with lightning, as soon as it smashes the ground (MJ-29). It only does as much damage as the player's speed is worth, less than from high above, and never hurts the owner. *(Decision)*
- **MJ-19** The hammer only carries whoever holds it: switching to another item during the flight ends a dive at once and makes the landing as deadly as every fall. *(Decision)*
- **MJ-20** Once it has come to rest, the hammer lies quietly on every player's screen; it does not jump up and down. *(Decision)*
- **MJ-21** Wherever the hammer hits, it never ends up inside of blocks, and it falls down when the block it stands on is gone. *(Decision)*
- **MJ-22** Called back, the hammer first stays as it is for a fifth of a second, while one hears the snap of the call; in the middle of a throw or a bounce it simply goes on for so long. Then it breaks loose slowly, gets faster and faster, swings out to the side of its owner's main hand and comes from there right into the hand that called it. The curve breaks no more blocks than a straight way would, and it goes through enemies that stand between owner and hammer. Without room in the inventory it drops to its owner's feet. *(Decision: as in God of War)*
- **MJ-23** Where the hammer hits, glowing lightning and smoke burst away from the surface, once per blow. *(Decision)*
- **MJ-24** The lightning of the relics and of Thor's hammer sets whoever it strikes on fire for eight seconds, players as well, but never the ground. *(Decision)*
- **MJ-25** The random bolts around the impact of a thrown hammer (MJ-11) come down up to 12.5 blocks away, on top of the ground there. They hurt like every other bolt of the hammer. *(Decision)*
- **MJ-26** Sneaking in the air after the catch dives, hammer first and faster than a fall. The dive goes where its owner looks and can be steered on the way, but it always goes down by at least 40 degrees. The whole body points along the flight, head first, with the arm stretched out and the hammer leading above the head. Lightning blazes around the hammer, sweeps back around the player and leaves a trail in the air, also through the player's own eyes. *(Decision)*
- **MJ-28** A sneaking right-click with the empty hand pulls the owner to the thrown hammer, while it flies, bounces or lies there, from up to 100 blocks away (farther than that it comes back by itself): the farther, the stronger, and a little slower close to it. Whoever catches it in the air goes on by inertia and can throw it and be pulled once more before they land. While it pulls, it does not bounce off (MJ-31) but smashes the first block it hits and sticks in the next one, and out of a wall its owner climbs onto the edge above it. After the second catch or the landing it needs the same rest as after a throw. *(Decision)*
- **MJ-29** Coming down after a flight with the hammer in the hand looks and sounds like Thor's smash with both fists: cracks, rings, sparks, stones and dust, the faster the fall the bigger, in creative mode as well. That alone hurts nobody; the damage of a dive is MJ-5. Without the hammer in the hand, in water or after a mere hop there is no smash. All of it comes at the moment in which the player touches the ground, together with the lightning of the dive. *(Decision)*
- **MJ-30** Whoever is pulled to the hammer (MJ-28) smashes the blocks in their way, the same ones as the hammer on its way back (MJ-12): no unbreakable blocks, no chests or shulker boxes, and nothing where the player may not build. Cobwebs, powder snow and berry bushes, which would hold them, go as well. What falls out of the blocks does not get into the empty hand that is about to catch the hammer. The hole is hardly larger than the player, and the blocks right around a hammer that lies there, or is just coming down, stay whole. *(Decision)*
- **MJ-31** Off a block the thrown hammer bounces, after the explosion and in the same moment, without a pause, a little different every time: its own thunder throws it up, it tumbles, gathers lightning at the top, where it almost stands still, comes down on its head and stands on the ground. It is in the air for as long, moves as fast and turns as fast as the Leviathan Axe that comes off somebody (LA-13). Without room above it, it falls at once. Off a wall it comes back a little, off the ground it goes on a little and comes down beside its own hole. That is no second blow and hurts nobody. It keeps away from walls and ceilings and can be called back, or pull its owner, at any moment. Creatures do not stop it (MJ-2), and Thor's hammer does not bounce. *(Decision)*
- **MJ-32** Whoever is pulled to the hammer (MJ-28) arrives there, also over a slow connection: if answers take up to half a second, or come in bursts, they get there on the ground, through blocks and in the air, only that much later, and are not thrown back on the way. That is also true for the second pull before they land, and for a hammer so far away that their own game does not show it. It makes no difference whether they keep the sneak key down: edges do not hold them, neither in the pull nor in a dive, and the key does nothing else until they let go of it or are back on the ground. And nobody ever hangs: if the pull brings its player no closer for two seconds, whatever the reason, it is over for everybody who sees them, and the hammer comes to them instead. *(Decision)*

## Leviathan Axe (LA)

- **LA-1** Every melee hit freezes the target; each further hit makes the freezing last longer. One hit freezes for 30 ticks (1.5 seconds). Players **and** mobs. *(Guide, Setting, Decision)*
- **LA-2** Only hits that really land freeze; blocked or dodged ones do not. *(Decision)*
- **LA-3** Thrown, it deals significant damage from a distance (18) and freezes the target for 200 ticks (10 seconds); for about 6 of them it is frozen through and loses health. *(Guide, Setting, Decision)*
- **LA-4** Right-clicking with an empty main hand calls the axe back. *(Guide)*
- **LA-5** Loyal: no other player can pick it up. *(Guide)*
- **LA-6** It must be charged for 10 ticks to be thrown. It has no throw cooldown. *(Setting)*
- **LA-7** On its way back it smashes blocks (except unbreakable ones, chests, shulker boxes) and hits each creature once. *(Changes)*
- **LA-8** Never lost: death, disconnect, portal, far away (over 100 blocks it returns by itself). *(Changes, Decision)*
- **LA-9** The return speed setting changes how fast it returns. *(Setting)*
- **LA-10** Freezing makes enemies slower and, once frozen through, hurts them, like powder snow. *(Guide: "rendering them immobile for longer"; Minecraft)*
- **LA-11** Called back, the axe flies in the same way as the hammer (MJ-22), but sets off at once, without waiting for a snap. *(Decision: as in God of War)*
- **LA-12** Where the thrown or returning axe hits, ice, mist and snow burst away from the surface. *(Decision)*
- **LA-13** Thrown at somebody, the axe bounces off, a little different every time: up and back while it slows down, then fast into the ground, where it sticks on its head. It hurts nobody else on that way, keeps away from walls and ceilings, and can be called back at any moment. *(Decision)*
- **LA-14** Throwing the axe, its hits (somebody or a block) and calling it back are as loud as the same sounds of a trident, close by and from far away. These recordings, and all sounds of the hammer, stay as they are; how far those of SO-5 are heard says SO-11. *(Decision)*
- **LA-15** Held ready for 40 ticks (2 seconds) the axe is charged: the two circles at its handle burn brightly and frost creeps over its head. Whoever lets go earlier throws it as before (LA-6). *(Decision, Setting)*
- **LA-16** The charged axe freezes the creature it hits solid and stays in it. The blow deals the same 18 damage, but always leaves half a heart. In the ice the creature does nothing at all: it neither walks, turns, hits nor shoots, and nothing pushes it. What flies drops like a stone and takes no harm from the fall, in water it floats up to the surface. *(Decision)*
- **LA-17** Called back, the axe breaks the ice open: 28 damage in one blow, 10 more than its usual way back, and the creature is free. Whoever dies of it goes to pieces with the ice. The same happens when the axe comes back by itself (LA-8). *(Decision, Setting)*
- **LA-18** After 200 ticks (10 seconds) the ice falls off by itself, without more damage. The axe drops to the ground there, sticks in it and can be called. It is the same when the creature dies in the ice, or when the owner dies, leaves the game or goes to another world. *(Decision, Setting)*
- **LA-19** A frozen creature can be hurt as usual. That does not break the ice. *(Decision)*
- **LA-20** Whoever is too large and heavy for the ice (bosses, golems, ravagers), and whoever blocks or dodges the axe, is not frozen: the axe bounces off, as LA-13 says. *(Decision)*
- **LA-21** It bounces off other players too and deals them the same damage, but their legs freeze to the ground for 70 ticks (3.5 seconds): they can neither walk nor jump and nothing pushes them, but they look around, strike, defend themselves and use items. Only runic attacks have to wait, because many of them carry their owner away. Whoever gets away all the same, with a hammer or an ender pearl, has torn themselves loose. For 100 ticks (5 seconds) after that their legs cannot be frozen again. Teammates are left alone. *(Decision, Setting)*
- **LA-22** One hears all of that, in the moment in which one sees it: when the axe is charged, and that it is as long as it is held ready then; how it freezes somebody, the ice closing about half a second after the hit; a soft crackling as long as the ice holds; every blow on it; and whether it breaks open, goes to pieces with whoever dies, or falls off by itself. The legs of players freeze and come loose with sounds of their own. Without recordings sounds of Minecraft stand in, but nothing is heard of what lasts. *(Decision: "the activation when holding the axe with the right click and the enemy hit and the ice forming and breaking", "make sure they're loud enough but not too loud")*

## Blades of Chaos (BC)

- **BC-1** Every click is one cut, five of them are a streak: 7, 7, 7, 7 and 14 damage, the last one with both blades. No cut is lost because the one before was only a moment ago. *(Setting, Decision)*
- **BC-2** Five cuts kill a Draugr, four do not. *(Decision)*
- **BC-3** Whoever stops the streak begins again with the first cut. Nothing new begins before the blades are in their ready position again, except right after a hook (BC-20), and only the held blades can hit. *(Decision; Minecraft)*
- **BC-4** Holding right-click throws a blade up to 14 blocks. It holds on (6 damage) and pulls the target in front of the player. Only when it stands there the second blade cuts (17 damage) and kicks it about two blocks away again. That leaves a Draugr one normal cut. A shield stops it. *(Decision; Minecraft)*
- **BC-5** Whoever lets go before the target arrives gets no second cut. *(Decision)*
- **BC-6** Thor and everybody else who is large and heavy stays, and the chain pulls the player there in one low hop, also over a step in the ground. The landing does not hurt. *(Decision)*
- **BC-7** Sneaking and holding right-click spins a wheel of fire. Let go after half a second at the earliest, it hits the ground two blocks ahead, or somebody who stands closer, and explodes; five smaller explosions run on for five more blocks. Walls stop them. They break and burn no blocks and do not hurt the owner. *(Decision; Minecraft)*
- **BC-8** The big explosion does the damage of a whole pull (23), a small one leaves a Draugr two cuts (17). One wheel hurts everybody only once. *(Decision)*
- **BC-9** Hel Walkers, strays, snow golems and polar bears suffer one and a half times as much from everything. *(Decision)*
- **BC-10** The explosions melt ice and snow next to them. Ice becomes water; packed and blue ice leave none. *(Decision)*
- **BC-11** The blades gather fire hit by hit. Two whole streaks, or one streak and one pull, charge them, but two pulls do not. A hit against the player takes all of it; a fall does not count. *(Decision)*
- **BC-12** Charged blades do one and a half times the damage with cuts and hook. *(Decision)*
- **BC-13** A fire wheel from charged blades does one and a half times a Draugr's health in 3 blocks around (37.5) and one and a quarter times with nine larger ones that follow (31.25). It uses the charge up. *(Decision)*
- **BC-14** The hook rests for 2 seconds and the fire wheel for 3, from the moment the blades are ready again, and each only for itself. Whoever attacks right after a hook does not get the next one any sooner by that. *(Setting, Decision)*
- **BC-15** Teammates are safe. *(Guide: Yggdrasil Branch)*
- **BC-16** Only the flight to a heavy target has a hop (BC-6). In all other attacks the player's feet stay on the ground. The body turns and leans only a little, like the game's own players. The view only shakes when something explodes. The legs stay below the body and the feet on the ground, as in RU-6, and whoever rides keeps sitting. *(Decision)*
- **BC-17** Next to the blades, in whichever hand they are, only the Guardian Shield can be raised, no ordinary shield. It lies on the forearm above the second blade; while it is up, that blade is on the player's back. *(Decision)*
- **BC-18** A cut reaches 2.5 blocks, measured like Minecraft's own hits, which reach 3. With the small step ahead that belongs to it, it is still less than those. *(Setting, Decision)*
- **BC-20** An attack holds the player only until its blow has landed: hook and flight until the second blade cuts or the button is let go, the fire wheel until the blade hits the ground. Then the player can walk, run, jump and turn, while the blades go back. After hook and flight they can also attack again at once, with cuts, the fire wheel or a runic attack; only another hook has to wait. Neither the second cut nor its kick gets lost by that. *(Decision)*
- **BC-21** A hooked player is pulled right in front of whoever has hooked them, whichever way they run and also over a slow line: they never fly on past that place, cannot walk while the chain has them, and stand still there until the second blade cuts, at most a second. Whoever is let go of on the way slides on a little, but not past the other player. *(Decision: "sometimes hook pulls the player when they run and then they end up not in front of me but they go further with high speed")*
- **BC-22** Whoever the second blade has kicked away stays where they have landed on every screen. They do not slide back to the player who has kicked them, however slow their line is. *(Decision: "they are knocked back but then go back to me")*
- **BC-19** If the blades hurt nobody for 5 seconds, their fire begins to go out, and after 5 more it is gone. Every new hit, also by an explosion, begins the 5 seconds anew. A wheel that is already turning keeps what is left. *(Setting, Decision)*

## Draupnir Spear (DS)

- **DS-1** It replicates: throwing it does not use it up; the owner can throw one spear after another. *(Guide)*
- **DS-2** No more than 5 spears at a time. *(Guide, Setting)*
- **DS-3** Shift + right-click detonates the thrown spears; each blast hurts enemies around it (4 blocks, 9 damage). *(Guide, Setting)*
- **DS-4** Afterwards new spears can be thrown again. *(Guide)*
- **DS-5** Every melee strike moves the wielder closer to the target. *(Guide)*
- **DS-6** Rapid strikes: it attacks faster than Mjölnir and the Leviathan Axe. *(Guide, Setting)*
- **DS-7** Loyal: no other player can pick it up. Thrown copies cannot be collected by anyone. *(Guide)*
- **DS-8** A thrown spear deals 8 damage and must be charged for 8 ticks. *(Setting)*
- **DS-9** Spears stick in creatures and in blocks, and also explode there. Everybody nearby sees the stuck spears, also players who arrive later. *(Changes)*
- **DS-10** The explosions do not hurt the wielder or break blocks. *(Guide: "blast of wind that devastates enemies")*
- **DS-11** Detonating starts a cooldown of 2 seconds per spear, plus 2: 12 seconds after five spears. *(Decision)*
- **DS-12** A hit with the spear is a thrust with one hand instead of the game's swing: it comes level, is drawn back a little and shoots straight at the crosshair, in the own view and for everybody else. It takes exactly as long as the swing would, also with haste or mining fatigue, and begins and ends in the game's own pose. Throwing pose and runic attacks look as always and go before it. While Mjölnir pulls whoever hits (MJ-28), their body stays stretched out behind it, and others see the game's own swing. *(Decision)*
- **DS-13** Whoever detonates bangs the lower end of the spear on the ground like a staff, and everybody nearby sees it, except while Mjölnir pulls them (DS-12). It stays at the side where it is held, in the own view and from outside, and never moves sideways towards the middle. The golden ring, the wind around it and the sound come when it lands, 3 ticks after the click, and where its lower end hits the ground; on a mount or in a jump they are as high as the player's feet. The spears explode exactly when they did before: the first one 10 ticks after the click. With the spear in the off hand there is no blow, and ring and sound come at the click, right in front of the player. *(Decision)*
- **DS-14** Left-handed players have the spear in the left hand, also when they throw it, and everybody sees it there. *(Minecraft)*
- **DS-15** A spear that a Guardian Shield has stopped falls to the ground there and stays, and everybody sees it, also whoever has thrown it. *(Decision: "player doesnt see spears when throwing them at a blocking player")*

## Runic attacks (RU)

- **RU-1** The Leviathan Axe, the Draupnir Spear, the Blades of Chaos and Mjölnir each carry one light and one heavy runic attack. Hold the rune key (R) and click: left for the light one, right for the heavy one. *(Decision)*
- **RU-2** There are two of each kind for every weapon, for Mjölnir three. With the rune key held, the mouse wheel changes the light one, while sneaking the heavy one, among those the weapon knows (WR-14). The weapon remembers it. *(Decision)*
- **RU-3** Heavy attacks are always stronger than light ones, against somebody without armor and against Thor. Against one enemy without armor a light one does 26 to 40 damage, a heavy one 50 to 85. One setting makes all of them stronger or weaker at once. *(Decision, Setting)*
- **RU-4** An attack rests from the moment it lets go of the player, light and heavy ones each for themselves and for every weapon: 10 to 15 seconds and 30 to 60 seconds. Changing the rune does not shorten that. The server does not believe a client that ignores that. *(Setting, Decision)*
- **RU-5** The player can walk, run, jump, turn and hit again as soon as the attack has done its work, while the weapon is still on its way back. If they have thrown it away and nothing is left in the hand, that is when they catch it. Before that they stand still or walk slowly, depending on the attack. Only the Hunt of Mjölnir never holds them (RU-27). *(Decision)*
- **RU-6** No jumps, and the body only turns and leans a little: the weapons and the effects carry the power. Arms and weapons never flip around on their way, also not back to where the game holds them, and the player stays in one piece when they sneak right afterwards. However deep they crouch, their legs stay below the body and their feet on the ground, at every moment until the attack is over: also while they sneak, when the attack has let go of them, and when another one follows. Whoever walks off comes up out of the crouch and does not go down again when they stop. The light and the trail stay at the weapon meanwhile, also while the player swims or glides. *(Decision)*
- **RU-7** Runic attacks hurt neither their owner nor teammates, and do not go through walls. Other players take half the damage. *(Decision, Setting)*
- **RU-8** Whoever is frozen solid can neither walk nor hit. Whoever is held by the lightning of Mjölnir can neither walk nor jump. Thor and everybody else who is large and heavy is only slowed down. The crust of ice on whoever is frozen lasts exactly as long as that, and then bursts. *(Decision)*
- **RU-9** Taking another item into the hand ends the attack at once. *(Decision)*
- **RU-10** *Wrath of the Frost Ancient*: a beam of ice for up to three seconds, as long as the button is held. It stops at the first enemy it meets and only gets to the ones behind when that one is dead or out of the way. Teammates, and whoever only stands close behind the player, do not stop it. At its end the ice explodes. *(Decision)*
- **RU-11** *Strike of the Utgard*: two crescents of frost in front of the player, the second one stronger. Nobody behind the player is hit. *(Decision)*
- **RU-12** *Ivaldi's Anvil*: the ice and both shockwaves begin where the axe hits the ground, right in front of the player. The first wave freezes everybody around in the air, the second one, when the axe is pulled out, throws them away. *(Decision)*
- **RU-13** Its spikes of ice stay for about 8 seconds. Whoever steps on one makes it explode: a heart of damage and 3 more seconds frozen solid, but never more than 5. *(Decision, Setting)*
- **RU-14** *Breath of Thamur*: a blizzard around the player for four seconds, and a last gust that throws everybody back. *(Decision)*
- **RU-15** *Huldra Charge*: the player shoots ahead and stops right in front of the first enemy in the way. The spear stays in them and is short from the first moment, like one that was stabbed in. *(Decision)*
- **RU-16** *Thrust of a Thousand Soldiers*: eight quick stabs, every second one leaves a spear, and one great thrust. These spears are short from the first moment, because they were stabbed in and not thrown. *(Decision)*
- **RU-17** Spears that runic attacks leave behind explode with the blow on the ground like thrown ones, but do not count for how many can be thrown. At most eight of them stay. If the creature they are in dies, they stay in its body and can still explode there; when the body vanishes, they stand in the ground in its place. *(Decision, Setting)*
- **RU-18** *Artillery of the Ancients*: the area locks on the enemy in front of the player, up to 12 blocks away, and follows them until the first spear falls. From then on it stays where it is. Eight spears stay standing. *(Decision)*
- **RU-19** *The Finger of Ruin*: a whirlwind walks ahead by itself, lifts whoever is not too heavy and throws them out in the end. Those who are whirled around can be hit with every weapon; an ordinary hit does not free them, but the chain of the Blades of Chaos or another strong push does. *(Decision)*
- **RU-20** *Cyclone of Chaos*: both blades circle around the player, who can walk slowly all the time. The same enemy is hit three times at most, and once more by the last turn. *(Decision, Setting)*
- **RU-21** *Helios Flare*: a ball of fire flies up to 24 blocks, bites into the first one it meets and explodes a moment later. *(Decision)*
- **RU-22** *Nemean Crush*: everything between the two blades is crushed, and burning pieces come down all around. *(Decision)*
- **RU-23** *Meteoric Slam*: the blades stick in the ground behind the player, stones rise in front, and with the slam they fall on whoever stands in a wide arc ahead, three at most on the same one. Nobody behind the player is hit by them. But the blades hit whoever stands behind twice: when they come down, and once more when they are torn out again, which also throws them back. Every stone that rises also falls, for those who only watch as well. *(Decision, Setting)*
- **RU-24** The ice of the runic attacks breaks the grass, ferns and flowers it grows over, but no crops and no saplings. If the block under a piece of ice or a spike is broken, it falls onto the next block below and goes on there. *(Decision)*
- **RU-25** *Thunder's Drum*: three blows on the ground, left, right and the hardest one in the middle. Each calls lightning down on up to four enemies in front of the player, the nearest ones first. *(Decision)*
- **RU-26** *Rift of Thrúdheim*: Thor's own shockwave. It strikes everybody up to 22 blocks ahead once and then runs out like a wave on the shore. It leaves nothing behind: no crack, no broken block. *(Decision)*
- **RU-27** *Hunt of Mjölnir*: the hammer jumps from enemy to enemy, five blows in all, and comes back into the hand. It never strikes the same one twice in a row, and three times at most. From the first moment on the player walks, runs, jumps and turns as always; only to hit again they have to wait for the hammer. *(Decision, Setting)*
- **RU-28** *Fallen Star*: the hammer is thrown into the clouds and falls onto the enemy in front of the player, up to 12 blocks away. The area on the ground follows them until right before that, and then stays where it is. *(Decision)*
- **RU-29** *Thunderclap*: everybody in front of the player is held for two and a half seconds. After a moment the lightning jumps out of them again and hurts them once more. *(Decision)*
- **RU-30** *Eye of the Storm*: for two seconds lightning strikes everybody around the player, four times in all, then the hammer comes down and throws them back. *(Decision)*
- **RU-31** During a runic attack Mjölnir stays in its slot, even if it is seen flying. As long as it carries the player through the air, there is no runic attack. *(Decision)*
- **RU-32** Whoever is in the middle of a runic attack stands firm: the throws of bosses and their shockwaves, ordinary blows, explosions and the runic attacks of other players push them only a little, by 15 percent of the way, and the whirlwind of the Finger of Ruin does not lift them. They are hurt as always. That lasts until the attack lets go of them (RU-5), and it does not hold for the Hunt of Mjölnir, in which one runs about freely (RU-27). The Blades of Chaos of another player can still hook them and pull them close. *(Setting, Decision: "make that during runic attacks where it makes sense, it's hard to move you")*

## Guardian Shield (GS)

- **GS-1** Raised, it blocks attacks from the front like any shield, including thrown Mjölnirs and Draupnir spears, which ordinary shields cannot stop. *(Guide, Changes)*
- **GS-2** "Any threat, be it magical or physical": it also stops magic from the front, that is potions (damage and bad effects), evoker fangs and the sonic boom. *(Guide, Decision)*
- **GS-3** Raised at the last moment, at most 6 ticks before the hit, it parries: the player takes no damage and the attacker is hurt and stunned. Bosses are only stunned by the parry of the last blow of what they are doing (MB-20). The time counts from the click, and there is no "too late" before the hit. *(Guide: "just before impact", Decision, Setting)*
- **GS-4** Parrying only works against attacks from the front. *(Decision)*
- **GS-5** Raised too long ago, it only blocks. The same goes for a shield that is raised again before it could fold (6 ticks): clicking quickly is no parry that never ends. *(Setting, Decision)*
- **GS-6** Falling from any height while looking down with the shield raised does no damage. *(Guide)*
- **GS-7** After a successful parry the shield is lowered, and it can be raised again right away, also for the next parry. So can a shield that a blow has forced down. *(Changes, Decision)*
- **GS-8** It protects from the moment of the click. A normal shield needs a quarter of a second for that. *(Guide: "in a heartbeat", Decision)*
- **GS-9** With Mjölnir, the Leviathan Axe or the Draupnir Spear in the main hand, any shield in the off hand can be raised with its own key. *(Changes, Text)*
- **GS-10** Arrows, potions and spells can be parried too, but the attacker only feels it if close by (up to 6 blocks). *(Decision; the 6 blocks were chosen while writing the code)*
- **GS-11** Raised, the shield opens on the arm within a quarter of a second (it protects from the beginning, GS-8): a bar shoots out, and both halves of the disc sweep round like the hands of a clock. Lowered, it folds just as fast where it can be seen, and only then the arm goes down with it. The folded shield consists of the same pieces as the open one, so none of them appears, vanishes or is exchanged on the way. However quickly it is raised and lowered, neither the arm nor the shield jumps. Players see their own hand and forearm in it. *(Decision)*
- **GS-12** A parry strikes the weapon aside: the arm swings the shield out to the side on which it is held, its face first, and a few golden sparks fly. It is the whole strike even if the hit comes right after the click. Everybody who sees the player sees it, and nobody sees it when a hit is only blocked. *(Decision)*
- **GS-13** Whoever falls onto the shield as in GS-6, and deeper than three blocks, falls head first behind it with the arm stretched out, as in a dive with Mjölnir (MJ-26) but without lightning. Looking up, lowering the shield or landing puts them back on their feet. How fast and where they fall does not change. *(Decision)*
- **GS-14** A hard hit that forces the shield down breaks the guard, and everybody who sees the player sees it: Thor's hammer, kick, clap and ground slam, the blows of mini bosses, Sigrun and King Hrolf that push a shield down, red attacks from the front, Thor's lightning, and axes. Whoever is struck from behind lowers the shield as usual. The shield gives way where the weapon pushes it: aside, across the chest, down, or back against the chest, and the player staggers after it for about 0.8 seconds. The shield stays whole. It folds from the moment of the hit on, as fast as always and where it can be seen, and the blow knocks a few small chips of gold and blue off it. No golden sparks: they are the sign of a parry. How far the player is thrown and when the shield can be raised again does not change (GS-7, TH-9). *(Decision)*

## Heimdall's Gauntlet (HG)

- **HG-1** Using it gives 15 seconds of Bifrost Protection and Speed. *(Guide, Setting)*
- **HG-2** Then it has a one minute cooldown. *(Guide, Setting)*
- **HG-3** While protected, attacks of mobs and players are dodged (except HG-8), also the lightning of another player's Mjölnir: no damage, and the wearer is moved out of the way to a safe spot. *(Guide: "virtually invulnerable")*
- **HG-4** Dodged projectiles fly on past the wearer. *(Changes)*
- **HG-5** Dodging never puts the wearer into a wall, into the ground, or over a deadly drop. *(Minecraft: a protection must not kill you)*
- **HG-6** After the 15 seconds attacks hurt again. *(Guide)*
- **HG-7** Hidden: used from the off hand, the cooldown is 10 seconds longer, against overusing it. Not to be mentioned in the guidebook. *(Decision)*
- **HG-8** The Draupnir Spear and Thor get through the protection. *(Decision)*
- **HG-9** A dodge never turns the wearer's view: they go on looking where they want. *(Decision)*
- **HG-10** Whoever walks dodges to where they are walking, whoever stands dodges straight aside. If there is no safe spot, it is the closest direction that has one. A dodge never leads through a wall or through the attacker; whoever walks right at the attacker slips past them. Whoever hangs in the jaws of the Dreki stays there, but no blow hurts them. *(Decision)*
- **HG-11** The effects of the gauntlet make no potion bubbles. *(Decision)*
- **HG-12** Everybody nearby sees who is protected, and every dodge. *(Decision)*
- **HG-13** The gauntlet is worn on the arm. Its light shows how much of the protection is left, and later how soon it can be used again, also in another world; while something else is held, a small bridge beside the hotbar shows the protection. *(Decision)*

## Motosignir (MO)

- **MO-1** Its wave hurts and stuns (slowness, weakness, nausea) all living creatures within a 10 block radius. *(Guide, Setting)*
- **MO-2** The closer the enemy, the greater the damage. *(Guide)*
- **MO-3** The enemies are knocked back, away from the user. *(Setting)*
- **MO-4** The user is not affected. *(Minecraft)*
- **MO-5** Cooldown 200 ticks. *(Setting)*
- **MO-6** Hidden: used from the off hand, the cooldown is twice as long, against overusing it. Not to be mentioned in the guidebook. *(Decision)*
- **MO-7** It does nothing while its user is sneaking. *(Decision)*
- **MO-8** The fork is struck a quarter of a second after the click. Its wave starts there and then, and races out to the edge of the radius in less than half a second. Everybody is hurt and stunned at the moment it reaches them, the closest first. Damage and push are measured from there too, whatever the user does meanwhile. If the user dies before the strike, there is none. *(Decision)*
- **MO-9** Everybody nearby sees the strike, the wave, which ends exactly at the radius from the settings, and two trembling rings around the head of whoever is stunned, for as long as the stun lasts. From outside the wave is a clear shell with a bright rim. Whoever is inside of it, above all the user, sees it through their own eyes as a dome: a wall of light that races away, with bands that run up on it over their head. Whoever is stunned also trembles for a moment, the Huldra Brothers as well. *(Decision)*
- **MO-10** After the strike the fork goes straight back to where it is held, without a pose in between. Its runes burn while it is ready, go out while it rings, and fill up again until it can be used once more. *(Decision)*
- **MO-11** Through one's own eyes the strike is a hard blow: both arms swing towards each other and only get faster until the fork lands on the other forearm. There the fork stops dead for a moment, the other arm is knocked away, and the view jolts a little (as much as the game's setting for distortion effects allows). Then the fork bounces off, and about 0.6 seconds after the click it is back where it is held. *(Decision)*
- **MO-12** From close by (up to 2.5 blocks) it takes 2 to 4 of the 10 hearts from a player in full netherite armour with Protection IV. *(Decision, Setting)*

## Yggdrasil Branch (YB)

- **YB-1** Right-clicking a creature or player makes it an ally; doing it again removes it. The player is told so in chat. *(Guide, Text)*
- **YB-2** Allies take no damage from the owner's thrown relics, shockwaves and lightning. *(Guide)*
- **YB-3** Ordinary melee strikes still hurt allies. *(Guide)*
- **YB-4** The bond survives death, returning from the End and reconnecting. *(Changes: "Fixed after-death player capability issue"; Minecraft: what you own stays)*
- **YB-5** Only the owner's relics spare the ally, not those of other players. *(Guide: "your divine relics")*
- **YB-6** The owner's weapons and their lightning do not set allies on fire. A fire that is left burning on the ground burns everybody, allies as well. *(Decision)*
- **YB-7** The branch is held upright like a torch, in both hands and both views, and bends away from its owner. A light wind moves its leaves, which stay on their twigs, and the small mushrooms on it shine by themselves, also in the dark. Neither repeats visibly. *(Decision)*

## Thor (TH)

- **TH-1** Right-clicking the ground with Divine Mead summons Thor and uses up the mead. *(Guide)*
- **TH-2** On Peaceful he does not come, the player is told why, and keeps the mead. *(Text)*
- **TH-3** While he arrives (about 27 seconds) he cannot be hurt and does not attack; a thunderstorm starts, lightning strikes all around in the distance (50 to 99 blocks away) and his boss bar fills from 0 to 100 %. *(Changes, Decision)*
- **TH-4** Then he lands with a shockwave and fights. How that looks: TH-30. *(Changes)*
- **TH-5** He has nine attacks: three with the hammer (from the left, from the right, both in a row), kick, thunder clap, thunder quake, hammer throw, shockwave, lightning. *(Guide, Decision)*
- **TH-6** The kick sends enemies sprawling: it knocks back further than the hammer strike (about 5.5 against 3 blocks). *(Guide, Setting)*
- **TH-7** Clap and quake hurt everything within reach (6 and 8 blocks); the quake reaches further and hits harder. At the edge the damage is 70 %. They call no lightning from the sky. *(Guide, Setting, Decision)*
- **TH-8** Blocking his blows with a shield prevents the damage, but still throws the player back. *(Changes)*
- **TH-9** After a blocked hammer strike, kick or clap the shield is forced down, without a cooldown. After a blocked ground slam it is disabled for five seconds. *(Changes)*
- **TH-10** A Guardian Shield parry halves the throw, and the shield is neither disabled nor put on cooldown. *(Changes, Setting)*
- **TH-11** His thrown hammer comes back to him, and he can throw it again. Nobody can take it. *(Guide, Changes)*
- **TH-12** His hammer respects the mobGriefing game rule. *(Changes)*
- **TH-13** He is relentless: he does not lose interest in a living player he fights. *(Guide)*
- **TH-14** He leaves dead players, spectators, creative players and players who left through a portal alone. *(Minecraft, Decision)*
- **TH-15** Beaten by a player he leaves everybody who has fought him 5 Perfect Asgardian Steel Ingots and a spark of the Bifröst, in their own bags as in WR-1 and WR-5, and 2000 experience: when he shoots up into the sky (TH-32), the experience at the place from which he does. If he was saved on his way out by an older version, which did not know who had fought him, steel and spark lie on the ground. While the game rule `doMobLoot` is switched off, he leaves nothing. *(Guide, Setting, Decision, Minecraft)*
- **TH-16** When he is beaten, the boss bar and the music end at once. The storm goes with him, twelve seconds later. *(Changes, Decision)*
- **TH-17** Fire does not hurt him, and lightning neither. *(Guide: God of Thunder)*
- **TH-18** He survives being saved and loaded: health, hammer and an arrival that was under way continue. *(Changes)*
- **TH-19** He has 600 health and never despawns, not even on Peaceful. *(Setting; he can only be summoned)*
- **TH-20** Players near him hear his fight music and see his boss bar; players who come later as well. Whoever hears it from his arrival on hears it to its end: neither his landing nor a fight with another Thor that they left before starts it again. When it is over it goes on, as often as it has to, but only for those who see him: it does not follow anybody who has gone away, and is there again when they come back. Of two Thors at once one hears only one music. *(Changes, Decision: "which is only needed when the last music has ended")*
- **TH-21** Beating him grants the "God-Killer" advancement. *(Text)*
- **TH-22** His shockwave does big damage and throws its victims far away. It is a red attack: no shield can block or parry it, not even the Guardian Shield. Whoever steps aside is not hit. *(Decision)*
- **TH-23** The shockwave runs over uneven ground, one block up at a time. At a wall it bursts and breaks a hole into it like an explosion, if mobGriefing is on. *(Decision)*
- **TH-24** His lightning attack is for enemies as far away as for the hammer throw and the shockwave, never for somebody close to him. In it four red circles appear one after the other, each in the way of his enemy, and with each of his four blows lightning strikes one. If the enemy does not move, it lies right at their feet. The circles always lie on top of what covers the ground, also of snow. The strikes come exactly when they are heard in the sound of the attack. Whoever stands in it is hurt and cannot move for 1.5 seconds; a shield does not help. A strike on somebody who still cannot move does a third of the damage. *(Decision, Setting)*
- **TH-25** Mjölnir hangs on his belt and is in his hand only when he fights with it. While it is flying he uses no attack that needs it. *(Decision)*
- **TH-26** When he has caught his hammer after a throw and the enemy is still that far away, he mostly sends a shockwave next. *(Decision)*
- **TH-27** Hammer throw, shockwave and lightning each begin with one sound that has the launch or the strikes in it, at the moment at which they happen; it always plays at the same speed. All of his attacks keep at least 60 percent of their loudness as far as they reach, and always within 16 blocks. Only beyond that they get quieter. *(Decision)*
- **TH-28** He is left-handed: Mjölnir comes back in a curve on his left side, right into his left hand. *(Decision)*
- **TH-29** When he is beaten in the middle of an attack, nothing of it happens any more: no blow, no effect, no sound, and his red circles vanish. *(Decision)*
- **TH-30** His fight begins like this: one and a half seconds before his bar is full he shoots down out of the sky, Mjölnir raised, coming towards the nearest player. He strikes the ground exactly when the bar is full, stays down on one knee for a moment and gets up. Only then does he walk and attack; he can be hurt from the landing on. *(Decision)*
- **TH-31** What he says in the fight keeps at least 60 percent of its loudness within 50 blocks, the farthest he attacks from. His last words (TH-32) are heard up to 64 blocks away. *(Decision)*
- **TH-32** He does not die, he takes his defeat and leaves. The last blow brings him down on one knee, he gets up, wipes the blood off his mouth, says "Consider your blood debt paid", walks away, says "Be seeing ya" over his shoulder and shoots up into the sky; after 13 seconds he is gone. He moves with his words. Struck in the air, he comes down first. If Mjölnir was flying, it falls down, and he calls it back into his hand for the last time. *(Decision)*
- **TH-33** When he talks he looks at whoever has beaten him, also while they walk around him. He turns towards them with steps; his feet do not slide. If they are not there any more, he looks at the nearest player. *(Decision)*
- **TH-34** His last words come out of his mouth: from where one sees him, not from where he was struck. *(Decision)*
- **TH-35** From the last blow on nobody can strike, push or stop him any more, and neither he nor his hammer hurts anybody or breaks a block. *(Decision)*
- **TH-36** If he is removed before he has left, or nobody is near enough any more for his part of the world to go on, what he owes is not lost: it lies there at once, or when somebody comes back. The storm ends all the same. *(Decision)*

## Mini bosses (MB)

What the Hateful, the Traveller, the Frost Ancient and the Dreki have in common. What only one of them does stands in its own section below.

- **MB-1** Each of them comes out of a spawn egg, and only out of that: they live nowhere in the world yet. *(Decision)*
- **MB-2** It introduces itself first. Until that is over it cannot be hurt, pushed or stunned and does not attack, and its boss bar fills. Then the bar shows its health, and the name of a name tag. *(Decision)*
- **MB-3** Then it attacks players on sight, one move after the other. Every move plays out to its end, and its blows land when they do in its animation. *(Decision)*
- **MB-4** A move lasts exactly as long as its animation, which has the times of the original games, so that their sounds fit. *(Decision)*
- **MB-5** A sideways blow throws its victim along the way of the weapon, a straight one straight ahead, and only a burst away from its middle. A blow all the way round throws everybody outwards and along the weapon, as it meets them where they stand. *(Decision)*
- **MB-6** Red attacks go through every shield, blocked or parried. A red ring announces them, like Thor's. All others are stopped by a shield. *(Decision)*
- **MB-7** No blow reaches through a wall or farther than one sees it. *(Decision)*
- **MB-8** Killed by a player it drops 2 to 4 Svartalfheim Steel Ingots, 4 to 8 Hacksilver Ingots, sometimes Asgardian Steel, and experience. It dies with a movement of its own. The Hateful crumbles in hers and the Traveller dissolves in his; the Frost Ancient and the Dreki fall first and then dissolve in about two seconds. Then it is gone. *(Decision)*
- **MB-9** It never goes away by itself. When its part of the world is loaded again it has kept its wounds and does not introduce itself again. *(Decision)*
- **MB-10** Health, armor, knockback resistance, sight, experience and the damage of every attack are settings. *(Decision)*
- **MB-11** It walks as fast as its feet do in the animation, so they do not slide over the ground. Two of them do not stand in one another. *(Decision)*
- **MB-12** It is too heavy to be pulled, dragged along, shoved aside, carried off by a cart or frozen solid. The Frost Ancient is a creature of ice as well. *(Decision)*
- **MB-13** A leap or a charge looks the same on every screen: the body is where its animation and its blow are, and it ends where the server has it. One sees the whole movement from its beginning, also right after the game has stuttered or when the server is slower than usual: a boss is never just somewhere else. *(Decision: "sometime hateful just teleports to another spot instead of doing it with its animation")*
- **MB-14** Mini bosses can hurt one another and then fight it out, like other monsters. Whoever was killed by another one leaves neither things nor experience behind, even if a player had struck them before. *(Decision)*
- **MB-15** Each has its own colour, for its boss bar and its name: the Hateful red, the Traveller green, the Frost Ancient blue, the Dreki yellow. *(Decision)*
- **MB-16** Streaks: some attacks fit together, because one prepares the next, and then they follow one another without a breath. How often it does that when it could is a setting, half of the time. After a streak it rests a little longer: that is the moment to strike back. *(Decision)*
- **MB-17** The next attack of a streak only comes if it gets to its enemy within less than a second. Whoever gets away in time breaks the streak, and so does whoever makes the boss stagger. If a blow has not thrown its enemy away, the attack that would go after them does not come either. *(Decision)*
- **MB-18** Each kind has its own fight music. It begins with the introduction, is announced like a music disc, and goes on, over and over again, for whoever sees the boss bar. When the boss dies it breaks off and its ending is played. For whoever gets away from the boss it fades out. *(Decision)*
- **MB-19** Only the music of one mini boss is on at a time. Whoever was there first keeps it; after its death and its ending the next one follows. Minecraft's own background music keeps quiet meanwhile. *(Decision)*
- **MB-20** Whoever parries a blow of a boss with the Guardian Shield, from no farther than GS-10 says, takes no damage, and the boss is hurt. It only falls if nothing follows any more on that blow: it was the last one of its attack, and the attack was not followed by another one in a streak. Then it lies there for almost a second and gets up again sooner than when it staggers because it is badly hurt. After the parry of an earlier blow it goes on, neither pushed nor stunned, and the next blow has to be parried too. If the next attack of the streak does not come after all, for example because its enemy still stands too close for it, it falls at that moment. An attack that is only blocked does not bring it down, and red ones cannot be parried. The Dreki's tail and the Frost Ancient's arm smash count as one blow each. It only falls once in a while (MB-23). *(Setting, Decision: "only the last attack in either streak or just one attack can result in stagger when parried, not just any attack")*
- **MB-21** The first blow of a runic attack brings a mini boss down as well, once in a while (MB-23), whatever it is doing, and every further blow of the same attack keeps it down, up to five seconds after the first one. If it was just getting up, it falls back. So nobody is thrown out of a runic attack that has brought it down. *(Setting, Decision)*
- **MB-22** When a boss is so badly hurt that it changes, nothing stops that: neither a parry nor a runic attack brings it down in the middle of it, only afterwards again. A blow that lands before it begins still brings it down first. That goes for the Hateful's roar and for the Dreki's first storm, and for every boss that becomes another one in a second phase. *(Decision: "make sure the phase change can't be interrupted by parrying or runic attacks")*
- **MB-23** Bringing a boss down is a chance to strike, and no way to keep it from fighting. After it is up again, another parry does it only after 30 seconds, another runic attack only after a minute, and so does another blow in the right moment: a weapon thrown at Sigrun in the air, breaking off an attack of King Hrolf, or freeing somebody from the jaws of the Dreki. For 10 seconds none of them does it, whatever has brought it down before. The parry stops its blow all the same and hurts the boss, and runic attacks and thrown weapons do their damage; it only goes on fighting meanwhile. While it lies there because of one of them, one runic attack may keep it down (MB-21), but not a second one, whoever it comes from. That a boss staggers because it is badly hurt does not depend on any of this. The pauses are kept when it is loaded again. *(Setting, Decision: "make it so that it is an opportunity for a player to give more damage (during staggering) but not the strategy")*
- **MB-24** When a boss is brought down in the middle of a movement, or begins the next one before the last is over, its feet stay above the ground, and it goes from one pose to the other the short way round, never upside down. In the air its legs may hang. *(Decision: "sometimes king hrolf kraki's model goes partly in the ground, during stagger or some other animations")*
- **MB-25** A boss that belongs to a structure lies there asleep, in the first picture of its introduction, as soon as anybody comes within 48 blocks. It wakes when somebody comes close who can fight it, or strikes it, or opens or breaks a treasure near it that nobody has opened yet: then it turns to them and introduces itself. That first blow does nothing to it. On Peaceful it sleeps on, whatever one does. Nothing drags it out of its place, and its music only begins when it wakes (MB-18). A place never has two of its boss. One neither sees nor feels the place itself, and nobody can break it. *(Decision: the four mini bosses have structures of their own)*
- **MB-26** When nobody whom it could fight has been near its place for half a minute, because they are dead or have gone away, the boss goes back there. The next one who comes meets it with full health. That is so as well if its part of the world was not loaded meanwhile. A boss from a spawn egg has no place and stays where it is. *(Setting, Decision: "if no players for a certain period of time they dispawn and go back to their spots (in their structure) with full health, like the berserker does")*
- **MB-27** Once players have beaten a boss its place is over. If something else has killed it, it lies there again. A place that has to serve everybody, such as the only arena of its world, rests for a while instead and then has its boss again. *(Decision: less grinding of one boss, more exploring)*

## Several players against one boss (CO)

This goes for the four mini bosses, Sigrun, King Hrolf and Thor. With only one player none of it changes anything. How much distance, wounds, being left alone and standing together count are settings. *(Decision: "I want you to implement a mechanics that allows an engaging gameplay for all the players attacking him", "do not make it binary so that the players can abuse those mechanics")*

- **CO-1** A boss fights everybody who fights it. Before every attack it makes up its mind anew whom it goes for, by chance, and on its way to somebody about once a second. Whoever is nearer is more likely, whoever has hurt it more lately, and whoever it has left alone for a while; whoever it has attacked several times in a row is less likely. Nobody is ever certain to be next, and nobody ever safe, not even behind its back: it turns round to whom it has chosen before it strikes. Only if that takes too long it attacks somebody else who is in its reach. What it has begun it carries through against the same one. If they die or leave it goes on with the others at once. *(Setting, Decision)*
- **CO-2** If one is far closer than the others, that one gets most of its attacks, but not all of them. The closer another one comes, the more they get, without any limit at which that changes all at once. *(Setting, Decision: "if one is far closer than another, the boss attacks the closest one first, but as the second gets closer he can then attack him as well")*
- **CO-3** Wide attacks that would reach several of them at once are far more likely, three times for two of them, but never certain. *(Setting, Decision: "the bosses prefer (not always chooses, but is far more likely) attacks with splash damage to hit both")*
- **CO-4** Attacks that strike at several places or throw several things go for everybody in turn: the circles of Hrolf's storm and his balls of fire, Sigrun's three plunges if they do not stand too far apart, her pillars and her ice, the Frost Ancient's two lumps of ice if both stand in front of him, and the red circles of Thor's lightning for all who are far enough away. If one of them dies or leaves, the others get their part. *(Decision)*
- **CO-5** If whoever a streak was meant for gets away, its next attack goes for somebody else whom it reaches. Sometimes it does so anyway. *(Decision)*
- **CO-6** Nobody can stay close to a boss in peace because it goes for somebody else: the Frost Ancient's core burst and Sigrun's dodge answer whoever is closest. *(Decision)*
- **CO-7** Thor does the same: he likes clap and quake if they reach several, and after each attack he thinks again whom he goes for. *(Decision)*

## The Hateful (HA)

- **HA-1** She is called "The Hateful" and has 200 health and 16 armor. *(Setting, Decision)*
- **HA-2** Axe flurry: three blows, 8 damage each, that set their victim on fire for 2 seconds. The first two throw a little to her left, so little that the next one still strikes, the third straight back. She steps up to two blocks after her enemy, but not through them. A shield stops each blow. *(Decision)*
- **HA-3** A parry of one of the first two blows of the flurry stops only that one. The parry of the third brings her down: she staggers and does nothing until that is over (MB-20). *(Decision)*
- **HA-4** Two great cleaves, 12 damage each. She covers up to two blocks with them, but does not go through her enemy. The first throws a little to her right, so little that the second still strikes, the second ahead and a little to her left. A shield stops them but is pushed down and has to be raised again. *(Decision)*
- **HA-5** Slam, red: 18 damage right in front of her, and a line of fire runs away from there, 9 blocks in less than half a second: 14 damage and 4 seconds on fire. Nobody is struck by both. Afterwards she stays bent over, and that is the best moment to strike her. *(Decision)*
- **HA-6** Behind the line the ground burns on for 2 seconds. Whoever steps in is burnt, as in any fire: a potion of fire resistance helps. *(Decision)*
- **HA-7** Her fire follows the ground up and down, one block at a time. It goes out at walls, cliffs and water, reaches nobody behind a wall, sets no block on fire, and does not touch whoever has stepped aside. *(Decision)*
- **HA-8** Fire spin, red: both axes go all the way round her but count as one blow. 13 damage, throws outwards and along her axes, in front of her to her right. *(Decision)*
- **HA-9** Fan of flames, from a distance: three tongues of fire run 8 blocks away from her, 24 degrees apart, 10 damage and 2 seconds on fire. It strikes everybody only once, a shield stops it, and far enough away one can stand between the tongues. Unlike the slam it leaves nothing behind that hurts. *(Decision)*
- **HA-10** Roar, red: as soon as she has only 60 percent of her health left, and again at 30 percent, it is the next thing she does. If both are due at once, she attacks once in between. It always ends in a burst: 16 damage within 4 blocks, throws away from her. *(Decision)*
- **HA-11** After her first roar she burns everywhere, and after each of the two the pauses between her attacks are shorter. The attacks keep their length. Both are kept when her part of the world is loaded again. *(Decision)*
- **HA-12** Dash: from 4.5 blocks on she rushes at an enemy she is facing, up to 8 blocks, also up a step, without turning on the way, and stops in front of them. Whoever stands in the way is pushed aside, 5 damage. Her next attack follows at once. *(Decision)*
- **HA-13** Until right before each blow she turns after her enemy, also between two blows of one attack: to walk aside is not enough. Whoever runs away from her or sprints aside in the last moment escapes, and after the last blow she does not turn any more. *(Decision)*
- **HA-14** Nobody is safe right in front of her: flurry and cleave strike whoever is less than a block away, also beside her, and the slam whoever is about half a block away. Only behind her back they do not. *(Decision)*
- **HA-15** Her streaks: the fan of flames, the dash behind it, the cleaves; the dash and the cleaves; the cleaves and the fire spin; the flurry, and the fan after whom it has thrown back. Below 60 percent of her health also the cleaves, the fire spin and the slam. When a roar is due, that comes first. *(Decision)*
- **HA-16** Burning ground does not stop her: she walks across it as over any other, unhurt. Through a wall of it she does not go. *(Decision)*

## The Traveller (TR)

- **TR-1** He has 260 health and 28 armor with a toughness of 8, and nothing pushes him back. Against blows from behind his armor counts only 16. *(Setting, Decision: "increase damage and armor for the traveller")*
- **TR-2** Wide sweep, red: a level half circle from his left to his right that throws to his right. 25 damage. Right behind him one is safe. *(Decision)*
- **TR-3** Spin: once all the way round, throws outwards and along his blade, in front of him to his left. 19 damage. By itself he only does it when somebody who fights him stands beside or behind him, so nobody is safe there for long. *(Decision)*
- **TR-4** Leaping slam: leaps up to 3.2 blocks, so that the sword comes down on his enemy, splits the ground there and throws straight back. 28 damage, and 13 by the splinters to those the sword misses within 2 blocks of its point. A shield stops it but cannot be used for a while. Below half his health up to three follow each other, as long as his enemy stays within reach. After the last one there are two seconds in which one can strike back. *(Setting, Decision)*
- **TR-5** Charge, red: against somebody 5 to 12 blocks away, and after a spin against whom that has thrown. He runs 9.5 blocks in a straight line in less than a second, strikes everybody on his way once and carries them along. 31 damage. A step aside is enough from 5 blocks on; after a spin he comes from 3.5 blocks on, and then one has to run aside. A wall stops him, and he breaks nothing. Afterwards he lies in the lunge for more than a second with his back to them. *(Decision)*
- **TR-6** Planted sword, red: he drives it into the ground, and three thin rings creep out up to 4 blocks. The first hurts (8 damage), all of them push a little. One and a half seconds later he throws his weight on the sword, and a burst runs out to 7 blocks: 31 damage, thrown away from the sword. Each strikes when it arrives. Whoever jumps over it is not struck, and neither is anybody who stands high above it. *(Decision)*
- **TR-7** As long as his sword is in the ground, for more than two seconds, nothing moves him, but he takes twice the damage. *(Decision)*
- **TR-8** At two thirds and at one third of his health a part of his armor breaks off: first the plates of his left arm, then the front of the breastplate and the plume. He staggers each time, and his armor sinks to 22 and to 16. Everybody sees what he has lost, also after his part of the world was loaded again. *(Setting, Decision)*
- **TR-9** His streaks: the spin throws somebody away, and he charges after them; the same after the burst out of the planted sword; the sweep, and the leaping slam after whom it has thrown, below half his health with more slams behind it. *(Decision)*
- **TR-10** He is found in the Last Watch, the ruins of a keep in taigas, forests, plains and meadows. They stand on land that differs by at most eight blocks, at its middle height, never in water, and there is solid ground below them. *(Decision)*
- **TR-11** Its hall is his arena: a level floor of 25 x 25 blocks, the middle free up to the sky, columns and rubble to hide behind only at the sides. He sleeps before the door; behind it lies the treasure. Three more chests hold modest things the guards left behind: in the watch room of the tower, under the fallen stable, and in a cell somebody walled up. There are two ways out: the gate and a gap in the west wall, three blocks wide. *(Decision)*

## The Frost Ancient (FA)

- **FA-1** He has 300 health and 14 armor, and nothing pushes him back. *(Setting)*
- **FA-2** Whatever does not meet his open core meets stone: arrows bounce off, and any other blow, also lightning and explosions, does only a quarter of its damage, before his armor. One hears stone. *(Setting, Decision)*
- **FA-3** The stones in front of his core open when they do in his animation: with every attack for a moment, and as long as he staggers. A blow from in front into the open core does all of its damage, and no armor helps him. From behind it stays stone. *(Setting, Decision)*
- **FA-4** When his core has lost 60 health he staggers: he sinks onto his arms, and his core lies bare for six seconds. Nothing is counted meanwhile. The count survives when the world is loaded again. *(Setting, Decision)*
- **FA-5** Core burst, red: his answer to somebody who stays close to him for two seconds. Cold bursts out of him: 20 damage within 4 blocks of a place 1.5 blocks in front of him, throws 6 blocks away from there and freezes solid for a second and a half. *(Setting, Decision)*
- **FA-6** Beam: goes where his chest points, from his right to his left, up to 16 blocks far or to the first block in its way. It also goes up or down to an enemy on a slope. It follows its enemy more slowly than one walks. 5 damage every tenth of a second in it, three times at most. The third time one is frozen solid for a second. A shield holds it but is pushed back. *(Setting, Decision)*
- **FA-7** Ice missiles: two lumps of ice, each aimed at where its enemy is when it leaves him, so one can step aside. Everybody close to where one bursts takes 11 damage and is slow for two seconds; both count. A shield stops them. *(Setting, Decision)*
- **FA-8** A lump of ice that is struck by a weapon or an arrow, also by a player's swing at the moment it arrives, flies back at the one who threw it and hurts his core by 20, open or not. *(Setting, Decision)*
- **FA-9** Arm smash: 18 damage to whoever the arm comes down on or beside, on his left side and in front of him. A shield stops it but is forced down. From his fist a shock runs 4.5 blocks through the ground and does 11 to those whom the arm has missed; a shield stops it as well, and one can jump over it. Eight tenths of a second later cold bursts out between his arms: 10 damage within 3.2 blocks, throws 5 blocks away, and no shield stops it; a red ring tells it. *(Setting, Decision)*
- **FA-10** His cold leaves ice on the ground for a few seconds. Whoever stands on it gets slow. It melts by itself and changes no block. *(Decision)*
- **FA-11** Cold does not slow him down himself. *(Decision)*
- **FA-12** Whoever he has frozen solid can neither walk nor strike, but it is no death sentence: he begins no attack against them before the ice has broken, and every attack takes more than half a second until it lands. *(Decision)*
- **FA-13** His streaks: the arm smash, and ice missiles after whom it has thrown; the beam, and ice missiles after whom it has pushed away. Below half his health the smash, the beam and the ice missiles. Whoever stays close gets the core burst before any of them. *(Decision)*

## The Dreki (DK)

- **DK-1** It has 320 health and 24 armor with a toughness of 12, so a sword hardly gets through its hide. Its throat and its belly are soft, with only 18 armor and a quarter more damage: one gets at them from the front and low, or when it rears up. While it lies staggered it is soft everywhere. A blow into soft flesh sounds and looks different from one on its hide. *(Setting, Decision: "give dreki more armor, right now he's easy to kill with just netherite sword", "make dreki more hit resistant")*
- **DK-2** It is more than eight blocks long, and one can hit it where one sees it: at its snout as well as at the end of its tail. *(Decision)*
- **DK-3** Side bite: its head whips across to its right and throws that way. 7 damage. A shield holds it. *(Decision)*
- **DK-4** Big bite: throws straight back. 15 damage. A shield stops it but is forced down; whoever parries it brings the Dreki down (MB-20). Afterwards it lies there with its chin on the ground for almost a second. *(Decision)*
- **DK-5** Tail blow: a whole turn of its body. The tail strikes everybody when it gets to them, on its left, in front and on its right, and throws them along its way. 12 damage. Whoever is in the air above it is not hit, and right behind it one is safe until it has turned round. Whoever stands pressed against its body is swept along. When it is charged it does 3 more and paralyses for a moment. *(Decision: "if a player stands too close to the mob it should be hit from the attack (depending on the attack of course)")*
- **DK-6** Leap and grab, red: it leaps up to 10 blocks, to where its enemy stood when it took off, never through a wall. It seizes them (3 damage), slams them into the ground (14), shakes them twice (3 each) and flings them away, ahead and to its right. Whoever has stepped aside is not caught, and it does not attack again for a moment. Whoever has run under it is not caught either, but it lands on them (14). Creatures that are too large are only bitten. *(Decision)*
- **DK-7** A hit into its throat frees whoever hangs in its jaws, and staggers it, if that has not happened for a while (MB-23). Otherwise it only gets up with empty jaws. For the one who hangs there every blow counts. *(Decision)*
- **DK-8** Nobody stays stuck in its jaws: not when it dies or vanishes, and not when the player leaves the game. Sneaking does not get one out. *(Decision)*
- **DK-9** Ball of lightning, red: it flies to where its enemy stood and bursts, 9 damage within 1.5 blocks. From a charged Dreki it leaves a net of lightning on the ground, 2.5 blocks around for 3 seconds: 2 damage every half second. *(Decision)*
- **DK-10** From half of its health on it is charged with lightning, which one sees, and shows that at once with a discharge. Discharge, red, only when charged: 20 damage within 4.5 blocks all round, throws away from it. Three smaller flashes follow at once and cost whoever only comes near then 4. If it is in the water, everybody in the water within 9 blocks is struck as well. *(Decision)*
- **DK-11** It runs after its enemy, 5.6 blocks a second, and walks only the last blocks. On open ground it goes straight. While it goes it turns no faster than 130 degrees a second, and while it bites 160. It hardly takes a breath between two attacks, and charged even less, also against somebody who stays close and walks round it. Only after seven to ten attacks it leaves its enemy alone for one or two seconds and circles round them. If somebody stays right behind it, it runs off as well. At whoever stands too high for its jaws, where no way leads, it spits, from some distance if there is room. *(Decision)*
- **DK-12** It swims as fast as it runs, and dives after its enemy. *(Decision)*
- **DK-13** Before it breaks out of the ground, only the furrow of its crest gives away where it is: it has no shadow then and cannot be aimed at. *(Decision)*
- **DK-14** Its streaks, which wait when its first storm is due: the side bite and the big bite; the tail, and the leap after whom it has thrown; the ball of lightning, and the leap right behind it. Charged also the side bite, the tail and the ball of lightning after whom that has thrown. *(Decision)*

## Great bosses (GB)

What Sigrun and King Hrolf have in common, on top of what they share with the mini bosses (MB-2 to MB-7, MB-9 to MB-13, MB-16 to MB-22). What only one of them does stands in a section of its own below.

- **GB-1** An attack that carries it to its enemy ends right there, however far away they stand, also higher or lower, and always in the same time. It is where its animation has it, on every screen. *(Decision: "make sure for all attacks when the boss flies to its target first it actually flies to it and not just some determined distance further")*
- **GB-2** Before every single blow of a series it turns again towards where its enemy is by then, softly, and at most 540 degrees a second. Right before the blow it does not change its way any more: a late step aside gets one out of it. *(Decision: "make sure the whirl is aware of the player's current position")*
- **GB-3** A ring that spreads from its chest announces every blow that a held-up shield does not stop, 0.85 seconds before: red, get away; yellow, parry it; blue, break it off yourself. A place on the ground that will be hit is marked with a red ring. It follows the enemy at first and then stays, and whoever sprints gets out of it. *(Decision: "make the red and yellow attack announcements a bit earlier so that the player has a chance to dodge or parry")*
- **GB-4** A blow strikes whoever the weapon goes through, when it goes through them, also when it covers several blocks in a tick, and also whoever stands up to two blocks lower. Everybody is struck once, in the moment in which one sees the weapon reach them. *(Decision: "make sure when you implement it in the game that the hit is actually made to the player")*
- **GB-5** While nothing gets at it, because it is smoke or out of sight, nothing pushes, stuns or brings it down either, not even the parry of something it has thrown before. *(Decision)*
- **GB-6** Every blow with a yellow ring breaks a shield that is only held up, whichever blow of its attack it is: the blow does no damage, but the shield cannot be used for a while. Only a parry helps. *(Decision: "make sure all blocked and not parried yellow ringed attacks break the shield")*
- **GB-7** Both are harder than Thor, because whoever fights them may own all divine relics. With a sword, the Leviathan Axe, Mjölnir and light runic attacks it takes Sigrun about three times as many blows as Thor to fall, and Hrolf about four times as many. With the heaviest runic attacks it is still about twice as many. The hardest blow of each hurts more than his. Not even on the highest difficulty one blow kills somebody unhurt in full netherite with Protection IV. *(Setting, Decision: "they should be even harder than thor", "their health and armor must be appropriate")*

## Sigrun, Queen of the Valkyries (SG)

What she shares with King Hrolf and the mini bosses stands above. All her damage, how long her effects last and when her fury comes are settings.

- **SG-1** She has 900 health and 22 armor with a toughness of 10. *(Setting)*
- **SG-2** She comes out of a rift in the sky behind the place where she is called, shoots down and lands there on one knee. Until she shoots out of the rift one sees nothing of her and nothing gets at her. Where there is less room above, the rift is lower. *(Decision: "landing from the sky")*
- **SG-3** Wing blows: three, 22, 22 and 28 damage. Each throws along the way of the wing, and a held-up shield stops each of them. Whoever parries them brings her down only with the third (MB-20). *(Setting, Decision)*
- **SG-4** Wing spear, 38 damage, and lunge from afar, 34 damage: yellow. Whoever sprints and jumps aside in the last moment gets out of the way of the lunge. A shield that is only held up stops them, but cannot be used for a while afterwards. They throw straight back. *(Setting, Decision: "make them yellow instead")*
- **SG-5** Plunge, red: she shoots up eight blocks and comes down on the marked place. 44 damage where she lands, 26 within 3 blocks, thrown away from the middle. Three of them in a row are for her second phase, each on a new marked place. *(Setting, Decision)*
- **SG-6** Swoop: she shoots through her enemy with one wing dipped, 30 damage, also to whoever stands right beside her. A shield stops it, and whoever crouches is under it. *(Setting, Decision)*
- **SG-7** Blinding feathers: three lashes, 12 damage each, that take one's sight step by step. The first one that hits somebody puts a veil before their eyes, the second a thick one, and with the third they see nothing more and are blind as by Minecraft's blindness. Each step comes smoothly within a third of a second. It lasts for two seconds after the last lash that has hit, and in the second of them one's sight clears. A shield and a wall stop them. *(Setting, Decision: "make sigrun's blinding feathers blind gradually", "fully blind from the second or the third one, make it smooth")*
- **SG-8** Pillars of fire, red: two, one after the other, each on a marked place that stays 0.65 seconds before. 28 damage, and the ground burns for three seconds. *(Setting, Decision)*
- **SG-9** Ice out of the mist: five splinters, 14 damage each, and whoever is hit is slow for two seconds. A shield and a wall stop them, and a splinter does not go through somebody. *(Setting, Decision)*
- **SG-10** Hammer of light, red: 42 damage within two blocks of the place where the light strikes the ground before her. From there a ring of light runs out 14 blocks, 13 blocks a second: 30 damage. Whoever jumps over it is not struck. *(Setting, Decision)*
- **SG-11** Blinding light, red: 4 damage, and blind for four seconds, for everybody within 16 blocks who looks at her when her wings clap together. Whoever turns away sees it in time and nothing happens to them. *(Setting, Decision)*
- **SG-12** Scythe of light, yellow: 26, 26 and 34 damage. Each stroke breaks a shield that is only held up (GB-6). *(Setting, Decision)*
- **SG-13** Shield of wings: whoever strikes her three times in a row makes her close her wings towards them. For two seconds nothing gets through from the front, neither blows nor thrown weapons; from behind one can hurt her. Then the wings burst open: 18 damage, thrown three blocks back, for whoever still stands where a sword reaches her. A light runic attack is no different: from the front it does nothing, and from behind it hurts her, but she keeps her wings closed. Only a heavy one gets through and brings her down (MB-21). *(Setting, Decision: "her closed wings should block light runic attacks and can be interrupted only by heavy ones")*
- **SG-14** Fury: when half of her health is gone, she closes her wings as soon as she stands on the ground, and nothing gets at her until she bursts open: 32 damage within 5 blocks, red, thrown five blocks away. It comes once, and nothing brings her down in the middle of it (MB-22). If somebody brings her down before, it comes when she is up again. *(Setting, Decision)*
- **SG-15** From then on the edges of her wings burn, her pauses are half as long, and the pillars, the ice, the hammer, the blinding light and the three plunges are added. It stays that way when her part of the world is loaded again. *(Setting, Decision)*
- **SG-16** Whoever hits her in the air with a thrown Leviathan Axe, Mjölnir or Draupnir Spear brings her down, but not out of her fury (MB-22), and only once in a while (MB-23). A spear that already sticks in her and goes off does not. *(Decision)*
- **SG-17** She strides only over short ways. When her enemy is eight blocks away she flies after them, just above the ground. *(Decision)*
- **SG-18** Nobody is safe right in front of her. When somebody stays so close that her blows would go over them, she dodges back and attacks from there, or closes her wings. *(Decision)*
- **SG-19** Her streaks: the wing blows and the spear; the shield of wings, a dodge and the lunge; the feathers and the lunge; the plunge and the swoop. In her second phase also the blinding light and the hammer; the blinding light, a dash and the scythe; the ice and the pillars; the wing blows, the spear and three plunges. After the scythe and after the third plunge she rests for a second. *(Decision)*
- **SG-20** She falls, her light leaves her and flies off as a bird, and what lies there turns to ash and blows away. She leaves steel, Hacksilver and 2000 experience to the player who has killed her. *(Setting, Decision)*

## King Hrolf Kraki (KH)

- **KH-1** He has 1000 health and 24 armor with a toughness of 10, and hardly anything pushes him back. He walks only a few steps, 1.25 blocks a second: whoever is far away sees him come as smoke. *(Setting, Decision)*
- **KH-2** In smoke nothing gets at him: no blow, no arrow, no push, no effect, nothing can be aimed at him, and he shoves nobody. He glides low over the ground to where he takes shape again. That is never behind his enemy's back, and there is ground under him, room for him and no wall between them. *(Decision)*
- **KH-3** Falling blow, red: he goes up in smoke, takes shape 6 to 9 blocks from his enemy, springs, and two maces come down in the middle of the red ring. 44 damage within 1.5 blocks, half of it within 3. From up to 30 blocks away the smoke brings him closer first. *(Setting, Decision)*
- **KH-4** Leaping punch, yellow, from 4 to 8 blocks: 38 damage, throws more than 4 blocks straight back and a little to his left. A shield that is only held up breaks. *(Setting, Decision)*
- **KH-5** Skofnung, yellow, from 4.5 to 11 blocks: he leaps and cuts down, 40 damage, and cuts back to his right, 36. A shield that is only held up breaks. Whoever parries the first has to parry the second too, and only that one brings him down (MB-20). *(Setting, Decision)*
- **KH-6** Whirling maul, yellow, from close by up to 5.4 blocks: three blows, one a second. The first two do 30 damage each and throw to his right, the third comes from above and does 44. Each of them breaks a shield that is only held up. Between them he hops after his enemy. *(Setting, Decision: "make sure his three yellow ringed hits with big hammer actually break the shield")*
- **KH-7** Poison slam, red: 9 blocks all round him turn to poison. It is there two and a half seconds before the slam. Whoever stands in it is slower by almost a third and loses 2 health every half second, also in the 4.5 seconds after the slam in which it dries up. If he is brought down before the slam, or loaded again in the middle of it, the pool is gone and the slam does not come. The slam does 42 damage beside him and half of it at the edge, and poisons for 6 seconds. Whoever sprints out of it at once gets away. *(Setting, Decision)*
- **KH-8** Mace clap, blue: 46 damage up to 4 blocks in front of him, no shield helps, and whoever is hit cannot move for 1.5 seconds. One has two seconds to break it off: with a blow from close by that does at least 8 damage before his armor, or with any blow while one has a shield in hand. He only does it when that would bring him down (MB-23), and before his wrath only to somebody who can. *(Setting, Decision)*
- **KH-9** Storm, red: he hangs in the air, and lightning strikes in four red circles one after the other, each in the way of his enemy. 34 damage, and whoever is hit cannot move for 1.5 seconds; a strike on somebody whom the one before has nailed to the spot does a third, because they had no chance to get away. After his wrath there are six circles. A thrown weapon brings him down, once in a while (MB-23), an arrow does not. *(Setting, Decision)*
- **KH-10** Two balls of fire: they always take the same time to where his enemy will be, 4 to 24 blocks away. 26 damage each, and they set their victim on fire for 4 seconds. A shield and a wall stop them. Whatever strikes one in the air, such as an arrow, bursts it, and then it hurts nobody. *(Setting, Decision)*
- **KH-11** Light of the Bifrost, red, only after his wrath: it breaks out 6.5 blocks round the place he hangs over. 42 damage right below him and half of it at the edge. Anything that hurts him before that breaks it off and brings him down, once in a while (MB-23). *(Setting, Decision)*
- **KH-12** Whoever breaks off one of these three, which works once in a while (MB-23), finds him open: he lies there for almost four seconds and takes one and a half times the damage. *(Setting, Decision)*
- **KH-13** Wrath, red, once, at half of his health: he draws the smoke into his shoulder, and nothing hurts him meanwhile. Then he bursts open, 26 damage within 5 blocks, and is another one, which everybody sees, also after his part of the world was loaded again. If he hangs in the air or lies there, it comes as soon as he stands, in water as well. No parry and no runic attack stops it, and no blow kills him before it has come. *(Setting, Decision: "make sure the phase change can't be interrupted by parrying or runic attacks")*
- **KH-14** Between two attacks he waits 0.8 to 1.6 seconds, after his wrath half as long. The same attack never comes three times in a row, unless nothing else has reached his enemy for three seconds. The storm comes at most once in 30 seconds, the poison slam once in 25, and the light of the Bifrost once in 40. *(Setting, Decision)*
- **KH-15** Whoever strikes him three times in a row from close by makes him give way: if there is free ground behind him he leaps straight away from his enemy, and comes back with Skofnung. *(Decision)*
- **KH-16** His streaks: the punch, and the whirl where it has thrown somebody; the falling blow and the punch; the leap back and Skofnung; the poison slam and the mace clap; the fire, and the falling blow while they hold up the shield; after his wrath also the storm and the falling blow, and the punch, the falling blow and the whirl. *(Decision)*
- **KH-17** He dies with a movement of his own: he falls on both knees, pulls himself up once more, falls on his face, and only then dissolves. *(Decision: "make his death animation so that he falls and then he dissolves")*
- **KH-18** His grave is a rune stone two blocks high that only creative players can break. The key is the broken hilt of Skofnung. Without it the stone says that something is missing, and nothing else happens. Both are only in the creative menu for now. *(Decision: "Creative menu for now")*
- **KH-19** With the hilt the grave wakes: the hilt is used up, the runes light up, and after 2.6 seconds the stone bursts. Whoever stands close is pushed back without being hurt, and he stands there and introduces himself. The pieces lie there for a moment, crumble to dust, and a second and a half later nothing is left of the grave: one grave, one Hrolf. *(Decision: "make sure his grave is destroyed after the breaking animation")*
- **KH-20** If he falls, his grave does not come back. If he has nobody left to fight for half a minute, because they are dead or have gone away, he goes back; the grave stands there again, or close by if something has been built in its place, and gives the hilt back. That is so as well if his part of the world was not loaded meanwhile. Whoever is in creative mode keeps their hilt and gets none back. *(Setting, Decision)*
- **KH-21** His burial place lies in the cold lands, in snow or in the old forests of giant trees, where it brings its snow along, on ground that is even enough and not in water: a small stone ship round his grave, with a pair of antlers and twelve stubs of dark wood in the snow around it. When the stone bursts, the ship under it comes out of the ground, and it is whole before he has introduced himself: a level deck under open sky, 30 blocks across, a hull with ribs, a beast at the stern, ice and lanterns. One can get out at the bow and in two places at the sides. A grave from the creative menu has no ship. *(Decision: "some kind of structure with the grave in the middle, that transforms into the full arena when the grave is activated")*
- **KH-22** Nobody is buried, crushed, lifted, shut in or hurt by the change, wherever they stand, also on top of the ship when it goes. Where somebody stands the ship waits with that block until they have gone, and whoever would have no way out gets one to the deck. *(Decision)*
- **KH-23** Whatever somebody has built or stored in the place stays, and the ship has a gap there. It only takes what grows or lies there by itself, and what belongs to the place. *(Decision)*
- **KH-24** If he goes back, the ship sinks and every block is again what it was, also when he is woken again in the middle, after a restart, and if that part of the world was not loaded meanwhile. If the game has crashed and its king is nowhere, the ship sinks by itself and the grave stands there again. *(Decision)*
- **KH-25** As long as he is out of his grave nobody but creative players gets a block of the ship, neither by hand nor with a relic, an explosion, a piston or an axe. Otherwise one could wake him again and again for its wood. *(Decision)*
- **KH-26** If he falls, the ice breaks and the lanterns go out, but the wreck stays for good and can be mined. One chest with gifts stands at the stern, once. *(Decision)*
- **KH-27** In at least 95 of 100 worlds his grave is at most 5000 blocks from the spawn. *(Decision: "his arena was 12k blocks from spawn, this is too rare, 5k tops")*
- **KH-28** As long as it sleeps in its place, a green light grows out of the stone and is seen from afar. Smoke crawls out from under the slab over the snow, sparks rise, and a low pulse goes through all of it now and then. Whoever comes near with the hilt in the hand makes it stronger. A grave from the creative menu has none of it until it wakes. *(Decision: "add other effects to the grave like green smoke coming out or something")*

## Draugr and Hel Walkers (DR, HW)

- **DR-1** A Draugr attacks players and villagers on sight. *(Guide)*
- **DR-2** Its hit burns the victim (60 ticks more), players and villagers alike. *(Setting, Decision)*
- **DR-3** It has 25 health and 8 armor and deals 7 damage. *(Setting)*
- **DR-4** Some of them drop a small amount of Hacksilver. *(Guide)*
- **DR-5** Its hit lands only if the victim is still within reach when the swing connects. It stands still for 0.3 seconds when it shouts, then it runs on while it swings: whoever sprints away from it at once while it comes running escapes, but walking away is not enough. *(Changes: animation and damage match; Decision)*
- **DR-6** Attacked Draugr call the others for help. *(Guide: "small groups, attacking any who dare disturb")*
- **DR-7** Draugr live in taigas, Hel Walkers in snowy biomes, in small groups. They are rare: whoever walks there at night meets a group about once every 500 blocks. In caves they are rarer still. None on Peaceful. *(Guide, Decision)*
- **DR-8** Neither of them can hit through walls. *(Decision)*
- **DR-9** While the game rule `doMobLoot` is switched off, neither of them drops anything. *(Minecraft)*
- **HW-1** A Hel Walker attacks players and villagers on sight. *(Guide)*
- **HW-2** Its hit freezes the victim (80 ticks more), players and villagers alike. *(Guide, Setting, Decision)*
- **HW-3** It has 25 health and 8 armor and deals 7 damage. *(Setting)*
- **HW-4** Some of them drop a small amount of Hacksilver. *(Guide)*
- **HW-5** They are very fast: a chasing Hel Walker is faster than a zombie. *(Guide)*
- **HW-6** Its hit lands only if the victim is still within reach when the swing connects. It stands still for 0.2 seconds when it shouts, then it runs on while it swings: whoever sprints away from it at once while it comes running escapes, but walking away is not enough. *(Changes, Decision)*

## Brok and Sindri (BS)

- **BS-1** They trade: a right-click opens their offers. *(Guide)*
- **BS-2** They start with two offers of materials and unlock two more per level, up to six at level 3. *(Changes; Minecraft)*
- **BS-3** Together they make everything the guidebook says can only be got from them: the hearts of four relics (WR-2), Leviathan Axe, Blades of Chaos, Guardian Shield and Yggdrasil Branch (WR-7), Motosignir, Heimdall's Gauntlet, Draupnir Ring, Mjölnir (for handle and head), Draupnir Spear (for base and ring) and Asgardian Steel Ingots (from the raw steel). *(Guide)*
- **BS-4** If they sell out by morning, they are restocked by midnight the same day, that is after 18000 ticks. *(Guide, Setting)*
- **BS-5** The restock timer keeps running when the area is unloaded or the game restarted. *(Decision)*
- **BS-6** Players cannot hurt them. Lightning does not change them, they never turn into zombies, never take jobs, never breed. *(Changes)*
- **BS-7** Attacked by a mob they fight back, and the brothers help each other. *(Changes)*
- **BS-8** They never despawn. *(Minecraft: villagers)*
- **BS-9** Trade level and experience are kept when saved and loaded. *(Changes)*
- **BS-10** Trading with them grants the "Trade Relations" advancement. *(Text)*
- **BS-11** What they join to relics, and to the parts of relics, they do from the first visit on, for everybody and as often as somebody brings them the parts. It never sells out. *(Decision)*
- **BS-12** Brothers from worlds of older versions have the offers of today when they are loaded, whatever they had saved. *(Decision)*

## The Mystic Gateway and the Valkyrie Peaks (MG, VP)

- **MG-1** A broken Mystic Gateway is a heap of stones and boards. A right-click with a Yggdrasil Seed in the main hand, on it or on the ground between its stones, lets it build itself up in 3.2 seconds. Then it stands until somebody has gone through (MG-11), and the seed is not used up. Without a seed a message says that something is missing. *(Decision: "the gatway assembles", "just builds up when the player approaches the gateway with the stone in main hand and right clicks")*
- **MG-2** The same click on a whole gateway opens the menu of the realms. All nine realms are closed: their dim runes flicker and go dark. Apart from them, in the middle, glows the rune of the Valkyrie Peaks. The server believes no choice of somebody who has no seed in the main hand, stands more than 8 blocks away or in front of a gate that is not whole. *(Decision: "all of them are closed for the player", "i want a separate realm with a separate rune")*
- **MG-3** The door turns into light after 4.5 seconds, and only when the land behind it is ready. For 20 seconds everybody can walk through, also without a seed, and however fast they are. *(Decision: "yes"; Setting)*
- **MG-4** A second gateway stands behind the arrival. It is always open and asks for nothing. It leads each player back to the gateway they have come through, or, if that is gone or built up, to their bed or to where the world begins. *(Decision)*
- **MG-5** A hammer or an axe that its owner has thrown comes along through the door, there and back. *(Decision)*
- **MG-6** The Yggdrasil Seed stays with its owner when they die. *(Decision: "yes")*
- **MG-7** Only creative players can break a gateway, and then all of it goes at once. *(Decision)*
- **MG-8** Every new shop of Brok and Sindri has a broken gateway beside it, where it blocks nothing. *(Decision: "appear broken in the brok and sindri's shop")*
- **MG-9** On the other side the player's own game still knows their effects and what they may do. *(Minecraft: its own portals)*
- **MG-10** The door only opens if there is a way back on the other side. Otherwise it closes again and says that the light finds nothing there. Whoever is there without a way back is brought home. *(Decision)*
- **MG-11** Once somebody has gone in and no player is within 8 blocks of it on this side for 2 seconds, its light goes out and it falls apart into its heap again, in 2 to 3 seconds. Whoever stays near keeps it standing, also if they stand before the open door. Whoever comes back through one that lies in pieces sees it build itself up as they arrive. It falls apart again as soon as they are more than 5 blocks away and nobody else is within 5. The next one needs the seed again. *(Decision: "should disassemble after a player goes in and there is no other player nearby (in the shop) or after the player goes out (into the overworld) and has distance > 5 blocks from the gateway")*
- **MG-12** One hears it build itself up, fall apart, refuse a realm, open, and somebody step through, and every stone that lands. As long as it stands it hums quietly, and its open door hums as well. *(Decision: "for the gateway assemble disassemble and teleporting and ambience")*
- **VP-1** The Valkyrie Peaks are a small world of their own: the map as it was built, a round court among snowy peaks. They also appear in worlds that were there before. *(Decision: "Yes, use it as it is", "hidden rock simplified")*
- **VP-2** The evening light stands still there, the sky is always clear, snow drifts by, and nothing lives there by itself. *(Decision)*
- **VP-3** Only creative players can break or place anything there. No explosion and no weapon breaks a block. *(Decision: "yes")*
- **VP-4** Nobody gets out, or sees where the world ends: rock and invisible walls close it on all sides, and an invisible lid 97 blocks above the court. Whoever gets out all the same is set down under the great gate, softly. *(Decision: "just make sure the player can't reach the end")*
- **VP-6** Sigrun belongs to the middle of the court. She comes down from the sky when somebody comes within 30 blocks, fights everywhere between the walls, goes back with full health when nobody is left there, and is ready again an hour after she was beaten. *(Decision)*
- **VP-5** Mjölnir, runic attacks and gliding work there as everywhere else. *(Decision)*

## Materials, tools and recipes (MT)

- **MT-1** Hacksilver Ore drops Hacksilver, 4 make one Compressed Hacksilver, which smelts into an ingot. *(Guide)*
- **MT-2** Svartalfheim Steel Ore needs at least a diamond pickaxe. *(Guide)*
- **MT-3** Asgardian Steel Ore can only be mined with a Svartalfheim Steel pickaxe, "impossible for tools made from any other material". *(Guide)*
- **MT-4** Nine nuggets make raw steel, for both steels. Raw Svartalfheim Steel smelts into ingots; Raw Asgardian Steel cannot be smelted by the player. *(Guide)*
- **MT-5** Fortune gives more Hacksilver and Svartalfheim nuggets; Silk Touch gives the ore itself. *(Minecraft)*
- **MT-6** Every block of the mod drops something when mined with the right tool, unless nobody can break it (KH-18). *(Minecraft)*
- **MT-7** Asgardian Steel tools have the most durability and damage of the mod's tools. *(Guide)*
- **MT-8** The Svartalfheim sword strikes faster than ordinary swords. *(Guide)*
- **MT-9** All recipes shown in the guidebook work and give the shown result. *(Guide)*
- **MT-10** Netherite pickaxes still mine everything other mods mark as "needs netherite". *(Minecraft)*
- **MT-11** Both steels' tools are repaired with their own ingot. *(Minecraft)*

## The way to the relics (WR)

- **WR-1** Everybody who has fought a mini boss gets a shard of their own when players have beaten it: of the Frozen Flame from the Frost Ancient, an ember of the Chaos Flame from the Hateful, an armour plate from the Traveller, a splinter of the World Tree from the Dreki. To have fought means to have struck it, or to have been struck at by it. It goes straight into the bag, unless the game rule `doMobLoot` is switched off; if the bag is full, it lies at the player's feet, and nobody else can pick it up. *(Decision: "shards for the items to trade the relic for", "Everybody who fought gets their own shards")*
- **WR-2** The first victory over a kind gives one shard, every later one two. Three make the heart of a relic. All three numbers are settings. *(Setting, Decision: "after 2-3 kills of one boss we can craft the whole thing")*
- **WR-3** From the second one on, a mini boss of the same kind is stronger, but only for whoever has beaten one: for them it seems to have 1.5 times its health, strikes 1.25 times as hard and lets its attacks follow one another more often. Somebody new at their side meets it as it always was. *(Setting, Decision)*
- **WR-4** How often a player has beaten each kind is saved with them and survives their death. *(Decision)*
- **WR-5** Whoever is dead or has lost their connection when the boss falls gets the same as soon as they are back. Who has not been in the fight for two minutes has left it and gets nothing. The boss knows who has fought it also after its part of the world was loaded again. *(Decision)*
- **WR-6** Nothing of what one finds or is given on this way is lost on the ground: it neither burns nor vanishes there. That goes for perfect steel, Divine Mead and the parts of hammer and spear as well. *(Decision)*
- **WR-7** A relic needs its heart and a second piece, which lies in an old place, and the dwarves join the two: Leviathan Axe (Frozen Flame, the old head in the ice statues), Blades of Chaos (Chaos Flame, the chains in Kratos' temple), Guardian Shield (breastplate, the cracked shield in the tavern), Yggdrasil Branch (heartwood, white clay in the Dwarven Mines). None of them needs perfect steel. *(Decision)*
- **WR-8** Such a thing lies there for everybody: each player takes theirs with a right-click, once, and no longer sees it. Nobody can break it, and no water washes it away. What is frozen into ice only comes out with a pickaxe or with fire. *(Decision)*
- **WR-9** Every new ice statue, temple, tavern and mine has its piece, and every new mine, crater, temple and tavern its ring (WR-20), in a place where one has to look for it. *(Decision)*
- **WR-10** A Leviathan Handle from an older world, which the axe no longer needs, becomes the one perfect steel it has cost. *(Decision)*
- **WR-11** Divine Mead needs a trophy of each of the four mini bosses. Every victory gives everybody who has fought a trophy of their own, besides the shards. *(Decision)*
- **WR-12** The Yggdrasil Seed is broken into four pieces. One lies in the chest of each kind of place of a mini boss, for whoever opens it. Pieces in one bag join by themselves, as far as they are different; what one has twice stays apart. Sindri makes the whole one a seed with Thor's spark of the Bifröst. *(Decision)*
- **WR-13** The hilt of Skofnung lies in the treasure of the Traveller's ruins, asleep. Each of the four kinds of mini bosses that whoever carries it has beaten lights one of its runes, also if that was before they had it. Only with all four it opens King Hrolf's grave. If he does not fall, it comes back awake. *(Decision)*
- **WR-14** A weapon that the dwarves have just made knows one light runic attack: Strike of the Utgard, Huldra Charge, Cyclone of Chaos or Thunder's Drum. The others are on rune stones. A right-click with a stone puts its rune into the fitting weapon in the bag, for good. Where a weapon has no heavy rune yet, the key does nothing. *(Decision)*
- **WR-15** Weapons that were made before there were stones know all of them, and so do those from the creative menu. *(Decision: "Weapons you already own keep everything")*
- **WR-16** Four light runes lie in chests of the mod's own places, in 15 of 100, also in chests that were there before and that nobody has opened yet, and never in chests elsewhere. One that the finder lacks comes first. Brok sells one of them, another one after every delivery. *(Setting, Decision)*
- **WR-17** All others come from bosses, for everybody who has fought, one with every victory until they have them all: the Frost Ancient's for the axe, also the light Wrath of the Frost Ancient, the Hateful's for the blades, the Traveller's and the Dreki's for the spear, and Thor's for the hammer. None that a player has ever had, on a stone or in a weapon, comes from a boss again, also if the weapon is in the air or lies at home. Only whoever carries a new weapon that lacks a rune gets it again. *(Decision)*
- **WR-18** Whoever brings Sindri a rune gets one of the same weight that they lack, and chooses which. Runes that a boss carries are only among them if the player has beaten that boss. *(Decision: "No useless finds")*
- **WR-19** Brok forges a mute fork. It takes a tone from every kind of mini boss that its bearer beats from then on, not from those they had beaten before. With all four it becomes Motosignir by itself. *(Decision)*
- **WR-20** The Draupnir Ring is made of eight rings: one from each kind of mini boss, in the bag like the shards, and one each in the Dwarven Mines, an Asgardian Crater, the temple and the tavern, where everybody finds their own as in WR-8. They lie in one place of the bag and join by themselves. Brok makes the ring of them, and Sindri the spear with the shaft, which needs one perfect steel. *(Decision)*
- **WR-21** In the core of every new Asgardian Crater stands a crystal of the Bifröst. Nobody can mine it. Whoever touches it calls three waves of Draugr and Hel Walkers, 4, 5 and 6 of them, and 2 more in each for every further player within 24 blocks. Everybody who is still there and alive after the third gets a crystal and a light rune of their own, only once from each crater. The next wave comes after 90 seconds at the latest, but nothing is won as long as one of the dead is left. Sindri makes Heimdall's Gauntlet of three crystals and Asgardian Steel. *(Setting, Decision)*
- **WR-22** Whoever dies or goes more than 24 blocks away loses the crystal. If nobody is left, or if the dead are not beaten after 8 minutes, the crystal sinks back into the stone for 20 minutes. None of the dead stays behind, however it ends. Who loses the connection is not out: the crystal waits for them for a minute, and if the others win within two minutes, theirs waits as in WR-5. *(Setting, Decision: "Whoever runs away loses the crystal")*
- **WR-23** Sigrun leaves everybody who has fought her the Valkyrie Wings, if they have none, and King Hrolf Berserker's Wrath. Each of them gives a heavy rune one still lacks as well, for a weapon one carries first. *(Decision)*
- **WR-24** With the Valkyrie Wings one glides as with an elytra, and they never wear out. Pressing jump in flight lets them beat once, which carries their bearer up, every 6 seconds. The server believes nobody who beats more often. *(Setting, Decision: "every few seconds one strong beat carries you up")*
- **WR-25** When the health of whoever carries Berserker's Wrath falls to 30 of 100 or less, they rage for 10 seconds: everything they do hurts 1.3 times as much, and nothing throws them about. Then it rests for 3 minutes, also after a death or a new start of the game. *(Setting, Decision)*
- **WR-26** Brok sells maps to the places where the customer still has something to get, for 12 Hacksilver Ingots and paper. A boss is worth a map as long as the player lacks anything of it: victory, heart, ring, trophy, piece of the seed, hilt, tone or rune. Carried for a moment such a map becomes an ordinary one with a cross at the nearest place of its kind to which no map has led them yet, also if they have bought several at once, and where they have not taken everything they still lack. The game does not stop meanwhile. If there is none, the price comes back. *(Decision)*

## Exploring and progress (EX)

- **EX-1** New players get the guidebook, once. *(Changes, Text)*
- **EX-2** The guidebook can be crafted from a book and Hacksilver. *(Guide recipe)*
- **EX-3** Getting an item or finding a place grants the advancement that describes it. *(Text)*
- **EX-4** The Dwarven Compass finds the nearest Brok and Sindri Shop or, after shift + right-click, the nearest Dwarven Mines, and tells the distance. *(Guide, Text)*
- **EX-5** If nothing can be found, it says so instead of freezing the game or pointing anywhere. *(Text, Changes)*
- **EX-6** All structures of the mod exist and can be generated; shops contain Brok and Sindri; mines contain Svartalfheim Steel; craters contain Asgardian Steel. *(Guide)*
- **EX-7** Every world seed can be created. *(Decision)*
- **EX-8** The music discs play in a jukebox. *(Minecraft)*
- **EX-9** "Obtain Asgardian Steel" is granted for nuggets, not for raw steel. *(Decision)*
- **EX-10** A structure with a foundation has its floor at the height of the land and the foundation in it. It only stands where the land under it is dry and even enough and all four corners lie in a biome it belongs to. *(Decision)*
- **EX-11** The places of the bosses come in three sets: the Traveller and the Dreki; Hateful and the Frost Ancient; King Hrolf's grave. No two of them stand side by side: the second keeps at least six chunks away from the first, the grave six from the first and four from the second. All of them keep at least six chunks away from every other structure of the mod, from villages and from pillager outposts. *(Decision)*
- **EX-12** Shops, taverns, temples, ice statues, craters and the entrances of the mines stand on even land, not cut into the side of a mountain. *(Decision)*
- **EX-13** The first shop of Brok and Sindri is not too far from where players start. *(Decision)*
- **EX-14** Each of the four mini bosses has a place at most 5000 blocks from the spawn in most worlds: somebody needs every one of them to get on. *(Decision)*

## Places in the wild (WP)

- **WP-1** A mini boss of the wild has a place of its own, where it sleeps until somebody comes. Around it there is nothing in its way. *(Decision)*
- **WP-2** Each of these places has one chest with loot of its own, modest for now. *(Decision)*
- **WP-3** The Hateful sleeps in a Draugr Hole: a crust of black plates that has broken out of a grave mound in a conifer wood. *(Ragnarök; Decision)*
- **WP-4** The Frost Ancient sleeps in the snow, in the lee of a breaking wave of ice: one of four heaps of rock beside an abandoned camp. *(Ragnarök; Decision)*
- **WP-5** The travellers who are frozen there stay as they are. Nobody gets their armor or breaks them. *(Decision)*
- **WP-6** The Dreki sleeps in the pool of a bay where a longship lies bitten in two. The bay always lies on a shore, exactly at the height of the water. *(Ragnarök; Decision)*
- **WP-7** Nowhere in that bay is one safe from it: not in the pool, not on the shore, not on the rocks. *(Decision)*

## Settings (ST)

- **ST-1** A setting that a player changed in `config/divinerelics-common.toml` stays that way. *(Changes: "Fixed config reset bug"; Minecraft)*
- **ST-2** The settings file explains the veins of the two steels and the radius of Mjölnir's strike as they really work: a higher number of veins means less ore, and the radius is measured in blocks. *(Decision)*

## Sounds (SO)

- **SO-1** Whatever sounds at a place in the world gets quieter with the distance, until it cannot be heard any more, no matter whether it was recorded in stereo. What sounds at the player's own place, like their shield, is as loud as the recording. *(Decision; Minecraft)*
- **SO-2** What Draugr, Hel Walkers and Thor do is heard from the side on which they are. Only whoever his hammer has just hit hears his mockery right at their ear. *(Decision; Minecraft)*
- **SO-3** Fight music, Thor's and that of the mini bosses, does not fade like that, neither in the fight nor on a music disc. *(Decision)*
- **SO-4** Music that lasts for minutes, in fights and on discs, is read bit by bit while it plays. It does not fill the memory. *(Decision)*
- **SO-5** Whatever happens to the relics, the runic attacks, the mini bosses, Sigrun, King Hrolf and Thor has a sound of its own, for which a recording only has to be put into the folder `sounds`, called like the event: `_loop.ogg` at the end for something that lasts, `_1.ogg`, `_2.ogg` and so on for something of which there are several, one of which is enough. From then on only the recordings are heard. Until then the sound that was there before stands in, or nothing is heard. *(Decision)*
- **SO-6** What lasts as long as the game wants is a loop: a weapon that is held ready, flies, tumbles, falls or comes back, a player who flies with the hammer, falls behind the shield or is protected by the Bifrost, the spears before they explode, what the mini bosses and King Hrolf throw, the breath of the bosses, the beat of Sigrun's wings, King Hrolf's pool of poison, the ground that Sigrun has set on fire and the open core of the Frost Ancient. Loops fade in and out within a fifth of a second, and of one thing only one is heard at a time. On its way back a weapon gets louder and a little higher. What rushes past a player without hitting them is heard too. *(Decision)*
- **SO-7** One hears what a thrown weapon hits: ground, wall, ceiling, for axe and spear also wood, or somebody; and whatever else happens to it on its way, at the moment it happens. The recordings of its hits reach as far as that of its flight, and what sounds on its way goes along with it. The same goes for what the mini bosses and King Hrolf throw. *(Decision)*
- **SO-8** A move of a boss, a runic attack and Thor's arrival can have one recording from the beginning to the end. Then their effects make no sounds of their own, also not those that come when the player is free again already, like the last spears of the Artillery of the Ancients, except for the burning pieces of the Nemean Crush (SO-23) and the spikes of ice that somebody runs into later. King Hrolf's storm has a longer one for the time after his wrath, because there are more circles in it then. When a move or a runic attack is broken off, its sound ends too, but not when the next one follows it. *(Decision)*
- **SO-9** Thor, the Hateful, the Traveller, Sigrun and King Hrolf cry out louder when they lose at least 15 health at once. *(Decision)*
- **SO-10** Where lightning is in a recording already (Thor's lightning attack, the bolts around Mjölnir, Thor's landing), one still hears its thunder, but only 40 percent as loud, so that it does not drown the recording. All other lightning thunders as usual. *(Decision)*
- **SO-11** Mjölnir and the Leviathan Axe are heard over the whole way they fly, up to 100 blocks, and one hears how far away they are: recordings of their own fade as in nature, to half after 24 blocks and a seventh after 100, and get duller. *(Decision)*
- **SO-12** A parry with the Guardian Shield is played 2.5 times as loud as it was recorded, the end of a dive with Mjölnir 1.5 times, and what the bosses do themselves, their attacks, shouts, cries, steps and what they throw, Thor's snap too, 1.8 times, at every distance, or one would miss them in the noise of the fight. Only Thor's last words are as loud as recorded. *(Decision)*
- **SO-13** Whoever attacks somebody who slips aside under Bifrost Protection hears that clearly: at least three quarters of its loudness are left, from however far away they shot. *(Decision)*
- **SO-14** Recordings of the Blades of Chaos are heard at the moment one sees what they belong to: the blade coming before every cut, loudest when it passes, with a sound of its own for each of the five cuts, always in the same order, each cut into a body, how the hook flies, sticks, pulls and comes back, how the second blade swings and cuts, and the wheel once a turn. All of its explosions are heard up to 48 blocks away, also the small ones that run on away from the player. *(Decision: "I want it like in 2018")*
- **SO-15** One hears the Guardian Shield fold if it was open at least half way, also after a parry, when it folds by itself. If it was hardly open, one does not. *(Decision)*
- **SO-16** The sounds of a Guardian Shield that opens or folds go along with whoever holds it. They themselves hear them equally loud in both ears, however they move meanwhile. *(Decision)*
- **SO-17** Whenever a hard hit breaks the guard of a Guardian Shield (GS-14), one hears that it is knocked down, not only when it cannot be used for a while afterwards. The sound goes along with the player as in SO-16. *(Decision)*
- **SO-18** All music, in fights and on discs, is equally loud for the ear: -16.5 LUFS, give or take one. An ending is as much louder or quieter than its music as it was recorded. *(Decision: "can you make all the music the same volume?", "boss fight music must be a little bit louder")*
- **SO-19** What Sigrun and King Hrolf shout is not in the recordings of their attacks. It is chosen by chance each time, and they shout only in their attacks, with their blows, and never two things at once. A shout goes along with them, and ends when their attack is broken off. *(Decision: "make the shouts randomized but all during the attacks")*
- **SO-20** Before his great attacks, the falling blow, the mace clap, the poison slam, the storm and the light of the Bifrost, King Hrolf shouts words about every second time: "Kneel before me!" or "Bow to me!", never the same twice in a row, and "Blástr bifröst!" only before the Bifrost, because that is the name of the spell. How often is a setting. His words are over when he strikes, and the shorter shouts that would fall into them are left out. Sigrun always calls "Valhalla!" before her three plunges, because it tells what is coming. *(Decision: "not more than three signature yells")*
- **SO-21** Whenever Mjölnir or the Leviathan Axe is called back, one hears its owner call at their hand, also when it comes back by itself because it is too far away (MJ-15, LA-8). The hammer waits for the snap then as well (MJ-22). Thor calls his hammer with the same snap every time, and one hears it everywhere in the fight: after a throw in the moment in which it turns back, and after his defeat before it sets off. *(Decision: "also play the player call sound", "when thor calls his hammer back always the snap")*
- **SO-22** What the bosses do is clearly heard above the music of their fight, which is equally loud everywhere: 16 blocks away at least three quarters of the loudness of their attacks and shouts are left, and 60 percent of their cries of pain, and all of it is raised (SO-12). For Thor see TH-27. *(Decision: "boss sounds must be more louder because now I can only hear them a little bit")*
- **SO-23** The burning pieces that come down after a Nemean Crush (RU-22) are heard one by one, each at the place where it lands and in the moment in which one sees it land. That is so with a recording of the whole attack too, because they come down at other moments each time, which no recording can know. With recordings of their own one also hears each of them rush down in the last half second before, both up to 48 blocks away; without, only a small explosion close by. *(Decision: "add sounds for little meteors after nemean crush")*
- **SO-24** One hears what Draugr and Hel Walkers do: their armor at every step, besides the ground, the cry and the blade of an attack, the blade once more when it hits somebody, and when they are hurt or die a voice of their own. As long as there are no recordings, armor and hits are silent, and skeletons and strays of Minecraft stand in for what is missing of their voices. *(Decision: "add reference sounds for draugrs and hel walkers")*

## Running smoothly (RS)

- **RS-1** Draugr, Hel Walkers, the Huldra Brothers, Thor and the mini bosses look and move exactly as their models and animations say, however quickly they are drawn. *(Decision)*
- **RS-2** How long an animation is does not matter: for every bone only the key of the moment is looked at, not all of those before it. *(Decision)*
- **RS-3** What is over leaves nothing behind in the memory: no picture of ice that has melted, and no world that the player has left. *(Decision)*
- **RS-4** The movements of the runic attacks are ready before the first fight. Nobody's picture stands still because one is seen for the first time. *(Decision)*
- **RS-5** While the game is paused the picture stands still. That goes for everything that glows, dissolves or leaves a trail as well, on the bosses and on the weapons. And nobody moves, not even a beaten Thor who turns to whoever he talks to. *(Minecraft)*

## Showroom (SH)

Things only a person can judge. These arenas show them in a loop; a sign says what you should see. *(Guide, Changes)*

- **SH-1** Thor's nine attacks, one after the other.
- **SH-2** Mjölnir and the Leviathan Axe flying out and back.
- **SH-3** Draupnir spears stuck in different mobs and in blocks, then exploding.
- **SH-4** Draugr and Hel Walker attack animations next to a dummy.
- **SH-5** Brok and Sindri, idle.
