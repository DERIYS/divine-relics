package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.entities.client.render.Hold;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shield through one's own eyes: x is to the right, y up, and z towards the player. The shield faces +x in its model. */
class ShieldInFrontTest {
    private static final ItemTransform SETTINGS = new ItemTransform(new Vector3f(0.0F, 90.0F, 0.0F), new Vector3f(-0.5F / 16.0F, -0.5F / 16.0F, 2.75F / 16.0F), new Vector3f(0.8F, 0.8F, 0.8F));

    private static Hold at(ShieldMotion motion, double tick, float side) {
        return ShieldInFront.hold(Hold.usual(SETTINGS, side), ShieldPose.of(motion.at(tick)), side, 0.0F, 0.0D);
    }

    private static Vec3 face(Hold hold) {
        return hold.direction(1.0D, 0.0D, 0.0D);
    }

    @Test
    void aRaisedShieldIsWhereTheGameHoldsIt() {
        for (float side : new float[]{1.0F, -1.0F}) {
            Hold usual = Hold.usual(SETTINGS, side);
            Hold raised = at(ShieldMotion.RAISE, ShieldMotion.RAISE.length(), side);
            assertTrue(usual.place().distanceTo(raised.place()) < 1.0E-4D);
            assertTrue(face(usual).distanceTo(face(raised)) < 1.0E-3D);
            assertEquals(usual.scale(), raised.scale());
        }
    }

    /** It would be against all physics if the edge or the back of the shield struck the weapon. */
    @Test
    void theFaceStrikesTheWeaponAsideToTheSideOfTheArm() {
        for (float side : new float[]{1.0F, -1.0F}) {
            for (double tick = 1.2D; tick < 2.8D; tick += 0.1D) {
                Hold now = at(ShieldMotion.PARRY, tick, side);
                Vec3 way = at(ShieldMotion.PARRY, tick + 0.1D, side).place().subtract(now.place());
                double outward = side * (side > 0.0F ? face(now) : face(now).scale(-1.0D)).x; // the left shield is turned the other way round in its settings
                assertTrue(side * way.x > 0.0D, "it goes outward at " + tick);
                assertTrue(outward > 0.1D, "its face looks outward at " + tick + ", but by " + outward);
            }
        }
    }

    @Test
    void theForearmLiesBehindTheShieldAndComesFromBelow() {
        for (float side : new float[]{1.0F, -1.0F}) {
            for (double tick = 1.0D; tick < 5.0D; tick += 0.2D) {
                Hold hold = at(ShieldMotion.PARRY, tick, side);
                ShieldInFront.Arm arm = ShieldInFront.Arm.in(hold, side, 0.0F);
                Vec3 along = arm.turn().apply(0.0D, 1.0D, 0.0D);
                assertTrue(along.y > 0.6D, "from the elbow up to the hand at " + tick + ", but " + along);
                assertEquals(1.0D, along.length(), 1.0E-3D);
                assertTrue(arm.hand().distanceTo(hold.place()) < 0.25D, "in the strap at " + tick);
            }
        }
    }

    @Test
    void inAFallTheShieldIsStretchedOutAhead() {
        for (float side : new float[]{1.0F, -1.0F}) {
            Hold usual = Hold.usual(SETTINGS, side);
            Hold falling = ShieldInFront.hold(usual, ShieldPose.of(ShieldMotion.RAISE.at(9.0D)), side, 1.0F, 3.0D);
            assertTrue(falling.place().z < usual.place().z - 0.4D, "farther ahead");
            assertTrue(Math.abs(falling.place().x) < Math.abs(usual.place().x), "nearer to the middle");
            Vec3 along = ShieldInFront.Arm.in(falling, side, 1.0F).turn().apply(0.0D, 1.0D, 0.0D);
            assertTrue(along.z < -0.6D, "the arm points ahead, but " + along);
        }
    }
}
