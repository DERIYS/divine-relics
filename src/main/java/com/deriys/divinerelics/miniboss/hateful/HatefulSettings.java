package com.deriys.divinerelics.miniboss.hateful;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of the Hateful. */
public final class HatefulSettings {
    public static BossStats STATS;

    private HatefulSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Hateful", 200.0D, 6.0D, 0.4D, 500);
    }
}
