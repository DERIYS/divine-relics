package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.BrokenGuard;
import com.deriys.divinerelics.items.GuardianShield;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.*;

/** SO-16, SO-17: the sounds of the shield belong to whoever holds it, and are heard when one sees it open and fold. {@code HeldSoundTest} checks how they go along. */
class ShieldSoundsTest {
    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static AbstractClientPlayer player() {
        AbstractClientPlayer player = mock(AbstractClientPlayer.class);
        when(player.getUsedItemHand()).thenReturn(InteractionHand.MAIN_HAND);
        when(player.getMainArm()).thenReturn(HumanoidArm.RIGHT);
        when(player.isAlive()).thenReturn(true);
        return player;
    }

    /** Holds the shield up for so many ticks, twice, with a pause in between. */
    private static void expect(int ticks, int opens, int folds) {
        AbstractClientPlayer player = player();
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

    /** SO-17: once for every broken guard, together with the shield that folds. */
    @Test
    void oneHearsThatItIsKnockedDown() {
        AbstractClientPlayer player = player();
        player.level = mock(ClientLevel.class);
        try (MockedStatic<GuardianShield> shield = mockStatic(GuardianShield.class); MockedStatic<Recordings> sounds = mockStatic(Recordings.class);
             MockedStatic<ShieldChipParticle> chips = mockStatic(ShieldChipParticle.class); MockedStatic<Minecraft> game = mockStatic(Minecraft.class)) {
            game.when(Minecraft::getInstance).thenReturn(mock(Minecraft.class)); // where another player is looked at
            shield.when(() -> GuardianShield.isHeldUp(player)).thenReturn(true);
            when(player.getOnPos()).thenReturn(BlockPos.ZERO);
            when(player.level.getBlockState(any())).thenReturn(Blocks.STONE.defaultBlockState());
            ShieldView view = new ShieldView(player);
            for (int tick = 0; tick < 40; tick++) {
                boolean up = tick < 20;
                shield.when(() -> GuardianShield.isHeldUp(player)).thenReturn(up);
                when(player.getTicksUsingItem()).thenReturn(up ? tick + 1 : 0);
                if (tick == 19) {
                    view.breaks(BrokenGuard.LEFT);
                }
                view.tick(player);
            }
            sounds.verify(() -> Recordings.playWith(player, RelicSound.GUARDIAN_SHIELD_KNOCKED_DOWN), times(1));
            sounds.verify(() -> Recordings.playWith(player, RelicSound.GUARDIAN_SHIELD_CLOSE), times(1));
            chips.verify(() -> ShieldChipParticle.fly((ClientLevel) player.level, player, true, BrokenGuard.LEFT), times(1));
        }
    }
}
