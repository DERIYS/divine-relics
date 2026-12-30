package com.deriys.divinerelics.miniboss;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MB-20, MB-21 and MB-23: for how long a parry or a runic attack keeps a mini boss down, and how soon it does so again. */
class BossBalanceTest {
    /** Goes down in 10 ticks, lies there for 20, and gets up in 30. */
    private static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 3.0D).lies(0.5D, 1.5D);

    private static final int PARRY_PAUSE = 600;
    private static final int OTHER_PAUSE = 1200;
    private static final int REST = 200;

    private static BossBalance balance() {
        return new BossBalance(push -> push == BossPush.PARRY ? PARRY_PAUSE : OTHER_PAUSE, () -> REST);
    }

    /** It goes down because of what has just pushed it, if that did. */
    private static boolean falls(BossBalance balance, int age) {
        int ticks = balance.takePush();
        if (ticks > 0) {
            balance.fall(STAGGER, age, ticks);
        }
        return ticks > 0;
    }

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
        BossBalance balance = balance();
        balance.fall(STAGGER, 100, 8);
        assertEquals(10 + 8 + 30, liesFor(balance, STAGGER), 1);
    }

    @Test
    void itStaysDownLongerThanItsMovementIfItHasTo() {
        BossBalance balance = balance();
        balance.fall(STAGGER, 100, 50);
        assertEquals(10 + 50 + 30, liesFor(balance, STAGGER), 1);
    }

    @Test
    void whoeverStaggersForAReasonOfItsOwnTakesTheWholeTime() {
        BossBalance balance = balance();
        balance.fall(STAGGER, 100, 8);
        balance.forget();
        assertEquals(60, liesFor(balance, STAGGER));
        balance.hold(105, 5);
        assertEquals(60, liesFor(balance, STAGGER), "a blow in the middle of it made it shorter");
        balance.hold(105, 45);
        assertEquals(50 + 30, liesFor(balance, STAGGER), 1, "a blow did not keep it down for longer");
    }

    @Test
    void aRunicAttackKeepsItDownButNotForEver() {
        BossBalance balance = balance();
        Object attack = new Object();
        int last = 0;
        for (int age = 1000; age < 1300; age += 10) {
            balance.strike(attack, age, 20);
            int ticks = balance.takePush();
            if (ticks > 0) {
                balance.hold(age, ticks);
                last = age + ticks;
            }
        }
        assertEquals(1000 + BossBalance.LONGEST, last);
    }

    @Test
    void thePushIsTakenOnce() {
        BossBalance balance = balance();
        balance.strike(new Object(), 1000, 8);
        balance.parry(1000, 5);
        assertEquals(8, balance.takePush());
        assertEquals(0, balance.takePush());
    }

    @Test
    void theSameBringsItDownAgainOnlyAfterItsPause() {
        BossBalance balance = balance();
        balance.parry(1000, 8);
        assertTrue(falls(balance, 1000));
        balance.rise(1050); // the pause begins when it is up again, not when it falls
        for (int age : new int[]{1051, 1050 + REST, 1050 + PARRY_PAUSE - 1}) {
            balance.parry(age, 8);
            assertFalse(falls(balance, age), "a parry brings it down again after " + (age - 1050) + " ticks");
        }
        balance.parry(1050 + PARRY_PAUSE, 8);
        assertTrue(falls(balance, 1050 + PARRY_PAUSE));
    }

    @Test
    void nothingBringsItDownRightAfterItIsUpAgain() {
        BossBalance balance = balance();
        balance.rise(1050); // it staggered because it was badly hurt
        assertFalse(balance.yieldsTo(BossPush.PARRY, 1050 + REST - 1));
        assertFalse(balance.yieldsTo(BossPush.RUNES, 1050 + REST - 1));
        assertFalse(balance.yieldsTo(BossPush.BLOW, 1050 + REST - 1));
        assertTrue(balance.yieldsTo(BossPush.BLOW, 1050 + REST), "none of them has brought it down, so only the rest counts");
    }

    @Test
    void oneRunicAttackMayKeepItDownAndNoSecondOne() {
        BossBalance balance = balance();
        balance.parry(1000, 8);
        falls(balance, 1000);
        Object first = new Object();
        balance.strike(first, 1005, 20);
        assertEquals(20, balance.takePush());
        balance.hold(1005, 20);
        balance.strike(new Object(), 1010, 20);
        assertEquals(0, balance.takePush(), "a second one keeps it down as well");
        balance.strike(first, 1010, 20);
        assertEquals(20, balance.takePush(), "the first one does not go on");
        balance.hold(1010, 20);
        balance.rise(1050);
        assertFalse(balance.yieldsTo(BossPush.PARRY, 1050 + PARRY_PAUSE - 1));
        assertFalse(balance.yieldsTo(BossPush.RUNES, 1050 + OTHER_PAUSE - 1));
        assertTrue(balance.yieldsTo(BossPush.RUNES, 1050 + OTHER_PAUSE));
    }

    @Test
    void whatItWithstandsHasNotBeenSpent() {
        BossBalance balance = balance();
        balance.parry(1000, 8);
        assertEquals(8, balance.takePush());
        balance.withstand(); // it was changing into another one
        balance.parry(1040, 8);
        assertTrue(falls(balance, 1040));
    }

    @Test
    void thePausesAreKept() {
        BossBalance balance = balance();
        balance.parry(1000, 8);
        falls(balance, 1000);
        balance.rise(1050);
        BossBalance loaded = balance();
        loaded.setPauses(balance.getPauses(1150), 3);
        assertFalse(loaded.yieldsTo(BossPush.RUNES, 3 + REST - 101));
        assertTrue(loaded.yieldsTo(BossPush.RUNES, 3 + REST - 100));
        assertFalse(loaded.yieldsTo(BossPush.PARRY, 3 + PARRY_PAUSE - 101));
        assertTrue(loaded.yieldsTo(BossPush.PARRY, 3 + PARRY_PAUSE - 100));
        BossBalance lies = balance();
        lies.parry(1000, 8);
        falls(lies, 1000);
        loaded = balance();
        loaded.setPauses(lies.getPauses(1010), 3); // saved while it lay there: its pause begins when it is up again
        assertFalse(loaded.yieldsTo(BossPush.PARRY, 3 + 10 * PARRY_PAUSE));
        loaded.rise(50);
        assertFalse(loaded.yieldsTo(BossPush.PARRY, 50 + PARRY_PAUSE - 1));
        assertTrue(loaded.yieldsTo(BossPush.PARRY, 50 + PARRY_PAUSE));
        loaded = balance();
        loaded.setPauses(new int[0], 3); // from an older version
        assertTrue(loaded.yieldsTo(BossPush.PARRY, 3));
    }
}
