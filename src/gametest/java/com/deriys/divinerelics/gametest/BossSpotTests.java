package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.deriys.divinerelics.miniboss.spot.BossSpot;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The places where bosses belong: they appear there, go back there, and are there only once. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class BossSpotTests {
    private static final String BATCH = "boss_spot";
    /** So close somebody has to come in these tests to wake it, and so far the fight may go: less than the next arena is away. */
    private static final double WAKES = 4.0D;
    private static final double RANGE = 12.0D;
    /** It looks round once a second. */
    private static final int LOOKS = 25;

    /** The Traveller's place in the middle of the arena, as the file of a structure would bring it along. */
    private static BlockPos spot(Arena arena, int returns) {
        return spot(arena, "traveller", returns);
    }

    private static BlockPos spot(Arena arena, String boss, int returns) {
        BlockPos place = arena.block(0, 0, 0);
        arena.level().setBlockAndUpdate(place, DRBlocks.BOSS_SPOT.get().defaultBlockState().setValue(BossSpot.FACING, Direction.NORTH));
        CompoundTag tag = new CompoundTag();
        tag.putString("Boss", "divinerelics:" + boss);
        tag.putDouble("Wakes", WAKES);
        tag.putDouble("Range", RANGE);
        tag.putInt("Returns", returns);
        arena.level().getBlockEntity(place).load(tag);
        return place;
    }

    private static boolean isThere(Arena arena, BlockPos place) {
        return arena.level().getBlockState(place).is(DRBlocks.BOSS_SPOT.get());
    }

    /** Somebody who survives a whole fight without doing anything. */
    private static TestPlayer visitor(Arena arena, String name, double z) {
        TestPlayer player = arena.player(name, 0, 0, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0D);
        player.setHealth(100000.0F);
        return player;
    }

    /** Somebody beats it, however strong it is. */
    private static void beat(MiniBoss boss, TestPlayer by) {
        boss.setLastHurtByPlayer(by);
        boss.hurt(DamageSource.OUT_OF_WORLD, 1000000.0F);
    }

    private static Traveller only(Arena arena) {
        List<Traveller> all = arena.find(Traveller.class);
        arena.expect(all.size() == 1, all.size() + " of them are there instead of one");
        return all.get(0);
    }

    /**
     * WHAT: A boss lies asleep in its place as soon as anybody comes near, and nothing moves it. When somebody comes close enough who can fight it, it turns to them and introduces itself. There is only one.
     * WHY: MB-25.
     * HOW: A player in creative mode stands right beside the place, and one who can fight too far away to wake him. For three seconds exactly one Traveller has to sleep in the middle, turned as his place
     * says, without a move and without a step, also when something pulls at him as a fishing rod would. Then the second player comes close from the other side: about a second later he has to introduce himself in the same place, and be turned to that player soon after.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void bossSpot_sleepsUntilSomebodyComes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        spot(arena, 0);
        TestPlayer player = visitor(arena, "Visitor", 7);
        arena.player("Builder", 2, 0, 0).setGameMode(GameType.CREATIVE);
        for (int tick : new int[]{LOOKS, 60, 85}) {
            arena.after(tick, () -> {
                Traveller boss = only(arena);
                arena.expect(boss.isAsleep() && boss.getMove() == null && !boss.isIntroduced(), "he does not sleep but does " + boss.getMove());
                arena.expect(Mth.degreesDifferenceAbs(boss.getYRot(), Direction.NORTH.toYRot()) < 1.0F, "he sleeps turned to " + boss.getYRot() + " and not as his place says");
                arena.expect(arena.relative(boss.position()).horizontalDistance() < 0.05D, "he sleeps at " + arena.relative(boss.position()) + " and not in his place");
            });
        }
        arena.after(65, () -> only(arena).setDeltaMovement(0.8D, 0.2D, 0.5D));
        arena.after(90, () -> player.setPos(arena.at(-3, 0, 0)));
        arena.after(90 + 4, () -> {
            Traveller boss = only(arena);
            arena.expect(!boss.isAsleep() && boss.isDoing(BossMove.INTRO), "he does not introduce himself but does " + boss.getMove());
        });
        arena.after(90 + 20, () -> {
            Traveller boss = only(arena);
            arena.expect(arena.relative(boss.position()).horizontalDistance() < 0.3D, "he stands at " + arena.relative(boss.position()) + " and not in his place");
            Vec3 way = player.position().subtract(boss.position());
            double yaw = Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG - 90.0D;
            arena.expect(Mth.degreesDifferenceAbs(boss.getYRot(), (float) yaw) < 5.0F, "he looks past the player, " + boss.getYRot() + " instead of " + yaw);
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever strikes a sleeping boss wakes it, also from afar. That first blow does nothing to it.
     * WHY: MB-25.
     * HOW: A player too far away to wake the Traveller strikes him as with an arrow. He has to introduce himself at once and have all of his health.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void bossSpot_wakesWhenItsBossIsStruck(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        spot(arena, 0);
        TestPlayer player = visitor(arena, "Archer", 7);
        arena.after(LOOKS, () -> {
            Traveller boss = only(arena);
            arena.expect(boss.isAsleep(), "Set-up: he is awake already");
            boss.hurt(DamageSource.playerAttack(player), 5.0F);
            arena.expect(!boss.isAsleep() && boss.isDoing(BossMove.INTRO), "he sleeps on although somebody has struck him");
            arena.expectNear(boss.getHealth(), boss.getMaxHealth(), 0.01D, "his health after the blow that woke him");
            arena.succeed();
        });
    }

    /** A chest as a structure brings it along, or one that belongs to somebody. */
    private static BlockPos chest(Arena arena, int x, int z, boolean isTreasure) {
        BlockPos place = arena.block(x, 0, z);
        arena.level().setBlockAndUpdate(place, Blocks.CHEST.defaultBlockState());
        if (isTreasure) {
            RandomizableContainerBlockEntity.setLootTable(arena.level(), RandomSource.create(1L), place, BuiltInLootTables.SIMPLE_DUNGEON);
        }
        return place;
    }

    /**
     * WHAT: Whoever opens a treasure near a sleeping boss that nobody has opened yet wakes it, also from farther away than it would wake by itself. Other chests do not matter.
     * WHY: MB-25.
     * HOW: A player stands too far away to wake the Traveller and opens an ordinary chest: he sleeps on. Then they open one that still has its loot table. He has to introduce himself at once.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void bossSpot_guardsItsTreasure(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        spot(arena, 0);
        TestPlayer player = visitor(arena, "Thief", 8);
        BlockPos own = chest(arena, 2, 8, false);
        BlockPos treasure = chest(arena, -2, 8, true);
        arena.after(LOOKS, () -> {
            player.rightClickBlock(own, Direction.UP);
            arena.expect(only(arena).isAsleep(), "an ordinary chest woke him");
            player.closeContainer();
            player.rightClickBlock(treasure, Direction.UP);
            arena.expect(only(arena).isDoing(BossMove.INTRO), "he sleeps on although somebody has opened his treasure");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever breaks the treasure to get at what is in it wakes the boss as well.
     * WHY: MB-25.
     * HOW: A player too far away to wake the Traveller breaks the chest that still has its loot table.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void bossSpot_guardsItsTreasureFromBreaking(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        spot(arena, 0);
        TestPlayer player = visitor(arena, "Robber", 8);
        BlockPos treasure = chest(arena, -2, 8, true);
        arena.after(LOOKS, () -> {
            arena.expect(only(arena).isAsleep(), "Set-up: he is awake already");
            player.gameMode.destroyBlock(treasure);
            arena.expect(arena.level().getBlockState(treasure).isAir(), "Set-up: the chest is still there");
            arena.expect(only(arena).isDoing(BossMove.INTRO), "he sleeps on although somebody has broken his treasure");
            arena.succeed();
        });
    }

    /**
     * WHAT: When nobody is left whom it could fight, a boss goes back to its place after half a minute and has all of its health when somebody comes again. A boss from a spawn egg stays.
     * WHY: MB-26.
     * HOW: The Traveller has woken and is badly hurt; a Hateful without a place stands beside him. The only player leaves the game. After 25 seconds he is still there, after 35 seconds he is gone, his
     * place is still there, and the Hateful has stayed. Then somebody else comes, and he appears with full health.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "_alone", timeoutTicks = 1200) // whoever is in the next arena would be company
    public static void bossSpot_takesItsBossBackHealed(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = spot(arena, 0);
        TestPlayer player = visitor(arena, "Loser", 3);
        arena.after(LOOKS, () -> {
            only(arena).setHealth(10.0F);
            arena.spawn(DREntityTypes.HATEFUL.get(), 6, 0, 6);
            player.leave();
        });
        arena.after(LOOKS + 500, () -> only(arena));
        arena.after(LOOKS + 700, () -> {
            arena.expect(arena.find(Traveller.class).isEmpty(), "he is still there although everybody has left");
            arena.expect(isThere(arena, place), "his place is gone");
            arena.expect(arena.find(Hateful.class).size() == 1, "the one without a place has gone as well");
            arena.find(Hateful.class).forEach(MiniBoss::discard);
            visitor(arena, "Next", 3);
        });
        arena.after(LOOKS + 700 + LOOKS, () -> {
            Traveller boss = only(arena);
            arena.expectNear(boss.getHealth(), boss.getMaxHealth(), 0.01D, "his health when he comes again");
            arena.succeed();
        });
    }

    /**
     * WHAT: Once a boss is beaten its place is over, and it does not come again.
     * WHY: MB-27.
     * HOW: The Traveller wakes and is killed, with the player beside the place all the time. Long after his death nobody is there, and the place is gone.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void bossSpot_isOverWhenItsBossIsBeaten(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = spot(arena, 0);
        TestPlayer player = visitor(arena, "Winner", 3);
        arena.after(LOOKS, () -> {
            Traveller boss = only(arena);
            beat(boss, player);
            arena.expect(!isThere(arena, place), "the place is still there although he is beaten");
            arena.after(boss.getDeathTime() + 60, () -> {
                arena.expect(arena.find(MiniBoss.class).isEmpty(), "he is there again");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: If a boss dies without having been beaten by players, for instance because another boss has killed it, its place is not over. It lies there again as soon as the dead one is gone.
     * WHY: MB-27.
     * HOW: The Traveller dies of something that nobody has done. While he is dying nobody else may lie there. A little after he is gone a new one has to be there, with full health.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void bossSpot_isNotOverIfNobodyHasBeatenIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = spot(arena, 0);
        visitor(arena, "Bystander", 3);
        arena.after(LOOKS, () -> {
            Traveller boss = only(arena);
            boss.hurt(DamageSource.OUT_OF_WORLD, 1000000.0F);
            arena.after(boss.getDeathTime() - 5, () -> arena.expect(only(arena) == boss, "another one is there already"));
            arena.after(boss.getDeathTime() + 2 * LOOKS + 5, () -> {
                arena.expect(isThere(arena, place), "the place is gone although no player has beaten him");
                Traveller next = only(arena);
                arena.expect(next != boss && next.getHealth() == next.getMaxHealth(), "he is not there again");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Sigrun comes down in her place, from whatever side her visitor comes.
     * WHY: MB-25.
     * HOW: Her place looks north, and somebody comes from the south, right behind her. When her introduction is over she has to stand no more than two blocks away from her place, turned to the visitor.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 260)
    public static void bossSpot_sigrunLandsInHerPlace(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        spot(arena, "sigrun", 0);
        visitor(arena, "Challenger", 3.5);
        arena.when(() -> arena.find(Sigrun.class).stream().anyMatch(MiniBoss::isIntroduced), () -> {
            Sigrun boss = arena.find(Sigrun.class).get(0);
            arena.expect(arena.relative(boss.position()).horizontalDistance() < 2.0D, "she has come down at " + arena.relative(boss.position()));
            arena.expect(Mth.degreesDifferenceAbs(boss.getYRot(), Direction.SOUTH.toYRot()) < 45.0F, "she does not look at her visitor but to " + boss.getYRot());
            arena.succeed();
        });
    }

    /**
     * WHAT: A place that has to serve everybody rests for so many minutes after its boss was beaten, and then it comes again.
     * WHY: MB-27.
     * HOW: The place rests for one minute. He is killed; 55 seconds later nobody may be there although a player stands beside it, and after 65 seconds he has to be there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1500)
    public static void bossSpot_mayRestInsteadOfBeingOver(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = spot(arena, 1);
        TestPlayer player = visitor(arena, "Patient", 3);
        arena.after(LOOKS, () -> beat(only(arena), player));
        arena.after(LOOKS + 1100, () -> arena.expect(isThere(arena, place) && arena.find(MiniBoss.class).isEmpty(), "the place does not rest"));
        arena.after(LOOKS + 1200 + LOOKS, () -> {
            only(arena);
            arena.succeed();
        });
    }

    /**
     * WHAT: A place never has two of its boss, also not after a crash in which the world has forgotten one of them for a while.
     * WHY: MB-25.
     * HOW: He comes out, is saved, and taken away so that his place knows nothing of it. After more than ten seconds with a player there the place lets him come again. Then the first one is loaded after all: he
     * has to go within about a second, and the second one stays.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void bossSpot_neverHasTwoBosses(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = spot(arena, 0);
        visitor(arena, "Witness", 3);
        arena.after(LOOKS, () -> {
            Traveller first = only(arena);
            CompoundTag saved = new CompoundTag();
            arena.expect(first.save(saved), "Set-up: he cannot be saved");
            CompoundTag before = arena.level().getBlockEntity(place).saveWithoutMetadata();
            first.discard();
            arena.level().getBlockEntity(place).load(before);
            arena.after(100, () -> arena.expect(arena.find(Traveller.class).isEmpty(), "the place did not wait for the lost one"));
            arena.after(260, () -> {
                Traveller second = only(arena);
                Traveller again = DREntityTypes.TRAVELLER.get().create(arena.level());
                again.load(saved);
                arena.expect(arena.level().addFreshEntity(again), "Set-up: the first one cannot be loaded");
                arena.after(LOOKS, () -> {
                    arena.expect(only(arena) == second, "the wrong one has stayed");
                    arena.expect(isThere(arena, place), "the place is gone");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Nobody can break the place, and nobody bumps into it.
     * WHY: MB-25.
     * HOW: The strongest pickaxe makes no progress on it, an explosion beside it leaves it there, the Wither and the dragon are not allowed to take it away, and it has no shape.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 40)
    public static void bossSpot_cannotBeBrokenOrFelt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = spot(arena, 0);
        arena.level().getBlockEntity(place).load(new CompoundTag()); // nobody is to come
        TestPlayer player = arena.player("Breaker", 0, 0, 2);
        player.hold(DRItems.ASGARDIAN_STEEL_PICKAXE.get());
        arena.expectNear(arena.level().getBlockState(place).getDestroyProgress(player, arena.level(), place), 0.0D, 0.0D, "how much of it breaks in a tick");
        Vec3 beside = Vec3.atCenterOf(place).add(1.5D, 0.0D, 0.0D);
        arena.level().explode(null, beside.x, beside.y, beside.z, 4.0F, Explosion.BlockInteraction.BREAK);
        arena.expect(isThere(arena, place), "the explosion broke it");
        arena.expect(arena.level().getBlockState(place).is(BlockTags.WITHER_IMMUNE) && arena.level().getBlockState(place).is(BlockTags.DRAGON_IMMUNE), "a Wither or the dragon could take it away");
        arena.expect(arena.level().getBlockState(place).getShape(arena.level(), place).isEmpty(), "one can touch it");
        arena.succeed();
    }
}
