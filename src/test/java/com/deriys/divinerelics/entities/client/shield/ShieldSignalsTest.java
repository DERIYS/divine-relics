package com.deriys.divinerelics.entities.client.shield;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Which movement of the Guardian Shield begins when (GS-11, GS-12). */
class ShieldSignalsTest {
    private final ShieldSignals signals = new ShieldSignals();

    @Test
    void goesUpAndDownWithTheButton() {
        assertNull(this.signals.next(false, 0, 100.0D));
        assertEquals(ShieldMotion.RAISE, this.signals.next(true, 1, 100.0D));
        assertNull(this.signals.next(true, 2, 1.0D));
        assertEquals(ShieldMotion.LOWER, this.signals.next(false, 0, 2.0D));
        assertNull(this.signals.next(false, 0, 1.0D));
    }

    @Test
    void aShieldLoweredAndRaisedWithinOneTickOpensAnew() {
        this.signals.next(true, 7, 100.0D);
        assertEquals(ShieldMotion.RAISE, this.signals.next(true, 1, 7.0D));
    }

    /** The server lowers the shield after a parry. That is the end of the parry, and not a movement of its own. */
    @Test
    void aParryIsNotCutOffWhenTheShieldGoesDown() {
        this.signals.next(true, 1, 100.0D);
        this.signals.parry();
        assertEquals(ShieldMotion.PARRY, this.signals.next(true, 8, 7.0D));
        assertNull(this.signals.next(true, 9, 1.0D), "others hear a little later that the shield is down");
        assertNull(this.signals.next(false, 0, 2.0D));
        assertNull(this.signals.next(false, 0, 3.0D));
    }

    @Test
    void theShieldGoesUpAgainRightAfterAParry() {
        this.signals.next(true, 1, 100.0D);
        this.signals.parry();
        assertEquals(ShieldMotion.PARRY, this.signals.next(false, 0, 7.0D));
        assertEquals(ShieldMotion.RAISE, this.signals.next(true, 1, 1.0D));
        assertEquals(ShieldMotion.LOWER, this.signals.next(false, 0, 1.0D), "an ordinary one again");
    }

    /** So quickly that others never hear that it was down in between. */
    @Test
    void theShieldGoesUpAgainEvenIfNobodySawItGoDown() {
        this.signals.next(true, 1, 100.0D);
        this.signals.parry();
        this.signals.next(true, 8, 7.0D);
        for (int age = 1; age <= 4; age++) {
            assertNull(this.signals.next(true, 8 + age, age));
        }
        assertEquals(ShieldMotion.RAISE, this.signals.next(true, 13, 5.0D));
        assertNull(this.signals.next(true, 14, 1.0D));
    }

    /** GS-14 and GS-7: the shield is forced down, but can be raised again at once, also so quickly that nobody saw it go down. */
    @Test
    void aBrokenGuardIsNotCutOffWhenTheShieldGoesDown() {
        this.signals.next(true, 1, 100.0D);
        this.signals.broken(ShieldMotion.BEATEN_DOWN);
        assertEquals(ShieldMotion.BEATEN_DOWN, this.signals.next(true, 20, 7.0D));
        assertNull(this.signals.next(true, 21, 1.0D), "others hear a little later that the shield is down");
        assertNull(this.signals.next(false, 0, 2.0D));
        assertEquals(ShieldMotion.RAISE, this.signals.next(true, 1, 3.0D));
        this.signals.broken(ShieldMotion.TORN_ASIDE);
        assertEquals(ShieldMotion.TORN_ASIDE, this.signals.next(true, 9, 9.0D));
        for (int age = 1; age <= 4; age++) {
            assertNull(this.signals.next(true, 9 + age, age));
        }
        assertEquals(ShieldMotion.RAISE, this.signals.next(true, 14, 5.0D));
        assertEquals(ShieldMotion.LOWER, this.signals.next(false, 0, 6.0D), "an ordinary one again");
    }
}
