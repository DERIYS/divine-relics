package com.deriys.divinerelics.structures;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Buildings whose ground does not trickle away. */
class SteadyGroundTest {
    private static final Set<String> FALLS = Set.of("minecraft:sand", "minecraft:red_sand", "minecraft:gravel");
    private static final Set<String> HOLDS_NOTHING = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:light", "minecraft:water", "minecraft:kelp", "minecraft:kelp_plant", "minecraft:seagrass");

    /** EX-10: over a cave sand and gravel fall as soon as something beside them changes, and whatever lies on them goes, too. So every one of them has something below it that holds. */
    @ParameterizedTest
    @ValueSource(strings = {"brok_and_sindri_shop", "hateful_hole", "frost_ancient_ring", "dreki_den", "traveller_ruins"})
    void nothingFallsIntoACave(String name) throws IOException {
        CompoundTag file;
        try (InputStream stream = SteadyGroundTest.class.getResourceAsStream("/data/divinerelics/structures/" + name + ".nbt")) {
            file = NbtIo.readCompressed(stream);
        }
        ListTag palette = file.getList("palette", Tag.TAG_COMPOUND);
        Map<List<Integer>, String> blocks = new HashMap<>();
        for (Tag entry : file.getList("blocks", Tag.TAG_COMPOUND)) {
            ListTag pos = ((CompoundTag) entry).getList("pos", Tag.TAG_INT);
            blocks.put(List.of(pos.getInt(0), pos.getInt(1), pos.getInt(2)), palette.getCompound(((CompoundTag) entry).getInt("state")).getString("Name"));
        }
        List<List<Integer>> loose = new ArrayList<>();
        blocks.forEach((at, block) -> {
            String below = blocks.get(List.of(at.get(0), at.get(1) - 1, at.get(2)));
            if (FALLS.contains(block) && (below == null || HOLDS_NOTHING.contains(below))) {
                loose.add(at);
            }
        });
        assertEquals(List.of(), loose, "these blocks of sand or gravel have nothing below them");
    }
}
