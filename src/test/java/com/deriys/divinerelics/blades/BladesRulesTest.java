package com.deriys.divinerelics.blades;

import com.deriys.divinerelics.blades.BladesControl.Aim;
import com.deriys.divinerelics.blades.BladesControl.Buttons;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.sound.RelicSound;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules for the buttons, as the user decided them: streak, ready position, waiting times, letting go early, and the charge. */
class BladesRulesTest {
    private static final Buttons NOTHING = Buttons.NONE;
    private static final Buttons CLICK = new Buttons(true, 1, false, false, false);
    private static final Buttons HOLD_LEFT = new Buttons(true, 0, false, false, false);
    private static final Buttons HOLD_BOTH = new Buttons(true, 0, true, false, false);

    @BeforeAll
    static void settings() {
        CommentedConfig settings = CommentedConfig.inMemory();
        DivineRelicsCommonConfig.SPEC.correct(settings);
        DivineRelicsCommonConfig.SPEC.setConfig(settings);
    }

    /** Somebody who plays: what they press, whom they see, and what the server heard of it. */
    private static final class Play implements BladesControl.Eyes {
        private final BladesFight fight = new BladesFight(true);
        private final List<BladesAction.Type> sent = new ArrayList<>();
        private final BladesControl control = new BladesControl(this.fight, action -> this.sent.add(action.type()));
        private Aim aim;
        private boolean held;

        private void press(Buttons buttons) {
            this.control.tick(buttons, this);
        }

        private void wait(int ticks) {
            for (int i = 0; i < ticks; i++) {
                this.press(NOTHING);
            }
        }

        /** Holds the right button for one tick. */
        private void right(boolean sneak) {
            this.press(new Buttons(false, 0, true, !this.held, sneak));
            this.held = true;
        }

        private void release() {
            this.held = false;
        }

        private void untilReady() {
            for (int i = 0; this.fight.act() != null; i++) {
                assertTrue(i < 200, "the blades never get ready");
                this.press(NOTHING);
            }
        }

        /** All five cuts, each of them hits if there is somebody. */
        private void fiveCuts(boolean hitting) {
            this.press(CLICK);
            for (int i = 0; this.fight.act() != null; i++) {
                assertTrue(i < 200, "the five cuts never end");
                this.press(this.fight.act().isGoingBack() ? NOTHING : HOLD_LEFT);
                BladesFight.Act act = this.fight.act();
                if (hitting && act != null && act.passed(Timing.cutMiddle(act.cut()))) {
                    this.fight.cutHits(act.cut());
                }
            }
        }

        private void hook(boolean whole) {
            this.release();
            this.right(false);
            assertNotNull(this.fight.act(), "the hook should fly");
            BladesFight.Act act = this.fight.act();
            for (int i = 0; i < 200 && this.fight.act() == act; i++) {
                if (whole || act.time() < 11) {
                    this.right(false);
                } else {
                    this.release();
                    this.press(NOTHING);
                }
                if (act.passed(Timing.hookCuts(false, act.far()))) {
                    this.fight.hookHits();
                }
                if (act.letGo() == 0 && act.passed(Timing.secondCuts(false, act.far()))) {
                    this.fight.secondHits();
                }
            }
            this.release();
        }

        @Override
        public Aim aim(double reach) {
            return this.aim != null && this.aim.far() <= reach + 1.0D ? this.aim : null;
        }

        @Override
        public Vec3 place() {
            return Vec3.ZERO;
        }

        @Override
        public float yaw() {
            return 0.0F;
        }
    }

    @Test
    void oneClickIsOneCut() {
        Play play = new Play();
        play.press(CLICK);
        play.untilReady();
        assertEquals(List.of(BladesAction.Type.CUTS, BladesAction.Type.BACK), play.sent);
    }

    @Test
    void fiveClicksAreFiveCutsAndThenTheStreakIsOver() {
        Play play = new Play();
        int cuts = 0;
        for (int i = 0; i < 60; i++) {
            play.press(i % 6 == 0 && i < 48 ? CLICK : NOTHING);
            cuts = Math.max(cuts, play.fight.act() == null ? 0 : play.fight.act().cut());
        }
        assertEquals(5, cuts);
        assertEquals(1, play.sent.stream().filter(type -> type == BladesAction.Type.CUTS).count());
        assertEquals(4, play.sent.stream().filter(type -> type == BladesAction.Type.CUT).count());
    }

    @Test
    void aStreakThatWasStoppedBeginsAgainWithTheFirstCut() {
        Play play = new Play();
        play.press(CLICK);
        while (play.fight.act().time() < Timing.cutEnd(1)) {
            play.press(play.fight.act().time() == 6.0D ? CLICK : NOTHING);
        }
        assertEquals(2, play.fight.act().cut());
        play.untilReady();
        play.press(CLICK);
        assertEquals(1, play.fight.act().cut());
    }

    @Test
    void nothingNewBeginsBeforeTheBladesAreReady() {
        Play play = new Play();
        play.press(CLICK);
        while (!play.fight.act().isGoingBack()) {
            play.press(NOTHING);
        }
        BladesFight.Act back = play.fight.act();
        while (play.fight.act() == back && back.time() < back.duration() - 5) {
            play.press(CLICK);
            play.press(new Buttons(false, 0, true, true, false));
            play.press(new Buttons(false, 0, true, true, true));
        }
        assertEquals(back, play.fight.act());
        assertTrue(play.control.wasJustRefused());
    }

    /** The next click may come up to five ticks after a cut has ended. */
    @Test
    void aFinishedCutWaitsAMomentForTheNextClick() {
        Play play = new Play();
        play.press(CLICK);
        int waiting = 0;
        while (!play.fight.act().isGoingBack()) {
            play.press(NOTHING);
            waiting += play.fight.act().time() >= Timing.cutEnd(1) && !play.fight.act().isGoingBack() ? 1 : 0;
        }
        assertEquals(5, waiting);
    }

    @Test
    void eachAttackOnlyWaitsForItself() {
        Play play = new Play();
        play.aim = new Aim(7, 6.0D, false, 0.0F);
        play.hook(true);
        assertEquals(40, play.fight.hookWait());
        assertEquals(0, play.fight.wheelWait());
        play.right(false);
        assertNull(play.fight.act(), "a second hook has to wait");
        play.release();
        play.right(true);
        assertEquals(BladesFight.Kind.WHEEL, play.fight.act().kind);
        for (int i = 0; i < 20; i++) {
            play.right(true);
        }
        play.release();
        play.untilReady();
        assertEquals(60, play.fight.wheelWait());
        play.press(CLICK);
        assertEquals(BladesFight.Kind.CUTS, play.fight.act().kind);
        play.untilReady();
        play.wait(Math.max(play.fight.wheelWait(), play.fight.hookWait()));
        play.right(true);
        assertNotNull(play.fight.act());
    }

    @Test
    void whoeverKeepsHoldingTheButtonStartsAsSoonAsItIsPossible() {
        Play play = new Play();
        play.aim = new Aim(7, 6.0D, false, 0.0F);
        play.hook(true);
        int ticks = 0;
        do {
            play.right(false);
            ticks++;
        } while (play.fight.act() == null && ticks < 100);
        assertEquals(41, ticks);
    }

    @Test
    void whoeverLetsGoBeforeTheTargetArrivesGetsNoSecondCut() {
        Play play = new Play();
        play.aim = new Aim(7, 9.0D, false, 0.0F);
        play.hook(false);
        assertTrue(play.sent.contains(BladesAction.Type.LET_GO));
        assertEquals(0.0F, play.fight.charge());
        assertEquals(40, play.fight.hookWait());
    }

    /** SO-14 */
    @Test
    void eachOfTheFiveCutsHasASoundOfItsOwn() {
        assertEquals(List.of("blades_cut", "blades_cut_second", "blades_cut_third", "blades_cut_fourth", "blades_cut_last"), IntStream.rangeClosed(1, Timing.CUTS).mapToObj(cut -> RelicSound.ofCut(cut).id()).toList());
    }

    /** SO-14: while a finished cut waits for the next click, the time already goes on a little. */
    @Test
    void everyCutIsHeardHoweverLateItsClickComes() {
        for (int late = 0; late <= 4; late++) {
            Play play = new Play();
            play.press(CLICK);
            int heard = 0;
            int sounds = 0;
            int waited = 0;
            for (int i = 0; i < 150 && play.fight.act() != null; i++) {
                BladesFight.Act act = play.fight.act();
                int cut = act.cut();
                boolean waits = !act.isGoingBack() && cut < Timing.CUTS && act.time() >= Timing.cutEnd(cut);
                play.press(waits && waited++ == late ? CLICK : NOTHING);
                waited = act.cut() == cut ? waited : 0;
                if (act.cut() > heard && Timing.cutIsHeard(act.cut(), act.time(), Timing.WHOOSH_COMES)) {
                    heard = act.cut();
                    sounds++;
                }
            }
            assertEquals(Timing.CUTS, heard, "Set-up: all five cuts should follow, clicked " + late + " ticks late");
            assertEquals(Timing.CUTS, sounds, "sounds of five cuts, each clicked " + late + " ticks late");
        }
    }

    /** SO-14, for targets that are close, as well as for those that are far away. */
    @Test
    void theSoundsOfTheHookComeOneAfterTheOther() {
        for (boolean fly : new boolean[]{false, true}) {
            for (double far = 2.0D; far <= 14.0D; far++) {
                double[] moments = {4.0D, Timing.hookCuts(fly, far), Timing.jerks(fly, far), Timing.secondCuts(fly, far) - 2.0D, Timing.secondCuts(fly, far)};
                for (int i = 1; i < moments.length; i++) {
                    assertTrue(moments[i] > moments[i - 1], "sound " + i + " for a target " + far + " blocks away comes at " + moments[i] + ", the one before it at " + moments[i - 1]);
                }
            }
        }
    }

    /** SO-14 */
    @Test
    void theBladeOfTheWheelWhizzesPastOnceATurn() {
        int heard = 0;
        for (int tick = 1; tick <= Timing.LONGEST_SPIN; tick++) {
            heard += Timing.whizzesPast(tick - 1, tick) ? 1 : 0;
        }
        assertEquals(-Timing.spun(Timing.LONGEST_SPIN) / 360.0D, heard, 1.0D);
        assertFalse(Timing.whizzesPast(0.0D, 5.0D), "the blade has only just begun to turn");
    }

    @Test
    void heavyTargetsPullThePlayer() {
        Play play = new Play();
        play.aim = new Aim(7, 9.0D, true, 0.0F);
        play.right(false);
        assertEquals(BladesFight.Kind.FLY, play.fight.act().kind);
        play.aim = null;
        play.release();
        play.untilReady();
        play.wait(40);
        play.right(false);
        assertEquals(BladesFight.Kind.MISS, play.fight.act().kind);
    }

    @Test
    void theWheelStrikesWhenTheButtonIsLetGoOrByItself() {
        for (int hold : new int[]{4, 10, 25, 200}) {
            Play play = new Play();
            for (int i = 0; i < hold && (play.fight.act() == null || play.fight.act().letGo() == 0); i++) {
                play.right(true);
            }
            play.press(NOTHING);
            BladesFight.Act act = play.fight.act();
            assertEquals(hold < Timing.SHORTEST_SPIN, act.isStopped(), "held for " + hold);
            assertEquals(hold >= Timing.SHORTEST_SPIN, act.isStriking(), "held for " + hold);
            assertTrue(act.letGo() < Timing.LONGEST_SPIN);
            play.untilReady();
            assertEquals(hold < Timing.SHORTEST_SPIN ? 0 : 60, play.fight.wheelWait());
        }
    }

    /** "As soon as the mob is pulled and the player dealt damage with the hit to the mob it should be able to move freely, the same for the fire wheel [...] as soon as the blades hit the ground." */
    @Test
    void thePlayerIsFreeAsSoonAsTheBlowHasLanded() {
        for (boolean heavy : new boolean[]{false, true}) {
            for (double far : new double[]{3.0D, 8.0D, 14.0D}) {
                Play play = new Play();
                play.aim = new Aim(7, far, heavy, 0.0F);
                play.right(false);
                BladesFight.Act act = play.fight.act();
                while (play.fight.act() == act) {
                    assertEquals(act.time() >= Timing.secondCuts(heavy, act.far()), act.isFree(), "at " + act.time() + " of a hook over " + far);
                    play.right(false);
                }
            }
        }
        Play early = new Play();
        early.aim = new Aim(7, 8.0D, false, 0.0F);
        early.right(false);
        BladesFight.Act hook = early.fight.act();
        while (early.fight.act() == hook) {
            assertEquals(hook.letGo() > 0, hook.isFree(), "let go early, at " + hook.time());
            if (hook.time() < 12.0D) {
                early.right(false);
            } else {
                early.press(NOTHING);
            }
        }
        for (int hold : new int[]{4, 20}) {
            Play play = new Play();
            play.right(true);
            BladesFight.Act wheel = play.fight.act();
            for (int i = 0; play.fight.act() == wheel; i++) {
                assertEquals(wheel.letGo() > 0 && (wheel.isStopped() || wheel.time() >= Timing.strikes(wheel.letGo())), wheel.isFree(), "wheel at " + wheel.time());
                if (i < hold) {
                    play.right(true);
                } else {
                    play.press(NOTHING);
                }
            }
        }
        Play cuts = new Play();
        cuts.press(CLICK);
        while (cuts.fight.act() != null) {
            assertFalse(cuts.fight.act().isFree());
            cuts.press(NOTHING);
        }
    }

    /** "After hook or pull player can't attack for a second, they must be able to attack instantly after the final hit." */
    @Test
    void theNextAttackBeginsRightAfterTheLastBlowOfAHook() {
        for (boolean heavy : new boolean[]{false, true}) {
            for (double far : new double[]{3.0D, 8.0D, 14.0D}) {
                for (boolean wheel : new boolean[]{false, true}) {
                    Play play = new Play();
                    play.aim = new Aim(7, far, heavy, 0.0F);
                    play.right(false);
                    BladesFight.Act hook = play.fight.act();
                    while (!hook.isFree()) {
                        play.press(HOLD_BOTH);
                        assertEquals(hook, play.fight.act(), "nothing comes between the two blades");
                    }
                    play.fight.secondHits();
                    if (wheel) {
                        play.right(true);
                        play.press(NOTHING);
                        play.release();
                        play.right(true);
                    } else {
                        play.press(CLICK);
                    }
                    assertEquals(wheel ? BladesFight.Kind.WHEEL : BladesFight.Kind.CUTS, play.fight.act().kind, "after a hook over " + far);
                    assertTrue(play.fight.hookWait() > 35, "the hook rests from now on");
                    assertEquals(0.5F, play.fight.charge(), 0.001F, "the charge of the hook stays");
                }
            }
        }
    }

    @Test
    void anotherHookHasToWaitUntilTheBladesAreReady() {
        Play play = new Play();
        play.aim = new Aim(7, 8.0D, false, 0.0F);
        play.right(false);
        BladesFight.Act hook = play.fight.act();
        while (!hook.isFree()) {
            play.right(false);
        }
        play.release();
        play.right(false);
        assertEquals(hook, play.fight.act(), "the first hook is still on its way back");
        assertTrue(play.control.wasJustRefused());
        play.untilReady();
        assertEquals(40, play.fight.hookWait());
    }

    /** In how many ticks after a hook the next one is possible, with a click in between or without. */
    private static int untilTheNextHook(boolean click) {
        Play play = new Play();
        play.aim = new Aim(7, 8.0D, false, 0.0F);
        play.right(false);
        BladesFight.Act hook = play.fight.act();
        int ticks = 0;
        while (!hook.isFree()) {
            play.right(false);
            ticks++;
        }
        play.release();
        play.press(click ? CLICK : NOTHING);
        ticks++;
        assertEquals(click, play.fight.act() != hook);
        while (play.fight.act() == hook || play.fight.hookWait() > 0) {
            assertTrue(++ticks < 300, "the hook never gets ready");
            play.press(NOTHING);
        }
        return ticks;
    }

    @Test
    void aClickAfterTheHookDoesNotBringTheNextOneSooner() {
        assertEquals(untilTheNextHook(false), untilTheNextHook(true), 1);
    }

    /** Whoever clicks a moment before the second blade cuts does not click in vain, but nothing gets lost either. */
    @Test
    void aClickJustBeforeTheLastBlowCounts() {
        Play play = new Play();
        play.aim = new Aim(7, 8.0D, false, 0.0F);
        play.right(false);
        BladesFight.Act hook = play.fight.act();
        while (hook.time() < Timing.secondCuts(false, hook.far()) - 2.0D) {
            play.right(false);
        }
        play.press(new Buttons(true, 1, true, false, false));
        while (play.fight.act() == hook) {
            assertTrue(hook.time() < Timing.secondCuts(false, hook.far()) + 1.0D, "the cuts should begin right after the second blade");
            play.right(false);
        }
        assertTrue(hook.isFree());
        assertEquals(BladesFight.Kind.CUTS, play.fight.act().kind);
    }

    // ---------------------------------------------------------------- the charge

    @Test
    void twoTimesFiveCutsChargeTheBladesStepByStep() {
        Play play = new Play();
        play.fiveCuts(true);
        assertEquals(0.5F, play.fight.charge(), 0.001F);
        assertFalse(play.fight.isCharged());
        play.press(CLICK);
        while (play.fight.act().time() < 6) {
            play.press(NOTHING);
        }
        play.fight.cutHits(1);
        assertEquals(0.6F, play.fight.charge(), 0.001F);
        play.untilReady();
        assertEquals(0.5F, play.fight.charge(), 0.001F, "a streak that was stopped adds nothing");
        play.fiveCuts(true);
        assertTrue(play.fight.isCharged());
    }

    @Test
    void fiveCutsAndOnePullChargeTheBladesButTwoPullsDoNot() {
        Play play = new Play();
        play.aim = new Aim(7, 6.0D, false, 0.0F);
        play.hook(true);
        assertEquals(0.5F, play.fight.charge(), 0.001F);
        play.wait(40);
        play.hook(true);
        assertFalse(play.fight.isCharged());
        play.fiveCuts(true);
        assertTrue(play.fight.isCharged());
    }

    /** "Make the charge go away if the player doesn't make any new hits to living entities": it stays for 5 seconds, "the fire goes out completely after another 5 seconds". */
    @Test
    void withoutNewHitsTheFireGoesOut() {
        Play play = new Play();
        play.fiveCuts(true);
        for (float charge : new float[]{0.5F, 1.0F}) { // however much there is, it takes the same time
            play.fight.showCharge(charge, charge == 1.0F);
            play.fight.hurtSomebody();
            play.wait(100);
            assertEquals(charge, play.fight.charge(), 0.001F, "it stays for five seconds");
            play.wait(50);
            assertEquals(charge / 2.0F, play.fight.charge(), 0.001F, "half of it is left in the middle");
            assertFalse(play.fight.isCharged());
            play.wait(49);
            assertTrue(play.fight.charge() > 0.0F, "it is not out yet");
            play.wait(1);
            assertEquals(0.0F, play.fight.charge(), "after five more seconds it is out");
            play.wait(300);
            assertEquals(0.0F, play.fight.charge(), "and it stays out");
        }
        play.fiveCuts(true);
        assertEquals(0.5F, play.fight.charge(), 0.001F, "later it can be lit again");
    }

    @Test
    void aNewHitStopsTheFireFromGoingOut() {
        Play play = new Play();
        play.fight.showCharge(1.0F, true);
        play.wait(130);
        float left = play.fight.charge();
        assertEquals(0.7F, left, 0.001F);
        play.fight.hurtSomebody();
        play.wait(100);
        assertEquals(left, play.fight.charge(), 0.001F);
        play.wait(100);
        assertEquals(0.0F, play.fight.charge());
    }

    @Test
    void aHitAgainstThePlayerTakesTheWholeCharge() {
        Play play = new Play();
        play.fiveCuts(true);
        play.fiveCuts(true);
        assertTrue(play.fight.isCharged());
        play.fight.loseCharge();
        assertEquals(0.0F, play.fight.charge());
    }

    @Test
    void cutsIntoTheAirChargeNothing() {
        Play play = new Play();
        play.fiveCuts(false);
        play.fiveCuts(false);
        assertEquals(0.0F, play.fight.charge());
    }

    /** A blade that hits is held back for a moment, but the streak goes on. */
    @Test
    void aBladeThatHitsIsHeldBackForAMoment() {
        Play miss = new Play();
        Play hit = new Play();
        for (Play play : List.of(miss, hit)) {
            play.press(CLICK);
        }
        for (int i = 0; i < 7; i++) {
            miss.press(NOTHING);
            hit.press(NOTHING);
            if (i == 5) {
                assertTrue(hit.fight.cutHits(1));
                assertFalse(hit.fight.cutHits(1));
            }
        }
        assertEquals(miss.fight.act().time() - 0.66D, hit.fight.act().time(), 0.001D);
    }
}
