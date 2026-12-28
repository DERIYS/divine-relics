package com.deriys.divinerelics.entities.client.miniboss.traveller;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class TravellerRenderer extends MiniBossRenderer<Traveller> {
    public TravellerRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.TRAVELLER.get(), "traveller", 0.7F, 0.7F, TravellerShow::new);
        this.glows("traveller_glow", traveller -> 1.0D);
    }
}
