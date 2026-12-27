package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Random;

/** The colours of the fire in the Blades of Chaos: of flames, and of runes and metal that glow. */
@OnlyIn(Dist.CLIENT)
public final class FireColors {
    /** Flames from the hottest to the coldest; only these, without anything in between. */
    public static final int[] FLAME = {0xFFF2A8, 0xFFC945, 0xFF8C1A, 0xE8520D, 0x9E260A, 0x4D1A0F};
    private static final float[] EMBER_AT = {0.0F, 0.18F, 0.38F, 0.60F, 0.80F, 1.0F};
    private static final int[] EMBER = {0x140A08, 0x4A1006, 0xA52A08, 0xE8580E, 0xFF9420, 0xFFC65A};
    /** The number of a rune is 8 times its distance from the mouth of the beast on the guard, plus a counter. The eye has these and higher ones. */
    private static final int EYE = 30;

    /** What streams through the air: fire, frost or wind. */
    public static final Palette FIRE = new Palette(new int[]{0xFFF2A8, 0xFFC945, 0xFF8C1A, 0xE8520D, 0x9E260A}, new double[]{0.86D, 0.66D, 0.44D, 0.24D}, 1.0D);
    public static final Palette FROST = new Palette(new int[]{0xFFFFFF, 0xD6F3FA, 0x96D8EC, 0x5CA8CF, 0x3378B8}, new double[]{0.80D, 0.56D, 0.36D, 0.20D}, 0.55D);
    public static final Palette WIND = new Palette(new int[]{0xFFFFFF, 0xF0F6FA, 0xCCD9E0, 0xA8B8C4}, new double[]{0.62D, 0.34D, 0.20D}, 0.55D);
    public static final Palette LIGHTNING = new Palette(new int[]{0xEDFCFF, 0xB8F1FF, 0x6ED4FA, 0x3FA9E8, 0x2B6FC0}, new double[]{0.80D, 0.56D, 0.36D, 0.20D}, 0.55D);

    /**
     * Only these colours, without anything in between.
     *
     * @param from   from which strength on each colour is taken; the last one is for everything below
     * @param ragged how much its edges are torn
     */
    public record Palette(int[] colors, double[] from, double ragged) {
        public int pick(double strength) {
            int i = 0;
            while (i < this.from.length && strength <= this.from[i]) {
                i++;
            }
            return this.colors[i];
        }
    }

    private FireColors() {
    }

    /** @param age from 0 for the hottest to 1 */
    public static int flame(double age) {
        return FLAME[Mth.clamp((int) (age * FLAME.length), 0, FLAME.length - 1)];
    }

    /** Something that glows, from black (0) over red to yellow (1). */
    public static int ember(double heat) {
        float part = (float) Mth.clamp(heat, 0.0D, 1.0D);
        int step = 0;
        while (step < EMBER.length - 2 && part > EMBER_AT[step + 1]) {
            step++;
        }
        float between = (part - EMBER_AT[step]) / (EMBER_AT[step + 1] - EMBER_AT[step]);
        int a = EMBER[step];
        int b = EMBER[step + 1];
        int red = (int) Mth.lerp(between, a >> 16 & 255, b >> 16 & 255);
        int green = (int) Mth.lerp(between, a >> 8 & 255, b >> 8 & 255);
        int blue = (int) Mth.lerp(between, a & 255, b & 255);
        return red << 16 | green << 8 | blue;
    }

    /** One line of fire that flows out of the mouth of the beast. A brighter wave runs through it with every blow. */
    static int rune(int number, Glow glow) {
        int distance = number / 8;
        int along = number - distance * 8;
        double heat;
        if (distance < EYE) {
            double e = distance - glow.wave;
            heat = 0.26D + 0.62D * noise(distance * 0.42D - glow.flow, along * 0.6D + 1.7D) + glow.heat * 0.26D - distance * 0.007D
                    + 0.07D * (noise(number * 3.1D, glow.seconds * 9.0D) - 0.5D) + glow.waveHeight * (Math.exp(-e * e / 3.5D) * 0.5D + (e < 0.0D ? Math.exp(e / 6.0D) * 0.26D : 0.0D));
        } else {
            heat = 0.60D + 0.22D * noise(glow.seconds * 1.4D, 5.0D) + glow.heat * 0.25D + glow.waveHeight * Math.exp(-glow.wave / 6.0D) * 0.35D;
        }
        return ember(heat);
    }

    /** The metal of the edge glows from the guard to the tip, the farther the hotter it is; -1 as long as this pixel does not. */
    static int edge(int number, Glow glow) {
        double beyond = glow.heat * 112.0D - number;
        return beyond < 0.0D ? -1 : ember(0.24D + beyond * 0.0085D + 0.16D * (noise(number * 0.7D, glow.seconds * 2.0D) - 0.5D));
    }

    /**
     * @param heat       how charged the blades are, from 0 to 1
     * @param flow       how far the fire in the runes has flowed
     * @param wave       how far the wave of the last blow has got, seen from the mouth of the beast
     * @param waveHeight how strong it still is
     */
    record Glow(double heat, double seconds, double flow, double wave, double waveHeight) {
        static final Glow RESTING = new Glow(0.0D, 0.0D, 0.0D, -9.0D, 0.0D);
    }

    // ---------------------------------------------------------------- noise

    private static final int TABLE = 4096;
    private static final float[] RANDOM = new float[TABLE];

    static {
        Random random = new Random(7L);
        for (int i = 0; i < TABLE; i++) {
            RANDOM[i] = random.nextFloat();
        }
    }

    private static double random(int x, int y) {
        int number = x * 374761393 + y * 668265263;
        number = (number ^ number >>> 13) * 1274126177;
        return RANDOM[(number ^ number >>> 16) & TABLE - 1];
    }

    /** Between 0 and 1, changing gently from place to place. */
    public static double noise(double x, double y) {
        int cellX = Mth.floor(x);
        int cellY = Mth.floor(y);
        double u = Curves.smooth(x - cellX);
        double v = Curves.smooth(y - cellY);
        return Mth.lerp(v, Mth.lerp(u, random(cellX, cellY), random(cellX + 1, cellY)), Mth.lerp(u, random(cellX, cellY + 1), random(cellX + 1, cellY + 1)));
    }
}
