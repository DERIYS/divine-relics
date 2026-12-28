package com.deriys.divinerelics.entities.client.render;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The body of somebody who goes through the air head first. */
class HeadFirstTest {
    private static final Vec3 DOWN = new Vec3(0.0D, -1.0D, 0.0D);

    @Test
    void aNewFallDoesNotTurnFromSomewhereElse() {
        HeadFirst body = new HeadFirst(1.0D);
        body.startTo(DOWN);
        body.head(DOWN);
        for (float partialTick = 0.0F; partialTick <= 1.0F; partialTick += 0.1F) {
            assertTrue(body.heading(partialTick).distanceTo(DOWN) < 1.0E-6D, "at " + partialTick);
        }
    }

    @Test
    void isOnTheFeetAgainSoonAfterLanding() {
        HeadFirst body = new HeadFirst(1.0D);
        for (int i = 0; i < 20; i++) {
            body.tick(true, true, 0.0F);
        }
        assertTrue(body.isDiving() && !body.isOver());
        for (int i = 0; i < 4; i++) {
            body.tick(false, false, 0.0F);
        }
        assertTrue(body.reach(1.0F) < 0.07F && body.diving(1.0F) < 0.07F);
        for (int i = 0; i < 20; i++) {
            body.tick(false, false, 0.0F);
        }
        assertFalse(body.isDiving());
        assertTrue(body.isOver());
    }
}
