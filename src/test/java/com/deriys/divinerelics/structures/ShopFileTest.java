package com.deriys.divinerelics.structures;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The structure file of Brok and Sindri's shop. */
class ShopFileTest {
    private static final int GATEWAY_BLOCKS = 9;

    /** MG-8: all nine blocks of a broken gateway stand beside each other, look to the shop, and there is room in front of it. */
    @Test
    void aBrokenGatewayLiesBesideTheShop() throws IOException {
        CompoundTag shop;
        try (InputStream file = ShopFileTest.class.getResourceAsStream("/data/divinerelics/structures/brok_and_sindri_shop.nbt")) {
            shop = NbtIo.readCompressed(file);
        }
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
                assertEquals("27 " + (1 + Integer.parseInt(properties.getString("row"))) + " " + (21 + side), pos.getInt(0) + " " + pos.getInt(1) + " " + pos.getInt(2));
            }
        }
        assertEquals(GATEWAY_BLOCKS, gateway.size());
        for (int x = 24; x < 27; x++) {
            for (int z = 20; z <= 21; z++) {
                for (int y = 1; y <= 2; y++) {
                    String block = blocks.getOrDefault(x + " " + y + " " + z, "minecraft:air");
                    assertTrue(block.equals("minecraft:air") || block.endsWith("_button"), block + " stands in front of it");
                }
            }
        }
    }
}
