package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.electronwill.nightconfig.core.CommentedConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.deriys.divinerelics.runic.RunicAttack.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules of the runic attacks as their owner's own client plays them: keys, waiting, and when the player is free again. */
class RunicRulesTest {
    private static final RunicControl.Buttons LIGHT = new RunicControl.Buttons(true, false, true);
    private static final RunicControl.Buttons HEAVY = new RunicControl.Buttons(false, true, true);
    private static final RunicControl.Buttons HOLDS = new RunicControl.Buttons(false, false, true);

    private final List<RunicAction> sent = new ArrayList<>();
    private final RunicFight fight = new RunicFight();
    private final RunicControl control = new RunicControl(this.fight, this.sent::add);

    @BeforeAll
    static void settings() {
        CommentedConfig settings = CommentedConfig.inMemory();
        DivineRelicsCommonConfig.SPEC.correct(settings);
        DivineRelicsCommonConfig.SPEC.setConfig(settings);
    }

    private void tick(RunicControl.Buttons buttons, RunicAttack light, RunicAttack heavy) {
        this.control.tick(buttons, light, heavy, true, 0.0F);
    }

    private void ticks(int count, RunicControl.Buttons buttons, RunicAttack light, RunicAttack heavy) {
        for (int i = 0; i < count; i++) {
            this.tick(buttons, light, heavy);
        }
    }

    /** How many ticks after its beginning an attack lets go of the player. */
    private static int freeAfter(RunicAttack attack) {
        RunicFight fight = new RunicFight();
        fight.follow(RunicAction.begin(attack), 0.0F);
        fight.tick(0.0F);
        while (fight.isBusy()) {
            fight.tick(0.0F);
        }
        return (int) fight.act().time();
    }

    /** "as soon as ...": the last thing that hurts somebody, and then the player is free within a tenth of a second. */
    @Test
    void letsThePlayerGoAsSoonAsItsWorkIsDone() {
        assertEquals(81, freeAfter(WRATH_OF_THE_FROST_ANCIENT), "right after the last blast");
        assertEquals(36, freeAfter(STRIKE_OF_THE_UTGARD), "right after the second crescent");
        assertEquals(48, freeAfter(IVALDIS_ANVIL), "as soon as the axe is pulled from the ground");
        assertEquals(98, freeAfter(BREATH_OF_THAMUR), "right after the last gust");
        assertEquals(20, freeAfter(HULDRA_CHARGE), "at the latest when the charge ends without an enemy");
        assertEquals(47, freeAfter(THRUST_OF_A_THOUSAND_SOLDIERS), "after the final hit");
        assertEquals(34, freeAfter(ARTILLERY_OF_THE_ANCIENTS), "as soon as the spear is back in the hand");
        assertEquals(47, freeAfter(FINGER_OF_RUIN), "as soon as the whirlwind is there");
        assertEquals(62, freeAfter(CYCLONE_OF_CHAOS), "after the last turn");
        assertEquals(32, freeAfter(HELIOS_FLARE), "when the flare is fired");
        assertEquals(36, freeAfter(NEMEAN_CRUSH), "as soon as the crush happened");
        assertEquals(48, freeAfter(METEORIC_SLAM), "as soon as the meteors start falling");
        assertEquals(41, freeAfter(THUNDERS_DRUM), "after the last blow");
        assertEquals(32, freeAfter(RIFT_OF_THRUDHEIM), "as soon as the wave is on its way");
        assertEquals(45, freeAfter(HUNT_OF_MJOLNIR), "as soon as the hammer is back in the hand");
        assertEquals(59, freeAfter(FALLEN_STAR), "as soon as the hammer is back in the hand");
        assertEquals(17, freeAfter(THUNDERCLAP), "right after the clap");
        assertEquals(68, freeAfter(EYE_OF_THE_STORM), "after the last blow");
    }

    @Test
    void someAttacksLetThePlayerWalkSlowly() {
        for (RunicAttack attack : RunicAttack.values()) {
            assertTrue(attack == HUNT_OF_MJOLNIR || attack.slow(0.0D) >= 0.0D && attack.slow(0.0D) < 0.5D, attack.toString());
        }
        assertTrue(CYCLONE_OF_CHAOS.slow(0.0D) > 0.0D && HELIOS_FLARE.slow(0.0D) > 0.0D && ARTILLERY_OF_THE_ANCIENTS.slow(0.0D) > 0.0D);
    }

    /** With an empty hand there is nothing that holds the player back. */
    @Test
    void thePlayerIsFasterWhileTheHammerIsAway() {
        assertEquals(0.15D, FALLEN_STAR.slow(16.0D));
        assertEquals(0.55D, FALLEN_STAR.slow(20.0D));
        assertEquals(1.0D, FALLEN_STAR.slow(50.0D));
        assertEquals(0.4D, EYE_OF_THE_STORM.slow(40.0D));
        assertEquals(0.0D, EYE_OF_THE_STORM.slow(62.0D), "they stand still for the last blow");
    }

    /** They walk, run, jump and turn as always from its first tick on. All the others hold the player until their work is done. */
    @Test
    void onlyTheHuntDoesNotHoldThePlayer() {
        for (RunicAttack attack : RunicAttack.values()) {
            RunicFight fight = new RunicFight();
            fight.follow(RunicAction.begin(attack), 0.0F);
            fight.tick(90.0F);
            fight.tick(90.0F);
            assertEquals(attack == HUNT_OF_MJOLNIR, fight.act().yaw() == 90.0F, attack + " turns with the player at once");
            while (fight.isBusy()) {
                assertEquals(attack != HUNT_OF_MJOLNIR, fight.act().holdsFeet(), attack + " at " + fight.act().time());
                assertTrue(attack != HUNT_OF_MJOLNIR || attack.slow(fight.act().time()) == 1.0D, "at " + fight.act().time());
                fight.tick(90.0F);
            }
            assertFalse(fight.act().holdsFeet(), attack + " when its work is done");
        }
    }

    @Test
    void theChargeEndsWhenItHits() {
        this.tick(LIGHT, HULDRA_CHARGE, FINGER_OF_RUIN);
        this.ticks(16, HOLDS, HULDRA_CHARGE, FINGER_OF_RUIN);
        assertTrue(this.fight.isBusy());
        this.fight.act().lands();
        assertFalse(this.fight.isBusy());
        this.tick(HOLDS, HULDRA_CHARGE, FINGER_OF_RUIN);
        assertEquals(HULDRA_CHARGE.cooldown(), this.fight.wait(HULDRA_CHARGE));
    }

    @Test
    void lightAndHeavyRestEachForItselfAndForEveryWeapon() {
        this.tick(LIGHT, STRIKE_OF_THE_UTGARD, IVALDIS_ANVIL);
        this.ticks(60, HOLDS, STRIKE_OF_THE_UTGARD, IVALDIS_ANVIL);
        assertNull(this.fight.act());
        assertTrue(this.fight.wait(STRIKE_OF_THE_UTGARD) > 200);
        assertEquals(this.fight.wait(STRIKE_OF_THE_UTGARD), this.fight.wait(WRATH_OF_THE_FROST_ANCIENT), "another rune does not shorten it");
        assertEquals(0, this.fight.wait(IVALDIS_ANVIL));
        assertEquals(0, this.fight.wait(HELIOS_FLARE));
        this.tick(LIGHT, STRIKE_OF_THE_UTGARD, IVALDIS_ANVIL);
        assertNull(this.fight.act());
        assertTrue(this.control.wasJustRefused());
        this.tick(HEAVY, STRIKE_OF_THE_UTGARD, IVALDIS_ANVIL);
        assertEquals(IVALDIS_ANVIL, this.fight.act().attack());
    }

    @Test
    void theNextAttackMayFollowAsSoonAsThePlayerIsFree() {
        this.tick(LIGHT, STRIKE_OF_THE_UTGARD, IVALDIS_ANVIL);
        this.ticks(20, HEAVY, STRIKE_OF_THE_UTGARD, IVALDIS_ANVIL);
        assertEquals(STRIKE_OF_THE_UTGARD, this.fight.act().attack(), "not in the middle of another one");
        this.ticks(17, HEAVY, STRIKE_OF_THE_UTGARD, IVALDIS_ANVIL);
        assertEquals(IVALDIS_ANVIL, this.fight.act().attack());
        assertTrue(this.fight.wait(STRIKE_OF_THE_UTGARD) > 0, "the first one rests all the same");
    }

    @Test
    void theBeamEndsWhenTheButtonIsLetGoButNotTooSoon() {
        this.tick(LIGHT, WRATH_OF_THE_FROST_ANCIENT, IVALDIS_ANVIL);
        this.ticks(25, RunicControl.Buttons.NONE, WRATH_OF_THE_FROST_ANCIENT, IVALDIS_ANVIL);
        assertEquals(25, this.fight.act().time());
        this.ticks(10, RunicControl.Buttons.NONE, WRATH_OF_THE_FROST_ANCIENT, IVALDIS_ANVIL);
        assertTrue(this.fight.act().time() > RunicAct.BEAM_ENDS);
        assertEquals(List.of(RunicAction.Type.BEGIN, RunicAction.Type.LET_GO), this.sent.stream().map(RunicAction::type).toList());
    }

    /** Something heavy can not follow the eyes at once, and whoever is free turns as they like. */
    @Test
    void theAttackTurnsSlowerThanTheEyes() {
        RunicFight turning = new RunicFight();
        turning.follow(RunicAction.begin(METEORIC_SLAM), 0.0F);
        for (int i = 0; i < 20; i++) {
            turning.tick(90.0F);
        }
        assertEquals(30.0D, turning.act().yaw(), 0.1D);
        for (int i = 0; i < 30; i++) {
            turning.tick(90.0F);
        }
        assertEquals(90.0D, turning.act().yaw(), 0.1D);
    }

    @Test
    void whatTheServerRefusesCostsNothing() {
        this.tick(HEAVY, STRIKE_OF_THE_UTGARD, IVALDIS_ANVIL);
        this.fight.follow(RunicAction.RESET, 0.0F);
        assertNull(this.fight.act());
        assertEquals(0, this.fight.wait(IVALDIS_ANVIL));
    }

    @Test
    void everyWeaponHasTwoOfEachKindAndTheHammerThree() {
        for (RunicAttack.Weapon weapon : RunicAttack.Weapon.values()) {
            int each = weapon == RunicAttack.Weapon.MJOLNIR ? 3 : 2;
            assertEquals(each, weapon.attacks(false).size(), weapon.toString());
            assertEquals(each, weapon.attacks(true).size(), weapon.toString());
        }
        for (RunicAttack attack : RunicAttack.values()) {
            int seconds = attack.cooldown() / 20;
            assertTrue(attack.heavy ? seconds >= 30 && seconds <= 60 : seconds >= 10 && seconds <= 15, attack + " rests for " + seconds + " seconds");
        }
    }
}
