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
    /** For how many seconds after it has got up the same does not bring it down again, and for how many nothing does. */
    private static ForgeConfigSpec.DoubleValue PARRY_PAUSE;
    private static ForgeConfigSpec.DoubleValue RUNIC_PAUSE;
    private static ForgeConfigSpec.DoubleValue BLOW_PAUSE;
    public static ForgeConfigSpec.DoubleValue STAGGER_REST;
    /** After how many seconds without anybody a boss goes back to its place. */
    public static ForgeConfigSpec.DoubleValue GOES_BACK_AFTER;

    private MiniBossSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STREAKS = builder.comment("How often a mini boss lets several attacks that fit together follow one another when it could: 0 is never, 1 always").defineInRange("Mini Boss Streaks", 0.5D, 0.0D, 1.0D);
        PARRY_STAGGER = builder.comment("For so many seconds a mini boss lies there when somebody parries the last blow of what it does with the Guardian Shield, besides the time in which it goes down and gets up. With 0 it does not fall")
                .defineInRange("Mini Boss Parry Stagger", 0.8D, 0.0D, 10.0D);
        RUNIC_STAGGER = builder.comment("The same for a runic attack that hits it. Every further blow of the same attack keeps it down for so long again, up to five seconds after the first one. With 0 runic attacks do not stagger it")
                .defineInRange("Mini Boss Runic Stagger", 1.0D, 0.0D, 10.0D);
        PARRY_PAUSE = builder.comment("For so many seconds after a parry has brought a boss down, great or small, and it is up again, no other parry does. The parry itself always works")
                .defineInRange("Boss Parry Stagger Pause", 30.0D, 0.0D, 3600.0D);
        RUNIC_PAUSE = builder.comment("The same for runic attacks. They still do their damage")
                .defineInRange("Boss Runic Stagger Pause", 60.0D, 0.0D, 3600.0D);
        BLOW_PAUSE = builder.comment("The same for blows in the right moment: a weapon thrown at Sigrun in the air, breaking off an attack of King Hrolf, and freeing somebody from the jaws of the Dreki")
                .defineInRange("Boss Blow Stagger Pause", 60.0D, 0.0D, 3600.0D);
        STAGGER_REST = builder.comment("For so many seconds after a boss is up again none of these brings it down, whatever has done it before")
                .defineInRange("Boss Stagger Rest", 10.0D, 0.0D, 3600.0D);
        GOES_BACK_AFTER = builder.comment("When nobody a boss could fight has been near its place for so many seconds, it goes back there and is healed. Bosses from spawn eggs have no place and stay")
                .defineInRange("Boss Goes Back After", 30.0D, 1.0D, 3600.0D);
        HatefulSettings.define(builder);
        TravellerSettings.define(builder);
        FrostAncientSettings.define(builder);
        DrekiSettings.define(builder);
    }

    static int pauseTicks(BossPush push) {
        return BossMove.ticks(switch (push) {
            case PARRY -> PARRY_PAUSE.get();
            case RUNES -> RUNIC_PAUSE.get();
            case BLOW -> BLOW_PAUSE.get();
        });
    }

    static int restTicks() {
        return BossMove.ticks(STAGGER_REST.get());
    }
}
