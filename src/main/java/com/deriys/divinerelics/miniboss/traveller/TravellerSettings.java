package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of the Traveller. */
public final class TravellerSettings {
    public static BossStats STATS;
    public static ForgeConfigSpec.DoubleValue SWEEP_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SPIN_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SLAM_DAMAGE;

    private TravellerSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Traveller", 260.0D, 20.0D, 1.0D, 500);
        SWEEP_DAMAGE = BossStats.number(builder, "Traveller Sweep Damage", "Damage of his wide sweep. No shield stops it.", 16.0D);
        SPIN_DAMAGE = BossStats.number(builder, "Traveller Spin Damage", "Damage of his spin.", 12.0D);
        SLAM_DAMAGE = BossStats.number(builder, "Traveller Slam Damage", "Damage of his leaping slam. A shield stops it but is forced down.", 18.0D);
    }
}
