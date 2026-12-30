package com.deriys.divinerelics.entities.client.render;

/**
 * How brightly the runes of Mjolnir burn. The item model splits them into small pieces; the tint index of a piece is
 * 16 x its distance from the medallion (0 to 7) + a counter, and its picture is painted in the brightest blue, so that
 * a tint can only darken it. The Leviathan Axe has a glow of its own, {@link LeviathanRuneGlow}, built from the same pieces.
 */
public final class RuneGlow {
    /** 8 distances with up to 16 pieces each. */
    public static final int TINT_INDICES = 8 * 16;
    public static final float FADE_IN_TICKS = 20.0F;
    public static final float FADE_OUT_TICKS = 25.0F;
    /** How far the outermost runes lag behind the innermost ones while fading, as a share of the fade. */
    private static final float SPREAD = 0.8F;
    private static final float[] STOPS = {0.0F, 0.3F, 0.55F, 0.72F, 0.88F, 1.0F};
    private static final int[] BLUE = {0x0A0A0B, 0x0A2450, 0x1450A8, 0x2B8FE0, 0x4CC3F8, 0x9CEBFF};

    private RuneGlow() {
    }

    /** The tint of one piece. Power is 0 for a hammer nobody uses and 1 for one that is held or thrown. */
    public static int tint(int tintIndex, float power, double seconds) {
        return toTint(brightness(tintIndex, power, seconds), STOPS, BLUE);
    }

    /** 0 is a dark engraving, 1 the brightest blue. */
    static float brightness(int tintIndex, float power, double seconds) {
        float distance = (tintIndex >> 4) / 7.0F;
        float lit = lit(power, distance);
        // Two layers of noise instead of a cycle, so there is no repetition to notice: a slow one that drifts outwards
        // through all the runes, and one of its own for every piece.
        float drift = noise(-1, seconds / 2.6 - distance * 1.4);
        float own = noise(tintIndex, seconds / 1.6);
        return lit * (0.66F + 0.2F * drift + 0.14F * own);
    }

    /** How far the runes at this distance (0 to 1) have lit up; the light spreads from the middle of the weapon outwards. */
    static float lit(float power, float distance) {
        return smooth(clamp(power * (1.0F + SPREAD) - distance * SPREAD));
    }

    /** What is left of the glow so many ticks after the weapon was dropped. */
    static float powerAfterRelease(float ticks) {
        return clamp(1.0F - ticks / FADE_OUT_TICKS);
    }

    /** The colour for a brightness, as a tint for a picture that is painted in the last, brightest colour. */
    public static int toTint(float brightness, float[] stops, int[] colors) {
        int i = 0;
        while (i < stops.length - 2 && brightness > stops[i + 1]) {
            i++;
        }
        int brightest = colors[colors.length - 1];
        float part = clamp((brightness - stops[i]) / (stops[i + 1] - stops[i]));
        int tint = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float from = colors[i] >> shift & 255;
            float to = colors[i + 1] >> shift & 255;
            tint |= Math.min(255, Math.round((from + (to - from) * part) * 255.0F / (brightest >> shift & 255))) << shift;
        }
        return tint;
    }

    /** Smooth random values between 0 and 1, about one hill or dip per unit of time. */
    public static float noise(int seed, double time) {
        long step = (long) Math.floor(time);
        float part = smooth((float) (time - step));
        float from = random(seed, step);
        return from + (random(seed, step + 1) - from) * part;
    }

    /** Between 0 and 1, always the same for the same two numbers. */
    static float random(int seed, long step) {
        long h = seed * 0x9E3779B97F4A7C15L + step * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        return (h >>> 40) / (float) (1 << 24);
    }

    static float smooth(float x) {
        return x * x * (3.0F - 2.0F * x);
    }

    static float clamp(float x) {
        return Math.max(0.0F, Math.min(1.0F, x));
    }
}
