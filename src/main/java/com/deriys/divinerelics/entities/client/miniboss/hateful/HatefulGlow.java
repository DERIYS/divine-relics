package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.hateful.HatefulMoves;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** How strongly each of the pictures shines that lie over the Hateful's skin, at any moment of a move. All times are in seconds, as in her demo. */
final class HatefulGlow {
    /** What is left of her when the fire has gone out: first the arms, then the body. */
    enum Husk {ARMS, BODY}

    /** The last red cracks go out one after the other. */
    static final int EMBERS = 4;

    private static final double[][] INTRO = {{0.0D, 0.55D}, {1.7D, 0.55D}, {2.05D, 1.0D}};
    private static final double[][] RAGE_BREAKS_OUT = {{0.42D, 0.0D}, {1.05D, 1.0D}};
    private static final double[][] DEATH = {{0.12D, 1.0D}, {0.55D, 0.0D}};
    private static final double[][] CHARRED_ARMS = {{0.05D, 0.0D}, {0.30D, 1.0D}};
    private static final double[][] CHARRED_BODY = {{0.22D, 0.0D}, {0.58D, 1.0D}};
    private static final double[][][] LAST_CRACKS = {
            {{0.10D, 0.0D}, {0.28D, 1.0D}, {0.42D, 1.0D}, {0.54D, 0.0D}},
            {{0.12D, 0.0D}, {0.30D, 1.0D}, {0.54D, 1.0D}, {0.66D, 0.0D}},
            {{0.26D, 0.0D}, {0.54D, 1.0D}, {0.66D, 1.0D}, {0.80D, 0.0D}},
            {{0.26D, 0.0D}, {0.54D, 1.0D}, {0.86D, 1.0D}, {1.04D, 0.0D}}};
    /** While she is staggered her fire flickers, until she comes up again. */
    private static final double[][] STAGGERED = {{0.0D, 0.0D}, {0.2D, 1.0D}, {1.4D, 1.0D}, {1.75D, 0.0D}};

    private HatefulGlow() {
    }

    /** The cracks that always glow. */
    static double calm(@Nullable BossMove move, double seconds) {
        if (move == null) {
            return 1.0D;
        }
        return switch (move.getName()) {
            case BossMove.INTRO -> table(INTRO, seconds);
            case BossMove.DEATH -> table(DEATH, seconds);
            case BossMove.STAGGER -> 1.0D - table(STAGGERED, seconds) * 0.38D * Mth.square(Math.cos(seconds * 9.0D));
            default -> 1.0D;
        };
    }

    /**
     * The cracks that break out with her first roar.
     *
     * @param roars how often she has roared, with the one that is on
     */
    static double rage(@Nullable BossMove move, double seconds, int roars) {
        return roars == 0 ? 0.0D : move == HatefulMoves.ROAR && roars == 1 ? table(RAGE_BREAKS_OUT, seconds) : calm(move, seconds);
    }

    static double husk(@Nullable BossMove move, double seconds, Husk part) {
        return isDying(move) ? table(part == Husk.ARMS ? CHARRED_ARMS : CHARRED_BODY, seconds) : 0.0D;
    }

    /** @param number which of the last cracks, from 0 */
    static double embers(@Nullable BossMove move, double seconds, int number) {
        return isDying(move) ? table(LAST_CRACKS[number], seconds) : 0.0D;
    }

    /** The violet light in her eyes, 0 while they are dark. */
    static double eyes(@Nullable BossMove move, double seconds) {
        if (move == null) {
            return 1.0D;
        }
        return switch (move.getName()) {
            case BossMove.INTRO -> table(new double[][]{{1.94D, 0.0D}, {2.0D, 1.15D}, {2.25D, 1.0D}}, seconds);
            case BossMove.DEATH -> table(new double[][]{{0.74D, 1.0D}, {0.82D, 0.0D}}, seconds);
            case BossMove.STAGGER -> table(new double[][]{{0.18D, 1.0D}, {0.24D, 0.0D}, {1.40D, 0.0D}, {1.50D, 1.0D}}, seconds);
            default -> 1.0D;
        };
    }

    private static boolean isDying(@Nullable BossMove move) {
        return move != null && move.getName().equals(BossMove.DEATH);
    }

    /** Straight lines between pairs of seconds and strength. */
    private static double table(double[][] keys, double seconds) {
        if (seconds <= keys[0][0]) {
            return keys[0][1];
        }
        for (int i = 1; i < keys.length; i++) {
            if (seconds < keys[i][0]) {
                return Mth.lerp((seconds - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]), keys[i - 1][1], keys[i][1]);
            }
        }
        return keys[keys.length - 1][1];
    }
}
