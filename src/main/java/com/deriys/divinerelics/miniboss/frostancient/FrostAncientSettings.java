package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of the Frost Ancient. */
public final class FrostAncientSettings {
    public static BossStats STATS;

    private FrostAncientSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Frost Ancient", 300.0D, 14.0D, 1.0D, 600);
    }
}
