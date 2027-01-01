package com.deriys.divinerelics.structures;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The structure file of Brok and Sindri's shop. */
class ShopFileTest {
    private static final int GATEWAY_BLOCKS = 9;
    /** The layer one walks on, as "foundation_layers" says in the rules of the structure. */
    private static final int FLOOR = 5;

    /** EX-10: where a ravine or a cave opens beside or under the shop, one sees earth and stone below its floor and no thin plate. */
    @Test
    void theShopStandsOnGroundOfItsOwn() throws IOException {
        Set<String> blocks = new HashSet<>();
        for (Tag entry : readShop().getList("blocks", Tag.TAG_COMPOUND)) {
            ListTag pos = ((CompoundTag) entry).getList("pos", Tag.TAG_INT);
            blocks.add(pos.getInt(0) + " " + pos.getInt(1) + " " + pos.getInt(2));
        }
        int thick = 0;
        for (int x = 0; x < 34; x++) {
            for (int z = 0; z < 32; z++) {
                if (blocks.contains(x + " " + FLOOR + " " + z)) {
                    assertTrue(blocks.contains(x + " " + (FLOOR - 1) + " " + z) && blocks.contains(x + " " + (FLOOR - 2) + " " + z), "only a thin plate at " + x + " " + z);
                    thick += blocks.contains(x + " 0 " + z) ? 1 : 0;
                }
            }
        }
        assertTrue(thick > 400, "only " + thick + " columns reach all the way down");
    }

    private static CompoundTag readShop() throws IOException {
        try (InputStream file = ShopFileTest.class.getResourceAsStream("/data/divinerelics/structures/brok_and_sindri_shop.nbt")) {
            return NbtIo.readCompressed(file);
        }
    }

    /** MG-8: all nine blocks of a broken gateway stand beside each other, look to the shop, and there is room in front of it. */
    @Test
    void aBrokenGatewayLiesBesideTheShop() throws IOException {
        CompoundTag shop = readShop();
        ListTag palette = shop.getList("palette", Tag.TAG_COMPOUND);
        Map<String, String> blocks = new HashMap<>();
        Map<String, CompoundTag> gateway = new HashMap<>();
        for (Tag entry : shop.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag block = (CompoundTag) entry;
            CompoundTag state = palette.getCompound(block.getInt("state"));
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            blocks.put(pos.getInt(0) + " " + pos.getInt(1) + " " + pos.getInt(2), state.getString("Name"));
            if (state.getString("Name").equals("divinerelics:mystic_gateway")) {
                CompoundTag properties = state.getCompound("Properties");
                assertEquals("broken", properties.getString("state"));
                assertEquals("west", properties.getString("facing"));
                gateway.put(properties.getString("column") + properties.getString("row"), properties);
                int side = Map.of("left", -1, "middle", 0, "right", 1).get(properties.getString("column"));
                assertEquals("27 " + (FLOOR + 1 + Integer.parseInt(properties.getString("row"))) + " " + (21 + side), pos.getInt(0) + " " + pos.getInt(1) + " " + pos.getInt(2));
            }
        }
        assertEquals(GATEWAY_BLOCKS, gateway.size());
        for (int x = 24; x < 27; x++) {
            for (int z = 20; z <= 21; z++) {
                for (int y = FLOOR + 1; y <= FLOOR + 2; y++) {
                    String block = blocks.getOrDefault(x + " " + y + " " + z, "minecraft:air");
                    assertTrue(block.equals("minecraft:air") || block.endsWith("_button"), block + " stands in front of it");
                }
            }
        }
    }
}
