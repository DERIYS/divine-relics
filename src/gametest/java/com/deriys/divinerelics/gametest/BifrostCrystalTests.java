package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.crater.BifrostCrystal;
import com.deriys.divinerelics.progression.crater.CrystalState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** The crystals in the cores of the craters, and the three waves that their light calls. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class BifrostCrystalTests {
    private static final String BATCH = "bifrost_crystal";

    private static BlockPos crystal(Arena arena) {
        DraugrTests.onNormalDifficulty(arena);
        arena.setBlock(0, 0, 0, DRBlocks.BIFROST_CRYSTAL.get());
        return arena.block(0, 0, 0);
    }

    private static TestPlayer tough(Arena arena, String name, double x, double z) {
        TestPlayer player = arena.player(name, x, 0, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024.0D);
        player.setHealth(1024.0F);
        return player;
    }

    private static List<Mob> dead(Arena arena) {
        return arena.find(Mob.class).stream().filter(mob -> mob.isAlive() && (mob.getType() == DREntityTypes.DRAUGR.get() || mob.getType() == DREntityTypes.HEL_WALKER.get())).toList();
    }

    private static CrystalState state(Arena arena, BlockPos pos) {
        return arena.level().getBlockState(pos).getValue(BifrostCrystal.STATE);
    }

    private static int crystals(Player player) {
        return player.getInventory().countItem(DRItems.BIFROST_CRYSTAL.get());
    }

    /** As soon as a wave is there and complete it is counted and struck down. */
    private static List<Integer> strikesDownEveryWave(Arena arena) {
        List<Integer> waves = new ArrayList<>();
        int[] rests = {0};
        arena.everyTick(() -> {
            List<Mob> wave = dead(arena);
            if (!wave.isEmpty() && ++rests[0] >= 5) {
                rests[0] = 0;
                waves.add(wave.size());
                wave.forEach(one -> one.hurt(DamageSource.OUT_OF_WORLD, 100000.0F));
            }
        });
        return waves;
    }

    /**
     * WHAT: Whoever touches the crystal calls three waves, for two players 9, 10 and 11, twice as many as for one. Everybody who is still there in the end gets a crystal and a rune, but only once from this crater.
     * WHY: WR-21.
     * HOW: One of two players touches it, and every wave is counted and struck down. Then the first one touches it once more: nothing may happen.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 900)
    public static void crystal_threeWavesAndOneForEverybody(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer first = tough(arena, "First", 2, 2);
        TestPlayer second = tough(arena, "Second", -2, 2);
        BlockPos pos = crystal(arena);
        List<Integer> waves = strikesDownEveryWave(arena);
        arena.after(3, () -> {
            first.rightClickBlock(pos, Direction.UP);
            arena.expect(state(arena, pos) == CrystalState.CALLS, "The crystal does not call anybody");
        });
        arena.when(() -> arena.time() > 10 && state(arena, pos) != CrystalState.CALLS, () -> {
            arena.expect(waves.equals(List.of(9, 10, 11)), "The waves should have 9, 10 and 11, but had " + waves);
            for (TestPlayer player : new TestPlayer[]{first, second}) {
                arena.expect(crystals(player) == 1 && player.getInventory().countItem(DRItems.RUNE_STONE.get()) == 1, player.getName().getString() + " has " + crystals(player) + " crystals and " + player.getInventory().countItem(DRItems.RUNE_STONE.get()) + " runes");
            }
            first.rightClickBlock(pos, Direction.UP);
            arena.expect(state(arena, pos) == CrystalState.WHOLE, "The same player can call the dead again for a second crystal");
            arena.setBlock(0, 0, 0, Blocks.AIR);
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever dies or runs away loses the crystal; the other one still gets theirs.
     * WHY: WR-22.
     * HOW: Of three players one is killed during the first wave and one is taken 30 blocks away and comes back at once. The third holds out.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 900)
    public static void crystal_isLostByWhoeverRunsAway(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer stays = tough(arena, "Stays", 2, 2);
        TestPlayer dies = tough(arena, "Dies", -2, 2);
        TestPlayer runs = tough(arena, "Runs", 2, -2);
        BlockPos pos = crystal(arena);
        arena.after(3, () -> stays.rightClickBlock(pos, Direction.UP));
        arena.after(20, () -> {
            dies.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
            runs.setPos(runs.position().add(0.0D, 30.0D, 0.0D));
        });
        TestPlayer[] risen = {null};
        arena.after(23, () -> {
            runs.setPos(runs.position().add(0.0D, -30.0D, 0.0D));
            risen[0] = dies.respawn(arena.at(-2, 0, 2));
        });
        strikesDownEveryWave(arena);
        arena.when(() -> arena.time() > 30 && state(arena, pos) != CrystalState.CALLS, () -> {
            arena.expect(crystals(stays) == 1, "Who held out has " + crystals(stays) + " crystals");
            arena.expect(crystals(runs) == 0, "Who ran away got a crystal");
            arena.expect(crystals(risen[0]) == 0, "Who died got a crystal");
            arena.setBlock(0, 0, 0, Blocks.AIR);
            arena.succeed();
        });
    }

    /**
     * WHAT: If nobody is left, the wave vanishes and the crystal sleeps. After 20 minutes it is there again.
     * WHY: WR-22.
     * HOW: The only player is killed while the first wave is there. Then the time until the crystal wakes is shortened in what it has saved.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void crystal_sleepsWhenEverybodyIsGone(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = tough(arena, "Alone", 2, 2);
        BlockPos pos = crystal(arena);
        arena.after(3, () -> player.rightClickBlock(pos, Direction.UP));
        arena.when(() -> !dead(arena).isEmpty(), () -> {
            player.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
            arena.after(5, () -> {
                arena.expect(state(arena, pos) == CrystalState.ASLEEP && dead(arena).isEmpty(), "The crystal should sleep and nobody be left, but it is " + state(arena, pos) + " and there are " + dead(arena).size());
                TestPlayer risen = player.respawn(arena.at(2, 0, 2));
                risen.rightClickBlock(pos, Direction.UP);
                arena.expect(state(arena, pos) == CrystalState.ASLEEP, "It can be touched although it sleeps");
                CompoundTag saved = arena.level().getBlockEntity(pos).saveWithoutMetadata();
                arena.expectNear(saved.getLong("AsleepUntil") - arena.level().getGameTime(), 24000, 20, "Ticks for which it sleeps");
                saved.putLong("AsleepUntil", arena.level().getGameTime() + 5);
                arena.level().getBlockEntity(pos).load(saved);
                arena.after(10, () -> {
                    arena.expect(state(arena, pos) == CrystalState.WHOLE, "It has not woken again");
                    arena.setBlock(0, 0, 0, Blocks.AIR);
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: A fight for a crystal goes on after the world was closed in the middle, and nobody wins it that way.
     * WHY: WR-21, WR-22.
     * HOW: In the middle of the first wave the crystal is saved and loaded, and the player joins again. Nothing may be won, and the same wave must still count: after it has been struck down two more come.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1200)
    public static void crystal_goesOnAfterLoading(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer before = tough(arena, "Returns", 2, 2);
        BlockPos pos = crystal(arena);
        arena.after(3, () -> before.rightClickBlock(pos, Direction.UP));
        arena.when(() -> !dead(arena).isEmpty(), () -> {
            CompoundTag saved = arena.level().getBlockEntity(pos).saveWithoutMetadata();
            arena.setBlock(0, 0, 0, Blocks.AIR);
            TestPlayer player = before.reconnect();
            arena.setBlock(0, 0, 0, DRBlocks.BIFROST_CRYSTAL.get().defaultBlockState().setValue(BifrostCrystal.STATE, CrystalState.CALLS));
            arena.level().getBlockEntity(pos).load(saved);
            arena.after(10, () -> {
                arena.expect(state(arena, pos) == CrystalState.CALLS && crystals(player) == 0, "The fight is over after loading");
                List<Integer> waves = strikesDownEveryWave(arena);
                arena.when(() -> state(arena, pos) != CrystalState.CALLS, () -> {
                    arena.expect(waves.equals(List.of(4, 5, 6)), "The waves should have 4, 5 and 6, but had " + waves);
                    arena.expect(crystals(player) == 1, "The player has " + crystals(player) + " crystals");
                    arena.setBlock(0, 0, 0, Blocks.AIR);
                    arena.succeed();
                });
            });
        });
    }

    /** Changes what the crystal has counted, as if time had passed. */
    private static void passes(Arena arena, BlockPos pos, String what, int ticks) {
        CompoundTag saved = arena.level().getBlockEntity(pos).saveWithoutMetadata();
        saved.putInt(what, ticks);
        arena.level().getBlockEntity(pos).load(saved);
    }

    /**
     * WHAT: Nobody wins a crystal by waiting where the dead do not reach them: the next wave comes after 90 seconds, but as long as one of them is left nothing is won. After 8 minutes it is lost, and none of them
     * stays behind.
     * WHY: WR-21, WR-22.
     * HOW: A player who cannot be hurt calls them and strikes nobody. The time until the next wave is shortened twice, so that all 15 are there. Much later than after the last wave it must still not be won. Then
     *      the time limit is over.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 600)
    public static void crystal_isNotWonByWaiting(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = tough(arena, "Pillar", 2, 2);
        arena.everyTick(() -> player.setHealth(player.getMaxHealth()));
        BlockPos pos = crystal(arena);
        arena.after(3, () -> player.rightClickBlock(pos, Direction.UP));
        arena.when(() -> dead(arena).size() == 4, () -> {
            passes(arena, pos, "Since", 1795);
            arena.after(10, () -> {
                arena.expect(dead(arena).size() == 9, "After 90 seconds the second wave should join the first, but there are " + dead(arena).size());
                passes(arena, pos, "Since", 1795);
                arena.after(10, () -> {
                    arena.expect(dead(arena).size() == 15, "All three waves together should be 15, but there are " + dead(arena).size());
                    passes(arena, pos, "Since", 5000);
                    arena.after(80, () -> {
                        arena.expect(state(arena, pos) == CrystalState.CALLS && crystals(player) == 0, "The crystal is won although the dead are still there");
                        passes(arena, pos, "Lasts", 9600);
                        arena.after(5, () -> {
                            arena.expect(state(arena, pos) == CrystalState.ASLEEP && crystals(player) == 0 && dead(arena).isEmpty(), "After 8 minutes it should be lost and nobody left, but it is " + state(arena, pos) + " with " + dead(arena).size());
                            arena.setBlock(0, 0, 0, Blocks.AIR);
                            arena.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * WHAT: Whoever has just lost their connection when the crystal is won gets theirs when they are back, and only once. One of the dead who was not loaded at that moment is gone as soon as they are.
     * WHY: WR-22.
     * HOW: Two players call the waves. During the last one the second leaves the game, and one of the dead is unloaded. The first strikes down the rest. Then both come back.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1200)
    public static void crystal_waitsForALostConnection(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer stays = tough(arena, "Stays", 2, 2);
        TestPlayer lost = tough(arena, "Lost line", -2, 2);
        BlockPos pos = crystal(arena);
        arena.after(3, () -> stays.rightClickBlock(pos, Direction.UP));
        CompoundTag[] unloaded = {null};
        int[] rests = {0};
        arena.everyTick(() -> {
            List<Mob> wave = dead(arena);
            if (!wave.isEmpty() && state(arena, pos) == CrystalState.CALLS && ++rests[0] >= 5) {
                rests[0] = 0;
                if (wave.size() == 11 && unloaded[0] == null) { // the last one for two players
                    lost.leave();
                    unloaded[0] = new CompoundTag();
                    wave.get(0).save(unloaded[0]);
                    wave.get(0).remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                }
                dead(arena).forEach(one -> one.hurt(DamageSource.OUT_OF_WORLD, 100000.0F));
            }
        });
        arena.when(() -> arena.time() > 10 && state(arena, pos) != CrystalState.CALLS, () -> {
            arena.expect(crystals(stays) == 1 && unloaded[0] != null, "Set-up: the first player should have won, and one of the dead should have been unloaded");
            TestPlayer back = lost.rejoin();
            arena.expect(crystals(back) == 1 && back.getInventory().countItem(DRItems.RUNE_STONE.get()) == 1, "Who had lost the connection has " + crystals(back) + " crystals");
            TestPlayer again = back.reconnect();
            arena.expect(crystals(again) == 1, "After joining once more they have " + crystals(again));
            Entity late = arena.add(EntityType.loadEntityRecursive(unloaded[0], arena.level(), entity -> entity));
            arena.after(50, () -> {
                arena.expect(late.isRemoved(), "One of the dead stays behind although nobody calls them any more");
                arena.setBlock(0, 0, 0, Blocks.AIR);
                arena.succeed();
            });
        });
    }
}
