package com.deriys.divinerelics.event;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.capabilities.DRCapabilities;
import com.deriys.divinerelics.entities.entity.BrokEntity;
import com.deriys.divinerelics.entities.entity.DraugrEntity;
import com.deriys.divinerelics.entities.entity.HelWalkerEntity;
import com.deriys.divinerelics.entities.entity.SindriEntity;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** What the mod registers when the game starts. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class DRSetupEvents {
    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DREntityTypes.DRAUGR.get(), DraugrEntity.createAttributes().build());
        // Each mob uses its own attribute set; Hel Walkers used the Draugr one, so every "Hel Walker ..." stat in the
        // config was ignored (Sindri's set is identical to Brok's, switched for consistency).
        event.put(DREntityTypes.HEL_WALKER.get(), HelWalkerEntity.createAttributes().build());
        event.put(DREntityTypes.BROK.get(), BrokEntity.createAttributes().build());
        event.put(DREntityTypes.SINDRI.get(), SindriEntity.createAttributes().build());
        event.put(DREntityTypes.THOR.get(), ThorEntity.createAttributes().build());
        event.put(DREntityTypes.HATEFUL.get(), Hateful.createAttributes().build());
        event.put(DREntityTypes.TRAVELLER.get(), Traveller.createAttributes().build());
        event.put(DREntityTypes.FROST_ANCIENT.get(), FrostAncient.createAttributes().build());
        event.put(DREntityTypes.DREKI.get(), Dreki.createAttributes().build());
        event.put(DREntityTypes.SIGRUN.get(), Sigrun.createAttributes().build());
        event.put(DREntityTypes.HROLF.get(), Hrolf.createAttributes().build());
    }

    @SubscribeEvent
    public static void commonSetup(FMLCommonSetupEvent event) {
        // All mods run their setup at the same time, and this list is not made for that: two mods adding to it at once could
        // damage it. enqueueWork lets them take turns.
        event.enqueueWork(() -> {
            SpawnPlacements.register(DREntityTypes.DRAUGR.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.WORLD_SURFACE, DraugrEntity::canSpawn);
            SpawnPlacements.register(DREntityTypes.HEL_WALKER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.WORLD_SURFACE, HelWalkerEntity::canSpawn);
        });
    }

    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        DRCapabilities.register(event);
    }
}
