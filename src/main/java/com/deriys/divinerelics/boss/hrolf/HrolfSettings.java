package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of King Hrolf Kraki. */
public final class HrolfSettings {
    public static BossStats STATS;
    public static ForgeConfigSpec.DoubleValue SMOKE_FALL_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FIST_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FIRST_CUT_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SECOND_CUT_DAMAGE;
    public static ForgeConfigSpec.DoubleValue WHIRL_DAMAGE;
    public static ForgeConfigSpec.DoubleValue LAST_WHIRL_DAMAGE;
    public static ForgeConfigSpec.DoubleValue POISON_SLAM_DAMAGE;
    public static ForgeConfigSpec.DoubleValue POISON;
    public static ForgeConfigSpec.DoubleValue POOL_DAMAGE;
    public static ForgeConfigSpec.IntValue POOL_SLOWNESS;
    public static ForgeConfigSpec.DoubleValue POOL_STAYS;
    public static ForgeConfigSpec.DoubleValue CLAP_DAMAGE;
    public static ForgeConfigSpec.DoubleValue STUN;
    public static ForgeConfigSpec.DoubleValue STORM_DAMAGE;
    public static ForgeConfigSpec.DoubleValue STORM_REPEAT;
    public static ForgeConfigSpec.DoubleValue FIRE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FIRE_BURNS;
    public static ForgeConfigSpec.DoubleValue BIFROST_DAMAGE;
    public static ForgeConfigSpec.DoubleValue WRATH_DAMAGE;
    public static ForgeConfigSpec.DoubleValue EDGE;
    public static ForgeConfigSpec.DoubleValue BREAK_OFF;
    public static ForgeConfigSpec.DoubleValue OPEN;
    public static ForgeConfigSpec.DoubleValue WRATH_AT;
    public static ForgeConfigSpec.DoubleValue SHORTEST_PAUSE;
    public static ForgeConfigSpec.DoubleValue LONGEST_PAUSE;
    public static ForgeConfigSpec.DoubleValue WRATH_PAUSE;
    public static ForgeConfigSpec.DoubleValue STORM_PAUSE;
    public static ForgeConfigSpec.DoubleValue POISON_SLAM_PAUSE;
    public static ForgeConfigSpec.DoubleValue BIFROST_PAUSE;
    public static ForgeConfigSpec.DoubleValue LEAVES_AFTER;
    public static ForgeConfigSpec.DoubleValue BATTLE_CRIES;

    private HrolfSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Hrolf", 1000.0D, 24.0D, 10.0D, 0.9D, 2000);
        SMOKE_FALL_DAMAGE = BossStats.number(builder, "Hrolf Falling Blow Damage", "Damage where his two maces come down out of the smoke. No shield stops it.", 44.0D);
        FIST_DAMAGE = BossStats.number(builder, "Hrolf Fist Damage", "Damage of his leaping punch. A shield that is only held up breaks.", 38.0D);
        FIRST_CUT_DAMAGE = BossStats.number(builder, "Hrolf First Cut Damage", "Damage of the first cut with Skofnung, out of the leap. A shield that is only held up breaks.", 40.0D);
        SECOND_CUT_DAMAGE = BossStats.number(builder, "Hrolf Second Cut Damage", "Damage of the cut back with Skofnung. A shield that is only held up breaks.", 36.0D);
        WHIRL_DAMAGE = BossStats.number(builder, "Hrolf Whirl Damage", "Damage of each of the first two blows of his whirling maul. A shield that is only held up breaks.", 30.0D);
        LAST_WHIRL_DAMAGE = BossStats.number(builder, "Hrolf Last Whirl Damage", "Damage of the third blow, from above. A shield that is only held up breaks.", 44.0D);
        POISON_SLAM_DAMAGE = BossStats.number(builder, "Hrolf Poison Slam Damage", "Damage of his poison slam right beside him. No shield stops it.", 42.0D);
        POISON = BossStats.number(builder, "Hrolf Poison Seconds", "For so many seconds his poison slam poisons whoever it hits.", 6.0D);
        POOL_DAMAGE = BossStats.number(builder, "Hrolf Pool Damage", "Damage of the pool of poison around him, every half second, to whoever stands in it.", 2.0D);
        POOL_SLOWNESS = builder.comment("Level of the slowness in that pool: 0 for none, and 15 percent for each level").defineInRange("Hrolf Pool Slowness", 2, 0, 6);
        POOL_STAYS = BossStats.number(builder, "Hrolf Pool Seconds", "For so many seconds the pool stays after the slam.", 4.5D);
        CLAP_DAMAGE = BossStats.number(builder, "Hrolf Mace Clap Damage", "Damage of his two maces that he claps together. No shield stops it, but a blow can break it off before.", 46.0D);
        STUN = BossStats.number(builder, "Hrolf Stun Seconds", "For so many seconds the mace clap and the lightning of his storm nail their victim to the spot.", 1.5D);
        STORM_DAMAGE = BossStats.number(builder, "Hrolf Storm Damage", "Damage of the lightning in each circle of his storm. No shield stops it.", 34.0D);
        STORM_REPEAT = part(builder, "Hrolf Storm Repeat Damage", "Part of that damage for a strike on somebody who still cannot move because of the last one.", 0.33D);
        FIRE_DAMAGE = BossStats.number(builder, "Hrolf Fire Damage", "Damage of each of his two balls of fire. A shield stops them.", 26.0D);
        FIRE_BURNS = BossStats.number(builder, "Hrolf Fire Burns", "For so many seconds they set their victim on fire.", 4.0D);
        BIFROST_DAMAGE = BossStats.number(builder, "Hrolf Bifrost Damage", "Damage right below him when the light of the Bifrost breaks out of him. No shield stops it, but a blow can break it off before.", 42.0D);
        WRATH_DAMAGE = BossStats.number(builder, "Hrolf Wrath Damage", "Damage when he bursts open in his wrath, once at half of his health. No shield stops it.", 26.0D);
        EDGE = part(builder, "Hrolf Edge Damage", "Part of the damage that is left at the edge of his falling blow, his poison slam and the light of the Bifrost.", 0.5D);
        BREAK_OFF = BossStats.number(builder, "Hrolf Break Off Damage", "So hard a blow from close by has to be to break off his mace clap, before his armor. A blow by somebody with a shield in hand always does.", 8.0D);
        OPEN = BossStats.number(builder, "Hrolf Open Weakness", "How many times the usual damage he takes while he lies there because somebody has broken off his attack.", 1.5D);
        WRATH_AT = part(builder, "Hrolf Wrath At", "When only this part of his health is left, his wrath comes, and he fights on as another one. With 0 it never comes.", 0.5D);
        SHORTEST_PAUSE = BossStats.number(builder, "Hrolf Shortest Pause", "The shortest pause between two of his attacks, in seconds.", 0.8D);
        LONGEST_PAUSE = BossStats.number(builder, "Hrolf Longest Pause", "And the longest one.", 1.6D);
        WRATH_PAUSE = part(builder, "Hrolf Wrath Pause", "After his wrath these pauses are only so long: a part of the whole.", 0.5D);
        STORM_PAUSE = BossStats.number(builder, "Hrolf Storm Pause", "His storm comes at most once in so many seconds.", 30.0D);
        POISON_SLAM_PAUSE = BossStats.number(builder, "Hrolf Poison Slam Pause", "His poison slam comes at most once in so many seconds.", 25.0D);
        BIFROST_PAUSE = BossStats.number(builder, "Hrolf Bifrost Pause", "The light of the Bifrost comes at most once in so many seconds.", 40.0D);
        LEAVES_AFTER = BossStats.number(builder, "Hrolf Leaves After", "When nobody he could fight has been near for so many seconds, a Hrolf from a grave goes back into it, and the grave gives the hilt back.", 30.0D);
        BATTLE_CRIES = part(builder, "Hrolf Battle Cries", "How often he shouts words before one of his great attacks. 1 is every time, 0 is never.", 0.5D);
    }

    /** A part of the whole, from 0 to 1. */
    private static ForgeConfigSpec.DoubleValue part(ForgeConfigSpec.Builder builder, String name, String comment, double value) {
        return builder.comment(comment).defineInRange(name, value, 0.0D, 1.0D);
    }
}
