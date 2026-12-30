package com.deriys.divinerelics.event;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.blades.BladeModel;
import com.deriys.divinerelics.entities.client.blades.BladesHud;
import com.deriys.divinerelics.entities.client.ice.ChargedAxeModel;
import com.deriys.divinerelics.entities.client.render.HammerInHandModel;
import com.deriys.divinerelics.entities.client.shield.ShieldModel;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.entities.client.render.WeaponRunes;
import com.deriys.divinerelics.entities.client.runic.RunicHud;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRKeyBindings;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterNamedRenderTypesEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What the mod registers on the clients when the game starts. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class DRClientSetupEvents {
    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(WeaponRunes.MJOLNIR::color, DRItems.MJOLNIR.get());
        event.register(WeaponRunes.LEVIATHAN_AXE::color, DRItems.LEVIATHAN_AXE.get());
        event.register(BladeModel::colorInMenus, DRItems.BLADES_OF_CHAOS.get());
    }

    @SubscribeEvent
    public static void onNamedRenderTypes(RegisterNamedRenderTypesEvent event) {
        event.register("unshaded", RenderType.cutout(), UnshadedRenderType.ITEM);
    }

    /** One blade alone, which is never an item: {@link BladeModel} draws it into both hands. */
    @SubscribeEvent
    public static void onAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BladeModel.LOCATION);
    }

    @SubscribeEvent
    public static void onGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "blades_of_chaos", BladesHud::render);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "runic_attacks", RunicHud::render);
    }

    /** Lets the hammer be held in another way during a flight, and the shield open on the arm; the models themselves stay the same. */
    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.BakingCompleted event) {
        event.getModels().computeIfPresent(new ModelResourceLocation(DRItems.MJOLNIR.getId(), "inventory"), (name, model) -> new HammerInHandModel(model));
        event.getModels().computeIfPresent(new ModelResourceLocation(DRItems.LEVIATHAN_AXE.getId(), "inventory"), (name, model) -> new ChargedAxeModel(model));
        event.getModels().computeIfPresent(new ModelResourceLocation(DRItems.GUARDIAN_SHIELD.getId(), "inventory"), (name, model) -> new ShieldModel(model));
    }

    @SubscribeEvent
    public static void onKeyRegister(RegisterKeyMappingsEvent event){
        event.register(DRKeyBindings.OFFHAND_SHIELD_KEY);
        event.register(DRKeyBindings.RUNIC_ATTACK_KEY);
    }
}
