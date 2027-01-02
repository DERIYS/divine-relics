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
    /** How much stronger a boss is for every further player who fights it. */
    public static ForgeConfigSpec.DoubleValue TOGETHER_HEALTH;
    public static ForgeConfigSpec.DoubleValue TOGETHER_DAMAGE;

    /** How much perfect steel Thor leaves everybody who has fought him. */
    public static ForgeConfigSpec.IntValue THOR_STEEL;

    /** How often a chest in one of the mod's places has a rune. */
    public static ForgeConfigSpec.DoubleValue RUNE_CHANCE;

    /** The waves that the light of a Bifröst crystal calls. */
    public static ForgeConfigSpec.IntValue CRYSTAL_WAVE;
    public static ForgeConfigSpec.IntValue CRYSTAL_MORE;
    public static ForgeConfigSpec.DoubleValue CRYSTAL_RANGE;
    public static ForgeConfigSpec.IntValue CRYSTAL_SLEEP;

    public static ForgeConfigSpec.DoubleValue WINGS_REST;
    public static ForgeConfigSpec.DoubleValue WINGS_STRENGTH;
    public static ForgeConfigSpec.DoubleValue WRATH_BELOW;
    public static ForgeConfigSpec.DoubleValue WRATH_LASTS;
    public static ForgeConfigSpec.DoubleValue WRATH_RESTS;
    public static ForgeConfigSpec.DoubleValue WRATH_DAMAGE;

    public static ForgeConfigSpec.IntValue CRYSTAL_NEXT;
    public static ForgeConfigSpec.IntValue CRYSTAL_LIMIT;
    /** What the dwarves ask for. */
    public static ForgeConfigSpec.IntValue JOINING_STEEL;
    public static ForgeConfigSpec.IntValue RUNE_PRICE;
    public static ForgeConfigSpec.IntValue EXCHANGE_PRICE;
    public static ForgeConfigSpec.IntValue MAP_PRICE;
    public static ForgeConfigSpec.IntValue FORK_PRICE;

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
        TOGETHER_HEALTH = builder.comment("How much more health every boss seems to have for each further player who fights it, because each of them gets their own things from it: with 1.0 it takes two players twice as many blows as one, and three players three times as many. Goes for the mini bosses, Thor, Sigrun and King Hrolf")
                .defineInRange("Boss Health Per Further Player", 1.0D, 0.0D, 100.0D);
        TOGETHER_DAMAGE = builder.comment("How much harder it strikes for each of them: with 0.15 it strikes two players 15 of 100 harder than one")
                .defineInRange("Boss Damage Per Further Player", 0.15D, 0.0D, 100.0D);
        THOR_STEEL = builder.comment("How many Perfect Asgardian Steel Ingots Thor leaves everybody who has fought him. Mjölnir needs four, the shaft of the Draupnir Spear one")
                .defineInRange("Thor Perfect Steel", 5, 0, 64);
        RUNE_CHANCE = builder.comment("How likely a chest in one of the places of this mod holds a light rune besides everything else, from 0 to 1. Chests elsewhere never do")
                .defineInRange("Runes In Chests", 0.15D, 0.0D, 1.0D);
        CRYSTAL_WAVE = builder.comment("How many Draugr and Hel Walkers the light of a Bifröst crystal calls in the first of its three waves. Every further wave has one more")
                .defineInRange("Bifröst Crystal First Wave", 4, 1, 50);
        CRYSTAL_MORE = builder.comment("How many more there are in each wave for every further player who holds out with the first one")
                .defineInRange("Bifröst Crystal Wave Per Player", 5, 0, 50);
        CRYSTAL_RANGE = builder.comment("Whoever goes farther away from the crystal than so many blocks loses it")
                .defineInRange("Bifröst Crystal Range", 24.0D, 16.0D, 100.0D);
        CRYSTAL_SLEEP = builder.comment("For how many minutes the crystal sinks back into the stone when everybody has died or run away")
                .defineInRange("Bifröst Crystal Sleep", 20, 0, 10000);
        CRYSTAL_NEXT = builder.comment("After how many seconds the next wave comes even if somebody of the last one is left. Nothing is won before all of them are dead")
                .defineInRange("Bifröst Crystal Next Wave", 90, 5, 3600);
        CRYSTAL_LIMIT = builder.comment("If the dead are not beaten after so many minutes, the crystal is lost")
                .defineInRange("Bifröst Crystal Time Limit", 8, 1, 1000);
        JOINING_STEEL = builder.comment("How many Asgardian Steel Ingots Brok and Sindri need for the heart of a relic, and for the Draupnir Ring")
                .defineInRange("Joining Steel", 2, 1, 64);
        RUNE_PRICE = builder.comment("How many Hacksilver Ingots Brok wants for a light rune")
                .defineInRange("Rune Price", 24, 1, 64);
        EXCHANGE_PRICE = builder.comment("How many Hacksilver Ingots Sindri wants for the exchange of a rune")
                .defineInRange("Rune Exchange Price", 8, 1, 64);
        MAP_PRICE = builder.comment("How many Hacksilver Ingots Brok wants for a map, besides paper")
                .defineInRange("Map Price", 12, 1, 64);
        FORK_PRICE = builder.comment("How many Hacksilver Ingots Brok wants for the mute fork, besides four Svartalfheim Steel Ingots")
                .defineInRange("Mute Fork Price", 16, 1, 64);
        WINGS_REST = builder.comment("How many seconds lie between two beats of the Valkyrie Wings")
                .defineInRange("Valkyrie Wings Rest", 6.0D, 0.5D, 3600.0D);
        WINGS_STRENGTH = builder.comment("How strongly a beat carries their bearer up, in blocks per tick. 1 is about 8 blocks higher")
                .defineInRange("Valkyrie Wings Strength", 1.0D, 0.0D, 5.0D);
        WRATH_BELOW = builder.comment("Whoever carries Berserker's Wrath begins to rage when this part of their health is left, from 0 to 1")
                .defineInRange("Berserker's Wrath Below", 0.3D, 0.0D, 1.0D);
        WRATH_LASTS = builder.comment("For how many seconds they rage")
                .defineInRange("Berserker's Wrath Seconds", 10.0D, 0.0D, 3600.0D);
        WRATH_RESTS = builder.comment("For how many minutes it has to rest afterwards")
                .defineInRange("Berserker's Wrath Rest", 3.0D, 0.0D, 10000.0D);
        WRATH_DAMAGE = builder.comment("So many times as hard they hit meanwhile, with everything")
                .defineInRange("Berserker's Wrath Damage", 1.3D, 0.0D, 100.0D);
    }
}
