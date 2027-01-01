package com.deriys.divinerelics.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/** What the server remembers about a player. It is saved with them and survives their death. */
public final class PlayerMemory {
    private PlayerMemory() {
    }

    public static CompoundTag of(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return data.getCompound(Player.PERSISTED_NBT_TAG); // Forge hands this one on to the player who comes back
    }
}
