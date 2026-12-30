package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.client.model.SindriModel;
import com.deriys.divinerelics.entities.entity.SindriEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class SindriRenderer extends CreatureRenderer<SindriEntity> {
    public SindriRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new SindriModel());
        this.shadowRadius = 0.5f;
        this.drawnAt(0.9F);
        this.addLayer(new StuckSpearLayer<>(this));
    }
}
