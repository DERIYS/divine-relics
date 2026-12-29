package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws Sigrun. */
public class SigrunRenderer extends MiniBossRenderer<Sigrun> {
    public SigrunRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.SIGRUN.get(), "sigrun", 1.0F, 0.7F, SigrunShow::new);
        this.glows("sigrun_glow", boss -> 1.0D);
    }
}
