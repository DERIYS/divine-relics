package com.deriys.divinerelics.entities.ai.foes;

import net.minecraftforge.common.ForgeConfigSpec;

/** How Thor, the mini bosses, Sigrun and King Hrolf choose between several enemies. With only one of them none of this matters. */
public final class FoesSettings {
    public static ForgeConfigSpec.DoubleValue NEAR;
    public static ForgeConfigSpec.DoubleValue ANGER;
    public static ForgeConfigSpec.DoubleValue MEMORY;
    public static ForgeConfigSpec.DoubleValue LEFT_ALONE;
    public static ForgeConfigSpec.DoubleValue CROWD;

    private FoesSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        NEAR = builder.comment("A boss that fights several enemies goes for one of them by chance, before every attack anew. Somebody so many blocks away is half as likely as somebody right beside it, and farther away even less. The smaller this is, the more it goes for whoever is nearest")
                .defineInRange("Boss Goes For Near Enemies", 5.0D, 0.5D, 100.0D);
        ANGER = builder.comment("How much more likely it goes for whoever has hurt it lately: with 1 twice as likely for somebody who did all of it, with 0 it does not care")
                .defineInRange("Boss Goes For Whoever Hurts It", 1.0D, 0.0D, 20.0D);
        MEMORY = builder.comment("After so many seconds it has forgotten half of what somebody did to it").defineInRange("Boss Forgets Wounds After", 6.0D, 0.5D, 600.0D);
        LEFT_ALONE = builder.comment("Whoever it has left alone for so many seconds becomes twice as likely").defineInRange("Boss Comes Back To Others After", 8.0D, 0.5D, 600.0D);
        CROWD = builder.comment("How much more it likes attacks that reach several enemies at once: for each one besides the first so many times their usual likelihood on top. With 2 an attack that reaches two is three times as likely, with 0 it does not care")
                .defineInRange("Boss Likes To Hit Several", 2.0D, 0.0D, 50.0D);
    }
}
