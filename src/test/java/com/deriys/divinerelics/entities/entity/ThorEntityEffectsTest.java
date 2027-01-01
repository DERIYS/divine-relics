package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.thor.ThorDefeat;
import com.deriys.divinerelics.thor.ThorHammer;
import com.deriys.divinerelics.thor.ThorMusic;
import com.deriys.divinerelics.capabilities.teammates.TeammatesProvider;
import com.deriys.divinerelics.capabilities.teammates.Teammates;
import com.deriys.divinerelics.progression.Fighters;
import com.deriys.divinerelics.thor.ThorSounds;
import com.deriys.divinerelics.util.AreaDamage;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.RegistryObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.MockedStatic;
import org.mockito.MockedConstruction;
import org.mockito.ArgumentCaptor;
import software.bernie.geckolib3.core.builder.AnimationBuilder;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.List;
import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockConstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ThorEntityEffectsTest {
    @Mock
    private IForgeRegistry<SoundEvent> soundRegistry;
    @Mock
    private Capability<Teammates> teammatesCapability;

    @BeforeAll
    static void setupMinecraftAndSounds() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        CommentedConfig config = CommentedConfig.inMemory();
        DivineRelicsCommonConfig.SPEC.correct(config);
        DivineRelicsCommonConfig.SPEC.setConfig(config);

        ThorEntityEffectsTest fixture = new ThorEntityEffectsTest();
        try (AutoCloseable mocks = MockitoAnnotations.openMocks(fixture)) {
            Map<ResourceLocation, SoundEvent> sounds = new HashMap<>();
            when(fixture.soundRegistry.containsKey(any(ResourceLocation.class)))
                    .thenAnswer(invocation -> sounds.containsKey(invocation.getArgument(0)));
            when(fixture.soundRegistry.getValue(any(ResourceLocation.class)))
                    .thenAnswer(invocation -> sounds.get(invocation.getArgument(0)));
            when(fixture.soundRegistry.getHolder(any(ResourceLocation.class))).thenReturn(Optional.empty());
            RegisterEvent event = mock(RegisterEvent.class);
            doReturn(ForgeRegistries.Keys.SOUND_EVENTS).when(event).getRegistryKey();
            when(event.<SoundEvent>getForgeRegistry()).thenReturn(fixture.soundRegistry);
            doAnswer(invocation -> {
                ResourceLocation name = invocation.getArgument(1);
                Supplier<SoundEvent> supplier = invocation.getArgument(2);
                sounds.put(name, supplier.get());
                return null;
            }).when(event).register(eq(ForgeRegistries.Keys.SOUND_EVENTS), any(ResourceLocation.class), any());
            RelicSound.register();
            new DeferredRegister.EventDispatcher(DRSounds.SOUND_EVENTS).handleEvent(event);
            registerRelicLightning(EntityType.LIGHTNING_BOLT);
            // JUnit has no Forge transformer to fill CapabilityToken.getType().
            try (MockedStatic<CapabilityManager> capabilities = mockStatic(CapabilityManager.class)) {
                capabilities.when(() -> CapabilityManager.get(any())).thenAnswer(invocation -> fixture.teammatesCapability);
                assertEquals(fixture.teammatesCapability, TeammatesProvider.TEAMMATES);
            }
        }
    }

    /** Entity types cannot be registered without the game. The relics' lightning differs from Minecraft's only in how it is drawn. */
    private static void registerRelicLightning(EntityType<LightningBolt> type) throws Exception {
        Field value = RegistryObject.class.getDeclaredField("value");
        value.setAccessible(true);
        value.set(DREntityTypes.RELIC_LIGHTNING, type);
    }

    @AfterAll
    static void unloadConfig() throws Exception {
        registerRelicLightning(null);
        DivineRelicsCommonConfig.SPEC.setConfig(null);
    }

    @Test
    void onlyFirstHitPlaysTauntForEachThor() {
        ThorEntity thor = thor(false);
        ServerPlayer player = mock(ServerPlayer.class);
        thor.onReturningMjolnirHitPlayer(player);
        thor.onReturningMjolnirHitPlayer(player);
        thor.onReturningMjolnirHitPlayer(mock(ServerPlayer.class));
        verify(player, times(1)).playNotifySound(eq(DRSounds.THOR_AMBIENT_DUMBASS.get()),
                eq(SoundSource.HOSTILE), eq(ThorSounds.VOICE), eq(1.0F));
        verify(thor.level, times(1)).playSound(eq(player), anyDouble(), anyDouble(), anyDouble(),
                eq(DRSounds.THOR_AMBIENT_DUMBASS.get()), eq(SoundSource.HOSTILE), eq(ThorSounds.VOICE), eq(1.0F));

        ThorEntity anotherThor = thor(false);
        ServerPlayer anotherPlayer = mock(ServerPlayer.class);
        anotherThor.onReturningMjolnirHitPlayer(anotherPlayer);
        verify(anotherPlayer).playNotifySound(eq(DRSounds.THOR_AMBIENT_DUMBASS.get()),
                eq(SoundSource.HOSTILE), anyFloat(), anyFloat());
    }

    @Test
    void clientDoesNotPlayOrConsumeTaunt() {
        ThorEntity thor = thor(true);
        ServerPlayer player = mock(ServerPlayer.class);
        thor.onReturningMjolnirHitPlayer(player);
        verify(player, never()).playNotifySound(any(SoundEvent.class), any(SoundSource.class), anyFloat(), anyFloat());
        thor.level = mock(Level.class);
        thor.onReturningMjolnirHitPlayer(player);
        verify(player).playNotifySound(eq(DRSounds.THOR_AMBIENT_DUMBASS.get()),
                eq(SoundSource.HOSTILE), anyFloat(), anyFloat());
    }

    @Test
    void savedFlagPreventsRepeatingAfterLoad() {
        ThorEntity thor = thor(false);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("HasTauntedReturningMjolnirHit", true);
        thor.readAdditionalSaveData(tag);
        ServerPlayer player = mock(ServerPlayer.class);
        thor.onReturningMjolnirHitPlayer(player);
        verify(player, never()).playNotifySound(any(SoundEvent.class), any(SoundSource.class), anyFloat(), anyFloat());
    }

    @Test
    void olderSavesWithoutFlagCanStillPlayOnce() {
        ThorEntity thor = thor(false);
        thor.readAdditionalSaveData(new CompoundTag());
        ServerPlayer player = mock(ServerPlayer.class);
        thor.onReturningMjolnirHitPlayer(player);
        thor.onReturningMjolnirHitPlayer(player);
        verify(player, times(1)).playNotifySound(eq(DRSounds.THOR_AMBIENT_DUMBASS.get()),
                eq(SoundSource.HOSTILE), anyFloat(), anyFloat());
    }

    @Test
    void distantVictimGetsLocalTauntAndIsExcludedFromPositionalBroadcast() {
        ThorEntity thor = thor(false);
        when(thor.getX()).thenReturn(10.0D);
        when(thor.getY()).thenReturn(64.0D);
        when(thor.getZ()).thenReturn(20.0D);
        ServerPlayer player = mock(ServerPlayer.class);
        when(player.getX()).thenReturn(74.0D);
        when(player.getY()).thenReturn(64.0D);
        when(player.getZ()).thenReturn(20.0D);

        thor.onReturningMjolnirHitPlayer(player);

        verify(player).playNotifySound(eq(DRSounds.THOR_AMBIENT_DUMBASS.get()),
                eq(SoundSource.HOSTILE), eq(ThorSounds.VOICE), eq(1.0F));
        verify(thor.level).playSound(eq(player), eq(10.0D), eq(64.0D), eq(20.0D),
                eq(DRSounds.THOR_AMBIENT_DUMBASS.get()), eq(SoundSource.HOSTILE), eq(ThorSounds.VOICE), eq(1.0F));
        verify(thor, never()).playSound(any(SoundEvent.class), anyFloat(), anyFloat());
    }

    @Test
    void silentThorDoesNotPlayTaunt() {
        ThorEntity thor = thor(false);
        when(thor.isSilent()).thenReturn(true);
        ServerPlayer player = mock(ServerPlayer.class);
        thor.onReturningMjolnirHitPlayer(player);
        verify(player, never()).playNotifySound(any(SoundEvent.class), any(SoundSource.class), anyFloat(), anyFloat());
        verify(thor.level, never()).playSound(any(), anyDouble(), anyDouble(), anyDouble(),
                any(SoundEvent.class), any(SoundSource.class), anyFloat(), anyFloat());
    }

    @Test
    void introLightningUsesTerrainAtItsRandomStrikeLocation() {
        ThorEntity thor = thor(false);
        thor.tickCount = ThorEntity.LIGHTNING_TICKS[0];
        BlockPos elevatedPos = new BlockPos(10, 74, 20);
        BlockPos randomPos = new BlockPos(80, 74, 90);
        BlockPos groundPos = new BlockPos(80, 50, 90);
        when(thor.blockPosition()).thenReturn(elevatedPos);
        when(thor.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, randomPos)).thenReturn(groundPos);
        try (MockedStatic<LightningStrike> lightning = mockStatic(LightningStrike.class)) {
            lightning.when(() -> LightningStrike.placeAround(elevatedPos, 50, 100)).thenReturn(randomPos);
            thor.tickSummoning();
            lightning.verify(() -> LightningStrike.bolt(thor.level, groundPos, thor));
        }
        verify(thor, never()).teleportTo(anyDouble(), anyDouble(), anyDouble());
        verify(thor, never()).setSummoningComplete(true);
    }

    @Test
    void isBroughtToTheGroundOnceBeforeHeFalls() {
        ThorEntity thor = thor(false);
        when(thor.getX()).thenReturn(10.0D);
        when(thor.getY()).thenReturn(74.5D);
        when(thor.getZ()).thenReturn(20.0D);
        try (MockedStatic<LightningStrike> lightning = mockStatic(LightningStrike.class)) {
            for (thor.tickCount = ThorEntity.INVULNERABLE_TICKS - 60; thor.tickCount < ThorEntity.INVULNERABLE_TICKS; thor.tickCount++) {
                thor.tickSummoning();
            }
        }
        verify(thor, times(1)).teleportTo(10.0D, 64.5D, 20.0D);
        verify(thor, times(1)).startAttack(ThorAttackState.ARRIVAL, null);
        verify(thor, never()).setSummoningComplete(true);
    }

    @Test
    void landingStrikesOnTheGroundAndStartsTheFight() {
        ThorEntity thor = thor(false);
        thor.tickCount = ThorEntity.INVULNERABLE_TICKS;
        BlockPos landedPos = new BlockPos(10, 64, 20);
        when(thor.blockPosition()).thenReturn(landedPos);
        when(thor.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, landedPos)).thenReturn(landedPos);
        try (MockedStatic<LightningStrike> lightning = mockStatic(LightningStrike.class)) {
            thor.tickSummoning();
            lightning.verify(() -> LightningStrike.bolt(thor.level, landedPos, thor));
            lightning.verify(() -> LightningStrike.strike(thor.level, thor, landedPos, thor,
                    thor.thorDamageSource, 10f, 2f, 12, null, null, true));
        }
        verify(thor, never()).teleportTo(anyDouble(), anyDouble(), anyDouble());
        verify(thor).setSummoningComplete(true);
        verify(thor).setNoAi(false);
    }

    @Test
    void unscheduledTicksAndCompletedSummoningProduceNoIntroLightning() {
        ThorEntity thor = thor(false);
        thor.tickCount = 1;
        try (MockedStatic<LightningStrike> lightning = mockStatic(LightningStrike.class)) {
            thor.tickSummoning();
            thor.tickCount = ThorEntity.INVULNERABLE_TICKS;
            when(thor.isSummoningComplete()).thenReturn(true);
            thor.tickSummoning();
            lightning.verifyNoInteractions();
        }
    }

    @Test
    void groundedStrikeProjectsBothTargetAndRandomBoltsOntoTerrain() {
        assertLightningPlacement(true);
    }

    @Test
    void ordinaryCombatStrikeKeepsExistingLightningPositions() {
        assertLightningPlacement(false);
    }

    private static void assertLightningPlacement(boolean grounded) {
        Level level = mock(Level.class);
        Entity hammer = mock(Entity.class);
        LivingEntity owner = mock(LivingEntity.class);
        LivingEntity target = mock(LivingEntity.class);
        when(owner.getCapability(TeammatesProvider.TEAMMATES)).thenReturn(LazyOptional.empty());
        when(target.getOnPos()).thenReturn(new BlockPos(2, 120, 3));
        when(level.getHeightmapPos(eq(Heightmap.Types.MOTION_BLOCKING), any(BlockPos.class)))
                .thenAnswer(invocation -> {
                    BlockPos pos = invocation.getArgument(1);
                    return new BlockPos(pos.getX(), 64 + Math.floorMod(pos.getX(), 5), pos.getZ());
                });
        try (MockedStatic<AreaDamage> area = mockStatic(AreaDamage.class);
             MockedConstruction<LightningBolt> bolts = mockConstruction(LightningBolt.class)) {
            area.when(() -> AreaDamage.getEntitiesInArea(eq(level), anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                    .thenReturn(List.of(target));
            if (grounded) {
                LightningStrike.strike(level, hammer, new BlockPos(0, 80, 0), owner, DamageSource.LIGHTNING_BOLT,
                        10.0D, 2.0D, 12.0D, null, null, true);
            } else {
                LightningStrike.strike(level, hammer, new BlockPos(0, 80, 0), owner, DamageSource.LIGHTNING_BOLT,
                        10.0D, 2.0D, 12.0D);
            }
            assertEquals(DivineRelicsCommonConfig.THROWN_MJOLNIR_LIGHTNING_COUNT.get(), bolts.constructed().size());
            for (int i = 0; i < bolts.constructed().size(); i++) {
                ArgumentCaptor<Vec3> position = ArgumentCaptor.forClass(Vec3.class);
                verify(bolts.constructed().get(i)).moveTo(position.capture());
                Vec3 actual = position.getValue();
                double expectedY = grounded ? 64 + Math.floorMod((int) Math.floor(actual.x), 5) : i == 0 ? 120 : 80;
                assertEquals(expectedY, actual.y);
                verify(bolts.constructed().get(i)).setVisualOnly(false);
            }
        }
        if (!grounded) {
            verify(level, never()).getHeightmapPos(any(Heightmap.Types.class), any(BlockPos.class));
        }
    }

    // ---------------------------------------------------------------- when his defeat begins on a client (TH-32, TH-34)

    /** What a client plays of his defeat, tick by tick. */
    private record Played(List<Integer> voice, List<String> movements) {
    }

    /** @param age how long the client has known him, and {@code late} how many ticks ago it began according to its own clock */
    private static Played defeat(ThorDefeat.Way way, int age, int late, int ticks) throws Exception {
        ThorEntity thor = thor(true);
        Field client = Level.class.getDeclaredField("isClientSide");
        client.setAccessible(true);
        client.setBoolean(thor.level, true);
        when(thor.level.getGameTime()).thenReturn(5000L);
        thor.tickCount = age;
        Field parts = ThorEntity.class.getDeclaredField("defeat");
        parts.setAccessible(true);
        ThorDefeat defeat = (ThorDefeat) parts.get(thor);
        CompoundTag tag = new CompoundTag();
        tag.putByte("Way", (byte) way.ordinal());
        tag.putInt("Start", 5000 - late);
        defeat.follow(tag);

        Played played = new Played(new ArrayList<>(), new ArrayList<>());
        SyncedAnimationController<?> controller = mock(SyncedAnimationController.class);
        for (int tick = 0; tick <= ticks; tick++, thor.tickCount++) {
            int now = tick;
            if (tick > 0 && defeat.beginsToSpeak()) {
                played.voice.add(tick);
            }
            doAnswer(invocation -> played.movements.add(now + ": " + invocation.<AnimationBuilder>getArgument(0).getRawAnimationList().get(0).animationName.replace("animation.thor.", "")
                    + " from " + Math.round(invocation.<Double>getArgument(1) * 10.0D) / 10.0D)).when(controller).playFrom(any(AnimationBuilder.class), anyDouble());
            defeat.animate(controller, 0.0F);
        }
        return played;
    }

    /** What the game plays is heard a tick later, so his voice has to begin a tick before he moves. */
    @Test
    void hisVoiceBeginsATickBeforeHisMovement() throws Exception {
        Played played = defeat(ThorDefeat.Way.STANDING, 300, 0, 60);
        assertEquals(List.of(1), played.voice);
        assertEquals(List.of("2: defeat from 0.0"), played.movements);
    }

    /** The time of the world goes on for a client while the server is stuck, but nobody who stands in front of him may miss his words because of that. */
    @Test
    void aSlowServerDoesNotSilenceHim() throws Exception {
        assertEquals(defeat(ThorDefeat.Way.STANDING, 300, 0, 60), defeat(ThorDefeat.Way.STANDING, 300, 40, 60));
    }

    @Test
    void whoeverComesInTheMiddleSeesTheRestWithoutHisVoice() throws Exception {
        Played played = defeat(ThorDefeat.Way.STANDING, 0, 100, 60);
        assertEquals(List.of(), played.voice);
        assertEquals(List.of("0: defeat from 98.0"), played.movements);
    }

    /** Out of the air and from his knee he gets up at the same moment as always: 1.84 seconds after his voice has begun to be heard. */
    @Test
    void howeverHeWasStruckHeGetsUpWithTheSameWords() throws Exception {
        Played kneels = defeat(ThorDefeat.Way.KNEELING, 300, 0, 60);
        assertEquals(List.of(1), kneels.voice);
        assertEquals(List.of("2: defeat_on_one_knee from 0.0", "39: defeat from 37.0"), kneels.movements);
        Played lands = defeat(ThorDefeat.Way.LANDED, 300, 0, 60);
        assertEquals(List.of(3), lands.voice);
        assertEquals(List.of("0: defeat_in_the_air from 0.0", "4: defeat_landing from 0.0", "41: defeat from 37.0"), lands.movements);
    }

    private static ThorEntity thor(boolean clientSide) {
        TestThor thor = mock(TestThor.class);
        thor.level = mock(Level.class);
        when(thor.level.isClientSide()).thenReturn(clientSide);
        doCallRealMethod().when(thor).onReturningMjolnirHitPlayer(any(ServerPlayer.class));
        doReturn(1.0F).when(thor).getSoundVolume();
        when(thor.getVoicePitch()).thenReturn(1.0F);
        doCallRealMethod().when(thor).readAdditionalSaveData(any(CompoundTag.class));
        doCallRealMethod().when(thor).tickSummoning();
        giveParts(thor);
        return thor;
    }

    /** A mock is made without its fields, but Thor reads his hammer, his music and his defeat from the saved world as well. */
    private static void giveParts(ThorEntity thor) {
        try {
            Field hammer = ThorEntity.class.getDeclaredField("hammer");
            hammer.setAccessible(true);
            hammer.set(thor, new ThorHammer(thor));
            Field music = ThorEntity.class.getDeclaredField("music");
            music.setAccessible(true);
            music.set(thor, new ThorMusic(thor));
            Field fighters = ThorEntity.class.getDeclaredField("fighters");
            fighters.setAccessible(true);
            fighters.set(thor, new Fighters());
            Field defeat = ThorEntity.class.getDeclaredField("defeat");
            defeat.setAccessible(true);
            defeat.set(thor, new ThorDefeat(thor));
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static class TestThor extends ThorEntity {
        TestThor(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        @Override
        public float getSoundVolume() {
            return super.getSoundVolume();
        }
    }
}
