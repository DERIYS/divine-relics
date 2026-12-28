package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of the Dreki. */
public final class DrekiSettings {
    public static BossStats STATS;

    private DrekiSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Dreki", 240.0D, 10.0D, 0.6D, 500);
    }
}
