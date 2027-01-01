package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.util.PlayerMemory;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** How often a player has beaten each boss. Only the server knows. */
public final class Deeds {
    /** The great ones; the mini bosses are called as in {@link BossKind#id}. */
    public static final String THOR = "thor";
    public static final String SIGRUN = "sigrun";
    public static final String HROLF = "hrolf";
    private static final String BEATEN = "divinerelics_beaten";

    private Deeds() {
    }

    public static int beaten(Player player, String boss) {
        return PlayerMemory.of(player).getCompound(BEATEN).getInt(boss);
    }

    public static int beaten(Player player, BossKind kind) {
        return beaten(player, kind.id());
    }

    static void hasBeaten(Player player, String boss) {
        CompoundTag beaten = PlayerMemory.of(player).getCompound(BEATEN);
        beaten.putInt(boss, beaten.getInt(boss) + 1);
        PlayerMemory.of(player).put(BEATEN, beaten);
    }

    /** Whether they have beaten one like this before. */
    public static boolean isVeteran(Player player, BossKind kind) {
        return beaten(player, kind) > 0;
    }
}
