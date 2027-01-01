package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.grave.GraveState;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGrave;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.deriys.divinerelics.boss.hrolf.ship.BurialShip;
import com.deriys.divinerelics.boss.hrolf.ship.RisenShips;
import com.deriys.divinerelics.boss.hrolf.ship.WayOut;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.Gathering;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.recall.ReturnFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.apache.commons.lang3.ArrayUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** King Hrolf's burial place, and the ship that comes out of the ground when somebody wakes him. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class HrolfShipTests {
    private static final String BATCH = "hrolf_ship_";
    private static final int WAKES = GraveState.WAKE.getTicks();
    /** So long after the hilt the whole ship stands there. */
    private static final int WHOLE = BurialShip.WHOLE + 4;
    /** So long after he has gone back it is under the ground again. */
    private static final int SUNK = BurialShip.WHOLE / 2 + 10;
    /** Where the grave stands in the file of the quiet place. */
    private static final BlockPos IN_FILE = new BlockPos(20, 7, 20);

    /** The quiet place, with the grave in the middle of the arena. As in snowy land, there is snow on top of everything on which it can lie. */
    private static BlockPos place(ServerLevel level, BlockPos grave, Rotation rotation) {
        byChance(level, 0);
        keep(level, grave, true); // or the ship would wait for a part of the world at its edge
        level.getDataStorage().set(RisenShips.NAME, RisenShips.load(new CompoundTag())); // a test before this one may have ended while its ship still sank here
        StructureTemplate quiet = level.getStructureManager().getOrCreate(new ResourceLocation("divinerelics", "hrolf_grave"));
        BlockPos corner = grave.subtract(IN_FILE);
        quiet.placeInWorld(level, corner, corner, new StructurePlaceSettings().setRotation(rotation).setRotationPivot(IN_FILE).setKnownShape(true), level.random, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BlockState snow = Blocks.SNOW.defaultBlockState();
        for (BlockPos top : BlockPos.betweenClosed(grave.offset(-20, 1, -20), grave.offset(20, 1, 20))) {
            BlockPos.MutableBlockPos on = top.mutable().move(0, 11, 0);
            while (level.getBlockState(on.below()).isAir() && on.getY() >= grave.getY()) {
                on.move(Direction.DOWN);
            }
            if (on.getY() >= grave.getY() && level.getBlockState(on).isAir() && snow.canSurvive(level, on)) {
                level.setBlock(on, snow, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        return grave;
    }

    /** Snow melts by chance where the light of the test before still lingers. That is no fault of the ship, so nothing happens by chance here. */
    private static void byChance(ServerLevel level, int speed) {
        level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(speed, level.getServer());
    }

    private static void succeed(Arena arena) {
        byChance(arena.level(), 3);
        arena.succeed();
    }

    /** Everything in the arena, and wherever a ship reaches beyond it. What is farther away may belong to a village, where water runs. */
    private static Map<BlockPos, BlockState> remember(ServerLevel level, BlockPos grave) {
        Map<BlockPos, BlockState> all = new HashMap<>();
        BlockPos.betweenClosed(grave.offset(-19, -1, -19), grave.offset(19, BurialShip.HEIGHT, 19)).forEach(place -> all.put(place.immutable(), level.getBlockState(place)));
        for (Direction looks : Direction.Plane.HORIZONTAL) {
            BurialShip.looking(looks).at(BurialShip.WHOLE, BurialShip.HEIGHT).keySet().forEach(place -> all.put(grave.offset(place), level.getBlockState(grave.offset(place))));
        }
        return all;
    }

    private static void expectAsBefore(Arena arena, Map<BlockPos, BlockState> before, String when) {
        List<String> wrong = new ArrayList<>();
        before.forEach((place, state) -> {
            BlockState now = arena.level().getBlockState(place);
            if (now != state) {
                wrong.add(arena.relative(Vec3.atBottomCenterOf(place)) + ": " + now + " instead of " + state + " on " + arena.level().getBlockState(place.below()) + " with " + arena.level().getEntities(null, new AABB(place)) + ", light " + arena.level().getBrightness(LightLayer.BLOCK, place));
            }
        });
        arena.expect(wrong.isEmpty(), when + " " + wrong.size() + " blocks are not what they were: " + wrong.stream().limit(4).toList() + ". Kings: " + arena.level().getEntities(DREntityTypes.HROLF.get(), king -> true));
    }

    /** @param different how many blocks may be missing, because something else is there */
    private static void expectWhole(Arena arena, BlockPos grave, Direction looks, int different) {
        List<String> wrong = missing(arena.level(), grave, looks);
        arena.expect(wrong.size() <= different, wrong.size() + " blocks of the ship are missing: " + wrong.stream().limit(4).toList());
    }

    private static List<String> missing(ServerLevel level, BlockPos grave, Direction looks) {
        List<String> wrong = new ArrayList<>();
        BurialShip.looking(looks).at(BurialShip.WHOLE, BurialShip.HEIGHT).forEach((place, state) -> {
            BlockState now = level.getBlockState(grave.offset(place));
            if (now != state && !now.is(Blocks.BARRIER)) { // the walls of the arena
                wrong.add(place.toShortString() + ": " + now + " instead of " + state);
            }
        });
        return wrong;
    }

    private static void expectNoLooseSnow(Arena arena, BlockPos grave, String where) {
        List<String> floats = remember(arena.level(), grave).entrySet().stream().filter(one -> one.getValue().is(Blocks.SNOW) && !one.getValue().canSurvive(arena.level(), one.getKey()))
                .map(one -> one.getKey().subtract(grave).toShortString() + " on " + arena.level().getBlockState(one.getKey().below())).toList();
        arena.expect(floats.isEmpty(), floats.size() + " layers of snow float " + where + ": " + floats.stream().limit(5).toList());
    }

    /** A boulder stays where one of the stubs would be, and so does the grave if nobody has opened it. */
    private static final int STAYS = 2;

    private static TestPlayer wake(Arena arena, BlockPos grave, Direction looks) {
        arena.everyTick(() -> { // the arena sometimes lies in the middle of a village, and the ship waits for everybody who stands in its way
            if (arena.time() % 5 == 0) {
                arena.level().getEntitiesOfClass(LivingEntity.class, new AABB(grave).inflate(40.0D), one -> one instanceof AbstractVillager || one instanceof Animal || one instanceof AbstractGolem).forEach(Entity::discard);
            }
        });
        Vec3 before = arena.relative(Vec3.atBottomCenterOf(grave.relative(looks, 3)));
        TestPlayer player = arena.player("Waker", before.x, 0, before.z);
        player.setGameMode(GameType.CREATIVE); // he does nothing to them
        player.getAbilities().instabuild = false;
        putIn(arena, player, grave, looks);
        return player;
    }

    /** Then they go out through the bow: where somebody stands, the deck would wait. */
    private static void putIn(Arena arena, TestPlayer player, BlockPos grave, Direction looks) {
        player.setPos(Vec3.atBottomCenterOf(grave.relative(looks, 3)));
        player.hold(Gathering.whole(DRItems.SKOFNUNG_HILT.get()));
        player.rightClickBlock(grave, looks);
        arena.after(3, () -> player.setPos(Vec3.atBottomCenterOf(grave.relative(looks, 17))));
    }

    private static Hrolf king(Arena arena) {
        List<Hrolf> all = arena.find(Hrolf.class);
        arena.expect(all.size() == 1, all.size() + " kings are there");
        return all.get(0);
    }

    /**
     * WHAT: With the hilt the ship comes out of the ground, whole before he has introduced himself. When he goes back it sinks, and every block is again what it was.
     * WHY: KH-21, KH-24.
     * HOW: The quiet place is built, and every block of it and round it is remembered. None may lie where it does not hold, such as snow on a stair. The grave is woken: until the stone bursts nothing may have changed, and at the end of his introduction every
     * block of the ship has to be in its place, the deck level and free. Then he goes back. Soon after that all blocks are compared with those before.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "rises", timeoutTicks = 500)
    public static void hrolfShip_risesAndGoesBackExactly(GameTestHelper helper) {
        risesAndGoesBack(helper, Direction.NORTH, Rotation.NONE);
    }

    /**
     * WHAT: That is so as well where the grave looks south.
     * WHY: KH-21, KH-24.
     * HOW: The same with a place that is turned by half.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "south", timeoutTicks = 500)
    public static void hrolfShip_risesTowardsTheSouth(GameTestHelper helper) {
        risesAndGoesBack(helper, Direction.SOUTH, Rotation.CLOCKWISE_180);
    }

    /**
     * WHAT: That is so as well where the grave looks west.
     * WHY: KH-21, KH-24.
     * HOW: The same with a place that is turned by a quarter.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "west", timeoutTicks = 500)
    public static void hrolfShip_risesTowardsTheWest(GameTestHelper helper) {
        risesAndGoesBack(helper, Direction.WEST, Rotation.COUNTERCLOCKWISE_90);
    }

    private static void risesAndGoesBack(GameTestHelper helper, Direction looks, Rotation rotation) {
        Arena arena = Arena.of(helper);
        BlockPos grave = place(arena.level(), arena.block(0, 0, 0).relative(looks), rotation);
        arena.expect(((HrolfGraveEntity) arena.level().getBlockEntity(grave)).hasShip(), "the grave of the place knows nothing of the ship");
        arena.expect(WAKES + BossMove.ticks(5.4D) >= BurialShip.WHOLE, "the ship still moves when he begins to fight");
        Map<BlockPos, BlockState> before = remember(arena.level(), grave);
        before.forEach((block, state) -> arena.expect(state.canSurvive(arena.level(), block), state + " does not hold at " + arena.relative(Vec3.atBottomCenterOf(block)) + " and would fall off at the first touch"));
        wake(arena, grave, looks);
        arena.after(WAKES - 2, () -> arena.expect(before.entrySet().stream().filter(one -> arena.level().getBlockState(one.getKey()).getBlock() != one.getValue().getBlock()).findAny().isEmpty(), "something moves before the stone has burst"));
        arena.after(WHOLE, () -> {
            expectWhole(arena, grave, looks, STAYS);
            expectNoLooseSnow(arena, grave, "in the ship");
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    BlockPos deck = grave.offset(x, 0, z);
                    arena.expect(arena.level().getBlockState(deck).getCollisionShape(arena.level(), deck).isEmpty() && arena.level().getBlockState(deck.above()).getCollisionShape(arena.level(), deck.above()).isEmpty()
                            && arena.level().getBlockState(deck.below()).isCollisionShapeFullBlock(arena.level(), deck.below()), "the deck is not free and level at " + x + ", " + z);
                }
            }
            king(arena).discard();
        });
        arena.after(WHOLE + SUNK, () -> {
            expectAsBefore(arena, before, "after he has gone back");
            arena.expect(((HrolfGraveEntity) arena.level().getBlockEntity(grave)).hasShip(), "the grave has forgotten its ship");
            succeed(arena);
        });
    }

    /**
     * WHAT: He goes back while the ship still rises, and somebody wakes him again at once: it turns round where it is, stands whole in the end, and still goes back exactly. That is so whichever way
     * the place lies.
     * WHY: KH-21, KH-24.
     * HOW: The place lies towards the east. He is sent back in the middle of the change, and the hilt goes in again in the same moment. After that the ship has to be whole; he goes back once more, and all
     * blocks are compared.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "turns", timeoutTicks = 700)
    public static void hrolfShip_turnsRoundInTheMiddle(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos grave = place(arena.level(), arena.block(1, 0, 0), Rotation.CLOCKWISE_90);
        Map<BlockPos, BlockState> before = remember(arena.level(), grave);
        TestPlayer player = wake(arena, grave, Direction.EAST);
        int middle = WAKES + 45;
        arena.after(middle, () -> {
            king(arena).discard();
            putIn(arena, player, grave, Direction.EAST);
            arena.expect(arena.level().getBlockState(grave).getValue(HrolfGrave.STATE) == GraveState.WAKE, "the hilt does not wake him again");
        });
        arena.after(middle + WHOLE, () -> {
            expectWhole(arena, grave, Direction.EAST, STAYS);
            king(arena).discard();
        });
        arena.after(middle + WHOLE + SUNK, () -> {
            expectAsBefore(arena, before, "after he has gone back twice");
            succeed(arena);
        });
    }

    /**
     * WHAT: Nobody is buried, crushed, lifted or hurt by the change, wherever they stand. Where somebody stands the ship waits, and closes the gap when they have gone.
     * WHY: KH-22.
     * HOW: Dummies stand on the ribs, on the stones, over the beast, on the snow of the deck and where the ice will be. In every tick, while the ship rises and while it sinks, nobody may be inside a block,
     * be higher than they stood, or have lost health. When they are gone the ship has to be whole.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "people", timeoutTicks = 600)
    public static void hrolfShip_harmsNobody(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos grave = place(arena.level(), arena.block(0, 0, -1), Rotation.NONE);
        wake(arena, grave, Direction.NORTH);
        List<LivingEntity> people = new ArrayList<>();
        Map<LivingEntity, Double> highest = new HashMap<>();
        for (int[] at : new int[][]{{16, 3}, {-16, 3}, {15, -7}, {0, 17}, {1, 14}, {0, 12}, {8, 4}, {-10, -4}, {13, 6}, {17, 0}, {-15, 9}, {6, -2}, {-6, 6}}) {
            BlockPos top = grave.offset(at[0], 6, at[1]);
            while (arena.level().getBlockState(top.below()).getCollisionShape(arena.level(), top.below()).isEmpty()) {
                top = top.below();
            }
            Vec3 stands = arena.relative(Vec3.atBottomCenterOf(top));
            people.add(arena.dummy(stands.x, stands.y, stands.z, 20.0D));
        }
        arena.after(20, () -> people.forEach(one -> highest.put(one, one.getY() + 0.6D)));
        arena.everyTick(() -> {
            if (arena.time() > 22) {
                for (LivingEntity one : people) {
                    if (one.isAlive()) {
                        arena.expect(arena.level().noCollision(one, one.getBoundingBox().deflate(0.07D)), "somebody is inside a block at " + arena.relative(one.position()));
                        arena.expect(one.getHealth() == 20.0F, "somebody was hurt at " + arena.relative(one.position()));
                        arena.expect(one.getY() <= highest.get(one), "somebody was lifted at " + arena.relative(one.position()));
                    }
                }
            }
        });
        arena.after(WHOLE, () -> king(arena).discard());
        arena.after(WHOLE + SUNK, () -> putIn(arena, arena.player("Again", 0, 0, -4), grave, Direction.NORTH));
        arena.after(WHOLE + SUNK + WHOLE, () -> {
            people.forEach(LivingEntity::discard);
            arena.after(12, () -> {
                expectWhole(arena, grave, Direction.NORTH, STAYS);
                king(arena).discard();
                succeed(arena);
            });
        });
    }

    /**
     * WHAT: What somebody has built or stored in the place stays, with everything in it. The ship has a gap there.
     * WHY: KH-23.
     * HOW: A chest with a diamond stands where a rib comes up, another on the snow of the deck, a wall of cobblestone where the hull will be and planks in the ground. While the ship stands a
     * third chest is put on the deck. All of it has to be there when the ship stands and when it has sunk again, and everything else as it was.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "built", timeoutTicks = 500)
    public static void hrolfShip_leavesWhatIsBuiltThere(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        BurialShip ship = BurialShip.looking(Direction.NORTH);
        BlockPos rib = grave.offset(ship.foot().stream().filter(place -> level.getBlockState(grave.offset(place)).getMaterial().isReplaceable() && place.getZ() > 0).findFirst().orElseThrow());
        BlockPos snow = grave.offset(3, 0, 8);
        BlockPos wall = grave.offset(ship.foot().stream().filter(place -> level.getBlockState(grave.offset(place)).getMaterial().isReplaceable() && place.getZ() < -4).findFirst().orElseThrow());
        BlockPos floor = grave.offset(-4, -1, 7);
        for (BlockPos chest : List.of(rib, snow)) {
            level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(5, new ItemStack(Items.DIAMOND));
        }
        level.setBlockAndUpdate(wall, Blocks.COBBLESTONE.defaultBlockState());
        level.setBlockAndUpdate(floor, Blocks.OAK_PLANKS.defaultBlockState());
        Map<BlockPos, BlockState> before = remember(level, grave);
        wake(arena, grave, Direction.NORTH);
        BlockPos late = grave.offset(4, 0, -3);
        Runnable check = () -> {
            for (BlockPos chest : List.of(rib, snow)) {
                arena.expect(level.getBlockEntity(chest) instanceof ChestBlockEntity there && there.getItem(5).is(Items.DIAMOND), "a chest or what was in it is gone");
            }
            arena.expect(level.getBlockState(wall).is(Blocks.COBBLESTONE) && level.getBlockState(floor).is(Blocks.OAK_PLANKS), "what was built is gone");
        };
        arena.after(WHOLE, () -> {
            check.run();
            expectWhole(arena, grave, Direction.NORTH, STAYS + 8);
            level.setBlockAndUpdate(late, Blocks.CHEST.defaultBlockState());
            before.put(late, level.getBlockState(late));
            king(arena).discard();
        });
        arena.after(WHOLE + SUNK, () -> {
            check.run();
            expectAsBefore(arena, before, "round what was built");
            succeed(arena);
        });
    }

    /**
     * WHAT: As long as he is out of his grave nobody in survival mode gets a block of the ship, neither by hand nor with a relic, an explosion or an axe, also after a restart. Everything else can be
     * broken as always.
     * WHY: KH-25.
     * HOW: The ship stands. A survival player tries to break a rib, the same way as Mjölnir and the runic attacks are asked, and an explosion bursts at it. The ships are saved and loaded, and the player
     * tries again. A block of their own beside it breaks.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "held", timeoutTicks = 400)
    public static void hrolfShip_cannotBeMined(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        wake(arena, grave, Direction.NORTH);
        arena.after(WHOLE, () -> {
            BlockPos rib = grave.offset(BurialShip.looking(Direction.NORTH).at(BurialShip.WHOLE, BurialShip.HEIGHT).entrySet().stream().filter(one -> one.getKey().getY() == 2 && one.getValue().is(Blocks.DARK_OAK_LOG)).findFirst().orElseThrow().getKey());
            BlockState wood = level.getBlockState(rib);
            Vec3 near = arena.relative(Vec3.atBottomCenterOf(rib)).scale(0.85D);
            TestPlayer miner = arena.player("Miner", near.x, 0, near.z);
            miner.hold(Items.NETHERITE_AXE);
            Runnable tries = () -> {
                miner.gameMode.destroyBlock(rib);
                arena.expect(level.getBlockState(rib) == wood && !wood.isAir(), "somebody has mined a rib");
                arena.expect(!ReturnFlight.canSmash(level, miner, rib, wood), "Mjölnir may break a rib");
                miner.rightClickBlock(rib, Direction.NORTH);
                arena.expect(level.getBlockState(rib) == wood, "an axe has stripped a rib");
            };
            tries.run();
            Map<BlockPos, BlockState> before = remember(level, grave);
            level.explode(null, rib.getX() + 0.5D, rib.getY() + 0.5D, rib.getZ() + 0.5D, 4.0F, Explosion.BlockInteraction.BREAK);
            long lost = before.entrySet().stream().filter(one -> one.getValue().is(Blocks.DARK_OAK_LOG) && !level.getBlockState(one.getKey()).is(Blocks.DARK_OAK_LOG)).count();
            arena.expect(lost == 0, "an explosion has taken " + lost + " blocks out of the ship");
            restart(level);
            tries.run();
            BlockPos own = grave.offset(5, 0, 2);
            level.setBlockAndUpdate(own, Blocks.DIRT.defaultBlockState());
            miner.gameMode.destroyBlock(own);
            arena.expect(level.getBlockState(own).isAir(), "nobody can break a block of their own on the deck");
            BlockPos burnt = grave.offset(BurialShip.looking(Direction.NORTH).at(BurialShip.WHOLE, BurialShip.HEIGHT).entrySet().stream().filter(one -> one.getKey().getY() == 1 && one.getValue().is(Blocks.SPRUCE_PLANKS)).findFirst().orElseThrow().getKey());
            level.setBlockAndUpdate(burnt, Blocks.COBBLESTONE.defaultBlockState());
            arena.expect(!RisenShips.holds(level, burnt), "a block that somebody has put into a gap of the hull belongs to the ship");
            piston(arena, grave);
            miner.setGameMode(GameType.CREATIVE);
            miner.gameMode.destroyBlock(rib);
            arena.expect(level.getBlockState(rib).isAir(), "a creative player cannot break it");
            arena.after(8, () -> {
                BlockPos plank = plankBehindAPiston(level, grave);
                arena.expect(level.getBlockState(plank).is(BlockTags.PLANKS), "a piston has pushed a plank out of the ship");
                arena.expect(level.getBlockState(grave.offset(4, 0, 6)).is(Blocks.COBBLESTONE), "Set-up: the piston does not work");
                king(arena).discard();
                succeed(arena);
            });
        });
    }

    /** One piston that pushes at a plank of the hull, and one on the deck that pushes at a stone. */
    private static void piston(Arena arena, BlockPos grave) {
        ServerLevel level = arena.level();
        BlockPos plank = plankBehindAPiston(level, grave);
        BlockPos before = plank.relative(plank.getX() > grave.getX() ? Direction.WEST : Direction.EAST);
        level.setBlockAndUpdate(before, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, plank.getX() > grave.getX() ? Direction.EAST : Direction.WEST));
        level.setBlockAndUpdate(before.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(grave.offset(3, 0, 6), Blocks.COBBLESTONE.defaultBlockState());
        level.setBlockAndUpdate(grave.offset(2, 0, 6), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(grave.offset(2, 1, 6), Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    private static BlockPos plankBehindAPiston(ServerLevel level, BlockPos grave) {
        Map<BlockPos, BlockState> ship = BurialShip.looking(Direction.NORTH).at(BurialShip.WHOLE, BurialShip.HEIGHT);
        return grave.offset(ship.entrySet().stream().filter(one -> one.getValue().is(BlockTags.PLANKS) && one.getKey().getY() == 2 && Math.abs(one.getKey().getX()) > 12
                && isOpen(ship, one.getKey().relative(one.getKey().getX() > 0 ? Direction.WEST : Direction.EAST)) && isOpen(ship, one.getKey().relative(one.getKey().getX() > 0 ? Direction.EAST : Direction.WEST)))
                .map(Map.Entry::getKey).min(Comparator.<BlockPos>comparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX)).orElseThrow());
    }

    private static boolean isOpen(Map<BlockPos, BlockState> ship, BlockPos place) {
        return !ship.containsKey(place) || ship.get(place).isAir();
    }

    /** What the world has saved is read again, as after a restart. */
    private static void restart(ServerLevel level) {
        crash(level, saved(level));
    }

    private static CompoundTag saved(ServerLevel level) {
        return level.getDataStorage().get(RisenShips::load, RisenShips.NAME).save(new CompoundTag());
    }

    /** The blocks stay as they are, and the ship only knows what was saved some time ago. */
    private static void crash(ServerLevel level, CompoundTag saved) {
        level.getDataStorage().set(RisenShips.NAME, RisenShips.load(saved));
    }

    /** He was not saved: he is nowhere, and has not gone back either. */
    private static void forget(Hrolf hrolf) {
        hrolf.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
    }

    /** It has snowed on everything. */
    private static void snows(ServerLevel level, BlockPos grave) {
        BlockState snow = Blocks.SNOW.defaultBlockState();
        for (BlockPos column : BlockPos.betweenClosed(grave.offset(-20, 0, -18), grave.offset(20, 0, 20))) {
            BlockPos top = column.above(BurialShip.HEIGHT);
            while (level.getBlockState(top.below()).isAir() && top.getY() > grave.getY()) {
                top = top.below();
            }
            if (top.getY() > grave.getY() && level.getBlockState(top).isAir() && snow.canSurvive(level, top)) {
                level.setBlock(top, snow, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    /**
     * WHAT: A restart in the middle of the change does nothing to it: it goes on, is whole, and goes back exactly.
     * WHY: KH-24.
     * HOW: The ships are saved and loaded three times while it rises, once when it stands and once while it sinks.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "restart", timeoutTicks = 500)
    public static void hrolfShip_survivesARestart(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos grave = place(arena.level(), arena.block(0, 0, -1), Rotation.NONE);
        Map<BlockPos, BlockState> before = remember(arena.level(), grave);
        wake(arena, grave, Direction.NORTH);
        for (int tick : new int[]{WAKES + 12, WAKES + 41, WAKES + 80, WHOLE - 1, WHOLE + 20}) {
            arena.after(tick, () -> restart(arena.level()));
        }
        arena.after(WHOLE, () -> {
            expectWhole(arena, grave, Direction.NORTH, STAYS);
            king(arena).discard();
        });
        arena.after(WHOLE + SUNK, () -> {
            expectAsBefore(arena, before, "after five restarts");
            succeed(arena);
        });
    }

    /**
     * WHAT: If its part of the world is unloaded in the middle of the change, the ship waits, loads nothing by itself, and goes on when somebody comes back.
     * WHY: KH-24.
     * HOW: The place is built far away, in chunks that are kept loaded, and the ship is told to rise. In the middle the chunks are let go. When they are gone, and a while later, they are loaded again: the
     * ship has to become whole.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH + "far", timeoutTicks = 1600)
    public static void hrolfShip_waitsWhereNobodyIs(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = arena.block(0, 0, 0).offset(3000, 0, 3000);
        keep(level, grave, true);
        arena.after(5, () -> {
            place(level, grave, Rotation.NONE);
            RisenShips.rise(level, grave, grave, Direction.NORTH, WAKES);
        });
        arena.after(50, () -> keep(level, grave, false));
        arena.when(() -> arena.time() > 60 && !level.hasChunksAt(grave.offset(-24, 0, -24), grave.offset(24, 0, 24)), () -> arena.after(150, () -> {
            arena.expect(!level.hasChunksAt(grave.offset(-24, 0, -24), grave.offset(24, 0, 24)), "the ship keeps its part of the world loaded");
            keep(level, grave, true);
            arena.after(5, () -> arena.expect(missing(level, grave, Direction.NORTH).size() > 300, "the ship went on while nobody was there"));
            arena.after(BurialShip.WHOLE - WAKES + 10, () -> {
                expectWhole(arena, grave, Direction.NORTH, STAYS);
                RisenShips.sink(level, grave);
                arena.after(SUNK, () -> {
                    keep(level, grave, false);
                    succeed(arena);
                });
            });
        }));
    }

    private static void keep(ServerLevel level, BlockPos grave, boolean loaded) {
        for (int x = grave.getX() - 32 >> 4; x <= grave.getX() + 32 >> 4; x++) {
            for (int z = grave.getZ() - 32 >> 4; z <= grave.getZ() + 32 >> 4; z++) {
                level.setChunkForced(x, z, loaded);
            }
        }
    }

    /**
     * WHAT: When he has fallen the ice breaks and the lanterns go out, but the wreck stays for good, and from then on it can be mined. One chest with gifts stands at the stern, and never a second one.
     * WHY: KH-26.
     * HOW: The grave is opened and he is killed. After his death the hull has to stand there without any ice, with exactly one chest that has the loot of the ship. Its rib can be mined. The chest is taken
     * away and the world restarted: no other chest comes.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "wreck", timeoutTicks = 700)
    public static void hrolfShip_staysAsAWreck(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        wake(arena, grave, Direction.NORTH);
        arena.after(WHOLE, () -> {
            snows(level, grave);
            List<LivingEntity> people = onTop(arena, grave);
            Hrolf hrolf = king(arena);
            hrolf.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
            arena.when(() -> arena.find(Hrolf.class).isEmpty(), () -> arena.after(BurialShip.MELTS + 10, () -> {
                Map<BlockPos, BlockState> now = remember(level, grave);
                arena.expect(now.values().stream().noneMatch(state -> state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE) || state.is(Blocks.SOUL_LANTERN)), "there is still ice, or a light burns");
                expectNoLooseSnow(arena, grave, "in the wreck");
                people.forEach(one -> arena.expect(one.getHealth() == 20.0F, "somebody who stood on the ice has lost " + (20.0F - one.getHealth()) + " health at " + arena.relative(one.position())));
                people.forEach(LivingEntity::discard);
                arena.expect(now.values().stream().filter(state -> state.is(Blocks.DARK_OAK_LOG)).count() > 150, "the hull has not stayed");
                List<BlockPos> chests = now.entrySet().stream().filter(one -> one.getValue().is(Blocks.CHEST)).map(Map.Entry::getKey).toList();
                arena.expect(chests.size() == 1, chests.size() + " chests stand in the wreck");
                arena.expect(level.getBlockEntity(chests.get(0)).saveWithoutMetadata().getString("LootTable").equals("divinerelics:chests/hrolf_ship"), "the chest has other loot");
                arena.expect(!RisenShips.holds(level, grave.below()), "the wreck still belongs to him");
                BlockPos rib = now.entrySet().stream().filter(one -> one.getValue().is(Blocks.DARK_OAK_LOG) && one.getKey().getY() == grave.getY() + 1).map(Map.Entry::getKey).findFirst().orElseThrow();
                Vec3 near = arena.relative(Vec3.atBottomCenterOf(rib)).scale(0.85D);
                TestPlayer miner = arena.player("Miner", near.x, 0, near.z);
                miner.gameMode.destroyBlock(rib);
                arena.expect(level.getBlockState(rib).isAir(), "the wreck cannot be mined");
                level.removeBlock(chests.get(0), false);
                restart(level);
                arena.after(60, () -> {
                    arena.expect(remember(level, grave).values().stream().noneMatch(state -> state.is(Blocks.CHEST) || state.is(DRBlocks.HROLF_GRAVE.get())), "a second chest has come, or the grave is there again");
                    succeed(arena);
                });
            }));
        });
    }

    /**
     * WHAT: A grave from the creative menu has no ship: nothing around it changes.
     * WHY: KH-21.
     * HOW: A grave is placed in the bare arena and opened. All blocks but its own have to stay what they are.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "alone", timeoutTicks = 300)
    public static void hrolfShip_onlyBelongsToItsPlace(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos grave = arena.block(0, 0, 0);
        BlockState stone = DRBlocks.HROLF_GRAVE.get().defaultBlockState();
        arena.level().setBlockAndUpdate(grave, stone);
        stone.getBlock().setPlacedBy(arena.level(), grave, stone, null, ItemStack.EMPTY);
        Map<BlockPos, BlockState> before = remember(arena.level(), grave);
        before.remove(grave);
        before.remove(grave.above());
        wake(arena, grave, Direction.NORTH);
        arena.after(WHOLE, () -> {
            expectAsBefore(arena, before, "round a grave without a ship");
            king(arena).discard();
            succeed(arena);
        });
    }

    /** Dummies on the highest blocks of the ship: on ribs, planks and ice. */
    private static List<LivingEntity> onTop(Arena arena, BlockPos grave) {
        List<LivingEntity> people = new ArrayList<>();
        for (int[] at : new int[][]{{17, 4}, {-17, 4}, {15, 9}, {-15, -8}, {14, -9}, {9, 14}, {-9, 14}, {-13, 9}}) {
            BlockPos top = grave.offset(at[0], BurialShip.HEIGHT, at[1]);
            while (arena.level().getBlockState(top.below()).getCollisionShape(arena.level(), top.below()).isEmpty()) {
                top = top.below();
            }
            Vec3 stands = arena.relative(Vec3.atBottomCenterOf(top));
            people.add(arena.dummy(stands.x, stands.y, stands.z, 20.0D));
        }
        return people;
    }

    /**
     * WHAT: Nobody is shut in between the ribs. Whoever would have no way out gets one to the deck, and it closes behind them.
     * WHY: KH-22.
     * HOW: Dummies stand still in the hollows of the hull while the ship rises round them. When it stands, each of them has to have a way out, reckoned over the real blocks. When they are gone the ship
     * has to be whole.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "ways", timeoutTicks = 400)
    public static void hrolfShip_shutsNobodyIn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        List<LivingEntity> people = new ArrayList<>();
        for (int[] at : new int[][]{{14, 7}, {11, 8}, {12, -11}, {1, 19}, {2, 19}, {-11, 8}, {-14, 7}, {13, 9}, {-16, 0}, {16, 1}, {-9, 14}, {15, 5}}) {
            BlockPos top = grave.offset(at[0], 6, at[1]);
            while (level.getBlockState(top.below()).getCollisionShape(level, top.below()).isEmpty()) {
                top = top.below();
            }
            Vec3 stands = arena.relative(Vec3.atBottomCenterOf(top));
            people.add(arena.dummy(stands.x, stands.y, stands.z, 20.0D));
        }
        wake(arena, grave, Direction.NORTH);
        arena.after(WHOLE + 10, () -> {
            for (LivingEntity one : people) {
                arena.expect(!WayOut.isShutIn(one.getBoundingBox(), place -> level.getBlockState(place).getCollisionShape(level, place)), "somebody is shut in at " + one.blockPosition().subtract(grave));
            }
            people.forEach(LivingEntity::discard);
        });
        arena.after(WHOLE + 25, () -> {
            expectWhole(arena, grave, Direction.NORTH, STAYS);
            king(arena).discard();
            succeed(arena);
        });
    }

    /**
     * WHAT: Snow that falls on the ship during the fight does not stay in the air when it sinks. Water that runs over the deck does not make the ship forget what was there. Whoever stands on it when it
     * sinks is not hurt.
     * WHY: KH-22, KH-24.
     * HOW: The ship stands, and snow is put on every column of it. Dummies stand on its highest blocks. While it sinks, running water comes again and again to three places of the deck on which snow
     * has lain. In the end all blocks have to be what they were, no snow may float, and the dummies have all of their health.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "weather", timeoutTicks = 500)
    public static void hrolfShip_sinksInSnowAndWater(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        Map<BlockPos, BlockState> before = remember(level, grave);
        List<BlockPos> wet = before.entrySet().stream().filter(one -> one.getValue().is(Blocks.SNOW) && one.getKey().getY() == grave.getY() && one.getKey().distSqr(grave) < 81.0D).map(Map.Entry::getKey).sorted().limit(3).toList();
        List<LivingEntity> people = new ArrayList<>();
        wake(arena, grave, Direction.NORTH);
        arena.after(WHOLE, () -> {
            snows(level, grave);
            people.addAll(onTop(arena, grave));
        });
        arena.after(WHOLE + 20, () -> king(arena).discard());
        arena.everyTick(() -> {
            if (arena.time() > WHOLE + 20 && arena.time() < WHOLE + 20 + SUNK - 15) {
                for (BlockPos place : wet) {
                    if (level.getBlockState(place).isAir()) {
                        level.setBlock(place, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        });
        arena.after(WHOLE + 20 + SUNK, () -> {
            people.forEach(one -> arena.expect(one.getHealth() == 20.0F, "somebody who stood on the ship has lost " + (20.0F - one.getHealth()) + " health at " + arena.relative(one.position())));
            people.forEach(LivingEntity::discard);
            arena.after(7, () -> {
                expectNoLooseSnow(arena, grave, "where the ship was");
                expectAsBefore(arena, before, "after snow and water");
                succeed(arena);
            });
        });
    }

    /**
     * WHAT: A crash leaves no ship behind that nobody can get rid of. If its king is nowhere, the ship sinks, all blocks are what they were, and the grave stands there again, without a second hilt.
     * WHY: KH-24.
     * HOW: The ship is whole, and he disappears as if he had never been saved, while the ship only knows what was written down when the stone burst. A few seconds later everything has to be as before.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "crash", timeoutTicks = 700)
    public static void hrolfShip_comesHomeWithoutItsKing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        Map<BlockPos, BlockState> before = remember(level, grave);
        CompoundTag[] old = new CompoundTag[1];
        wake(arena, grave, Direction.NORTH);
        arena.after(WAKES + 2, () -> old[0] = saved(level));
        arena.after(WHOLE, () -> {
            forget(king(arena));
            crash(level, old[0]);
        });
        arena.after(WHOLE + 160 + SUNK, () -> {
            expectAsBefore(arena, before, "after a crash");
            arena.expect(((HrolfGraveEntity) level.getBlockEntity(grave)).hasShip(), "the grave has forgotten its ship");
            arena.expect(arena.itemsOnGround(DRItems.SKOFNUNG_HILT.get()) == 0, "a second hilt lies there");
            succeed(arena);
        });
    }

    /**
     * WHAT: If the ship has sunk, but the world only remembers that it stood, nothing comes back, and there is one grave.
     * WHY: KH-24.
     * HOW: What is saved while the ship stands is read again after it has sunk. A few seconds later all blocks have to be what they were.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "old", timeoutTicks = 700)
    public static void hrolfShip_isGoneAlsoForAnOldWorld(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        Map<BlockPos, BlockState> before = remember(level, grave);
        CompoundTag[] old = new CompoundTag[1];
        wake(arena, grave, Direction.NORTH);
        arena.after(WHOLE, () -> {
            old[0] = saved(level);
            king(arena).discard();
        });
        arena.after(WHOLE + SUNK + 30, () -> crash(level, old[0]));
        arena.after(WHOLE + SUNK + 30 + 160 + SUNK, () -> {
            expectAsBefore(arena, before, "after an old state was read");
            arena.expect(!RisenShips.holds(level, grave.offset(0, -1, 5)), "the ship still thinks that it is there");
            succeed(arena);
        });
    }

    /**
     * WHAT: What an earlier version of the ship has put somewhere goes as well when it sinks.
     * WHY: KH-24.
     * HOW: While the ship stands, a block is added to what is saved that this ship does not have. After it has sunk that block has to be gone.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "version", timeoutTicks = 500)
    public static void hrolfShip_takesAnEarlierShipWithIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        Map<BlockPos, BlockState> before = remember(level, grave);
        BlockPos extra = grave.offset(0, 6, -10);
        wake(arena, grave, Direction.NORTH);
        arena.after(WHOLE, () -> {
            CompoundTag saved = saved(level);
            CompoundTag ship = saved.getList("Ships", Tag.TAG_COMPOUND).getCompound(0);
            ListTag palette = ship.getList("Palette", Tag.TAG_COMPOUND);
            palette.add(NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()));
            palette.add(NbtUtils.writeBlockState(Blocks.GOLD_BLOCK.defaultBlockState()));
            ship.putLongArray("Places", ArrayUtils.add(ship.getLongArray("Places"), extra.asLong()));
            ship.putIntArray("Before", ArrayUtils.add(ship.getIntArray("Before"), palette.size() - 2));
            ship.putIntArray("Now", ArrayUtils.add(ship.getIntArray("Now"), palette.size() - 1));
            level.setBlockAndUpdate(extra, Blocks.GOLD_BLOCK.defaultBlockState());
            crash(level, saved);
            king(arena).discard();
        });
        arena.after(WHOLE + SUNK, () -> {
            expectAsBefore(arena, before, "with a block of an earlier ship");
            succeed(arena);
        });
    }

    /**
     * WHAT: A picture that hangs on a stone of the place, and one that hangs where the hull will be, stay where they are.
     * WHY: KH-23.
     * HOW: An item frame with a diamond hangs on one of the standing stones, another on a wall of cobblestone in the place of the hull. After the ship has come and gone both hang there with their diamonds.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "pictures", timeoutTicks = 500)
    public static void hrolfShip_leavesPicturesHanging(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel level = arena.level();
        BlockPos grave = place(level, arena.block(0, 0, -1), Rotation.NONE);
        BlockPos foot = grave.offset(BurialShip.looking(Direction.NORTH).foot().stream().filter(place -> Math.abs(place.getZ()) < 6 && place.getX() > 0 && level.getBlockState(grave.offset(place)).getMaterial().isReplaceable()
                && level.getBlockState(grave.offset(place).west()).getMaterial().isReplaceable()).min(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ)).orElseThrow());
        level.setBlockAndUpdate(foot, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(foot.east(), Blocks.COBBLESTONE.defaultBlockState());
        BlockPos stone = BlockPos.betweenClosedStream(grave.offset(-9, 1, -10), grave.offset(9, 1, 10)).filter(place -> level.getBlockState(place).is(Blocks.COBBLESTONE) || level.getBlockState(place).is(Blocks.STONE_SLAB) || level.getBlockState(place).is(Blocks.ANDESITE_SLAB))
                .filter(place -> level.getBlockState(place).isFaceSturdy(level, place, Direction.WEST) && level.getBlockState(place.west()).isAir()).map(BlockPos::immutable).findFirst().orElseThrow();
        List<ItemFrame> frames = List.of(new ItemFrame(level, foot, Direction.WEST), new ItemFrame(level, stone.west(), Direction.WEST));
        for (ItemFrame frame : frames) {
            frame.setItem(new ItemStack(Items.DIAMOND));
            arena.expect(frame.survives(), "Set-up: a frame does not hang at " + frame.blockPosition().subtract(grave));
            level.addFreshEntity(frame);
        }
        wake(arena, grave, Direction.NORTH);
        Runnable check = () -> frames.forEach(frame -> arena.expect(frame.isAlive() && frame.getItem().is(Items.DIAMOND) && frame.survives(), "the picture at " + frame.blockPosition().subtract(grave) + " has fallen off"));
        arena.after(WHOLE + 110, () -> { // they only look every five seconds whether they still hang
            check.run();
            king(arena).discard();
        });
        arena.after(WHOLE + 110 + SUNK + 110, () -> {
            check.run();
            frames.forEach(Entity::discard);
            succeed(arena);
        });
    }
}
