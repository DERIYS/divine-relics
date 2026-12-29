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

    private MiniBossSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STREAKS = builder.comment("How often a mini boss lets several attacks that fit together follow one another when it could: 0 is never, 1 always").defineInRange("Mini Boss Streaks", 0.5D, 0.0D, 1.0D);
        HatefulSettings.define(builder);
        TravellerSettings.define(builder);
        FrostAncientSettings.define(builder);
        DrekiSettings.define(builder);
    }
}
