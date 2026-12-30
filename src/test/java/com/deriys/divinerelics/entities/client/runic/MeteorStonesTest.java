package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.runic.RunicAct;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.strikes.MeteoricSlam;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/** RU-23: every stone of the Meteoric Slam that rises also falls. Whoever watches another player hears of the stones from the server, a little before or after their own game has come that far. */
class MeteorStonesTest {
    private static final int STONES = 13;

    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Vec3 ground(int number) {
        return new Vec3(number, 0.0D, 6.0D);
    }

    private static void rise(Player player) {
        for (int number = 0; number < STONES; number++) {
            BladesEffects.INSTANCE.hear(player, new RunicEvent(RunicEvent.Kind.STONE_RISES, RunicEvent.NOBODY, ground(number), new Vec3(6.0D, 0.5D, 1.0D), number));
        }
    }

    /** How many ticks after it has begun to rise a stone falls, as in {@link MeteoricSlam}. */
    private static int falls(int number) {
        return MeteoricSlam.SLAMS - MeteoricSlam.STICKS + 2 + (int) Math.round(number * 2.3D);
    }

    private static boolean isFalling(EffectsOnPaper paper, int number) {
        boolean[] falling = {false};
        Canvas canvas = paper.draw();
        verify(canvas, atLeast(0)).fireBall(argThat(place -> {
            falling[0] |= place.x == ground(number).x;
            return true;
        }), anyDouble(), anyDouble(), anyBoolean());
        return falling[0];
    }

    /** One slam. @param early how many ticks before the movement of the watcher gets there the stones arrive */
    private static void slam(EffectsOnPaper paper, Player player, int early) {
        Performer performer = new Performer(player, mock(RunicAct.class), null);
        int arrive = MeteoricSlam.STICKS - early;
        for (int time = 0; time < arrive + falls(STONES) + 30; time++) {
            if (time == arrive) {
                rise(player);
            }
            if (time == MeteoricSlam.STICKS) {
                BladesEffects.INSTANCE.tick(performer, RunicAttack.METEORIC_SLAM, time);
            }
            for (int number = 0; number < STONES; number++) {
                if (time == arrive + falls(number)) {
                    assertFalse(isFalling(paper, number), "stone " + number + " falls too early");
                    BladesEffects.INSTANCE.hear(player, new RunicEvent(RunicEvent.Kind.STONE_FALLS, RunicEvent.NOBODY, ground(number), Vec3.ZERO, number));
                }
            }
            paper.tick();
            for (int number = 0; number < STONES; number++) {
                if (time == arrive + falls(number)) {
                    assertTrue(isFalling(paper, number), "stone " + number + " hangs in the air and does not fall");
                }
            }
        }
    }

    private static void expect(int early) {
        Player player = mock(Player.class);
        when(player.position()).thenReturn(Vec3.ZERO);
        try (EffectsOnPaper paper = new EffectsOnPaper()) {
            slam(paper, player, early);
            slam(paper, player, early); // the next one has stones of its own, with the same numbers
        }
    }

    @Test
    void allStonesFallThatComeAfterTheBladesStick() {
        expect(-1);
    }

    @Test
    void allStonesFallThatComeInTheSameTick() {
        expect(0);
    }

    @Test
    void allStonesFallThatComeEarly() {
        expect(3);
    }
}
