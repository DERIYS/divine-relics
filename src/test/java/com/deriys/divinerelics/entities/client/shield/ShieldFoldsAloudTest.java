package com.deriys.divinerelics.entities.client.shield;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When one hears the Guardian Shield fold (SO-15). */
class ShieldFoldsAloudTest {
    /** Raises the shield for so many ticks. Returns the movements as they are when it is lowered. */
    private static ShieldMoves raised(int ticks) {
        ShieldMoves moves = new ShieldMoves();
        moves.start(ShieldMotion.RAISE);
        for (int i = 0; i < ticks; i++) {
            moves.tick();
        }
        return moves;
    }

    @Test
    void onlyAShieldThatWasOpenHalfWayIsHeard() {
        for (int ticks = 0; ticks <= 12; ticks++) {
            ShieldMoves moves = raised(ticks);
            double open = moves.pose(0.0D).open();
            assertEquals(open >= 0.5D, moves.foldsAloud(ShieldMotion.LOWER), "raised for " + ticks + " ticks, open to " + open);
        }
        assertFalse(raised(1).foldsAloud(ShieldMotion.LOWER));
    }

    /** It folds by itself then, and once. */
    @Test
    void itIsHeardOnceAfterAParry() {
        ShieldMoves moves = raised(4);
        moves.start(ShieldMotion.PARRY);
        int heard = 0;
        double openThen = 0.0D;
        for (int i = 0; i < 20; i++) {
            moves.tick();
            if (moves.foldsAloud(null)) {
                heard++;
                openThen = moves.pose(0.0D).open();
            }
        }
        assertEquals(1, heard);
        assertEquals(1.0D, openThen, 0.3D, "it should have only just begun to fold");
    }

    /** As the game does it, tick by tick. @param up for each tick, whether the player holds the shield up @param parry the tick of a parry, or -1 */
    private static int heard(int[] up, int parry) {
        ShieldMoves moves = new ShieldMoves();
        ShieldSignals signals = new ShieldSignals();
        int heard = 0;
        int using = 0;
        for (int tick = 0; tick < 40; tick++) {
            int now = tick;
            boolean isUp = IntStream.range(0, up.length / 2).anyMatch(i -> now >= up[2 * i] && now < up[2 * i + 1]);
            using = isUp ? using + 1 : 0;
            if (tick == parry) {
                signals.parry();
            }
            moves.tick();
            ShieldMotion next = signals.next(isUp, using, moves.age());
            heard += moves.foldsAloud(next) ? 1 : 0;
            if (next != null) {
                moves.start(next);
            }
        }
        return heard;
    }

    @Test
    void itIsHeardAsOftenAsItFolds() {
        assertEquals(0, heard(new int[]{0, 2}, -1), "hardly opened");
        assertEquals(1, heard(new int[]{0, 10}, -1), "held and lowered");
        assertEquals(1, heard(new int[]{0, 6}, 5), "lowered with a parry");
        assertEquals(1, heard(new int[]{0, 6, 8, 20}, 5), "raised again right after a parry, before it folds, and lowered later");
        assertEquals(2, heard(new int[]{0, 10, 20, 30}, -1), "raised and lowered twice");
    }

    /** Others may see for a moment that the shield goes down before they hear that a hit has broken the guard. */
    @Test
    void itIsNotHeardTwiceWhenItFoldsAlready() {
        ShieldMoves moves = raised(12);
        assertTrue(moves.foldsAloud(ShieldMotion.BEATEN_DOWN));
        moves.start(ShieldMotion.LOWER);
        moves.tick();
        assertTrue(moves.pose(0.0D).open() > 0.5D);
        assertFalse(moves.foldsAloud(ShieldMotion.BEATEN_DOWN));
    }

    @Test
    void nothingIsHeardWhileItIsRaisedOrHeld() {
        ShieldMoves moves = raised(0);
        for (int i = 0; i < 40; i++) {
            moves.tick();
            assertFalse(moves.foldsAloud(null), "tick " + i);
        }
        assertFalse(moves.foldsAloud(ShieldMotion.RAISE));
        assertFalse(moves.foldsAloud(ShieldMotion.PARRY));
    }
}
