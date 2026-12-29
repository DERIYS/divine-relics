package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.grave.GraveState;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGrave;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** King Hrolf's grave and the key to it. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class HrolfGraveTests {
    private static final String BATCH = "hrolf_grave";
    private static final int WAKES = GraveState.WAKE.getTicks();

    /** A grave in the middle of the arena that looks south, as if somebody had placed it. */
    private static BlockPos grave(Arena arena) {
        BlockPos place = arena.block(0, 0, 0);
        BlockState state = DRBlocks.HROLF_GRAVE.get().defaultBlockState().setValue(HrolfGrave.FACING, Direction.SOUTH);
        arena.level().setBlockAndUpdate(place, state);
        state.getBlock().setPlacedBy(arena.level(), place, state, null, ItemStack.EMPTY);
        return place;
    }

    private static GraveState state(Arena arena, BlockPos place) {
        BlockState lower = arena.level().getBlockState(place);
        BlockState upper = arena.level().getBlockState(place.above());
        arena.expect(lower.is(DRBlocks.HROLF_GRAVE.get()) && upper.is(DRBlocks.HROLF_GRAVE.get()), "the grave consists of " + lower + " and " + upper);
        arena.expect(upper.getValue(HrolfGrave.HALF) == DoubleBlockHalf.UPPER && lower.getValue(HrolfGrave.STATE) == upper.getValue(HrolfGrave.STATE), "its two blocks do not fit together: " + lower + ", " + upper);
        return lower.getValue(HrolfGrave.STATE);
    }

    private static TestPlayer visitor(Arena arena, String name, double z) {
        TestPlayer player = arena.player(name, 0, 0, z);
        player.look(180.0F, 0.0F);
        return player;
    }

    /**
     * WHAT: Without the hilt nothing happens, only a message says that something is missing. With it the grave wakes, the hilt is used up, and after 2.6 seconds it bursts and he is there. Whoever
     * stands close is pushed back, but not hurt.
     * WHY: KH-18, KH-19.
     * HOW: A player clicks on the upper block with a stick, and then on the slot with the hilt. The grave has to go through its states in time, nobody may be there before it bursts, and then exactly
     * one Hrolf, who introduces himself. The player has to be at least 3 blocks farther away, with all of their health.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hrolfGrave_opensWithTheHilt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = grave(arena);
        TestPlayer player = visitor(arena, "Visitor", 2.5);
        player.hold(Items.STICK);
        player.rightClickBlock(place.above(), Direction.SOUTH);
        arena.expect(state(arena, place) == GraveState.ASLEEP, "the grave woke by a stick");
        ItemStack hilt = player.hold(DRItems.SKOFNUNG_HILT.get());
        arena.after(5, () -> {
            player.rightClickBlock(place.above(), Direction.SOUTH);
            arena.expect(state(arena, place) == GraveState.WAKE, "the hilt did not wake the grave");
            arena.expect(hilt.isEmpty() && player.getMainHandItem().isEmpty(), "the hilt was not used up");
        });
        arena.after(5 + WAKES - 4, () -> arena.expect(arena.find(Hrolf.class).isEmpty() && state(arena, place) == GraveState.WAKE, "he is there before the grave has burst"));
        arena.after(5 + WAKES + 4, () -> {
            List<Hrolf> all = arena.find(Hrolf.class);
            arena.expect(all.size() == 1, all.size() + " of them came out of one grave");
            arena.expect(all.get(0).isDoing(BossMove.INTRO), "he does not introduce himself but does " + all.get(0).getMove());
            arena.expect(arena.relative(all.get(0).position()).horizontalDistance() < 0.1D, "he is not where his grave is");
        });
        arena.after(5 + WAKES + 40, () -> {
            arena.expect(state(arena, place) == GraveState.BROKEN, "after its burst the grave is " + state(arena, place));
            arena.expect(arena.relative(player.position()).z > 5.5D, "the burst pushed the player only to " + arena.relative(player.position()));
            arena.expectNear(player.getHealth(), 20.0D, 0.01D, "health of the player after the burst");
            arena.succeed();
        });
    }

    /**
     * WHAT: Without the hilt the stone says what is wrong.
     * WHY: KH-18.
     * HOW: A player with an empty hand clicks on it and has to read a message above the hotbar.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 40)
    public static void hrolfGrave_saysThatSomethingIsMissing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = grave(arena);
        TestPlayer player = visitor(arena, "Curious", 2.0);
        player.rightClickBlock(place, Direction.SOUTH);
        arena.after(2, () -> {
            arena.expect(player.chat().stream().anyMatch(line -> line.contains("Something is missing")), "the player only reads " + player.chat());
            arena.expect(state(arena, place) == GraveState.ASLEEP, "the grave woke without a key");
            arena.succeed();
        });
    }

    /**
     * WHAT: Nobody in survival mode can break it, no explosion either. In creative mode both of its blocks go together.
     * WHY: KH-18.
     * HOW: The strongest pickaxe makes no progress on it, and an explosion leaves it whole. Then a creative player breaks the upper block, and the lower one has to be gone as well.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 60)
    public static void hrolfGrave_cannotBeBroken(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = grave(arena);
        TestPlayer player = visitor(arena, "Breaker", 2.0);
        player.hold(DRItems.ASGARDIAN_STEEL_PICKAXE.get());
        arena.expectNear(arena.level().getBlockState(place).getDestroyProgress(player, arena.level(), place), 0.0D, 0.0D, "how much of it breaks in a tick");
        Vec3 middle = Vec3.atCenterOf(place).add(0.0D, 0.0D, 1.5D);
        arena.level().explode(null, middle.x, middle.y, middle.z, 4.0F, Explosion.BlockInteraction.BREAK);
        arena.expect(state(arena, place) == GraveState.ASLEEP, "the explosion did something to it");
        player.setGameMode(GameType.CREATIVE);
        player.gameMode.destroyBlock(place.above());
        arena.after(2, () -> {
            arena.expect(arena.level().getBlockState(place).isAir() && arena.level().getBlockState(place.above()).isAir(), "a part of it is left");
            arena.succeed();
        });
    }

    /**
     * WHAT: As long as he is there, no second hilt wakes his grave. If he falls, it stays broken.
     * WHY: KH-19, KH-20.
     * HOW: A player opens it, tries another hilt while he is there, and must keep it. Then he is killed. Long after his death the grave is still broken and takes no hilt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 700)
    public static void hrolfGrave_staysBrokenWhenHeFalls(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = grave(arena);
        TestPlayer player = visitor(arena, "Winner", 6);
        player.hold(DRItems.SKOFNUNG_HILT.get());
        player.rightClickBlock(place, Direction.SOUTH);
        arena.after(WAKES + 40, () -> {
            ItemStack second = player.hold(DRItems.SKOFNUNG_HILT.get());
            player.rightClickBlock(place, Direction.SOUTH);
            arena.expect(second.getCount() == 1 && state(arena, place) == GraveState.BROKEN, "a second hilt did something while he was there");
            Hrolf hrolf = arena.find(Hrolf.class).get(0);
            hrolf.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
            arena.after(hrolf.getDeathTime() + 100, () -> {
                arena.expect(arena.find(Hrolf.class).isEmpty(), "he is still there");
                player.rightClickBlock(place, Direction.SOUTH);
                arena.expect(second.getCount() == 1 && state(arena, place) == GraveState.BROKEN, "after his fall the grave is " + state(arena, place));
                arena.expect(arena.itemsOnGround(DRItems.SKOFNUNG_HILT.get()) == 0, "the hilt came back although he fell");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: When there is nobody left to fight, he goes back after half a minute. The grave closes and gives the hilt back. As long as somebody is near he stays.
     * WHY: KH-20.
     * HOW: A player opens the grave and stays for 20 seconds: he must still be there. Then the player leaves the game. 25 seconds later he is still there, 35 seconds later he is gone, the grave sleeps,
     * and exactly one hilt lies before it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "_alone", timeoutTicks = 1500) // whoever is in the next arena would be company
    public static void hrolfGrave_closesWhenEverybodyHasLeft(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = grave(arena);
        TestPlayer player = visitor(arena, "Loser", 6);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000.0D);
        player.setHealth(10000.0F);
        player.hold(DRItems.SKOFNUNG_HILT.get());
        player.rightClickBlock(place, Direction.SOUTH);
        arena.after(WAKES + 400, () -> {
            arena.expect(arena.find(Hrolf.class).size() == 1, "he went back although somebody was there");
            player.leave();
        });
        arena.after(WAKES + 400 + 500, () -> arena.expect(arena.find(Hrolf.class).size() == 1 && state(arena, place) == GraveState.BROKEN, "he went back too soon"));
        arena.after(WAKES + 400 + 700, () -> {
            arena.expect(arena.find(Hrolf.class).isEmpty(), "he is still there although everybody has left");
            arena.expect(state(arena, place) == GraveState.ASLEEP, "the grave is still " + state(arena, place));
            arena.expect(arena.itemsOnGround(DRItems.SKOFNUNG_HILT.get()) == 1, arena.itemsOnGround(DRItems.SKOFNUNG_HILT.get()) + " hilts lie before the grave");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever is in creative mode keeps the hilt and gets none back. He also goes back if his part of the world was not loaded for long.
     * WHY: KH-20.
     * HOW: A creative player opens the grave and still has the hilt. He is saved and loaded as if it had been much later: he has to be gone at once, the grave has to sleep, and no hilt may lie there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void hrolfGrave_closesAfterALongTime(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = grave(arena);
        TestPlayer player = visitor(arena, "Creative", 6);
        player.setGameMode(GameType.CREATIVE);
        ItemStack hilt = player.hold(DRItems.SKOFNUNG_HILT.get());
        player.rightClickBlock(place, Direction.SOUTH);
        arena.expect(hilt.getCount() == 1 && state(arena, place) == GraveState.WAKE, "in creative mode the hilt is used up, or the grave does not wake");
        arena.after(WAKES + 40, () -> {
            Hrolf hrolf = arena.find(Hrolf.class).get(0);
            CompoundTag saved = hrolf.saveWithoutId(new CompoundTag());
            arena.expect(saved.contains("Grave"), "he forgets his grave when he is saved");
            saved.putLong("LastCompany", arena.level().getGameTime() - 100000L);
            hrolf.load(saved);
            arena.after(25, () -> {
                arena.expect(arena.find(Hrolf.class).isEmpty() && state(arena, place) == GraveState.ASLEEP, "long after the fight he is still there, or the grave is " + state(arena, place));
                arena.expect(arena.itemsOnGround(DRItems.SKOFNUNG_HILT.get()) == 0, "somebody gets a hilt that was never used up");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The grave remembers what it does when its part of the world is loaded again.
     * WHY: KH-19.
     * HOW: It is saved in the middle of waking and loaded into a new one: that one has to know when it began and that it has a hilt. One can walk through a broken one, but not through a whole one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hrolfGrave_remembersWhatItDoes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = grave(arena);
        TestPlayer player = visitor(arena, "Waits", 6);
        arena.expect(!arena.level().getBlockState(place).getCollisionShape(arena.level(), place).isEmpty(), "one can walk through the stone");
        player.hold(DRItems.SKOFNUNG_HILT.get());
        player.rightClickBlock(place, Direction.SOUTH);
        arena.after(20, () -> {
            HrolfGraveEntity grave = (HrolfGraveEntity) arena.level().getBlockEntity(place);
            CompoundTag saved = grave.saveWithFullMetadata();
            HrolfGraveEntity again = (HrolfGraveEntity) BlockEntity.loadStatic(place, arena.level().getBlockState(place), saved);
            again.setLevel(arena.level());
            arena.expectNear(again.getAge(0.0F), grave.getAge(0.0F), 0.01D, "how long ago it woke");
            arena.expect(saved.getBoolean("HasHilt") && again.getState() == GraveState.WAKE, "it forgets the hilt, or is " + again.getState());
        });
        arena.after(WAKES + 40, () -> {
            arena.expect(arena.level().getBlockState(place).getCollisionShape(arena.level(), place).isEmpty(), "one cannot walk over the broken stone");
            arena.succeed();
        });
    }
}
