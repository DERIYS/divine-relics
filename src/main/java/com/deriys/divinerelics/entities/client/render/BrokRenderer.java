package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.client.model.BrokModel;
import com.deriys.divinerelics.entities.entity.BrokEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class BrokRenderer extends CreatureRenderer<BrokEntity> {
    public BrokRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new BrokModel());
        this.shadowRadius = 0.5f;
        this.drawnAt(0.9F);
        this.addLayer(new StuckSpearLayer<>(this));
    }
}
