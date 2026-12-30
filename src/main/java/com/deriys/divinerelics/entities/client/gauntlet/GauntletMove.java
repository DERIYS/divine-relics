package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import net.minecraft.world.phys.Vec3;

/**
 * How the wearer moves, in ticks: the hand draws the light through the air when the gauntlet is switched on, and the body slips aside when a blow is dodged. Everything is for a gauntlet on
 * the right arm. Directions are seen by the wearer: to the left, up, ahead.
 */
final class GauntletMove {
    static final double LENGTH = 14.0D;
    /** Then the light breaks out. */
    static final double LIT = 4.6D;
    /** In between the hand draws the light. */
    static final double DRAWS = 3.0D;
    static final double HAS_DRAWN = 7.4D;
    /** So long the body of somebody who dodges needs to stand upright again. */
    static final double SLIPS = 11.0D;
    /** So long it is on its way, but only in the picture. */
    static final double SLIDES = 4.0D;
    static final double LEANS = 13.0D;
    private static final double TWISTS = 20.0D;
    private static final double TRAILS = 16.0D;

    /** Behind the tick: how far the chest turns to the left and leans forward, and how far the chin goes up. */
    private static final float[][] CHEST = tables(new double[][]{{0.0D, 0.0D, 0.0D, 0.0D}, {3.0D, 17.0D, 5.0D, -4.0D}, {7.0D, -15.0D, -3.0D, 3.0D}, {14.0D, 0.0D, 0.0D, 0.0D}});
    /** Where the arm with the gauntlet points: to the left and up. */
    private static final float[][] ARM = tables(new double[][]{{0.0D, -6.0D, -84.0D}, {3.0D, 56.0D, -14.0D}, {5.0D, 8.0D, 4.0D}, {7.2D, -58.0D, 10.0D}, {14.0D, -6.0D, -84.0D}});
    /** The direction in which the back of its hand looks. */
    private static final float[][] BACK = tables(new double[][]{{0.0D, -1.0D, 0.0D, 0.0D}, {3.0D, -0.25D, 0.35D, 0.9D}, {5.0D, -0.5D, 0.75D, 0.35D}, {7.2D, 0.15D, 0.95D, -0.15D}, {14.0D, -1.0D, 0.0D, 0.0D}});
    /** Where the other arm points: to the left and up. */
    private static final float[][] OTHER_ARM = tables(new double[][]{{0.0D, 4.0D, -86.0D}, {3.0D, 26.0D, -62.0D}, {7.0D, 34.0D, -66.0D}, {14.0D, 4.0D, -86.0D}});
    /** The same in the own view: where the fist is, where the arm points, and where the back of the hand looks. */
    private static final float[][] OWN_FIST = tables(new double[][]{{0.0D, -0.7146D, -0.5084D, 1.0873D}, {3.0D, 0.2D, -0.27D, 0.74D}, {5.0D, -0.15D, -0.17D, 0.82D}, {7.2D, -0.6D, -0.24D, 0.8D},
            {14.0D, -0.7146D, -0.5084D, 1.0873D}});
    private static final float[][] OWN_ARM = tables(new double[][]{{0.0D, -0.3336D, 0.4698D, 0.8173D}, {3.0D, 0.86D, 0.38D, 0.28D}, {5.0D, 0.3D, 0.66D, 0.69D}, {7.2D, -0.34D, 0.56D, 0.74D},
            {14.0D, -0.3336D, 0.4698D, 0.8173D}});
    private static final float[][] OWN_BACK = tables(new double[][]{{0.0D, -0.3679D, 0.7333D, -0.5717D}, {3.0D, -0.2D, 0.5D, -0.84D}, {5.0D, 0.2D, 0.62D, -0.75D}, {7.2D, 0.42D, 0.66D, -0.6D},
            {14.0D, -0.3679D, 0.7333D, -0.5717D}});

    private GauntletMove() {
    }

    private static float[][] tables(double[][] keys) {
        return Curves.tracks(keys, (int) LENGTH * Curves.STEPS + 1, 0.42D);
    }

    /** An arm that points somewhere, with the back of its hand towards {@code back}. */
    private static Turn arm(Vec3 pointing, Vec3 back) {
        Vec3 y = pointing.normalize().scale(-1.0D);
        Vec3 x = back.subtract(y.scale(back.dot(y))).normalize().scale(-1.0D);
        return Turn.ofAxes(x, y, x.cross(y));
    }

    // ---------------------------------------------------------------- switching on

    /** How much of the pose is ours: all of it soon after the click, nothing any more at the end. */
    static double share(double tick) {
        return Curves.smooth(tick / 1.5D) * Curves.smooth((LENGTH - tick) / 4.5D);
    }

    /** Compared with how the game holds the chest: it turns to the left and leans forward. */
    static Turn chest(double tick) {
        double share = share(tick);
        return Turn.y(Curves.at(CHEST[0], tick) * share).times(Turn.x(Curves.at(CHEST[1], tick) * share));
    }

    static Turn chin(double tick) {
        return Turn.x(-Curves.at(CHEST[2], tick) * share(tick));
    }

    static Turn arm(double tick) {
        return arm(Turn.direction(Curves.at(ARM[0], tick), Curves.at(ARM[1], tick)), Curves.at(BACK, tick));
    }

    static Turn otherArm(double tick) {
        return arm(Turn.direction(Curves.at(OTHER_ARM[0], tick), Curves.at(OTHER_ARM[1], tick)), new Vec3(-1.0D, 0.0D, 0.0D));
    }

    /** The same through the own eyes: where the fist is, and how the arm is turned. */
    static Vec3 ownFist(double tick) {
        return Curves.at(OWN_FIST, tick);
    }

    static Turn ownArm(double tick) {
        return arm(Curves.at(OWN_ARM, tick), Curves.at(OWN_BACK, tick));
    }

    // ---------------------------------------------------------------- a dodge

    /** How much of the way the wearer has gone: off at once, then running out. */
    static double slides(double ticks) {
        return ticks <= 0.0D ? 0.0D : ticks >= SLIDES ? 1.0D : 1.0D - Math.pow(1.0D - ticks / SLIDES, 2.6D);
    }

    /** How far the body has slipped aside, from 0 to 1. */
    static double slips(double ticks) {
        return ticks <= 0.0D || ticks >= SLIPS ? 0.0D : Curves.smooth(ticks / 1.1D) * (1.0D - Curves.smooth((ticks - 2.2D) / 7.0D));
    }

    /** The whole body leans to where it goes, so the head leads and the feet follow. */
    static Turn leans(double ticks, Vec3 to) {
        return tilted(to, LEANS * slips(ticks));
    }

    /** On top of that the chest turns out of the way of the blow. */
    static Turn twists(double ticks, Vec3 to) {
        return Turn.y((to.x < 0.0D ? 1.0D : -1.0D) * TWISTS * slips(ticks));
    }

    /** The arms stay calm and trail behind. */
    static Turn trails(double ticks, Vec3 to) {
        return tilted(to, -TRAILS * Curves.smooth(ticks / 1.6D) * (1.0D - Curves.smooth((ticks - 3.0D) / 8.0D)));
    }

    /** @param leads whether it is the leg on the side where it goes */
    static Turn leg(double ticks, Vec3 to, boolean leads) {
        return tilted(to, (leads ? -9.0D : 9.0D) * slips(ticks));
    }

    /** Tilts what stands upright towards {@code to}. */
    private static Turn tilted(Vec3 to, double degrees) {
        double angle = Math.toRadians(degrees);
        Vec3 level = to.multiply(1.0D, 0.0D, 1.0D).normalize();
        return level == Vec3.ZERO ? Turn.NONE : Turn.between(new Vec3(0.0D, 1.0D, 0.0D), new Vec3(level.x * Math.sin(angle), Math.cos(angle), level.z * Math.sin(angle)));
    }
}
