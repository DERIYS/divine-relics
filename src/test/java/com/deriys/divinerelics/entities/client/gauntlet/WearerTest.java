package com.deriys.divinerelics.entities.client.gauntlet;

import net.minecraft.world.InteractionHand;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a client knows about the gauntlet, tick by tick (promises HG-12 and HG-13). */
class WearerTest {
    private static final int USUALLY = 300;
    private static final int COOLDOWN = 1200;
    private static final double CLOSE = 1.0E-9D;

    private static Wearer.Sight sight(int lasts, double over, boolean isKnown) {
        return new Wearer.Sight(lasts, USUALLY, COOLDOWN, over, InteractionHand.MAIN_HAND, isKnown);
    }

    /** The own wearer, who has clicked at tick 100 and got an answer after so many ticks. */
    private static Wearer own(int answer, int until) {
        Wearer wearer = new Wearer(null, true);
        wearer.clicks(InteractionHand.MAIN_HAND, 100.0D);
        for (int tick = 100; tick <= until; tick++) {
            int since = tick - 100 - answer;
            wearer.tick(sight(since < 0 || since >= USUALLY ? 0 : USUALLY - since, since < 0 ? 1.0D : Math.min(1.0D, (double) since / COOLDOWN), true), tick);
        }
        return wearer;
    }

    @Test
    void theHandMovesWithTheClickAndTheLightWaitsForTheServer() {
        Wearer wearer = own(3, 102);
        assertEquals(2.5D, wearer.sinceClick(102.5D), CLOSE);
        assertFalse(wearer.isProtected());
        wearer = own(3, 103);
        assertTrue(wearer.isProtected());
        assertEquals(3.0D, wearer.sinceClick(103.0D), CLOSE); // the answer does not start it once more
        assertEquals(1.0D, wearer.left(103.0D), CLOSE);
    }

    @Test
    void aHeldButtonDoesNotStartItAgainBeforeTheServerHasAnswered() {
        Wearer wearer = own(20, 104);
        wearer.clicks(InteractionHand.MAIN_HAND, 104.0D);
        assertEquals(6.0D, wearer.sinceClick(106.0D), CLOSE);
    }

    @Test
    void theLightRunsOutWithTheProtectionAndComesBackWithTheCooldown() {
        assertEquals(0.5D, own(0, 250).left(250.0D), CLOSE);
        assertEquals(5.0D, own(0, 250).glow(0.1D, 250.0D).filled(), 0.05D);
        Wearer over = own(0, 401);
        assertFalse(over.isProtected());
        assertEquals(0.0D, over.left(401.0D), CLOSE);
        assertTrue(over.glow(300.0D / COOLDOWN, 401.0D).filled() < 0.1D, "it is empty at the end");
        assertEquals(0.0D, over.shines(410.0D), CLOSE);
        assertEquals(5.0D, own(0, 850).glow(750.0D / COOLDOWN, 850.0D).filled(), 0.05D);
        Wearer ready = own(0, 1301);
        assertEquals(GauntletGlow.ROWS, ready.glow(1.0D, 1301.0D).filled(), CLOSE);
        assertTrue(ready.sinceReady(1302.0D) < 5.0D, "and it shines when it can be used again");
    }

    @Test
    void afterAPortalTheRestOfTheProtectionIsStillTheRest() {
        Wearer wearer = new Wearer(null, true); // in the other world the player at this computer is a new one
        wearer.tick(sight(100, 0.0D, true), 500.0D); // and there the cooldown begins with what is left of it
        assertEquals(1.0D / 3.0D, wearer.left(500.0D), CLOSE);
        assertTrue(wearer.sinceClick(500.0D) >= GauntletMove.LENGTH, "nothing is switched on");
        assertTrue(wearer.shines(500.0D) > 0.9D);
        wearer.tick(sight(0, 0.1D, true), 600.0D);
        assertTrue(wearer.glow(0.1D, 600.0D).filled() < 0.1D, "afterwards it is empty and has to fill up again");
        assertEquals(5.0D, wearer.glow(0.55D, 1000.0D).filled(), 0.05D);
    }

    @Test
    void othersAreSeenToSwitchItOnButNotIfTheyHaveJustComeIntoSight() {
        Wearer known = new Wearer(null, false);
        known.tick(sight(0, -1.0D, true), 99.0D);
        known.tick(sight(USUALLY, -1.0D, true), 100.0D);
        assertEquals(0.0D, known.sinceClick(100.0D), CLOSE);
        Wearer late = new Wearer(null, false);
        late.tick(sight(120, -1.0D, false), 100.0D);
        assertEquals(0.4D, late.left(100.0D), CLOSE);
        assertTrue(late.sinceClick(100.0D) >= GauntletMove.LENGTH);
        for (int tick = 101; tick <= 420; tick++) {
            known.tick(sight(Math.max(0, USUALLY - (tick - 100)), -1.0D, true), tick);
        }
        assertEquals(10.0D * (420.0D - 400.0D) / (COOLDOWN - USUALLY), known.glow(-1.0D, 420.0D).filled(), 0.05D);
    }

    @Test
    void usedOnceMoreWhileItLastsItBeginsAgain() {
        Wearer wearer = own(0, 200);
        wearer.clicks(InteractionHand.OFF_HAND, 200.0D);
        wearer.tick(sight(USUALLY, 0.0D, true), 201.0D);
        assertEquals(1.0D, wearer.left(201.0D), CLOSE);
        assertEquals(1.0D, wearer.sinceClick(201.0D), CLOSE);
        assertEquals(InteractionHand.OFF_HAND, wearer.hand());
    }
}
