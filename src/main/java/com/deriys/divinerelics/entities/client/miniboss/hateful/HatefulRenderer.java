package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class HatefulRenderer extends MiniBossRenderer<Hateful> {
    public HatefulRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.HATEFUL.get(), "hateful", 0.9F, 0.6F, HatefulShow::new);
        this.glows("hateful_glow", hateful -> 1.0D);
    }
}
