package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.core.networking.packets.ThorPlayMusicS2CPacket;
import com.deriys.divinerelics.core.networking.packets.ThorStopMusicS2CPacket;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.thor.ThorDefeat;
import com.deriys.divinerelics.thor.ThorMusic;
import io.netty.buffer.Unpooled;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Thor's coming and going: Divine Mead, the 27 seconds of his arrival, the storm, the boss bar and the music, and what is
 * left when he dies. How he fights is checked in {@link ThorFightTests}.
 * <p>
 * Almost every test here has a batch of its own, because Thor changes things for the whole world (weather, difficulty) and
 * because his music and boss bar reach the neighbouring arenas. After each batch the world is calm again.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class ThorSummoningTests {

    /**
     * WHAT: Right-clicking the ground with Divine Mead brings Thor, and the mead is gone.
     * WHY: TH-1 (Guide).
     * HOW: A player clicks the arena floor with one mead. Before the click there must be no Thor, afterwards exactly one.
     */
    @GameTest(template = Arena.LARGE, batch = "thorMead")
    public static void thor_comesWhenMeadIsUsedOnTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("summoner", 0, 0, -4);
        player.hold(DRItems.DIVINE_MEAD.get());
        arena.after(20, () -> {
            arena.expect(arena.find(ThorEntity.class).isEmpty(), "Thor should not come before the mead is used");
            useMead(arena, player);
        });
        arena.after(25, () -> {
            int thors = arena.find(ThorEntity.class).size();
            arena.expect(thors == 1, "Exactly one Thor should have come, but there are " + thors);
            arena.expect(player.getMainHandItem().isEmpty(), "The mead should be used up, but the player still holds " + player.getMainHandItem());
            arena.succeed();
        });
    }

    /**
     * WHAT: On Peaceful Thor does not come. The player is told that something keeps him away, and keeps the mead.
     * WHY: TH-2 (Text: "something seems to prevent Thor from emerging").
     * HOW: The same mead is used on Peaceful (nobody comes, a chat line appears) and then on Normal (now he comes).
     */
    @GameTest(template = Arena.LARGE, batch = "thorPeaceful")
    public static void thor_staysAwayOnPeaceful(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("pacifist", 0, 0, -4);
        player.hold(DRItems.DIVINE_MEAD.get());
        arena.level().getServer().setDifficulty(Difficulty.PEACEFUL, true);
        player.clearMailbox();
        useMead(arena, player);
        arena.after(40, () -> {
            arena.expect(arena.find(ThorEntity.class).isEmpty(), "Thor should not come on Peaceful");
            arena.expect(player.getMainHandItem().is(DRItems.DIVINE_MEAD.get()), "The player should keep the mead on Peaceful, but holds " + player.getMainHandItem());
            arena.expect(player.chat().stream().anyMatch(line -> line.contains("Thor")), "The player should be told that Thor cannot come, but the chat shows " + player.chat());
            arena.level().getServer().setDifficulty(Difficulty.NORMAL, true);
            useMead(arena, player);
        });
        arena.after(45, () -> {
            arena.expect(arena.find(ThorEntity.class).size() == 1, "The same mead should work on Normal");
            arena.succeed();
        });
    }

    /**
     * WHAT: Thor's arrival brings a thunderstorm with lightning strikes.
     * WHY: TH-3 (Changes).
     * HOW: The weather is fine at first. Then Thor is summoned; shortly before he lands (after 26 seconds) it must be thundering
     * and lightning must have struck at least five times (an ordinary thunderstorm brings one or two bolts in this time). Lightning
     * is counted in the whole world, not only near Thor.
     * The bolts strike 50 to 99 blocks away from Thor in both directions, on purpose: a storm that gathers all around (TH-3, Decision).
     */
    @GameTest(template = Arena.LARGE, batch = "thorStorm", timeoutTicks = 700)
    public static void thorArrival_bringsThunderstorm(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("stormwatcher", 0, 0, -4);
        player.hold(DRItems.DIVINE_MEAD.get());
        LightningCounter lightning = new LightningCounter();
        MinecraftForge.EVENT_BUS.register(lightning);
        arena.after(60, () -> {
            arena.expect(!arena.level().isRaining() && !arena.level().isThundering() && lightning.strikes == 0, "The weather should be fine before Thor is summoned");
            useMead(arena, player);
        });
        arena.after(60 + 520, () -> {
            MinecraftForge.EVENT_BUS.unregister(lightning);
            arena.expect(arena.level().isThundering(), "There should be a thunderstorm while Thor arrives");
            arena.expect(lightning.strikes >= 5, "Lightning should strike several times while Thor arrives, but it struck " + lightning.strikes + " times");
            arena.succeed();
        });
    }

    /**
     * WHAT: While Thor arrives, his boss bar fills evenly from 0 to 100 %. That takes about 27 seconds.
     * WHY: TH-3 (Changes).
     * HOW: Follows the bar on the summoner's screen: nearly empty at first, half full after half the time, never going
     * back, and full between 26 and 28.5 seconds (520 and 570 ticks).
     */
    @GameTest(template = Arena.LARGE, batch = "thorBossBar", timeoutTicks = 700)
    public static void thorArrival_fillsBossBar(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("barwatcher", 0, 0, -4);
        player.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, player);
        float[] last = {0};
        arena.after(3, () -> {
            BossBar bar = BossBar.seenBy(player);
            arena.expect(bar.visible() && bar.progress() < 0.05F, "The bar should appear nearly empty, but " + bar);
            arena.everyTick(() -> {
                float progress = BossBar.seenBy(player).progress();
                arena.expect(progress >= last[0], "The bar should never go back, but went from " + last[0] + " to " + progress);
                last[0] = progress;
            });
        });
        arena.after(275, () -> arena.expectNear(last[0], 0.5, 0.05, "The bar at half-time"));
        arena.after(520, () -> arena.expect(last[0] < 1, "The bar should not be full before 26 seconds"));
        arena.after(570, () -> {
            arena.expect(last[0] == 1, "The bar should be full after 28.5 seconds, but shows " + last[0]);
            arena.succeed();
        });
    }

    /**
     * WHAT: While he arrives, Thor cannot be hurt and hurts nobody.
     * WHY: TH-3 (Changes).
     * HOW: Every second during the arrival he is hit with a sword (at first he floats above the ground, but the test player's arm is
     * long enough), and the player stays near the landing spot. Neither may lose health before 540 ticks. After the arrival
     * the same sword must hurt him.
     */
    @GameTest(template = Arena.LARGE, batch = "thorArrival", timeoutTicks = 800)
    public static void thorArrival_makesHimInvulnerableAndHarmless(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("impatient", 0, 0, -3);
        tough(player);
        player.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, player);
        arena.after(5, () -> {
            ThorEntity thor = arena.find(ThorEntity.class).get(0);
            float full = thor.getHealth();
            player.hold(Items.DIAMOND_SWORD);
            for (int tick = 20; tick <= 535; tick += 20) {
                arena.after(tick, () -> {
                    player.leftClick(thor);
                    arena.expect(thor.getHealth() == full, "Thor should not be hurt while he arrives, but lost " + TestPlayer.lost(thor, full) + " health after " + arena.time() + " ticks");
                    arena.expect(player.getHealth() == 1000, "Nobody should be hurt while Thor arrives, but the player lost " + TestPlayer.lost(player, 1000) + " health after " + arena.time() + " ticks");
                });
            }
            arena.after(575, () -> {
                player.leftClick(thor);
                arena.expect(thor.getHealth() < full, "After his arrival the sword should hurt Thor");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Thor lands with a shockwave that hurts everybody around him and throws them back; then he starts to fight.
     * WHY: TH-4 (Changes).
     * HOW: Three dummies stand 4 blocks from the landing spot on different sides, one 17 blocks away. On landing all three
     * must be hurt in the same moment and be thrown outwards, the far one must not be hurt. Within ten seconds after that
     * Thor must hit the summoner hard (15 health at once; lightning and the shockwave do less than that).
     * How far the shockwave reaches is not promised anywhere, so 4 and 17 blocks only stand for "near" and "far". QUESTION to the
     * author: besides the shockwave, lightning strikes every creature within 12 blocks, and each bolt also hurts whoever stands up to
     * 3 blocks beside it, so a crowd is hurt up to 15 blocks away. Is that intended?
     */
    @GameTest(template = Arena.LARGE, batch = "thorArrival", timeoutTicks = 900)
    public static void thorArrival_endsWithShockwaveAndFight(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("landing", 0, 0, -4);
        tough(player);
        player.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, player);
        List<Husk> near = List.of(arena.dummy(4, 0, 0, 1000), arena.dummy(-4, 0, 0, 1000), arena.dummy(0, 0, 4, 1000));
        Husk far = arena.dummy(0, 0, 17, 1000);
        near.forEach(husk -> husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 10000))); // lightning sets the floor on fire
        arena.after(500, () -> {
            arena.expect(near.stream().allMatch(husk -> husk.getHealth() == 1000), "Nobody should be hurt before Thor lands");
            arena.when(() -> near.stream().anyMatch(husk -> husk.getHealth() < 1000), () -> {
                long hurt = near.stream().filter(husk -> husk.getHealth() < 1000).count();
                arena.expect(hurt == 3, "The shockwave should hurt all three dummies near him in the same moment, but hurt " + hurt);
                arena.expect(far.getHealth() == 1000, "The shockwave should not reach a dummy 17 blocks away");
                arena.expect(arena.time() < 580, "Thor should land after about 550 ticks, not after " + arena.time());
                arena.after(15, () -> {
                    for (Husk husk : near) {
                        double distance = arena.relative(husk.position()).horizontalDistance();
                        arena.expect(distance > 5, "The shockwave should throw the dummies back from 4 blocks, but one is only " + distance + " blocks away");
                    }
                });
                float[] health = {player.getHealth()};
                boolean[] fights = {false};
                arena.everyTick(() -> {
                    fights[0] |= health[0] - player.getHealth() >= 15;
                    health[0] = player.getHealth();
                });
                arena.after(200, () -> {
                    arena.expect(fights[0], "Thor should attack the summoner within ten seconds after landing");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Thor falls out of the sky with the hammer raised, lands exactly when his bar is full, stays down on one knee for a moment and only starts to fight when he has got up.
     * WHY: TH-30 (Decision).
     * HOW: Follows the arrival tick by tick. He must be invisible until one and a half seconds before the landing, then fall for 30 ticks with Mjölnir in his hand, turned to the
     * summoner. He must become vulnerable in the tick in which he lands. In the 45 ticks after that he must neither attack nor leave his place, although the summoner stands close.
     * The same is done with a Thor who is saved and loaded in the middle of his fall.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFall", timeoutTicks = 800)
    public static void thorArrival_fallsLandsAndGetsUp(GameTestHelper helper) {
        followArrival(Arena.of(helper), false);
    }

    /** WHAT, WHY and HOW: see above; this is the Thor who is loaded again while he falls. */
    @GameTest(template = Arena.LARGE, batch = "thorFallReload", timeoutTicks = 800)
    public static void thorArrival_fallGoesOnAfterReload(GameTestHelper helper) {
        followArrival(Arena.of(helper), true);
    }

    private static void followArrival(Arena arena, boolean reload) {
        TestPlayer player = arena.player("witness", 0, 0, -6);
        tough(player);
        player.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, player);
        int[] landedAt = {0};
        boolean[] reloaded = {!reload};
        arena.after(3, () -> arena.everyTick(() -> {
            ThorEntity thor = arena.find(ThorEntity.class).get(0);
            int untilLanding = ThorEntity.INVULNERABLE_TICKS - thor.tickCount;
            boolean arrives = thor.isAttacking() && thor.getAttackState() == ThorAttackState.ARRIVAL;
            if (untilLanding > 30) {
                arena.expect(thor.isInvisible() && !arrives, "Nobody should see Thor " + untilLanding + " ticks before he lands");
            } else if (untilLanding > 0) {
                arena.expect(!thor.isInvisible() && arrives, "Thor should be seen falling " + untilLanding + " ticks before he lands");
                arena.expect(!thor.isSummoningComplete(), "Thor should be invulnerable until he lands");
                arena.expect(untilLanding > 25 || thor.hasMjolnirInHands(), "Thor should fall with Mjolnir in his hand");
                arena.expectNear(thor.ticksUntilLanding(0), untilLanding, 1.01, "Ticks left of his fall");
                Vec3 forward = Vec3.directionFromRotation(0, thor.getYRot());
                arena.expect(forward.dot(player.position().subtract(thor.position()).normalize()) > 0.9, "Thor should fall towards the summoner");
                arena.expectNear(arena.relative(thor.position()).y, 0, 0.6, "Height of the place where he lands");
                if (!reloaded[0] && untilLanding == 14) {
                    reloaded[0] = true;
                    reload(arena, thor);
                }
            } else {
                if (landedAt[0] == 0) {
                    landedAt[0] = arena.time();
                    arena.expect(untilLanding == 0 && thor.isSummoningComplete(), "Thor should be there in the tick in which he lands");
                    arena.expectNear(arena.time(), 549, 5, "Tick of the landing");
                }
                int since = arena.time() - landedAt[0];
                if (since < 45) {
                    arena.expect(arrives, "Thor should still be getting up " + since + " ticks after the landing, but does " + thor.getAttackState());
                    arena.expect(arena.relative(thor.position()).horizontalDistance() < 0.8, "Thor should stay where he landed, but is at " + arena.relative(thor.position()));
                } else if (since > 50) {
                    arena.expect(!arrives, "Thor should have got up by now");
                    if (thor.isAttacking()) {
                        arena.succeed();
                    }
                }
            }
        }));
        arena.after(780, () -> arena.expect(false, "Thor should have started to fight by now"));
    }

    /**
     * WHAT: Leaving the area (or the game) while Thor arrives does not start his arrival all over again: it goes on where it was.
     * WHY: TH-18 (Changes).
     * HOW: After 300 ticks, a little more than half of his arrival, Thor is saved, removed and loaded again, as it happens to every creature in an unloaded
     * area. The boss bar must stay above half, Thor must still be invulnerable, and he must land on time.
     */
    @GameTest(template = Arena.LARGE, batch = "thorReload", timeoutTicks = 1100)
    public static void thorArrival_continuesAfterReload(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("commuter", 0, 0, -4);
        tough(player);
        player.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, player);
        arena.after(300, () -> {
            float before = BossBar.seenBy(player).progress();
            arena.expect(before > 0.5F, "Before the reload the bar should be more than half full, but shows " + before);
            ThorEntity thor = reload(arena, arena.find(ThorEntity.class).get(0));
            arena.after(5, () -> {
                BossBar bar = BossBar.seenBy(player);
                float health = thor.getHealth();
                player.hold(Items.DIAMOND_SWORD);
                player.leftClick(thor);
                arena.expect(thor.getHealth() == health, "Thor should still be invulnerable after the reload");
                arena.expect(bar.visible() && bar.progress() >= before, "The arrival should go on at " + before + " after the reload, but " + bar);
            });
            arena.after(290, () -> {
                BossBar bar = BossBar.seenBy(player);
                arena.expect(bar.progress() == 1, "Thor should have arrived by now, but " + bar);
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: When Thor is beaten, his boss bar disappears and the fight music stops at once. The storm goes with him.
     * WHY: TH-16 (Changes, Decision).
     * HOW: Thor is summoned. After his landing a second player joins, and bar, music and storm must be there. Then the first player
     * strikes him down. Six seconds later the bar must be gone for both, and every piece of his music that was
     * started must have been stopped for both, but the storm must still rage. Six seconds after he has left (rain fades out slowly) the weather must be fine.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDeath", timeoutTicks = 1100)
    public static void thorDeath_endsBossBarMusicAndStorm(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("victor", 0, 0, -4);
        tough(player);
        player.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, player);
        TestPlayer[] latecomer = {null};
        arena.after(570, () -> latecomer[0] = arena.player("latecomer", 12, 0, -4));
        arena.after(600, () -> {
            List<TestPlayer> audience = List.of(player, latecomer[0]);
            latecomer[0].setGameMode(GameType.CREATIVE); // Thor should not kill him
            audience.forEach(listener -> expectAudience(arena, listener, "During the fight " + listener.getScoreboardName()));
            arena.expect(arena.level().isThundering(), "During the fight the storm should rage");
            ThorEntity thor = arena.find(ThorEntity.class).get(0);
            thor.setHealth(1);
            player.hold(Items.DIAMOND_SWORD);
            arena.after(3, () -> {
                List<Integer> stopsBefore = audience.stream().map(listener -> listener.messages(ThorStopMusicS2CPacket.class).size()).toList();
                List<Integer> musicBefore = audience.stream().map(listener -> listener.messages(ThorPlayMusicS2CPacket.class).size()).toList();
                player.leftClick(thor);
                arena.expect(thor.isDeadOrDying(), "The last blow should kill Thor");
                arena.after(120, () -> {
                    for (int i = 0; i < audience.size(); i++) {
                        TestPlayer listener = audience.get(i);
                        String who = " (" + listener.getScoreboardName() + ")";
                        arena.expect(!BossBar.seenBy(listener).visible(), "The boss bar should be gone after Thor's death" + who);
                        Set<String> stillPlaying = startedMusic(listener);
                        stillPlaying.removeAll(stoppedMusic(listener, stopsBefore.get(i)));
                        arena.expect(stillPlaying.isEmpty(), "The music should stop when Thor is beaten, but this goes on: " + stillPlaying + who);
                    }
                    arena.expect(audience.stream().map(listener -> listener.messages(ThorPlayMusicS2CPacket.class).size()).toList().equals(musicBefore), "No new fight music should start after Thor's death");
                    arena.expect(arena.level().isThundering() && arena.level().isRaining(), "The storm should rage until Thor leaves");
                });
                arena.after(ThorDefeat.LEAVES + 120, () -> {
                    arena.expect(!arena.level().isThundering() && !arena.level().isRaining(), "The storm should end when Thor leaves");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Everybody near Thor hears the fight music and sees his boss bar, also those who come later. Far away nobody is bothered.
     * WHY: TH-20 (Changes).
     * HOW: The summoner, a player who joins in the middle of the arrival and one who joins during the fight stand in the
     * arena, a fourth player is 300 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = "thorAudience", timeoutTicks = 900)
    public static void thor_musicAndBossBarReachEverybodyNearby(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer summoner = arena.player("summoner", 0, 0, -4);
        TestPlayer farAway = arena.player("faraway", 300, 100, 0);
        farAway.setNoGravity(true);
        tough(summoner);
        summoner.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, summoner);
        arena.after(20, () -> expectAudience(arena, summoner, "The summoner"));
        arena.after(300, () -> {
            TestPlayer second = arena.player("second", 6, 0, -4);
            tough(second);
            // While Thor arrives the intro is playing; who missed its start gets the music with the landing.
            arena.after(300, () -> expectAudience(arena, second, "The player who came during the arrival"));
        });
        arena.after(700, () -> {
            TestPlayer third = arena.player("third", -6, 0, -4);
            tough(third);
            arena.after(20, () -> {
                expectAudience(arena, third, "The player who came during the fight");
                arena.expect(startedMusic(farAway).isEmpty() && !BossBar.seenBy(farAway).visible(), "300 blocks away there should be neither music nor boss bar");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever hears the music from his arrival on hears it to its end. Only then it goes on, and again when that is over.
     * WHY: TH-20 (Decision).
     * HOW: Next to the summoner a second player stands 58 blocks away. After the landing neither may have been told to play anything new. Then the music
     * has suddenly come to its end: both have to hear the loop, once, and the same again when that is over.
     */
    @GameTest(template = Arena.LARGE, batch = "thorMusic", timeoutTicks = 900)
    public static void thor_musicIsNotReplayedBeforeItsEnd(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer summoner = arena.player("summoner", 0, 0, -4);
        TestPlayer listener = arena.player("listener", 0, 58, -4);
        listener.setNoGravity(true);
        List<TestPlayer> audience = List.of(summoner, listener);
        audience.forEach(ThorSummoningTests::tough);
        summoner.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, summoner);
        arena.after(600, () -> {
            ThorEntity thor = arena.find(ThorEntity.class).get(0);
            arena.expect(thor.isSummoningComplete(), "Set-up: Thor should have arrived");
            audience.forEach(player -> {
                arena.expect(!startedMusic(player).isEmpty(), "Set-up: " + player.getScoreboardName() + " should have heard the music begin");
                arena.expect(player.messages(ThorPlayMusicS2CPacket.class).isEmpty(), "Thor's landing should not start the music again for the " + player.getScoreboardName());
            });
            for (int round = 1; round <= 2; round++) {
                int loops = round;
                arena.after(10 * round, ThorSummoningTests::musicIsOver);
                arena.after(10 * round + 8, () -> audience.forEach(player -> arena.expect(player.messages(ThorPlayMusicS2CPacket.class).size() == loops,
                        "After the end of " + loops + " recordings the " + player.getScoreboardName() + " was told to play " + player.messages(ThorPlayMusicS2CPacket.class).size() + " new ones")));
            }
            arena.after(30, arena::succeed);
        });
    }

    /**
     * WHAT: Whoever is away from Thor when the music comes to its end is not told to play anything there. When they come back it goes on. After a journey through another dimension, where every
     * game falls silent, it starts again at once.
     * WHY: TH-20.
     * HOW: A player who can't be hurt sees Thor in the middle of his fight and hears the loop. They go 300 blocks away, and there the music ends. A second later they must have been told nothing
     * new; back with him they hear the loop again. Then they go to the Nether and come back.
     */
    @GameTest(template = Arena.LARGE, batch = "thorMusicAway", timeoutTicks = 300)
    public static void thor_musicDoesNotFollowThoseWhoAreAway(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("wanderer", 0, 0, -6);
        player.setInvulnerable(true);
        player.setNoGravity(true);
        Vec3 home = player.position();
        inTheFight(arena, 0, 6);
        arena.after(20, () -> {
            expectLoops(arena, player, 1, "Set-up: near Thor");
            player.moveTo(home.x + 300, home.y + 100, home.z, 0, 0);
        });
        arena.after(50, ThorSummoningTests::musicIsOver);
        arena.after(70, () -> {
            arena.expect(!BossBar.seenBy(player).visible(), "Set-up: 300 blocks away Thor should be out of sight");
            expectLoops(arena, player, 1, "Far away from Thor, when the music had ended,");
            player.moveTo(home.x, home.y, home.z, 0, 0);
        });
        arena.after(100, () -> {
            expectLoops(arena, player, 2, "Back with Thor");
            player.travelTo(arena.level().getServer().getLevel(Level.NETHER), new Vec3(home.x, 100, home.z));
        });
        arena.after(130, () -> {
            expectLoops(arena, player, 2, "In the Nether");
            player.travelTo(arena.level(), home);
        });
        arena.after(170, () -> {
            expectLoops(arena, player, 3, "Back from the Nether");
            arena.succeed();
        });
    }

    /**
     * WHAT: Of two Thors at once one hears only one music. When the one it belongs to is beaten, that of the other begins. Somebody who is on the death screen in that moment does not go on hearing it.
     * WHY: TH-16, TH-20.
     * HOW: A player and a second one, who then dies, see a Thor and hear his music. Another Thor joins, and nothing new may be played. The first Thor is beaten: both must be told to stop, and only
     * the living one hears the music of the other Thor.
     */
    @GameTest(template = Arena.LARGE, batch = "thorMusicTwo", timeoutTicks = 300)
    public static void thor_musicOfTwoFightsDoesNotMix(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("between", 0, 0, -6);
        TestPlayer dead = arena.player("fallen", 3, 0, -6);
        player.setInvulnerable(true);
        ThorEntity first = inTheFight(arena, -8, 8);
        arena.after(20, () -> {
            expectLoops(arena, player, 1, "Set-up: with the first Thor");
            expectLoops(arena, dead, 1, "Set-up: with the first Thor");
            inTheFight(arena, 8, 8);
            dead.kill();
        });
        arena.after(60, () -> {
            arena.expect(dead.isRemoved(), "Set-up: on the death screen the player should be out of the world");
            expectLoops(arena, player, 1, "With two Thors");
            int stops = player.messages(ThorStopMusicS2CPacket.class).size();
            int stopsOfTheDead = dead.messages(ThorStopMusicS2CPacket.class).size();
            first.kill();
            arena.after(10, () -> {
                arena.expect(!stoppedMusic(player, stops).isEmpty() && !stoppedMusic(dead, stopsOfTheDead).isEmpty(), "The music of the beaten Thor should stop for both, also on the death screen");
                expectLoops(arena, player, 2, "When the first Thor is beaten, with the other one");
                expectLoops(arena, dead, 1, "On the death screen");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever runs away from one Thor and beats another one hears no music any more, although it was still that of the first.
     * WHY: TH-16.
     * HOW: A player hears the music of a Thor, who is then 300 blocks away from them. Another Thor stands there, and the music just goes on. When he is beaten it must stop, and nothing may start.
     */
    @GameTest(template = Arena.LARGE, batch = "thorMusicFlight", timeoutTicks = 200)
    public static void thor_musicOfAnotherThorStopsAsWell(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("runaway", 0, 0, -6);
        player.setInvulnerable(true);
        ThorEntity first = inTheFight(arena, 0, 6);
        arena.after(20, () -> {
            expectLoops(arena, player, 1, "Set-up: with the first Thor");
            first.moveTo(first.getX() + 300, first.getY() + 100, first.getZ());
            first.setNoGravity(true);
        });
        arena.after(40, () -> {
            arena.expect(!BossBar.seenBy(player).visible(), "Set-up: the first Thor should be out of sight");
            ThorEntity second = inTheFight(arena, 0, 6);
            arena.after(20, () -> {
                expectLoops(arena, player, 1, "With the second Thor");
                int stops = player.messages(ThorStopMusicS2CPacket.class).size();
                second.kill();
                arena.after(10, () -> {
                    arena.expect(!stoppedMusic(player, stops).isEmpty(), "When the second Thor is beaten the music should stop");
                    expectLoops(arena, player, 1, "After the second Thor");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: A player who leaves the game during the fight and joins again sees Thor's boss bar and hears the music again.
     * WHY: TH-20 (Changes).
     * HOW: A player summons Thor and reconnects during the fight, after 700 ticks. Everything on his screen is new then; one
     * second later bar and music must be back.
     */
    @GameTest(template = Arena.LARGE, batch = "thorReconnect", timeoutTicks = 900)
    public static void thor_musicAndBossBarAreBackAfterReconnect(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("returning", 0, 0, -4);
        tough(player);
        player.hold(DRItems.DIVINE_MEAD.get());
        useMead(arena, player);
        arena.after(700, () -> {
            expectAudience(arena, player, "The player");
            TestPlayer again = player.reconnect();
            arena.after(20, () -> {
                expectAudience(arena, again, "The player who came back");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Thor has 600 health and never vanishes by himself: not when all players are far away, not on Peaceful.
     * WHY: TH-19 (Setting; he can only be summoned).
     * HOW: The only player is 150 blocks above him, where normal monsters vanish at once, and later the world becomes
     * Peaceful. Each time a husk next to him must vanish (this shows the conditions are right) and Thor must stay.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDespawn", timeoutTicks = 200)
    public static void thor_has600HealthAndNeverDespawns(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("skywatcher", 0, 150, 0);
        player.setNoGravity(true);
        // Not with arena.spawn: that would already protect the mobs from vanishing.
        ThorEntity thor = arena.add(at(arena, DREntityTypes.THOR.get(), 0, 0));
        thor.setSummoningComplete(true);
        Husk forgotten = arena.add(at(arena, EntityType.HUSK, 8, 8));
        arena.after(60, () -> {
            arena.expectNear(thor.getHealth(), 600, 0.01, "Thor's health");
            arena.expect(forgotten.isRemoved(), "Test set-up: a normal monster should have vanished");
            arena.expect(!thor.isRemoved(), "Thor should not vanish because all players are far away");
            Husk monster = arena.dummy(8, 0, 8, 20);
            arena.level().getServer().setDifficulty(Difficulty.PEACEFUL, true);
            arena.after(60, () -> {
                arena.expect(monster.isRemoved(), "Test set-up: on Peaceful a normal monster should have vanished");
                arena.expect(!thor.isRemoved(), "Thor should not vanish on Peaceful");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- calm after the storm

    static void calm(ServerLevel level) {
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.setWeatherParameters(20000000, 20000000, false, false);
        level.setRainLevel(0);
        level.setThunderLevel(0);
    }

    @AfterBatch(batch = "thorMead")
    public static void calmAfterMead(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorPeaceful")
    public static void calmAfterPeaceful(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorStorm")
    public static void calmAfterStorm(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorBossBar")
    public static void calmAfterBossBar(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorArrival")
    public static void calmAfterArrival(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorFall")
    public static void calmAfterFall(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorFallReload")
    public static void calmAfterFallReload(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorReload")
    public static void calmAfterReload(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorDeath")
    public static void calmAfterDeath(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorAudience")
    public static void calmAfterAudience(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorReconnect")
    public static void calmAfterReconnect(ServerLevel level) {
        calm(level);
    }

    @AfterBatch(batch = "thorDespawn")
    public static void calmAfterDespawn(ServerLevel level) {
        calm(level);
    }

    // ---------------------------------------------------------------- helpers

    /** Right-clicks the middle of the arena floor with the held mead, like a player summoning Thor. */
    private static void useMead(Arena arena, TestPlayer player) {
        player.face(arena.at(0, 0, 0));
        player.rightClickBlock(arena.block(0, -1, 0), Direction.UP);
    }

    /** Gives a player 1000 health, enough to survive Thor for a while without armor. */
    static void tough(TestPlayer player) {
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
    }

    /** A new, normal mob for this place, not yet in the world. */
    private static <M extends Mob> M at(Arena arena, EntityType<M> type, double x, double z) {
        M mob = type.create(arena.level());
        Vec3 pos = arena.at(x, 0, z);
        mob.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return mob;
    }

    /** What happens to a creature when its area is unloaded and loaded again: it is written to disk and made anew from that. */
    @SuppressWarnings("unchecked")
    static <E extends Entity> E reload(Arena arena, E entity) {
        CompoundTag saved = new CompoundTag();
        entity.save(saved);
        entity.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        Entity loaded = EntityType.loadEntityRecursive(saved, arena.level(), created -> created);
        arena.level().addLegacyChunkEntities(Stream.of(loaded));
        return (E) loaded;
    }

    private static void expectAudience(Arena arena, TestPlayer player, String who) {
        arena.expect(BossBar.seenBy(player).visible(), who + " should see Thor's boss bar");
        arena.expect(!startedMusic(player).isEmpty(), who + " should hear the fight music");
    }

    /** A Thor who has long arrived, but does not move. */
    private static ThorEntity inTheFight(Arena arena, double x, double z) {
        ThorEntity thor = at(arena, DREntityTypes.THOR.get(), x, z);
        thor.setSummoningComplete(true); // before he comes into the world: otherwise his arrival begins
        thor.setNoAi(true);
        return arena.add(thor);
    }

    private static void expectLoops(Arena arena, TestPlayer player, int loops, String when) {
        int heard = player.messages(ThorPlayMusicS2CPacket.class).size();
        arena.expect(heard == loops, when + " the loop should have been started " + loops + " times for " + player.getScoreboardName() + ", but it was " + heard);
    }

    /** All music of fights with Thor comes to its end now instead of in some minutes. */
    private static void musicIsOver() {
        Map<UUID, Object> playing = ObfuscationReflectionHelper.getPrivateValue(ThorMusic.class, null, "PLAYING");
        playing.replaceAll((player, recording) -> {
            try {
                Constructor<?> constructor = recording.getClass().getDeclaredConstructor(UUID.class, long.class);
                constructor.setAccessible(true);
                return constructor.newInstance(UUID.randomUUID(), 0L);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** Thor's fight music that was started on the player's client: the record as from a jukebox, or the endless version. */
    private static Set<String> startedMusic(TestPlayer player) {
        Set<String> music = new HashSet<>();
        int record = Item.getId(DRItems.THOR_FIGHT_MUSIC_DISC.get());
        if (player.packets(ClientboundLevelEventPacket.class).stream().anyMatch(event -> event.getType() == LevelEvent.SOUND_PLAY_RECORDING && event.getData() == record)) {
            music.add(DRSounds.THOR_FIGHT_MUSIC.get().getLocation().toString());
        }
        for (ThorPlayMusicS2CPacket message : player.messages(ThorPlayMusicS2CPacket.class)) {
            FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.buffer());
            message.toBytes(data);
            music.add(data.readResourceLocation().toString());
        }
        return music;
    }

    /** Fight music the player's client was told to stop, without the first {@code skip} of these messages. */
    private static Set<String> stoppedMusic(TestPlayer player, int skip) {
        Set<String> music = new HashSet<>();
        List<ThorStopMusicS2CPacket> messages = player.messages(ThorStopMusicS2CPacket.class);
        for (ThorStopMusicS2CPacket message : messages.subList(skip, messages.size())) {
            FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.buffer());
            message.toBytes(data);
            ResourceLocation sound = data.readResourceLocation();
            music.add(sound.toString());
        }
        return music;
    }

    /** Counts lightning in the whole world while it is registered. */
    public static final class LightningCounter {
        private int strikes;

        @SubscribeEvent
        public void onEntityJoin(EntityJoinLevelEvent event) {
            if (event.getEntity() instanceof LightningBolt) {
                this.strikes++;
            }
        }
    }

    /** The boss bars on a player's screen right now. */
    private static final class BossBar implements ClientboundBossEventPacket.Handler {
        private final Map<UUID, Float> bars = new HashMap<>();

        static BossBar seenBy(TestPlayer player) {
            BossBar bar = new BossBar();
            player.packets(ClientboundBossEventPacket.class).forEach(packet -> packet.dispatch(bar));
            return bar;
        }

        boolean visible() {
            return !this.bars.isEmpty();
        }

        /** How full the bar is, from 0 to 1; 0 if there is none. */
        float progress() {
            return this.bars.values().stream().max(Float::compare).orElse(0.0F);
        }

        @Override
        public String toString() {
            return this.visible() ? "the bar shows " + this.bars.values() : "there is no bar";
        }

        @Override
        public void add(UUID id, Component name, float progress, BossEvent.BossBarColor color, BossEvent.BossBarOverlay overlay, boolean darkenScreen, boolean playMusic, boolean fog) {
            this.bars.put(id, progress);
        }

        @Override
        public void remove(UUID id) {
            this.bars.remove(id);
        }

        @Override
        public void updateProgress(UUID id, float progress) {
            this.bars.put(id, progress);
        }
    }
}
