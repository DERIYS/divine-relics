package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.leviathan.Stance;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The ice from its first frost to its last piece. */
class IceAroundTest {
    @BeforeAll
    static void startMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** It is made in the background. If that fails, or the axe is called before it is ready, there is no ice to be seen, and the game goes on. */
    @Test
    void iceThatIsNotThereCanEndAsWell() throws Exception {
        IceAround ice = new IceAround(null, Vec3.ZERO, new Vec3(0, 0, 1), IceShape.around(0.6, 1.95, true, 1), 11.0);
        for (int i = 0; i < 100 && ice.cast(1.0) == null; i++) {
            Thread.sleep(5);
        }
        assertNull(ice.cast(1.0));
        ice.breakUp(Stance.leaning(Vec3.ZERO, 0.0F, 0.0, 0.0), FlyingIce.Force.AXE, true, new Vec3(0, 0, 1), 1.0, Mockito.mock(ClientLevel.class));
        assertFalse(ice.tickPieces(1.0, 1.0));
    }
}
