package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.miniboss.dreki.DrekiSettings;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientSettings;
import com.deriys.divinerelics.miniboss.hateful.HatefulSettings;
import com.deriys.divinerelics.miniboss.traveller.TravellerSettings;
import net.minecraftforge.common.ForgeConfigSpec;

/** The settings of all mini bosses. Each has a class of its own for them. */
public final class MiniBossSettings {
    /** How often a mini boss begins a streak when it could. */
    public static ForgeConfigSpec.DoubleValue STREAKS;
    /** For how many seconds a parry and a blow of a runic attack keep it down. */
    public static ForgeConfigSpec.DoubleValue PARRY_STAGGER;
    public static ForgeConfigSpec.DoubleValue RUNIC_STAGGER;

    private MiniBossSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STREAKS = builder.comment("How often a mini boss lets several attacks that fit together follow one another when it could: 0 is never, 1 always").defineInRange("Mini Boss Streaks", 0.5D, 0.0D, 1.0D);
        PARRY_STAGGER = builder.comment("For so many seconds a mini boss lies there when somebody parries it with the Guardian Shield, besides the time in which it goes down and gets up. A parry always ends its streak; with 0 it does no more than that")
                .defineInRange("Mini Boss Parry Stagger", 0.8D, 0.0D, 10.0D);
        RUNIC_STAGGER = builder.comment("The same for a runic attack that hits it. Every further blow of the same attack keeps it down for so long again, but not for more than five seconds in all. With 0 runic attacks do not stagger it")
                .defineInRange("Mini Boss Runic Stagger", 1.0D, 0.0D, 10.0D);
        HatefulSettings.define(builder);
        TravellerSettings.define(builder);
        FrostAncientSettings.define(builder);
        DrekiSettings.define(builder);
    }
}
