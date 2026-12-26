package com.deriys.divinerelics.entities.client.render;

/**
 * How brightly the runes of the Leviathan Axe burn: lighter and darker blues flow from the hub outwards along the branches.
 * Every pixel of the runes is a piece of its own; its tint index is 8 x its distance from the hub, counted along the branches,
 * + a counter. The two stones in the handle have the last two numbers. Like the runes of {@link RuneGlow}, the pictures are
 * painted in the brightest colour.
 */
public final class LeviathanRuneGlow {
    /** The distance of the outermost rune from the hub, in pixels. */
    static final int REACH = 18;
    static final int FIRST_STONE = 32 * 8;
    public static final int TINT_INDICES = FIRST_STONE + 2;
    private static final float[] STOPS = {0.0F, 0.25F, 0.5F, 0.7F, 0.86F, 1.0F};
    private static final int[] BLUE = {0x0B0D13, 0x0A2A80, 0x0C52DC, 0x1F8CFF, 0x3BA6FF, 0x62C4FF};

    private LeviathanRuneGlow() {
    }

    /** The tint of one piece. Power is 0 for an axe nobody uses and 1 for one that is held or thrown. */
    public static int tint(int tintIndex, float power, double seconds) {
        if (tintIndex >= FIRST_STONE) {
            return Math.round(stoneBrightness(tintIndex, power, seconds) * 255.0F) * 0x010101;
        }
        return RuneGlow.toTint(brightness(tintIndex, power, seconds), STOPS, BLUE);
    }

    /** 0 is a dark engraving, 1 the brightest blue. */
    static float brightness(int tintIndex, float power, double seconds) {
        float distance = (float) (tintIndex >> 3) / REACH;
        // Bands of light that move outwards and a slight flicker of every pixel, both from noise: nothing repeats.
        float flow = RuneGlow.smooth(RuneGlow.noise(-1, seconds * 1.1 - distance * 4.5));
        float own = RuneGlow.noise(tintIndex, seconds / 1.1);
        return RuneGlow.lit(power, distance) * (0.37F + 0.53F * flow + 0.1F * own);
    }

    /** The stones keep their colour while nobody holds the axe and only become brighter in the hand. */
    static float stoneBrightness(int tintIndex, float power, double seconds) {
        return 0.62F + RuneGlow.lit(power, 0.0F) * (0.28F + 0.1F * RuneGlow.noise(tintIndex, seconds / 2.0));
    }
}
