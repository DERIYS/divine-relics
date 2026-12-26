package com.deriys.divinerelics.entities.client.render;

/**
 * How the loose end of the cloth on the Draupnir Spear moves. It is made of upright strips side by side, and every strip
 * is a solid piece that only moves up, down and sideways.
 */
final class SpearCloth {
    static final int STRIPS = 8;

    private SpearCloth() {
    }

    /**
     * How far strip {@code strip} (0 is next to the shaft) is moved after so many seconds, in model units: {up, sideways}.
     * A strong wind: the cloth stands out almost straight, and quick, short waves run to its end, which flutters. Their
     * speed, their strength and the direction of the wind change irregularly, so there is no repetition to notice.
     */
    static float[] offset(int strip, double seconds) {
        double strength = 0.65D + 0.35D * noise(21, seconds * 0.8D);
        double progress = 1.05D * seconds + 0.5D * noise(22, seconds * 0.4D);
        double flutterProgress = 1.75D * seconds + 0.4D * noise(23, seconds * 0.5D);
        double lift = noise(24, seconds * 0.55D);
        double turn = noise(25, seconds * 0.45D) - 0.5D;

        double distance = (strip + 0.4D) / STRIPS;
        double wave = 2.0D * Math.PI * (progress - 1.05D * distance);
        double flutter = 2.0D * Math.PI * (flutterProgress - 1.3D * distance);
        double height = strength * Math.pow(distance, 0.8D);
        double up = height * (0.85D * Math.sin(wave) + 0.3D * distance * Math.sin(flutter)) + (1.6D * lift - 1.5D) * Math.pow(distance, 1.4D);
        double side = height * (0.33D * Math.sin(wave + 1.7D) + 0.1D * Math.sin(flutter)) + 1.1D * turn * distance;
        return new float[]{(float) up, (float) side};
    }

    /** Smooth random values between 0 and 1, about one hill or dip per unit of time. */
    private static double noise(int seed, double time) {
        long step = (long) Math.floor(time);
        double part = time - step;
        part = part * part * (3.0D - 2.0D * part);
        double from = random(seed, step);
        return from + (random(seed, step + 1L) - from) * part;
    }

    private static double random(int seed, long step) {
        long h = seed * 0x9E3779B97F4A7C15L + step * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        return (h >>> 40) / (double) (1 << 24);
    }
}
