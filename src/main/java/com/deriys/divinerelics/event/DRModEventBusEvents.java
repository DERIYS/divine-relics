package com.deriys.divinerelics.event;


import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.capabilities.leviathan.LeviathanBinding;
import com.deriys.divinerelics.capabilities.mjolnir.MjolnirBinding;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpears;
import com.deriys.divinerelics.capabilities.teammates.Teammates;
import com.deriys.divinerelics.capabilities.thor.FightsThor;
import com.deriys.divinerelics.entities.entity.BrokEntity;
import com.deriys.divinerelics.entities.entity.DraugrEntity;
import com.deriys.divinerelics.entities.entity.HelWalkerEntity;
import com.deriys.divinerelics.entities.entity.SindriEntity;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DREntitiyTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class DRModEventBusEvents {
    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DREntitiyTypes.DRAUGR.get(), DraugrEntity.createAttributes().build());
        // Each mob uses its own attribute set; Hel Walkers used the Draugr one, so every "Hel Walker ..." stat in the
        // config was ignored (Sindri's set is identical to Brok's, switched for consistency).
        event.put(DREntitiyTypes.HEL_WALKER.get(), HelWalkerEntity.createAttributes().build());
        event.put(DREntitiyTypes.BROK.get(), BrokEntity.createAttributes().build());
        event.put(DREntitiyTypes.SINDRI.get(), SindriEntity.createAttributes().build());
        event.put(DREntitiyTypes.THOR.get(), ThorEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void commonSetup(FMLCommonSetupEvent event) {
        // All mods run their setup at the same time, and this list is not made for that: two mods adding to it at once could
        // damage it. enqueueWork lets them take turns.
        event.enqueueWork(() -> {
            SpawnPlacements.register(DREntitiyTypes.DRAUGR.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.WORLD_SURFACE, DraugrEntity::canSpawn);
            SpawnPlacements.register(DREntitiyTypes.HEL_WALKER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.WORLD_SURFACE, HelWalkerEntity::canSpawn);
        });
    }

    /** Lived in DREvents before, which listens to the game's events; this one is only sent to the mod's own event bus. */
    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.register(MjolnirBinding.class);
        event.register(Teammates.class);
        event.register(LeviathanBinding.class);
        event.register(StuckSpears.class);
        event.register(FightsThor.class);
    }
}
