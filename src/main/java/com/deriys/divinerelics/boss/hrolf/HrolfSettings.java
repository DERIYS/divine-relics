package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of King Hrolf Kraki. */
public final class HrolfSettings {
    public static BossStats STATS;

    private HrolfSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Hrolf", 600.0D, 16.0D, 0.9D, 2000);
    }
}
