package com.deriys.divinerelics.entities.client.render;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The lightning of a dive with Mjölnir is there as long as the dive, and its trail only for a moment longer. */
class DiveLightningTest {
    @Test
    void thereIsNoneWithoutADive() {
        DiveLightning lightning = new DiveLightning();
        lightning.tick(null);
        assertFalse(lightning.isVisible());
    }

    @Test
    void trailFadesAfterTheLanding() {
        DiveLightning lightning = new DiveLightning();
        for (int i = 0; i < 40; i++) {
            lightning.tick(new Vec3(0.0D, 100.0D - 2.0D * i, 0.0D));
            assertTrue(lightning.isVisible());
        }
        lightning.tick(null);
        assertTrue(lightning.isVisible(), "the trail should still hang in the air right after the landing");
        for (int i = 0; i < 20; i++) {
            lightning.tick(null);
        }
        assertFalse(lightning.isVisible(), "a second after the landing nothing should be left to draw");
    }
}
