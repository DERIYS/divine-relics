package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.model.DraugrModel;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.entity.DraugrEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public class DraugrRenderer extends CreatureRenderer<DraugrEntity> {
    private static final ResourceLocation GLOW_TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/draugr_glow.png");

    public DraugrRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new DraugrModel());
        this.shadowRadius = 0.5f;
        this.drawnAt(1.2F);
        this.addLayer(new StuckSpearLayer<>(this));
        // His eyes, the hot end of his sword, and the fire that smoulders in his heart: 8 x 9 pictures, 7.2 seconds in all.
        this.addLayer(new GlowLayer<>(this, GLOW_TEXTURE, 8, 9, 2));
    }

    @Override
    public Vec3 getRenderOffset(DraugrEntity draugr, float partialTick) {
        return super.getRenderOffset(draugr, partialTick).add(MotosignirClient.trembles(draugr, partialTick));
    }
}
