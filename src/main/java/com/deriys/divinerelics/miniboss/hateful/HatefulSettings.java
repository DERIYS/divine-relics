package com.deriys.divinerelics.miniboss.hateful;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of the Hateful. */
public final class HatefulSettings {
    public static BossStats STATS;
    public static ForgeConfigSpec.DoubleValue FLURRY_DAMAGE;
    public static ForgeConfigSpec.DoubleValue CLEAVE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SLAM_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FIRE_LINE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FIRE_LINE_RANGE;
    public static ForgeConfigSpec.DoubleValue SPIN_DAMAGE;
    public static ForgeConfigSpec.DoubleValue WAVE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue WAVE_RANGE;
    public static ForgeConfigSpec.DoubleValue ROAR_DAMAGE;
    public static ForgeConfigSpec.DoubleValue ROAR_RADIUS;
    public static ForgeConfigSpec.DoubleValue DASH_DAMAGE;
    public static ForgeConfigSpec.DoubleValue AXES_BURN;
    public static ForgeConfigSpec.DoubleValue SLAM_BURNS;
    public static ForgeConfigSpec.DoubleValue GROUND_DAMAGE;
    public static ForgeConfigSpec.DoubleValue GROUND_BURNS;
    public static ForgeConfigSpec.DoubleValue GROUND_CATCHES;
    public static ForgeConfigSpec.DoubleValue RAGE_PAUSE;

    private HatefulSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Hateful", 200.0D, 16.0D, 0.0D, 0.4D, 500);
        FLURRY_DAMAGE = BossStats.number(builder, "Hateful Flurry Damage", "Damage of each of the three blows of her flurry. A shield stops them, and a parry of the third brings her down.", 8.0D);
        CLEAVE_DAMAGE = BossStats.number(builder, "Hateful Cleave Damage", "Damage of each of her two great cleaves. A shield stops them but is pushed down.", 12.0D);
        SLAM_DAMAGE = BossStats.number(builder, "Hateful Slam Damage", "Damage of her slam, right in front of her. No shield stops it.", 18.0D);
        FIRE_LINE_DAMAGE = BossStats.number(builder, "Hateful Fire Line Damage", "Damage of the line of fire that runs away from her slam. No shield stops it.", 14.0D);
        FIRE_LINE_RANGE = BossStats.number(builder, "Hateful Fire Line Range", "How far the line of fire runs, in blocks from where the axes hit the ground.", 9.0D);
        SPIN_DAMAGE = BossStats.number(builder, "Hateful Spin Damage", "Damage of her fire spin. No shield stops it.", 13.0D);
        WAVE_DAMAGE = BossStats.number(builder, "Hateful Wave Damage", "Damage of her fan of flames. A shield stops it.", 10.0D);
        WAVE_RANGE = BossStats.number(builder, "Hateful Wave Range", "How far the three tongues of the fan run, in blocks from where the axes sweep the ground.", 8.0D);
        ROAR_DAMAGE = BossStats.number(builder, "Hateful Roar Damage", "Damage of the burst at the end of her roar. No shield stops it.", 16.0D);
        ROAR_RADIUS = BossStats.number(builder, "Hateful Roar Radius", "How far the burst at the end of her roar reaches, in blocks.", 4.0D);
        DASH_DAMAGE = BossStats.number(builder, "Hateful Dash Damage", "Damage to whoever she runs through with her dash. She stops in front of the one she is after.", 5.0D);
        AXES_BURN = BossStats.number(builder, "Hateful Axe Fire Seconds", "For how many seconds the flurry and the fan of flames set their victims on fire, rounded to whole ones.", 2.0D);
        SLAM_BURNS = BossStats.number(builder, "Hateful Slam Fire Seconds", "For how many seconds the slam and its line of fire set their victims on fire, rounded to whole ones.", 4.0D);
        GROUND_DAMAGE = BossStats.number(builder, "Hateful Burning Ground Damage", "Damage every half second to whoever stands in the fire that her slam leaves on the ground.", 2.0D);
        GROUND_BURNS = BossStats.number(builder, "Hateful Burning Ground Seconds", "For how many seconds the ground burns behind the line of fire.", 2.0D);
        GROUND_CATCHES = BossStats.number(builder, "Hateful Burning Ground Fire Seconds", "For how many seconds the burning ground sets on fire whoever steps in, rounded to whole ones.", 2.0D);
        RAGE_PAUSE = BossStats.number(builder, "Hateful Rage Pause", "How much is left of the pauses between her attacks after each of her two roars. 1 changes nothing.", 0.6D);
    }
}
