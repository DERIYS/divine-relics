package com.deriys.divinerelics.progression;

import net.minecraftforge.common.ForgeConfigSpec;

/** How long the way to the relics is. */
public final class ProgressionSettings {
    /** How many shards a mini boss gives somebody the first time, how many later, and how many one needs for a relic. */
    public static ForgeConfigSpec.IntValue FIRST_SHARDS;
    public static ForgeConfigSpec.IntValue LATER_SHARDS;
    public static ForgeConfigSpec.IntValue SHARDS_NEEDED;
    /** How a mini boss meets somebody who has beaten one of its kind before. */
    public static ForgeConfigSpec.DoubleValue VETERAN_HEALTH;
    public static ForgeConfigSpec.DoubleValue VETERAN_DAMAGE;
    public static ForgeConfigSpec.DoubleValue VETERAN_STREAKS;

    /** How much perfect steel Thor leaves everybody who has fought him. */
    public static ForgeConfigSpec.IntValue THOR_STEEL;

    /** How often a chest in one of the mod's places has a rune. */
    public static ForgeConfigSpec.DoubleValue RUNE_CHANCE;

    private ProgressionSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        FIRST_SHARDS = builder.comment("How many shards for a relic a mini boss gives a player who beats one of its kind for the first time. Everybody who has fought it gets their own")
                .defineInRange("Shards First Victory", 1, 0, 64);
        LATER_SHARDS = builder.comment("The same for every later victory over one of this kind, which is stronger then")
                .defineInRange("Shards Later Victories", 2, 0, 64);
        SHARDS_NEEDED = builder.comment("How many shards Brok and Sindri need for the heart of a relic")
                .defineInRange("Shards Needed", 3, 1, 64);
        VETERAN_HEALTH = builder.comment("So many times as much health a mini boss seems to have for a player who has beaten one of its kind before: their blows take so much less of it. Somebody new beside them is not affected")
                .defineInRange("Veteran Boss Health", 1.5D, 0.1D, 100.0D);
        VETERAN_DAMAGE = builder.comment("So many times as hard it strikes such a player")
                .defineInRange("Veteran Boss Damage", 1.25D, 0.0D, 100.0D);
        VETERAN_STREAKS = builder.comment("How often it lets several attacks follow one another when it goes for such a player, from 0 to 1, instead of \"Mini Boss Streaks\"")
                .defineInRange("Veteran Boss Streaks", 0.8D, 0.0D, 1.0D);
        THOR_STEEL = builder.comment("How many Perfect Asgardian Steel Ingots Thor leaves everybody who has fought him. Mjölnir needs four, the shaft of the Draupnir Spear one")
                .defineInRange("Thor Perfect Steel", 5, 0, 64);
        RUNE_CHANCE = builder.comment("How likely a chest in one of the places of this mod holds a light rune besides everything else, from 0 to 1. Chests elsewhere never do")
                .defineInRange("Runes In Chests", 0.15D, 0.0D, 1.0D);
    }
}
