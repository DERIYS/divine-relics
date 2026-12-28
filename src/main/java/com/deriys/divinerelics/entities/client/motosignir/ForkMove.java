package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How Motosignir is struck: raised, swung against the other forearm, and straight back to where it is held. Everything is meant for the right hand, seen by somebody who looks along
 * +z, see {@link Turn}. The numbers come from the demo that the user approved (blockbench/remodel/motosignir/export_moves.js), and {@link #moment} says when it is at which of them.
 */
@OnlyIn(Dist.CLIENT)
final class ForkMove {
    /** Over after so many ticks. */
    static final double LENGTH = 32.0D;
    private static final double BLUR = 0.42D;
    private static final double BEGINS = 1.6D;
    private static final double ENDS = 5.0D;
    /** Lower than that the other fist is out of the own picture. */
    private static final double OUT_OF_SIGHT = -1.1D;
    /** Ticks since the click, and where in the tables that is. After the strike it is almost back soon, and then comes to rest slowly. */
    private static final double[][] PACE = {{0.0D, 0.0D}, {3.3D, 3.3D}, {5.0D, 5.0D}, {8.6D, 13.0D}, {13.5D, 22.0D}, {21.0D, 28.5D}, {LENGTH, LENGTH}};
    private static final double[] SPEED = speeds();

    /** The chest turns to the side of the other arm, and leans forward. */
    private static final float[][] CHEST = {table(1, new double[][]{{0.0D, 0.0D}, {3.2D, -13.0D}, {5.0D, 9.0D}, {7.0D, 8.1D}, {32.0D, 0.0D}})[0],
            table(1, new double[][]{{0.0D, 0.0D}, {3.2D, -3.0D}, {5.0D, 7.0D}, {7.0D, 6.3D}, {32.0D, 0.0D}})[0]};
    /** Where both arms point: to the left and up. The other one only for some time. */
    private static final float[][] ARM = table(2, new double[][]{{0.0D, 0.0D, -72.0D}, {3.3D, -34.0D, -2.0D}, {5.0D, -3.0D, -15.0D}, {7.0D, -2.7D, -20.7D}, {32.0D, 0.0D, -72.0D}});
    private static final float[][] OTHER_ARM = table(2, new double[][]{{0.0D, 0.0D, -90.0D}, {3.2D, -14.0D, -10.0D}, {5.0D, -15.0D, -13.0D}, {6.4D, -13.0D, -24.0D}, {11.0D, -8.0D, -66.0D}, {16.0D, 0.0D, -90.0D}, {32.0D, 0.0D, -90.0D}});
    private static final float[][] OTHER_ARM_COUNTS = table(1, new double[][]{{0.0D, 0.0D}, {2.6D, 1.0D}, {9.0D, 1.0D}, {16.0D, 0.0D}, {32.0D, 0.0D}});
    /** Where the prongs point, and the direction from one prong to the other. */
    private static final float[][] WAY = table(3, new double[][]{{0.0D, 0.0D, 0.309D, 0.951D}, {3.3D, 0.34D, 0.92D, 0.1D}, {5.0D, 0.985D, -0.05D, 0.16D}, {7.0D, 0.8865D, -0.0141D, 0.2391D}, {32.0D, 0.0D, 0.309D, 0.951D}});
    private static final float[][] EDGE = table(3, new double[][]{{0.0D, 0.0D, 0.951D, -0.309D}, {3.3D, -0.94D, 0.34D, 0.0D}, {5.0D, 0.05D, 1.0D, 0.0D}, {7.0D, 0.045D, 0.9951D, -0.0309D}, {32.0D, 0.0D, 0.951D, -0.309D}});
    /** The same in the player's own view. Places are to the right, up and ahead of the eyes. */
    private static final float[][] OWN_PLACE = table(3, new double[][]{{0.0D, 0.7569D, -0.6761D, 1.0041D}, {3.3D, 0.5D, -0.3D, 0.86D}, {5.0D, 0.46D, -0.3D, 0.84D}, {7.0D, 0.4897D, -0.3376D, 0.8564D}, {32.0D, 0.7569D, -0.6761D, 1.0041D}});
    private static final float[][] OWN_WAY = table(3, new double[][]{{0.0D, 0.0D, 0.9772D, -0.2122D}, {3.1D, 0.04D, 0.95D, 0.26D}, {5.0D, 0.92D, 0.14D, 0.34D}, {7.0D, 0.828D, 0.2237D, 0.2848D}, {32.0D, 0.0D, 0.9772D, -0.2122D}});
    private static final float[][] OWN_EDGE = table(3, new double[][]{{0.0D, -0.1219D, -0.2106D, -0.9699D}, {3.1D, -0.84D, 0.4D, 0.1D}, {5.0D, -0.12D, 1.0D, 0.0D}, {7.0D, -0.1202D, 0.8789D, -0.097D}, {32.0D, -0.1219D, -0.2106D, -0.9699D}});
    private static final float[][] OWN_OTHER_FIST = table(3, new double[][]{{0.0D, -0.62D, -1.35D, 0.6D}, {3.2D, -0.06D, -0.36D, 0.84D}, {5.0D, -0.04D, -0.38D, 0.84D}, {6.4D, -0.08D, -0.5D, 0.82D}, {11.0D, -0.52D, -1.2D, 0.66D}, {14.0D, -0.62D, -1.35D, 0.6D},
            {32.0D, -0.62D, -1.35D, 0.6D}});

    private ForkMove() {
    }

    private static float[][] table(int columns, double[][] keys) {
        float[][] table = new float[columns][];
        for (int i = 0; i < columns; i++) {
            table[i] = Curves.track(keys, (int) Math.ceil(LENGTH / Curves.STEP) + 1, i + 1, BLUR);
        }
        return table;
    }

    private static Vec3 at(float[][] table, double moment) {
        return new Vec3(Curves.at(table[0], moment), Curves.at(table[1], moment), Curves.at(table[2], moment));
    }

    /** How fast the pace is at each of its keys, so that a curve through them never runs backwards. */
    private static double[] speeds() {
        int last = PACE.length - 1;
        double[] speed = new double[last + 1];
        speed[0] = speed(0);
        speed[last] = speed(last - 1);
        for (int i = 1; i < last; i++) {
            double before = PACE[i][0] - PACE[i - 1][0];
            double after = PACE[i + 1][0] - PACE[i][0];
            speed[i] = 3.0D * (before + after) / ((2.0D * after + before) / speed(i - 1) + (after + 2.0D * before) / speed(i));
        }
        return speed;
    }

    private static double speed(int key) {
        return (PACE[key + 1][1] - PACE[key][1]) / (PACE[key + 1][0] - PACE[key][0]);
    }

    /** Where in the tables it is so many ticks after the click. */
    static double moment(double ticks) {
        if (ticks <= 0.0D) {
            return 0.0D;
        }
        if (ticks >= LENGTH) {
            return LENGTH;
        }
        int key = 0;
        while (ticks >= PACE[key + 1][0]) {
            key++;
        }
        double length = PACE[key + 1][0] - PACE[key][0];
        double part = (ticks - PACE[key][0]) / length;
        double squared = part * part;
        double cubed = squared * part;
        return PACE[key][1] * (2.0D * cubed - 3.0D * squared + 1.0D) + length * SPEED[key] * (cubed - 2.0D * squared + part) + PACE[key + 1][1] * (3.0D * squared - 2.0D * cubed) + length * SPEED[key + 1] * (cubed - squared);
    }

    /** How much of the pose is ours: all of it soon after the beginning, and nothing any more at the end. */
    static double share(double moment) {
        return Curves.smooth(moment / BEGINS) * Curves.smooth((LENGTH - moment) / ENDS);
    }

    static double chestTurns(double moment) {
        return Curves.at(CHEST[0], moment);
    }

    static double chestLeans(double moment) {
        return Curves.at(CHEST[1], moment);
    }

    static Vec3 arm(double moment) {
        return Turn.direction(Curves.at(ARM[0], moment), Curves.at(ARM[1], moment));
    }

    static Vec3 otherArm(double moment) {
        return Turn.direction(Curves.at(OTHER_ARM[0], moment), Curves.at(OTHER_ARM[1], moment));
    }

    /** How much of the pose of the other arm is ours, from 0 to 1. */
    static double otherArmCounts(double moment) {
        return Curves.at(OTHER_ARM_COUNTS[0], moment);
    }

    static Turn fork(double moment) {
        return frame(at(WAY, moment), at(EDGE, moment));
    }

    /** To the right, up and towards the eyes, as the game counts in the player's own view. */
    static Vec3 ownPlace(double moment) {
        return at(OWN_PLACE, moment).multiply(1.0D, 1.0D, -1.0D);
    }

    static Turn ownFork(double moment) {
        return frame(at(OWN_WAY, moment).multiply(-1.0D, 1.0D, -1.0D), at(OWN_EDGE, moment).multiply(-1.0D, 1.0D, -1.0D));
    }

    /** To the right, up and ahead of the eyes. */
    static Vec3 ownOtherFist(double moment) {
        return at(OWN_OTHER_FIST, moment);
    }

    static boolean isInSight(Vec3 ownFist) {
        return ownFist.y >= OUT_OF_SIGHT;
    }

    /** Turned so that the prongs point there, and one of them lies in the direction of the edge as well as possible. */
    private static Turn frame(Vec3 way, Vec3 edge) {
        Vec3 y = way.normalize();
        Vec3 x = edge.subtract(y.scale(edge.dot(y))).normalize();
        Vec3 z = x.cross(y);
        return new Turn(x.x, y.x, z.x, x.y, y.y, z.y, x.z, y.z, z.z);
    }
}
