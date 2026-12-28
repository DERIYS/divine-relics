package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.entities.client.render.ReturnPose;
import com.deriys.divinerelics.leviathan.AxePose;
import com.deriys.divinerelics.recall.ReturnFlight;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.gametest.support.WayBack;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.init.DRSounds;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The Leviathan Axe: freezing by hand and by throwing, charging, calling it back, its way back through blocks and
 * creatures, and that its owner can never lose it (promises LA-1 to LA-8 and LA-10). LA-9, the setting for the return speed, has
 * no test: the mod reads the setting only once, when the game starts, and a test cannot restart the game.
 * <p>
 * "Cold" in these tests is Minecraft's own freezing, the same that powder snow causes: the victim is slower, players see
 * ice at the edge of the screen, and a creature that is frozen through shivers and loses health.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class LeviathanAxeTests {
    private static final String BATCH = "leviathanAxe";
    /**
     * For tests that watch the axe on a player's screen. They run without the others, because Minecraft forgets to tell everybody about a change of a thing if somebody else
     * comes into sight of it in the very same tick, and in other tests players are sent from place to place.
     */
    private static final String ON_SCREENS = "leviathanAxeOnScreens";
    /** The axe needs 10 ticks; two more make sure that the throw itself never fails in tests about something else. */
    private static final int CHARGED = 12;

    // ---------------------------------------------------------------- freezing

    /**
     * WHAT: Every hit with the axe freezes a mob, and each further hit makes the freezing last longer.
     * WHY: LA-1 (Guide, author's decision). Mobs were asked for explicitly.
     * HOW: Three husks are hit once, twice and three times. The test counts how long each one stays cold after its last
     * hit. A fourth husk, hit with a diamond axe, must not get cold at all.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 400)
    public static void leviathanAxe_everyMeleeHitFreezesMobsLonger(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        everyHitFreezesLonger(arena, List.of(arena.dummy(-3, 0, 3, 200), arena.dummy(0, 0, 3, 200), arena.dummy(3, 0, 3, 200), arena.dummy(0, 0, -3, 200)));
    }

    /**
     * WHAT: Every hit with the axe freezes a player, and each further hit makes the freezing last longer.
     * WHY: LA-1 (Guide, author's decision).
     * HOW: The same as for mobs, with four other players as victims.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 400)
    public static void leviathanAxe_everyMeleeHitFreezesPlayersLonger(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        everyHitFreezesLonger(arena, List.of(sturdyPlayer(arena, "once", -3, 3), sturdyPlayer(arena, "twice", 0, 3), sturdyPlayer(arena, "thrice", 3, 3), sturdyPlayer(arena, "control", 0, -3)));
    }

    private static void everyHitFreezesLonger(Arena arena, List<? extends LivingEntity> victims) {
        TestPlayer attacker = arena.player("kratos", 0, 0, 0);
        TestPlayer lumberjack = arena.player("lumberjack", 1, 0, -1);
        attacker.hold(axe());
        lumberjack.hold(Items.DIAMOND_AXE);
        int[] coldFor = new int[3];
        // 12 ticks lie between two hits: the time the axe needs to swing again, and more than Minecraft's protection after a hit.
        for (int round = 0; round < 3; round++) {
            for (int victim = round; victim < 3; victim++) {
                int hits = round + 1;
                LivingEntity target = victims.get(victim);
                boolean last = victim == round;
                int index = victim;
                arena.after(5 + 12 * round, () -> {
                    attacker.leftClick(target);
                    arena.expect(target.getHealth() < 199 && target.getTicksFrozen() > 0, "Hit number " + hits + " should hurt and freeze the victim, health is " + target.getHealth() + ", cold " + target.getTicksFrozen());
                    if (last) {
                        whenThawed(arena, target, ticks -> coldFor[index] = ticks);
                    }
                });
            }
        }
        arena.after(5, () -> {
            lumberjack.leftClick(victims.get(3));
            arena.expect(victims.get(3).getHealth() < 199 && victims.get(3).getTicksFrozen() == 0, "An ordinary axe should hurt but not freeze");
        });
        arena.when(() -> coldFor[0] > 0 && coldFor[1] > 0 && coldFor[2] > 0, () -> {
            arena.expect(coldFor[1] > coldFor[0] + 5 && coldFor[2] > coldFor[1] + 5, "More hits should freeze longer. Ticks until the victim was warm again after 1, 2 and 3 hits: "
                    + coldFor[0] + ", " + coldFor[1] + ", " + coldFor[2]);
            arena.succeed();
        });
    }

    /**
     * WHAT: One hit freezes for 30 ticks (one and a half seconds).
     * WHY: LA-1 (Setting: "Number of ticks a target is frozen upon being hit by the Leviathan Axe", Decision).
     * HOW: Hits a husk once and counts the ticks until it is warm again. (As in the test with the thrown axe, the old value of 60 that is left in
     * the settings file must not count.)
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_meleeHitFreezesFor30Ticks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer attacker = arena.player("kratos", 0, 0, 0);
        Husk victim = arena.dummy(0, 0, 2, 100);
        attacker.hold(axe());
        arena.after(5, () -> {
            attacker.leftClick(victim);
            whenThawed(arena, victim, ticks -> {
                arena.expectNear(ticks, 30, 3, "Ticks one hit keeps the target frozen");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: A hit that is blocked, dodged or bounces off does not freeze.
     * WHY: LA-2 (author's decision).
     * HOW: The axe strikes a player behind a raised shield, one with Bifrost Protection, one in creative mode, and Brok (whom
     * players cannot hurt): nobody may get cold. An ordinary player is frozen, but a second click in the same moment, which
     * Minecraft ignores, must not add anything. In the end the shield is lowered, and now that player freezes as well.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void leviathanAxe_hitsThatDoNotLandDoNotFreeze(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer attacker = arena.player("kratos", 0, 0, 0);
        attacker.hold(axe());
        TestPlayer blocker = sturdyPlayer(arena, "blocker", 0, 3);
        blocker.face(attacker.getEyePosition());
        blocker.hold(Items.SHIELD);
        blocker.rightClick();
        TestPlayer dodger = sturdyPlayer(arena, "dodger", 3, 0);
        dodger.addEffect(new MobEffectInstance(DREffects.BIFROST_PROTECTION.get(), 300));
        TestPlayer builder = sturdyPlayer(arena, "builder", -3, 0);
        builder.setGameMode(GameType.CREATIVE);
        AbstractVillager brok = arena.spawn(DREntityTypes.BROK.get(), 3, 0, -3);
        TestPlayer plain = sturdyPlayer(arena, "plain", 0, -3);
        arena.after(10, () -> {
            for (LivingEntity target : List.of(blocker, dodger, builder, brok)) {
                float before = target.getHealth();
                attacker.leftClick(target);
                String who = target.getName().getString();
                arena.expect(target.getHealth() == before, "Set-up: " + who + " should not have been hurt");
                arena.expect(target.getTicksFrozen() == 0, "The hit on " + who + " did not land, but it froze the target");
            }
            attacker.leftClick(plain);
            float health = plain.getHealth();
            int cold = plain.getTicksFrozen();
            arena.expect(health < 200 && cold > 0, "A normal hit should hurt and freeze");
            attacker.leftClick(plain);
            arena.expect(plain.getHealth() == health && plain.getTicksFrozen() == cold, "A second click right away does not hurt, so it should not freeze longer: cold was " + cold + " and is now " + plain.getTicksFrozen());
            blocker.release();
        });
        arena.after(25, () -> {
            attacker.leftClick(blocker);
            arena.expect(blocker.getHealth() < 200 && blocker.getTicksFrozen() > 0, "Without the shield the hit should land and freeze");
            arena.succeed();
        });
    }

    /**
     * WHAT: A thrown axe that is blocked or dodged does not freeze either.
     * WHY: LA-2 (author's decision).
     * HOW: Three axes are thrown side by side: at a player who has been holding up a Guardian Shield for a while (it can block
     * everything), at one with Bifrost Protection and at an unprotected one. Only the last one may be hurt and get cold.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void leviathanAxe_blockedOrDodgedThrowDoesNotFreeze(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer blocker = sturdyPlayer(arena, "blocker", -10, 6);
        TestPlayer dodger = sturdyPlayer(arena, "dodger", 0, 6);
        TestPlayer plain = sturdyPlayer(arena, "plain", 10, 6);
        blocker.look(180, 0);
        blocker.hold(DRItems.GUARDIAN_SHIELD.get());
        blocker.rightClick();
        dodger.addEffect(new MobEffectInstance(DREffects.BIFROST_PROTECTION.get(), 300));
        int[] coldest = new int[3];
        List<String> hits = new ArrayList<>(); // who hurt the blocker, and when: only the axe should even try
        int start = arena.time();
        arena.everyTick(() -> {
            if (blocker.hurtTime == blocker.hurtDuration && blocker.hurtTime > 0) {
                hits.add(blocker.getLastDamageSource() + " from " + (blocker.getLastDamageSource() == null ? null : blocker.getLastDamageSource().getDirectEntity()) + " in tick " + (arena.time() - start));
            }
            coldest[0] = Math.max(coldest[0], blocker.getTicksFrozen());
            coldest[1] = Math.max(coldest[1], dodger.getTicksFrozen());
            coldest[2] = Math.max(coldest[2], plain.getTicksFrozen());
        });
        arena.after(15, () -> {
            for (TestPlayer target : List.of(blocker, dodger, plain)) {
                TestPlayer thrower = arena.player("t_" + target.getName().getString(), arena.relative(target.position()).x, 0, -4);
                thrower.hold(axe());
                throwAt(arena, thrower, target.position().add(0, 1.2, 0), () -> { });
            }
        });
        arena.after(60, () -> {
            arena.expect(plain.getHealth() < 190 && coldest[2] > 0, "The unprotected player should be hurt and frozen, health " + plain.getHealth() + ", cold " + coldest[2]);
            arena.expect(blocker.getHealth() == 200, "Set-up: the shield should have blocked the axe, health " + blocker.getHealth() + ", hurt by " + hits);
            arena.expect(coldest[0] == 0, "The axe was blocked but still froze the player, cold " + coldest[0]);
            arena.expect(dodger.getHealth() == 200, "Set-up: the axe should have been dodged, health " + dodger.getHealth());
            arena.expect(coldest[1] == 0, "The axe was dodged but still froze the player, cold " + coldest[1]);
            arena.succeed();
        });
    }

    /**
     * WHAT: Thrown at an enemy far away, the axe deals 18 damage and freezes it.
     * WHY: LA-3 (Guide, Setting).
     * HOW: A player throws the axe at a husk 10 blocks away and compares its health before and after. A second husk three blocks
     * beside it must not notice anything.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void leviathanAxe_thrownDeals18DamageAndFreezes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer thrower = arena.player("kratos", 0, 0, -5);
        Husk victim = arena.dummy(0, 0, 5, 100);
        Husk bystander = arena.dummy(3, 0, 5, 100);
        thrower.hold(axe());
        throwAt(arena, thrower, victim.position().add(0, 1, 0), () -> arena.when(() -> victim.getHealth() < 100, () -> {
            arena.expectNear(100 - victim.getHealth(), 18, 0.5, "Damage of the thrown axe");
            arena.expect(victim.getTicksFrozen() > 0, "The thrown axe should freeze its target");
            arena.expect(bystander.getHealth() == 100 && bystander.getTicksFrozen() == 0, "The husk beside the target should not be touched");
            arena.succeed();
        }));
    }

    /**
     * WHAT: A hit with the thrown axe freezes for 200 ticks (10 seconds). For about 6 of them the victim is frozen through, which hurts.
     * WHY: LA-3 (Setting: "Number of ticks a target is frozen upon being hit by a thrown Leviathan Axe", Decision).
     * HOW: Throws the axe at a husk and counts the ticks until it is warm again, and for how many of them it was frozen through. (The settings file of
     * the test server also holds the old value of 400 under its old name, like the files of everybody who played an earlier version. It must
     * not count any more.)
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 600)
    public static void leviathanAxe_thrownFreezesFor200Ticks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer thrower = arena.player("kratos", 0, 0, -5);
        Husk victim = arena.dummy(0, 0, 5, 200);
        thrower.hold(axe());
        int[] frozenThrough = {0};
        arena.everyTick(() -> frozenThrough[0] += victim.isFullyFrozen() ? 1 : 0);
        throwAt(arena, thrower, victim.position().add(0, 1, 0), () -> arena.when(() -> victim.getTicksFrozen() > 0, () -> whenThawed(arena, victim, ticks -> {
            arena.expectNear(ticks, 200, 10, "Ticks the thrown axe keeps the target frozen");
            arena.expectNear(frozenThrough[0], 130, 10, "Ticks for which it is frozen through (20 are one second)");
            arena.succeed();
        })));
    }

    /**
     * WHAT: Frozen creatures and players are slower.
     * WHY: LA-10 (Guide, Minecraft).
     * HOW: Two husks and two players walk straight ahead for 60 ticks, one of each after being hit by a thrown axe. The frozen
     * ones must clearly get less far.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_frozenVictimsAreSlower(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk coldHusk = arena.dummy(-12, 0, 6, 200);
        Husk warmHusk = arena.dummy(-6, 0, 6, 200);
        TestPlayer coldPlayer = sturdyPlayer(arena, "cold", 6, 6);
        TestPlayer warmPlayer = sturdyPlayer(arena, "warm", 12, 6);
        List<LivingEntity> walkers = List.of(coldHusk, warmHusk, coldPlayer, warmPlayer);
        for (LivingEntity target : List.of(coldHusk, coldPlayer)) {
            // Throws from behind, so as not to stand in the way later.
            TestPlayer thrower = arena.player("thrower", arena.relative(target.position()).x, 0, 13);
            thrower.hold(axe());
            throwAt(arena, thrower, target.position().add(0, 1, 0), () -> { });
        }
        Vec3[] start = new Vec3[4];
        // 45 ticks: the axes have hit and nobody is still sliding from the blow.
        arena.after(45, () -> {
            arena.expect(coldHusk.getTicksFrozen() > 0 && coldPlayer.getTicksFrozen() > 0 && warmHusk.getTicksFrozen() == 0 && warmPlayer.getTicksFrozen() == 0, "Set-up: only two of the four should be frozen");
            for (int i = 0; i < 4; i++) {
                start[i] = walkers.get(i).position();
            }
            for (Husk husk : List.of(coldHusk, warmHusk)) {
                husk.getNavigation().moveTo(husk.getX(), husk.getY(), husk.getZ() - 20, 1);
            }
            coldPlayer.look(180, 0);
            warmPlayer.look(180, 0);
            arena.everyTick(() -> {
                coldPlayer.zza = 1; // holds the "walk forward" key
                warmPlayer.zza = 1;
            });
        });
        arena.after(105, () -> {
            double[] way = new double[4];
            for (int i = 0; i < 4; i++) {
                way[i] = walkers.get(i).position().distanceTo(start[i]);
            }
            arena.expect(way[1] > 4 && way[3] > 4, "Set-up: the warm husk and player should walk normally, but came " + blocks(way[1]) + " and " + blocks(way[3]) + " far");
            arena.expect(way[0] < 0.9 * way[1], "The frozen husk should be slower: it walked " + blocks(way[0]) + ", a warm one " + blocks(way[1]));
            arena.expect(way[2] < 0.9 * way[3], "The frozen player should be slower: it walked " + blocks(way[2]) + ", a warm one " + blocks(way[3]));
            arena.succeed();
        });
    }

    /**
     * WHAT: Once frozen through, a victim keeps losing health without being hit again.
     * WHY: LA-10 (Minecraft: powder snow does the same).
     * HOW: A husk and a player are hit by thrown axes; a second husk loses the same health by an ordinary blow. During the next
     * 120 ticks only the two frozen ones may lose more health.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_frozenThroughVictimsLoseHealth(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(-4, 0, 4, 100);
        TestPlayer player = sturdyPlayer(arena, "victim", 4, 4);
        player.getFoodData().setFoodLevel(10); // a hungry player does not heal
        Husk warm = arena.dummy(0, 0, 4, 100);
        for (LivingEntity target : List.of(husk, player)) {
            TestPlayer thrower = arena.player("thrower", arena.relative(target.position()).x, 0, -4);
            thrower.hold(axe());
            throwAt(arena, thrower, target.position().add(0, 1, 0), () -> { });
        }
        arena.when(() -> husk.getHealth() < 100 && player.getHealth() < 200, () -> {
            warm.hurt(DamageSource.GENERIC, 18);
            float huskBefore = husk.getHealth();
            float playerBefore = player.getHealth();
            float warmBefore = warm.getHealth();
            arena.after(120, () -> {
                arena.expect(warm.getHealth() == warmBefore, "Set-up: the warm husk should not lose any more health");
                arena.expect(husk.getHealth() <= huskBefore - 2, "The frozen husk should keep losing health, but lost only " + (huskBefore - husk.getHealth()));
                arena.expect(player.getHealth() <= playerBefore - 2, "The frozen player should keep losing health, but lost only " + (playerBefore - player.getHealth()));
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- throwing and calling back

    /**
     * WHAT: The axe can only be thrown after charging it for 10 ticks.
     * WHY: LA-6 (Setting).
     * HOW: One player lets go after 9 ticks and must keep the axe, another one after 10 ticks and must have thrown it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void leviathanAxe_needsTenTicksOfCharging(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hasty = arena.player("hasty", -3, 0, -4);
        TestPlayer patient = arena.player("patient", 3, 0, -4);
        hasty.hold(axe());
        patient.hold(axe());
        arena.after(5, () -> {
            hasty.holdRightClickFor(9, () -> { });
            patient.holdRightClickFor(10, () -> { });
        });
        arena.after(20, () -> {
            arena.expect(hasty.getMainHandItem().is(axe()), "After only 9 ticks of charging the axe should stay in the hand");
            arena.expect(patient.getMainHandItem().isEmpty() && thrownAxes(arena).size() == 1, "After 10 ticks of charging the axe should be thrown");
            arena.succeed();
        });
    }

    /**
     * WHAT: Right-clicking with an empty main hand calls the thrown axe back; it is the same axe, there is only one of it, and
     * catching it does not hurt. Until it is called, it stays where it landed.
     * WHY: LA-4 (Guide).
     * HOW: A player throws a renamed axe at the floor, waits two seconds, calls it and looks into the inventory.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_emptyHandCallsItBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -12);
        owner.hold(axe()).setHoverName(Component.literal("Laufey's gift"));
        throwAt(arena, owner, arena.at(0, 0, 10), () -> arena.after(40, () -> {
            arena.expect(owner.getMainHandItem().isEmpty() && axesOwnedBy(owner) == 0 && thrownAxes(arena).size() == 1, "The thrown axe should lie on the ground until it is called");
            owner.rightClickWithEmptyHand();
            arena.after(60, () -> {
                expectOneAxe(arena, owner, "Three seconds after being called");
                arena.expect(owner.getMainHandItem().getHoverName().getString().equals("Laufey's gift"), "The renamed axe should come back into the empty hand, but the hand holds " + owner.getMainHandItem());
                arena.expect(owner.getHealth() == 20 && owner.getTicksFrozen() == 0, "Catching the axe should not hurt or freeze its owner");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: The axe has no cooldown: caught again, it can be thrown again at once.
     * WHY: LA-6 (Setting: 0 ticks).
     * HOW: A player throws it at a husk, calls it back and, as soon as it is in the hand, throws it at a second husk. The axe
     * must never be shown as "cooling down".
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_canBeThrownAgainRightAfterCatchingIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -5);
        Husk first = arena.dummy(-3, 0, 4, 100);
        Husk second = arena.dummy(3, 0, 4, 100);
        owner.hold(axe());
        arena.everyTick(() -> arena.expect(!owner.getCooldowns().isOnCooldown(axe()), "The axe should never have a cooldown"));
        throwAt(arena, owner, first.position().add(0, 1, 0), () -> arena.when(() -> first.getHealth() < 100, () -> {
            owner.rightClickWithEmptyHand();
            arena.when(() -> owner.getMainHandItem().is(axe()), () -> {
                owner.face(second.position().add(0, 1, 0));
                owner.holdRightClickFor(CHARGED, () -> arena.after(20, () -> {
                    arena.expect(second.getHealth() < 100, "The second throw right after catching the axe should hit the second husk");
                    arena.succeed();
                }));
            });
        }));
    }

    // ---------------------------------------------------------------- the way back

    /**
     * WHAT: On its way back the axe smashes blocks in its path, but not unbreakable blocks, chests or shulker boxes. It gets
     * through to its owner all the same.
     * WHY: LA-7 (Changes).
     * HOW: The axe sticks in a pillar. Then columns of stone, chests, shulker boxes and bedrock are built in a row between it and
     * its owner, and the owner calls it. A stone column four blocks beside the path must stay as well.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void leviathanAxe_returnSmashesStoneButSparesChestsAndBedrock(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -12);
        owner.hold(axe());
        throwIntoPillar(arena, owner, () -> {
            column(arena, 0, 6, Blocks.STONE);
            column(arena, 4, 6, Blocks.STONE);
            column(arena, 0, 2, Blocks.CHEST);
            column(arena, 0, -2, Blocks.SHULKER_BOX);
            column(arena, 0, -5, Blocks.BEDROCK);
            for (int y = 0; y < 3; y++) {
                ((RandomizableContainerBlockEntity) arena.level().getBlockEntity(arena.block(0, y, 2))).setItem(0, new ItemStack(Items.APPLE));
                ((RandomizableContainerBlockEntity) arena.level().getBlockEntity(arena.block(0, y, -2))).setItem(0, new ItemStack(Items.APPLE));
            }
            owner.rightClickWithEmptyHand();
            arena.after(100, () -> {
                arena.expect(left(arena, 0, 6, Blocks.STONE) < 3, "The axe should smash the stone in its path");
                arena.expect(left(arena, 4, 6, Blocks.STONE) == 3, "Stone beside the path should stay");
                arena.expect(left(arena, 0, 2, Blocks.CHEST) == 3, "Chests should not be smashed");
                arena.expect(left(arena, 0, -2, Blocks.SHULKER_BOX) == 3, "Shulker boxes should not be smashed");
                arena.expect(left(arena, 0, -5, Blocks.BEDROCK) == 3, "Unbreakable blocks should not be smashed");
                arena.expect(arena.itemsOnGround(Items.APPLE) == 0, "Nothing should have fallen out of the chests");
                expectOneAxe(arena, owner, "After flying through all that");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The called axe breaks loose slowly, gets faster and faster, swings out to the right of its owner and comes from there right into
     * the hand that called it. On the owner's screen it moves without a jerk.
     * WHY: LA-11 (Decision: as in God of War).
     * HOW: The axe sticks in a pillar, its owner has the sixth slot selected and nothing in the others, and calls it. A copy of what the
     * owner's screen shows is recorded in every tick.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_fliesBackInASmoothCurve(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -12);
        owner.getInventory().selected = 5;
        owner.hold(axe());
        throwIntoPillar(arena, owner, () -> {
            WayBack<ThrownLeviathanAxe> wayBack = WayBack.watch(arena, owner, thrownAxes(arena).get(0));
            owner.rightClickWithEmptyHand();
            arena.after(50, () -> {
                expectOneAxe(arena, owner, "Two and a half seconds after the call");
                arena.expect(owner.getInventory().getItem(5).is(axe()), "The axe should be in the hand that called it, but it holds " + owner.getMainHandItem());
                wayBack.expectSmoothCurve(0.9D);
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Where the thrown axe hits, ice bursts away from the surface, also from a creature.
     * WHY: LA-12 (Decision).
     * HOW: The axe is thrown at a pillar and called back through a husk. The owner's screen must be told of one burst at the pillar, away from
     * it, and of one at the husk.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_burstsIntoFrostWhereItHits(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -12);
        owner.hold(axe());
        throwIntoPillar(arena, owner, () -> {
            List<ClientboundLevelParticlesPacket> bursts = bursts(arena, owner);
            arena.expect(bursts.size() == 1, "There should be one burst of frost at the pillar, but there were " + bursts.size());
            ClientboundLevelParticlesPacket atPillar = bursts.get(0);
            double z = arena.relative(new Vec3(atPillar.getX(), atPillar.getY(), atPillar.getZ())).z;
            arena.expect(z > 11 && z < 11.6 && atPillar.getZDist() < -0.9F, "It should burst away from the front of the pillar, but was at z = " + z + ", direction " + atPillar.getZDist());
            AABB husk = arena.dummy(0, 0, 4, 200).getBoundingBox();
            arena.after(5, owner::rightClickWithEmptyHand);
            arena.after(60, () -> {
                expectOneAxe(arena, owner, "Three seconds after the call");
                List<ClientboundLevelParticlesPacket> all = bursts(arena, owner);
                arena.expect(all.size() == 2, "There should be a second burst at the husk, but there were " + all.size() + " in all");
                Vec3 atHusk = new Vec3(all.get(1).getX(), all.get(1).getY(), all.get(1).getZ());
                arena.expect(husk.inflate(0.6D).contains(atHusk), "The second burst should be at the husk, but was at " + arena.relative(atHusk));
                arena.succeed();
            });
        });
    }

    /** The bursts of frost in this arena; those of the tests next door can be seen as well. */
    private static List<ClientboundLevelParticlesPacket> bursts(Arena arena, TestPlayer player) {
        return player.packets(ClientboundLevelParticlesPacket.class).stream()
                .filter(packet -> packet.getParticle() == DRParticles.FROST_BURST.get() && arena.bounds().contains(packet.getX(), packet.getY(), packet.getZ())).toList();
    }

    // ---------------------------------------------------------------- how loud it is

    /**
     * WHAT: Throwing the axe, its hits and its way back are as loud as those of a trident, close by and far away. The hammer sounds as before.
     * WHY: LA-14 (Decision).
     * HOW: One player throws the axe at a husk and calls it back, another one throws a trident with Loyalty at a second husk, a third one throws
     * Mjölnir into the air and calls it back. Next to the husks and far away from them somebody listens. The test works out how loud each sound of the axe
     * is for everyone, and how loud the trident would be from there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void leviathanAxe_soundsAsLoudAsATrident(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", -2, 0, -8);
        TestPlayer fisher = arena.player("poseidon", 2, 0, -8);
        TestPlayer thor = arena.player("thor", 9, 0, -9);
        List<TestPlayer> listeners = List.of(owner, fisher, arena.player("close", 0, 0, 7), arena.player("far", 11, 0, -11));
        Husk victim = arena.dummy(-2, 0, 4, 200);
        Husk other = arena.dummy(2, 0, 4, 200);
        ItemStack trident = new ItemStack(Items.TRIDENT);
        trident.enchant(Enchantments.LOYALTY, 3);
        owner.hold(axe());
        fisher.hold(trident);
        thor.hold(DRItems.MJOLNIR.get());
        throwAt(arena, fisher, other.position().add(0, 1.3, 0), () -> { });
        thor.look(0, -90);
        arena.after(3, () -> thor.holdRightClickFor(15, () -> arena.after(5, thor::rightClickWithEmptyHand))); // the hammer has to be charged a little longer
        throwAt(arena, owner, victim.position().add(0, 1.3, 0), () -> arena.after(50, () -> {
            arena.expect(thrownAxes(arena).size() == 1 && thrownAxes(arena).get(0).isOnGround, "Set-up: the axe should have bounced off the husk into the ground");
            owner.rightClickWithEmptyHand();
            arena.after(50, () -> {
                expectOneAxe(arena, owner, "Called back");
                for (TestPlayer listener : listeners) {
                    expectAsLoudAsATrident(arena, owner, listener, DRSounds.LEVIATHAN_AXE_THROW.get(), 0, 0.45, sentVolume(arena, owner, SoundEvents.TRIDENT_THROW));
                    expectAsLoudAsATrident(arena, owner, listener, DRSounds.LEVIATHAN_AXE_IMPACT.get(), 0, 0.35, sentVolume(arena, owner, SoundEvents.TRIDENT_HIT));
                    expectAsLoudAsATrident(arena, owner, listener, DRSounds.LEVIATHAN_AXE_IMPACT.get(), 1, 0.35, 1.0); // in the ground, as any arrow
                    expectAsLoudAsATrident(arena, owner, listener, DRSounds.LEVIATHAN_AXE_RETURN.get(), 0, 0.35, 0.8 * sentVolume(arena, owner, SoundEvents.TRIDENT_RETURN));
                }
                arena.expectNear(sentVolume(arena, thor, DRSounds.MJOLNIR_THROWING.get()), 1.0, 0.001, "The volume of the hammer being thrown");
                arena.expectNear(sentVolume(arena, thor, DRSounds.MJOLNIR_RETURN.get()), 15.0, 0.001, "The volume of the hammer on its way back");
                arena.succeed();
            });
        }));
    }

    /**
     * @param which   the first (0) or second (1) time it is played
     * @param quieter what the axe's recording has to be multiplied by to be as loud as the trident's right beside it (measured: loudness by ITU-R BS.1770)
     * @param trident the volume Minecraft plays the trident's sound with; on the way back its own sounds.json multiplies that by 0.8
     */
    private static void expectAsLoudAsATrident(Arena arena, TestPlayer owner, TestPlayer listener, SoundEvent sound, int which, double quieter, double trident) {
        List<ClientboundSoundPacket> played = sounds(arena, owner, sound); // the owner is close enough to hear all of them
        arena.expect(played.size() > which, "The owner of the axe should hear " + sound.getLocation() + " more than " + which + " times");
        Vec3 place = new Vec3(played.get(which).getX(), played.get(which).getY(), played.get(which).getZ());
        double distance = listener.getEyePosition().distanceTo(place);
        double expected = quieter * loudness(trident, 16.0, distance);
        double heard = sounds(arena, listener, sound).stream().filter(packet -> place.distanceTo(new Vec3(packet.getX(), packet.getY(), packet.getZ())) < 0.01)
                .mapToDouble(packet -> loudness(packet.getVolume() * inSoundsJson(sound, "volume", 1.0), inSoundsJson(sound, "attenuation_distance", 16.0), distance)).findAny().orElse(0.0);
        arena.expectNear(heard, expected, 0.03, "How loud " + sound.getLocation() + " is for the player '" + listener.getName().getString() + "', " + blocks(distance) + " away");
    }

    /** How loud Minecraft plays a sound, from 0 to 1: a volume above 1 only lets it reach farther. Recordings in stereo fade as well, see StereoSounds. */
    private static double loudness(double volume, double reach, double distance) {
        return Math.min(1.0, volume) * Math.max(0.0, 1.0 - distance / (reach * Math.max(1.0, volume)));
    }

    /** The volume the server has sent this sound with. */
    private static double sentVolume(Arena arena, TestPlayer listener, SoundEvent sound) {
        List<Float> volumes = new ArrayList<>(sounds(arena, listener, sound).stream().map(ClientboundSoundPacket::getVolume).toList());
        listener.packets(ClientboundSoundEntityPacket.class).stream().filter(packet -> packet.getSound() == sound).forEach(packet -> volumes.add(packet.getVolume()));
        arena.expect(!volumes.isEmpty(), "Set-up: " + listener.getName().getString() + " should hear " + sound.getLocation());
        return volumes.get(0);
    }

    /** What this player has heard of a sound in this arena; those of the tests next door can be heard as well. */
    private static List<ClientboundSoundPacket> sounds(Arena arena, TestPlayer player, SoundEvent sound) {
        return player.packets(ClientboundSoundPacket.class).stream()
                .filter(packet -> packet.getSound() == sound && arena.bounds().contains(packet.getX(), packet.getY(), packet.getZ())).toList();
    }

    /** What the player's own game reads about this sound. */
    private static double inSoundsJson(SoundEvent sound, String what, double otherwise) {
        try (Reader reader = Files.newBufferedReader(ModList.get().getModFileById("divinerelics").getFile().findResource("assets", "divinerelics", "sounds.json"))) {
            JsonElement recording = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject(sound.getLocation().getPath()).getAsJsonArray("sounds").get(0);
            return recording.isJsonObject() && recording.getAsJsonObject().has(what) ? recording.getAsJsonObject().get(what).getAsDouble() : otherwise;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * WHAT: The curve does not cost blocks: in a tunnel the axe comes back without breaking the walls.
     * WHY: LA-11 (Decision).
     * HOW: The axe sticks at the end of a stone tunnel, three blocks wide and high. Its owner stands at the other end and calls it. Every
     * block of the tunnel must still be there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_returnsThroughATunnelWithoutBreakingIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -11);
        owner.hold(axe());
        List<BlockPos> tunnel = new ArrayList<>();
        for (int z = -9; z <= 9; z++) {
            for (int x = -3; x <= 3; x++) {
                for (int y = 0; y < 5; y++) {
                    if (Math.abs(x) >= 2 || y >= 3) {
                        arena.setBlock(x, y, z, Blocks.STONE);
                        tunnel.add(arena.block(x, y, z));
                    }
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y < 3; y++) {
                arena.setBlock(x, y, 10, Blocks.OBSIDIAN);
            }
        }
        throwAt(arena, owner, arena.at(0, 2, 10), () -> arena.after(20, () -> {
            arena.expect(thrownAxes(arena).size() == 1 && arena.relative(thrownAxes(arena).get(0).position()).z > 5, "Set-up: the axe should lie at the far end of the tunnel");
            owner.rightClickWithEmptyHand();
            arena.after(50, () -> {
                expectOneAxe(arena, owner, "After the way through the tunnel");
                long broken = tunnel.stream().filter(pos -> !arena.level().getBlockState(pos).is(Blocks.STONE)).count();
                arena.expect(broken == 0, "The axe should fly through the tunnel, but broke " + broken + " blocks of its walls");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: On its way back the axe hits every creature in its path exactly once.
     * WHY: LA-7 (Changes).
     * HOW: The axe sticks in a pillar. Two husks step into the path, a third one stands four blocks beside it. The owner calls the
     * axe, and the test counts the blows each husk takes. (Slowly losing a bit of health from the cold is not a blow.) Normally
     * Minecraft protects a creature for half a second after a hit. The test switches that off, or a second blow would go unnoticed.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_returnHitsEachCreatureOnce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -12);
        owner.hold(axe());
        throwIntoPillar(arena, owner, () -> {
            // The first one stands close to the pillar, where the axe is still slow and therefore touches it for several ticks.
            List<Husk> husks = List.of(arena.dummy(0, 0, 9, 200), arena.dummy(0, 0, -3, 200), arena.dummy(4, 0, 1, 200));
            float[] health = {200, 200, 200};
            int[] blows = new int[3];
            arena.everyTick(() -> {
                for (int i = 0; i < 3; i++) {
                    float now = husks.get(i).getHealth();
                    if (now < health[i] - 2) {
                        blows[i]++;
                    }
                    health[i] = now;
                    husks.get(i).invulnerableTime = 0;
                }
            });
            arena.after(10, owner::rightClickWithEmptyHand);
            arena.after(80, () -> {
                arena.expect(axesOwnedBy(owner) == 1, "Set-up: the axe should have come back");
                arena.expect(blows[0] == 1 && blows[1] == 1, "The two husks in the path should be hit once each, but were hit " + blows[0] + " and " + blows[1] + " times");
                arena.expect(blows[2] == 0, "The husk beside the path should not be hit");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- bouncing off

    /**
     * WHAT: The thrown axe bounces off whoever it hits: up and back towards its owner, then down into the ground, where it sticks on its
     * head. It hurts nobody else on that way, and it moves on the owner's screen as on the server, without jumps. Called back, it leaves no hole.
     * WHY: LA-13 (Decision).
     * HOW: A player throws the axe at a husk with two others close beside it. The clock of the owner's game is ten ticks ahead, as
     * after a hiccup. The test follows the axe on the server and on the owner's screen until it has landed: how high it gets, where it ends up, and whether it is drawn at the end of every tick where the next tick begins.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void leviathanAxe_bouncesOffIntoTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -8);
        Husk victim = arena.dummy(0, 0, 4, 200);
        List<Husk> bystanders = List.of(arena.dummy(-1.4, 0, 2.6, 200), arena.dummy(1.4, 0, 2.6, 200));
        owner.hold(axe());
        throwAt(arena, owner, victim.position().add(0, 1.3, 0), () -> followBounce(arena, owner, 10, bounce -> {
            Vec3 end = arena.relative(bounce.axe.position());
            arena.expect(victim.getHealth() < 200, "Set-up: the axe should have hit the husk");
            arena.expect(bounce.highest > 2.3, "It should bounce up, but got only " + bounce.highest + " blocks high");
            arena.expect(end.y > -0.2 && end.y < 0, "Its head should be in the ground, but it is at " + end);
            arena.expect(end.z < 3.6 && end.z > 0, "It should land a little in front of the husk, but is at " + end);
            arena.expect(bounce.ticks > 10 && bounce.ticks < 30, "It should land after about a second, but took " + bounce.ticks + " ticks");
            arena.expect(bounce.ticksShown > bounce.ticks - 4, "The whole bounce should be seen on the screen, but only " + bounce.ticksShown + " of " + bounce.ticks + " ticks of it were");
            arena.expect(bounce.farthestJump < 0.4, "It should move smoothly on the screen, but jumps by " + bounce.farthestJump + " blocks: " + bounce.jumps);
            arena.expect(bounce.farthestFromServer < 0.6, "Client and server should agree where it is, but are " + bounce.farthestFromServer + " blocks apart");
            arena.expect(bystanders.stream().allMatch(husk -> husk.getHealth() == 200), "It should only hurt the husk it was thrown at");
            Vec3 there = bounce.axe.position();
            BlockPos light = new BlockPos(bounce.axe.getLightProbePosition(1.0F));
            arena.expect(!arena.level().getBlockState(light).isSolidRender(arena.level(), light), "It should not be drawn dark, as if it were inside a block");
            arena.after(40, () -> {
                arena.expect(bounce.axe.position().equals(there), "It should stay where it landed, but is at " + arena.relative(bounce.axe.position()));
                arena.expect(bounce.screen.entity().position().distanceTo(there) < 0.01, "It should stay there on the screen as well");
                owner.rightClickWithEmptyHand();
                arena.after(50, () -> {
                    expectOneAxe(arena, owner, "Called back out of the ground");
                    arena.expect(holesInTheFloor(arena) == 0, "It should not tear a hole in the ground it was stuck in, but there are " + holesInTheFloor(arena));
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: No two bounces are the same.
     * WHY: LA-13 (Decision).
     * HOW: Four players throw their axes at four husks, all in the same way. The axes must land in different places, seen from the husk.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void leviathanAxe_everyBounceIsDifferent(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Husk> husks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            double x = -9 + 6 * i;
            Husk husk = arena.dummy(x, 0, 4, 200);
            husks.add(husk);
            TestPlayer thrower = arena.player("thrower" + i, x, 0, -8);
            thrower.hold(axe());
            throwAt(arena, thrower, husk.position().add(0, 1.3, 0), () -> { });
        }
        arena.after(70, () -> {
            List<ThrownLeviathanAxe> axes = thrownAxes(arena);
            arena.expect(axes.size() == 4 && husks.stream().allMatch(husk -> husk.getHealth() < 200), "Set-up: all four husks should have been hit, there are " + axes.size() + " axes");
            List<Vec3> places = axes.stream().map(axe -> arena.relative(axe.position())).map(place -> new Vec3(place.x - (Math.round((place.x + 9) / 6) * 6 - 9), 0, place.z)).toList();
            for (int i = 0; i < 4; i++) {
                for (int k = 0; k < i; k++) {
                    arena.expect(places.get(i).distanceTo(places.get(k)) > 0.02 || axes.get(i).getYRot() != axes.get(k).getYRot(), "The axes should land in different ways, but land at " + places);
                }
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Where there is no room, the bounce is smaller: the axe does not end up in a wall or on the other side of it.
     * WHY: LA-13 (Decision).
     * HOW: Four pairs of owner and husk stand in four tunnels, one block wide and two high. Each axe must bounce and land inside its tunnel, on its head. Then
     * it can be called back, without a hole anywhere.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void leviathanAxe_bouncesInsideANarrowTunnel(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] back = {0};
        for (int x : new int[]{-9, -3, 3, 9}) {
            for (int z = -10; z <= 8; z++) {
                column(arena, x - 1, z, Blocks.STONE);
                column(arena, x + 1, z, Blocks.STONE);
                arena.setBlock(x, 2, z, Blocks.STONE);
            }
            TestPlayer owner = arena.player("miner" + x, x, 0, -8);
            Husk victim = arena.dummy(x, 0, 4, 200);
            owner.hold(axe());
            Vec3 middle = arena.relative(victim.position());
            throwAt(arena, owner, victim.position().add(0, 1.4, 0), () -> followBounce(arena, owner, 0, bounce -> {
                Vec3 end = arena.relative(bounce.axe.position());
                arena.expect(victim.getHealth() < 200, "Set-up: the axe should have hit the husk");
                arena.expect(Math.abs(end.x - middle.x) < 0.5 && end.z < 4 && end.z > -4 && end.y > -0.2 && end.y < 0, "It should land inside the tunnel, on its head, but is at " + end);
                arena.expect(bounce.farthestJump < 0.4, "It should move smoothly on the screen, but jumps by " + bounce.farthestJump + " blocks: " + bounce.jumps);
                owner.rightClickWithEmptyHand();
                arena.after(50, () -> {
                    arena.expect(axesOwnedBy(owner) == 1, "Called back through the tunnel, the axe should be in the hand");
                    arena.expect(holesInTheFloor(arena) == 0 && left(arena, x - 1, 0, Blocks.STONE) == 3 && left(arena, x + 1, 0, Blocks.STONE) == 3,
                            "It should not break the tunnel, but there are " + holesInTheFloor(arena) + " holes in the floor");
                    if (++back[0] == 4) {
                        arena.succeed();
                    }
                });
            }));
        }
    }

    /**
     * WHAT: The axe can be called back at any moment of the bounce, and flies off from there without a jump.
     * WHY: LA-4, LA-13 (Guide, Decision).
     * HOW: Three players throw at husks and call their axes 3, 8 and 14 ticks after the hit. The test follows them on their screens.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void leviathanAxe_canBeCalledInTheMiddleOfABounce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] back = {0};
        int[] moments = {3, 8, 14};
        for (int i = 0; i < moments.length; i++) {
            double x = -8 + 8 * i;
            int moment = moments[i];
            TestPlayer owner = arena.player("caller" + moment, x, 0, -8);
            Husk victim = arena.dummy(x, 0, 4, 200);
            owner.hold(axe());
            throwAt(arena, owner, victim.position().add(0, 1.3, 0), () -> watch(arena, owner, 0, bounce -> arena.when(() -> victim.getHealth() < 200, () -> {
                arena.after(moment, owner::rightClickWithEmptyHand);
                arena.after(moment + 50, () -> {
                    arena.expect(axesOwnedBy(owner) == 1, "Called " + moment + " ticks after the hit, the axe should be back");
                    arena.expect(bounce.farthestJump < 0.4, "Called " + moment + " ticks after the hit, it should fly off smoothly, but jumps by " + bounce.farthestJump + " blocks: " + bounce.jumps);
                    if (++back[0] == moments.length) {
                        arena.succeed();
                    }
                });
            })));
        }
    }

    /**
     * WHAT: If somebody takes away the ground while the axe is still in the air, it falls on until it finds another one.
     * WHY: LA-8, LA-13 (Decision).
     * HOW: Owner and husk stand on two floors, three blocks up. As soon as the husk is hit, its whole floor disappears. The axe must lie on the floor
     * of the arena in the end.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_fallsOnWhenTheGroundIsGone(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -4; x <= 4; x++) {
            for (int z = -2; z <= 6; z++) {
                arena.setBlock(x, 2, z, Blocks.STONE);
            }
        }
        arena.setBlock(0, 2, -8, Blocks.STONE);
        TestPlayer owner = arena.player("kratos", 0, 3, -8);
        Husk victim = arena.dummy(0, 3, 4, 200);
        owner.hold(axe());
        throwAt(arena, owner, victim.position().add(0, 1.3, 0), () -> arena.when(() -> victim.getHealth() < 200, () -> {
            for (int x = -4; x <= 4; x++) {
                for (int z = -2; z <= 6; z++) {
                    arena.setBlock(x, 2, z, Blocks.AIR);
                }
            }
            arena.after(60, () -> {
                arena.expect(thrownAxes(arena).size() == 1, "The axe should still be there");
                Vec3 end = arena.relative(thrownAxes(arena).get(0).position());
                arena.expect(end.y > -0.3 && end.y < 0.3, "It should have fallen down to the next floor, but is at " + end);
                owner.rightClickWithEmptyHand();
                arena.after(50, () -> {
                    expectOneAxe(arena, owner, "Called back from there");
                    arena.succeed();
                });
            });
        }));
    }

    private static int holesInTheFloor(Arena arena) {
        int holes = 0;
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                holes += arena.level().getBlockState(arena.block(x, -1, z)).isAir() ? 1 : 0;
            }
        }
        return holes;
    }

    /** Follows the thrown axe of this player, on the server and on their screen, until it has landed. */
    private static void followBounce(Arena arena, TestPlayer owner, int clockAhead, Consumer<Bounce> afterLanding) {
        watch(arena, owner, clockAhead, bounce -> arena.when(() -> bounce.landed, () -> arena.after(20, () -> afterLanding.accept(bounce))));
    }

    /**
     * Follows the thrown axe of this player as soon as they can see it.
     *
     * @param clockAhead by how many ticks the clock of the player's game differs from the one of the server
     */
    private static void watch(Arena arena, TestPlayer owner, int clockAhead, Consumer<Bounce> asSoonAsItFlies) {
        ThrownLeviathanAxe axe = thrownAxes(arena).stream().filter(thrown -> thrown.getOwner() == owner).findFirst().orElseThrow();
        arena.when(() -> ClientCopy.of(owner, axe) != null, () -> {
            Bounce bounce = new Bounce(arena, owner, axe, clockAhead);
            arena.everyTick(bounce::tick);
            asSoonAsItFlies.accept(bounce);
        });
    }

    private static final class Bounce {
        /** The end of the handle, where a jump can be seen best. */
        private static final double HANDLE_ALONG = 0.356D;
        private static final double HANDLE_UP = 1.75D;

        private final Arena arena;
        private final TestPlayer owner;
        private final ThrownLeviathanAxe axe;
        private final ClientCopy<ThrownLeviathanAxe> screen;
        private final int clockAhead;
        private final List<String> jumps = new ArrayList<>();
        private Vec3 onServer;
        private double highest;
        private double farthestJump;
        private double farthestFromServer;
        private int ticks;
        private int ticksShown;
        private boolean landed;

        private Bounce(Arena arena, TestPlayer owner, ThrownLeviathanAxe axe, int clockAhead) {
            this.clockAhead = clockAhead;
            this.arena = arena;
            this.owner = owner;
            this.axe = axe;
            this.screen = ClientCopy.of(owner, axe);
            this.onServer = axe.position();
        }

        private void tick() {
            if (this.axe.isRemoved()) {
                return;
            }
            AxePose before = this.drawn(1.0F);
            boolean wasFlying = this.axe.dealtDamage;
            ServerLevelData clock = (ServerLevelData) this.arena.level().getLevelData();
            clock.setGameTime(clock.getGameTime() + this.clockAhead);
            this.screen.tick();
            clock.setGameTime(clock.getGameTime() - this.clockAhead);
            AxePose after = this.drawn(0.0F);
            double jump = after.point(HANDLE_ALONG, HANDLE_UP).distanceTo(before.point(HANDLE_ALONG, HANDLE_UP));
            if (wasFlying && jump > 0.05D) {
                this.jumps.add(String.format(Locale.ROOT, "%.2f in tick %d, from %s to %s", jump, this.ticks, before, after));
                this.farthestJump = Math.max(this.farthestJump, jump);
            }
            if (this.axe.dealtDamage && !this.landed) {
                this.ticks++;
                this.ticksShown += this.screen.entity().bounce().isShown() ? 1 : 0;
                this.highest = Math.max(this.highest, this.arena.relative(this.axe.position()).y);
                // A client only knows what the server did one tick ago.
                this.farthestFromServer = Math.max(this.farthestFromServer, Math.min(this.screen.entity().position().distanceTo(this.onServer), this.screen.entity().position().distanceTo(this.axe.position())));
                this.landed = this.axe.isOnGround;
            }
            this.onServer = this.axe.position();
        }

        /** How the axe is drawn, {@code partialTick} after the last tick. */
        private AxePose drawn(float partialTick) {
            ThrownLeviathanAxe shown = this.screen.entity();
            ReturnFlight flight = shown.returnFlight();
            if (flight.path() != null) {
                double age = Math.max(0.0D, flight.age() - 1 + partialTick);
                ReturnPose pose = ReturnPose.axe(flight.path(), age, ReturnFlight.hand(this.owner, 1.0F), flight.restYaw(), flight.restAngle());
                float bounced = (float) Math.max(0.0D, 1.0D - flight.path().time(age) / 0.25D);
                bounced = bounced * bounced * (3.0F - 2.0F * bounced);
                return new AxePose(pose.position(), pose.yaw(), shown.restLean() * bounced, pose.angle(), shown.restTwist() * bounced);
            }
            return shown.bounce().isShown() ? shown.bounce().pose(partialTick)
                    : new AxePose(shown.getPosition(partialTick), Mth.rotLerp(partialTick, shown.yRotO, shown.getYRot()), 0.0F, shown.restingAngle(partialTick), 0.0F);
        }
    }

    // ---------------------------------------------------------------- loyal and never lost

    /**
     * WHAT: Nobody but the owner can pick up a thrown axe or call it.
     * WHY: LA-5 (Guide).
     * HOW: The owner throws the axe at the floor. A thief stands on it for one second and right-clicks with an empty hand, but must go
     * away without it. Then the owner walks there and gets it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void leviathanAxe_thrownAxeCannotBeStolen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -5);
        TestPlayer thief = arena.player("thief", 5, 0, -5);
        owner.hold(axe());
        throwAt(arena, owner, arena.at(0, 0, 3), () -> arena.after(20, () -> {
            Vec3 place = thrownAxes(arena).get(0).position();
            standAt(thief, place);
            thief.rightClickWithEmptyHand();
            arena.after(20, () -> {
                arena.expect(axesOwnedBy(thief) == 0 && axesOwnedBy(owner) == 0 && thrownAxes(arena).size() == 1, "Another player should not be able to take the thrown axe");
                standAt(thief, arena.at(5, 0, -5));
                standAt(owner, place);
                arena.after(10, () -> {
                    expectOneAxe(arena, owner, "After its owner walked over it");
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: The thrown axe stays loyal while its owner is not on the server.
     * WHY: LA-5 (Guide: "no other warrior can lift it from the ground").
     * HOW: The owner throws the axe at the floor and leaves the server. A thief stands on it for one second, but must go away without it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void leviathanAxe_staysLoyalWhileItsOwnerIsOffline(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -5);
        TestPlayer thief = arena.player("thief", 5, 0, -5);
        owner.hold(axe());
        throwAt(arena, owner, arena.at(0, 0, 3), () -> arena.after(20, () -> {
            owner.leave();
            standAt(thief, thrownAxes(arena).get(0).position());
            arena.after(20, () -> {
                arena.expect(axesOwnedBy(thief) == 0 && thrownAxes(arena).size() == 1, "The thief took the thrown axe while its owner was offline");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Nobody but the owner can pick up an axe that was dropped as an item.
     * WHY: LA-5 (Guide: "no other warrior can lift it from the ground").
     * HOW: The owner drops the axe and an apple. A thief stands there until everybody may pick things up: he gets the apple, but
     * not the axe. Then the owner comes back and gets it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_droppedAxeCannotBeStolen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, 0);
        TestPlayer thief = arena.player("thief", 5, 0, -5);
        owner.hold(axe());
        owner.look(0, 80);
        arena.after(10, () -> {
            owner.drop(true);
            owner.hold(Items.APPLE);
            owner.drop(true);
        });
        arena.after(20, () -> {
            Vec3 place = owner.position().add(0, 0, 0.5);
            standAt(owner, arena.at(-5, 0, -5));
            standAt(thief, place);
            // 60 ticks: more than the two seconds a dropped item cannot be picked up by anybody.
            arena.after(60, () -> {
                arena.expect(thief.getInventory().countItem(Items.APPLE) == 1, "Set-up: the thief should have picked up the apple");
                arena.expect(axesOwnedBy(thief) == 0 && arena.itemsOnGround(axe()) == 1, "Another player should not be able to take the dropped axe");
                standAt(thief, arena.at(5, 0, -5));
                standAt(owner, place);
                arena.after(10, () -> {
                    expectOneAxe(arena, owner, "After its owner walked over it");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: The axe is not lost when its owner dies, however long the owner looks at the death screen.
     * WHY: LA-8 (Changes, author's decision).
     * HOW: Two players throw their axes. One dies while the axe lies on the ground, the other one while it is flying back. Both wait
     * 65 seconds (Minecraft removes ordinary arrows after 60), respawn and call their axes.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1600)
    public static void leviathanAxe_survivesTheDeathOfItsOwner(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer calm = arena.player("calm", -6, 0, -15);
        TestPlayer caller = arena.player("caller", 6, 0, -15);
        for (TestPlayer owner : List.of(calm, caller)) {
            owner.hold(axe());
            throwAt(arena, owner, owner.position().add(0, 0, 28), () -> { });
        }
        arena.after(45, () -> {
            arena.expect(thrownAxes(arena).size() == 2, "Set-up: both axes should have been thrown");
            caller.rightClickWithEmptyHand();
        });
        arena.after(47, () -> {
            arena.expect(axesOwnedBy(caller) == 0, "Set-up: the axe should still be flying");
            calm.hurt(DamageSource.OUT_OF_WORLD, 1000);
            caller.hurt(DamageSource.OUT_OF_WORLD, 1000);
        });
        arena.after(47 + 1300, () -> {
            List<TestPlayer> reborn = List.of(calm.respawn(arena.at(-6, 0, -15)), caller.respawn(arena.at(6, 0, -15)));
            arena.after(5, () -> reborn.forEach(TestPlayer::rightClickWithEmptyHand));
            arena.after(80, () -> {
                arena.expect(axesOwnedBy(reborn.get(0)) == 1, "The axe that lay on the ground when its owner died should be back, the player has " + axesOwnedBy(reborn.get(0)));
                arena.expect(axesOwnedBy(reborn.get(1)) == 1, "The axe that was flying back when its owner died should be back, the player has " + axesOwnedBy(reborn.get(1)));
                arena.expect(thrownAxes(arena).isEmpty() && arena.itemsOnGround(axe()) == 0, "There should be no second copy of the axes");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The axe is not lost when its owner leaves the game and comes back, also when the world was closed in between.
     * WHY: LA-8 (Changes, author's decision).
     * HOW: Two players throw their axes and reconnect, one of them while the axe is flying back. Everything of the axes that is still in
     * the world is saved and loaded again, as when a singleplayer world is closed and opened. Then the players call their axes.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void leviathanAxe_survivesLeavingTheGame(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer calm = arena.player("calm", -6, 0, -15);
        TestPlayer caller = arena.player("caller", 6, 0, -15);
        for (TestPlayer owner : List.of(calm, caller)) {
            owner.hold(axe());
            throwAt(arena, owner, owner.position().add(0, 0, 28), () -> { });
        }
        arena.after(45, () -> {
            arena.expect(thrownAxes(arena).size() == 2, "Set-up: both axes should have been thrown");
            caller.rightClickWithEmptyHand();
        });
        arena.after(47, () -> {
            arena.expect(axesOwnedBy(caller) == 0, "Set-up: the axe should still be flying");
            List<TestPlayer> back = List.of(calm.reconnect(), caller.reconnect());
            thrownAxes(arena).forEach(axe -> saveAndLoad(arena, axe));
            arena.after(20, () -> back.forEach(TestPlayer::rightClickWithEmptyHand));
            arena.after(90, () -> {
                arena.expect(axesOwnedBy(back.get(0)) == 1, "The axe that lay on the ground should be back after joining again, the player has " + axesOwnedBy(back.get(0)));
                arena.expect(axesOwnedBy(back.get(1)) == 1, "The axe that was flying back should be back after joining again, the player has " + axesOwnedBy(back.get(1)));
                arena.expect(thrownAxes(arena).isEmpty() && arena.itemsOnGround(axe()) == 0, "There should be no second copy of the axes");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The axe is not lost when its owner goes through a portal and comes back later.
     * WHY: LA-8 (Changes, author's decision).
     * HOW: Two players throw their axes and go to the Nether, one of them while the axe is flying back. They try to call it from there,
     * return after ten seconds and call it again. In the Nether they are at a place with quite different coordinates, as behind a
     * real portal: an axe that flies to the same coordinates in its own world would be gone.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void leviathanAxe_survivesAPortalTrip(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer calm = arena.player("calm", -6, 0, -15);
        TestPlayer caller = arena.player("caller", 6, 0, -15);
        List<TestPlayer> owners = List.of(calm, caller);
        for (TestPlayer owner : owners) {
            owner.hold(axe());
            throwAt(arena, owner, owner.position().add(0, 0, 28), () -> { });
        }
        ServerLevel nether = arena.level().getServer().getLevel(Level.NETHER);
        arena.after(45, () -> {
            arena.expect(thrownAxes(arena).size() == 2, "Set-up: both axes should have been thrown");
            caller.rightClickWithEmptyHand();
        });
        arena.after(47, () -> {
            arena.expect(axesOwnedBy(caller) == 0, "Set-up: the axe should still be flying");
            for (TestPlayer owner : owners) {
                owner.setNoGravity(true);
                owner.travelTo(nether, new Vec3(owner.getX(), 200, owner.getZ() - 1000)); // in the empty space above the Nether's roof
            }
        });
        arena.after(77, () -> owners.forEach(TestPlayer::rightClickWithEmptyHand));
        arena.after(247, () -> {
            for (TestPlayer owner : owners) {
                arena.expect(owner.isAlive() && owner.getLevel() == nether, "Set-up: the players should be in the Nether");
                owner.setNoGravity(false);
            }
            calm.travelTo(arena.level(), arena.at(-6, 0, -15));
            caller.travelTo(arena.level(), arena.at(6, 0, -15));
        });
        arena.after(252, () -> owners.forEach(TestPlayer::rightClickWithEmptyHand));
        arena.after(330, () -> {
            arena.expect(axesOwnedBy(calm) == 1, "The axe that lay on the ground should be back after the trip, the player has " + axesOwnedBy(calm));
            arena.expect(axesOwnedBy(caller) == 1, "The axe that was flying back should be back after the trip, the player has " + axesOwnedBy(caller));
            arena.expect(thrownAxes(arena).isEmpty() && arena.itemsOnGround(axe()) == 0, "There should be no second copy of the axes");
            arena.succeed();
        });
    }

    /**
     * WHAT: If the owner walks more than 100 blocks away, the axe returns by itself.
     * WHY: LA-8 (author's decision).
     * HOW: The owner throws the axe and goes 80 blocks away: it must stay. Then 115 blocks: it must arrive without being called.
     */
    @GameTest(template = Arena.SMALL, batch = "leviathanAxeFar", timeoutTicks = 500)
    public static void leviathanAxe_returnsByItselfFromMoreThan100Blocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -5);
        owner.hold(axe());
        throwAt(arena, owner, arena.at(0, 0, 3), () -> arena.after(20, () -> {
            Vec3 place = thrownAxes(arena).get(0).position();
            owner.setNoGravity(true); // hovers, so the ground there does not matter
            arena.loadWay(place, place.add(0, 30, -111));
            standAt(owner, place.add(0, 30, -74)); // 80 blocks away
            arena.after(80, () -> {
                arena.expect(axesOwnedBy(owner) == 0 && thrownAxes(arena).size() == 1, "80 blocks away the axe should still wait to be called");
                standAt(owner, place.add(0, 30, -111)); // 115 blocks away
                int left = arena.time();
                arena.when(() -> axesOwnedBy(owner) == 1, () -> {
                    expectOneAxe(arena, owner, "After coming back by itself");
                    arena.succeed();
                });
                arena.after(200, () -> {
                    ThrownLeviathanAxe axe = arena.level().getEntitiesOfClass(ThrownLeviathanAxe.class, new AABB(place, owner.position()).inflate(20)).stream().findFirst().orElse(null);
                    arena.expect(false, "115 blocks away the axe should come back by itself, but after 10 seconds it had not arrived; " + (axe == null ? "it is nowhere on the way"
                            : "it is " + axe.position().subtract(place) + " from where it lay, " + (axe.isReturning() ? "on its way back" : "not on its way back")
                            + (arena.level().isPositionEntityTicking(axe.blockPosition()) ? "" : ", where the world is not loaded")));
                });
            });
        }));
    }

    /**
     * WHAT: The axe is not lost when it comes back while the inventory is full.
     * WHY: LA-8 ("never lost").
     * HOW: The owner throws the axe, fills every slot but the main hand's with stone, then also that one just before the axe arrives.
     * The axe must still exist somewhere. With a free slot, the owner can get it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void leviathanAxe_isNotLostWhenTheInventoryIsFull(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -15);
        owner.hold(axe());
        throwAt(arena, owner, arena.at(0, 0, 14), () -> arena.after(30, () -> {
            for (int slot = 0; slot < 36; slot++) {
                if (slot != owner.getInventory().selected) {
                    owner.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
                }
            }
            owner.rightClickWithEmptyHand();
            arena.after(2, () -> {
                arena.expect(axesOwnedBy(owner) == 0, "Set-up: the axe should still be flying");
                owner.hold(new ItemStack(Items.STONE, 64));
            });
            arena.after(60, () -> {
                arena.expect(axesOwnedBy(owner) == 0 && thrownAxes(arena).size() + arena.itemsOnGround(axe()) == 1, "The axe should wait for its owner, but there are "
                        + thrownAxes(arena).size() + " thrown axes and " + arena.itemsOnGround(axe()) + " dropped ones");
                owner.hold(ItemStack.EMPTY);
                owner.rightClickWithEmptyHand();
            });
            arena.after(120, () -> {
                expectOneAxe(arena, owner, "Once there is room for it");
                arena.succeed();
            });
        }));
    }

    // ---------------------------------------------------------------- helpers

    private static Item axe() {
        return DRItems.LEVIATHAN_AXE.get();
    }

    private static List<ThrownLeviathanAxe> thrownAxes(Arena arena) {
        return arena.find(ThrownLeviathanAxe.class);
    }

    private static int axesOwnedBy(TestPlayer player) {
        return player.getInventory().countItem(axe());
    }

    /** A player with 200 health, who survives several hits. */
    private static TestPlayer sturdyPlayer(Arena arena, String name, double x, double z) {
        TestPlayer player = arena.player(name, x, 0, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        player.setHealth(200);
        return player;
    }

    /** Charges the axe in the player's hand long enough, throws it at a world position and goes on. */
    private static void throwAt(Arena arena, TestPlayer thrower, Vec3 target, Runnable afterwards) {
        arena.after(3, () -> {
            thrower.face(target);
            thrower.holdRightClickFor(CHARGED, afterwards);
        });
    }

    /** Throws the axe 24 blocks into a stone pillar, at the height of the player's eyes, so that it flies back level. */
    private static void throwIntoPillar(Arena arena, TestPlayer owner, Runnable afterLanding) {
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y < 4; y++) {
                arena.setBlock(x, y, 12, Blocks.STONE);
            }
        }
        // Aims higher than the place it should hit, because the axe drops a little on such a long way.
        throwAt(arena, owner, arena.at(0, 3.2, 12), () -> arena.after(20, () -> {
            arena.expect(thrownAxes(arena).size() == 1, "Set-up: the axe should stick in the pillar");
            Vec3 place = arena.relative(thrownAxes(arena).get(0).position());
            arena.expect(place.z > 10 && place.y > 0.5, "Set-up: the axe should stick in the pillar, but is at " + place);
            afterLanding.run();
        }));
    }

    private static void column(Arena arena, int x, int z, Block block) {
        for (int y = 0; y < 3; y++) {
            arena.setBlock(x, y, z, block);
        }
    }

    /** How many blocks of a {@link #column} are still there. */
    private static int left(Arena arena, int x, int z, Block block) {
        int count = 0;
        for (int y = 0; y < 3; y++) {
            BlockPos pos = arena.block(x, y, z);
            count += arena.level().getBlockState(pos).is(block) ? 1 : 0;
        }
        return count;
    }

    private static void standAt(TestPlayer player, Vec3 place) {
        player.teleportTo(place.x, place.y, place.z);
        player.setDeltaMovement(Vec3.ZERO);
    }

    /** Counts the ticks from now until the entity is warm again. */
    private static void whenThawed(Arena arena, LivingEntity entity, IntConsumer action) {
        int start = arena.time();
        arena.when(() -> entity.getTicksFrozen() == 0, () -> action.accept(arena.time() - start));
    }

    /** What happens to an entity when the world is closed and opened again. */
    private static void saveAndLoad(Arena arena, Entity entity) {
        CompoundTag saved = new CompoundTag();
        entity.save(saved);
        entity.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        arena.add(EntityType.loadEntityRecursive(saved, arena.level(), loaded -> loaded));
    }

    private static void expectOneAxe(Arena arena, TestPlayer owner, String when) {
        List<String> found = new ArrayList<>();
        thrownAxes(arena).forEach(axe -> found.add("one thrown at " + arena.relative(axe.position())));
        if (arena.itemsOnGround(axe()) > 0) {
            found.add(arena.itemsOnGround(axe()) + " on the ground");
        }
        arena.expect(axesOwnedBy(owner) == 1 && found.isEmpty(), when + " the owner should have the one and only axe, but has " + axesOwnedBy(owner) + "; elsewhere: " + (found.isEmpty() ? "none" : found));
    }

    private static String blocks(double distance) {
        return String.format(java.util.Locale.ROOT, "%.1f blocks", distance);
    }
}
