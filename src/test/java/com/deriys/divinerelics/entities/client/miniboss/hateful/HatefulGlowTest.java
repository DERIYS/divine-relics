package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.entities.client.miniboss.hateful.HatefulGlow.Husk;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.hateful.HatefulMoves;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** HA-11, and what her demo shows: which cracks glow when. */
class HatefulGlowTest {
    private static BossMove move(String name) {
        return HatefulMoves.ALL.stream().filter(move -> move.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void sheBurnsEverywhereFromTheMiddleOfHerFirstRoarOn() {
        assertEquals(0.0D, HatefulGlow.rage(null, 0.0D, 0));
        assertEquals(0.0D, HatefulGlow.rage(HatefulMoves.ROAR, 0.4D, 1), 1.0E-9D);
        assertTrue(HatefulGlow.rage(HatefulMoves.ROAR, 0.8D, 1) > 0.4D);
        assertEquals(1.0D, HatefulGlow.rage(HatefulMoves.ROAR, 1.1D, 1), 1.0E-9D);
        assertEquals(1.0D, HatefulGlow.rage(null, 0.0D, 1), 1.0E-9D);
        assertEquals(1.0D, HatefulGlow.rage(HatefulMoves.ROAR, 0.0D, 2), 1.0E-9D, "it must not go out when the second roar begins");
    }

    /** Before and after a move she glows as at rest, so nothing may jump there. */
    @Test
    void theGlowDoesNotJumpBetweenTwoMoves() {
        for (BossMove move : HatefulMoves.ALL) {
            double end = move.getDuration() / 20.0D;
            if (!move.getName().equals(BossMove.INTRO)) {
                assertEquals(1.0D, HatefulGlow.calm(move, 0.0D), 0.01D, "at the beginning of " + move);
            }
            if (!move.getName().equals(BossMove.DEATH)) {
                assertEquals(1.0D, HatefulGlow.calm(move, end), 0.01D, "at the end of " + move);
                assertEquals(1.0D, HatefulGlow.eyes(move, end), 0.01D, "her eyes at the end of " + move);
            }
        }
    }

    @Test
    void herFireGoesOutFromTheHandsInwards() {
        BossMove death = move(BossMove.DEATH);
        assertTrue(HatefulGlow.husk(death, 0.2D, Husk.ARMS) > 0.5D && HatefulGlow.husk(death, 0.2D, Husk.BODY) == 0.0D);
        assertEquals(1.0D, HatefulGlow.husk(death, 0.6D, Husk.BODY), 1.0E-9D);
        assertEquals(0.0D, HatefulGlow.husk(null, 0.6D, Husk.BODY));
        double[] outAt = {0.54D, 0.66D, 0.80D, 1.04D};
        for (int i = 0; i < HatefulGlow.EMBERS; i++) {
            assertTrue(HatefulGlow.embers(death, outAt[i] - 0.05D, i) > 0.0D, "crack " + i + " went out too early");
            assertEquals(0.0D, HatefulGlow.embers(death, outAt[i], i), 1.0E-9D, "crack " + i + " should be out");
        }
        assertTrue(HatefulGlow.eyes(death, 0.7D) > 0.9D && HatefulGlow.eyes(death, 0.85D) == 0.0D);
    }

    @Test
    void herEyesLightUpLast() {
        BossMove intro = move(BossMove.INTRO);
        assertEquals(0.0D, HatefulGlow.eyes(intro, 1.9D));
        assertTrue(HatefulGlow.eyes(intro, 2.0D) > 1.0D);
    }
}
