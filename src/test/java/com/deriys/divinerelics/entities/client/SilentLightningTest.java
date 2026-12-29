package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.entities.client.SilentLightning.Strike;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** SO-5 and SO-8: Minecraft's thunder does not drown a recording that has the lightning in it. All other lightning still thunders. */
class SilentLightningTest {
    @Test
    void onlyTheBoltsOfThisStrikeAreInItsRecording() {
        Strike strike = new Strike(Vec3.ZERO, 1000, 1010);
        assertTrue(strike.has(Vec3.ZERO, 1000));
        assertTrue(strike.has(new Vec3(12.0D, 0.0D, 12.0D), 1002), "the bolts come down up to 12.5 blocks away to both sides");
        assertFalse(strike.has(new Vec3(40.0D, 0.0D, 0.0D), 1002), "somewhere else");
        assertFalse(strike.has(Vec3.ZERO, 1060), "much later");
        assertFalse(strike.has(Vec3.ZERO, 990), "before Thor lands the storm still thunders");
    }
}
