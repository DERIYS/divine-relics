package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.model.provider.GeoModelProvider;
import software.bernie.geckolib3.renderers.geo.GeoLayerRenderer;
import software.bernie.geckolib3.renderers.geo.IGeoRenderer;

/**
 * Draws the Draupnir spears stuck in a GeckoLib mob, fixed to the parts of its model they hit.
 * <p>
 * GeckoLib renderers never fire RenderLivingEvent, which draws them for all other creatures.
 */
public class StuckSpearLayer<T extends LivingEntity & IAnimatable> extends GeoLayerRenderer<T> {

    public StuckSpearLayer(IGeoRenderer<T> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        GeoModelProvider<T> provider = this.getEntityModel();
        StuckSpearRenderer.renderOnModel(entity, () -> provider.getModel(provider.getModelResource(entity)), poseStack, bufferSource, packedLight);
    }
}
