package com.deriys.divinerelics.boss;

import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** GB-1: the way of a boss to its enemy, made longer or shorter. */
class ApproachTest {
    private static final BossFlight FLIGHT = BossFlight.of(0.5D, 1.5D, 2.0D);
    /** Six blocks ahead and up to two blocks high, in one second. */
    private static final BossMove LEAP = BossMove.of("leap", 2.0D).flies(FLIGHT).way(new double[]{0.5D, 0.0D, 0.0D}, new double[]{1.0D, 3.0D, 2.0D}, new double[]{1.5D, 6.0D, 0.0D});
    /** One that turns on the spot in the animation. */
    private static final BossMove STANDS = BossMove.of("stands", 2.0D).flies(FLIGHT).way(new double[]{0.5D, 0.0D, 0.0D}, new double[]{1.5D, 0.0D, 0.0D});

    @Test
    void itEndsWhereItShould() {
        for (BossMove move : new BossMove[]{LEAP, STANDS}) {
            for (double blocks : new double[]{1.0D, 4.0D, 6.0D, 14.0D}) {
                Vec3 end = new Approach(new Vec3(100.0D, 64.0D, -50.0D), 0.0D, blocks, 1.0D).at(move, FLIGHT, FLIGHT.to());
                assertEquals(100.0D, end.x, 1.0E-6D, move + " " + blocks);
                assertEquals(65.0D, end.y, 1.0E-6D, move + " " + blocks);
                assertEquals(-50.0D + blocks, end.z, 1.0E-6D, move + " " + blocks);
            }
        }
    }

    @Test
    void itFliesTheWayItIsPointed() {
        Vec3 end = new Approach(Vec3.ZERO, 90.0D, 5.0D, 0.0D).at(LEAP, FLIGHT, FLIGHT.to()); // a yaw of 90 degrees looks west
        assertEquals(-5.0D, end.x, 1.0E-6D);
        assertEquals(0.0D, end.z, 1.0E-6D);
    }

    @Test
    void itNeverGoesBackOnItsWay() {
        for (BossMove move : new BossMove[]{LEAP, STANDS}) {
            for (double blocks : new double[]{1.0D, 3.0D, 6.0D, 16.0D}) {
                Approach approach = new Approach(Vec3.ZERO, 0.0D, blocks, 0.0D);
                double before = 0.0D;
                for (double tick = FLIGHT.from(); tick <= FLIGHT.to(); tick += 0.25D) {
                    double now = approach.at(move, FLIGHT, tick).z;
                    assertTrue(now >= before - 1.0E-6D, move + " over " + blocks + " blocks goes back at tick " + tick);
                    before = now;
                }
            }
        }
    }

    @Test
    void itKeepsTheHeightOfItsAnimation() {
        assertEquals(66.0D, new Approach(new Vec3(0.0D, 64.0D, 0.0D), 0.0D, 12.0D, 0.0D).at(LEAP, FLIGHT, 20.0D).y, 1.0E-6D);
    }

    @Test
    void shortFlightsAreAimedBeforeTheyBegin() {
        assertEquals(27, BossFlight.of(0.5D, 1.5D, 2.0D).lock());
        assertEquals(10, BossFlight.of(0.5D, 0.7D, 2.0D).lock());
    }
}
