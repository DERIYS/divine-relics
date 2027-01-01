package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.gateway.GatewayState;
import com.deriys.divinerelics.gateway.MysticGateway;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.peaks.ValkyriePeaks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Sigrun's world behind the gateway. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class ValkyriePeaksTests {
    private static final String BATCH = "valkyrie_peaks";
    /** The land there is loaded in the background, at its own pace, while the test server rushes through its ticks. */
    private static final int LONG = 40000;
    /** Beside the middle of the court. The tests run side by side, so each of them has a place of its own. */
    private static final BlockPos COURT = new BlockPos(12, 64, 10);

    private static ServerLevel peaks(Arena arena) {
        ServerLevel peaks = arena.level().getServer().getLevel(ValkyriePeaks.WORLD);
        arena.expect(peaks != null, "there is no such world");
        return peaks;
    }

    /** Somebody in survival mode in the court, on ground that is there already. */
    private static TestPlayer fighter(Arena arena, String name, int x0, int z0) {
        ServerLevel peaks = peaks(arena);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                peaks.setChunkForced((COURT.getX() >> 4) + x, (COURT.getZ() >> 4) + z, true); // things move there, as around a player whose game is connected
            }
        }
        TestPlayer player = arena.player(name, 0, 0, 0);
        player.travelTo(peaks, new Vec3(x0 + 0.5D, 64.0D, z0 + 0.5D));
        return player;
    }

    /**
     * WHAT: The world is the map that was built for it: the court, its gate, the way back at the end of the way, and light that stands still.
     * WHY: VP-1, VP-2. That nothing lives there: PeaksLandTest, because the test server has another biome there.
     * HOW: Some blocks of the map are compared: the floor of the court, one of the seats, the lanterns, the gate of ice. The gateway has to stand open on its line of stone, and the sun may not move.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 100)
    public static void valkyriePeaks_isTheMapThatWasBuilt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel peaks = peaks(arena);
        arena.expect(peaks.getBlockState(new BlockPos(0, 63, 12)).is(Blocks.CRACKED_DEEPSLATE_TILES), "in the court lies " + peaks.getBlockState(new BlockPos(0, 63, 12)));
        arena.expect(peaks.getBlockState(new BlockPos(0, 64, 12)).isAir(), "something stands in the court");
        arena.expect(peaks.getBlockState(new BlockPos(5, 66, 85)).is(Blocks.LANTERN), "at the way stands " + peaks.getBlockState(new BlockPos(5, 66, 85)));
        BlockState gateway = peaks.getBlockState(ValkyriePeaks.WAY_BACK);
        arena.expect(gateway.is(DRBlocks.MYSTIC_GATEWAY.get()) && gateway.getValue(MysticGateway.STATE) == GatewayState.OPEN && gateway.getValue(MysticGateway.FACING) == Direction.NORTH, "the way back is " + gateway);
        arena.expect(peaks.dimensionType().hasFixedTime(), "the sun moves");
        arena.succeed();
    }

    /**
     * WHAT: Nobody in survival mode can break or place anything there, no explosion can, and Mjölnir can neither. In creative mode everybody can.
     * WHY: VP-3.
     * HOW: A player digs, places stone, empties a bucket, and an explosion goes off on the floor; afterwards the court has to look as before. Then the same player breaks and places a block in creative mode.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 100)
    public static void valkyriePeaks_cannotBeChanged(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = fighter(arena, "Vandal", 12, 10);
        ServerLevel peaks = player.getLevel();
        BlockPos floor = COURT.offset(1, -1, 0);
        BlockState before = peaks.getBlockState(floor);
        player.hold(Items.NETHERITE_PICKAXE);
        arena.expect(before.getDestroyProgress(player, peaks, floor) <= 0.0F, "the pickaxe gets through");
        player.gameMode.destroyBlock(floor);
        arena.expect(peaks.getBlockState(floor) == before, "the player has broken the floor");
        player.hold(Items.STONE);
        player.rightClickBlock(floor, Direction.UP);
        player.hold(Items.WATER_BUCKET);
        player.look(0.0F, 90.0F);
        player.rightClick();
        arena.expect(peaks.getBlockState(floor.above()).isAir() && peaks.getBlockState(COURT).isAir(), "the player has placed something");
        peaks.explode(null, floor.getX() + 0.5D, floor.getY() + 1.2D, floor.getZ() + 0.5D, 4.0F, true, Explosion.BlockInteraction.DESTROY);
        arena.expect(peaks.getBlockState(floor) == before, "the explosion has broken the floor");
        player.setHealth(20.0F);
        player.setGameMode(GameType.CREATIVE);
        player.hold(Items.STONE);
        player.rightClickBlock(floor, Direction.UP);
        arena.expect(peaks.getBlockState(floor.above()).is(Blocks.STONE), "in creative mode nothing can be placed");
        player.gameMode.destroyBlock(floor.above());
        arena.expect(peaks.getBlockState(floor.above()).isAir(), "in creative mode nothing can be broken");
        arena.succeed();
    }

    /**
     * WHAT: Mjölnir does not smash the rocks there, neither when it hits them nor on its way back.
     * WHY: VP-3, VP-5.
     * HOW: A player stands before the wall of the way and throws the hammer into it, calls it, and has it back. The wall has to be as before.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = LONG)
    public static void valkyriePeaks_theHammerFliesAndLeavesTheRocksWhole(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = fighter(arena, "Thunderer", -20, 12);
        ServerLevel peaks = player.getLevel();
        arena.after(5000, () -> arena.expect(peaks.isPositionEntityTicking(player.blockPosition()), "nothing moves in the court"));
        arena.when(() -> peaks.isPositionEntityTicking(player.blockPosition()), () -> {
            ItemStack hammer = player.hold(DRItems.MJOLNIR.get());
            hammer.getItem().inventoryTick(hammer, peaks, player, 0, true);
            player.look(0.0F, 60.0F);
            long before = blocksAround(player);
            player.rightClick();
            hammer.getItem().releaseUsing(hammer, peaks, player, hammer.getUseDuration() - 30);
            player.stopUsingItem();
            arena.expect(!peaks.getEntitiesOfClass(ThrownMjolnir.class, player.getBoundingBox().inflate(10.0D)).isEmpty(), "the hammer was not thrown");
            arena.after(60, () -> {
                player.rightClickWithEmptyHand();
                arena.after(2000, () -> arena.expect(false, "the hammer did not come back: " + peaks.getEntitiesOfClass(ThrownMjolnir.class, player.getBoundingBox().inflate(200.0D)) + ", in the hand " + player.getMainHandItem()));
                arena.when(() -> player.getInventory().countItem(DRItems.MJOLNIR.get()) == 1, () -> {
                    arena.expect(blocksAround(player) == before, "there are " + blocksAround(player) + " blocks instead of " + before);
                    arena.succeed();
                });
            });
        });
    }

    private static long blocksAround(TestPlayer player) {
        return BlockPos.betweenClosedStream(new BlockPos(-29, 59, 3), new BlockPos(-11, 69, 21)).filter(pos -> !player.level.getBlockState(pos).isAir()).count();
    }

    /**
     * WHAT: Whoever gets out of the walls all the same is set down under the great gate, softly. Players in creative mode may go where they like.
     * WHY: VP-4.
     * HOW: A player is put beyond each side, below the ground and above the lid. Each time they have to stand under the gate a moment later, unhurt and floating down. In the far corners of the court nothing happens.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = LONG)
    public static void valkyriePeaks_setsBackWhoeverGetsOut(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = fighter(arena, "Wanderer", 0, 30);
        Vec3[] outside = {new Vec3(120, 100, 0), new Vec3(-120, 100, 0), new Vec3(0, 100, -120), new Vec3(0, 100, 150), new Vec3(60, 100, 100), new Vec3(0, -80, 0), new Vec3(0, 200, 0)};
        goesOut(arena, player, outside, 0);
    }

    /** One place after the other, and at last the corners and the creative player. */
    private static void goesOut(Arena arena, TestPlayer player, Vec3[] outside, int number) {
        if (number == outside.length) {
            for (Vec3 place : new Vec3[]{new Vec3(84.6, 120, 84.6), new Vec3(-83.6, 120, -83.6), new Vec3(-27, 120, 115), new Vec3(0, 158.5, 0)}) {
                arena.expect(ValkyriePeaks.isInside(place), place + " counts as outside");
            }
            player.setGameMode(GameType.CREATIVE);
            player.setPos(ValkyriePeaks.GATE.add(0.0D, 120.0D, 0.0D));
            arena.after(20, () -> {
                arena.expect(player.getY() > 150.0D, "a creative player was set back");
                arena.succeed();
            });
            return;
        }
        player.removeAllEffects();
        player.setHealth(20.0F);
        player.setPos(outside[number]);
        arena.when(() -> player.position().closerThan(ValkyriePeaks.GATE, 3.0D), () -> {
            arena.expect(player.hasEffect(MobEffects.SLOW_FALLING) && player.getHealth() > 15.0F, "from " + outside[number] + " the player was not set down softly, health " + player.getHealth());
            goesOut(arena, player, outside, number + 1);
        });
    }

    /**
     * WHAT: Sigrun waits in the middle of the court, unseen, until somebody comes close. The fight may go everywhere between the walls: from no place there she goes back because she thinks that everybody has left.
     * WHY: VP-6.
     * HOW: Somebody comes into the court, and she has to be there, asleep and facing south. Her place has to reach as far as the farthest corner under the lid.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 400)
    public static void valkyriePeaks_sigrunWaitsInTheMiddle(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = fighter(arena, "Challenger", 0, 36);
        ServerLevel peaks = player.getLevel();
        player.setPos(new Vec3(0.5D, 64.0D, 36.5D)); // close enough to see her, and too far to wake her
        Vec3 middle = new Vec3(0.5D, 64.0D, 0.5D);
        double range = peaks.getBlockEntity(new BlockPos(middle)).saveWithoutMetadata().getDouble("Range");
        for (Vec3 corner : new Vec3[]{new Vec3(85.0D, 161.0D, 85.0D), new Vec3(-84.0D, 161.0D, -84.0D), new Vec3(29.0D, 161.0D, 116.0D)}) {
            arena.expect(corner.closerThan(middle, range), "she goes home when somebody is at " + corner);
        }
        arena.when(() -> !peaks.getEntitiesOfClass(Sigrun.class, new AABB(middle, middle).inflate(5.0D)).isEmpty(), () -> {
            Sigrun sigrun = peaks.getEntitiesOfClass(Sigrun.class, new AABB(middle, middle).inflate(5.0D)).get(0);
            arena.expect(sigrun.isAsleep(), "she is awake already");
            arena.expect(Math.abs(Mth.wrapDegrees(sigrun.getYRot())) < 1.0F, "she looks to " + sigrun.getYRot());
            sigrun.discard();
            arena.succeed();
        });
    }
}
