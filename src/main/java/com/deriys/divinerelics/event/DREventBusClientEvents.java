package com.deriys.divinerelics.event;

import net.minecraft.client.resources.model.ModelResourceLocation;
import com.deriys.divinerelics.entities.client.render.HammerInHandModel;
import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.DRModelLayers;
import com.deriys.divinerelics.entities.client.model.ThrownDraupnirSpearModel;
import com.deriys.divinerelics.entities.client.model.ThrownLeviathanModel;
import com.deriys.divinerelics.entities.client.model.ThrownMjolnirModel;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.entities.client.render.WeaponRunes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRKeyBindings;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterNamedRenderTypesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class DREventBusClientEvents {
    @SubscribeEvent
    public static void registerLayer(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DRModelLayers.DRAUPNIR_SPEAR_LAYER, ThrownDraupnirSpearModel::createBodyLayer);
        event.registerLayerDefinition(DRModelLayers.MJOLNIR_LAYER, ThrownMjolnirModel::createBodyLayer);
        event.registerLayerDefinition(DRModelLayers.LEVIATHAN_AXE_LAYER, ThrownLeviathanModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(WeaponRunes.MJOLNIR::color, DRItems.MJOLNIR.get());
        event.register(WeaponRunes.LEVIATHAN_AXE::color, DRItems.LEVIATHAN_AXE.get());
    }

    @SubscribeEvent
    public static void onNamedRenderTypes(RegisterNamedRenderTypesEvent event) {
        event.register("unshaded", RenderType.cutout(), UnshadedRenderType.ITEM);
    }

    /** Lets the hammer be held in another way during a flight; the model itself stays the same. */
    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.BakingCompleted event) {
        event.getModels().computeIfPresent(new ModelResourceLocation(DRItems.MJOLNIR.getId(), "inventory"), (name, model) -> new HammerInHandModel(model));
    }

    @SubscribeEvent
    public static void onKeyRegister(RegisterKeyMappingsEvent event){
        event.register(DRKeyBindings.OFFHAND_SHIELD_KEY);
    }
}
