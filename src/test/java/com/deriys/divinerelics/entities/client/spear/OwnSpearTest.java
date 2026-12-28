package com.deriys.divinerelics.entities.client.spear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The game lowers the spear in the own view after a hit and drops it when it is used. That must not disturb the thrust or the blow on the ground (promises DS-12 and DS-13). */
class OwnSpearTest {
    private static final double PICTURE = 0.05D;

    @Test
    void staysUpUntilTheBlowHasLanded() {
        OwnSpear spear = new OwnSpear();
        spear.let(0.0D, 0.0D);
        for (double now = 0.0D; now < 3.0D; now += PICTURE) {
            spear.follow(now, 1.0D, true, true); // the game has dropped it at once
            assertEquals(0.0D, spear.low());
            assertFalse(spear.isWhereTheGameHasIt());
        }
    }

    @Test
    void followsTheGameLittleByLittle() {
        OwnSpear spear = new OwnSpear();
        spear.let(0.0D, 0.0D);
        spear.follow(0.0D, 1.0D, true, false);
        double before = spear.low();
        double now = 0.0D;
        while (!spear.isWhereTheGameHasIt()) {
            now += PICTURE;
            spear.follow(now, 1.0D, true, false);
            assertTrue(spear.low() - before <= 0.4D * PICTURE + 1.0E-9D, "it jumps");
            before = spear.low();
            assertTrue(now < 3.0D, "it never gets there");
        }
    }

    /** Whoever changes to something else in the middle of a hit sees the spear sink out of the picture. */
    @Test
    void isPutAwayFromWhereItIs() {
        OwnSpear spear = new OwnSpear();
        spear.let(10.0D, 0.3D);
        spear.follow(10.0D, 0.3D, true, false);
        for (double now = 10.0D; now < 12.0D; now += PICTURE) {
            double before = spear.putAway();
            spear.follow(now, 0.9D, false, false);
            assertEquals(0.3D, spear.low());
            assertTrue(spear.putAway() - before <= 0.4D * PICTURE + 1.0E-9D, "it jumps");
        }
        assertTrue(spear.putAway() > 0.7D);
        spear.follow(12.0D, 0.0D, true, false);
        assertEquals(0.0D, spear.putAway(), "the next spear begins at the top again");
    }

    /** Few pictures in a second are no reason to jump. */
    @Test
    void doesNotHurryAfterASlowPicture() {
        OwnSpear spear = new OwnSpear();
        spear.let(1.0D, 0.0D);
        assertTrue(spear.isInTheLastPicture(3.5D));
        spear.follow(3.5D, 1.0D, true, false);
        assertEquals(0.4D, spear.low(), 1.0E-9D);
    }

    /** Whoever looks from outside meanwhile, holds something else or comes into another world must not see the spear of before. */
    @Test
    void forgetsWhatWasLongAgo() {
        OwnSpear spear = new OwnSpear();
        spear.let(100.0D, 0.0D);
        assertFalse(spear.isInTheLastPicture(110.0D), "ten ticks later");
        assertFalse(spear.isInTheLastPicture(5.0D), "in another world the clock begins again");
    }
}
