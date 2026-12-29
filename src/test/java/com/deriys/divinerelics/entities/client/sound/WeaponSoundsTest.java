package com.deriys.divinerelics.entities.client.sound;

import com.deriys.divinerelics.entities.client.sound.WeaponSounds.Way;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

/** SO-6: which loop belongs to what, and when something rushes past. */
class WeaponSoundsTest {
    @Test
    void whatAWeaponDoes() {
        assertEquals(Way.FLIES, WeaponSounds.way(false, false, false, 3.0D));
        assertEquals(Way.RESTS, WeaponSounds.way(false, false, false, 0.0D));
        assertEquals(Way.TUMBLES, WeaponSounds.way(false, true, false, 1.0D));
        assertEquals(Way.FALLS, WeaponSounds.way(false, true, true, 1.0D));
        assertEquals(Way.COMES_BACK, WeaponSounds.way(true, true, true, 0.0D), "called in the middle of a bounce it comes back at once");
    }

    @ParameterizedTest
    @EnumSource(Way.class)
    void onlyAWeaponThatRestsIsSilent(Way way) {
        assertEquals(way == Way.RESTS, WeaponSounds.hammerLoop(way) == null);
        assertEquals(way == Way.RESTS, WeaponSounds.axeLoop(way) == null);
        if (way != Way.RESTS) {
            assertTrue(WeaponSounds.hammerLoop(way).id().startsWith("mjolnir_") && WeaponSounds.hammerLoop(way).id().endsWith("_loop"));
            assertTrue(WeaponSounds.axeLoop(way).id().startsWith("leviathan_") && WeaponSounds.axeLoop(way).id().endsWith("_loop"));
        }
    }

    @Test
    void everyPartOfAFlightHasItsOwnWind() {
        assertEquals(RelicSound.MJOLNIR_PULL_LOOP, PlayerSounds.ofFlight(HammerFlight.Kind.PULL));
        assertEquals(RelicSound.MJOLNIR_SAIL_LOOP, PlayerSounds.ofFlight(HammerFlight.Kind.SAIL));
        assertEquals(RelicSound.MJOLNIR_DIVE_LOOP, PlayerSounds.ofFlight(HammerFlight.Kind.DIVE));
    }

    // ---------------------------------------------------------------- past somebody's ears

    /** In which tick it is noticed, if it flies along z with two blocks a tick, so far beside the ear, which is 30 blocks ahead. */
    private static int noticed(double aside, double speed) {
        FlyPast past = new FlyPast();
        int noticed = -1;
        for (int tick = 0; tick < 40; tick++) {
            if (past.isNow(new Vec3(aside, 0.0D, speed * tick), new Vec3(0.0D, 0.0D, speed), new Vec3(0.0D, 0.0D, 30.0D))) {
                assertEquals(-1, noticed, "it is heard twice");
                noticed = tick;
            }
        }
        return noticed;
    }

    @Test
    void whatRushesPastIsHeardAMomentBeforeItIsClosest() {
        assertEquals(15 - (int) FlyPast.LEAD, noticed(2.0D, 2.0D));
        assertEquals(-1, noticed(6.0D, 2.0D), "too far away");
        assertEquals(-1, noticed(0.3D, 2.0D), "it hits, and that has a sound of its own");
        assertEquals(-1, noticed(2.0D, 0.2D), "it only creeps");
    }

    @Test
    void onItsWayBackItIsHeardOnceMore() {
        FlyPast past = new FlyPast();
        Vec3 ear = new Vec3(2.0D, 0.0D, 6.0D);
        assertTrue(past.isNow(Vec3.ZERO, new Vec3(0.0D, 0.0D, 2.0D), ear));
        assertFalse(past.isNow(new Vec3(0.0D, 0.0D, 12.0D), new Vec3(0.0D, 0.0D, -2.0D), ear));
        past.again();
        assertTrue(past.isNow(new Vec3(0.0D, 0.0D, 12.0D), new Vec3(0.0D, 0.0D, -2.0D), ear));
    }
}
