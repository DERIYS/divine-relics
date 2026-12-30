package com.deriys.divinerelics.leviathan;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How somebody leans in the ice. */
class StanceTest {
    @Test
    void theHeadGoesWhereTheBlowGoes() {
        for (float yaw : new float[]{0.0F, 90.0F, -135.0F}) {
            Stance stance = Stance.leaning(new Vec3(3, 5, 7), yaw, 8.0, 0.2);
            Vec3 head = stance.at(new Vec3(0, 1.8, 0)).subtract(3, 5, 7);
            assertTrue(head.dot(Stance.ahead(yaw)) > 0.2, "it leans the wrong way: " + head);
            assertEquals(0.0, head.cross(Stance.ahead(yaw)).y, 1.0E-9);
        }
    }

    @Test
    void theHeelStaysOnTheGround() {
        Stance stance = Stance.leaning(Vec3.ZERO, 30.0F, 8.0, 0.2);
        Vec3 heel = Stance.ahead(30.0F).scale(0.2);
        assertEquals(0.0, stance.at(heel).distanceTo(heel), 1.0E-9);
    }

    @Test
    void insideIsTheWayBack() {
        Stance stance = Stance.leaning(new Vec3(1, 2, 3), 77.0F, 9.0, 0.3);
        Vec3 place = new Vec3(0.4, 1.1, -0.2);
        assertEquals(0.0, stance.inside(stance.at(place)).distanceTo(place), 1.0E-9);
    }

    @Test
    void uprightChangesNothing() {
        assertEquals(new Vec3(1.5, 3.0, 3.0), Stance.leaning(new Vec3(1, 2, 3), 10.0F, 0.0, 0.0).at(new Vec3(0.5, 1, 0)));
    }
}
