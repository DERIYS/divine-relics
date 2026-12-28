package com.deriys.divinerelics.entities.client.miniboss.frostancient;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class FrostAncientRenderer extends MiniBossRenderer<FrostAncient> {
    public FrostAncientRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.FROST_ANCIENT.get(), "frost_ancient", 1.0F, 1.4F, FrostAncientShow::new);
        this.dissolves("frost_ancient_dissolve", FrostAncient.DISSOLVES, FrostAncient.DISSOLVED, 0.5D, 0.85D);
        this.glows("frost_ancient_glow", ancient -> ancient.getShow() instanceof FrostAncientShow show ? show.glow() : 1.0D);
    }
}
