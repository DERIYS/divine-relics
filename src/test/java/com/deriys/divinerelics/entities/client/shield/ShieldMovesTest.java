package com.deriys.divinerelics.entities.client.shield;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The movements of the arm with the Guardian Shield (GS-11, GS-12). */
class ShieldMovesTest {
    /** As the game holds an item, with the shield out of the own picture, and as it holds a raised shield. */
    private static final double[] DOWN = {-18, 0, 0, 0, 0, 0.16, -0.86, 0.10, -25, -10, 58, 0};
    private static final double[] UP = {-54, -30, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1};
    private static final double STEP = 0.1D;

    private static double[] values(ShieldPose pose) {
        return new double[]{pose.armForward(), pose.armOutward(), pose.armAside(), pose.bodyTurn(), pose.push(), pose.right(), pose.up(), pose.back(), pose.tilt(), pose.turn(), pose.roll(), pose.open()};
    }

    @Test
    void everyMovementBeginsAndEndsAsTheGameHoldsTheShield() {
        for (ShieldMotion motion : ShieldMotion.values()) {
            assertArrayEquals(motion == ShieldMotion.RAISE ? DOWN : UP, motion.at(0.0D), 0.02D, motion + " begins");
            assertArrayEquals(motion == ShieldMotion.RAISE ? UP : DOWN, motion.at(motion.length()), 0.05D, motion + " ends");
        }
    }

    /** One movement cuts off another one at every possible moment. Nothing may jump, and a raised shield is always open in time. */
    @Test
    void nothingJumpsHoweverQuicklyTheShieldIsRaisedAndLowered() {
        for (int raised = 0; raised <= 12; raised++) {
            for (int second = 1; second <= 14; second++) {
                for (ShieldMotion next : new ShieldMotion[]{ShieldMotion.LOWER, ShieldMotion.PARRY}) {
                    for (ShieldMotion last : new ShieldMotion[]{ShieldMotion.RAISE, ShieldMotion.LOWER}) {
                        String what = "raised for " + raised + " ticks, " + next + " for " + second + ", then " + last;
                        ShieldMoves moves = new ShieldMoves();
                        double[] before = values(moves.pose(0.0D));
                        before = play(moves, ShieldMotion.RAISE, raised, before, what);
                        before = play(moves, next, second, before, what);
                        before = play(moves, last, ShieldMotion.OPEN_TICKS, before, what);
                        if (last == ShieldMotion.RAISE) {
                            assertEquals(1.0D, moves.pose(0.0D).open(), 1.0E-6D, what + ": open in time");
                        }
                        play(moves, null, 12, before, what);
                        assertArrayEquals(last == ShieldMotion.RAISE ? UP : DOWN, values(moves.pose(0.0D)), 0.12D, what + ": comes to rest");
                    }
                }
            }
        }
    }

    /** The shield is hardly down when it goes up again. It must not swing up from below then, which would carry it far beyond its place. */
    @Test
    void aShieldThatIsRaisedAgainAtOnceStaysInItsPlace() {
        for (ShieldMotion first : new ShieldMotion[]{ShieldMotion.LOWER, ShieldMotion.PARRY}) {
            for (int down = 1; down <= 14; down++) {
                ShieldMoves moves = new ShieldMoves();
                moves.start(ShieldMotion.RAISE);
                for (int i = 0; i < 20; i++) {
                    moves.tick();
                }
                moves.start(first);
                for (int i = 0; i < down; i++) {
                    moves.tick();
                }
                moves.start(ShieldMotion.RAISE);
                for (int i = 0; i < 10; i++) {
                    for (double part = 0.0D; part < 1.0D; part += STEP) {
                        ShieldPose pose = moves.pose(part);
                        assertTrue(pose.up() < 0.27D, first + " for " + down + " ticks, then raised: " + pose.up() + " blocks too high after " + (i + part));
                        assertTrue(pose.armForward() > -86.0D, first + " for " + down + " ticks, then raised: the arm goes up to " + pose.armForward() + " after " + (i + part));
                    }
                    moves.tick();
                }
            }
        }
    }

    /** The shield parries from the click on, so the hit may come when the arm has hardly been raised. The strike has to be the whole one all the same. */
    @Test
    void aParryStrikesAsideHoweverShortlyBeforeTheShieldWasRaised() {
        for (int raised = 0; raised <= 6; raised++) {
            ShieldMoves moves = new ShieldMoves();
            moves.start(ShieldMotion.RAISE);
            for (int i = 0; i < raised; i++) {
                moves.tick();
            }
            moves.start(ShieldMotion.PARRY);
            for (int i = 0; i < 3; i++) {
                moves.tick();
            }
            ShieldPose pose = moves.pose(0.0D);
            String what = "raised for " + raised + " ticks: ";
            assertTrue(pose.armOutward() > 40.0D, what + "the arm swings out only to " + pose.armOutward());
            assertTrue(pose.turn() > 40.0D, what + "in the own view the shield turns only to " + pose.turn());
            assertTrue(pose.up() > -0.1D, what + "in the own view the shield is too low, at " + pose.up());
            assertTrue(pose.open() > Math.min(1.0D, (raised + 3.0D) / ShieldMotion.OPEN_TICKS) - 0.03D, what + "the shield does not go on opening as fast as before, it is at " + pose.open());
        }
    }

    /** Nobody waits for a shield to fold that has hardly opened. */
    @Test
    void aShieldThatHasHardlyOpenedGoesDownAtOnce() {
        ShieldMoves moves = new ShieldMoves();
        moves.start(ShieldMotion.RAISE);
        moves.tick();
        double open = moves.pose(0.0D).open();
        moves.start(ShieldMotion.LOWER);
        assertEquals(open, moves.pose(0.0D).open(), 1.0E-6D);
        for (int i = 0; i < 3; i++) {
            moves.tick();
        }
        assertEquals(0.0D, moves.pose(0.0D).open(), 1.0E-6D, "folded");
        assertTrue(moves.pose(0.0D).up() < -0.6D, "and out of the picture, but it is at " + moves.pose(0.0D).up());
    }

    private static double[] play(ShieldMoves moves, ShieldMotion motion, int ticks, double[] before, String what) {
        if (motion != null) {
            moves.start(motion);
        }
        for (int tick = 0; tick < ticks; tick++) {
            for (double part = 0.0D; part < 0.99D; part += STEP) {
                double[] now = values(moves.pose(part));
                for (int i = 0; i < now.length; i++) {
                    double most = i == ShieldPose.OPEN ? 0.1D : ShieldPose.isPlace(i) ? 0.14D : 7.0D;
                    assertTrue(Math.abs(now[i] - before[i]) <= most, what + ": value " + i + " jumps from " + before[i] + " to " + now[i]);
                }
                before = now;
            }
            moves.tick();
        }
        return before;
    }

    /** If it folded on the way out of the picture, it would look as if pieces of it were missing. */
    @Test
    void theShieldFoldsInViewAndOnlyThenGoesDown() {
        for (ShieldMotion motion : new ShieldMotion[]{ShieldMotion.LOWER, ShieldMotion.PARRY}) {
            for (double tick = 0.0D; tick < motion.length(); tick += STEP) {
                ShieldPose pose = ShieldPose.of(motion.at(tick));
                assertTrue(pose.open() < 0.02D || pose.up() >= 0.0D, motion + " at " + tick + ": " + pose.up() + " blocks lower while it is still open by " + pose.open());
            }
        }
    }

    @Test
    void foldsAndOpensWithinAQuarterOfASecond() {
        assertEquals(1.0D, ShieldMotion.RAISE.at(ShieldMotion.OPEN_TICKS)[ShieldPose.OPEN], 1.0E-6D);
        double folded = 0.0D;
        while (ShieldMotion.LOWER.at(folded)[ShieldPose.OPEN] > 0.0D) {
            folded += STEP;
        }
        assertTrue(folded < 5.6D, "folded after " + folded + " ticks");
    }
}
