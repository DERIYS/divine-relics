package com.deriys.divinerelics.progression.map;

import com.deriys.divinerelics.util.PlayerMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.util.Arrays;
import java.util.List;

/** Where a player has already taken something, each kind of thing for itself, and where a map has led them. All of it lies in the overworld. */
public final class VisitedPlaces {
    /** Somebody has beaten the boss of this place. */
    public static final String BOSS = "boss";
    private static final String VISITED = "divinerelics_visited";

    private VisitedPlaces() {
    }

    /** @param thing what they have got there, as the item is called */
    public static void add(Player player, String thing, BlockPos place) {
        CompoundTag visited = PlayerMemory.of(player).getCompound(VISITED);
        long[] before = visited.getLongArray(thing);
        if (Arrays.stream(before).noneMatch(known -> known == place.asLong())) {
            long[] now = Arrays.copyOf(before, before.length + 1);
            now[before.length] = place.asLong();
            visited.putLongArray(thing, now);
            PlayerMemory.of(player).put(VISITED, visited);
        }
    }

    static List<BlockPos> of(Player player, String thing) {
        return Arrays.stream(PlayerMemory.of(player).getCompound(VISITED).getLongArray(thing)).mapToObj(BlockPos::of).toList();
    }
}
