package com.deriys.divinerelics.miniboss;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MB-20 and MB-21: for how long a parry or a runic attack keeps a mini boss down. */
class BossBalanceTest {
    /** Goes down in 10 ticks, lies there for 20, and gets up in 30. */
    private static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 3.0D).lies(0.5D, 1.5D);

    /** Lets it lie there from its fall at age 100 on. @return how many ticks that takes */
    private static int liesFor(BossBalance balance, BossMove stagger) {
        int tick = 0;
        for (int age = 100; age < 1000; age++) {
            if (tick >= stagger.getDuration()) {
                return age - 100;
            }
            Integer other = balance.goesOnAt(stagger, tick, age);
            tick = (other == null ? tick : other) + 1;
        }
        return -1;
    }

    @Test
    void itGetsUpAsSoonAsItsTimeIsOver() {
        BossBalance balance = new BossBalance();
        balance.fall(STAGGER, 100, 8);
        assertEquals(10 + 8 + 30, liesFor(balance, STAGGER), 1);
    }

    @Test
    void itStaysDownLongerThanItsMovementIfItHasTo() {
        BossBalance balance = new BossBalance();
        balance.fall(STAGGER, 100, 50);
        assertEquals(10 + 50 + 30, liesFor(balance, STAGGER), 1);
    }

    @Test
    void whoeverStaggersForAReasonOfItsOwnTakesTheWholeTime() {
        BossBalance balance = new BossBalance();
        assertEquals(60, liesFor(balance, STAGGER));
        balance.fall(STAGGER, 100, 8);
        balance.forget();
        assertEquals(60, liesFor(balance, STAGGER));
    }

    @Test
    void furtherBlowsKeepItDownButNotForEver() {
        BossBalance balance = new BossBalance();
        balance.fall(STAGGER, 100, 20);
        for (int age = 100; age < 400; age += 10) {
            balance.hold(age, 20);
        }
        assertEquals(BossBalance.LONGEST + 30, liesFor(balance, STAGGER), 1);
    }

    @Test
    void aBlowDoesNotHoldWhoeverIsUpAgain() {
        BossBalance balance = new BossBalance();
        balance.hold(100, 50);
        assertNull(balance.goesOnAt(STAGGER, 30, 110));
    }

    @Test
    void everyRunicAttackCountsOnce() {
        BossBalance balance = new BossBalance();
        Object first = new Object();
        Object second = new Object();
        assertTrue(balance.isStruckBy(first));
        assertFalse(balance.isStruckBy(first));
        assertTrue(balance.isStruckBy(second));
        assertFalse(balance.isStruckBy(first), "what the first attack has left behind counts as a new one");
    }

    @Test
    void thePushIsTakenOnce() {
        BossBalance balance = new BossBalance();
        balance.push(8);
        balance.push(5);
        assertEquals(8, balance.takePush());
        assertEquals(0, balance.takePush());
    }
}
