package com.deriys.divinerelics.entities.client.spear;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * What arm, body and spear do in a hit and in the blow on the ground. Unlike a {@link Motion} it is not a whole pose but only a change of the game's own one, so whoever walks, sneaks,
 * rides or swims goes on doing so. Everything is meant for the right hand, seen by somebody who looks along +z, see {@link Turn}. The numbers come from the demo that the user approved.
 */
@OnlyIn(Dist.CLIENT)
final class SpearMove {
    /** A hit takes as long as the game's own swing, however long that is. In its table a swing always has this length. */
    static final double SWING = 12.0D;
    /** So many ticks after the click the lower end of the spear hits the ground. */
    static final int LANDS = 3;
    private static final double BLUR = 0.5D;

    /** The spear comes level, is drawn back a little and shoots ahead. */
    static final SpearMove THRUST = new SpearMove(SWING, 1.7D,
            new double[][]{{0.0D, 0.0D}, {1.9D, -11.0D}, {4.4D, 14.0D}, {6.4D, 12.0D}, {12.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D}, {1.9D, -2.0D}, {4.4D, 7.0D}, {6.4D, 6.0D}, {12.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D, -72.0D}, {1.9D, -10.0D, -94.0D}, {4.4D, 8.0D, -6.0D}, {6.2D, 7.0D, -9.0D}, {9.0D, 3.0D, -44.0D}, {12.0D, 0.0D, -72.0D}},
            new double[][]{{0.0D, 0.0D}, {2.2D, -10.0D}, {4.6D, 24.0D}, {6.6D, 20.0D}, {12.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D, 18.0D}, {1.9D, 4.0D, 5.0D}, {4.4D, 7.0D, 0.0D}, {6.2D, 7.0D, 0.0D}, {9.0D, 3.0D, 8.0D}, {12.0D, 0.0D, 18.0D}},
            new double[][]{{0.0D, 0.0D}, {1.9D, -0.16D}, {4.4D, 0.28D}, {6.2D, 0.25D}, {10.0D, 0.0D}, {12.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D}},
            new double[][]{{0.0D, 0.8725D, -0.77D, 0.72D}, {1.9D, 0.60D, -0.50D, 0.34D}, {4.3D, 0.30D, -0.30D, 1.42D}, {6.0D, 0.31D, -0.31D, 1.36D}, {9.0D, 0.62D, -0.52D, 0.92D}, {12.0D, 0.8725D, -0.77D, 0.72D}},
            new double[][]{{0.0D, 0.0D, 77.5D}, {1.9D, 11.0D, 13.0D}, {4.3D, 6.0D, 7.0D}, {6.0D, 6.0D, 7.0D}, {8.8D, 5.0D, 42.0D}, {12.0D, 0.0D, 77.5D}});

    /** The spear is lifted upright and its lower end is banged on the ground, like a staff, and never moves sideways meanwhile. Its times are ticks. */
    static final SpearMove GROUND_STRIKE = new SpearMove(14.0D, 1.4D,
            new double[][]{{0.0D, 0.0D}, {1.8D, -9.0D}, {3.0D, 9.0D}, {7.0D, 6.0D}, {13.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D}, {1.8D, -6.0D}, {3.0D, 8.0D}, {7.0D, 6.0D}, {13.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D, -72.0D}, {1.8D, -9.0D, 44.0D}, {3.0D, -7.0D, 4.0D}, {6.8D, -8.0D, 5.0D}, {13.0D, 0.0D, -72.0D}},
            new double[][]{{0.0D, 0.0D}, {1.8D, -16.0D}, {3.2D, 14.0D}, {7.0D, 8.0D}, {13.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D, 18.0D}, {1.7D, 0.0D, 84.0D}, {3.0D, 0.0D, 90.0D}, {6.8D, 0.0D, 90.0D}, {13.0D, 0.0D, 18.0D}},
            new double[][]{{0.0D, 0.0D}},
            new double[][]{{0.0D, 0.0D}, {1.6D, 1.0D}, {7.2D, 1.0D}, {10.5D, 0.0D}, {14.0D, 0.0D}},
            new double[][]{{0.0D, 0.42D}, {1.8D, 0.42D}, {3.0D, -0.05D}, {3.8D, 0.03D}, {4.8D, 0.0D}, {14.0D, 0.0D}},
            new double[][]{{0.0D, 0.8725D, -0.77D, 0.72D}, {1.8D, 0.8725D, -0.28D, 0.86D}, {3.0D, 0.8725D, -0.92D, 0.92D}, {3.8D, 0.8725D, -0.84D, 0.92D}, {4.8D, 0.8725D, -0.88D, 0.92D}, {7.0D, 0.8725D, -0.88D, 0.92D},
                    {13.0D, 0.8725D, -0.77D, 0.72D}},
            new double[][]{{0.0D, 0.0D, 77.5D}, {1.8D, 0.0D, 84.0D}, {3.0D, 0.0D, 90.0D}, {7.0D, 0.0D, 90.0D}, {13.0D, 0.0D, 77.5D}});

    final double length;
    private final double begins;
    private final float[] turn;
    private final float[] lean;
    private final float[][] arm;
    private final float[] otherArm;
    private final float[][] spear;
    private final float[] slide;
    private final float[] stands;
    private final float[] lift;
    private final float[][] ownPlace;
    private final float[][] ownWay;

    /**
     * All tables: the time, and then the numbers of that moment.
     *
     * @param length   how long it takes
     * @param begins   after so long the whole pose is ours
     * @param turn     how far the chest turns to the side of the other arm
     * @param lean     how far it leans forward
     * @param arm      where the arm with the spear points: to the left and up
     * @param otherArm how far the other arm swings back, as a counterweight
     * @param spear    where the tip points
     * @param slide    how far the shaft slides ahead through the hand, in blocks
     * @param stands   how much {@code lift} counts instead of {@code slide}
     * @param lift     how high the lower end is above the ground, in blocks
     * @param ownPlace where the middle of the spear is in the player's own view: to the right, up and ahead of the eyes
     * @param ownWay   where its tip points there: to the left and up
     */
    private SpearMove(double length, double begins, double[][] turn, double[][] lean, double[][] arm, double[][] otherArm, double[][] spear, double[][] slide, double[][] stands, double[][] lift,
                      double[][] ownPlace, double[][] ownWay) {
        this.length = length;
        this.begins = begins;
        this.turn = table(turn, length)[0];
        this.lean = table(lean, length)[0];
        this.arm = table(arm, length);
        this.otherArm = table(otherArm, length)[0];
        this.spear = table(spear, length);
        this.slide = table(slide, length)[0];
        this.stands = table(stands, length)[0];
        this.lift = table(lift, length)[0];
        this.ownPlace = table(ownPlace, length);
        this.ownWay = table(ownWay, length);
    }

    private static float[][] table(double[][] keys, double length) {
        return Curves.tracks(keys, (int) Math.ceil(length / Curves.STEP) + 1, BLUR);
    }

    /** How much of the pose of arm and spear is ours: all of it soon after the beginning, and nothing any more at the end. */
    double share(double time) {
        return Curves.smooth(time / this.begins) * Curves.smooth((this.length - time) / 4.6D);
    }

    /** How much of what the body does counts, and of the player's own view. These lead back to the game's pose by themselves, so this only takes care that not a hair's breadth is left at both ends. */
    double bodyShare(double time) {
        return Curves.smooth(time / 0.9D) * Curves.smooth((this.length - time) / 1.6D);
    }

    double turn(double time) {
        return Curves.at(this.turn, time);
    }

    double lean(double time) {
        return Curves.at(this.lean, time);
    }

    Vec3 arm(double time) {
        return Turn.direction(Curves.at(this.arm[0], time), Curves.at(this.arm[1], time));
    }

    double otherArm(double time) {
        return Curves.at(this.otherArm, time);
    }

    Vec3 spear(double time) {
        return Turn.direction(Curves.at(this.spear[0], time), Curves.at(this.spear[1], time));
    }

    double slide(double time) {
        return Curves.at(this.slide, time);
    }

    double stands(double time) {
        return Curves.at(this.stands, time);
    }

    double lift(double time) {
        return Curves.at(this.lift, time);
    }

    /** To the right, up and towards the eyes, as the game counts in the player's own view. */
    Vec3 ownPlace(double time) {
        return new Vec3(Curves.at(this.ownPlace[0], time), Curves.at(this.ownPlace[1], time), -Curves.at(this.ownPlace[2], time));
    }

    /** Where the tip points in the player's own view, counted in the same way. */
    Vec3 ownWay(double time) {
        Vec3 way = Turn.direction(Curves.at(this.ownWay[0], time), Curves.at(this.ownWay[1], time));
        return new Vec3(-way.x, way.y, -way.z);
    }
}
