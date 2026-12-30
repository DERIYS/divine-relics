package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** The balance of the Frost Ancient. */
public final class FrostAncientSettings {
    public static BossStats STATS;
    public static DoubleValue ON_STONE;
    public static DoubleValue ON_CORE;
    public static DoubleValue STAGGERS_AFTER;
    public static DoubleValue BURST_DAMAGE;
    public static IntValue BURST_FREEZES;
    public static DoubleValue BEAM_DAMAGE;
    public static IntValue BEAM_MOST;
    public static IntValue BEAM_FREEZES;
    public static DoubleValue MISSILE_DAMAGE;
    public static DoubleValue MISSILE_RETURNED;
    public static DoubleValue SMASH_DAMAGE;
    public static DoubleValue SMASH_SHOCK_DAMAGE;
    public static DoubleValue SMASH_BURST_DAMAGE;

    private FrostAncientSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Frost Ancient", 300.0D, 14.0D, 0.0D, 1.0D, 600);
        ON_STONE = BossStats.number(builder, "Frost Ancient Damage On Stone",
                "How much of its damage a blow does to him that does not meet his open core: 1 is all of it, 0.25 a quarter. His armor takes its part of what is left.", 0.25D);
        ON_CORE = BossStats.number(builder, "Frost Ancient Damage On Core",
                "The same for a blow from in front into his open core, where no armor protects him.", 1.0D);
        STAGGERS_AFTER = BossStats.number(builder, "Frost Ancient Core Endurance", "When his open core has lost so much health he staggers, and it lies bare for as long as that lasts.", 60.0D);
        BURST_DAMAGE = BossStats.number(builder, "Frost Ancient Core Burst Damage", "Damage of the cold that bursts out of him when somebody stays close. No shield stops it.", 20.0D);
        BURST_FREEZES = ticks(builder, "Frost Ancient Core Burst Freezing Time", "For how many ticks it freezes its victims solid.", 30);
        BEAM_DAMAGE = BossStats.number(builder, "Frost Ancient Beam Damage", "Damage of his beam, every tenth of a second in it.", 5.0D);
        BEAM_MOST = builder.comment("How often one beam can hurt the same victim. The last time it freezes them solid.").defineInRange("Frost Ancient Beam Hits", 3, 1, 10);
        BEAM_FREEZES = ticks(builder, "Frost Ancient Beam Freezing Time", "For how many ticks it freezes solid whoever has been in it for so long.", 20);
        MISSILE_DAMAGE = BossStats.number(builder, "Frost Ancient Ice Missile Damage", "Damage of each of his two lumps of ice.", 11.0D);
        MISSILE_RETURNED = BossStats.number(builder, "Frost Ancient Returned Ice Missile Damage", "What a lump of ice does to him that somebody has struck back. It always breaks through to his core.", 20.0D);
        SMASH_DAMAGE = BossStats.number(builder, "Frost Ancient Arm Smash Damage", "Damage of his falling arm. A shield stops it but is forced down.", 18.0D);
        SMASH_SHOCK_DAMAGE = BossStats.number(builder, "Frost Ancient Arm Smash Shock Damage", "Damage of the shock that runs through the ground from there, to those whom the arm itself misses. A shield stops it.", 11.0D);
        SMASH_BURST_DAMAGE = BossStats.number(builder, "Frost Ancient Arm Smash Burst Damage", "Damage of the cold that bursts out between his arms a moment later. No shield stops it.", 10.0D);
    }

    private static IntValue ticks(ForgeConfigSpec.Builder builder, String name, String comment, int value) {
        return builder.comment(comment).defineInRange(name, value, 0, 1200);
    }
}
