package com.deriys.divinerelics.gauntlet;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which way somebody dodges (promise HG-10). */
class DodgeWayTest {
    private static final Vec3 BLOW = new Vec3(0.0D, 0.0D, 1.0D);
    private static final Vec3 WALKS = new Vec3(0.6D, 0.0D, -0.8D);

    @Test
    void whoeverWalksGoesOnFirstOfAllAndBackLastOfAll() {
        List<Vec3> ways = DodgeWay.directions(WALKS, BLOW, true);
        assertEquals(16, ways.size());
        assertEquals(WALKS, ways.get(0));
        assertEquals(-1.0D, ways.get(15).dot(WALKS), 1.0E-9D);
        for (int i = 1; i < ways.size(); i++) {
            assertEquals(1.0D, ways.get(i).length(), 1.0E-9D);
            assertTrue(ways.get(i).dot(WALKS) <= ways.get(i - 1).dot(WALKS) + 1.0E-9D, "direction " + i + " is closer to where they walk than the one before");
        }
    }

    @Test
    void whoeverStandsGoesStraightAsideThenBackAndOnlyThenTowardsTheAttacker() {
        for (boolean left : new boolean[]{true, false}) {
            List<Vec3> ways = DodgeWay.directions(null, BLOW, left);
            assertEquals(left ? 1.0D : -1.0D, ways.get(0).x, 1.0E-9D);
            assertEquals(left ? -1.0D : 1.0D, ways.get(1).x, 1.0E-9D);
            boolean ahead = false;
            for (Vec3 way : ways) {
                boolean towards = way.dot(BLOW) < -1.0E-9D;
                assertTrue(towards || !ahead, "back again after a direction towards the attacker");
                ahead = towards;
                assertTrue(way.dot(BLOW) > -0.95D, "straight at the attacker");
            }
        }
    }

    @Test
    void aSneakingPlayerWalksEvenIfTheirMessagesComeUnevenly() {
        Walking walking = new Walking(Vec3.ZERO);
        double z = 0.0D;
        for (int tick = 0; tick < 12; tick++) {
            z += tick % 2 == 0 ? 0.0D : 0.13D;
            walking.moved(new Vec3(0.0D, 0.0D, z));
            if (tick > 5) {
                assertNotNull(walking.direction(), "tick " + tick);
                assertEquals(1.0D, walking.direction().z, 1.0E-9D);
            }
        }
    }

    @Test
    void whoeverStopsStandsAfterAQuarterOfASecond() {
        Walking walking = new Walking(Vec3.ZERO);
        double x = 0.0D;
        for (int tick = 0; tick < 10; tick++) {
            walking.moved(new Vec3(x += 0.26D, 0.0D, 0.0D));
        }
        assertNotNull(walking.direction());
        for (int tick = 0; tick < 5; tick++) {
            walking.moved(new Vec3(x, 0.0D, 0.0D));
        }
        assertNull(walking.direction());
    }

    @Test
    void afterADodgeTheyGoOnWalkingUntilTheirGameHasAnswered() {
        Walking walking = new Walking(Vec3.ZERO);
        double x = 0.0D;
        for (int tick = 0; tick < 10; tick++) {
            walking.moved(new Vec3(x += 0.26D, 0.0D, 0.0D));
        }
        Vec3 there = new Vec3(x, 0.0D, 1.5D);
        walking.isPutAt(there);
        for (int tick = 0; tick < 6; tick++) {
            walking.moved(there);
            assertEquals(new Vec3(1.0D, 0.0D, 0.0D), walking.direction(), "the dodge itself is no walking, and neither is it a rest");
        }
        for (int tick = 0; tick < 8; tick++) {
            walking.moved(there);
        }
        assertNull(walking.direction(), "but whoever really stands there does not go on forever");
    }

    @Test
    void whoeverStopsAmongManyAttackersStandsAfterTwoDodges() {
        Walking walking = new Walking(Vec3.ZERO);
        double x = 0.0D;
        for (int tick = 0; tick < 10; tick++) {
            walking.moved(new Vec3(x += 0.26D, 0.0D, 0.0D));
        }
        int ticks = 0;
        for (; walking.direction() != null && ticks < 200; ticks++) {
            if (ticks % 5 == 0) {
                walking.isPutAt(new Vec3(x += 1.0D, 0.0D, 0.0D)); // a hit every quarter of a second
            }
            walking.moved(new Vec3(x, 0.0D, 0.0D));
        }
        assertTrue(ticks < 20, "they went on for " + ticks + " ticks");
    }

    @Test
    void jumpingUpAndBeingTeleportedIsNoWalking() {
        Walking walking = new Walking(Vec3.ZERO);
        walking.moved(new Vec3(0.0D, 0.42D, 0.0D));
        walking.moved(new Vec3(300.0D, 0.75D, 0.0D));
        assertNull(walking.direction());
    }
}
