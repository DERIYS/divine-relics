package com.deriys.divinerelics.entities.client.spear;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When the blow on the ground lands, and what is seen when hits come before or after it (promise DS-13). */
class SpearStrikeTest {
    private static final double EXACTLY = 1.0E-6D;

    /** The first tick is the one of the click. */
    private static SpearStrike after(int ticks) {
        SpearStrike strike = new SpearStrike();
        for (int i = 0; i < ticks; i++) {
            strike.tick(false);
        }
        return strike;
    }

    /** The ring and the sound come at this moment. */
    @Test
    void landsExactlyOnceThreeTicksAfterTheClick() {
        SpearStrike strike = new SpearStrike();
        int landed = 0;
        while (!strike.isOver()) {
            boolean lands = strike.tick(false);
            if (lands) {
                landed++;
                assertEquals(3.0D, SpearStrike.partsOf(strike, 0.0D, 0.0F).get(0).time(), EXACTLY, "The picture does not show the spear on the ground at that moment");
            }
        }
        assertEquals(1, landed);
        assertTrue(SpearStrike.partsOf(strike, 0.0D, 0.0F).isEmpty(), "It goes on after its end");
    }

    @Test
    void landsAlsoIfAHitTakesOver() {
        SpearStrike strike = after(1);
        assertFalse(strike.tick(true));
        assertFalse(strike.tick(false));
        assertTrue(strike.tick(false), "The spears explode, so the ring must be seen");
    }

    @Test
    void beginsAtTheClick() {
        assertEquals(0.0D, SpearStrike.partsOf(after(1), 0.0D, 0.0F).get(0).time(), EXACTLY);
        assertTrue(SpearStrike.partsOf(new SpearStrike(), 0.0D, 0.5F).isEmpty(), "Nothing is to be seen before the tick of the click is over");
    }

    @Test
    void goesOnTopOfTheHitBefore() {
        List<SpearStrike.Part> parts = SpearStrike.partsOf(after(2), 0.8D, 0.0F);
        assertSame(SpearMove.THRUST, parts.get(0).move());
        assertSame(SpearMove.GROUND_STRIKE, parts.get(1).move());
        assertEquals(1.0D, parts.get(1).weight());
    }

    @Test
    void givesWayToTheHitAfterIt() {
        SpearStrike strike = after(5);
        strike.tick(true);
        assertSame(SpearMove.THRUST, SpearStrike.partsOf(strike, 0.9D, 0.5F).get(0).move(), "The swing before is still ending and has to stay below");
        strike.tick(false);
        List<SpearStrike.Part> parts = SpearStrike.partsOf(strike, 0.05D, 0.3F);
        assertSame(SpearMove.GROUND_STRIKE, parts.get(0).move());
        assertSame(SpearMove.THRUST, parts.get(1).move());
        assertTrue(parts.get(0).weight() < 0.5D);
        strike.tick(false);
        assertEquals(1, SpearStrike.partsOf(strike, 0.2D, 0.0F).size(), "After two ticks nothing of the blow is left");
    }

    /** Without a blow there is only the game's swing, in whatever time it takes. */
    @Test
    void aHitFollowsTheGamesSwing() {
        for (float swing : new float[]{0.1F, 0.5F, 0.95F}) {
            SpearStrike.Part hit = SpearStrike.partsOf(null, swing, 0.0F).get(0);
            assertSame(SpearMove.THRUST, hit.move());
            assertEquals(swing * SpearMove.THRUST.length, hit.time(), EXACTLY);
        }
        assertTrue(SpearStrike.partsOf(null, 0.0D, 0.0F).isEmpty());
    }
}
