package com.deriys.divinerelics.entities.client.render;

import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Seen from the player's eyes x is to the right, y up, and z towards the player. */
class HoldTest {
    /** In the model of the hammer the head is at the upper end of the handle, and the wide sides of the head look along z. */
    private static final Vec3 HEAD = new Vec3(0.0D, 1.0D, 0.0D);
    private static final Vec3 WIDE_SIDE = new Vec3(0.0D, 0.0D, 1.0D);

    private static Vec3 turned(Hold hold, Vec3 way) {
        Vector3f result = new Vector3f(way);
        result.transform(hold.turn());
        return new Vec3(result);
    }

    @Test
    void theHeadGoesFirstInADive() {
        for (float side : new float[]{1.0F, -1.0F}) {
            Vec3 head = turned(Hold.inDive(0.0F, 0.0F, side), HEAD);
            assertTrue(head.z < -0.95D, "away from the player, but was " + head);
            assertTrue(head.x * side < 0.0D, "a little towards the middle of the view, but was " + head);
        }
    }

    @Test
    void theWideSidesLookToTheLeftAndRight() {
        for (float lower : new float[]{0.0F, 20.0F, 40.0F}) {
            Vec3 wide = turned(Hold.inDive(lower, 0.0F, 1.0F), WIDE_SIDE);
            assertTrue(Math.abs(wide.x) > 0.95D, "to the side, but was " + wide);
        }
    }

    @Test
    void itPointsToWhereTheDiveGoes() {
        assertTrue(turned(Hold.inDive(40.0F, 0.0F, 1.0F), HEAD).y < turned(Hold.inDive(0.0F, 0.0F, 1.0F), HEAD).y - 0.2D, "lower if the player looks too high");
        double straight = turned(Hold.inDive(0.0F, 0.0F, 1.0F), HEAD).x;
        assertTrue(turned(Hold.inDive(0.0F, 10.0F, 1.0F), HEAD).x > straight + 0.1D, "farther to the right in a curve to the right");
    }

    @Test
    void movesFromOneHoldToTheOtherTheShortWay() {
        Hold from = new Hold(new Vec3(1.0D, 0.0D, 0.0D), Vector3f.XP.rotationDegrees(10.0F), 1.0F);
        Quaternion same = Vector3f.XP.rotationDegrees(50.0F);
        same.mul(-1.0F); // the same turn, written the other way round
        Hold middle = from.towards(new Hold(new Vec3(0.0D, 1.0D, 0.0D), same, 2.0F), 0.5F);
        assertEquals(1.5F, middle.scale(), 1.0E-4F);
        assertEquals(0.5D, middle.place().x, 1.0E-4D);
        assertEquals(Math.cos(Math.toRadians(30.0D)), turned(middle, HEAD).y, 0.01D); // Minecraft rounds a little
    }
}
