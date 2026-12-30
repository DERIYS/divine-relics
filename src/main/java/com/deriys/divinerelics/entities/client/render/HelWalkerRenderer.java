package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.model.HelWalkerModel;
import com.deriys.divinerelics.entities.entity.HelWalkerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class HelWalkerRenderer extends CreatureRenderer<HelWalkerEntity> {
    private static final ResourceLocation GLOW_TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/hel_walker_glow.png");

    public HelWalkerRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new HelWalkerModel());
        this.shadowRadius = 0.5f;
        this.addLayer(new StuckSpearLayer<>(this));
        // His eyes, the marks on his arms and the ice.
        this.addLayer(new GlowLayer<>(this, GLOW_TEXTURE));
    }
}
