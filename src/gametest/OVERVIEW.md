# All arena tests

854 tests, all as intended. (A known mismatch would be marked ⚠.) The numbers in the last column are the promises in [INTENDED_BEHAVIOUR.md](INTENDED_BEHAVIOUR.md).

This list was made from the comments of the tests. If the two ever differ, the comments are right.

| Area | Tests | Known mismatches |
|---|---|---|
| [Mjölnir](java/com/deriys/divinerelics/gametest/MjolnirTests.java) | 61 |  |
| [Mjölnir: the pull in multiplayer](java/com/deriys/divinerelics/gametest/MjolnirPullTests.java) | 17 |  |
| [Leviathan Axe](java/com/deriys/divinerelics/gametest/LeviathanAxeTests.java) | 31 |  |
| [Leviathan Axe: the charged throw](java/com/deriys/divinerelics/gametest/FreezingThrowTests.java) | 17 |  |
| [Blades of Chaos](java/com/deriys/divinerelics/gametest/BladesOfChaosTests.java) | 32 |  |
| [Draupnir Spear](java/com/deriys/divinerelics/gametest/DraupnirSpearTests.java) | 22 |  |
| [Runic attacks](java/com/deriys/divinerelics/gametest/RunicAttacksTests.java) | 51 |  |
| [Guardian Shield](java/com/deriys/divinerelics/gametest/GuardianShieldTests.java) | 25 |  |
| [Heimdall's Gauntlet](java/com/deriys/divinerelics/gametest/HeimdallGauntletTests.java) | 29 |  |
| [Motosignir](java/com/deriys/divinerelics/gametest/MotosignirTests.java) | 17 |  |
| [Yggdrasil Branch](java/com/deriys/divinerelics/gametest/YggdrasilBranchTests.java) | 16 |  |
| [Thor: arrival, music and end](java/com/deriys/divinerelics/gametest/ThorSummoningTests.java) | 17 |  |
| [Thor: the fight](java/com/deriys/divinerelics/gametest/ThorFightTests.java) | 41 |  |
| [Thor: his defeat](java/com/deriys/divinerelics/gametest/ThorDefeatTests.java) | 13 |  |
| [Draugr](java/com/deriys/divinerelics/gametest/DraugrTests.java) | 18 |  |
| [Hel Walkers](java/com/deriys/divinerelics/gametest/HelWalkerTests.java) | 18 |  |
| [Mini bosses: what they share](java/com/deriys/divinerelics/gametest/MiniBossTests.java) | 40 |  |
| [Several players against one boss](java/com/deriys/divinerelics/gametest/SeveralPlayersTests.java) | 17 |  |
| [The Hateful](java/com/deriys/divinerelics/gametest/HatefulTests.java) | 24 |  |
| [The Traveller](java/com/deriys/divinerelics/gametest/TravellerTests.java) | 21 |  |
| [The Traveller's ruins](java/com/deriys/divinerelics/gametest/TravellerRuinsTests.java) | 3 |  |
| [The Frost Ancient](java/com/deriys/divinerelics/gametest/FrostAncientTests.java) | 19 |  |
| [The Dreki](java/com/deriys/divinerelics/gametest/DrekiTests.java) | 37 |  |
| [Great bosses: what they share](java/com/deriys/divinerelics/gametest/GreatBossTests.java) | 17 |  |
| [Sigrun, Queen of the Valkyries](java/com/deriys/divinerelics/gametest/SigrunTests.java) | 33 |  |
| [King Hrolf Kraki](java/com/deriys/divinerelics/gametest/HrolfTests.java) | 28 |  |
| [King Hrolf's grave](java/com/deriys/divinerelics/gametest/HrolfGraveTests.java) | 8 |  |
| [Places of the bosses](java/com/deriys/divinerelics/gametest/BossSpotTests.java) | 11 |  |
| [The Mystic Gateway](java/com/deriys/divinerelics/gametest/MysticGatewayTests.java) | 17 |  |
| [The Valkyrie Peaks](java/com/deriys/divinerelics/gametest/ValkyriePeaksTests.java) | 5 |  |
| [Brok and Sindri](java/com/deriys/divinerelics/gametest/HuldraBrothersTests.java) | 17 |  |
| [Materials, tools and recipes](java/com/deriys/divinerelics/gametest/MaterialsTests.java) | 15 |  |
| [Exploring and progress](java/com/deriys/divinerelics/gametest/ExplorationTests.java) | 25 |  |
| [What the great bosses leave](java/com/deriys/divinerelics/gametest/GreatRewardsTests.java) | 3 |  |
| [The crystals of the Bifröst](java/com/deriys/divinerelics/gametest/BifrostCrystalTests.java) | 6 |  |
| [The way to the relics](java/com/deriys/divinerelics/gametest/ProgressionTests.java) | 33 |  |
| [King Hrolf's ship](java/com/deriys/divinerelics/gametest/HrolfShipTests.java) | 17 |  |
| [Settings](java/com/deriys/divinerelics/gametest/SettingsTests.java) | 2 |  |
| [Sounds](java/com/deriys/divinerelics/gametest/SoundTests.java) | 22 |  |
| [Showroom (to watch)](java/com/deriys/divinerelics/gametest/ShowroomTests.java) | 5 |  |
| [The test equipment itself](java/com/deriys/divinerelics/gametest/TestEquipmentTests.java) | 4 |  |

## Mjölnir

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `mjolnir_strikesEverybodyWithinFiveBlocks` | Where the thrown hammer lands, everybody within 5 blocks is hurt and thrown back, much further than by a normal blow, and lightning strikes. Who stands further away is left alone. | MJ-1 |
| ✔ | `mjolnir_strikeReachesBehindTheVictim` | The strike reaches equally far to all sides of the creature that was hit, also behind it. | MJ-1 |
| ✔ | `mjolnir_restsQuietlyOnTheScreen` | After the impact the hammer rests quietly on the player's screen, wherever it is stuck. | MJ-20 |
| ✔ | `mjolnir_neverEndsUpInsideOfBlocks` | Wherever the hammer hits, it ends up standing on a block. It never ends up inside of blocks, where it could hardly be seen. | MJ-21 |
| ✔ | `mjolnir_fallsWhenItsBlockIsGone` | When the ground under the hammer is gone, it falls down and lies on the next one. It does not float. | MJ-21 |
| ✔ | `mjolnir_bouncesOffTheBlocksItHits` | A block does not stop the thrown hammer: after the explosion it bounces off. It leaves in the moment in which it hits, without a pause, gets slower and slower on its way up, tumbles, comes down as fast as the Leviathan Axe and stands on the ground on its head. The owner sees all of that, without jumps, and it is no second blow. | MJ-31 |
| ✔ | `mjolnir_everyBounceIsDifferent` | No two bounces are the same. | MJ-31 |
| ✔ | `mjolnir_alsoBouncesCloseToItsOwner` | Close to its owner, too, the hammer finds a way up from the wall. | MJ-31 |
| ✔ | `mjolnir_bouncesInsideANarrowTunnel` | Where there is no room, the bounce is smaller: the hammer does not end up in a wall or on the other side of it. | MJ-31 |
| ✔ | `mjolnir_canBeCalledInTheMiddleOfABounce` | The hammer can be called back at any moment of the bounce, and flies off from there without a jump. | MJ-3 MJ-31 |
| ✔ | `mjolnir_isNotLostInTheMiddleOfABounce` | A hammer that is saved and loaded again in the middle of a bounce is not lost: it falls to the ground and can be called. | MJ-15 MJ-31 |
| ✔ | `mjolnir_pullsItsOwnerInTheMiddleOfABounce` | The hammer also pulls its owner while it bounces: they catch it and land unhurt. | MJ-28 MJ-31 |
| ✔ | `mjolnir_hitsEverybodyInItsPath` | The flying hammer goes through everybody in its way and hits each of them. | MJ-2 MJ-10 |
| ✔ | `mjolnir_fourLightningBoltsOnALonelyTarget` | Four lightning bolts come down when the hammer hits a single creature. | MJ-11 |
| ✔ | `mjolnir_fourLightningBoltsOnTheGround` | Four lightning bolts come down when the hammer hits the ground. | MJ-11 |
| ✔ | `mjolnir_randomBoltsStrikeTheGroundFarAround` | The random bolts of a thrown hammer come down up to 12.5 blocks around the impact, and always on the ground: on top of a hill and at its foot, not inside of it or in the air. | MJ-25 |
| ✔ | `mjolnir_hasToBeChargedForThirteenTicks` | The hammer only flies when it was charged for at least 13 ticks. Let go earlier, it stays in the hand. | MJ-8 |
| ✔ | `mjolnir_cannotBeThrownAgainForSevenSeconds` | After the thrown hammer has hit somebody, it cannot be thrown again for 141 ticks (7 seconds). | MJ-9 |
| ✔ | `mjolnir_dealsTheDocumentedDamage` | How hard the hammer hits: 25 on top of the bare hand (1) in melee, and 25 when it is thrown at somebody. | MJ-10 |
| ✔ | `mjolnir_strikeDealsTenDamageBesideTheImpact` | Who stands right beside the place where the hammer comes down takes 10 damage from the strike. | MJ-10 |
| ✔ | `mjolnir_strikeGetsWeakerWithDistance` | The strike gets weaker with distance: four blocks away it does about three quarters of its 10 damage. | MJ-10 |
| ✔ | `mjolnir_neverHurtsItsOwner` | The owner is never hurt by their own hammer or its lightning, not even when it lands at their feet. | MJ-14 |
| ✔ | `mjolnir_comesBackWhenCalled` | A right-click with an empty hand brings the thrown hammer back into the owner's inventory. | MJ-3 |
| ✔ | `mjolnir_burstsIntoLightningWhereItHits` | Where the hammer hits, lightning and smoke burst away from the surface, once per blow. | MJ-23 |
| ✔ | `relicLightning_burnsCreaturesButNotTheGround` | The lightning of the relics sets creatures and players on fire for several seconds, but not the ground. A fire that burned before keeps burning. | MJ-24 |
| ✔ | `mjolnir_fliesBackInASmoothCurve` | The called hammer breaks loose slowly, gets faster and faster, swings out to the right of its owner and comes from there right into the hand, without a jerk on the screen. | MJ-22 |
| ✔ | `mjolnir_setsOffAfterTheSnap` | The call is heard at once, and the hammer sets off a fifth of a second later. Its sound is not played twice. | MJ-22 |
| ✔ | `mjolnir_keepsTheCallUntilItSetsOff` | Whoever runs into the hammer right after the call still gets it into the hand that called it, and saving the game in that moment does not make it forget the call. | MJ-22 MJ-15 |
| ✔ | `mjolnir_comesBackIntoTheHandThatCalledIt` | The hammer comes back into the hand it was called with, also in the middle of a throw or while its owner runs. | MJ-22 |
| ✔ | `mjolnir_smashesBlocksOnItsWayBack` | On its way back the hammer breaks normal blocks, but not bedrock, chests and shulker boxes. It still arrives. | MJ-12 |
| ✔ | `mjolnir_hitsOnceOnItsWayBack` | Somebody standing in the way of the returning hammer is hit once, not again and again. | MJ-12 MJ-10 |
| ✔ | `mjolnir_strikesABystanderOncePerDirection` | Many hits in one flight do not strike the same bystander many times: one strike on the way out, one on the way back. | MJ-13 |
| ✔ | `mjolnir_isThrownBySneakingPlayersToo` | A charged hammer is always thrown, also by somebody who sneaks. It does not carry its owner away any more. | MJ-4 |
| ✔ | `mjolnir_diveHurtsEverybodyAroundTheLanding` | Coming down after a pull hurts everybody around the landing spot. In survival mode only. | MJ-5 |
| ✔ | `mjolnir_lowLandingStrikesAsWell` | A landing from low down strikes as well: its lightning comes with the smash. It hurts less than one from high above, and never the owner. | MJ-18 |
| ✔ | `mjolnir_lettingGoOfItDuringTheFlightIsDeadly` | The hammer only carries whoever holds it. A player who switches to another item during the flight falls to death. | MJ-19 |
| ✔ | `mjolnir_diveEndsWithoutTheHammer` | Whoever lets go of the hammer in a dive falls as usual from then on: they cannot steer any more, and the landing is deadly. | MJ-19 |
| ✔ | `mjolnir_fasterDiveHurtsMore` | The faster the dive, the greater the damage. | MJ-5 |
| ✔ | `mjolnir_diveGoesWhereTheOwnerLooks` | A dive goes where the diver looks, and they can change its direction on the way, but it always goes down by at least 40 degrees. | MJ-26 |
| ✔ | `mjolnir_landingDoesNotHurtItsOwner` | Landing after a pull does not hurt the owner, no matter how deep it goes down. | MJ-6 |
| ✔ | `mjolnir_pullsItsOwnerToTheFlyingHammer` | A sneaking right-click with the empty hand pulls the owner to the flying hammer: the farther it is, the faster, and a little slower close to it. They catch it in the air, go on by inertia and land unhurt. After the landing they have to rest. | MJ-28 |
| ✔ | `mjolnir_canBeThrownTwiceBeforeTheLanding` | Whoever has been pulled to the hammer and caught it in the air can throw it once more and be pulled again before they land. After the second catch it needs its rest. | MJ-28 |
| ✔ | `mjolnir_pullsItsOwnerFromFarAway` | The hammer can pull its owner from as far away as it can be, almost 100 blocks, and does not turn back while it does so. | MJ-28, MJ-15 |
| ✔ | `mjolnir_comesBackInTheMiddleOfAPull` | Whoever is pulled along can also call the hammer back. That ends the pull, and with the hammer in the hand they still land unhurt. | MJ-28, MJ-6 |
| ✔ | `mjolnir_pullsItsOwnerOntoTheWall` | While the hammer pulls its owner, it does not bounce off the wall it hits: it sticks there, and they climb onto the edge above it. | MJ-28 |
| ✔ | `mjolnir_pullBreaksThroughBlocks` | Whoever is pulled to the hammer smashes the blocks in their way, but not chests, and nothing where they are not allowed to build. | MJ-30 |
| ✔ | `mjolnir_landingSmashesTheGround` | Whoever comes down after a pull with the hammer smashes the ground like Thor, the faster the harder, in creative mode as well. | MJ-29 |
| ✔ | `mjolnir_sneakingDiverIsNotPutBackUp` | Whoever dives and still sneaks when they reach the ground lands at once: they are not put back up, and effects and lightning come together. | MJ-29 |
| ✔ | `mjolnir_canOnlyBePickedUpByItsOwner` | Nobody but the owner can pick up the hammer from the ground, whether it was thrown or dropped. | MJ-7 |
| ✔ | `mjolnir_staysLoyalWhileItsOwnerIsOffline` | The hammer stays loyal while its owner is not on the server. | MJ-7 |
| ✔ | `mjolnir_staysLoyalWhileItsOwnerIsInTheNether` | The hammer stays loyal while its owner is in another dimension. | MJ-7 |
| ✔ | `mjolnir_staysLoyalAfterTheAreaWasUnloaded` | The hammer stays loyal when its owner went to another dimension and the area was unloaded in the meantime. | MJ-7 |
| ✔ | `mjolnir_droppedAtDeathOnlyItsOwnerCanTakeIt` | When the owner dies with the hammer in the inventory, others can take the rest of the things, but not the hammer. | MJ-7 MJ-15 |
| ✔ | `mjolnir_isNotLostWhenItsOwnerDies` | A hammer that is out when its owner dies is not lost, however long the owner looks at the death screen. | MJ-15 |
| ✔ | `mjolnir_isNotLostWhenItsOwnerDisconnects` | A hammer that is out when its owner leaves the server is not lost. | MJ-15 |
| ✔ | `mjolnir_isNotLostWhenItsOwnerIsInTheNether` | A hammer that is out when its owner goes through a portal is not lost. | MJ-15 |
| ✔ | `mjolnir_returnsByItselfWhenItsOwnerIsFarAway` | When the owner goes more than 100 blocks away, the hammer comes back by itself. | MJ-15 |
| ✔ | `mjolnir_isNotLostWhenTheInventoryIsFull` | A hammer called back to an owner with a full inventory is not lost. | MJ-15 |
| ✔ | `relics_surviveLavaFireAndLightning` | Relics lying on the ground are not destroyed by lava, fire or lightning. (The Yggdrasil Branch has its own test.) | MJ-16 |
| ✔ | `yggdrasilBranch_survivesLavaFireAndLightning` | The branch itself is a relic too, and is not destroyed by lava, fire or lightning. | MJ-16 |
| ✔ | `mjolnir_creativeCopyCannotBeCollected` | In creative mode throwing does not use up the hammer, and the flying copy cannot be turned into a second one. | MJ-17 |

## Mjölnir: the pull in multiplayer

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `mjolnirPull_sneakingPlayerIsNotHeldAtACliff` | Whoever keeps the sneak key down is pulled off a cliff just like everybody else, with a perfect, a usual and a slow connection. | MJ-28 MJ-32 |
| ✔ | `mjolnirPull_sneakingPlayerIsNotHeldOnSteps` | The same down a hillside: the steps do not hold them. | MJ-28 MJ-32 |
| ✔ | `mjolnirPull_arrivesOverASlowLine` | With a slow or stuttering connection one arrives at the hammer as well, only that much later, and is not put back once. | MJ-32 |
| ✔ | `mjolnirPull_breaksThroughOverASlowLine` | The same right through a hill. | MJ-30 MJ-32 |
| ✔ | `mjolnirPull_breaksThroughWithoutAHitch` | With a good connection nobody is put back in front of a hill or a wall either. | MJ-30 MJ-32 |
| ✔ | `mjolnirPull_cobwebsDoNotHoldAnybody` | Cobwebs and powder snow in the way do not hold anybody: they are smashed like other blocks. | MJ-30 MJ-32 |
| ✔ | `mjolnirPull_catchesTheFlyingHammerOverASlowLine` | A hammer that still flies is caught in the air as well, however slow the connection is, and with it in the hand one lands unhurt. | MJ-28 MJ-6 MJ-32 |
| ✔ | `mjolnirPull_secondPullOverASlowLine` | The second throw in the air and the pull after it only take longer by what the connection needs, however slow it is. | MJ-28 MJ-32 |
| ✔ | `mjolnirPull_followsAHammerOutOfSight` | A hammer that flies away so far that the player's own game does not show it any more pulls them just as well. | MJ-28 MJ-32 |
| ✔ | `mjolnirPull_findsAHammerThatLiesOutOfSight` | The same is true for a hammer that lies there, out of sight, and the ground around it stays whole. | MJ-28 MJ-30 MJ-32 |
| ✔ | `mjolnirPull_letsGoOfWhoeverItCannotBring` | Whatever holds a player up, nobody hangs in the pull: after two seconds it is over for everybody who sees them, and the hammer comes to them instead. | MJ-32 |
| ✔ | `mjolnirPull_othersHearWhenItEnds` | If something else ends the pull, everybody who sees the player hears of that at once. | MJ-32 |
| ✔ | `mjolnirPull_isNotOverBeforeThePlayerSeesIt` | Over a slow line the flight is not over before the player has seen it end: the hammer in the hand still protects them when they land, and only then it has to rest. | MJ-6 MJ-28 MJ-32 |
| ✔ | `mjolnirPull_smashedBlocksAreGoneForEverybody` | Whatever blocks a player smashes on the way over a slow line, they are gone for everybody, also those they smash after the server has already given them the hammer. | MJ-30 MJ-32 |
| ✔ | `mjolnirPull_brokenLineLeavesNoHoles` | If the line breaks down for so long that the pull is over meanwhile, the player's own game puts back the blocks that it has smashed for nothing. | MJ-32 |
| ✔ | `mjolnirPull_heldSneakKeyOnlyPulls` | As long as the sneak key that began the pull is down, clicking on does not call the hammer back, and after the catch one does not dive. Pressed anew it begins a dive. | MJ-28 MJ-3 |
| ✔ | `mjolnirPull_diverIsNotHeldAtAnEdge` | Whoever dives off an edge is not held there either, although they sneak. | MJ-32 |

## Leviathan Axe

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `leviathanAxe_everyMeleeHitFreezesMobsLonger` | Every hit with the axe freezes a mob, and each further hit makes the freezing last longer. | LA-1 |
| ✔ | `leviathanAxe_everyMeleeHitFreezesPlayersLonger` | Every hit with the axe freezes a player, and each further hit makes the freezing last longer. | LA-1 |
| ✔ | `leviathanAxe_meleeHitFreezesFor30Ticks` | One hit freezes for 30 ticks (one and a half seconds). | LA-1 |
| ✔ | `leviathanAxe_hitsThatDoNotLandDoNotFreeze` | A hit that is blocked, dodged or bounces off does not freeze. | LA-2 |
| ✔ | `leviathanAxe_blockedOrDodgedThrowDoesNotFreeze` | A thrown axe that is blocked or dodged does not freeze either. | LA-2 |
| ✔ | `leviathanAxe_thrownDeals18DamageAndFreezes` | Thrown at an enemy far away, the axe deals 18 damage and freezes it. | LA-3 |
| ✔ | `leviathanAxe_thrownFreezesFor200Ticks` | A hit with the thrown axe freezes for 200 ticks (10 seconds). For about 6 of them the victim is frozen through, which hurts. | LA-3 |
| ✔ | `leviathanAxe_frozenVictimsAreSlower` | Frozen creatures and players are slower. | LA-10 |
| ✔ | `leviathanAxe_frozenThroughVictimsLoseHealth` | Once frozen through, a victim keeps losing health without being hit again. | LA-10 |
| ✔ | `leviathanAxe_needsTenTicksOfCharging` | The axe can only be thrown after charging it for 10 ticks. | LA-6 |
| ✔ | `leviathanAxe_emptyHandCallsItBack` | Right-clicking with an empty main hand calls the thrown axe back; it is the same axe, there is only one of it, and catching it does not hurt. Until it is called, it stays where it landed. | LA-4 |
| ✔ | `leviathanAxe_canBeThrownAgainRightAfterCatchingIt` | The axe has no cooldown: caught again, it can be thrown again at once. | LA-6 |
| ✔ | `leviathanAxe_returnSmashesStoneButSparesChestsAndBedrock` | On its way back the axe smashes blocks in its path, but not unbreakable blocks, chests or shulker boxes. It gets through to its owner all the same. | LA-7 |
| ✔ | `leviathanAxe_fliesBackInASmoothCurve` | The called axe flies back like the hammer: slowly at first, then faster and faster, in a curve right into the hand. | LA-11 |
| ✔ | `leviathanAxe_burstsIntoFrostWhereItHits` | Where the axe hits, ice bursts away from the surface, also from a creature. | LA-12 |
| ✔ | `leviathanAxe_soundsAsLoudAsATrident` | Throwing the axe, its hits and its way back are as loud as those of a trident, close by and far away. The hammer sounds as before. | LA-14 |
| ✔ | `leviathanAxe_returnsThroughATunnelWithoutBreakingIt` | The curve does not cost blocks: in a tunnel the axe comes back without breaking the walls. | LA-11 |
| ✔ | `leviathanAxe_returnHitsEachCreatureOnce` | On its way back the axe hits every creature in its path exactly once. | LA-7 |
| ✔ | `leviathanAxe_bouncesOffIntoTheGround` | The thrown axe bounces off whoever it hits: up and back towards its owner, then down into the ground, where it sticks on its head. It hurts nobody else on that way, and it moves on the owner's screen as on the server, without jumps. Called back, it leaves no hole. | LA-13 |
| ✔ | `leviathanAxe_everyBounceIsDifferent` | No two bounces are the same. | LA-13 |
| ✔ | `leviathanAxe_bouncesInsideANarrowTunnel` | Where there is no room, the bounce is smaller: the axe does not end up in a wall or on the other side of it. | LA-13 |
| ✔ | `leviathanAxe_canBeCalledInTheMiddleOfABounce` | The axe can be called back at any moment of the bounce, and flies off from there without a jump. | LA-4 LA-13 |
| ✔ | `leviathanAxe_fallsOnWhenTheGroundIsGone` | If somebody takes away the ground while the axe is still in the air, it falls on until it finds another one. | LA-8 LA-13 |
| ✔ | `leviathanAxe_thrownAxeCannotBeStolen` | Nobody but the owner can pick up a thrown axe or call it. | LA-5 |
| ✔ | `leviathanAxe_staysLoyalWhileItsOwnerIsOffline` | The thrown axe stays loyal while its owner is not on the server. | LA-5 |
| ✔ | `leviathanAxe_droppedAxeCannotBeStolen` | Nobody but the owner can pick up an axe that was dropped as an item. | LA-5 |
| ✔ | `leviathanAxe_survivesTheDeathOfItsOwner` | The axe is not lost when its owner dies, however long the owner looks at the death screen. | LA-8 |
| ✔ | `leviathanAxe_survivesLeavingTheGame` | The axe is not lost when its owner leaves the game and comes back, also when the world was closed in between. | LA-8 |
| ✔ | `leviathanAxe_survivesAPortalTrip` | The axe is not lost when its owner goes through a portal and comes back later. | LA-8 |
| ✔ | `leviathanAxe_returnsByItselfFromMoreThan100Blocks` | If the owner walks more than 100 blocks away, the axe returns by itself. | LA-8 |
| ✔ | `leviathanAxe_isNotLostWhenTheInventoryIsFull` | The axe is not lost when it comes back while the inventory is full. | LA-8 |

## Leviathan Axe: the charged throw

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `freezingThrow_isChargedAfterTwoSeconds` | Held ready for two seconds the axe is charged. Let go a moment earlier, it is thrown as before and freezes nobody solid. | LA-15 |
| ✔ | `freezingThrow_frozenCreaturesDoNothing` | The charged axe deals 18 damage and stays in the creature, which does nothing at all any more: it neither walks nor shoots, and nothing pushes it. | LA-16 |
| ✔ | `freezingThrow_leavesHalfAHeart` | Whoever is too weak for the blow keeps half a heart, so that they can be frozen. | LA-16 |
| ✔ | `freezingThrow_whatFliesDropsToTheGround` | What flies drops like a stone, and takes no harm from the fall. Not even a vex, which usually goes through walls, falls through the ground. | LA-16 |
| ✔ | `freezingThrow_creepersDoNotExplodeInTheIce` | A creeper that has already begun to hiss does not explode in the ice, not even if somebody has lit it with flint and steel. | LA-16 |
| ✔ | `freezingThrow_iceFloats` | In water the ice floats up to the surface and stays there. | LA-16 |
| ✔ | `freezingThrow_callingBreaksTheIce` | Called back, the axe breaks the ice open: 28 damage in one blow, and the creature is free. The axe comes back into the hand. | LA-17 |
| ✔ | `freezingThrow_theWeakGoToPieces` | Whoever dies of the breaking ice is gone at once, in as many pieces as the ice, and leaves behind what they usually do. | LA-17 |
| ✔ | `freezingThrow_comingBackByItselfBreaksTheIce` | When the axe comes back by itself because its owner is too far away, that breaks the ice as well. | LA-17 LA-8 |
| ✔ | `freezingThrow_theIceFallsOffAfterTenSeconds` | If nobody calls the axe, the ice falls off after 200 ticks without more damage. The axe drops to the ground beside the creature and can be called. | LA-18 |
| ✔ | `freezingThrow_theIceNeedsItsOwner` | When the owner dies, leaves the game or goes to another world, the ice falls off without more damage, and the axe drops and waits. | LA-18 LA-8 |
| ✔ | `freezingThrow_blowsDoNotBreakTheIce` | Others can kill a creature in the ice; their blows do not break it. When it dies it goes to pieces, and the axe drops to the ground and waits. | LA-18 LA-19 |
| ✔ | `freezingThrow_theHeavyAreNotFrozen` | Whoever is too large and heavy is hurt but not frozen, and the axe bounces off. The same for whoever blocks it. | LA-20 |
| ✔ | `freezingThrow_freezesTheLegsOfPlayers` | Other players are hurt as usual, and their legs freeze to the ground for 70 ticks: they neither walk nor jump, and nothing pushes them, but they can strike. Then they are free, and for 100 ticks their legs cannot be frozen again. | LA-21 |
| ✔ | `freezingThrow_leavesTeammatesAlone` | The charged axe leaves teammates alone. | LA-21 |
| ✔ | `freezingThrow_survivesClosingTheWorld` | A frozen creature is free again when the world is closed or the axe is gone for any other reason, and the axe is not lost. | LA-18 LA-8 |
| ✔ | `freezingThrow_everybodySeesTheSame` | On the players' screens the axe sticks in the same creature at the same place, and they hear how the ice ends. | LA-16 LA-17 |

## Blades of Chaos

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `bladesOfChaos_fiveCutsKillADraugr` | Five cuts kill a Draugr, four do not. | BC-1 BC-2 |
| ✔ | `bladesOfChaos_everyCutDoesItsFullDamage` | The cuts do 7, 7, 7, 7 and 14 damage, all of it although they follow each other quickly. | BC-1 |
| ✔ | `bladesOfChaos_cutsReachLessThanUsualHits` | A cut reaches less far than Minecraft's own hits (3 blocks), also with the step ahead that belongs to it. | BC-18 |
| ✔ | `bladesOfChaos_theFireGoesOutWithoutHits` | Without new hits the fire on the blades stays for five seconds and is out after five more. A new hit begins the time anew. Cuts into the air do not. | BC-19 |
| ✔ | `bladesOfChaos_aPullLeavesADraugrOneCut` | After hook and pull a Draugr is still alive, and one normal cut kills it. | BC-4 |
| ✔ | `bladesOfChaos_theNextCutFollowsAtOnce` | Right after the last blow of hook and flight the next cuts hit, without waiting for the blades to come back. | BC-20 |
| ✔ | `bladesOfChaos_goingOnAtOnceLosesNoSecondCut` | If the server is a moment behind when the player goes on after a hook, the second blade still cuts there and kicks the target away. | BC-4 BC-20 |
| ✔ | `bladesOfChaos_lettingGoEarlySavesTheTargetFromTheSecondBlade` | Whoever lets go of the button before the target arrives only does the damage of the hook: the second blade does not cut. | BC-5 |
| ✔ | `bladesOfChaos_theSecondBladeKicksTheTargetAway` | The second blade kicks whoever was pulled away from the player again, from every distance. | BC-4 |
| ✔ | `bladesOfChaos_aRunningPlayerIsPulledRightInFront` | A player who runs is pulled right in front of whoever has hooked them, whichever way they run, is thrown away by the second blade and stays there. | BC-21 |
| ✔ | `bladesOfChaos_aRunningPlayerIsPulledOverASlowLine` | The same if an answer needs 0.3 seconds. | BC-21 |
| ✔ | `bladesOfChaos_aRunningPlayerIsPulledOverAStutteringLine` | The same if something only gets through every 0.3 seconds. | BC-21 |
| ✔ | `bladesOfChaos_aPlayerWhoIsLetGoOfDoesNotFlyPast` | Whoever is let go of in the middle of the pull does not fly on past the player. | BC-21 |
| ✔ | `bladesOfChaos_aRiderIsPulledOffTheirMount` | The hook takes a player off whatever they ride and pulls them close. | BC-4 BC-21 |
| ✔ | `bladesOfChaos_theSecondBladeOnlyHitsWhoHasArrived` | Whoever does not get to the player, because something is in the way, is not hit by the second blade. | BC-4 |
| ✔ | `bladesOfChaos_theChainPullsThePlayerToHeavyTargets` | Iron golems and Thor are too heavy: the chain pulls the player to them instead, and the second blade cuts there. | BC-6 |
| ✔ | `bladesOfChaos_theChainPullsThePlayerOverAStep` | A step in the ground does not stop the player on the way to a heavy target. | BC-6 |
| ✔ | `bladesOfChaos_nobodyJumpsInTheFiveCuts` | Nobody jumps in the five cuts, and the player goes a little ahead with them. | BC-16 |
| ✔ | `bladesOfChaos_explosionsOfTheWheel` | The big explosion does exactly the damage of a pull and leaves a Draugr one cut, a small one leaves it two. Nobody is hit twice by one wheel. | BC-7 BC-8 |
| ✔ | `bladesOfChaos_theBigExplosionHappensAtWhoeverStandsInFront` | With somebody right in front the big explosion happens at them, and the small ones run on for five blocks from there. Without anybody it happens two blocks ahead. | BC-7 |
| ✔ | `bladesOfChaos_wallsStopTheExplosions` | Explosions do not go through walls, neither the damage nor the row of small ones. | BC-7 |
| ✔ | `bladesOfChaos_theWheelMeltsIceAndSnow` | The explosions melt ice and snow next to them: ice becomes water, snow is gone, packed ice leaves nothing. Everything else stays, and what is farther away as well. | BC-10 |
| ✔ | `bladesOfChaos_aShortWheelDoesNothing` | Let go within half a second, the wheel only stops. | BC-7 |
| ✔ | `bladesOfChaos_twoStreaksChargeTheBlades` | Two times five cuts that hit charge the blades. Then every cut does one and a half times the damage, and the next wheel is bigger, longer and stronger and uses the charge up. | BC-11 BC-12 BC-13 |
| ✔ | `bladesOfChaos_aHitTakesTheCharge` | One hit against the player takes the whole charge, a hit that a shield stops or a fall does not. | BC-11 |
| ✔ | `bladesOfChaos_fireHurtsCreaturesOfIceMore` | Creatures of ice suffer one and a half times as much: a Hel Walker dies with the third cut. | BC-9 |
| ✔ | `bladesOfChaos_theServerChecksTheWaitingTimes` | Hook and fire wheel have to wait after they were used, each only for itself, and the server does not believe a client that ignores that. | BC-14 |
| ✔ | `bladesOfChaos_teammatesAreSafe` | Teammates are safe from all attacks. | BC-15 |
| ✔ | `bladesOfChaos_aShieldStopsTheHook` | A raised shield stops the hook: no damage and no pull. The same player without a shield is pulled. | BC-4 |
| ✔ | `bladesOfChaos_onlyTheGuardianShieldFitsNextToThem` | Next to the blades only the Guardian Shield can be raised, no ordinary shield, no matter which hand holds what. Other weapons still allow every shield. | BC-17 |
| ✔ | `bladesOfChaos_switchingTheItemEndsTheAttack` | Taking another item into the hand ends the attack at once. | BC-3 |
| ✔ | `bladesOfChaos_theItemSurvivesFire` | As a dropped item the blades survive lightning, fire and lava. | MJ-16 |

## Draupnir Spear

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `draupnirSpear_replicatesWhenThrown` | Throwing the spear does not use it up; one spear after another can be thrown. | DS-1 |
| ✔ | `draupnirSpear_neverMoreThanFiveInTheGround` | There are never more than 5 thrown spears of one player at a time. | DS-2 |
| ✔ | `draupnirSpear_neverMoreThanFiveInACreature` | Spears that stick in a creature count towards the 5 as well. | DS-2 DS-9 |
| ✔ | `draupnirSpear_needsEightTicksOfCharging` | The spear can only be thrown after charging it for 8 ticks. | DS-8 |
| ✔ | `draupnirSpear_thrownDeals8Damage` | A thrown spear deals 8 damage. | DS-8 |
| ✔ | `draupnirSpear_blastHurtsEverybodyWithinFourBlocks` | Shift + right-click blows up a spear in the ground. The blast deals 9 damage and hurts every enemy within 4 blocks, mobs and players alike. Before, the spear does nothing. | DS-3 |
| ✔ | `draupnirSpear_blastDoesNotReachFiveBlocks` | The blast does not reach further than 4 blocks, in no direction. | DS-3 |
| ✔ | `draupnirSpear_everyBlastCounts` | Every spear has its own blast: three spears beside an enemy hurt it three times. | DS-3 |
| ✔ | `draupnirSpear_blastSparesWielderAndBlocks` | The blasts hurt neither the wielder nor any blocks. | DS-10 |
| ✔ | `draupnirSpear_canBeThrownAgainAfterDetonating` | After detonating, five new spears can be thrown. | DS-4 |
| ✔ | `draupnirSpear_needsARestAfterDetonating` | Detonating wears the spear out for a while: two seconds for every spear, and two more. After five spears that is twelve seconds. | DS-11 |
| ✔ | `draupnirSpear_everybodySeesTheBlowOnTheGround` | Everybody nearby sees how the wielder strikes the ground to detonate, and the first spear explodes 10 ticks after the click. | DS-13 |
| ✔ | `draupnirSpear_canBeThrownAgainAfterItsVictimDied` | The spear also works again when the creature with the spears in it has died. | DS-4 |
| ✔ | `draupnirSpear_explodesInTheCreatureThatCarriesIt` | A spear sticks in the creature it hits, goes along with it and explodes wherever the creature is then. | DS-9 DS-3 |
| ✔ | `draupnirSpear_everybodySeesSpearsInACreature` | Everybody nearby sees the spears that stick in a creature, also players who join or arrive later. After the detonation nobody sees them any more. | DS-9 |
| ✔ | `draupnirSpear_sticksInPlayers` | Spears stick in players just as well: everybody sees it, the hit player included, and they explode there. | DS-9 |
| ✔ | `draupnirSpear_isSeenWhenAShieldHasStoppedIt` | A spear that a Guardian Shield has stopped lies on the ground there, and whoever has thrown it sees it too. | DS-15 |
| ✔ | `draupnirSpear_stillExplodesAfterReloadingTheWorld` | Spears in the ground and in creatures are still there after the world was closed and opened again, and still explode. | DS-9 DS-3 |
| ✔ | `draupnirSpear_strikeMovesWielderCloser` | Every melee strike moves the wielder closer to the target. | DS-5 |
| ✔ | `draupnirSpear_strikesFasterThanHammerAndAxe` | The spear can strike again sooner than Mjolnir and the Leviathan Axe. | DS-6 |
| ✔ | `draupnirSpear_thrownCopyCannotBeCollected` | Nobody can collect thrown copies, not even the owner. They stay in the ground, ready to explode. | DS-7 |
| ✔ | `draupnirSpear_droppedSpearCannotBeStolen` | Nobody but the owner can pick up a spear that was dropped as an item. | DS-7 |

## Runic attacks

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `runicAttacks_damageOfTheLightOnes` | Every light runic attack does between 26 and 40 damage to one enemy without armor. All heavy ones do more, see the next test. | RU-3 |
| ✔ | `runicAttacks_damageOfTheHeavyOnes` | Every heavy runic attack does between 50 and 85 damage to one enemy without armor. | RU-3 |
| ✔ | `runicAttacks_lightOnesAgainstArmor` | Behind Thor's armor no light runic attack does more than 25 damage. All heavy ones do more, see the next test. | RU-3 |
| ✔ | `runicAttacks_heavyOnesAgainstArmor` | Behind Thor's armor every heavy runic attack still does more than 25 damage. | RU-3 |
| ✔ | `runicAttacks_sparePlayersAndTeammates` | Another player takes half the damage, a teammate and the owner none. | RU-7 |
| ✔ | `runicAttacks_wallsStopThem` | Runic attacks do not go through walls. | RU-7 |
| ✔ | `runicAttacks_lowWallsStopThem` | A wall that is only two blocks high stops them as well: nothing begins on top of it. | RU-7 |
| ✔ | `runicAttacks_restEachForItself` | A light and a heavy attack rest separately, and the server does not believe a client that ignores that. | RU-4 |
| ✔ | `runicAttacks_theWeaponRemembersThem` | The weapon remembers which attacks were put into it, and only takes its own. | RU-1 RU-2 |
| ✔ | `runicAttacks_switchingTheItemEndsThem` | Taking another item into the hand ends the attack at once. | RU-9 |
| ✔ | `runicAttacks_goingOnAtOnceLosesNothing` | Whoever goes on as soon as they are free does not lose the last blow, even if the server is a moment behind. | RU-5 |
| ✔ | `runicAttacks_restGoesOnWithoutThePlayer` | Neither leaving the server nor dying shortens the rest of an attack, and the player's game learns how long it still is. | RU-4 |
| ✔ | `runicAttacks_noShieldInBetween` | Nobody can raise a shield in the middle of a runic attack. | RU-5 |
| ✔ | `runicAttacks_frozenPlayersCanDoNothing` | Another player who is frozen solid can neither jump nor hit nor begin a runic attack. | RU-8 |
| ✔ | `runicAttacks_theBeamLastsAsLongAsTheButton` | The beam lasts as long as the button is held; let go early, it ends with the blast right away. | RU-10 |
| ✔ | `runicAttacks_theBeamStopsAtWhomItHits` | The beam stops at the first enemy it meets, also for the eye. Whoever stands behind is only hit once that one is dead. | RU-10 |
| ✔ | `runicAttacks_onlyEnemiesAheadStopTheBeam` | Neither a teammate in the way nor an enemy who presses against the player's back stops the beam. | RU-7 RU-10 |
| ✔ | `runicAttacks_crescentsOnlyGoAhead` | The crescents of the Strike of the Utgard reach everybody in front of the player and nobody behind. | RU-11 |
| ✔ | `runicAttacks_theAnvilFreezesAndThrows` | The first wave of Ivaldi's Anvil freezes a Draugr in the air, so that he neither walks nor hits; the second one throws him away from the player, also from right in front of them. An iron golem is too heavy to be frozen. | RU-8 RU-12 |
| ✔ | `runicAttacks_spikesOfIceExplode` | The ice grows from where the axe hits the ground. Whoever walks into its spikes makes one explode: a heart of damage and three seconds frozen solid. Never more than five seconds at once. They are gone after about eight seconds. | RU-12 RU-13 |
| ✔ | `runicAttacks_iceBreaksGrass` | The ice breaks grass, ferns and flowers where it grows, but neither crops nor saplings, and nothing beyond it. Whoever may not break blocks does not break them with ice either. | RU-24 |
| ✔ | `runicAttacks_iceFallsWithItsGround` | If the blocks under the ice are broken, it falls onto the ones below and breaks the grass there, and its spikes explode there under whoever steps on them. | RU-24 |
| ✔ | `runicAttacks_theBlizzardRagesAllAround` | The Breath of Thamur hurts everybody around, also behind the player, and its last gust throws them back. | RU-14 |
| ✔ | `runicAttacks_theChargeRunsSomebodyThrough` | The Huldra Charge takes the player to the first enemy in the way. The spear stays in them, short from the first moment, and the player is free at once. | RU-5 RU-15 RU-17 |
| ✔ | `runicAttacks_theDeadDropTheirSpears` | If a runic attack kills somebody, its spear stays in the body until that vanishes. Then it stands in the ground there and can still explode. | RU-17 |
| ✔ | `runicAttacks_allSpearsExplodeInTheDying` | If the first of several spears kills their victim, all the others explode in the dying body as well. None of them is left over. | RU-17 |
| ✔ | `runicAttacks_aShieldStopsTheCharge` | A raised shield stops the charge, and the spear with it. | RU-15 |
| ✔ | `runicAttacks_leaveEightSpearsAtMost` | Runic attacks leave eight spears at most. The oldest one makes room, but never one that was thrown. | RU-17 |
| ✔ | `runicAttacks_thrustsLeaveFourSpears` | The Thrust of a Thousand Soldiers leaves four spears in its victim, and throws them back with the last thrust. The spears do not fold when they appear. | RU-16 |
| ✔ | `runicAttacks_theAreaFollowsItsTarget` | The area of the Artillery locks on somebody in front, follows them until the first spear falls, and then stays. Eight spears stay standing and explode later; the player can still throw five. | RU-17 RU-18 |
| ✔ | `runicAttacks_nobodyFarAwayIsLockedOn` | Without anybody in reach the area is where the player looks, and nobody more than 12 blocks away is locked on. | RU-18 |
| ✔ | `runicAttacks_theAreaStaysBeforeWalls` | Whoever stands right in front of a wall does not get the area behind it. | RU-7 RU-18 |
| ✔ | `runicAttacks_theWhirlwindCarriesAndCanBeHitInto` | The whirlwind lifts a husk, carries it along and throws it out. An ordinary hit hurts it but does not free it. | RU-19 |
| ✔ | `runicAttacks_theWhirlwindCarriesPlayers` | The whirlwind carries another player along as well, close to its middle, and throws them out in the end. | RU-19 |
| ✔ | `runicAttacks_theChainPullsOutOfTheWhirlwind` | The chain of the Blades of Chaos pulls somebody out of the whirlwind. | RU-19 |
| ✔ | `runicAttacks_theCycloneHitsThreeTimes` | The Cyclone hits everybody around three times at most and once more with the last turn. | RU-20 |
| ✔ | `runicAttacks_theFlareBitesAndBursts` | The Helios Flare flies far, hits only the first one in its way, and explodes a moment later around it. | RU-21 |
| ✔ | `runicAttacks_meteorsOnlyFallAhead` | The meteors fall on whoever stands in front of the player, not behind. Behind, the blades hit twice: where they come down, and when they are torn out again. That also hits whoever is between them and the player, and throws all of them back. | RU-23 |
| ✔ | `runicAttacks_theCrushHitsAhead` | The Nemean Crush hurts everybody in front of the player, and its burning pieces come down around it. | RU-22 |
| ✔ | `runicAttacks_wallsStopTheThunder` | No runic attack of Mjölnir goes through walls. | RU-7 |
| ✔ | `runicAttacks_theStarFallsBeforeLowWalls` | Whoever looks at a low wall some blocks away gets the area in front of it, not on top of it, from where it would reach those behind. | RU-7 RU-28 |
| ✔ | `runicAttacks_theDrumStrikesFour` | Every blow of Thunder's Drum strikes up to four enemies in front of the player, the nearest ones, and nobody behind. | RU-25 |
| ✔ | `runicAttacks_theRiftRunsFarAndLeavesNothing` | The Rift of Thrúdheim strikes everybody in its way once, up to 22 blocks far, nobody beside it or farther away, and leaves the ground as it was. | RU-26 |
| ✔ | `runicAttacks_theHuntJumpsBetweenEnemies` | The Hunt of Mjölnir jumps between all enemies, five blows in all, and never strikes the same one twice in a row. The hammer itself stays in its slot. | RU-27 RU-31 |
| ✔ | `runicAttacks_theHuntStrikesThreeTimesAtMost` | Somebody who is alone is struck by three of the five blows of the Hunt. | RU-27 |
| ✔ | `runicAttacks_theStarFallsOnItsTarget` | The area of the Fallen Star follows somebody in front of the player until the hammer is on its way down. It falls there, and hurts those farther from the middle less. | RU-28 |
| ✔ | `runicAttacks_theClapHoldsAndEchoes` | Thunderclap holds everybody in front of the player for two and a half seconds and hurts them twice. Whoever is heavy is not held, and nobody behind the player is hit. | RU-8 RU-29 |
| ✔ | `runicAttacks_theStormRagesAllAround` | The Eye of the Storm strikes everybody around the player four times, and once more with the last blow, which throws them back. | RU-30 |
| ✔ | `runicAttacks_notWhileTheHammerCarriesThePlayer` | While Mjölnir carries its owner through the air there is no runic attack, but right after the landing. | RU-31 |
| ✔ | `runicAttacks_whoeverUsesOneStandsFirm` | In the middle of a runic attack a shockwave and an ordinary blow hardly move the player. Without one, after it and in the Hunt of Mjölnir they fly as far as always. | RU-32 |
| ✔ | `runicAttacks_thorStandsFirm` | Thor can be hit by runic attacks but neither lifted nor frozen. | RU-8 RU-19 |

## Guardian Shield

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `guardianShield_stopsAZombieInFront` | Behind the raised shield a player is safe from a zombie that keeps hitting from the front. | GS-1 |
| ✔ | `guardianShield_doesNotProtectTheBack` | The raised shield does not protect the back. | GS-1 |
| ✔ | `guardianShield_blocksArrowsAndExplosionsLikeAnyShield` | Arrows and creeper explosions from the front do no damage, exactly as with an ordinary shield. | GS-1 |
| ✔ | `guardianShield_stopsThrownMjolnir` | The Guardian Shield stops a thrown Mjölnir, an ordinary shield does not. | GS-1 |
| ✔ | `guardianShield_stopsThrownDraupnirSpear` | The Guardian Shield stops a thrown Draupnir spear, an ordinary shield does not. | GS-1 |
| ✔ | `guardianShield_stopsHarmingPotionsInFront` | A witch's potion of harming that breaks on the raised shield does no damage. | GS-2 |
| ✔ | `guardianShield_stopsEvokerFangsInFront` | The fangs of an evoker snapping right in front of the raised shield do no damage. | GS-2 |
| ✔ | `guardianShield_stopsSonicBoomInFront` | The sonic boom of a warden from the front does no damage. | GS-2 |
| ✔ | `guardianShield_stopsPoisonPotionsInFront` | The bad effects of a splash potion do not get through either: a poison potion that breaks on the shield does not poison. | GS-2 |
| ✔ | `guardianShield_parriesUntilTheMomentOfTheHit` | A shield raised at most 6 ticks before a hit parries it, even in the very moment of the hit: no damage, and the attacker is hurt and stunned (slowness, weakness and nausea). Raised earlier than that it only blocks: no damage, but nothing happens to the attacker. | GS-3 GS-5 |
| ✔ | `guardianShield_quickClickingIsNoEndlessParry` | A shield raised again before it could fold only blocks. Once it was folded, or if a blow has forced it down, it parries again. | GS-5 |
| ✔ | `guardianShield_parriesRightAfterARespawn` | Whoever died with the shield raised parries with the first raise of the new life already. | GS-3 |
| ✔ | `guardianShield_parriesPlayersAndDeadlyBlows` | A sword hit of another player is parried too, and even a blow that would kill does no damage. | GS-3 |
| ✔ | `guardianShield_parriesOnlyFromTheFront` | An attack from behind cannot be parried: it hurts the player and does nothing to the attacker. | GS-4 |
| ✔ | `guardianShield_parriesMagic` | Magic can be parried too: raised just before evoker fangs bite, the shield saves the player and strikes back at an evoker close by. | GS-2 GS-3 |
| ✔ | `guardianShield_parryDoesNotReachFarArchers` | Parrying an arrow protects the player, but only an archer close by feels the parry. One far away is left alone. | GS-10 |
| ✔ | `guardianShield_isLoweredByAParryAndReadyAgain` | After a parry the shield goes down by itself, and can be raised again right away, even for a second parry. A normal block does not lower it. | GS-7 |
| ✔ | `guardianShield_everybodySeesAParry` | A parry is shown to the player and to everybody who can see them, once, also a parry of magic or of two hits at once. A hit that is only blocked is not. | GS-12 |
| ✔ | `guardianShield_everybodySeesABrokenGuard` | Everybody who sees the player is told once that an axe has broken their guard. Nobody is told that about an ordinary hit, a parry or an ordinary shield. | GS-14 |
| ✔ | `guardianShield_isStruckThrough` | Attacks that go through every shield break the guard too: one from the front pushes the shield back, lightning beats it down. One from behind only lowers it. | GS-14 |
| ✔ | `guardianShield_protectsFromTheClickOn` | The Guardian Shield protects from the moment of the right-click, an ordinary shield only after a few ticks. | GS-8 |
| ✔ | `guardianShield_absorbsFallsWhenLookingDown` | Falling with the raised shield does no damage while looking down, no matter how high. Looking ahead, or without the shield, the fall hurts as always. | GS-6 |
| ✔ | `offhandShield_protectsNextToARelicWeapon` | With Mjölnir, the Leviathan Axe or the Draupnir Spear in the main hand, both an ordinary shield and the Guardian Shield in the off hand can be raised and protect. | GS-9 |
| ✔ | `offhandShield_absorbsFallsNextToAxeAndSpear` | The Guardian Shield in the off hand also absorbs a fall while the main hand holds the Leviathan Axe or the spear. | GS-6 GS-9 |
| ✔ | `offhandShield_absorbsFallsNextToMjolnir` | The Guardian Shield in the off hand also absorbs a fall while the main hand holds Mjölnir. | GS-6 GS-9 |

## Heimdall's Gauntlet

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `heimdallGauntlet_gives15SecondsOfProtectionAndSpeed` | Right-clicking with the gauntlet gives Bifrost Protection and Speed for 15 seconds, and the wearer really is faster. | HG-1 |
| ✔ | `heimdallGauntlet_hasACooldownOfOneMinute` | After using it, the gauntlet cannot be used again for one minute (1200 ticks). | HG-2 |
| ✔ | `heimdallGauntlet_needsLongerInTheOffHand` | Used from the off hand, the gauntlet needs ten seconds longer until it works again. A hidden rule against overusing it. | HG-7 |
| ✔ | `heimdallGauntlet_dodgesAHuntingZombie` | A hunting zombie cannot hurt the wearer; every hit is dodged by jumping aside. Without the protection it does hurt. | HG-3 |
| ✔ | `heimdallGauntlet_dodgesSwordHits` | Sword hits of another player are dodged as well: no damage, and the wearer stands somewhere else. | HG-3 |
| ✔ | `heimdallGauntlet_dodgesMagicAndExplosions` | The magic of an evoker and the explosion of a creeper do not hurt the wearer either. | HG-3 |
| ✔ | `heimdallGauntlet_dodgesThrownHammerAndAxe` | Another player's thrown Mjölnir (with its lightning) and Leviathan Axe do not hurt the wearer. | HG-3 |
| ✔ | `heimdallGauntlet_dodgesMjolnirsLightning` | The lightning that another player's Mjölnir calls down does not hurt the wearer and does not set them on fire. Lightning that nobody called, and Thor's, still does. | HG-3 HG-8 |
| ✔ | `heimdallGauntlet_doesNotStopDraupnirSpears` | The Draupnir Spear gets through: it hurts the wearer when thrown and in the hand. It was made to beat Heimdall. | HG-8 |
| ✔ | `heimdallGauntlet_doesNotStopThor` | Thor cannot be dodged: his hammer strike hurts the wearer. | HG-8 |
| ✔ | `heimdallGauntlet_letsProjectilesFlyOn` | Projectiles the wearer dodges fly on and hit whoever stands behind. | HG-4 |
| ✔ | `heimdallGauntlet_dodgesWhatTheMiniBossesThrow` | What the mini bosses throw is dodged as well: the ice missiles of the Frost Ancient, the ball of lightning of the Dreki, and the wave of fire of the Hateful. | HG-3 |
| ✔ | `heimdallGauntlet_doesNotFreeFromTheJawsOfTheDreki` | Whoever switches the gauntlet on in the jaws of the Dreki is not hurt any more, but does not get out by that. | HG-3 HG-10 |
| ✔ | `heimdallGauntlet_neverDodgesIntoWalls` | A dodge between walls and pillars or below a low ceiling never ends inside a block. | HG-5 |
| ✔ | `heimdallGauntlet_neverDodgesIntoAnAbyss` | Dodging on a one block wide pillar or on a small platform high above the ground never makes the wearer fall. | HG-5 |
| ✔ | `heimdallGauntlet_neverDodgesIntoDeepLava` | Dodging next to a deep lake of lava never ends in the lava. | HG-3 HG-5 |
| ✔ | `heimdallGauntlet_neverDodgesIntoShallowLava` | Dodging next to a shallow puddle of lava never ends in the lava either. | HG-3 HG-5 |
| ✔ | `heimdallGauntlet_neverDodgesIntoLavaInAJump` | Whoever is hit in the middle of a jump next to lava does not come down in it. | HG-3 HG-5 |
| ✔ | `heimdallGauntlet_stopsProtectingAfter15Seconds` | Once the 15 seconds are over, attacks hurt again. | HG-6 |
| ✔ | `heimdallGauntlet_neverTurnsTheView` | A dodge never turns the wearer's view. They go on looking where they want, also while the message about it is on its way. | HG-9 |
| ✔ | `heimdallGauntlet_dodgesToWhereTheWearerWalks` | Whoever walks dodges to where they are walking, also past an attacker who stands in the way. | HG-10 |
| ✔ | `heimdallGauntlet_dodgesStraightAsideWhenStanding` | Whoever stands dodges straight aside from the blow, now to the left and now to the right. | HG-10 |
| ✔ | `heimdallGauntlet_neverDodgesThroughWalls` | A dodge never leads through a wall, not even a thin or a low one with room behind it. On slabs below a low ceiling the wearer dodges as well as anywhere else, and stays on the ground. | HG-10 HG-5 |
| ✔ | `heimdallGauntlet_neverDodgesOverWallsInAJump` | Whoever is hit in the middle of a jump does not dodge over a fence or a wall that they could not jump over. | HG-10 |
| ✔ | `heimdallGauntlet_neverDodgesThroughTheAttacker` | A dodge never leads through the attacker, not even if they touch the wearer already, and not right up to them either: whoever walks at them slips past. | HG-10 |
| ✔ | `heimdallGauntlet_neverDodgesIntoAHole` | A dodge never ends over a hole whose open trapdoor is no ground to stand on. | HG-5 |
| ✔ | `heimdallGauntlet_makesNoPotionBubbles` | The protection and the speed make no potion bubbles, but their pictures are shown in the corner of the screen. | HG-11 |
| ✔ | `heimdallGauntlet_everybodySeesProtectionAndDodges` | Everybody nearby is told when the protection begins and ends, and about every dodge before the wearer is somewhere else. | HG-12 |
| ✔ | `heimdallGauntlet_showsItsCooldownInAnotherWorld` | In another world the wearer's game still knows how long the gauntlet has to rest. | HG-13 |

## Motosignir

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `motosignir_hurtsAndStunsEverythingWithin10Blocks` | The wave hurts and stuns (slowness, weakness, nausea) every creature within 10 blocks, in every direction, also in the air and behind the user, and lets players stagger. Nobody further away notices anything. | MO-1 |
| ✔ | `motosignir_playersStaggerLessAndLess` | A player whom the wave reaches staggers for 5 seconds: slowest at once, and faster again bit by bit, without nausea or the slowness of a potion. At first they cannot sprint. Creatures are stunned for one second as before. | MO-13 |
| ✔ | `motosignir_anotherStrikeStaggersAnew` | Another strike lets a player stagger anew, from the beginning. Two do not add up, and the end of the first one does not end the second. | MO-13 |
| ✔ | `motosignir_staggerNeverStays` | Whoever dies or goes to another world while they stagger is as fast as ever at once. | MO-13 |
| ✔ | `motosignir_guardianShieldKeepsFromStaggering` | Whoever holds the Guardian Shield against the wave, just in time for a parry or long before, does not stagger. With their back to it they do. | MO-14 |
| ✔ | `motosignir_reaches10BlocksDiagonallyToo` | "Within a 10 block radius" also counts diagonally: whoever stands further away than 10 blocks is safe there too. | MO-1 |
| ✔ | `motosignir_hurtsCloserEnemiesMore` | The closer the enemy, the greater the damage. | MO-2 |
| ✔ | `motosignir_takes2To4HeartsThroughTheBestArmour` | From close by, the wave takes 2 to 4 of the 10 hearts from a player in full netherite armour with Protection IV. | MO-12 |
| ✔ | `motosignir_pushesEnemiesAway` | Enemies are knocked back, straight away from the user, and further than by an ordinary hit. | MO-3 |
| ✔ | `motosignir_doesNotAffectItsUser` | The user feels nothing of the own wave: no damage, no effects, no push. | MO-4 |
| ✔ | `motosignir_hasACooldownOf200Ticks` | After use, Motosignir cannot be used again for 200 ticks (ten seconds). | MO-5 |
| ✔ | `motosignir_needsLongerInTheOffHand` | Used from the off hand, Motosignir needs twice as long until it works again. A hidden rule against overusing it. | MO-6 |
| ✔ | `motosignir_doesNothingWhileSneaking` | Motosignir stays silent while its user is sneaking, and their arm still. | MO-7 |
| ✔ | `motosignir_hurtsWhenTheWaveArrives` | The fork is struck a quarter of a second after the click. Its wave starts there and then, and hurts everybody at the moment it reaches them. | MO-8 |
| ✔ | `motosignir_everybodySeesStrikeAndStun` | Everybody nearby sees the strike and the wave, just as far as it reaches, and who is stunned for how long. | MO-9 |
| ✔ | `motosignir_strikeCountsNotWhatFollows` | Whatever the user does after the click, damage and push come from the strike: neither a better weapon in the hand nor running after the wave helps. | MO-2 MO-8 |
| ✔ | `motosignir_deadUsersDoNotStrike` | A user who dies between the click and the strike does not strike the fork any more. | MO-8 |

## Yggdrasil Branch

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `yggdrasilBranch_makesAndRemovesAllies` | A right-click with the branch makes a creature an ally, the next one ends that. The chat tells the player both times, with the creature's name. | YB-1 |
| ✔ | `yggdrasilBranch_alliesAreSafeFromMjolnir` | Mjölnir flies through an ally without hurting it, on the way out and on the way back. | YB-2 |
| ✔ | `yggdrasilBranch_alliesAreSafeFromMjolnirsStrike` | The strike and the lightning around the place where Mjölnir lands do not hurt an ally. | YB-2 |
| ✔ | `yggdrasilBranch_weaponsDoNotSetAlliesOnFire` | The owner's hammer and its lightning do not set allies on fire. A fire that burns on the ground is a different matter: whoever steps into it burns, allies as well. | YB-6 |
| ✔ | `yggdrasilBranch_alliesAreSafeFromTheDive` | Diving down with Mjölnir does not hurt an ally beside the landing spot. | YB-2 |
| ✔ | `yggdrasilBranch_alliesAreSafeFromTheThrownAxe` | The thrown Leviathan Axe does not hurt an ally, neither by the hit nor by the frost afterwards. | YB-2 |
| ✔ | `yggdrasilBranch_alliesAreSafeFromDraupnirSpears` | Neither a thrown Draupnir spear nor its explosion hurts an ally. | YB-2 |
| ✔ | `yggdrasilBranch_alliesAreSafeFromMotosignir` | The wave of Motosignir does not hurt an ally. | YB-2 |
| ✔ | `yggdrasilBranch_playersCanBeAllies` | Another player can be an ally too. | YB-1 YB-2 |
| ✔ | `yggdrasilBranch_meleeStillHurtsAllies` | Hitting an ally with the left mouse button hurts as always. | YB-3 |
| ✔ | `yggdrasilBranch_meleeStillHurtsAlliesAfterAFlight` | Hitting an ally with Mjölnir hurts as always, also right after a flight that ended in water. | YB-3 |
| ✔ | `yggdrasilBranch_doesNotStopOtherPlayersRelics` | Only the owner's own relics spare the ally. Mjölnir thrown by somebody else hurts it. | YB-5 |
| ✔ | `yggdrasilBranch_bondSurvivesDeath` | The owner's death does not end the bond. | YB-4 |
| ✔ | `yggdrasilBranch_bondSurvivesTheEnd` | Coming back from the End does not end the bond. | YB-4 |
| ✔ | `yggdrasilBranch_bondSurvivesReconnecting` | Leaving and joining the server again does not end the bond. | YB-4 |
| ✔ | `yggdrasilBranch_alliedPlayerStaysAnAlly` | An allied player who dies or reconnects is still an ally afterwards. | YB-4 |

## Thor: arrival, music and end

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `thor_comesWhenMeadIsUsedOnTheGround` | Right-clicking the ground with Divine Mead brings Thor, and the mead is gone. | TH-1 |
| ✔ | `thor_staysAwayOnPeaceful` | On Peaceful Thor does not come. The player is told that something keeps him away, and keeps the mead. | TH-2 |
| ✔ | `thorArrival_bringsThunderstorm` | Thor's arrival brings a thunderstorm with lightning strikes. | TH-3 |
| ✔ | `thorArrival_fillsBossBar` | While Thor arrives, his boss bar fills evenly from 0 to 100 %. That takes about 27 seconds. | TH-3 |
| ✔ | `thorArrival_makesHimInvulnerableAndHarmless` | While he arrives, Thor cannot be hurt and hurts nobody. | TH-3 |
| ✔ | `thorArrival_endsWithShockwaveAndFight` | Thor lands with a shockwave that hurts everybody around him and throws them back; then he starts to fight. | TH-4 |
| ✔ | `thorArrival_fallsLandsAndGetsUp` | Thor falls out of the sky with the hammer raised, lands exactly when his bar is full, stays down on one knee for a moment and only starts to fight when he has got up. | TH-30 |
| ✔ | `thorArrival_fallGoesOnAfterReload` | The same for a Thor who is saved and loaded in the middle of his fall. | TH-30 |
| ✔ | `thorArrival_continuesAfterReload` | Leaving the area (or the game) while Thor arrives does not start his arrival all over again: it goes on where it was. | TH-18 |
| ✔ | `thorDeath_endsBossBarMusicAndStorm` | When Thor is beaten, his boss bar disappears and the fight music stops at once. The storm goes with him. | TH-16 |
| ✔ | `thor_musicAndBossBarReachEverybodyNearby` | Everybody near Thor hears the fight music and sees his boss bar, also those who come later. Far away nobody is bothered. | TH-20 |
| ✔ | `thor_musicIsNotReplayedBeforeItsEnd` | Whoever hears the music from his arrival on hears it to its end. Only then it goes on, and again when that is over. | TH-20 |
| ✔ | `thor_musicDoesNotFollowThoseWhoAreAway` | Whoever is away from Thor when the music comes to its end is not told to play anything there. When they come back it goes on. After a journey through another dimension, where every game falls silent, it starts again at once. | TH-20 |
| ✔ | `thor_musicOfTwoFightsDoesNotMix` | Of two Thors at once one hears only one music. When the one it belongs to is beaten, that of the other begins. Somebody who is on the death screen in that moment does not go on hearing it. | TH-16, TH-20 |
| ✔ | `thor_musicOfAnotherThorStopsAsWell` | Whoever runs away from one Thor and beats another one hears no music any more, although it was still that of the first. | TH-16 |
| ✔ | `thor_musicAndBossBarAreBackAfterReconnect` | A player who leaves the game during the fight and joins again sees Thor's boss bar and hears the music again. | TH-20 |
| ✔ | `thor_has600HealthAndNeverDespawns` | Thor has 600 health and never vanishes by himself: not when all players are far away, not on Peaceful. | TH-19 |

## Thor: the fight

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `thor_usesAllHisAttacks` | Thor has nine attacks and uses all of them: three with the hammer (from the left, from the right, both in a row), kick, thunder clap, thunder quake, hammer throw, shockwave and lightning. | TH-5 |
| ✔ | `thorHammer_strikesTwiceInARow` | One of his hammer attacks is two blows in a row, and both hurt. | TH-5 |
| ✔ | `thorKick_throwsFurtherThanHammer` | The kick sends its victim flying about 5.5 blocks, clearly further than a hammer strike (about 3 blocks). | TH-6 |
| ✔ | `thorClapAndQuake_hitEverythingWithinReach` | Clap and quake hurt every creature within reach, on all sides of Thor: 6 blocks for the clap, 8 for the quake. The quake hits harder. Neither calls lightning from the sky. | TH-7 |
| ✔ | `thorClapAndQuake_areWeakerAtTheEdge` | Clap and quake hurt most right next to Thor (27 and 37 damage), and 70 % of that at the edge of their reach. | TH-7 |
| ✔ | `thorBlows_throwBackThroughShieldWithoutDamage` | A raised shield prevents all damage of Thor's blows, but the player is thrown back anyway. | TH-8 |
| ✔ | `thorBlows_lowerBlockingShieldWithoutCooldown` | A blocked hammer strike, kick or clap forces the shield down, but it can be raised again at once. | TH-9 |
| ✔ | `thorBlows_pushTheShieldWhereTheyGo` | Thor's blows break the guard of a Guardian Shield, and push it where his weapon goes: his hammer to the left or to the right, everything else straight back. | GS-14 TH-9 |
| ✔ | `thorQuake_disablesBlockingShieldForFiveSeconds` | Who blocks the ground slam (quake) cannot use the shield for five seconds. | TH-9 |
| ✔ | `thorBlows_parryHalvesThrow` | Parrying with the Guardian Shield halves the throw, costs no health, and the shield is ready again at once, even after the ground slam. | TH-10 |
| ✔ | `thorAttacks_beginWithTheirWholeSound` | Hammer throw, shockwave and lightning each begin with a sound of their own, which always plays at the same speed. No other of his sounds plays over it. They are heard far away as well, because he uses these attacks from afar. | TH-27 |
| ✔ | `thorVoice_isHeardFarAway` | What Thor says is also heard far away in the fight. | TH-31 |
| ✔ | `thorShockwave_goesThroughEveryShield` | The shockwave costs much health and throws its victim far away. No shield helps against it, not even a parry with the Guardian Shield. | TH-22 |
| ✔ | `thorShockwave_followsTheTerrain` | The shockwave runs up and down over the terrain, one block at a time, and over ditches. Whoever steps aside is not hit. | TH-22, TH-23 |
| ✔ | `thorShockwave_crossesDitchesAtAnyAngle` | A wave of lightning crosses a ditch at any angle, as long as its way over it is not longer than two and a half blocks. | TH-22 |
| ✔ | `thorShockwave_breaksWalls` | At a wall the shockwave bursts and breaks a hole into it, but not when the game rule mobGriefing is off. It never gets to the other side. | TH-23, TH-12 |
| ✔ | `thorLightning_isForFarEnemies` | Thor uses his lightning attack against enemies who are far away, like the hammer throw and the shockwave, and never against somebody close to him. | TH-24 |
| ✔ | `thorDeath_endsHisLightning` | When Thor is beaten in the middle of his lightning attack, no more lightning strikes, the red circles are gone, and the sound of the attack stops. | TH-29 |
| ✔ | `thorLightning_blocksThePlayersWay` | In his lightning attack Thor puts four red circles on the ground, one after the other, and lightning strikes them one at a time. Each lies where a walking player will be if they just walk on, and can be seen for at least 13 ticks before lightning strikes it. | TH-24 |
| ✔ | `thorLightning_holdsItsVictim` | Whoever stands still gets the red circles right below their feet. Whoever is struck cannot move for one and a half seconds, so the next circle strikes them again, but only with a third of the damage. A shield does not help, and somebody beside the circle is unhurt. | TH-24 |
| ✔ | `thorLightning_circlesLieOnTopOfSnow` | The red circles lie on top of whatever covers the ground, above all of snow, so everybody can see them. Their lightning strikes there as well. Snow on a step does not stop the shockwave. | TH-24, TH-23 |
| ✔ | `thorHammer_hangsOnHisBeltUntilHeNeedsIt` | Mjölnir hangs on Thor's belt and is only in his hand when he fights with it. When he has thrown it, it is in neither place. | TH-25 |
| ✔ | `thor_fightsWithoutHammerWhileItFlies` | While his hammer is flying, Thor does not use any attack that needs it: he kicks, claps and smashes the ground with his fists. | TH-25 |
| ✔ | `thor_sendsShockwaveAfterCatchingHisHammer` | When Thor has caught his hammer after a throw and the enemy is still far away, he mostly sends a shockwave next. | TH-26 |
| ✔ | `thorHammer_returnsAndIsThrownAgain` | Thor's thrown hammer hits far targets and comes back to him, and he can throw it again and again. | TH-11 |
| ✔ | `thorHammer_comesBackIntoHisLeftHand` | Thor is left-handed: his hammer comes back in a curve on his left side, right into his left hand. | TH-28 |
| ✔ | `thorHammer_doesNotBounceOff` | Thor's hammer does not bounce off like a player's: at a wall as well it turns back to him at once. | MJ-31 TH-11 |
| ✔ | `thorHammer_cannotBeTaken` | Nobody can take Thor's hammer: not by touching it, not by calling it, not even in creative mode. | TH-11 |
| ✔ | `thorHammer_cannotBeTakenAfterHisDeath` | Nobody gets Thor's hammer either when he is beaten while it is flying. | TH-11 |
| ✔ | `thorHammer_respectsMobGriefing` | Thor's hammer smashes blocks on its way back, but not when the game rule mobGriefing is off. | TH-12 |
| ✔ | `thor_followsPlayerOutOfSight` | Thor does not lose interest in a living player he fights, also when he cannot see the player for a long time. | TH-13 |
| ✔ | `thor_ignoresCreativePlayersAndSpectators` | Thor leaves creative players and spectators alone from the start. | TH-14 |
| ✔ | `thor_leavesDeadPlayerAlone` | Thor lets go of a player who has died and turns to the next enemy. | TH-14 |
| ✔ | `thor_leavesNewSpectatorAlone` | Thor lets go of a player who became a spectator and turns to the next enemy. | TH-14 |
| ✔ | `thor_leavesNewCreativePlayerAlone` | Thor lets go of a player who changed to creative mode and turns to the next enemy. | TH-14 |
| ✔ | `thor_leavesPlayerInOtherDimensionAlone` | Thor lets go of a player who left through a portal and turns to the next enemy. | TH-14 |
| ✔ | `thor_isNotHurtByFireOrLightning` | Neither fire (lava) nor lightning hurts the God of Thunder. | TH-17 |
| ✔ | `thorDeath_dropsSteelAndExperience` | Killed by a player, Thor drops Perfect Asgardian Steel Ingots and gives 2000 experience. | TH-15 |
| ✔ | `thorDeath_byThrownMjolnirGivesSameReward` | The reward is the same when a thrown Mjölnir deals the last blow. | TH-15 |
| ✔ | `thorDeath_grantsGodKiller` | Beating Thor grants the advancement "God-Killer". | TH-21 |
| ✔ | `thor_keepsWoundsAndHammerAfterReload` | Thor survives being unloaded in the middle of a fight, even while his hammer is flying: he keeps his wounds, gets the hammer back and throws it again. | TH-18 |

## Mini bosses: what they share

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `miniBoss_introducesItselfFirst` | A mini boss introduces itself first: it cannot be hurt and does not attack. Then it can be hurt, and it attacks a player it sees. | MB-2, MB-3 |
| ✔ | `miniBoss_walksAsFastAsItsFeet` | It walks as fast as its feet do in the animation. | MB-11 |
| ✔ | `miniBoss_isTooHeavyToPull` | It is too heavy to be pulled or frozen solid, whatever its health is set to. The Frost Ancient is a creature of ice as well. | MB-12 |
| ✔ | `miniBossLeap_isInStepOnAScreen` | A leap carries a mini boss ahead in step with its animation, also on the screen of a player, and it ends where the server has it. | MB-13 |
| ✔ | `miniBossWay_isGoneOnceAfterAStutter` | After a stutter of the game a boss still goes its whole way from where it stood, once, and is neither suddenly halfway nor farther than on the server. | MB-13 |
| ✔ | `miniBossLeap_climbsAStepOnAScreen` | When a boss that can climb a whole block leaps up a step, it climbs it on the screen of a player at the same time. | MB-13 |
| ✔ | `miniBossLeap_followsALateTurnOnAScreen` | When it still turns shortly before it leaps, it leaps the right way on the screen of a player as well. | MB-13 |
| ✔ | `miniBossLeap_canBeBrokenOffOnAScreen` | When it staggers in the middle of a leap, it stops on the screen of a player where it stops on the server. | MB-13 |
| ✔ | `miniBoss_strikesTheWayItStands` | A mini boss that stands and turns after its enemy strikes the way one sees it standing. | MB-5 |
| ✔ | `miniBoss_isNotShovedNorCarriedOff` | Nobody who runs into it shoves it aside, and no cart carries it off. Two of them do not stay in one another. | MB-11, MB-12 |
| ✔ | `miniBoss_doesNotStaggerOutOfItsDeath` | A stagger that comes after its death does not bring it back. | MB-8 |
| ✔ | `miniBoss_comesOutOfItsEgg` | Each of them comes out of its spawn egg. | MB-1 |
| ✔ | `miniBoss_followsItsSettings` | Health, armor, knockback resistance and sight are those of the settings. | MB-10, HA-1, TR-1, FA-1, DK-1 |
| ✔ | `miniBossMove_isNotInterruptedByAStroll` | In the middle of a move it does not walk off, even if it has no enemy any more. | MB-3 |
| ✔ | `miniBosses_canFightOneAnother` | Mini bosses can hurt one another and get angry then. Whoever nothing pushes back is not thrown by another one either. | MB-14, TR-1 |
| ✔ | `miniBossKilledByAnother_leavesNothing` | Whoever was killed by another mini boss leaves nothing behind, neither things nor experience, even if a player had struck them before. | MB-14 |
| ✔ | `miniBossBar_hasTheColorOfItsBoss` | Each kind has its own colour, for its bar and for its name: the Hateful red, the Traveller green, the Frost Ancient blue and the Dreki yellow. | MB-15 |
| ✔ | `miniBoss_hasItsOwnMusic` | Each kind has its own fight music, and an ending for its death. So have Sigrun and King Hrolf. | MB-18 |
| ✔ | `miniBossBar_showsNameAndNoDead` | One that is loaded again in the middle of its death shows no boss bar any more. A name tag changes the name on the bar at once. | MB-2, MB-9 |
| ✔ | `miniBossMove_goesOnAfterAPause` | When it was too far away from every player to be simulated for a while, its animation goes on where the move goes on. | MB-3 |
| ✔ | `miniBossBlow_throwsAlongTheWeapon` | A blow throws its victim along the way of the weapon, not simply away from the boss. A burst throws away from its middle. | MB-5 |
| ✔ | `miniBossBlow_reachesOnlyWhatItPasses` | A swing reaches only whom it passes, and nobody behind a wall. | MB-7 |
| ✔ | `miniBossBlow_redOnesGoThroughShields` | A shield stops an ordinary blow, but not a red one. | MB-6 |
| ✔ | `miniBossBlow_pushesAShieldWhereItGoes` | The blows that force a shield down break the guard of a Guardian Shield and push it where the weapon goes: the Hateful's first cleave to her right, the sword of the Traveller and the arm of the Frost Ancient down, and the Dreki's bite straight back. | GS-14, HA-4, TR-4, FA-9, DK-4 |
| ✔ | `miniBossBlow_pushesShieldsAllAround` | A swing pushes every shield it meets the way the weapon goes there, wherever around the boss somebody stands. Whoever turns their back to it lowers the shield, but nothing is shown. | GS-14 |
| ✔ | `miniBoss_keepsItsWoundsAfterReload` | It keeps its wounds when it is loaded again, and does not introduce itself a second time. | MB-9 |
| ✔ | `miniBossStreak_beginsAndBreaks` | A mini boss uses its streaks by itself. When its enemy gets away in the middle of one, or when it staggers, the rest of the streak does not come. | MB-16, MB-17 |
| ✔ | `miniBossStreak_givesWay` | What is more important comes before the rest of a streak: the Hateful's roar, the Dreki's first storm and the Frost Ancient's answer to somebody who stays close. The streaks for a badly hurt boss are only for that one. After a streak it rests longer. | MB-16, HA-10, HA-15, DK-10, DK-14, FA-13 |
| ✔ | `miniBoss_isBroughtDownByAParry` | Whoever parries the last blow of an attack with the Guardian Shield brings the boss down. It lies there for a moment and gets up sooner than when it is badly hurt. | MB-20 |
| ✔ | `miniBoss_goesOnAfterAnEarlierParry` | Whoever parries any other blow is only safe from that one: the boss is hurt a little, but neither falls nor is pushed or stunned, and goes on with its attack and its streak. | MB-20 |
| ✔ | `miniBoss_fallsIfNothingFollowsOnAParry` | If the next attack of a streak does not come after a parry, because its enemy still stands too close for it, that was the last blow after all, and the boss falls as soon as this is clear. | MB-20 |
| ✔ | `miniBoss_fallsByTheLastBlowOfItsStreak` | The last blow of a streak is the one whose parry brings the boss down. | MB-20, DK-4 |
| ✔ | `miniBoss_isBroughtDownByARunicAttack` | The first blow of a runic attack brings a mini boss down, whatever it is doing, and its further blows keep it there. So nobody is thrown out of a runic attack that has struck. | MB-21 |
| ✔ | `miniBoss_fallsBackWhileItGetsUp` | A mini boss that is struck by a runic attack while it is just getting up falls back. What that attack leaves behind does not bring it down again much later. | MB-21 |
| ✔ | `miniBoss_fallsOnlyOnceInAWhile` | What has brought a boss down does so again only after a while, and shortly after it is up again nothing does. Another runic attack does not keep it down while it lies there. | MB-23 |
| ✔ | `miniBoss_goesOnAfterAParryTooSoon` | A parry that cannot bring the boss down stops the blow and hurts the boss all the same, but neither pushes nor stuns it. | MB-23, MB-20 |
| ✔ | `miniBoss_standsOnItsLegs` | Every boss stands on its own legs: each of them looks after the feet that its model has. | MB-24 |
| ✔ | `miniBossChange_cannotBeStopped` | When a boss is so badly hurt that it changes, nothing stops that: no parry and no runic attack brings it down in the middle of it. Afterwards they do again. | MB-22 |
| ✔ | `miniBossChange_goesOnAfterAReload` | The first storm of a Dreki cannot be stopped either when it was saved and loaded in the middle of it. | MB-22, MB-9 |
| ✔ | `miniBossDeath_dropsSteelAndHacksilver` | Killed by a player it dies with its own movement, drops steel, Hacksilver and experience, and is gone when that is over and it has dissolved. | MB-8 |

## Several players against one boss

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `severalPlayers_hatefulAttacksBoth` | Every boss attacks both of two players who stand on either side of it, and not one of them after the other in a fixed order. | CO-1, CO-7 |
| ✔ | `severalPlayers_travellerAttacksBoth` | The same for the Traveller. | CO-1 |
| ✔ | `severalPlayers_frostAncientAttacksBoth` | The same for the Frost Ancient. | CO-1 |
| ✔ | `severalPlayers_drekiAttacksBoth` | The same for the Dreki. | CO-1 |
| ✔ | `severalPlayers_sigrunAttacksBoth` | The same for Sigrun. | CO-1 |
| ✔ | `severalPlayers_hrolfAttacksBoth` | The same for King Hrolf. | CO-1 |
| ✔ | `severalPlayers_thorAttacksBoth` | The same for Thor. | CO-7 |
| ✔ | `severalPlayers_theNearestOneComesFirstButNotAlways` | Whoever is far closer gets most of the attacks, but not all of them. When the other one comes as close, both get about as many. Whoever hurts it more becomes more likely. | CO-1, CO-2 |
| ✔ | `severalPlayers_likeAttacksThatReachBoth` | An attack that reaches two players is three times as likely as with one, but only if it really reaches both. | CO-3 |
| ✔ | `severalPlayers_attacksAreSharedOut` | Attacks that strike at several places or throw several things go for everybody in turn: nobody can stand aside and wait until the other one has got out of all of them. | CO-4 |
| ✔ | `severalPlayers_aStreakGoesOnWithSomebodyElse` | If the one a streak was meant for gets away, its next attack goes for somebody else whom it reaches. | CO-5 |
| ✔ | `severalPlayers_sigrunIsNotHuggedInPeace` | Nobody is safe right beside Sigrun because she goes for somebody else. | CO-6, SG-18 |
| ✔ | `severalPlayers_frostAncientAnswersWhoeverIsClose` | Nobody is safe at the Frost Ancient's back because he goes for somebody else. | CO-6, FA-5 |
| ✔ | `severalPlayers_thorLikesToHitBoth` | Thor claps and strikes the ground much more often when that reaches two players. | CO-3, CO-7 |
| ✔ | `severalPlayers_nothingIsWastedOnWhoeverHasLeft` | If one of them leaves in the middle of an attack for several, the others get what was left for them. | CO-4 |
| ✔ | `severalPlayers_sigrunComesDownWhereTheCircleIs` | Sigrun does not plunge from one to the other if they stand too far apart: she would come down between them. | CO-4, SG-5 |
| ✔ | `severalPlayers_whoeverIsGoneIsForgotten` | Whoever leaves the game, goes over to creative mode or dies is forgotten, and the fight goes on with the others at once. | CO-1 |

## The Hateful

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `hatefulFlurry_strikesThreeTimes` | The three blows of the flurry land when the axes do, 8 damage each, and set their victim on fire. The first two throw a little to her left. She follows up to two blocks. | HA-2, MB-3, MB-5 |
| ✔ | `hatefulFlurry_endsWithAParryOfTheLastBlow` | Whoever parries the first two blows of the flurry is safe from them, and she goes on. The parry of the third one staggers her. A shield that only blocks stops all three as well. | HA-2, HA-3 |
| ✔ | `hatefulCleave_throwsToHerRightAndLowersShields` | The first cleave throws to her right, both together do 24 damage, and she covers up to two blocks. A shield is pushed down by the first one. | HA-4, MB-5 |
| ✔ | `hateful_strikesWhoeverIsClose` | Nobody is safe right in front of her or beside her: every blow of flurry, cleave and slam strikes whoever is that close, and she does not walk through them. Behind her back they do not reach. | HA-14, HA-2, HA-4, HA-5 |
| ✔ | `hateful_turnsAfterWhoeverWalksAside` | Walking round her does not help against flurry, cleave and slam: she turns after her enemy until right before each blow. Whoever runs escapes. | HA-13 |
| ✔ | `hateful_turnsTheSameWayOnAScreen` | While she turns after somebody in the middle of her lunges, she goes the same way on the screen of a player as on the server. | HA-13, MB-13 |
| ✔ | `hatefulSlam_sendsALineOfFire` | The slam strikes whoever stands right in front of her, and a line of fire runs 9 blocks away from there. It strikes everybody once, goes through shields, and leaves alone whoever is behind its end or has stepped aside. | HA-5, HA-7, MB-6 |
| ✔ | `hatefulSlam_leavesBurningGround` | Behind the line the ground burns on for two seconds and hurts whoever steps in. Fire resistance helps against that. | HA-6 |
| ✔ | `hatefulFire_followsTheGround` | Her fire runs up and down over the ground. It stops at a wall and at water, reaches nobody behind a wall beside it, and sets no block on fire. | HA-7, MB-7 |
| ✔ | `hatefulFire_goesOutAtACliff` | At a cliff the fire goes out. Nothing of it burns on in the air, and it does not reach whoever stands below. | HA-7 |
| ✔ | `hatefulSpin_strikesAllAroundOnce` | The fire spin reaches everybody around her once and throws ahead and to her right. | HA-8, MB-5 |
| ✔ | `hatefulWave_runsInThreeTongues` | The fan of flames strikes everybody once, also where its tongues still run side by side. Far enough away one can stand between them. A shield stops it. | HA-9 |
| ✔ | `hateful_roarsAt60And30Percent` | She roars at 60 and at 30 percent of her health, not before, and each roar ends in a burst that throws away from her. She remembers it when she is loaded again. | HA-10, HA-11, MB-9 |
| ✔ | `hateful_roarsTwiceWhenHurtBadly` | Whoever takes her from full health to below 30 percent at once hears both roars, with one attack in between. | HA-10 |
| ✔ | `hateful_fallsBeforeSheRoars` | A runic blow brings her down first, also when the same blow makes her roar. The roar comes when she has got up. | MB-21, MB-22 |
| ✔ | `hatefulRoar_burstsAfterAReload` | When she is loaded again in the middle of a roar, it still ends in its burst, and an attack comes before the next roar. | HA-10, MB-9 |
| ✔ | `hateful_waitsLessWhenEnraged` | After her roars she waits less between two attacks. | HA-11 |
| ✔ | `hatefulDash_stopsInFrontOfHerEnemy` | Her dash ends in front of her enemy, whoever stands in the way is hurt a little and pushed aside, and it never goes farther than 8 blocks. | HA-12 |
| ✔ | `hatefulDash_leadsIntoTheNextAttack` | Out of her dash she strikes at once. | HA-12 |
| ✔ | `hatefulDash_isSeenAlsoIfTheClockIsWrong` | One sees her whole dash, also when the clock of one's own game is wrong for a moment, as after every stutter. | MB-13 |
| ✔ | `hatefulDash_goesStraightOnAScreen` | She only dashes at somebody she is facing, and on the screen of a player she takes the same straight way as on the server. | HA-12, MB-13 |
| ✔ | `hatefulDash_rightAfterACleaveOnAScreen` | When a dash follows right on a cleave that still carries her, she dashes on the screen of a player as well. | MB-13 |
| ✔ | `hateful_doesHerStreaks` | Her streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown. | HA-15, MB-16 |
| ✔ | `hateful_walksOverBurningGround` | She walks over burning ground as if it were any other, and it does not hurt her. A wall of it stops her like any wall: she walks round it. | HA-16 |

## The Traveller

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `travellerSweep_throwsToHisRight` | The wide sweep hurts when the blade comes round, and throws to his right. | TR-2, MB-3, MB-5 |
| ✔ | `travellerSpin_throwsToHisLeft` | The spin goes the other way round and throws to his left. | TR-3, MB-5 |
| ✔ | `travellerSpin_reachesBehindHim` | Right behind him one is safe from the sweep, but not from the spin. | TR-2, TR-3 |
| ✔ | `travellerRedAttacks_goThroughAShield` | No shield helps against the sweep, the charge and the planted sword. | TR-2, TR-5, TR-6, MB-6 |
| ✔ | `travellerSlam_leapsAndThrowsStraightBack` | The leaping slam carries him just so far that the sword comes down on his enemy, and throws straight back, never aside. | TR-4, MB-5 |
| ✔ | `travellerSlam_splintersHurtLess` | Whoever stands beside the sword when it splits the ground is hurt by the splinters, and less. | TR-4 |
| ✔ | `travellerSlam_forcesAShieldDown` | A shield stops the leaping slam and its splinters, but cannot be used for a while afterwards. | TR-4, MB-6 |
| ✔ | `travellerSlam_threeInARowBelowHalfHealth` | Below half his health he follows a slam with up to two more, as long as his enemy is within reach. Above it he slams once. | TR-4 |
| ✔ | `travellerCharge_strikesOnceOnItsWay` | The charge runs 9.5 blocks straight ahead, strikes everybody on its way once and throws them straight ahead of him. Beside it one is safe. | TR-5, MB-5 |
| ✔ | `travellerCharge_isStoppedByAWall` | A wall stops the charge. It breaks nothing and hurts nobody behind it. | TR-5, MB-7 |
| ✔ | `travellerPlantedSword_ringAndBurst` | A small ring creeps out of the ground around the planted sword and hurts a little, then the burst runs out to 7 blocks and hurts a lot. Both strike when they arrive, and the burst throws away from the sword. | TR-6, MB-5 |
| ✔ | `travellerPlantedSword_everyRingPushes` | Every one of the three small rings pushes, but only the first hurts. | TR-6 |
| ✔ | `travellerPlantedSword_canBeJumpedOver` | Whoever jumps over the rings and the burst is not hurt, and neither is anybody high above them. | TR-6, MB-7 |
| ✔ | `travellerPlantedSword_makesHimWeakButUnmovable` | As long as his sword is in the ground nothing moves him, and he takes exactly twice the damage. | TR-7 |
| ✔ | `traveller_standsLikeARock` | He has 260 health, and neither a blow nor somebody who runs into him pushes him back. | TR-1 |
| ✔ | `travellerArmor_breaksOffInTwoSteps` | At two thirds and at one third of his health a part of his armour breaks off. He staggers each time and is easier to hurt afterwards. Everybody who looks at him sees it, also after his part of the world was loaded again. | TR-1, TR-8, MB-9 |
| ✔ | `travellerArmor_isWeakFromBehind` | From behind his armor counts only 16. | TR-1 |
| ✔ | `traveller_strikesWhoeverStaysBehindHim` | Nobody is safe behind him for long. | TR-3 |
| ✔ | `travellerSlam_leavesTimeToStrikeBack` | After a row of slams there are two seconds in which one can strike back. | TR-4 |
| ✔ | `traveller_choosesByWhereHisEnemyIs` | By itself he spins only against somebody beside or behind him, and uses everything else only against somebody in front of him. The charge is for those far away. | TR-3, TR-5 |
| ✔ | `traveller_doesHisStreaks` | His streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown. | TR-9, MB-16 |

## The Traveller's ruins

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `ruins_standOnLevelDryLand` | The ruins stand on level land, at its middle height, and not in water. | TR-10 |
| ✔ | `ruins_haveTheirChestsAndSolidGround` | In a real world the ruins stand complete, on solid ground, with the treasure and three lesser chests, and each of them can be opened and holds something. | TR-10, TR-11 |
| ✔ | `ruins_hallIsAnArena` | The hall is a place to fight in: a level floor without holes, room and open sky around the Traveller, nothing in the middle. | TR-11 |

## The Frost Ancient

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `frostAncientCore_onlyOpenItCanBeHurt` | Only his open core can really be hurt: blows on stone do little, and his core is only met from in front. | FA-1, FA-2, FA-3 |
| ✔ | `frostAncientCore_isWhereHeIsTurnedTo` | His open core is met from the side to which one sees him turned, also when he has only turned on the spot before. | FA-3 |
| ✔ | `frostAncientCore_arrowsBounceOffStone` | Arrows bounce off stone, but not off his open core. | FA-2, FA-3 |
| ✔ | `frostAncientCore_staggersWhenItHasLostEnough` | When his core has lost 60 health he staggers. Blows on stone do not count, nor do those while he staggers. The count is saved with him. | FA-4 |
| ✔ | `frostAncientBurst_throwsAwayAndFreezes` | The core burst hurts everybody within 4 blocks, throws them away and freezes them solid, also behind a shield. | FA-5, MB-5, MB-6 |
| ✔ | `frostAncientBurst_answersWhoStaysClose` | The core burst is his answer to somebody who stays close, and to nobody else. | FA-5 |
| ✔ | `frostAncientFreezing_isNoDeathSentence` | Whoever is frozen solid can neither walk nor strike, but is not hit again before they are free and have had a moment to move. | FA-12 |
| ✔ | `frostAncientBeam_runsFromHisRightToHisLeft` | The beam runs from his right to his left where his chest points and hurts whoever it passes, one after the other. | FA-6, MB-3 |
| ✔ | `frostAncientBeam_goesUpAndDown` | The beam also meets an enemy who stands lower or higher than he does. | FA-6 |
| ✔ | `frostAncientBeam_endsAtAWallAndFreezes` | The beam ends at a wall. Whoever stays in it takes three hits, and the third freezes them solid. | FA-6, MB-7 |
| ✔ | `frostAncientBeam_isHeldByAShield` | The beam follows its enemy more slowly than one walks. A shield holds it but is pushed back. | FA-6 |
| ✔ | `frostAncientIce_chillsAndMelts` | His ice makes whoever stands on it slow. It melts and changes no block. | FA-10, FA-11 |
| ✔ | `frostAncientMissiles_flyToWhereOneWas` | Both lumps of ice fly to where their enemy was when they left him. Whoever stands still takes both, whoever steps aside none. | FA-7 |
| ✔ | `frostAncientMissiles_ofAnotherOneMeetStone` | The lumps of another Frost Ancient meet stone like anything else. | FA-2, FA-8 |
| ✔ | `frostAncientMissiles_areStoppedByAShield` | A shield stops the lumps of ice. | FA-7, MB-6 |
| ✔ | `frostAncientMissiles_canBeStruckBack` | Whoever strikes a lump of ice sends it back into his core. | FA-8 |
| ✔ | `frostAncientSmash_thenColdBurstsOut` | The arm smash strikes whoever the arm comes down on or beside. A shock runs through the ground from there and hurts everybody around less. A moment later cold bursts out between his arms. | FA-9, MB-3, MB-5 |
| ✔ | `frostAncientSmash_forcesAShieldDown` | A shield stops his arm but is forced down, holds the shock, and does not help against the burst. | FA-9, MB-6 |
| ✔ | `frostAncient_doesHisStreaks` | His streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown. | FA-13, MB-16 |

## The Dreki

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `drekiSnap_throwsToItsRight` | The side bite costs 7 health when its jaws pass in front, and throws to its right. | DK-3, MB-3, MB-5 |
| ✔ | `drekiBite_forcesShieldDown` | The big bite costs 15 health and throws straight back. A raised shield stops it, but is forced down and can be raised again at once. | DK-4, MB-5, MB-6 |
| ✔ | `drekiBite_staggersWhenParried` | Whoever parries the big bite with the Guardian Shield staggers the Dreki. | DK-4 |
| ✔ | `drekiTail_strikesOneAfterTheOther` | The tail strikes everybody when it gets to them: first at its left, then in front, then at its right, each along its way. Whoever is in the air above it is not hit. | DK-5, MB-5 |
| ✔ | `drekiTail_strikesWhoeverStandsAgainstIt` | Whoever stands pressed against its body is swept along by the tail blow as well. | DK-5 |
| ✔ | `drekiGrab_seizesSlamsAndFlings` | It leaps to its enemy, seizes them, slams them into the ground, shakes them and flings them away, ahead and to its right. | DK-6, MB-5 |
| ✔ | `drekiLeap_landsOnWhoeverRunsUnderIt` | Whoever runs under its leap is not caught, but it lands on them. | DK-6 |
| ✔ | `drekiGrab_missesWhoeverStepsAside` | It leaps to where its enemy stood when it took off. Whoever steps aside then is not caught, and has a moment before it attacks again. | DK-6 |
| ✔ | `drekiGrab_stopsAtAWall` | It does not leap through a wall. | DK-6, MB-7 |
| ✔ | `drekiGrab_onlyBitesWhoeverIsTooLarge` | Whoever is too large for its jaws is only bitten. | DK-6 |
| ✔ | `drekiGrab_keepsItsVictimOutOfTheGround` | A player who stands one block higher is seized like anybody else, loses as much health, and never gets into the ground. | DK-6, DK-8 |
| ✔ | `drekiGrab_endsWithAHitIntoItsThroat` | A hit into its throat frees whoever hangs in its jaws, and staggers it. A hit on its hide does not. | DK-7 |
| ✔ | `drekiGrab_endsWithoutAStaggerTooSoon` | Whoever hangs in its jaws is freed by a hit into its throat every time, but it staggers only once in a while. Otherwise it gets up with empty jaws and fights on. | DK-7, MB-23 |
| ✔ | `drekiGrab_letsAPlayerFightFree` | Sneaking does not get a player out of its jaws, but a blow does. They stand on the ground then, in their full height. | DK-7, DK-8 |
| ✔ | `drekiGrab_leavesNobodyStuck` | Nobody stays stuck in its jaws when it dies or vanishes, and it stays when a player leaves the game in its jaws. | DK-8 |
| ✔ | `drekiBody_canBeHitFromHeadToTail` | One can hit it where one sees it: at its head three blocks ahead of its middle, and at its tail four blocks behind. | DK-2 |
| ✔ | `drekiIntro_cannotBeAimedAtInTheGround` | Before it breaks out of the ground nobody can aim at it, afterwards everybody can. | DK-13 |
| ✔ | `drekiThroat_isSoft` | Throat and belly are soft: a blow there does more than twice as much as on its hide. While it lies staggered it is soft everywhere. | DK-1 |
| ✔ | `drekiCharged_fromHalfOfItsHealth` | From half of its health on it is charged, and shows that at once with a discharge. Then its tail does 3 more damage and paralyses for a moment. | DK-5, DK-10 |
| ✔ | `drekiDischarge_strikesAllRound` | The discharge costs 20 health within 4.5 blocks all round and throws away from it. No shield helps. In the water it strikes everybody in the water twice as far away. | DK-10, MB-5, MB-6 |
| ✔ | `drekiSpit_burstsWhereItsEnemyStood` | The ball of lightning flies to where its enemy stood, bursts and costs 9 health. Whoever has stepped aside by then is safe. Nothing of it stays. | DK-9 |
| ✔ | `drekiSpit_leavesANetWhenCharged` | From a charged Dreki the ball leaves a net of lightning on the ground: 2 damage every half second within 2.5 blocks, for 3 seconds. One can walk out of it. | DK-9 |
| ✔ | `drekiHunt_runsAndThenWalks` | It runs when its enemy is far away and walks when it is near, turns no faster than 130 degrees a second, and stops where its jaws reach them. | DK-11, MB-11 |
| ✔ | `drekiHunt_goesStraight` | On open ground it goes straight at its enemy, without weaving from block to block: its feet would slide. | DK-11, MB-11 |
| ✔ | `drekiHunt_circlesNowAndThen` | Now and then it leaves its enemy alone for a moment and circles round them, then it attacks again. | DK-11 |
| ✔ | `dreki_attacksAgainAndAgain` | It does not let its enemy alone: also whoever stays close to it and walks round it is attacked again and again. | DK-11 |
| ✔ | `drekiHunt_runsFromWhoeverStaysBehindIt` | Nobody can stay behind it for ever, where nothing of it gets to them: after a while it runs off. | DK-5, DK-11 |
| ✔ | `drekiHunt_spitsAtWhoeverIsTooHigh` | Whoever stands on something it cannot climb is not safe there: it keeps some distance and spits at them. | DK-11 |
| ✔ | `drekiHunt_climbsToItsEnemy` | It climbs a slope to its enemy and does not only spit at them because they stand higher. | DK-11 |
| ✔ | `drekiDen_isNoRefuge` | In its own bay there is no safe place: it follows its enemy into the pool, comes ashore again after them, and spits at them when they stand on the rocks. | WP-7 DK-12 |
| ✔ | `drekiHunt_goesIntoTheWater` | Whoever jumps into the water before it is not safe there: it goes in after them. | DK-12 |
| ✔ | `drekiHunt_bitesIntoAHole` | A hole in the ground is no safe place either: it bites into it. | DK-11 |
| ✔ | `drekiHunt_spitsInASmallRoom` | Also in a small room, where it cannot get away far, it spits at whoever stands too high. | DK-11 |
| ✔ | `drekiHunt_spitsOutOfTheWater` | Whoever stands on a pier above it while it swims is spat at as well. | DK-11, DK-12 |
| ✔ | `drekiSwims_andDives` | It swims about as fast as it runs, and follows its enemy under water. | DK-12 |
| ✔ | `dreki_isFrozenByAThrownAxe` | A thrown Leviathan Axe freezes it, wherever it hits. | LA-3, DK-2 |
| ✔ | `dreki_doesItsStreaks` | Its streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown. | DK-14, MB-16 |

## Great bosses

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `greatBossFlight_endsAtItsEnemy` | A flying attack ends right before its enemy, however far away they stand, higher or lower as well, and always in the same time. | GB-1 |
| ✔ | `greatBossFlight_followsUntilTheLastMoment` | Until right before the blow it follows whoever walks. A step aside in the last moment gets one out of its way. | GB-1, GB-2 |
| ✔ | `greatBossFlight_isInStepOnAScreen` | On the screen of a player it is where the server has it, also while it still follows its enemy, and above all when it strikes. | GB-1, MB-13 |
| ✔ | `greatBossMark_staysWhereTheBlowFalls` | A place that is marked follows the enemy at first and then stays. The blow falls there, and nowhere else, however fast they run. | GB-3 |
| ✔ | `greatBosses_areHarderThanThor` | Both are harder than Thor. They endure almost twice as many blows as he does, at least, of whatever a player may have by then. The hardest blow of each does more than his, but not even on the highest difficulty any of them kills somebody at once who is unhurt and wears full netherite with Protection IV. | GB-7 |
| ✔ | `greatBoss_turnsBeforeEveryBlow` | Before every single blow of a series it turns again towards where its enemy is by then. | GB-2 |
| ✔ | `greatBossBlow_strikesWhatTheWeaponGoesThrough` | A blow strikes whoever the weapon goes through, also when it covers several blocks in a tick, and nobody beside its way. | GB-4 |
| ✔ | `greatBossBlow_hurtsWhenItArrives` | A weapon hurts somebody in the tick in which it reaches them, not before and not later. | GB-4 |
| ✔ | `greatBossBlow_strikesWhoeverStandsLower` | A weapon also strikes an enemy who stands up to two blocks lower, as on a slope. | GB-4 |
| ✔ | `greatBossBlow_pushesAShieldWhereItGoes` | A blow that breaks the guard of a Guardian Shield pushes it the way the weapon really goes there. | GS-14 |
| ✔ | `greatBoss_doesNotFollowALateStepAside` | A step aside right before a blow gets one out of it, also when it is one of a series or belongs to a very short flight: it does not turn after them any more. | GB-2 |
| ✔ | `greatBoss_forgetsTheOldMark` | Before the red ring appears it turns towards its enemy, and not towards the place that the last blow has hit. | GB-2, GB-3 |
| ✔ | `greatBossFlight_hasAnEnd` | It does not fly farther than an attack reaches, and when its enemy is suddenly gone it flies on to where they were. | GB-1 |
| ✔ | `greatBossFlight_stopsAtAWall` | It does not fly through walls. | GB-1, MB-7 |
| ✔ | `greatBoss_comesDownAfterAReload` | When it is saved in the middle of a flight, it comes down after loading and goes on fighting. Nothing keeps it in the air. | GB-1, MB-9 |
| ✔ | `greatBossBlow_doesNotReachThroughWalls` | A blow that goes where the weapon goes hurts whoever it touches, but nobody behind a wall. | GB-4, MB-7 |
| ✔ | `greatBossBurst_reachesTheGroundFromTheAir` | A burst on the ground strikes whoever stands there, also when the boss itself hangs high in the air. | GB-4 |

## Sigrun, Queen of the Valkyries

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `sigrun_comesOutOfTheSky` | She comes out of the sky behind the place where she is called and lands right there. Before she shoots out of the rift nobody can aim at her. Under a roof she comes from lower down and never goes through a block. | SG-1, SG-2, MB-2 |
| ✔ | `sigrunDeath_leavesSteel` | When she dies she falls, and is gone after 7.2 seconds. She leaves both kinds of steel, Hacksilver and 2000 experience to the player who killed her. | SG-20, MB-8 |
| ✔ | `sigrunBlows_meetNearAndFar` | Her blows with wings and scythe meet whoever she flies to, however far away they stand, every blow once. | SG-3, SG-4, SG-6, SG-12, GB-1, GB-4 |
| ✔ | `sigrunBlows_meetWhoeverWalksAway` | Whoever keeps backing away from her is met all the same, as long as they stay within reach of the attack. | GB-1, GB-4 |
| ✔ | `sigrunBlows_canBeSidestepped` | Once she has decided where to fly she does not follow her enemy any more: whoever is not there meanwhile is not struck. | GB-2 |
| ✔ | `sigrunLunge_isEscapedByALateJump` | Whoever sprints and jumps aside in the last moment gets out of the way of the lunge, to both sides. | SG-4, GB-2 |
| ✔ | `sigrunBlows_throwAlongTheWeapon` | The last wing blow and the last stroke of the scythe throw along the way of the weapon, to her left; the spear and the lunge throw straight back. | SG-3, SG-4, SG-12, MB-5 |
| ✔ | `sigrunBlows_stopAtAWall` | No attack goes through a wall. | MB-7, GB-1 |
| ✔ | `sigrunYellowBlows_breakAShield` | A held-up shield stops her wing blows and the swoop and can be raised again at once. The spear, the lunge and the scythe are stopped as well, but break it: it cannot be used for a while. | SG-3, SG-4, SG-6, SG-12, GB-3 |
| ✔ | `sigrunScythe_breaksAShieldWithEveryStroke` | Every stroke of her scythe breaks a shield that is only held up, not only the first one. | SG-12, GB-6 |
| ✔ | `sigrunWingBlows_yieldOnlyAtTheLast` | Whoever parries her first two wing blows is safe from them, and she goes on. The parry of the third one brings her down, although it follows on the second after a quarter of a second. | SG-3, MB-20 |
| ✔ | `sigrunSwoop_goesOverWhoeverCrouches` | Whoever crouches is under the swoop. | SG-6 |
| ✔ | `sigrunSwoop_takesAlongWhoeverIsClose` | Whoever stands right beside her is taken along by her swoop as well, unless they crouch. | SG-6 |
| ✔ | `sigrunPlunge_strikesTheRedRing` | Her plunge hurts whoever she lands on, and everybody else in the red ring less, through every shield. Whoever has left the ring in time is not hurt, and three plunges each come down where their enemy is then. | SG-5, GB-3 |
| ✔ | `sigrunFeathers_blindStepByStep` | Three lashes of feathers hurt, and with each of them one sees less, with the third nothing more. It lasts for two seconds after the last one. A shield and a wall stop them. | SG-7, MB-7 |
| ✔ | `sigrunIce_slowsAndMeetsWhoeverWalks` | Five splinters of ice hurt and slow their victim down. They fly to where somebody walks to, and none goes through a body. | SG-9 |
| ✔ | `sigrunPillars_comeDownOnMarkedPlaces` | Two pillars of fire come down on marked places. Whoever has left them is not hurt; whoever stays is hurt twice and burnt by the ground, also on lower ground than hers. | SG-8, GB-3 |
| ✔ | `sigrunHammer_sendsOutARing` | The light of her hammer strikes the ground before her. A ring runs out from there and hurts when it arrives, but not to whoever jumps over it or was struck by the light already. | SG-10 |
| ✔ | `sigrunLight_blindsWhoeverLooks` | Her blinding light blinds whoever looks at her for four seconds, also through a shield, on lower ground and right after another blow, and nobody who has turned away, stands behind a wall or too far away. | SG-11, MB-7 |
| ✔ | `sigrunShield_closesAfterThreeBlows` | Three blows in a row make her close her wings before her. Then nothing gets through from the front, but everything from behind, and at the end they burst open. | SG-13 |
| ✔ | `sigrunShield_closesTowardsWhoeverStrikes` | She closes her wings towards whoever strikes her, also when she is after somebody else. | SG-13 |
| ✔ | `sigrunShield_yieldsOnlyToHeavyRunicAttacks` | Her closed wings stop a light runic attack from the front, also what arrives long after it. From behind it hurts her, but she keeps her wings closed. A heavy one goes through them and brings her down. | SG-13, MB-21 |
| ✔ | `sigrunFury_comesOnceAtHalfOfHerHealth` | At half of her health her fury comes, once: nothing gets at her until she bursts open, which hurts everybody within five blocks. Nothing stops that, neither a parry nor a runic attack nor a thrown weapon. Then her second phase is on, also after her part of the world was loaded again. | SG-14, SG-15, MB-9, MB-22 |
| ✔ | `sigrunFury_countsNoBlowTwice` | When her fury begins in the middle of a blow, that blow strikes nobody twice, and her burst spares nobody whom it has struck. | GB-4, SG-14 |
| ✔ | `sigrunFury_waitsUntilSheStands` | If her fury is due while she is high in the air or lies on the ground, it comes as soon as she stands there again. | SG-14, MB-21 |
| ✔ | `sigrunFury_bringsNewAttacks` | What belongs to her second phase only comes then. | SG-15, SG-19 |
| ✔ | `sigrunFury_halvesHerPauses` | In her second phase her pauses between two attacks are half as long. | SG-15 |
| ✔ | `sigrun_isBroughtDownByAThrownWeapon` | Whoever hits her in the air with a thrown Leviathan Axe, Mjölnir or Draupnir Spear brings her down. On the ground that does not happen, and neither an arrow nor a spear that sticks in her and goes off does it. | SG-16 |
| ✔ | `sigrun_isNotBroughtDownAgainAndAgain` | Whoever has just brought her down out of the air with a thrown weapon cannot do so again at once. The next one still hurts her. | SG-16, MB-23 |
| ✔ | `sigrun_fliesAfterWhoeverIsFar` | She flies after somebody who is far away, much faster than she walks, and walks when they are near. | SG-17, MB-11 |
| ✔ | `sigrun_restsAfterHerLongestAttacks` | After the scythe and after the third plunge she rests for a second, also when somebody strikes her or stands right in front of her. | SG-19 |
| ✔ | `sigrun_breaksAwayFromWhoeverStaysClose` | Nobody is safe right in front of her: she dodges back and attacks from there, or closes her wings. | SG-18 |
| ✔ | `sigrun_doesHerStreaks` | Her streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown. | SG-19, MB-16, MB-17 |

## King Hrolf Kraki

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `hrolfSmokeFall_strikesTheRing` | The falling blow does all of its damage in the middle of the red ring, half of it at its edge, and none outside. It comes down exactly where the ring is. | KH-3, GB-3 |
| ✔ | `hrolfSmokeFall_canOnlyBeOutrun` | Whoever runs as soon as the ring stands still gets out of the falling blow, however he has glided. Whoever stays is hit, from wherever he begins it. | KH-3, GB-3 |
| ✔ | `hrolfSmoke_nothingGetsAtHim` | As long as he is smoke nothing gets at him. | KH-2 |
| ✔ | `hrolfSmoke_cannotBePushedOrStunned` | As long as he is smoke nobody can push him, put an effect on him or bring him down with a parry. | KH-2, GB-5 |
| ✔ | `hrolfSmoke_takesShapeInSight` | He takes shape where he stands on the ground, before his enemy and not behind their back, with no wall between them. | KH-2 |
| ✔ | `hrolfSmokeFall_isInStepOnAScreen` | On the screen of a player he falls where he falls on the server, also after he has glided there from far away. | KH-3, MB-13 |
| ✔ | `hrolfFlyingAttacks_strikeAtEveryDistance` | His flying attacks strike whoever stands still or runs away, from the nearest to the farthest place from where he begins them, with every one of their blows, and everybody once for each. | KH-4, KH-5, KH-6, KH-8, GB-1, GB-4 |
| ✔ | `hrolfFlyingAttacks_missAStepAsideAndStopAtAWall` | Whoever steps aside right before a blow is not hit by it, and neither is anybody behind a wall. | KH-4, KH-5, KH-6, KH-8, GB-2, MB-7 |
| ✔ | `hrolfYellowAttacks_breakAShield` | Every blow with a yellow ring breaks a shield that is only held up, whichever blow of its attack it is. | KH-4, KH-5, KH-6, GB-6 |
| ✔ | `hrolfSwordLeap_fallsOnlyByItsLastCut` | Whoever parries the first cut with Skofnung is safe from that one only: he neither falls nor is pushed or stunned, and cuts back. Whoever parries the second brings him down. | KH-5, MB-20 |
| ✔ | `hrolfPoisonSlam_fillsNineBlocks` | The pool is there long before the slam, holds the feet and hurts a little. The slam does less damage at the edge, poisons, and hurts nobody outside. The pool stays for a while. | KH-7 |
| ✔ | `hrolfPoisonSlam_isGoneWhenHeIsBroughtDown` | When the slam is broken off the pool is gone. His own poison does nothing to him. | KH-7, MB-21 |
| ✔ | `hrolfPoisonSlam_isOverAfterAReload` | When he is loaded again in the middle of his poison slam, the slam does not come any more: nobody could see the pool. | KH-7, MB-9 |
| ✔ | `hrolfClap_canBeBrokenOff` | The clap goes through a shield and nails its victim to the spot. A hard blow from close by breaks it off, a weak one does not, and any blow by somebody with a shield does. | KH-8, KH-12 |
| ✔ | `hrolfStorm_strikesTheCircles` | Whoever runs is not hit by his storm, and whoever stands still is hit four times, by the later strikes less, because they still cannot move. After his wrath there are six circles. | KH-9 |
| ✔ | `hrolfStorm_isMercifulToWhoCannotMove` | Whoever cannot move for another reason takes only a third of a strike as well. | KH-9 |
| ✔ | `hrolfAloft_isBroughtDown` | A thrown weapon brings him down from his storm, an arrow does not. The light of the Bifrost is broken off by an arrow as well. | KH-9, KH-11, KH-12 |
| ✔ | `hrolf_isBrokenOffOnlyOnceInAWhile` | He is brought out of the air only once in a while. As long as nobody could break off his mace clap, he does not do it. | KH-8, KH-9, KH-12, MB-23 |
| ✔ | `hrolfBifrost_breaksOutAroundHim` | When nobody breaks it off, the light of the Bifrost hurts everybody within 6.5 blocks of the place he hangs over, less at the edge, through every shield. He only does it after his wrath. | KH-11 |
| ✔ | `hrolfFire_arrivesInTime` | The two balls of fire arrive at the same moments, however far away his enemy is, and where they walk to. Both hurt, and they burn. | KH-10 |
| ✔ | `hrolfFire_canBeStopped` | A shield and a wall stop the balls of fire. Whoever strikes one in the air bursts it, and it hurts nobody. | KH-10 |
| ✔ | `hrolfWrath_comesOnceAtHalfOfHisHealth` | At half of his health his wrath comes, once. Nothing hurts him while he gathers it, then he bursts open and is another one. No blow kills him before that. | KH-13 |
| ✔ | `hrolfWrath_waitsUntilHeStands` | If he hangs in the air or lies there when his wrath is due, it comes as soon as he stands. | KH-13, MB-21 |
| ✔ | `hrolfWrath_cannotBeStopped` | Neither a parry nor a runic attack stops his wrath, before he bursts open and after it. | KH-13, MB-22 |
| ✔ | `hrolf_givesWayWhenCrowded` | Whoever strikes him three times in a row from close by makes him give way, and he comes back with Skofnung. With a wall on his way he stays, also when it is not behind his back yet. | KH-15, KH-16 |
| ✔ | `hrolfStreaks_playOut` | Each of his streaks plays out: one attack follows the other, and each finds its enemy. | KH-16, MB-16, MB-17 |
| ✔ | `hrolf_neverRepeatsHimself` | In a long fight he waits between two attacks, never does the same one three times in a row, and uses many of them. After his wrath he waits half as long. | KH-14, KH-1, MB-3 |
| ✔ | `hrolfDeath_takesItsTime` | He dies with his own movement: he lies there and dissolves, is gone after it, and leaves steel and experience. | KH-17, MB-8 |

## King Hrolf's grave

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `hrolfGrave_opensWithTheHilt` | Without the hilt nothing happens, only a message says that something is missing. With it the grave wakes, the hilt is used up, and after 2.6 seconds it bursts and he is there. Whoever stands close is pushed back, but not hurt. The pieces crumble, and then nothing is left of the grave. | KH-18, KH-19 |
| ✔ | `hrolfGrave_saysThatSomethingIsMissing` | Without the hilt the stone says what is wrong. | KH-18 |
| ✔ | `hrolfGrave_cannotBeBroken` | Nobody in survival mode can break it, no explosion either. In creative mode both of its blocks go together. | KH-18 |
| ✔ | `hrolfGrave_staysAwayWhenHeFalls` | If he falls, his grave does not come back, and neither does the hilt. | KH-20 |
| ✔ | `hrolfGrave_comesBackBesideWhatIsBuiltThere` | If something has been built where his grave has stood, it comes back beside that and breaks nothing. | KH-20 |
| ✔ | `hrolfGrave_closesWhenEverybodyHasLeft` | When there is nobody left to fight, he goes back after half a minute. The grave stands there again and gives the hilt back. As long as somebody is near he stays. | KH-20 |
| ✔ | `hrolfGrave_closesAfterALongTime` | Whoever is in creative mode keeps the hilt and gets none back. He also goes back if his part of the world was not loaded for long. | KH-20 |
| ✔ | `hrolfGrave_remembersWhatItDoes` | The grave remembers what it does when its part of the world is loaded again. | KH-19 |

## Places of the bosses

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `bossSpot_sleepsUntilSomebodyComes` | A boss lies asleep in its place as soon as anybody comes near, and nothing moves it. When somebody comes close enough who can fight it, it turns to them and introduces itself. There is only one. | MB-25 |
| ✔ | `bossSpot_wakesWhenItsBossIsStruck` | Whoever strikes a sleeping boss wakes it, also from afar. That first blow does nothing to it. | MB-25 |
| ✔ | `bossSpot_guardsItsTreasure` | Whoever opens a treasure near a sleeping boss that nobody has opened yet wakes it, also from farther away than it would wake by itself. Other chests do not matter. | MB-25 |
| ✔ | `bossSpot_guardsItsTreasureFromBreaking` | Whoever breaks the treasure to get at what is in it wakes the boss as well. | MB-25 |
| ✔ | `bossSpot_takesItsBossBackHealed` | When nobody is left whom it could fight, a boss goes back to its place after half a minute and has all of its health when somebody comes again. A boss from a spawn egg stays. | MB-26 |
| ✔ | `bossSpot_isOverWhenItsBossIsBeaten` | Once a boss is beaten its place is over, and it does not come again. | MB-27 |
| ✔ | `bossSpot_isNotOverIfNobodyHasBeatenIt` | If a boss dies without having been beaten by players, for instance because another boss has killed it, its place is not over. It lies there again as soon as the dead one is gone. | MB-27 |
| ✔ | `bossSpot_sigrunLandsInHerPlace` | Sigrun comes down in her place, from whatever side her visitor comes. | MB-25 |
| ✔ | `bossSpot_mayRestInsteadOfBeingOver` | A place that has to serve everybody rests for so many minutes after its boss was beaten, and then it comes again. | MB-27 |
| ✔ | `bossSpot_neverHasTwoBosses` | A place never has two of its boss, also not after a crash in which the world has forgotten one of them for a while. | MB-25 |
| ✔ | `bossSpot_cannotBeBrokenOrFelt` | Nobody can break the place, and nobody bumps into it. | MB-25 |
## King Hrolf's ship

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `hrolfShip_risesAndGoesBackExactly` | With the hilt the ship comes out of the ground, whole before he has introduced himself. When he goes back it sinks, and every block is again what it was. | KH-21, KH-24 |
| ✔ | `hrolfShip_risesTowardsTheSouth` | That is so as well where the grave looks south. | KH-21, KH-24 |
| ✔ | `hrolfShip_risesTowardsTheWest` | That is so as well where the grave looks west. | KH-21, KH-24 |
| ✔ | `hrolfShip_turnsRoundInTheMiddle` | He goes back while the ship still rises, and somebody wakes him again at once: it turns round where it is, stands whole in the end, and still goes back exactly. That is so whichever way the place lies. | KH-21, KH-24 |
| ✔ | `hrolfShip_harmsNobody` | Nobody is buried, crushed, lifted or hurt by the change, wherever they stand. Where somebody stands the ship waits, and closes the gap when they have gone. | KH-22 |
| ✔ | `hrolfShip_leavesWhatIsBuiltThere` | What somebody has built or stored in the place stays, with everything in it. The ship has a gap there. | KH-23 |
| ✔ | `hrolfShip_cannotBeMined` | As long as he is out of his grave nobody in survival mode gets a block of the ship, neither by hand nor with a relic, an explosion or an axe, also after a restart. Everything else can be broken as always. | KH-25 |
| ✔ | `hrolfShip_survivesARestart` | A restart in the middle of the change does nothing to it: it goes on, is whole, and goes back exactly. | KH-24 |
| ✔ | `hrolfShip_waitsWhereNobodyIs` | If its part of the world is unloaded in the middle of the change, the ship waits, loads nothing by itself, and goes on when somebody comes back. | KH-24 |
| ✔ | `hrolfShip_staysAsAWreck` | When he has fallen the ice breaks and the lanterns go out, but the wreck stays for good, and from then on it can be mined. One chest with gifts stands at the stern, and never a second one. | KH-26 |
| ✔ | `hrolfShip_onlyBelongsToItsPlace` | A grave from the creative menu has no ship: nothing around it changes. | KH-21 |
| ✔ | `hrolfShip_shutsNobodyIn` | Nobody is shut in between the ribs. Whoever would have no way out gets one to the deck, and it closes behind them. | KH-22 |
| ✔ | `hrolfShip_sinksInSnowAndWater` | Snow that falls on the ship during the fight does not stay in the air when it sinks. Water that runs over the deck does not make the ship forget what was there. Whoever stands on it when it sinks is not hurt. | KH-22, KH-24 |
| ✔ | `hrolfShip_comesHomeWithoutItsKing` | A crash leaves no ship behind that nobody can get rid of. If its king is nowhere, the ship sinks, all blocks are what they were, and the grave stands there again, without a second hilt. | KH-24 |
| ✔ | `hrolfShip_isGoneAlsoForAnOldWorld` | If the ship has sunk, but the world only remembers that it stood, nothing comes back, and there is one grave. | KH-24 |
| ✔ | `hrolfShip_takesAnEarlierShipWithIt` | What an earlier version of the ship has put somewhere goes as well when it sinks. | KH-24 |
| ✔ | `hrolfShip_leavesPicturesHanging` | A picture that hangs on a stone of the place, and one that hangs where the hull will be, stay where they are. | KH-23 |

## The Mystic Gateway

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `mysticGateway_buildsItselfUpForTheSeed` | The heap of stones builds itself up when somebody touches it with the seed, in 3.2 seconds, and stands as long as somebody is near. The seed is not used up. Without it only a message comes. | MG-1 |
| ✔ | `mysticGateway_wakesFromBetweenItsStones` | The stones of a broken gateway lie scattered on the ground. Whoever clicks on the ground between them with the seed means the gateway, but not from farther away. | MG-1 |
| ✔ | `mysticGateway_believesNoForgedChoice` | The nine realms are closed. Without a seed in the main hand, from too far away, or while the gate still lies there, nobody opens the tenth one either, whatever their game claims. | MG-2 |
| ✔ | `mysticGateway_takesFriendsThereAndBack` | When the door is open, everybody can walk through, also without a seed. They arrive in front of the second gateway, which leads each of them back to the one they have come through. | MG-3, MG-4 |
| ✔ | `mysticGateway_leadsHomeWithoutTheOldGate` | Whoever finds their gateway gone when they go back comes to where the world begins, and not into nothing. | MG-4 |
| ✔ | `mysticGateway_thrownWeaponsComeAlong` | A thrown hammer and a thrown axe come along when their owner goes through a gateway, there and back. They could not be called from the other side. | MG-5 |
| ✔ | `mysticGateway_fallsApartBehindTheLastOne` | When the only player has gone in, the gateway falls apart behind them. When they come back it builds itself up for them, stands as long as they are near, and falls apart again when they have gone. | MG-11 |
| ✔ | `mysticGateway_fallsApartUnused` | A gateway that was only built up falls apart as well when everybody has gone, although nobody has been through. | MG-11 |
| ✔ | `mysticGateway_waitsForTheFirstOne` | Whoever has built it up from farther away has half a minute to walk up to it. After that it falls, like every gateway that was left standing, in an older world or before a restart. | MG-11 |
| ✔ | `mysticGateway_waitsForWhoeverStaysNear` | Whoever stays near it keeps it standing for those who have gone in. Its door is open for 20 seconds all the same, and then closed. When they go as well, it falls apart. | MG-3, MG-11 |
| ✔ | `mysticGateway_doublesNoHammer` | Whoever throws the hammer in creative mode still has it, so it does not come along as a second one. | MG-5 |
| ✔ | `mysticGateway_missesNobodyWhoIsFast` | Whoever goes through the light so fast that they are in front of it in one tick and behind it in the next is on the other side all the same, on foot and in the air. A slow line looks the same to the server. Whoever runs past the gateway stays here. | MG-3 |
| ✔ | `mysticGateway_effectsComeAlong` | On the other side the player's own game still knows the effects they have and what they may do, there and back. | MG-9 |
| ✔ | `mysticGateway_leadsIntoNoWall` | If everything around the old gateway is built up, one comes home to where the world begins, and not into a wall. | MG-4 |
| ✔ | `mysticGateway_leadsNowhereWithoutAWayBack` | A door that would lead to a place without a way back does not open, and says so. Whoever is there without a way back is brought home. | MG-10 |
| ✔ | `yggdrasilSeed_staysWithItsOwner` | Whoever dies keeps the seed, and only the seed: without it they could never get back to the things they have lost behind a gateway. | MG-6 |
| ✔ | `mysticGateway_cannotBeBroken` | Nobody in survival mode can break a gateway, no explosion either. In creative mode all of it goes at once. | MG-7 |

## The Valkyrie Peaks

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `valkyriePeaks_isTheMapThatWasBuilt` | The world is the map that was built for it: the court, its gate, the way back at the end of the way, and light that stands still. | VP-1, VP-2. That nothing lives there: PeaksLandTest, because the test server has another biome there |
| ✔ | `valkyriePeaks_cannotBeChanged` | Nobody in survival mode can break or place anything there, no explosion can, and Mjölnir can neither. In creative mode everybody can. | VP-3 |
| ✔ | `valkyriePeaks_theHammerFliesAndLeavesTheRocksWhole` | Mjölnir does not smash the rocks there, neither when it hits them nor on its way back. | VP-3, VP-5 |
| ✔ | `valkyriePeaks_setsBackWhoeverGetsOut` | Whoever gets out of the walls all the same is set down under the great gate, softly. Players in creative mode may go where they like. | VP-4 |
| ✔ | `valkyriePeaks_sigrunWaitsInTheMiddle` | Sigrun waits in the middle of the court, unseen, until somebody comes close. The fight may go everywhere between the walls: from no place there she goes back because she thinks that everybody has left. | VP-6 |

## Thor: his defeat

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `thorDefeat_leavesHisThingsWhereHeShootsUp` | The last blow does not kill Thor at once: he stays for his last words, and is gone after 13 seconds. What he owes is only there once he shoots up into the sky: the steel in the bag of whoever has fought him, the experience right where he does. | TH-15, TH-32 |
| ✔ | `thorDefeat_looksAtWhoeverHasBeatenHim` | When Thor talks he looks at whoever has beaten him, also while they walk around him. | TH-33 |
| ✔ | `thorDefeat_nobodyCanTouchHimAnyMore` | Once Thor is beaten nobody can strike, push or stop him any more, and he hurts nobody, although he was beaten in the middle of a blow. | TH-29, TH-35 |
| ✔ | `thorDefeat_callsHisHammerOnceMore` | If Mjölnir is flying when Thor is beaten, it falls down and hurts nobody any more. He calls it once more, with a snap that is heard before it sets off, and has it in his hand three and a half seconds after the last blow. It breaks no blocks on its way. | TH-32, TH-35, SO-21 |
| ✔ | `thorDefeat_comesDownFirst` | Struck in the air, Thor first comes down, and only then his last words begin. | TH-32 |
| ✔ | `thorDefeat_owesNothingWhenHeIsInterrupted` | If Thor is removed before he has left, or his part of the world is not loaded any more, what he owes is not lost, and it is not there twice. | TH-36 |
| ✔ | `thorDefeat_leavesNothingWithoutMobLoot` | If the game rule "doMobLoot" is switched off, Thor leaves nothing behind: no steel, no music disc and no experience. | TH-15 |
| ✔ | `thorDefeat_everybodyHearsItFromHim` | Everybody up to 64 blocks away is told about Thor's defeat at once. Their own game lets his voice begin then and carries it along with him; the server sends no sound of its own, which would stay behind. | TH-31, TH-34 |
| ✔ | `thorDefeat_endsHisShockwave` | A shockwave that is on its way when Thor is beaten dies away: it hurts nobody and breaks nothing any more. | TH-29, TH-35 |
| ✔ | `thorDefeat_newcomersHearNoFightMusic` | Whoever only comes when Thor is beaten already does not hear his fight music. | TH-16 |
| ✔ | `thorDefeat_standsOnTheGroundOfAPool` | Beaten in shallow water Thor stands on its ground, not on its surface. | TH-32 |
| ✔ | `thorDefeat_staysDownOnHisKnee` | Beaten while he is still down on his knee from his arrival, Thor stays there, and then goes on as always. | TH-32 |
| ✔ | `thorDefeat_leavesTheStormOfAnotherThor` | When Thor leaves he takes his storm with him, but not that of another Thor who is still there. If he is removed before he has left, the storm ends all the same. | TH-3, TH-16, TH-36 |

## Draugr

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `draugr_attacksPlayersOnSight` | A Draugr that sees a player comes and attacks, without being provoked. As long as it cannot see the player, it does not. | DR-1 |
| ✔ | `draugr_attacksVillagers` | A Draugr hunts villagers as well. | DR-1 |
| ✔ | `draugr_hitCostsSevenHealth` | One hit of a Draugr costs a player without armor 7 health (three and a half hearts) on Normal difficulty. | DR-3 |
| ✔ | `draugr_setsPlayerOnFireForThreeSeconds` | A player hit by a Draugr burns for three seconds (60 ticks). | DR-2 |
| ✔ | `draugr_setsVillagerOnFireForThreeSeconds` | A villager hit by a Draugr burns for three seconds (60 ticks) too. | DR-2 |
| ✔ | `draugr_makesBurningPlayerBurnLonger` | Whoever is already on fire burns three seconds longer after a Draugr's hit. | DR-2 |
| ✔ | `draugr_has25HealthAnd8Armor` | A Draugr has 25 health, and its hide protects it like 8 points of armor. | DR-3 |
| ✔ | `draugr_someDropALittleHacksilver` | Some killed Draugr drop a small amount of Hacksilver, but not all of them. | DR-4 |
| ✔ | `draugr_dropNothingWithoutMobLoot` | If the game rule "doMobLoot" is switched off, killed Draugr leave nothing behind: no Hacksilver and no music disc. | DR-9 |
| ✔ | `draugr_hitMissesWhoeverIsOutOfReach` | A Draugr's blow only hits whoever is still within its reach when the weapon comes down, not everybody it was aimed at. | DR-5 |
| ✔ | `draugr_canBeDodgedBySprintingAway` | A Draugr comes running and shouts. A player who sprints away as soon as he hears the cry is not hit. | DR-5 |
| ✔ | `draugr_cannotBeDodgedByWalkingAway` | Just walking away from a Draugr is not enough to be safe from its blows. (That made fights trivial.) | DR-5 |
| ✔ | `draugr_standsStillOnlyForAMoment` | A Draugr stops only for a moment when it shouts, then it runs after its victim again while it swings. | DR-5 |
| ✔ | `draugr_cannotHitThroughWalls` | A Draugr cannot hit a player through a stone wall. | DR-8 |
| ✔ | `draugr_comeToHelpEachOther` | When one Draugr is attacked, the others nearby come to help, even against someone they would otherwise ignore. | DR-6 |
| ✔ | `draugr_liveInTaigas` | Draugr live in taigas and come in small groups. | DR-7 |
| ✔ | `draugr_appearRarely` | Draugr are rare. A player who walks through a taiga at night meets a group about once every 500 blocks. In caves they are rarer still. | DR-7 |
| ✔ | `draugr_vanishOnPeaceful` | There are no Draugr on Peaceful difficulty. | DR-7 |

## Hel Walkers

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `helWalker_attacksPlayersOnSight` | A Hel Walker that sees a player comes and attacks, without being provoked. As long as it cannot see the player, it does not. | HW-1 |
| ✔ | `helWalker_attacksVillagers` | A Hel Walker hunts villagers as well. | HW-1 |
| ✔ | `helWalker_hitCostsSevenHealth` | One hit of a Hel Walker costs a player without armor 7 health (three and a half hearts) on Normal difficulty. | HW-3 |
| ✔ | `helWalker_freezesPlayer` | A player hit by a Hel Walker is frozen by 80 ticks (the frost at the edge of the screen; 140 is frozen through). | HW-2 |
| ✔ | `helWalker_freezesColdPlayerFurther` | Whoever is already half frozen gets 80 ticks of frost on top. | HW-2 |
| ✔ | `helWalker_freezesVillager` | A villager hit by a Hel Walker freezes too. | HW-2 |
| ✔ | `helWalker_has25HealthAnd8Armor` | A Hel Walker has 25 health, and its hide protects it like 8 points of armor. | HW-3 |
| ✔ | `helWalker_someDropALittleHacksilver` | Some killed Hel Walkers drop a small amount of Hacksilver, but not all of them. | HW-4 |
| ✔ | `helWalker_dropNothingWithoutMobLoot` | If the game rule "doMobLoot" is switched off, killed Hel Walkers leave nothing behind: no Hacksilver and no music disc. | DR-9 |
| ✔ | `helWalker_isFasterThanZombie` | A Hel Walker that chases a player is clearly faster than a zombie. | HW-5 |
| ✔ | `helWalker_hitMissesWhoeverIsOutOfReach` | A Hel Walker's blow only hits whoever is still within its reach when the weapon comes down, not everybody it was aimed at. | HW-6 |
| ✔ | `helWalker_canBeDodgedBySprintingAway` | A Hel Walker comes running and shouts. A player who sprints away as soon as he hears the cry is not hit. | HW-6 |
| ✔ | `helWalker_cannotBeDodgedByWalkingAway` | Just walking away from a Hel Walker is not enough to be safe from its blows. (That made fights trivial.) | HW-6 |
| ✔ | `helWalker_standsStillOnlyForAMoment` | A Hel Walker stops only for a moment when it shouts, then it runs after its victim again while it swings. | HW-6 |
| ✔ | `helWalker_cannotHitThroughWalls` | A Hel Walker cannot hit a player through a stone wall. | DR-8 |
| ✔ | `helWalker_liveInSnowyBiomes` | Hel Walkers live in snowy biomes and come in small groups. | DR-7 |
| ✔ | `helWalker_appearRarely` | Hel Walkers are rare. A player who walks through snowy plains at night meets a group about once every 500 blocks. In caves they are rarer still. | DR-7 |
| ✔ | `helWalker_vanishOnPeaceful` | There are no Hel Walkers on Peaceful difficulty. | DR-7 |

## Brok and Sindri

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `brothers_openTheirOffersOnRightClick` | Right-clicking Brok or Sindri opens the trading screen with their offers. | BS-1 |
| ✔ | `brothers_unlockTwoOffersPerLevel` | Both brothers start with two offers of materials and get two more with every level, up to six at level 3. What they join to relics is on offer from the beginning. | BS-2, BS-11 |
| ✔ | `brothers_togetherSellEverythingFromTheGuidebook` | One Brok and one Sindri together sell everything the guidebook sends you to them for, and the trades really work. | BS-3, WR-7 |
| ✔ | `brothers_tradingGrantsTradeRelations` | Trading with either brother grants the advancement "Trade Relations". | BS-10 |
| ✔ | `brothers_tradingWithOthersGrantsNothing` | Trading with somebody else does not grant "Trade Relations". | BS-10 |
| ✔ | `brothers_keepLevelAndExperienceWhenLoaded` | Level, experience and offers of the brothers are the same after the game was saved and loaded. | BS-9 |
| ✔ | `brothers_fromOldWorldsHaveTheNewOffers` | A brother from a world of an older version, who saved offers that no longer exist, has the new ones as soon as he is loaded, and what was sold out still is. | BS-12 |
| ✔ | `brothers_cannotBeHurtByPlayers` | Players cannot hurt the brothers, neither with a sword nor with an arrow. | BS-6 |
| ✔ | `brothers_lightningDoesNotChangeThem` | Lightning does not turn the brothers into witches, as it does with villagers. | BS-6 |
| ✔ | `brothers_neverBecomeZombies` | The brothers never turn into zombies. | BS-6 |
| ✔ | `brothers_neverTakeJobs` | The brothers never take a job: a work place next to them stays free, and their offers do not change. | BS-6 |
| ✔ | `brothers_neverBreed` | The brothers never have children. | BS-6 |
| ✔ | `brothers_strikeBackWhenAttacked` | A brother who is attacked by a monster strikes back. | BS-7 |
| ✔ | `brothers_helpEachOther` | When a monster hits one of the brothers, the other one helps him. | BS-7 |
| ✔ | `brothers_neverDespawn` | The brothers never disappear, no matter how far away the players are, and not on Peaceful either. | BS-8 |
| ✔ | `brothers_restockAfterSellingOut` | When everything is sold out, the brothers have new supplies after 18000 ticks (15 minutes) at the latest. | BS-4 |
| ✔ | `brothers_restockTimerRunsWhileUnloaded` | The time until the restock also passes while nobody is near the shop or the game is closed. | BS-5 |

## Materials, tools and recipes

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `hacksilverOre_dropsHacksilver` | Hacksilver Ore (stone and deepslate) drops Hacksilver when mined with a pickaxe, and nothing without one. | MT-1 |
| ✔ | `svartalfheimOre_needsADiamondPickaxe` | Svartalfheim Steel Ore can be mined with a diamond pickaxe or better. Weaker pickaxes break it without any drop. | MT-2 |
| ✔ | `asgardianOre_needsASvartalfheimPickaxe` | Asgardian Steel Ore can be mined with a Svartalfheim Steel pickaxe and with nothing else: not with netherite, not with Asgardian Steel itself, and not with another Svartalfheim Steel tool. | MT-3 |
| ✔ | `ores_dropMoreWithFortune` | A pickaxe with Fortune III gives clearly more Hacksilver and Svartalfheim nuggets than one without. | MT-5 |
| ✔ | `ores_dropThemselvesWithSilkTouch` | A pickaxe with Silk Touch gives the ore block itself, for all ores of the mod. | MT-5 |
| ✔ | `allBlocks_dropSomething` | No block of the mod vanishes without a trace when it is mined with the right tool. Only what nobody can break drops nothing. | MT-6 |
| ✔ | `netheritePickaxe_minesBlocksThatNeedNetherite` | Blocks which other mods mark as "needs netherite" can be mined with a netherite pickaxe, although this mod adds tool materials of its own. A diamond pickaxe stays too weak for them. | MT-10 |
| ✔ | `nuggetsAndHacksilver_areCombinedInACraftingTable` | Four Hacksilver make one Compressed Hacksilver; nine nuggets make one raw steel, for both steels. | MT-1 MT-4 |
| ✔ | `guidebook_shownRecipesWork` | Every recipe shown in the guidebook works in a crafting table (or furnace) and makes what the page is about. | MT-9 |
| ✔ | `guidebook_canBeCrafted` | Whoever lost the guidebook can craft it from a book and Hacksilver. | EX-2 |
| ✔ | `guidebook_everythingItMentionsExists` | Nothing in the guidebook leads nowhere: every item, recipe, advancement, picture and link on its pages exists. | MT-9 |
| ✔ | `furnace_smeltsAllButAsgardianSteel` | A furnace turns Compressed Hacksilver into a Hacksilver Ingot and Raw Svartalfheim Steel into a Svartalfheim Steel Ingot. Raw Asgardian Steel cannot be smelted: only Brok and Sindri can do that. | MT-1 MT-4 |
| ✔ | `steelTools_areRepairedWithTheirOwnIngot` | Each tool of both steels can be repaired in an anvil with an ingot of its own steel, but not with the other one. | MT-11 |
| ✔ | `asgardianTools_areTheStrongestAndMostDurable` | Asgardian Steel tools last longer and hit harder than the Svartalfheim Steel ones. | MT-7 |
| ✔ | `svartalfheimSword_strikesFasterThanOrdinarySwords` | The Svartalfheim Steel sword is ready for the next full blow sooner than any ordinary sword. | MT-8 |

## Exploring and progress

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `guidebook_isGivenToNewPlayersOnce` | A new player finds the guidebook in the inventory, exactly one. Joining again or dying does not bring another one. | EX-1 |
| ✔ | `advancements_areGrantedForTheirItems` | Getting an item grants the advancement whose text describes it, and no other. | EX-3 |
| ✔ | `advancements_rawAsgardianSteelDoesNotCount` | "Obtain Asgardian Steel" is about the nuggets that ore gives. Raw Asgardian Steel alone does not count. | EX-9 |
| ✔ | `advancements_areGrantedForFoundPlaces` | Entering a Brok and Sindri Shop, the Dwarven Mines or an Asgardian Crater grants the advancement for finding it. | EX-3 |
| ✔ | `compass_findsTheNearestShopAndMines` | The Dwarven Compass tells the distance to the nearest Brok and Sindri Shop and, after shift + right-click, to the nearest Dwarven Mines. The game keeps running smoothly while it searches. | EX-4, EX-5 |
| ✔ | `maps_findThePlacesOfTheBosses` | The dwarves' maps find the places of the bosses, which share one set of rules, and a place the player knows is left out. The game keeps running smoothly meanwhile. | WR-26, EX-5 |
| ✔ | `compass_saysWhenNothingIsFound` | Where there is nothing to find, the compass says so. It neither names a distance nor freezes the game. | EX-5 |
| ✔ | `structures_allAppearInANormalWorld` | Every structure of the mod can appear in a normal world. | EX-6, WP-3, WP-4 |
| ✔ | `structures_allTheirPartsAreUsed` | Every part that was built for the mod's structures really appears somewhere, for example each side room of the mines. | EX-6 |
| ✔ | `shop_containsBrokAndSindri` | Every Brok and Sindri Shop contains both brothers. | EX-6 |
| ✔ | `runes_lieInChestsOfTheModsPlaces` | Some chests in the mod's own places hold a light rune, also in a place that was saved by an older version. A chest that a player has put there holds nothing, and neither does one beside the place. | WR-16 |
| ✔ | `minesAndCraters_containTheirOres` | The Dwarven Mines contain Svartalfheim Steel Ore, and Asgardian Craters contain Asgardian Steel Ore. What belongs to the way to the relics is there too: clay and a ring, a ring and a crystal. | EX-6, WR-9, WR-21 |
| ✔ | `minesAndCraters_areNeverEmpty` | No mines and no crater come out empty: each one has its ore, wherever it is generated. | EX-6 |
| ✔ | `structureSpacing_neverGoesInACircle` | The rules which structure keeps its distance from which other one never go round in a circle. | EX-7 |
| ✔ | `structures_standOnEvenLand` | Shops, taverns, temples, ice statues, craters and the entrances of the mines are not cut into the side of a mountain: the land under them is even enough. | EX-12 |
| ✔ | `shop_isNearWherePlayersStart` | Nobody has to walk for ever to the first shop of Brok and Sindri: everything in the mod begins there. | EX-13 |
| ✔ | `structures_withAFoundationFitTheirLand` | A structure with a foundation stands with its floor on the ground and its foundation in it, and only where the land is even enough and dry and all four corners lie in a biome it belongs to. Structures without one stand where they always did. | EX-10 |
| ✔ | `bossPlaces_keepAwayFromOtherStructures` | The places of the bosses keep at least six chunks away from every other structure of the mod, from villages and from pillager outposts. There are three sets: the Traveller and the Dreki; Hateful and the Frost Ancient, who keep as far away from the first; King Hrolf's grave, which keeps as far away from the first and four chunks from the second. | EX-11 |
| ✔ | `hrolfGrave_isNotTooFarFromTheSpawn` | King Hrolf's grave is at most 5000 blocks from the spawn, in at least 95 of 100 worlds. | KH-27 |
| ✔ | `miniBosses_areNotTooFarFromTheSpawn` | Each of the four mini bosses has a place at most 5000 blocks from the spawn, in most worlds. | EX-14 |
| ✔ | `wildPlaces_haveTheirBossAndTheirLoot` | Every place in the wild has its own boss, exactly one chest with loot, and room around the sleeper. Its plants do not fall off. | WP-1 WP-2 |
| ✔ | `drekiDen_liesOnAShore` | The bay of the Dreki lies on a shore: its ground at the height of the water, open water before it, land behind it. | WP-6 |
| ✔ | `frozenTravellers_keepWhatTheyWear` | The frozen travellers in the place of the Frost Ancient stay as they are: nobody gets their armor, puts anything on them or breaks them. | WP-5 |
| ✔ | `worldCreation_worksForManySeeds` | A world can be created with any seed. | EX-7 |
| ✔ | `musicDiscs_playInAJukebox` | The three music discs play in a jukebox and can be taken out again. | EX-8 |

## The way to the relics

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `shards_everybodyWhoFoughtGetsTheirOwn` | Everybody who has fought a mini boss gets a shard of their own, right into the bag: who has struck it, and who was only struck by it. Who has only watched gets nothing, and nothing of it lies on the ground. | WR-1 |
| ✔ | `shards_laterVictoriesGiveTwo` | The first victory over a kind gives one shard, every later one two, also when the player has died in between. Other kinds count for themselves. | WR-1, WR-2, WR-4 |
| ✔ | `veterans_meetAStrongerBoss` | For somebody who has beaten its kind before, a mini boss is stronger: their blows take a third less of its health, and its blows hurt them a quarter more. For somebody new beside them nothing changes, and neither does another kind. | WR-3 |
| ✔ | `severalPlayers_makeABossHarder` | The more players fight a boss, the harder it is for all of them, because each of them gets their own: two need twice as many blows, and it strikes them 15 of 100 harder. Whoever has left the fight so long ago that they get nothing does not count any more. | WR-27 |
| ✔ | `shards_waitForWhoeverIsNotThere` | Whoever is dead or has lost their connection when the boss falls gets what they have earned as soon as they are back, and only once. Who has left the fight long before gets nothing. | WR-1, WR-5 |
| ✔ | `shards_theBossRemembersWhoFoughtIt` | A boss still knows who has fought it after its part of the world was loaded again. | WR-5 |
| ✔ | `shards_areNotLostOnTheGround` | With a full bag the shard lies at the player's feet, and nobody else can pick it up. Neither lava nor an explosion destroys it, and it never vanishes. | WR-1, WR-6 |
| ✔ | `shards_notWhenAnotherBossKillsIt` | A boss that something else has killed, or that nobody has fought, gives nothing. | WR-1, MB-14 |
| ✔ | `finds_everybodyTakesTheirsOnce` | What lies in an old place is there for everybody: each player gets one, and only one, also after the place was loaded again. | WR-8 |
| ✔ | `finds_iceHasToBeOpened` | What is frozen into ice only comes out with a pickaxe or with fire. | WR-8 |
| ✔ | `finds_cannotBeBroken` | Neither a player nor an explosion nor water takes a find away from the others. | WR-8 |
| ✔ | `finds_lieInTheirPlaces` | Every ice statue, temple, tavern and mine brings its piece along, four kinds of places a ring of their own, and every meteor its crystal. | WR-9, WR-20, WR-21 |
| ✔ | `trophies_openTheWayToThor` | Every victory gives a trophy, and with one of each kind the mead for Thor can be made. | WR-11, MT-9 |
| ✔ | `thor_leavesEverybodyTheirOwnSteel` | Thor leaves everybody who has fought him 5 perfect ingots and a spark of their own. | TH-15 |
| ✔ | `seed_itsPiecesJoinInTheBag` | The chest of each kind of boss place holds its own piece of the seed, and the pieces of all four join in the bag. Two equal ones stay apart. The Traveller's chest holds the hilt as well. | WR-12, WR-13 |
| ✔ | `hilt_wakesWithEveryKind` | The hilt of Skofnung wakes rune by rune with every kind of mini boss its bearer has beaten, also before they found it. Only awake it opens the grave. | WR-13 |
| ✔ | `runes_haveToBeFound` | A weapon fresh from the anvil knows one light runic attack and no heavy one. A stone teaches it another one for good, and then the mouse wheel finds it. A weapon of old knows all. | WR-14, WR-15, RU-2 |
| ✔ | `runes_comeFromTheBossTheyFit` | Each boss gives the runes that fit it, one with every victory, until the player has them all. Every rune can be had somewhere. | WR-16, WR-17 |
| ✔ | `runes_sindriExchangesThem` | Whoever brings Sindri a heavy rune can choose among the heavy ones they lack, and among nothing else, least of all what a boss carries that they have not beaten. Without a stone he exchanges nothing. | WR-18 |
| ✔ | `runes_notInChestsElsewhere` | No rune lies in a chest outside of the mod's own places. | WR-16 |
| ✔ | `fork_takesFourTonesAndWakes` | The mute fork takes a tone from every kind of mini boss its bearer beats from then on, and wakes with the fourth. What was beaten before does not count. It also hears a victory during which its bearer was dead. | WR-19 |
| ✔ | `rings_oneFromEachKind` | Every kind of mini boss has one of the eight rings, for everybody once, and the rings join in one place of the bag. | WR-20 |
| ✔ | `runes_noneComesTwice` | A boss gives each of its runes once, also if the weapon that has it is not in the bag. Whoever carries a new weapon without it gets it again. | WR-17 |
| ✔ | `runes_notWhatAWeaponKnewBefore` | A boss does not give what a weapon of the player knows already, also if that weapon is not in the bag at that moment. | WR-17 |
| ✔ | `treasures_areNotLostOnTheGround` | What one gets from Thor and what is made of it is not lost on the ground either. | WR-6 |
| ✔ | `thor_leavesHisThingsAlsoMuchLater` | Thor also leaves his things if nobody was near him for a long time after his defeat. | TH-15, WR-5 |
| ✔ | `runes_everyBrokHasHisOwn` | Every new Brok has a rune of his own, also those that come with a shop, whose file knows nothing of runes. | WR-16 |
| ✔ | `handle_ofOldWorldsBecomesSteel` | A Leviathan Handle from an older world becomes the one perfect steel it has cost. | WR-10 |
| ✔ | `thor_ofAnOlderVersionLeavesSteelOnTheGround` | A Thor who was saved on his way out by an older version leaves steel and spark on the ground, because nobody knows who has fought him. | TH-15 |
| ✔ | `maps_alwaysShowTheirCross` | A map always shows its cross, wherever the place lies. | WR-26 |
| ✔ | `maps_twoAtOnceLeadToTwoPlaces` | Two maps that were bought at once do not lead to the same place. | WR-26 |
| ✔ | `maps_rememberWhatWasTaken` | No map leads a second time to the same place. A temple where a player has only taken one of two things is still worth a way, until they have both. | WR-26 |
| ✔ | `maps_leadWhereSomethingIsLeft` | Brok has maps to the places where a customer still has something to get, and to no others. If there is no such place in the world, the price comes back. | WR-26 |

## The crystals of the Bifröst

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `crystal_threeWavesAndOneForEverybody` | Whoever touches the crystal calls three waves, for two players 9, 10 and 11, twice as many as for one. Everybody who is still there in the end gets a crystal and a rune, but only once from this crater. | WR-21 |
| ✔ | `crystal_isLostByWhoeverRunsAway` | Whoever dies or runs away loses the crystal; the other one still gets theirs. | WR-22 |
| ✔ | `crystal_sleepsWhenEverybodyIsGone` | If nobody is left, the wave vanishes and the crystal sleeps. After 20 minutes it is there again. | WR-22 |
| ✔ | `crystal_goesOnAfterLoading` | A fight for a crystal goes on after the world was closed in the middle, and nobody wins it that way. | WR-21, WR-22 |
| ✔ | `crystal_isNotWonByWaiting` | Nobody wins a crystal by waiting where the dead do not reach them: the next wave comes after 90 seconds, but as long as one of them is left nothing is won. After 8 minutes it is lost, and none of them stays behind. | WR-21, WR-22 |
| ✔ | `crystal_waitsForALostConnection` | Whoever has just lost their connection when the crystal is won gets theirs when they are back, and only once. One of the dead who was not loaded at that moment is gone as soon as they are. | WR-22 |

## What the great bosses leave

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `greatBosses_leaveWingsAndWrath` | Sigrun leaves everybody who has fought her the Valkyrie Wings and King Hrolf his charm, but only once, and each a heavy rune that the player lacks, for a weapon they carry first. | WR-23 |
| ✔ | `wings_beatOnceInAWhile` | A right-click puts the Valkyrie Wings on. With them a player glides, and the wings never wear out. They beat once when asked, and again only after they have rested. | WR-24 |
| ✔ | `wrath_ragesWhenHealthIsLow` | Whoever carries Berserker's Wrath rages when their health falls low: they hit 1.3 times as hard and are not thrown about, for 10 seconds. Then it rests, also after they have died. Without it nobody rages. | WR-25 |

## Settings

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `settings_surviveAStartOfTheGame` | A setting that a player has changed is still there after the game was started. | ST-1 |
| ✔ | `settings_sayWhatTheirNumbersDo` | The explanations in the settings file say what a number really does: a higher number for the veins of the two steels gives less ore, and the radius of Mjölnir's strike is measured in blocks. | ST-2 |

## Sounds

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `sounds_allHaveTheirEntry` | Every sound of the mod has its place in sounds.json, so that a recording only has to be put into the folder. | SO-5 |
| ✔ | `sounds_hammerTellsWhatItHits` | One hears whether the hammer hits the ground, a wall or a ceiling. | SO-7 |
| ✔ | `sounds_axeTellsWhatItHits` | One hears whether the axe sticks in the ground, a wall, a ceiling or wood. | SO-7 |
| ✔ | `sounds_spearTellsWhatItHits` | One hears whether the spear sticks in the ground, a wall, a ceiling or wood. | SO-7 |
| ✔ | `sounds_ofAHammerThatIsCalled` | The hammer bounces off, lands, is called with a snap at its owner's hand, breaks loose a moment later and is caught, and each of that is heard once. | SO-7, MJ-22 |
| ✔ | `sounds_ofAnAxeThatIsCalled` | The axe is called at its owner's hand, breaks loose, breaks a block that is in its way and hits somebody on its way back, and each of that is heard. | SO-7, LA-11 |
| ✔ | `sounds_ofAChargedAxe` | Whom the charged axe freezes solid is heard to freeze on the players' own computers, without the sounds of an ordinary hit. If only the legs of a player freeze, one hears the axe hit and bounce off, but not the frost of an ordinary throw. Whoever cannot be frozen sounds as always. | LA-22 |
| ✔ | `sounds_ofAnAxeCalledOutOfTheIce` | Called out of the ice, the axe is heard to hit whoever else stands in its way, also right beside the frozen creature. | LA-22, SO-7 |
| ✔ | `sounds_ofWeaponsThatComeBackByThemselves` | A weapon that comes back by itself, because its owner is too far away, is called like any other: one hears it once at their hand, and the hammer waits for the snap. | SO-21, MJ-22 |
| ✔ | `sounds_ofThorWhoCallsHisHammer` | Every time Thor calls his hammer back one hears his snap, once for each throw, in the moment in which it turns back, and from far away as well. | SO-21 |
| ✔ | `sounds_ofBadlyHurtBosses` | The Hateful and Thor cry out louder when they lose much health at once. | SO-9 |
| ✔ | `sounds_ofThorsAttacksStayLoudWithinHisReach` | As far as an attack of Thor reaches, and always within 16 blocks, at least 60 percent of its loudness is left. | TH-27 |
| ✔ | `sounds_ofHammerAndAxeLastOverTheirWholeWay` | Players are told about the hammer and the axe over the whole way they fly. | SO-11 |
| ✔ | `sounds_ofADodgeReachTheAttackerClearly` | Whoever attacks somebody who slips aside under Bifrost Protection hears that clearly, once. Others hear it as well. | SO-13 |
| ✔ | `sounds_ofAnOpeningShieldDoNotStayBehind` | The server does not tie the sound of a Guardian Shield that opens to a place, where it would stay behind. | SO-16 |
| ✔ | `sounds_ofDraugrAndHelWalkers` | One hears the armor of a Draugr and of a Hel Walker when they walk, and their blade when it hits somebody. Hurt and dying they have voices of their own. | SO-24 |
| ✔ | `sounds_ofAMiniBossInPain` | Whoever loses much health at once is heard to be badly hurt. A move that is broken off is not heard any more. | SO-8, SO-9 |
| ✔ | `sounds_ofWhatMiniBossesThrow` | What the mini bosses throw or send off is heard where it starts, where it meets somebody, and where it ends. | SO-7 |
| ✔ | `sounds_ofAKingWhoShouts` | King Hrolf shouts with his blows and is silent otherwise. Sometimes he shouts words before a great attack, never the same ones twice in a row. Whoever breaks his attack off does not hear the end of his shout. | SO-19, SO-20, SO-8 |
| ✔ | `sounds_ofSigrun` | Sigrun calls "Valhalla!" every time before her three plunges, and shouts with her blows. A blow that her shut wings stop sounds like that, and not as if she were hurt. | SO-19, SO-20, SO-5 |
| ✔ | `sounds_ofBossesStandOutFromTheMusic` | 16 blocks away one still hears at least three quarters of the loudness of a boss's attack, and of what it shouts in it, and 60 percent of its cries of pain. | SO-22 |
| ✔ | `sounds_ofALongerStorm` | The storm of King Hrolf has a longer recording after his wrath, because there are more circles in it then. | SO-8 |

## Showroom (to watch)

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `showroom_thorAttacks` | Thor shows his nine attacks one after the other: hammer (three ways), kick, thunder clap, thunder quake, hammer throw, shockwave, lightning. | SH-1 |
| ✔ | `showroom_weaponsFlyingOutAndBack` | Mjolnir and the Leviathan Axe fly out, hit a dummy and come back into the hand. | SH-2 |
| ✔ | `showroom_stuckSpears` | Draupnir spears stick in a husk, a cow, a Draugr, Thor and a wooden wall, and then explode. | SH-3 |
| ✔ | `showroom_draugrAndHelWalkerAttacks` | A Draugr and a Hel Walker hit a dummy again and again. | SH-4 |
| ✔ | `showroom_brokAndSindri` | Brok and Sindri stand next to each other and look at you when you come close. | SH-5 |

## The test equipment itself

| | Test | What should happen | Promise |
|---|---|---|---|
| ✔ | `equipment_playerTakesFallDamage` | A test player falls and gets hurt like a real one (a 10 block fall costs about 7 health). |  |
| ✔ | `equipment_playerIsKnockedBack` | A test player is pushed away by a hit, also by another player's hit, which only the client is told about. |  |
| ✔ | `equipment_shieldBlocksOnlyTheFront` | Holding a vanilla shield blocks a hit from the front, but not from behind. |  |
| ✔ | `equipment_playerLifeCycle` | A test player can place blocks, hears sounds, dies, respawns healthy and can reconnect with the same items. |  |
