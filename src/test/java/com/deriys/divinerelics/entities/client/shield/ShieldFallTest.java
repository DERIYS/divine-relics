package com.deriys.divinerelics.entities.client.shield;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When and where to somebody falls head first behind the Guardian Shield (GS-13). */
class ShieldFallTest {
    @Test
    void nobodyTurnsOverForAHarmlessDrop() {
        assertFalse(ShieldFall.isWorthIt(0.08D, 0.08D, 2.9D), "a step of three blocks");
        assertFalse(ShieldFall.isWorthIt(1.2D, 0.4D, 0.1D), "a jump");
        assertTrue(ShieldFall.isWorthIt(0.08D, 0.08D, 3.1D), "a little deeper");
        assertTrue(ShieldFall.isWorthIt(20.0D, 1.0D, 6.0D), "in the middle of a deep fall");
    }

    @Test
    void norRightAboveTheGround() {
        assertFalse(ShieldFall.isWorthIt(60.0D, 2.0D, 5.0D), "less than three ticks to go");
        assertTrue(ShieldFall.isWorthIt(60.0D, 2.0D, 6.5D));
    }

    @Test
    void lookingUpLoweringTheShieldOrLandingEndsIt() {
        ShieldFall fall = new ShieldFall();
        assertFalse(fall.follow(true, false, 0.5D, () -> 30.0D), "the shield is not held towards the ground");
        assertTrue(fall.follow(true, true, 0.6D, () -> 29.0D));
        assertFalse(fall.follow(true, false, 0.7D, () -> 28.0D), "looking up or lowering the shield");
        assertTrue(fall.follow(true, true, 0.8D, () -> 27.0D), "looking down again");
        assertTrue(fall.follow(true, true, 1.0D, () -> 0.5D), "goes on until the ground");
        assertFalse(fall.follow(false, true, 0.5D, () -> 0.0D), "landing");
        assertFalse(fall.follow(true, true, 0.1D, () -> 1.0D), "a hop after that is a new fall, and a harmless one");
    }

    @Test
    void theBodyPointsDownAndAheadButNeverAsideOrBackwards() {
        Vec3 down = new Vec3(0.0D, -1.0D, 0.0D);
        assertTrue(ShieldFall.heading(new Vec3(0.0D, -2.0D, 0.0D), 30.0F).distanceTo(down) < 1.0E-6D);
        assertTrue(ShieldFall.heading(new Vec3(0.0D, -2.0D, -0.5D), 0.0F).distanceTo(down) < 1.0E-6D, "moving backwards");
        assertTrue(ShieldFall.heading(new Vec3(0.5D, -2.0D, 0.0D), 0.0F).distanceTo(down) < 1.0E-6D, "moving aside");
        Vec3 ahead = ShieldFall.heading(new Vec3(0.0D, -1.0D, 0.5D), 0.0F);
        assertEquals(0.5D, ahead.z / -ahead.y, 1.0E-6D);
        Vec3 fast = ShieldFall.heading(new Vec3(0.0D, -0.1D, 0.6D), 0.0F);
        assertEquals(-40.0D, Math.toDegrees(Math.asin(fast.y)), 0.2D, "at least 40 degrees down");
    }
}
