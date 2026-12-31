package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.runic.RunicAction;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.strikes.ArtilleryOfTheAncients;
import com.deriys.divinerelics.sound.RelicSound;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.Map;

import static com.deriys.divinerelics.runic.RunicAttack.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** SO-8: what still comes of a runic attack when the player's movement is over is in the recording of the whole attack as well, so it may not be heard a second time. */
class LateSoundsTest {
    /** The last of the 44 spears begins to fall so many ticks after the attack began, long after its movement. */
    private static final int LAST_SPEAR = 80;
    private final Map<RunicAttack, Object> before = new EnumMap<>(RunicAttack.class);
    private final Map<RunicAttack, SoundEvent> sounds = new EnumMap<>(RunicAttack.class);
    private final Player player = mock(Player.class);
    private final RunicView view = new RunicView();
    private EffectsOnPaper paper;
    private MockedStatic<Recordings> recordings;

    @BeforeAll
    static void startTheGame() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        CommentedConfig settings = CommentedConfig.inMemory();
        DivineRelicsCommonConfig.SPEC.correct(settings);
        DivineRelicsCommonConfig.SPEC.setConfig(settings);
    }

    /** The sounds are only registered in a real game. */
    @BeforeEach
    @SuppressWarnings("unchecked")
    void begin() throws Exception {
        for (RunicAttack attack : RunicAttack.values()) {
            SoundEvent sound = new SoundEvent(new ResourceLocation("test", attack.id()));
            RegistryObject<SoundEvent> registered = mock(RegistryObject.class);
            when(registered.get()).thenReturn(sound);
            this.sounds.put(attack, sound);
            this.before.put(attack, place().get(RelicSound.of(attack)));
            place().set(RelicSound.of(attack), registered);
        }
        when(this.player.position()).thenReturn(Vec3.ZERO);
        this.paper = new EffectsOnPaper();
        SoundManager manager = mock(SoundManager.class);
        when(Minecraft.getInstance().getSoundManager()).thenReturn(manager);
        this.recordings = mockStatic(Recordings.class);
    }

    @AfterEach
    void end() throws Exception {
        this.recordings.close();
        this.paper.close();
        for (Map.Entry<RunicAttack, Object> sound : this.before.entrySet()) {
            place().set(RelicSound.of(sound.getKey()), sound.getValue());
        }
    }

    private static Field place() throws Exception {
        Field event = RelicSound.class.getDeclaredField("event");
        event.setAccessible(true);
        return event;
    }

    private void record(RunicAttack attack) {
        SoundEvent sound = this.sounds.get(attack);
        this.recordings.when(() -> Recordings.has(sound)).thenReturn(true);
    }

    private void perform(RunicAttack attack, int ticks) {
        this.view.fight.follow(RunicAction.begin(attack), 0.0F);
        this.goOn(ticks);
    }

    private void goOn(int ticks) {
        for (int i = 0; i < ticks; i++) {
            this.view.fight.tick(0.0F);
            this.view.tick(this.player);
        }
    }

    private boolean isRecorded(RunicEvent.Kind kind) {
        return RunicClient.isRecorded(this.view, kind);
    }

    /** How often one hears a spear land that the server lets fall now. */
    @SuppressWarnings("unchecked")
    private int landings() throws Exception {
        Field views = RunicClient.class.getDeclaredField("VIEWS");
        views.setAccessible(true);
        ((Map<Player, RunicView>) views.get(null)).put(this.player, this.view);
        Field registered = RegistryObject.class.getDeclaredField("value");
        registered.setAccessible(true);
        Object before = registered.get(DRSounds.DRAUPNIR_SPEAR_LANDING);
        SoundEvent landing = new SoundEvent(new ResourceLocation("test", "landing"));
        registered.set(DRSounds.DRAUPNIR_SPEAR_LANDING, landing);
        ClientLevel world = Minecraft.getInstance().level;
        int[] heard = {0};
        doAnswer(call -> heard[0]++).when(world).playLocalSound(anyDouble(), anyDouble(), anyDouble(), eq(landing), any(), anyFloat(), anyFloat(), anyBoolean());
        try {
            RunicClient.hear(this.player, new RunicEvent(RunicEvent.Kind.SPEAR_FALLS, RunicEvent.NOBODY, new Vec3(0.0D, 0.0D, 8.0D), new Vec3(0.0D, -1.0D, 0.0D), 0));
            for (int i = 0; i <= ArtilleryOfTheAncients.FALLS; i++) {
                this.paper.tick();
            }
        } finally {
            registered.set(DRSounds.DRAUPNIR_SPEAR_LANDING, before);
        }
        return heard[0];
    }

    @Test
    void aLateSpearOnlyLandsAloudWithoutTheRecording() throws Exception {
        this.perform(ARTILLERY_OF_THE_ANCIENTS, LAST_SPEAR);
        assertEquals(1, this.landings(), "there is no recording");
        this.record(ARTILLERY_OF_THE_ANCIENTS);
        assertEquals(0, this.landings(), "it is in the recording already");
    }

    @Test
    void theLastSpearsAreInTheRecording() {
        this.record(ARTILLERY_OF_THE_ANCIENTS);
        this.perform(ARTILLERY_OF_THE_ANCIENTS, 1);
        for (int time = 1; time <= LAST_SPEAR; time++) {
            this.goOn(1);
            assertTrue(this.isRecorded(RunicEvent.Kind.SPEAR_FALLS), "a spear that begins to fall after " + time + " ticks is heard twice");
        }
        assertNull(this.view.fight.act(), "the movement is over long before the last spear falls");
    }

    @Test
    void soIsEverythingElseThatComesLate() {
        this.isInTheRecording(METEORIC_SLAM, RunicEvent.Kind.STONE_FALLS);
        this.isInTheRecording(HELIOS_FLARE, RunicEvent.Kind.FLARE_BITES);
        this.isInTheRecording(HELIOS_FLARE, RunicEvent.Kind.FLARE_BURSTS);
        this.isInTheRecording(RIFT_OF_THRUDHEIM, RunicEvent.Kind.RIFT_HITS);
        this.isInTheRecording(THUNDERCLAP, RunicEvent.Kind.CLAP_ECHOES);
    }

    /** As soon as the player is free they may take something else into their hand. The recording goes on. */
    private void isInTheRecording(RunicAttack attack, RunicEvent.Kind late) {
        this.record(attack);
        this.perform(attack, attack.free + 2);
        this.view.fight.cancel();
        this.goOn(1);
        assertTrue(this.isRecorded(late), late + " is heard twice");
    }

    @Test
    void theNextAttackChangesNothing() {
        this.record(ARTILLERY_OF_THE_ANCIENTS);
        this.perform(ARTILLERY_OF_THE_ANCIENTS, ARTILLERY_OF_THE_ANCIENTS.free + 2);
        this.perform(HULDRA_CHARGE, 5);
        assertTrue(this.isRecorded(RunicEvent.Kind.SPEAR_FALLS));
        assertFalse(this.isRecorded(RunicEvent.Kind.LUNGE_HITS), "there is no recording of the next one");
    }

    /** Broken off before its work is done, an attack loses its recording. Whatever still comes then has to be heard by itself. */
    @Test
    void withoutTheRecordingOneHearsThemAll() {
        this.perform(ARTILLERY_OF_THE_ANCIENTS, 60);
        assertFalse(this.isRecorded(RunicEvent.Kind.SPEAR_FALLS), "there is none");
        this.record(ARTILLERY_OF_THE_ANCIENTS);
        this.perform(ARTILLERY_OF_THE_ANCIENTS, ARTILLERY_OF_THE_ANCIENTS.free - 1);
        assertTrue(this.isRecorded(RunicEvent.Kind.SPEAR_FALLS));
        this.view.fight.cancel();
        this.goOn(1);
        assertFalse(this.isRecorded(RunicEvent.Kind.SPEAR_FALLS), "it has stopped");
    }

    /** RU-13: nobody knows when somebody runs into a spike of ice. */
    @Test
    void theSpikesOfIceAreStillHeard() {
        this.record(IVALDIS_ANVIL);
        this.perform(IVALDIS_ANVIL, IVALDIS_ANVIL.duration + 30);
        assertFalse(this.isRecorded(RunicEvent.Kind.SPIKE_BURSTS));
        this.record(WRATH_OF_THE_FROST_ANCIENT);
        this.perform(WRATH_OF_THE_FROST_ANCIENT, 20);
        assertFalse(this.isRecorded(RunicEvent.Kind.SPIKE_BURSTS), "the next attack has another recording");
    }
}
