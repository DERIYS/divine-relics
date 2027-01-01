package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.gametest.ExplorationTests.ExplorerWorld;
import com.deriys.divinerelics.gametest.ExplorationTests.Plan;
import com.deriys.divinerelics.gametest.ExplorationTests.Site;
import com.deriys.divinerelics.gametest.support.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Last Watch, the ruins where the Traveller stands: they are found on level, dry land, their floor is a place one can fight on, and his
 * treasure and the chests of the guards are there. How the ruins look is judged by eye, not here.
 */
@GameTestHolder(DivineRelics.MODID)
@PrefixGameTestTemplate(false)
public class TravellerRuinsTests {
    private static final String RUINS = "traveller_ruins";
    private static final String TREASURE = "divinerelics:chests/traveller_ruins";
    private static final String SIDE = "divinerelics:chests/traveller_ruins_side";
    /** The layer of the building that lies on the grass around it. */
    private static final int GROUND = 9;
    /** Where feet stand in the hall, and how far the hall goes. */
    private static final int FLOOR = 10;
    private static final int WEST = 9;
    private static final int EAST = 31;
    private static final int NORTH = 10;
    private static final int SOUTH = 32;
    /** So many of the 81 places measured below the ruins may be mouths of caves. */
    private static final int HOLES = 4;

    /** What ores replace. They come into the land after the structures and take these blocks for rock, so that dirt lay in the hall. */
    private static final Set<String> ROCK = Set.of("minecraft:stone", "minecraft:granite", "minecraft:diorite", "minecraft:andesite", "minecraft:tuff", "minecraft:deepslate");

    /**
     * WHAT: The ruins stand on level land, at its middle height, and not in water.
     * WHY: TR-10 (Decision).
     * HOW: Lets the world generator plan the ruins of several worlds and measures the bare land below each of them at 81 places: not more than ten
     *      blocks between the lowest and the highest (it measures other places than the structure itself, which allows eight), no water, and the floor
     *      lies between those two. Up to four of the 81 may be holes: mouths of caves, which the foundation covers.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void ruins_standOnLevelDryLand(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int places = 0;
        for (long seed = 0; seed < 6; seed++) {
            Plan plan = Plan.forSeed(arena.level().getServer(), seed);
            for (Site site : plan.sites(arena.level(), RUINS, 4)) {
                BoundingBox box = site.start().getPieces().get(0).getBoundingBox(); // the box of the whole structure is wider by the land that is shaped to it
                String where = "The ruins at " + site.centre() + " in the world with the seed " + seed;
                List<Integer> land = new ArrayList<>();
                int wet = 0;
                for (int i = 0; i < 81; i++) {
                    int x = box.minX() + (box.getXSpan() - 1) * (i % 9) / 8;
                    int z = box.minZ() + (box.getZSpan() - 1) * (i / 9) / 8;
                    int height = plan.generator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, arena.level(), plan.random());
                    wet += height == plan.generator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, arena.level(), plan.random()) ? 0 : 1;
                    land.add(height);
                }
                Collections.sort(land);
                int highest = land.get(land.size() - 1);
                int ground = box.minY() + GROUND;
                arena.expect(wet <= HOLES, where + " stand in water: " + wet + " of 81 places are wet");
                arena.expect(highest - land.get(HOLES) <= 10, where + " stand on a slope of " + (highest - land.get(HOLES)) + " blocks: " + land);
                arena.expect(ground >= land.get(0) && ground <= highest, where + " have their floor at " + ground + ", but the land is like this: " + land);
                places++;
            }
        }
        arena.expect(places >= 10, "Test set-up: there should be more than " + places + " ruins to look at");
        arena.succeed();
    }

    /**
     * WHAT: In a real world the ruins stand complete, on solid ground, with the treasure and three lesser chests, and each of them can be opened and holds something.
     * WHY: TR-10, TR-11 (Decision).
     * HOW: Lets the explorer world generate the ruins nearest to the middle. Looks below the hall for holes, counts the chests by what they
     *      hold, and opens each of them.
     */
    @GameTest(template = Arena.SMALL, batch = "explorerWorld", timeoutTicks = 6000)
    public static void ruins_haveTheirChestsAndSolidGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel world = ExplorerWorld.open(arena);
        Site ruins = ExplorerWorld.nearest(world, RUINS, Vec3.ZERO);
        ExplorationTests.whenLoaded(arena, world, ruins.box(), () -> {
            BoundingBox box = ruins.start().getPieces().get(0).getBoundingBox();
            List<String> tables = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY() + GROUND, box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (world.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                    tables.add(chest.saveWithoutMetadata().getString(RandomizableContainerBlockEntity.LOOT_TABLE_TAG));
                    arena.expect(!ChestBlock.isChestBlockedAt(world, pos), "The lid of the chest at " + pos.toShortString() + " of the ruins is blocked");
                    chest.unpackLootTable(null);
                    int stacks = 0;
                    for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                        stacks += chest.getItem(slot).isEmpty() ? 0 : 1;
                    }
                    arena.expect(stacks >= 3, "The chest at " + pos.toShortString() + " of the ruins holds only " + stacks + " different things");
                }
            }
            Collections.sort(tables);
            arena.expect(tables.equals(List.of(TREASURE, SIDE, SIDE, SIDE)), "The chests of the ruins at " + ruins.centre() + " hold " + tables);
            BlockPos middle = box.getCenter();
            for (BlockPos pos : BlockPos.betweenClosed(middle.getX() - 9, box.minY() + 2, middle.getZ() - 9, middle.getX() + 9, box.minY() + FLOOR - 1, middle.getZ() + 9)) {
                arena.expect(!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty(), "There is a hole below the hall of the ruins at " + pos.toShortString());
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: The hall is a place to fight in: a level floor without holes, room and open sky around the Traveller, nothing in the middle.
     * WHY: TR-11 (Decision).
     * HOW: Reads the file of the ruins. Every block of the floor is there, his spot says it is his and has two blocks of room to each side
     *      and five above, and within six blocks of the middle nothing stands on the floor or hangs above it. Through the gate in the
     *      south and the gap in the west one can walk out, three wide and three high. Above the ground there is no block that ores replace.
     */
    @GameTest(template = Arena.SMALL)
    public static void ruins_hallIsAnArena(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<BlockPos, String> blocks = new HashMap<>();
        BlockPos spot = null;
        CompoundTag file = read(arena, RUINS);
        ListTag palette = file.getList("palette", Tag.TAG_COMPOUND);
        for (Tag tag : file.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag block = (CompoundTag) tag;
            ListTag at = block.getList("pos", Tag.TAG_INT);
            BlockPos pos = new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2));
            String name = palette.getCompound(block.getInt("state")).getString("Name");
            blocks.put(pos, name);
            if (name.equals("divinerelics:boss_spot")) {
                arena.expect(spot == null, "The ruins have more than one place for a boss");
                arena.expect(block.getCompound("nbt").getString("Boss").equals("divinerelics:traveller"), "The boss of the ruins is " + block.getCompound("nbt").getString("Boss"));
                spot = pos;
            }
        }
        blocks.forEach((pos, name) -> arena.expect(pos.getY() < GROUND || !ROCK.contains(name), "Ores would replace the " + name + " at " + pos.toShortString() + " of the ruins"));
        arena.expect(spot != null && spot.getY() == FLOOR, "The Traveller should have his place on the floor of the ruins, but it is " + spot);
        for (BlockPos pos : BlockPos.betweenClosed(WEST, FLOOR - 1, NORTH, EAST, FLOOR - 1, SOUTH)) {
            arena.expect(!blocks.getOrDefault(pos, "minecraft:air").equals("minecraft:air"), "There is a hole in the floor of the hall at " + pos.toShortString());
        }
        for (BlockPos pos : BlockPos.betweenClosed(spot.offset(-2, 0, -2), spot.offset(2, 4, 2))) {
            arena.expect(pos.equals(spot) || isAir(blocks, pos), "The Traveller has no room, there is " + blocks.get(pos) + " at " + pos.toShortString());
        }
        BlockPos middle = new BlockPos((WEST + EAST) / 2, FLOOR, 20);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-6, 0, -6), middle.offset(6, 18, 6))) {
            if (Math.hypot(pos.getX() - middle.getX(), pos.getZ() - middle.getZ()) <= 6.0D && !pos.equals(spot)) {
                arena.expect(isAir(blocks, pos), "The middle of the hall should be free up to the sky, but there is " + blocks.get(pos) + " at " + pos.toShortString());
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(19, FLOOR, 31, 21, FLOOR + 2, 38)) {
            arena.expect(isAir(blocks, pos), "The way through the gate is blocked by " + blocks.get(pos) + " at " + pos.toShortString());
        }
        for (BlockPos pos : BlockPos.betweenClosed(4, FLOOR, 26, 12, FLOOR + 2, 28)) {
            arena.expect(isAir(blocks, pos), "The way out in the west is blocked by " + blocks.get(pos) + " at " + pos.toShortString());
        }
        arena.succeed();
    }

    /** Whether the ruins make this place empty, whatever the land was like. */
    private static boolean isAir(Map<BlockPos, String> blocks, BlockPos pos) {
        return "minecraft:air".equals(blocks.get(pos));
    }

    private static CompoundTag read(Arena arena, String structure) {
        ResourceLocation file = new ResourceLocation(DivineRelics.MODID, "structures/" + structure + ".nbt");
        try (InputStream stream = arena.level().getServer().getResourceManager().open(file)) {
            return NbtIo.readCompressed(stream);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
