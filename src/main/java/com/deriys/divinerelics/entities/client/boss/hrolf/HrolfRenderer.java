package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws King Hrolf Kraki. */
public class HrolfRenderer extends MiniBossRenderer<Hrolf> {
    public HrolfRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.HROLF.get(), "hrolf", 1.0F, 0.7F, HrolfShow::new);
        this.glows("hrolf_glow", boss -> 1.0D);
    }
}
