package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.model.HelWalkerModel;
import com.deriys.divinerelics.entities.entity.HelWalkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;


public class HelWalkerRenderer extends GeoEntityRenderer<HelWalkerEntity> {
    // Asked for on every drawn frame, so created once instead of each time.
    private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/hel_walker.png");
    private static final ResourceLocation GLOW_TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/hel_walker_glow.png");

    public HelWalkerRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new HelWalkerModel());
        this.shadowRadius = 0.5f;
        this.addLayer(new StuckSpearLayer<>(this));
        // His eyes, the marks on his arms and the ice.
        this.addLayer(new GlowLayer<>(this, GLOW_TEXTURE));
    }

    @Override
    public ResourceLocation getTextureLocation(HelWalkerEntity animatable) {
        return TEXTURE;
    }

    @Override
    public RenderType getRenderType(HelWalkerEntity animatable, float partialTick, PoseStack poseStack,
                                    @Nullable MultiBufferSource bufferSource,
                                    @Nullable VertexConsumer buffer, int packedLight, ResourceLocation texture) {

//        poseStack.scale(1.2f, 1.2f, 1.2f);

        return super.getRenderType(animatable, partialTick, poseStack, bufferSource, buffer, packedLight, texture);
    }
}
