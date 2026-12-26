package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.model.BrokModel;
import com.deriys.divinerelics.entities.entity.BrokEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;


public class BrokRenderer extends GeoEntityRenderer<BrokEntity> {
    // Asked for on every drawn frame, so created once instead of each time.
    private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/brok.png");

    public BrokRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new BrokModel());
        this.shadowRadius = 0.5f;
        this.addLayer(new StuckSpearLayer<>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(BrokEntity animatable) {
        return TEXTURE;
    }

    @Override
    public RenderType getRenderType(BrokEntity animatable, float partialTick, PoseStack poseStack,
                                    @Nullable MultiBufferSource bufferSource,
                                    @Nullable VertexConsumer buffer, int packedLight, ResourceLocation texture) {

        poseStack.scale(0.9f, 0.9f, 0.9f);

        return super.getRenderType(animatable, partialTick, poseStack, bufferSource, buffer, packedLight, texture);
    }
}
