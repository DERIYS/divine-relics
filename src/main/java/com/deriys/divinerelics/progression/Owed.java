package com.deriys.divinerelics.progression;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Victories of players who were dead or not there when the boss fell. They wait in the world until the player is back. */
final class Owed extends SavedData {
    private static final String NAME = "divinerelics_owed_victories";

    private final Map<UUID, List<String>> victories = new HashMap<>();

    static Owed in(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Owed::load, Owed::new, NAME);
    }

    void add(UUID player, String boss) {
        this.victories.computeIfAbsent(player, key -> new ArrayList<>()).add(boss);
        this.setDirty();
    }

    /** What was waiting for this player. Afterwards nothing is. */
    List<String> take(UUID player) {
        List<String> theirs = this.victories.remove(player);
        if (theirs == null) {
            return List.of();
        }
        this.setDirty();
        return theirs;
    }

    static Owed load(CompoundTag tag) {
        Owed owed = new Owed();
        for (String player : tag.getAllKeys()) {
            List<String> bosses = new ArrayList<>();
            tag.getList(player, Tag.TAG_STRING).forEach(boss -> bosses.add(boss.getAsString()));
            owed.victories.put(UUID.fromString(player), bosses);
        }
        return owed;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) {
        this.victories.forEach((player, bosses) -> {
            ListTag list = new ListTag();
            bosses.forEach(boss -> list.add(StringTag.valueOf(boss)));
            tag.put(player.toString(), list);
        });
        return tag;
    }
}
