package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.init.DREntityTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.Tags;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * The Hel Walker: whom it hunts, how hard it hits, that its victims freeze, how fast it is, what it drops and where it lives.
 * <p>
 * What is promised for Draugr and Hel Walkers alike is checked with the shared checks at the end of {@link DraugrTests}.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class HelWalkerTests {

    /**
     * WHAT: A Hel Walker that sees a player comes and attacks, without being provoked. As long as it cannot see the player, it does not.
     * WHY: HW-1 (Guide).
     * HOW: The player stands right behind a stone wall. For four seconds the Hel Walker on the other side must not even raise its
     * weapon. Then the wall disappears and the Hel Walker has to come and hurt the player by itself.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalker", timeoutTicks = 500)
    public static void helWalker_attacksPlayersOnSight(GameTestHelper helper) {
        DraugrTests.attacksPlayersOnSight(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: A Hel Walker hunts villagers as well.
     * WHY: HW-1 (Guide).
     * HOW: A villager stands eight blocks away. The Hel Walker has to walk there and hurt it by itself.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalker", timeoutTicks = 500)
    public static void helWalker_attacksVillagers(GameTestHelper helper) {
        DraugrTests.attacksVillagers(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: One hit of a Hel Walker costs a player without armor 7 health (three and a half hearts) on Normal difficulty.
     * WHY: HW-3 (Setting).
     * HOW: The Hel Walker attacks a waiting player by itself; the health lost by the first hit is measured.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalker", timeoutTicks = 500)
    public static void helWalker_hitCostsSevenHealth(GameTestHelper helper) {
        DraugrTests.hitCostsSevenHealth(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: A player hit by a Hel Walker is frozen by 80 ticks (the frost at the edge of the screen; 140 is frozen through).
     * WHY: HW-2 (Guide, Setting).
     * HOW: The Hel Walker hits a waiting player who was not cold at all. The frost is read right after the hit.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalker", timeoutTicks = 500)
    public static void helWalker_freezesPlayer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        frozenByHit(arena, arena.player("cold", 0, 0, -3), 0, 80);
    }

    /**
     * WHAT: Whoever is already half frozen gets 80 ticks of frost on top.
     * WHY: HW-2 (Setting: the time is "added").
     * HOW: The player is kept at a frost of 40 until the Hel Walker hits. Right after the hit it must be 120.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalker", timeoutTicks = 500)
    public static void helWalker_freezesColdPlayerFurther(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        frozenByHit(arena, arena.player("colder", 0, 0, -3), 40, 120);
    }

    /**
     * WHAT: A villager hit by a Hel Walker freezes too.
     * WHY: HW-2 (Guide: "can freeze their enemies").
     * HOW: Like the test with the player, with a villager.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalker", timeoutTicks = 500)
    public static void helWalker_freezesVillager(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        frozenByHit(arena, arena.spawn(EntityType.VILLAGER, 0, 0, -3), 0, 80);
    }

    private static void frozenByHit(Arena arena, LivingEntity victim, int frostBefore, int intendedFrost) {
        arena.spawn(DREntityTypes.HEL_WALKER.get(), 0, 0, 3);
        float health = victim.getHealth();
        boolean[] hit = {false};
        arena.everyTick(() -> {
            if (victim.getHealth() < health) {
                hit[0] = true;
                arena.expectNear(victim.getTicksFrozen(), intendedFrost, 4, "Frost after the hit"); // it thaws by 2 every tick
                arena.succeed();
            } else if (frostBefore > 0) {
                victim.setTicksFrozen(frostBefore);
            }
        });
        arena.after(400, () -> arena.expect(hit[0], "The Hel Walker never hit its victim"));
    }

    /**
     * WHAT: A Hel Walker has 25 health, and its hide protects it like 8 points of armor.
     * WHY: HW-3 (Setting).
     * HOW: See {@link DraugrTests#has25HealthAnd8Armor}.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalkerHurt", timeoutTicks = 200)
    public static void helWalker_has25HealthAnd8Armor(GameTestHelper helper) {
        DraugrTests.has25HealthAnd8Armor(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: Some killed Hel Walkers drop a small amount of Hacksilver, but not all of them.
     * WHY: HW-4 (Guide: "some of them drop a small amount").
     * HOW: See {@link DraugrTests#someDropALittleHacksilver}.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalkerHurt", timeoutTicks = 200)
    public static void helWalker_someDropALittleHacksilver(GameTestHelper helper) {
        DraugrTests.someDropALittleHacksilver(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: If the game rule "doMobLoot" is switched off, killed Hel Walkers leave nothing behind: no Hacksilver and no music disc.
     * WHY: DR-9 (Minecraft: with this rule no creature drops anything).
     * HOW: See {@link DraugrTests#dropNothingWithoutMobLoot}.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalkerHurt", timeoutTicks = 200)
    public static void helWalker_dropNothingWithoutMobLoot(GameTestHelper helper) {
        DraugrTests.dropNothingWithoutMobLoot(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: A Hel Walker that chases a player is clearly faster than a zombie.
     * WHY: HW-5 (Guide: "they are very fast").
     * HOW: A race on two lanes with a wall in between. At the end of each lane waits a player as bait. The test measures how
     * long each of the two needs for the same 20 blocks; the Hel Walker must need at least a fifth less time than the zombie.
     */
    @GameTest(template = Arena.LARGE, batch = "helWalker", timeoutTicks = 3000)
    public static void helWalker_isFasterThanZombie(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int z = -19; z <= 19; z++) {
            for (int y = 0; y < 4; y++) {
                arena.setBlock(0, y, z, Blocks.STONE);
            }
        }
        arena.player("bait 1", -5, 0, 15);
        arena.player("bait 2", 5, 0, 15);
        Mob helWalker = arena.spawn(DREntityTypes.HEL_WALKER.get(), -5, 0, -15);
        Zombie zombie = arena.spawn(EntityType.ZOMBIE, 5, 0, -15);
        zombie.setBaby(false);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // against the sun
        int[] helWalkerTicks = {0};
        int[] zombieTicks = {0};
        arena.everyTick(() -> {
            helWalkerTicks[0] += isOnTrack(arena, helWalker) ? 1 : 0;
            zombieTicks[0] += isOnTrack(arena, zombie) ? 1 : 0;
        });
        DraugrTests.within(arena, 600, () -> isInGoal(arena, helWalker) && isInGoal(arena, zombie), () -> "They did not both reach the goal within 30 seconds, Hel Walker at "
                + arena.relative(helWalker.position()) + ", zombie at " + arena.relative(zombie.position()), () -> {
            arena.expect(helWalkerTicks[0] <= zombieTicks[0] * 0.8, "The Hel Walker needed " + helWalkerTicks[0] + " ticks for 20 blocks, the zombie " + zombieTicks[0]);
            arena.succeed();
        });
    }

    /** Between the starting line (z = -12) and the finishing line (z = 8). */
    private static boolean isOnTrack(Arena arena, Mob runner) {
        return arena.relative(runner.position()).z >= -12 && !isInGoal(arena, runner);
    }

    private static boolean isInGoal(Arena arena, Mob runner) {
        return arena.relative(runner.position()).z >= 8;
    }

    /**
     * WHAT: A Hel Walker's blow only hits whoever is still within its reach when the weapon comes down, not everybody it was aimed at.
     * WHY: HW-6 (Changes: the damage matches the animation).
     * HOW: See {@link DraugrTests#hitMissesWhoeverIsOutOfReach}.
     */
    @GameTest(template = Arena.LARGE, batch = "helWalker", timeoutTicks = 1000)
    public static void helWalker_hitMissesWhoeverIsOutOfReach(GameTestHelper helper) {
        DraugrTests.hitMissesWhoeverIsOutOfReach(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: A Hel Walker comes running and shouts. A player who sprints away as soon as he hears the cry is not hit.
     * WHY: HW-6 (Decision).
     * HOW: See {@link DraugrTests#canBeDodgedBySprintingAway}.
     */
    @GameTest(template = Arena.LARGE, batch = "helWalker", timeoutTicks = 3000)
    public static void helWalker_canBeDodgedBySprintingAway(GameTestHelper helper) {
        DraugrTests.canBeDodgedBySprintingAway(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: Just walking away from a Hel Walker is not enough to be safe from its blows. (That made fights trivial.)
     * WHY: HW-6 (Decision).
     * HOW: See {@link DraugrTests#cannotBeDodgedByWalkingAway}.
     */
    @GameTest(template = Arena.LARGE, batch = "helWalker", timeoutTicks = 4000)
    public static void helWalker_cannotBeDodgedByWalkingAway(GameTestHelper helper) {
        DraugrTests.cannotBeDodgedByWalkingAway(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: A Hel Walker stops only for a moment when it shouts, then it runs after its victim again while it swings.
     * WHY: HW-6 (Decision).
     * HOW: See {@link DraugrTests#standsStillOnlyForAMoment}.
     */
    @GameTest(template = Arena.LARGE, batch = "helWalker", timeoutTicks = 600)
    public static void helWalker_standsStillOnlyForAMoment(GameTestHelper helper) {
        DraugrTests.standsStillOnlyForAMoment(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: A Hel Walker cannot hit a player through a stone wall.
     * WHY: DR-8 (Decision).
     * HOW: See {@link DraugrTests#cannotHitThroughWalls}.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalker", timeoutTicks = 500)
    public static void helWalker_cannotHitThroughWalls(GameTestHelper helper) {
        DraugrTests.cannotHitThroughWalls(helper, DREntityTypes.HEL_WALKER.get());
    }

    /**
     * WHAT: Hel Walkers live in snowy biomes and come in small groups.
     * WHY: DR-7 (Guide).
     * HOW: See {@link DraugrTests#livesOnlyIn}. "Snowy" is what Forge lists as snowy.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalker")
    public static void helWalker_liveInSnowyBiomes(GameTestHelper helper) {
        DraugrTests.livesOnlyIn(helper, DREntityTypes.HEL_WALKER.get(), Tags.Biomes.IS_SNOWY);
    }

    /**
     * WHAT: Hel Walkers are rare. A player who walks through snowy plains at night meets a group about once every 500 blocks. In caves they are
     * rarer still.
     * WHY: DR-7 (Decision).
     * HOW: See {@link DraugrTests#appearsRarely}.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalkerNight", timeoutTicks = 5000)
    public static void helWalker_appearRarely(GameTestHelper helper) {
        DraugrTests.appearsRarely(helper, DREntityTypes.HEL_WALKER.get(), Biomes.SNOWY_PLAINS, 7);
    }

    /**
     * WHAT: There are no Hel Walkers on Peaceful difficulty.
     * WHY: DR-7 (Guide; Minecraft: no monsters on Peaceful).
     * HOW: See {@link DraugrTests#vanishesOnPeaceful}.
     */
    @GameTest(template = Arena.SMALL, batch = "helWalkerPeaceful")
    public static void helWalker_vanishOnPeaceful(GameTestHelper helper) {
        DraugrTests.vanishesOnPeaceful(helper, DREntityTypes.HEL_WALKER.get());
    }
}
