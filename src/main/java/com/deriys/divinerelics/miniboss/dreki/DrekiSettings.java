package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;

/** The balance of the Dreki. */
public final class DrekiSettings {
    public static BossStats STATS;
    public static DoubleValue SOFT_ARMOR;
    public static DoubleValue SOFT_DAMAGE;
    public static DoubleValue CHARGED_FROM;
    public static DoubleValue SNAP_DAMAGE;
    public static DoubleValue BITE_DAMAGE;
    public static DoubleValue TAIL_DAMAGE;
    public static DoubleValue TAIL_SHOCK_DAMAGE;
    public static DoubleValue TAIL_SHOCK_SECONDS;
    public static DoubleValue GRAB_BITE_DAMAGE;
    public static DoubleValue GRAB_SLAM_DAMAGE;
    public static DoubleValue DISCHARGE_DAMAGE;
    public static DoubleValue DISCHARGE_FLASH_DAMAGE;
    public static DoubleValue DISCHARGE_RADIUS;
    public static DoubleValue DISCHARGE_WATER_RADIUS;
    public static DoubleValue SPARK_DAMAGE;
    public static DoubleValue SPARK_RADIUS;
    public static DoubleValue NET_DAMAGE;
    public static DoubleValue NET_RADIUS;
    public static DoubleValue NET_SECONDS;

    private DrekiSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Dreki", 320.0D, 24.0D, 12.0D, 0.6D, 500);
        SOFT_ARMOR = BossStats.number(builder, "Dreki Soft Armor", "Its armor at throat and belly, and everywhere while it lies staggered.", 18.0D);
        SOFT_DAMAGE = BossStats.number(builder, "Dreki Soft Damage", "So many times the damage of a blow gets into these soft parts, or strong weapons would hardly notice the thinner armor.", 1.25D);
        CHARGED_FROM = BossStats.number(builder, "Dreki Charged From", "From this part of its health on it is full of lightning. 0.5 is half of it.", 0.5D);
        SNAP_DAMAGE = BossStats.number(builder, "Dreki Side Bite Damage", "Damage of its quick bite to the side. A shield stops it.", 7.0D);
        BITE_DAMAGE = BossStats.number(builder, "Dreki Big Bite Damage", "Damage of its big bite. A shield stops it but is forced down.", 15.0D);
        TAIL_DAMAGE = BossStats.number(builder, "Dreki Tail Damage", "Damage of its tail.", 12.0D);
        TAIL_SHOCK_DAMAGE = BossStats.number(builder, "Dreki Charged Tail Extra Damage", "So much more its tail does when it is charged.", 3.0D);
        TAIL_SHOCK_SECONDS = BossStats.number(builder, "Dreki Charged Tail Paralysis", "For so many seconds nobody can walk whom its charged tail has struck.", 0.6D);
        GRAB_BITE_DAMAGE = BossStats.number(builder, "Dreki Grab Bite Damage", "Damage of each of the three bites with which it seizes and shakes somebody. No shield stops it.", 3.0D);
        GRAB_SLAM_DAMAGE = BossStats.number(builder, "Dreki Grab Slam Damage", "Damage when it slams whoever it has seized into the ground.", 14.0D);
        DISCHARGE_DAMAGE = BossStats.number(builder, "Dreki Discharge Damage", "Damage of the lightning it lets into the ground. No shield stops it.", 20.0D);
        DISCHARGE_FLASH_DAMAGE = BossStats.number(builder, "Dreki Discharge Flash Damage", "Damage of the three smaller flashes right after it, for whoever only comes near then.", 4.0D);
        DISCHARGE_RADIUS = BossStats.number(builder, "Dreki Discharge Radius", "How far that lightning reaches, in blocks.", 4.5D);
        DISCHARGE_WATER_RADIUS = BossStats.number(builder, "Dreki Discharge Radius In Water", "How far it reaches everybody in the water when the Dreki is in the water itself.", 9.0D);
        SPARK_DAMAGE = BossStats.number(builder, "Dreki Ball Damage", "Damage of its ball of lightning. No shield stops it.", 9.0D);
        SPARK_RADIUS = BossStats.number(builder, "Dreki Ball Radius", "How far around the ball bursts, in blocks.", 1.5D);
        NET_DAMAGE = BossStats.number(builder, "Dreki Net Damage", "Damage every half second of the net of lightning that a charged Dreki's ball leaves on the ground.", 2.0D);
        NET_RADIUS = BossStats.number(builder, "Dreki Net Radius", "How far around that net lies, in blocks.", 2.5D);
        NET_SECONDS = BossStats.number(builder, "Dreki Net Seconds", "How long it lies there.", 3.0D);
    }
}
