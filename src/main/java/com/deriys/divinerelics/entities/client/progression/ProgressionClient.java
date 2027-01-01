package com.deriys.divinerelics.entities.client.progression;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRBlockEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What the way to the relics needs on the clients. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ProgressionClient {
    private ProgressionClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(DRBlockEntities.FIND.get(), FindRenderer::new);
    }
}
