package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.miniboss.dreki.DrekiSettings;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientSettings;
import com.deriys.divinerelics.miniboss.hateful.HatefulSettings;
import com.deriys.divinerelics.miniboss.traveller.TravellerSettings;
import net.minecraftforge.common.ForgeConfigSpec;

/** The settings of all mini bosses. Each has a class of its own for them. */
public final class MiniBossSettings {
    private MiniBossSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        HatefulSettings.define(builder);
        TravellerSettings.define(builder);
        FrostAncientSettings.define(builder);
        DrekiSettings.define(builder);
    }
}
