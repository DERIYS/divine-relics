package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of the Traveller. */
public final class TravellerSettings {
    public static BossStats STATS;
    public static ForgeConfigSpec.DoubleValue FIRST_BREAK;
    public static ForgeConfigSpec.DoubleValue SECOND_BREAK;
    public static ForgeConfigSpec.DoubleValue ARMOR_ONCE_BROKEN;
    public static ForgeConfigSpec.DoubleValue ARMOR_TWICE_BROKEN;
    public static ForgeConfigSpec.DoubleValue ARMOR_FROM_BEHIND;
    public static ForgeConfigSpec.DoubleValue SWEEP_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SPIN_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SLAM_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SPLINTER_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SLAMS_IN_A_ROW_BELOW;
    public static ForgeConfigSpec.IntValue SLAMS_IN_A_ROW;
    public static ForgeConfigSpec.DoubleValue CHARGE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue RING_DAMAGE;
    public static ForgeConfigSpec.DoubleValue BURST_DAMAGE;
    public static ForgeConfigSpec.DoubleValue PLANTED_WEAKNESS;

    private TravellerSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Traveller", 260.0D, 24.0D, 0.0D, 1.0D, 500);
        FIRST_BREAK = part(builder, "Traveller First Break", "When only this part of his health is left, he staggers and loses the plates of his left arm.", 0.66D);
        SECOND_BREAK = part(builder, "Traveller Second Break", "When only this part of his health is left, he staggers again and loses the front of his breastplate.", 0.33D);
        ARMOR_ONCE_BROKEN = BossStats.number(builder, "Traveller Armor After First Break", "His armor from the first break on, unless it was weaker already.", 18.0D);
        ARMOR_TWICE_BROKEN = BossStats.number(builder, "Traveller Armor After Second Break", "His armor from the second break on, unless it was weaker already.", 12.0D);
        ARMOR_FROM_BEHIND = BossStats.number(builder, "Traveller Armor From Behind", "His armor against blows from behind, unless the rest of it is weaker already.", 12.0D);
        SWEEP_DAMAGE = BossStats.number(builder, "Traveller Sweep Damage", "Damage of his wide sweep. No shield stops it.", 19.2D);
        SPIN_DAMAGE = BossStats.number(builder, "Traveller Spin Damage", "Damage of his spin.", 14.4D);
        SLAM_DAMAGE = BossStats.number(builder, "Traveller Slam Damage", "Damage of his leaping slam. A shield stops it but is forced down.", 21.6D);
        SPLINTER_DAMAGE = BossStats.number(builder, "Traveller Splinter Damage", "Damage of the splinters around the leaping slam, to those whom the sword misses.", 9.6D);
        SLAMS_IN_A_ROW_BELOW = part(builder, "Traveller Slams In A Row Below", "When less than this part of his health is left, he lets several slams follow each other.", 0.5D);
        SLAMS_IN_A_ROW = builder.comment("How many slams follow each other then, as long as his enemy stays within reach").defineInRange("Traveller Slams In A Row", 3, 1, 20);
        CHARGE_DAMAGE = BossStats.number(builder, "Traveller Charge Damage", "Damage of his charge. No shield stops it.", 24.0D);
        RING_DAMAGE = BossStats.number(builder, "Traveller Ring Damage", "Damage of the first ring that creeps out of the ground when he plants his sword. No shield stops it.", 6.0D);
        BURST_DAMAGE = BossStats.number(builder, "Traveller Burst Damage", "Damage of the burst when he throws his weight on the planted sword. No shield stops it.", 24.0D);
        PLANTED_WEAKNESS = BossStats.number(builder, "Traveller Planted Sword Weakness", "How many times the usual damage he takes while his sword is in the ground.", 2.0D);
    }

    /** A part of the whole, from 0 to 1. */
    private static ForgeConfigSpec.DoubleValue part(ForgeConfigSpec.Builder builder, String name, String comment, double value) {
        return builder.comment(comment).defineInRange(name, value, 0.0D, 1.0D);
    }
}
