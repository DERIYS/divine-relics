package com.deriys.divinerelics.items;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** GS-14: a shield gives way where the weapon pushes it. */
class BrokenGuardTest {
    /** The weapon goes to the left of the player, up, and ahead of them, whichever way they look. */
    @ParameterizedTest
    @CsvSource({"1,0,0,LEFT", "-1,0,0,RIGHT", "1,0,-0.6,LEFT", "0.4,0,-1,BACK", "0,0,-1,BACK", "0,-1,0,DOWN", "0.3,-1,-0.5,DOWN", "0,-0.4,-1,BACK", "0,0,0,BACK", "1,0,0.8,LEFT", "-0.5,0,1,RIGHT"})
    void theShieldGivesWayWhereTheWeaponGoes(double left, double up, double ahead, BrokenGuard expected) {
        for (float yaw = -180.0F; yaw < 180.0F; yaw += 45.0F) {
            Player player = mock(Player.class);
            when(player.getYRot()).thenReturn(yaw);
            Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
            Vec3 toTheLeft = Vec3.directionFromRotation(0.0F, yaw - 90.0F);
            assertEquals(expected, BrokenGuard.of(player, forward.scale(ahead).add(toTheLeft.scale(left)).add(0.0D, up, 0.0D)), "looking to " + yaw);
        }
    }
}
