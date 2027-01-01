package com.deriys.divinerelics;

import com.deriys.divinerelics.entities.client.boss.hrolf.HrolfGraveRenderer;
import com.deriys.divinerelics.entities.client.boss.hrolf.HrolfRenderer;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunRenderer;
import com.deriys.divinerelics.entities.client.miniboss.dreki.DrekiRenderer;
import com.deriys.divinerelics.entities.client.miniboss.frostancient.FrostAncientRenderer;
import com.deriys.divinerelics.entities.client.miniboss.hateful.HatefulRenderer;
import com.deriys.divinerelics.entities.client.miniboss.traveller.TravellerRenderer;
import com.deriys.divinerelics.blades.Motions;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.entities.client.gateway.GatewayRenderer;
import com.deriys.divinerelics.entities.client.render.*;
import com.deriys.divinerelics.init.*;
import com.deriys.divinerelics.init.DRItemProperties;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.world.feature.DRConfiguredFeatures;
import com.deriys.divinerelics.world.feature.DRPlacedFeatures;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.ParsingMode;
import com.electronwill.nightconfig.toml.TomlParser;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import software.bernie.geckolib3.GeckoLib;

import java.nio.file.Path;

@Mod(DivineRelics.MODID)
public class DivineRelics
{
    public static final String MODID = "divinerelics";

    public DivineRelics() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        modEventBus.addListener(this::commonSetup);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DivineRelicsCommonConfig.SPEC);

        readSettingsEarly();

        DRItems.register(modEventBus);
        DRBlocks.register(modEventBus);
        DRBlockEntities.register(modEventBus);
        DRSounds.register(modEventBus);
        DREffects.register(modEventBus);
        DREntityTypes.register(modEventBus);
        DREntityData.register(modEventBus);
        DRParticles.register(modEventBus);
        DRConfiguredFeatures.register(modEventBus);
        DRPlacedFeatures.register(modEventBus);
        DRStructures.register(modEventBus);
        DRLootModifiers.register(modEventBus);

        GeckoLib.initialize();
    }

    /**
     * Items, blocks and ores need the settings while they are being created, which is before Forge loads the settings file. So the
     * file is only read here, never opened for good: Forge opens it itself a moment later. Opening it twice made the two get in
     * each other's way, and every start of the game reset all settings to their normal values.
     */
    private static void readSettingsEarly() {
        CommentedConfig settings = CommentedConfig.inMemory();
        Path file = FMLPaths.CONFIGDIR.get().resolve(MODID + "-common.toml");
        try {
            new TomlParser().parse(file, settings, ParsingMode.REPLACE, FileNotFoundAction.READ_NOTHING);
        } catch (ParsingException exception) {
            // A typing error in the file. Forge reports it properly when it loads the file; until then the normal values are used.
            settings = CommentedConfig.inMemory();
        }
        DivineRelicsCommonConfig.SPEC.correct(settings); // fills in whatever is missing, without touching the file
        DivineRelicsCommonConfig.SPEC.setConfig(settings);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        DRMessages.register();
    }

    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents
    {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            // Setup events run in parallel across mods; EntityRenderers and ItemProperties are plain HashMaps, so
            // registering into them must happen on the main thread.
            event.enqueueWork(() -> {
                EntityRenderers.register(DREntityTypes.DRAUGR.get(), DraugrRenderer::new);
                EntityRenderers.register(DREntityTypes.HEL_WALKER.get(), HelWalkerRenderer::new);
                EntityRenderers.register(DREntityTypes.BROK.get(), BrokRenderer::new);
                EntityRenderers.register(DREntityTypes.SINDRI.get(), SindriRenderer::new);
                EntityRenderers.register(DREntityTypes.THOR.get(), ThorRenderer::new);
                EntityRenderers.register(DREntityTypes.HATEFUL.get(), HatefulRenderer::new);
                EntityRenderers.register(DREntityTypes.HATEFUL_FIRE.get(), NoopRenderer::new); // HatefulFireView shows it
                EntityRenderers.register(DREntityTypes.TRAVELLER.get(), TravellerRenderer::new);
                EntityRenderers.register(DREntityTypes.FROST_ANCIENT.get(), FrostAncientRenderer::new);
                EntityRenderers.register(DREntityTypes.ICE_MISSILE.get(), NoopRenderer::new); // see IceMissileView
                EntityRenderers.register(DREntityTypes.DREKI.get(), DrekiRenderer::new);
                EntityRenderers.register(DREntityTypes.DREKI_SPARK.get(), NoopRenderer::new);
                EntityRenderers.register(DREntityTypes.SIGRUN.get(), SigrunRenderer::new);
                EntityRenderers.register(DREntityTypes.HROLF.get(), HrolfRenderer::new);
                EntityRenderers.register(DREntityTypes.HROLF_FIRE.get(), NoopRenderer::new); // see HrolfFireView
                BlockEntityRenderers.register(DRBlockEntities.HROLF_GRAVE.get(), HrolfGraveRenderer::new);
                BlockEntityRenderers.register(DRBlockEntities.MYSTIC_GATEWAY.get(), GatewayRenderer::new);
                EntityRenderers.register(DREntityTypes.THROWN_DRAUPNIR_SPEAR.get(), ThrownDraupnirSpearRenderer::new);
                EntityRenderers.register(DREntityTypes.THROWN_MJOLNIR.get(), ThrownMjolnirRenderer::new);
                EntityRenderers.register(DREntityTypes.RELIC_LIGHTNING.get(), RelicLightningRenderer::new);
                EntityRenderers.register(DREntityTypes.THOR_SHOCKWAVE.get(), ThorShockwaveRenderer::new);
                EntityRenderers.register(DREntityTypes.THOR_LIGHTNING_TRAP.get(), ThorLightningTrapRenderer::new);
                EntityRenderers.register(DREntityTypes.THROWN_LEVIATHAN.get(), ThrownLeviathanRenderer::new);
                DRItemProperties.addCustomItemProperties();
            });
            Motions.prepare(); // takes about a tenth of a second here, on another thread, and not in the middle of the first fight
            RunicAttack.prepare();
        }
    }
}
