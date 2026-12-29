package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of Sigrun. */
public final class SigrunSettings {
    public static BossStats STATS;

    private SigrunSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Sigrun", 500.0D, 14.0D, 0.8D, 2000);
    }
}
