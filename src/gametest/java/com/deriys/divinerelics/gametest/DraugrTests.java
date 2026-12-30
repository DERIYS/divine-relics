package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * The Draugr: whom it hunts, how hard it hits, that its victims burn, what it drops, how it calls for help and where it lives.
 * <p>
 * Hel Walkers are promised to behave the same in many ways. Those checks are written once, at the end of this class, and
 * {@link HelWalkerTests} uses them too.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class DraugrTests {

    /**
     * WHAT: A Draugr that sees a player comes and attacks, without being provoked. As long as it cannot see the player, it does not.
     * WHY: DR-1 (Guide).
     * HOW: The player stands right behind a stone wall. For four seconds the Draugr on the other side must not even raise its
     * weapon. Then the wall disappears and the Draugr has to come and hurt the player by itself.
     */
    @GameTest(template = Arena.SMALL, batch = "draugr", timeoutTicks = 500)
    public static void draugr_attacksPlayersOnSight(GameTestHelper helper) {
        attacksPlayersOnSight(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: A Draugr hunts villagers as well.
     * WHY: DR-1 (Guide).
     * HOW: A villager stands eight blocks away. The Draugr has to walk there and hurt it by itself.
     */
    @GameTest(template = Arena.SMALL, batch = "draugr", timeoutTicks = 500)
    public static void draugr_attacksVillagers(GameTestHelper helper) {
        attacksVillagers(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: One hit of a Draugr costs a player without armor 7 health (three and a half hearts) on Normal difficulty.
     * WHY: DR-3 (Setting).
     * HOW: The Draugr attacks a waiting player by itself; the health lost by the first hit is measured.
     */
    @GameTest(template = Arena.SMALL, batch = "draugr", timeoutTicks = 500)
    public static void draugr_hitCostsSevenHealth(GameTestHelper helper) {
        hitCostsSevenHealth(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: A player hit by a Draugr burns for three seconds (60 ticks).
     * WHY: DR-2 (Setting: "how many burning ticks will be added").
     * HOW: The Draugr hits a waiting player once and is then removed. The test counts how long the player is on fire.
     */
    @GameTest(template = Arena.SMALL, batch = "draugr", timeoutTicks = 600)
    public static void draugr_setsPlayerOnFireForThreeSeconds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("burning", 0, 0, -3);
        burnsAfterHit(arena, player, 0, 60);
    }

    /**
     * WHAT: A villager hit by a Draugr burns for three seconds (60 ticks) too.
     * WHY: DR-2 (Setting).
     * HOW: Like the test with the player: one hit, then the time on fire is counted.
     */
    @GameTest(template = Arena.SMALL, batch = "draugr", timeoutTicks = 600)
    public static void draugr_setsVillagerOnFireForThreeSeconds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        burnsAfterHit(arena, arena.spawn(EntityType.VILLAGER, 0, 0, -3), 0, 60);
    }

    /**
     * WHAT: Whoever is already on fire burns three seconds longer after a Draugr's hit.
     * WHY: DR-2 (Setting: the time is "added").
     * HOW: The player is kept burning with 50 ticks left until the Draugr hits. From then on the fire must last 50 + 60 ticks.
     */
    @GameTest(template = Arena.SMALL, batch = "draugr", timeoutTicks = 600)
    public static void draugr_makesBurningPlayerBurnLonger(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("torch", 0, 0, -3);
        burnsAfterHit(arena, player, 50, 110);
    }

    private static void burnsAfterHit(Arena arena, LivingEntity victim, int burningBefore, int intendedTicks) {
        Mob draugr = arena.spawn(DREntityTypes.DRAUGR.get(), 0, 0, 3);
        float[] health = {victim.getHealth()};
        int[] ticksOnFire = {-1}; // -1 = not hit yet
        arena.everyTick(() -> {
            if (ticksOnFire[0] < 0) {
                if (victim.getHealth() < health[0]) {
                    draugr.discard();
                    arena.expect(victim.isOnFire(), "The victim was hit but is not on fire");
                    ticksOnFire[0] = 0;
                } else if (burningBefore > 0) {
                    victim.setRemainingFireTicks(burningBefore);
                }
            } else if (victim.isOnFire()) {
                ticksOnFire[0]++;
            } else {
                arena.expectNear(ticksOnFire[0], intendedTicks, 3, "Ticks on fire after the hit");
                arena.succeed();
            }
        });
        arena.after(400, () -> arena.expect(ticksOnFire[0] >= 0, "The Draugr never hit its victim"));
    }

    /**
     * WHAT: A Draugr has 25 health, and its hide protects it like 8 points of armor.
     * WHY: DR-3 (Setting).
     * HOW: See {@link #has25HealthAnd8Armor}.
     */
    @GameTest(template = Arena.SMALL, batch = "draugrHurt", timeoutTicks = 200)
    public static void draugr_has25HealthAnd8Armor(GameTestHelper helper) {
        has25HealthAnd8Armor(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: Some killed Draugr drop a small amount of Hacksilver, but not all of them.
     * WHY: DR-4 (Guide: "some of them drop a small amount").
     * HOW: See {@link #someDropALittleHacksilver}.
     */
    @GameTest(template = Arena.SMALL, batch = "draugrHurt", timeoutTicks = 200)
    public static void draugr_someDropALittleHacksilver(GameTestHelper helper) {
        someDropALittleHacksilver(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: If the game rule "doMobLoot" is switched off, killed Draugr leave nothing behind: no Hacksilver and no music disc.
     * WHY: DR-9 (Minecraft: with this rule no creature drops anything).
     * HOW: See {@link #dropNothingWithoutMobLoot}.
     */
    @GameTest(template = Arena.SMALL, batch = "draugrHurt", timeoutTicks = 200)
    public static void draugr_dropNothingWithoutMobLoot(GameTestHelper helper) {
        dropNothingWithoutMobLoot(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: A Draugr's blow only hits whoever is still within its reach when the weapon comes down, not everybody it was aimed at.
     * WHY: DR-5 (Changes: the damage matches the animation).
     * HOW: See {@link #hitMissesWhoeverIsOutOfReach}.
     * QUESTION to the author: how far should it reach? At the moment Draugr and Hel Walkers hit from 3.2 blocks away (from middle to middle,
     * about as far as a player), but according to the model files their blades end only 1 to 2 blocks from their middle when the blow
     * lands. A player can be hit although the blade visibly stops short of him. The showroom (SH-4) shows it.
     */
    @GameTest(template = Arena.LARGE, batch = "draugr", timeoutTicks = 1000)
    public static void draugr_hitMissesWhoeverIsOutOfReach(GameTestHelper helper) {
        hitMissesWhoeverIsOutOfReach(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: A Draugr comes running and shouts. A player who sprints away as soon as he hears the cry is not hit.
     * WHY: DR-5 (Decision).
     * HOW: See {@link #canBeDodgedBySprintingAway}.
     */
    @GameTest(template = Arena.LARGE, batch = "draugr", timeoutTicks = 3000)
    public static void draugr_canBeDodgedBySprintingAway(GameTestHelper helper) {
        canBeDodgedBySprintingAway(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: Just walking away from a Draugr is not enough to be safe from its blows. (That made fights trivial.)
     * WHY: DR-5 (Decision).
     * HOW: See {@link #cannotBeDodgedByWalkingAway}.
     */
    @GameTest(template = Arena.LARGE, batch = "draugr", timeoutTicks = 4000)
    public static void draugr_cannotBeDodgedByWalkingAway(GameTestHelper helper) {
        cannotBeDodgedByWalkingAway(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: A Draugr stops only for a moment when it shouts, then it runs after its victim again while it swings.
     * WHY: DR-5 (Decision).
     * HOW: See {@link #standsStillOnlyForAMoment}.
     */
    @GameTest(template = Arena.LARGE, batch = "draugr", timeoutTicks = 600)
    public static void draugr_standsStillOnlyForAMoment(GameTestHelper helper) {
        standsStillOnlyForAMoment(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: A Draugr cannot hit a player through a stone wall.
     * WHY: DR-8 (Decision).
     * HOW: See {@link #cannotHitThroughWalls}.
     */
    @GameTest(template = Arena.SMALL, batch = "draugr", timeoutTicks = 500)
    public static void draugr_cannotHitThroughWalls(GameTestHelper helper) {
        cannotHitThroughWalls(helper, DREntityTypes.DRAUGR.get());
    }

    /**
     * WHAT: When one Draugr is attacked, the others nearby come to help, even against someone they would otherwise ignore.
     * WHY: DR-6 (Guide: "small groups, attacking any who dare disturb").
     * HOW: Three Draugr stand near a harmless husk, which they ignore for three seconds. Then the husk hits one of them once.
     * Within 20 seconds all three must have struck the husk.
     */
    @GameTest(template = Arena.LARGE, batch = "draugrHelp", timeoutTicks = 3000)
    public static void draugr_comeToHelpEachOther(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, -2, 1000);
        Mob victim = arena.spawn(DREntityTypes.DRAUGR.get(), 0, 0, 0);
        List<Mob> all = List.of(victim, arena.spawn(DREntityTypes.DRAUGR.get(), -7, 0, 6), arena.spawn(DREntityTypes.DRAUGR.get(), 7, 0, 6));
        Set<Entity> attackers = AttackLog.of(husk);
        arena.after(60, () -> {
            arena.expect(attackers.isEmpty(), "The Draugr attacked the husk although it had not done anything");
            arena.expect(husk.doHurtTarget(victim), "Set-up: the husk should have hit the Draugr");
            within(arena, 400, () -> attackers.containsAll(all),
                    () -> "Only " + attackers.size() + " of 3 Draugr struck back at the husk" + (attackers.contains(victim) ? " (the one that was hit)" : ""), arena::succeed);
        });
    }

    /**
     * WHAT: Draugr live in taigas and come in small groups.
     * WHY: DR-7 (Guide).
     * HOW: See {@link #livesOnlyIn}.
     */
    @GameTest(template = Arena.SMALL, batch = "draugr")
    public static void draugr_liveInTaigas(GameTestHelper helper) {
        livesOnlyIn(helper, DREntityTypes.DRAUGR.get(), BiomeTags.IS_TAIGA);
    }

    /**
     * WHAT: Draugr are rare. A player who walks through a taiga at night meets a group about once every 500 blocks. In caves they are rarer still.
     * WHY: DR-7 (Decision).
     * HOW: See {@link #appearsRarely}.
     */
    @GameTest(template = Arena.SMALL, batch = "draugrNight", timeoutTicks = 5000)
    public static void draugr_appearRarely(GameTestHelper helper) {
        appearsRarely(helper, DREntityTypes.DRAUGR.get(), Biomes.TAIGA, 10);
    }

    /**
     * WHAT: There are no Draugr on Peaceful difficulty.
     * WHY: DR-7 (Guide; Minecraft: no monsters on Peaceful).
     * HOW: See {@link #vanishesOnPeaceful}.
     */
    @GameTest(template = Arena.SMALL, batch = "draugrPeaceful")
    public static void draugr_vanishOnPeaceful(GameTestHelper helper) {
        vanishesOnPeaceful(helper, DREntityTypes.DRAUGR.get());
    }

    // ---------------------------------------------------------------- checks used for both kinds of undead

    static void attacksPlayersOnSight(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("prey", 0, 0, -1);
        Mob mob = arena.spawn(type, 0, 0, 5);
        wall(arena, true);
        arena.after(80, () -> {
            arena.expect(!heardAttack(player), "It attacked although it could not see the player through the wall");
            arena.expect(player.getHealth() == 20, "The player was hurt although there was a wall in between, health " + player.getHealth());
            wall(arena, false);
            within(arena, 300, () -> player.getHealth() < 20, () -> "The player was not attacked within 15 seconds", () -> {
                arena.expect(player.getLastHurtByMob() == mob, "The player was hurt by something else: " + player.getLastHurtByMob());
                arena.succeed();
            });
        });
    }

    /** Builds or removes a three blocks high stone wall from one side of a small arena to the other. */
    private static void wall(Arena arena, boolean build) {
        for (int x = -6; x <= 6; x++) {
            for (int y = 0; y < 3; y++) {
                arena.setBlock(x, y, 0, build ? Blocks.STONE : Blocks.AIR);
            }
        }
    }

    static void attacksVillagers(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        LivingEntity villager = arena.spawn(EntityType.VILLAGER, 0, 0, -4);
        Mob mob = arena.spawn(type, 0, 0, 4);
        within(arena, 400, () -> villager.getHealth() < villager.getMaxHealth(), () -> "The villager was not attacked within 20 seconds", () -> {
            arena.expect(villager.getLastHurtByMob() == mob, "The villager was hurt by something else: " + villager.getLastHurtByMob());
            arena.succeed();
        });
    }

    static void hitCostsSevenHealth(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        onNormalDifficulty(arena);
        TestPlayer player = arena.player("target", 0, 0, -3);
        arena.spawn(type, 0, 0, 3);
        within(arena, 400, () -> player.getHealth() < 20, () -> "The player was not attacked within 20 seconds", () -> {
            arena.expectNear(20 - player.getHealth(), 7, 0.01, "Health lost by one hit");
            arena.succeed();
        });
    }

    /** On Easy monsters hit players less hard, on Hard harder. Only matters when the tests are run in a normal world. */
    static void onNormalDifficulty(Arena arena) {
        if (arena.level().getDifficulty() != Difficulty.NORMAL) {
            arena.level().getServer().setDifficulty(Difficulty.NORMAL, true);
        }
    }

    /**
     * Health: takes 24 health away with damage that ignores armor (the mob must survive), later one and a half more (it must die).
     * Armor: a hit of 4 must hurt it exactly as much as a dummy wearing 8 points of armor, and less than one without armor.
     */
    static void has25HealthAnd8Armor(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("tester", 0, 0, 5);
        Mob forHealth = arena.passive(type, -4, 0, 0);
        Mob forArmor = arena.passive(type, 0, 0, 0);
        Husk noArmor = arena.dummy(3, 0, 0, 25);
        Husk armor8 = arena.dummy(5, 0, 0, 25);
        armor8.getAttribute(Attributes.ARMOR).setBaseValue(8);
        arena.after(2, () -> {
            List<Float> lost = new ArrayList<>();
            for (Mob mob : List.of(forArmor, armor8, noArmor)) {
                float before = mob.getHealth();
                mob.hurt(DamageSource.playerAttack(player), 4);
                lost.add(TestPlayer.lost(mob, before));
            }
            arena.expectNear(lost.get(0), lost.get(1), 0.01, "Health lost by a hit of 4, compared with a dummy wearing 8 armor,");
            arena.expect(lost.get(0) < lost.get(2), "Its armor does not protect at all: lost " + lost.get(0) + ", without armor it is " + lost.get(2));
            forHealth.hurt(DamageSource.OUT_OF_WORLD, 24);
            arena.expect(forHealth.isAlive(), "It died from 24 damage, but should have 25 health");
        });
        arena.after(30, () -> { // a new hit counts in full only after half a second
            forHealth.hurt(DamageSource.OUT_OF_WORLD, 1.5F);
            arena.expect(!forHealth.isAlive(), "It survived 25.5 damage, but should have only 25 health");
            arena.succeed();
        });
    }

    /**
     * A player kills 400 of them, one after the other, and picks up what each one drops. More than 1 in 20 and less than 19 in 20
     * must have dropped Hacksilver ("some"), and nobody more than 4 pieces ("a small amount"). The guidebook gives no numbers: these limits
     * are generous on purpose. Four pieces make one Compressed Hacksilver.
     */
    static void someDropALittleHacksilver(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("hunter", 0, 0, 4);
        int kills = 400;
        int withHacksilver = 0;
        int most = 0;
        for (int i = 0; i < kills; i++) {
            Mob mob = arena.passive(type, 0, 0, 0);
            mob.hurt(DamageSource.playerAttack(player), 1000);
            arena.expect(!mob.isAlive(), "Set-up: it should be dead");
            int pieces = arena.itemsOnGround(DRItems.HACKSILVER.get());
            withHacksilver += pieces > 0 ? 1 : 0;
            most = Math.max(most, pieces);
            arena.find(ItemEntity.class).forEach(Entity::discard);
            mob.discard();
        }
        arena.expect(withHacksilver > kills / 20 && withHacksilver < kills * 19 / 20, "Some, but not all should drop Hacksilver: " + withHacksilver + " of " + kills + " did");
        arena.expect(most <= 4, "One of them dropped " + most + " Hacksilver, that is not a small amount");
        arena.succeed();
    }

    /**
     * A player kills 400 of them while the rule is off. Nothing at all may lie on the ground afterwards. All of it happens within one tick, and then the rule is as it was,
     * so no other arena notices.
     */
    static void dropNothingWithoutMobLoot(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("hunter", 0, 0, 4);
        arena.withoutMobLoot(() -> {
            for (int i = 0; i < 400; i++) {
                Mob mob = arena.passive(type, 0, 0, 0);
                mob.hurt(DamageSource.playerAttack(player), 1000);
                arena.expect(!mob.isAlive(), "Set-up: it should be dead");
                mob.discard();
            }
        });
        List<ItemEntity> left = arena.find(ItemEntity.class);
        arena.expect(left.isEmpty(), "Nothing should lie around, but there are " + left.size() + " things, for example " + left.stream().findFirst().map(ItemEntity::getItem).orElse(null));
        arena.succeed();
    }

    /** Whether the player heard one of the cries with which a Draugr or Hel Walker starts every attack. */
    private static boolean heardAttack(TestPlayer player) {
        return Stream.of(DRSounds.DRAUGR_ATTACK, DRSounds.HEL_WALKER_ATTACK_1, DRSounds.HEL_WALKER_ATTACK_2, DRSounds.HEL_WALKER_ATTACK_3).anyMatch(cry -> player.heard(cry.get()));
    }

    /**
     * Every attack starts with a cry; the blow lands a moment later.
     * Round 1: the player stands still. The blow must hit him.
     * Round 2: from the cry on, the player is kept four blocks away from the mob, wherever it goes. The blow must miss him, and nothing may
     * happen to him for two seconds. Four blocks is out of reach by any measure: players themselves can strike three blocks far.
     */
    static void hitMissesWhoeverIsOutOfReach(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("dodger", 0, 0, -6);
        Mob mob = arena.spawn(type, 0, 0, -14);
        within(arena, 300, () -> heardAttack(player), () -> "Round 1: the player never heard an attack", () ->
                within(arena, 40, () -> player.getHealth() < 20, () -> "Round 1: the player stood still, but was not hit", () -> {
                    recover(player, arena.at(0, 0, 4));
                    within(arena, 300, () -> heardAttack(player), () -> "Round 2: the player never heard an attack", () -> {
                        int cry = arena.time();
                        player.moveTo(mob.position().add(0, 0, 4));
                        arena.everyTick(() -> {
                            double distance = mob.distanceTo(player); // the mob has moved since the player was put there
                            arena.expect(distance > 3.5, "Set-up: the player should be out of reach, but is only " + distance + " blocks away");
                            arena.expect(player.getHealth() == 20, "The player was out of reach, but was hit from " + String.format(Locale.ROOT, "%.1f", distance) + " blocks away");
                            if (arena.time() - cry > 40) {
                                arena.succeed();
                            }
                            player.moveTo(mob.position().add(0, 0, 4));
                        });
                    });
                }));
    }

    /**
     * Five attempts, each with a new mob that comes running from 8 to 9 blocks away. When the player hears the cry, he needs a quarter of a
     * second (5 ticks) to react and then sprints straight away from it (5.6 blocks per second). None of the five blows may hit him. (That a
     * player who just stands there is hit is checked by {@link #hitMissesWhoeverIsOutOfReach}. Sprinting away does not always help against a
     * mob that already stands right in front of the player; that is the price for not being able to simply walk away.)
     */
    static void canBeDodgedBySprintingAway(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        moveAway(arena, arena.player("runner", 0, 0, -6), type, 0.28, 1, 5, new ArrayList<>(), hits ->
                arena.expect(hits.isEmpty(), "The player sprinted away after the cry, but was hit in " + hits.size() + " of 5 attempts, from a distance of " + hits + " blocks"));
    }

    /**
     * The same as {@link #canBeDodgedBySprintingAway}, but the player only walks (4.3 blocks per second), and there are eight attempts. At
     * least six of the blows must hit him.
     */
    static void cannotBeDodgedByWalkingAway(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        moveAway(arena, arena.player("walker", 0, 0, -6), type, 0.216, 1, 8, new ArrayList<>(), hits ->
                arena.expect(hits.size() >= 6, "The player only walked away after the cry, but was hit in just " + hits.size() + " of 8 attempts"));
    }

    private static void moveAway(Arena arena, TestPlayer player, EntityType<? extends Mob> type, double blocksPerTick, int attempt, int attempts, List<String> hits, Consumer<List<String>> check) {
        recover(player, arena.at(0, 0, -6));
        Mob mob = arena.spawn(type, 0, 0, -14 - attempt * 0.13);
        within(arena, 300, () -> heardAttack(player), () -> "Attempt " + attempt + ": the player never heard an attack", () -> {
            int cry = arena.time();
            boolean[] over = {false};
            arena.everyTick(() -> {
                int sinceCry = arena.time() - cry;
                if (over[0]) {
                    return;
                }
                if (player.getHealth() < 20) {
                    hits.add(String.format(Locale.ROOT, "%.1f", mob.distanceTo(player)));
                }
                if (player.getHealth() < 20 || sinceCry > 25) {
                    over[0] = true;
                    mob.discard();
                    if (attempt < attempts) {
                        arena.after(5, () -> moveAway(arena, player, type, blocksPerTick, attempt + 1, attempts, hits, check));
                    } else {
                        check.accept(hits);
                        arena.succeed();
                    }
                } else if (sinceCry >= 5) {
                    player.moveTo(player.position().add(0, 0, blocksPerTick));
                }
            });
        });
    }

    /**
     * The mob comes running. At its cry, the player is put six blocks further away, so that it has a reason to go on. In the first
     * 0.2 seconds after the cry it may only slide to a stop (less than 0.6 blocks). Before the blow lands (0.75 seconds after the cry), it
     * must have run at least 0.8 blocks further.
     */
    static void standsStillOnlyForAMoment(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("listener", 0, 0, -6);
        Mob mob = arena.spawn(type, 0, 0, -14);
        within(arena, 300, () -> heardAttack(player), () -> "The player never heard an attack", () -> {
            Vec3 atCry = mob.position();
            player.moveTo(player.position().add(0, 0, 6));
            arena.after(4, () -> {
                Vec3 afterPause = mob.position();
                arena.expect(afterPause.distanceTo(atCry) < 0.6, "It should stop when it shouts, but went on for " + afterPause.distanceTo(atCry) + " blocks");
                arena.after(10, () -> {
                    arena.expect(mob.position().distanceTo(afterPause) > 0.8, "It should run on while it swings, but moved only " + mob.position().distanceTo(afterPause) + " blocks");
                    arena.succeed();
                });
            });
        });
    }

    /** Puts the player somewhere, healthy, neither burning nor freezing, and without anything in his ears. */
    private static void recover(TestPlayer player, Vec3 pos) {
        player.setHealth(20);
        player.clearFire();
        player.setTicksFrozen(0);
        player.moveTo(pos);
        player.clearMailbox();
    }

    /**
     * The mob sees the player and comes running. When it is halfway there, a stone wall goes up right in front of the player. For five
     * seconds he must not be hurt. Then the wall disappears and the mob must hurt him, which shows that it was still after him.
     */
    static void cannotHitThroughWalls(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("mason", 0, 0, -1);
        Mob mob = arena.spawn(type, 0, 0, 6);
        within(arena, 200, () -> arena.relative(mob.position()).z < 4, () -> "Set-up: it did not come for the player", () -> {
            wall(arena, true);
            arena.after(100, () -> {
                arena.expect(player.getHealth() == 20, "The player was hurt through a stone wall, health " + player.getHealth());
                wall(arena, false);
                within(arena, 200, () -> player.getHealth() < 20, () -> "Set-up: it should attack again without the wall", arena::succeed);
            });
        });
    }

    /**
     * Asks the world data of every biome which monsters may appear there and in what group size. The mob must be listed in every
     * biome of its home climate and in no other one. A small group is at least two and at most six.
     */
    static void livesOnlyIn(GameTestHelper helper, EntityType<? extends Mob> type, TagKey<Biome> home) {
        Arena arena = Arena.of(helper);
        Registry<Biome> biomes = arena.level().registryAccess().registryOrThrow(Registry.BIOME_REGISTRY);
        Set<String> missing = new TreeSet<>();
        Set<String> unexpected = new TreeSet<>();
        for (ResourceKey<Biome> key : biomes.registryKeySet()) {
            Holder<Biome> biome = biomes.getHolderOrThrow(key);
            boolean listed = false;
            for (MobSpawnSettings.SpawnerData spawner : biome.value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap()) {
                if (spawner.type == type) {
                    listed = true;
                    arena.expect(spawner.maxCount >= 2 && spawner.maxCount <= 6, "They should come in small groups, but in " + key.location() + " it is up to " + spawner.maxCount);
                }
            }
            if (listed != biome.is(home)) {
                (listed ? unexpected : missing).add(key.location().getPath());
            }
        }
        arena.expect(biomes.getTag(home).map(tag -> tag.size() > 0).orElse(false), "Set-up: there should be biomes with the climate " + home.location());
        arena.expect(missing.isEmpty(), "Missing in " + missing);
        arena.expect(unexpected.isEmpty(), "Should not live in " + unexpected);
        arena.succeed();
    }

    /**
     * Walking hundreds of blocks takes too long for a test, so it was done once, at night and on normal, generated terrain: 24,000 blocks through
     * taigas and 14,000 through snowy plains, counting every group that came closer than 32 blocks. The numbers in the world data (12 for Draugr, 8
     * for Hel Walkers) were set so that this gives one group per 500 blocks. With them, a certain share of the monsters that appear in this
     * arena are such an undead: about 10 of 100 for Draugr, 7 of 100 for Hel Walkers.
     * <p>
     * This test checks that this share stays the same. It paints the arena with the home biome, makes it night and lets the game's own spawning
     * run on open ground, then in a dark stone hall that stands for a cave. There they must appear too, but clearly more rarely. Ordinary monsters
     * must appear in both places, which shows that both are fit for them.
     */
    static void appearsRarely(GameTestHelper helper, EntityType<? extends Mob> type, ResourceKey<Biome> home, double usualShare) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        long timeBefore = level.getDayTime();
        BlockPos spawnBefore = level.getSharedSpawnPos();
        Holder<Biome> biome = level.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY).getHolderOrThrow(home);
        level.setDayTime(18000);
        level.setDefaultSpawnPos(spawnBefore.offset(1000, 0, 0), 0); // no monsters appear close to the world spawn
        paintBiome(arena, (x, y, z, sampler) -> biome);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                arena.setBlock(x, -1, z, Blocks.STONE); // the arena floor has lamps
            }
        }
        arena.player("sleepless", 0, 60, 0).setNoGravity(true); // monsters appear only between 24 and 128 blocks away from a player
        // Light changes slowly in the game, and monsters look at it. So wait until the lamps are really dark, and later until the hall is.
        arena.when(() -> arena.time() > 40 && level.getBrightness(LightLayer.BLOCK, arena.block(0, 0, 0)) == 0, () -> letMonstersAppear(arena, outside -> {
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    arena.setBlock(x, 3, z, Blocks.STONE);
                    for (int y = 0; y < 3 && (Math.abs(x) == 6 || Math.abs(z) == 6); y++) {
                        arena.setBlock(x, y, z, Blocks.STONE);
                    }
                }
            }
            arena.when(() -> level.getBrightness(LightLayer.SKY, arena.block(0, 0, 0)) == 0, () -> letMonstersAppear(arena, cave -> {
                level.setDayTime(timeBefore);
                level.setDefaultSpawnPos(spawnBefore, 0);
                paintBiome(arena, level.getChunkSource().getGenerator().getBiomeSource());
                int here = Collections.frequency(outside, type);
                int below = Collections.frequency(cave, type);
                arena.expect(outside.size() > here && cave.size() > below, "Set-up: ordinary monsters should appear outside and in the cave");
                double share = 100.0 * here / outside.size();
                arena.expectNear(share, usualShare, usualShare * 0.35, "How many of 100 monsters on the surface are such an undead");
                double caveShare = 100.0 * below / cave.size();
                arena.expect(below > 0, "They should sometimes appear in caves, but none did among " + cave.size() + " monsters");
                arena.expect(caveShare < share * 0.6, "In caves they should be clearly rarer than on the surface, but there it is " + below + " of " + cave.size()
                        + " monsters and on the surface " + here + " of " + outside.size());
                arena.succeed();
            }));
        }));
    }

    /** Lets the game try 6000 times to put monsters into the inner arena, ten tries per tick, and removes them again at once. */
    private static void letMonstersAppear(Arena arena, Consumer<List<EntityType<?>>> then) {
        List<EntityType<?>> inside = new ArrayList<>();
        int[] tries = {0};
        int start = arena.time();
        arena.everyTick(() -> {
            for (int n = 0; n < 10 && tries[0] < 6000; n++) {
                int i = tries[0]++;
                BlockPos pos = arena.block(i % 9 - 4, 0, i / 9 % 9 - 4);
                List<Mob> appeared = new ArrayList<>();
                NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER, arena.level(), arena.level().getChunkAt(pos), pos, (kind, where, chunk) -> true, (mob, chunk) -> appeared.add(mob));
                for (Mob mob : appeared) {
                    Vec3 at = arena.relative(mob.position());
                    if (Math.abs(at.x) < 6 && Math.abs(at.z) < 6) {
                        inside.add(mob.getType());
                    }
                    mob.discard();
                }
            }
        });
        arena.when(() -> arena.time() > start + 1 && tries[0] >= 6000, () -> then.accept(inside));
    }

    /** Changes the biome of the arena and its surroundings. */
    private static void paintBiome(Arena arena, BiomeResolver biomes) {
        int chunkX = SectionPos.blockToSectionCoord(arena.block(0, 0, 0).getX());
        int chunkZ = SectionPos.blockToSectionCoord(arena.block(0, 0, 0).getZ());
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                arena.level().getChunk(chunkX + x, chunkZ + z).fillBiomesFromNoise(biomes, arena.level().getChunkSource().randomState().sampler());
            }
        }
    }

    /**
     * On Normal the mob stays for two seconds. After switching to Peaceful it must be gone at once, while a cow stays.
     */
    static void vanishesOnPeaceful(GameTestHelper helper, EntityType<? extends Mob> type) {
        Arena arena = Arena.of(helper);
        onNormalDifficulty(arena);
        Mob mob = arena.passive(type, 0, 0, 0);
        Mob cow = arena.passive(EntityType.COW, 3, 0, 0);
        arena.after(40, () -> {
            arena.expect(!mob.isRemoved(), "It vanished on Normal difficulty");
            arena.level().getServer().setDifficulty(Difficulty.PEACEFUL, true);
            arena.after(5, () -> {
                arena.level().getServer().setDifficulty(Difficulty.NORMAL, true);
                arena.expect(!cow.isRemoved(), "Set-up: the cow should stay on Peaceful");
                arena.expect(mob.isRemoved(), "It is still there on Peaceful difficulty");
                arena.succeed();
            });
        });
    }

    /** Writes down who strikes a creature. Two blows in the same moment both count, although only the first one does damage. */
    public static final class AttackLog {
        private final LivingEntity victim;
        private final Set<Entity> attackers = new HashSet<>();

        private AttackLog(LivingEntity victim) {
            this.victim = victim;
        }

        /** The attackers of this creature from now on; the set fills up by itself. */
        static Set<Entity> of(LivingEntity victim) {
            AttackLog log = new AttackLog(victim);
            MinecraftForge.EVENT_BUS.register(log);
            return log.attackers;
        }

        @SubscribeEvent
        public void onAttack(LivingAttackEvent event) {
            if (this.victim.isRemoved()) {
                MinecraftForge.EVENT_BUS.unregister(this); // the test is over
            } else if (event.getEntity() == this.victim && event.getSource().getEntity() != null) {
                this.attackers.add(event.getSource().getEntity());
            }
        }
    }

    /** Goes on with {@code then} as soon as something happens; the test fails if it does not happen within this many ticks. */
    static void within(Arena arena, int ticks, BooleanSupplier happened, Supplier<String> otherwise, Runnable then) {
        boolean[] done = {false};
        arena.when(happened, () -> {
            done[0] = true;
            then.run();
        });
        arena.after(ticks, () -> {
            if (!done[0]) {
                arena.expect(false, otherwise.get());
            }
        });
    }
}
