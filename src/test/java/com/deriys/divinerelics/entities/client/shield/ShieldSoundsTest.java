package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.GuardianShield;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.SharedConstants;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.*;

/** SO-16: the sounds of the shield belong to whoever holds it, and are heard when one sees it open and fold. {@code HeldSoundTest} checks how they go along. */
class ShieldSoundsTest {
    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Holds the shield up for so many ticks, twice, with a pause in between. */
    private static void expect(int ticks, int opens, int folds) {
        AbstractClientPlayer player = mock(AbstractClientPlayer.class);
        when(player.getUsedItemHand()).thenReturn(InteractionHand.MAIN_HAND);
        when(player.getMainArm()).thenReturn(HumanoidArm.RIGHT);
        when(player.isAlive()).thenReturn(true);
        try (MockedStatic<GuardianShield> shield = mockStatic(GuardianShield.class); MockedStatic<Recordings> sounds = mockStatic(Recordings.class)) {
            shield.when(() -> GuardianShield.isHeldUp(player)).thenReturn(true);
            ShieldView view = new ShieldView(player);
            for (int tick = 0; tick < 60; tick++) {
                boolean up = tick % 30 < ticks;
                shield.when(() -> GuardianShield.isHeldUp(player)).thenReturn(up);
                when(player.getTicksUsingItem()).thenReturn(up ? tick % 30 + 1 : 0);
                view.tick(player);
            }
            sounds.verify(() -> Recordings.playWith(player, DRSounds.GUARDIAN_SHIELD_OPEN), times(opens));
            sounds.verify(() -> Recordings.playWith(player, RelicSound.GUARDIAN_SHIELD_CLOSE), times(folds));
            sounds.verify(() -> Recordings.play(any(), any(), any(), anyDouble()), never()); // it would stay where it began
        }
    }

    @Test
    void oneHearsItOpenAndFoldOnceEach() {
        expect(12, 2, 2);
    }

    @Test
    void oneThatHardlyOpensIsNotHeardToFold() {
        expect(1, 2, 0);
    }
}
