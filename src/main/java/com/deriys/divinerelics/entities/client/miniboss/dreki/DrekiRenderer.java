package com.deriys.divinerelics.entities.client.miniboss.dreki;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class DrekiRenderer extends MiniBossRenderer<Dreki> {
    public DrekiRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.DREKI.get(), "dreki", 1.0F, 1.5F, DrekiShow::new);
        this.glows("dreki_glow", dreki -> 1.0D);
    }
}
