package com.deriys.divinerelics.peaks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The finished land of Sigrun's world as it lies in the mod. */
class PeaksLandTest {
    private static final int LOWEST = 48;
    private static final int LEVELS = 125;
    private static final int SIDE = 256;
    private static final int REGIONS = 4;

    @TempDir
    static Path folder;
    /** The blocks of each piece of 16 x 16 x 16. */
    private static final Map<Long, BlockState[]> SECTIONS = new HashMap<>();
    private static int chunks;

    @BeforeAll
    static void readTheLand() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (int i = 0; i < REGIONS; i++) {
            int regionX = i / 2 - 1;
            int regionZ = i % 2 - 1;
            String name = "r." + regionX + "." + regionZ + ".mca";
            try (InputStream file = PeaksLandTest.class.getResourceAsStream("/data/divinerelics/land/valkyrie_peaks/" + name)) {
                Files.copy(file, folder.resolve(name));
            }
            try (RegionFile region = new RegionFile(folder.resolve(name), folder, false)) {
                for (int x = regionX * 32; x < regionX * 32 + 32; x++) {
                    for (int z = regionZ * 32; z < regionZ * 32 + 32; z++) {
                        try (DataInputStream stream = region.getChunkDataInputStream(new ChunkPos(x, z))) {
                            if (stream != null) {
                                read(x, z, NbtIo.read(stream));
                            }
                        }
                    }
                }
            }
        }
    }

    private static void read(int x, int z, CompoundTag chunk) {
        chunks++;
        assertTrue(chunk.getBoolean("isLightOn"), "the light at " + x + " " + z + " is missing, Minecraft would work it out for half a minute");
        assertTrue(chunk.getString("Status").endsWith("full"));
        for (Tag tag : chunk.getList("sections", Tag.TAG_COMPOUND)) {
            CompoundTag section = (CompoundTag) tag;
            CompoundTag blocks = section.getCompound("block_states");
            ListTag palette = blocks.getList("palette", Tag.TAG_COMPOUND);
            if (palette.isEmpty()) {
                continue;
            }
            BlockState[] states = new BlockState[4096];
            SimpleBitStorage numbers = palette.size() == 1 ? null : new SimpleBitStorage(Math.max(4, 32 - Integer.numberOfLeadingZeros(palette.size() - 1)), 4096, blocks.getLongArray("data"));
            BlockState[] known = new BlockState[palette.size()];
            for (int i = 0; i < known.length; i++) {
                known[i] = palette.getCompound(i).getString("Name").startsWith("divinerelics") ? Blocks.AIR.defaultBlockState() : NbtUtils.readBlockState(palette.getCompound(i));
            }
            for (int i = 0; i < states.length; i++) {
                states[i] = known[numbers == null ? 0 : numbers.get(i)];
            }
            SECTIONS.put(BlockPos.asLong(x, section.getByte("Y"), z), states);
        }
    }

    private static BlockState block(int x, int y, int z) {
        BlockState[] section = SECTIONS.get(BlockPos.asLong(x >> 4, y >> 4, z >> 4));
        return section == null ? Blocks.AIR.defaultBlockState() : section[(y & 15) << 8 | (z & 15) << 4 | x & 15];
    }

    /** VP-4: whatever a player does who cannot break a block, they stay between the walls. Everything that is not a full block counts as a way. */
    @Test
    void thereIsNoWayOut() {
        BitSet seen = new BitSet(SIDE * SIDE * LEVELS);
        int[] places = new int[SIDE * SIDE * LEVELS];
        int count = 0;
        BlockPos start = new BlockPos(ValkyriePeaks.ARRIVAL);
        places[count++] = number(start.getX(), start.getY(), start.getZ());
        seen.set(places[0]);
        for (int i = 0; i < count; i++) {
            int x = places[i] % SIDE - SIDE / 2;
            int z = places[i] / SIDE % SIDE - SIDE / 2;
            int y = places[i] / SIDE / SIDE + LOWEST;
            assertTrue(ValkyriePeaks.isInside(new Vec3(x + 0.5D, y, z + 0.5D)), "one gets out at " + x + " " + y + " " + z);
            for (int[] step : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                int next = number(x + step[0], y + step[1], z + step[2]);
                if (!seen.get(next) && !block(x + step[0], y + step[1], z + step[2]).isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                    seen.set(next);
                    places[count++] = next;
                }
            }
        }
        assertTrue(count > 1_000_000, "the court is too small: " + count);
    }

    private static int number(int x, int y, int z) {
        return ((y - LOWEST) * SIDE + z + SIDE / 2) * SIDE + x + SIDE / 2;
    }

    /** VP-1: where one arrives and where the way back stands there is ground, and nothing in the way. */
    @Test
    void oneArrivesOnFreeGround() {
        BlockPos arrival = new BlockPos(ValkyriePeaks.ARRIVAL);
        for (int x = -2; x <= 2; x++) {
            for (int z = arrival.getZ() - 1; z <= ValkyriePeaks.WAY_BACK.getZ() + 1; z++) {
                assertTrue(block(x, 63, z).isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), "no ground at " + x + " " + z);
                for (int y = 64; y < 68; y++) {
                    assertTrue(block(x, y, z).isAir(), "something stands at " + x + " " + y + " " + z);
                }
            }
        }
    }

    /** VP-2: no creature lives there by itself, and no snow falls that would pile up on the land. */
    @Test
    void nothingLivesThereByItself() throws IOException {
        try (InputStream file = PeaksLandTest.class.getResourceAsStream("/data/divinerelics/worldgen/biome/valkyrie_peaks.json")) {
            JsonObject biome = JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(biome.getAsJsonObject("spawners").entrySet().isEmpty());
            assertEquals("none", biome.get("precipitation").getAsString());
        }
    }

    @Test
    void allOfItIsThere() {
        assertTrue(chunks > 350, "only " + chunks + " chunks");
    }
}
