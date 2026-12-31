package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** SO-23: one hears every burning piece of the Nemean Crush come down, at the moment one sees it. */
class BurningPiecesTest {
    private static final Vec3 CRUSH = new Vec3(0.0D, 0.0D, 3.3D);
    private static final int PIECES = 12;
    private static final SoundEvent FALLS = new SoundEvent(new ResourceLocation("test", "falls"));
    private static final SoundEvent LANDS = new SoundEvent(new ResourceLocation("test", "lands"));
    private final Map<RelicSound, Object> before = new HashMap<>();

    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** The sounds are only registered in a real game. */
    @BeforeEach
    void registerTheSounds() throws Exception {
        this.register(RelicSound.RUNIC_NEMEAN_CRUSH_PIECE_FALL, FALLS);
        this.register(RelicSound.RUNIC_NEMEAN_CRUSH_PIECE_LAND, LANDS);
    }

    @SuppressWarnings("unchecked")
    private void register(RelicSound sound, SoundEvent event) throws Exception {
        RegistryObject<SoundEvent> registered = mock(RegistryObject.class);
        when(registered.get()).thenReturn(event);
        this.before.put(sound, place().get(sound));
        place().set(sound, registered);
    }

    private static Field place() throws Exception {
        Field event = RelicSound.class.getDeclaredField("event");
        event.setAccessible(true);
        return event;
    }

    @AfterEach
    void forgetThem() throws Exception {
        for (Map.Entry<RelicSound, Object> sound : this.before.entrySet()) {
            place().set(sound.getKey(), sound.getValue());
        }
    }

    private static Vec3 ground(int piece) {
        return new Vec3(piece, 0.0D, 6.0D);
    }

    private static int flies(int piece) {
        return 21 + piece;
    }

    /** @param recorded whether the whole attack has a recording, which silences the sounds of its effects */
    private static void expect(boolean recorded) {
        Player player = mock(Player.class);
        try (EffectsOnPaper paper = new EffectsOnPaper(); MockedStatic<Recordings> sounds = mockStatic(Recordings.class)) {
            RunicEffects.quietly(recorded, () -> {
                for (int piece = 0; piece < PIECES; piece++) {
                    BladesEffects.INSTANCE.hear(player, new RunicEvent(RunicEvent.Kind.PIECE_FLIES, RunicEvent.NOBODY, CRUSH, ground(piece), flies(piece)));
                }
            });
            for (int time = 1; time < 40; time++) {
                paper.tick();
                for (int piece = 0; piece < PIECES; piece++) {
                    Vec3 to = ground(piece);
                    int left = flies(piece) - time;
                    sounds.verify(() -> Recordings.play(eq(FALLS), eq(SoundSource.PLAYERS), eq(to), anyDouble()), times(left <= 10 ? 1 : 0));
                    sounds.verify(() -> Recordings.playAnyway(eq(LANDS), eq(SoundSource.PLAYERS), eq(to), anyDouble()), times(left <= 0 ? 1 : 0));
                    paper.shapes().verify(() -> Shapes.inferno(any(), eq(to), anyDouble(), anyDouble(), anyDouble(), any()), times(left <= 0 ? 1 : 0));
                }
            }
        }
    }

    @Test
    void eachIsHeardWhenItComesDown() {
        expect(false);
    }

    @Test
    void theRecordingOfTheAttackDoesNotSilenceThem() {
        expect(true);
    }
}
