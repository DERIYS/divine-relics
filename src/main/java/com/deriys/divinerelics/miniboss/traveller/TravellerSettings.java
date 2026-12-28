package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of the Traveller. */
public final class TravellerSettings {
    public static BossStats STATS;
    public static ForgeConfigSpec.DoubleValue ARMOR_ONCE_BROKEN;
    public static ForgeConfigSpec.DoubleValue ARMOR_TWICE_BROKEN;
    public static ForgeConfigSpec.DoubleValue ARMOR_FROM_BEHIND;
    public static ForgeConfigSpec.DoubleValue SWEEP_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SPIN_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SLAM_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SPLINTER_DAMAGE;
    public static ForgeConfigSpec.DoubleValue CHARGE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue RING_DAMAGE;
    public static ForgeConfigSpec.DoubleValue BURST_DAMAGE;
    public static ForgeConfigSpec.DoubleValue PLANTED_WEAKNESS;

    private TravellerSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Traveller", 260.0D, 20.0D, 1.0D, 500);
        ARMOR_ONCE_BROKEN = BossStats.number(builder, "Traveller Armor Below Two Thirds", "His armor when he has lost a third of his health and the plates of his left arm.", 12.0D);
        ARMOR_TWICE_BROKEN = BossStats.number(builder, "Traveller Armor Below One Third", "His armor when he has lost two thirds of his health and the front of his breastplate.", 6.0D);
        ARMOR_FROM_BEHIND = BossStats.number(builder, "Traveller Armor From Behind", "His armor against blows from behind, unless the rest of it is weaker already.", 8.0D);
        SWEEP_DAMAGE = BossStats.number(builder, "Traveller Sweep Damage", "Damage of his wide sweep. No shield stops it.", 16.0D);
        SPIN_DAMAGE = BossStats.number(builder, "Traveller Spin Damage", "Damage of his spin.", 12.0D);
        SLAM_DAMAGE = BossStats.number(builder, "Traveller Slam Damage", "Damage of his leaping slam. A shield stops it but is forced down.", 18.0D);
        SPLINTER_DAMAGE = BossStats.number(builder, "Traveller Splinter Damage", "Damage of the splinters around the leaping slam, to those whom the sword misses.", 8.0D);
        CHARGE_DAMAGE = BossStats.number(builder, "Traveller Charge Damage", "Damage of his charge. No shield stops it.", 20.0D);
        RING_DAMAGE = BossStats.number(builder, "Traveller Ring Damage", "Damage of the first ring that creeps out of the ground when he plants his sword. No shield stops it.", 5.0D);
        BURST_DAMAGE = BossStats.number(builder, "Traveller Burst Damage", "Damage of the burst when he throws his weight on the planted sword. No shield stops it.", 20.0D);
        PLANTED_WEAKNESS = BossStats.number(builder, "Traveller Planted Sword Weakness", "How many times the usual damage he takes while his sword is in the ground.", 2.0D);
    }
}
