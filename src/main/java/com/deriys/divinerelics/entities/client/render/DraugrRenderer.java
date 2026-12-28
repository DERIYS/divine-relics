package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.model.DraugrModel;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.entity.DraugrEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;


public class DraugrRenderer extends GeoEntityRenderer<DraugrEntity> {
    // Asked for on every drawn frame, so created once instead of each time.
    private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/draugr.png");
    private static final ResourceLocation GLOW_TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/draugr_glow.png");

    public DraugrRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new DraugrModel());
        this.shadowRadius = 0.5f;
        this.addLayer(new StuckSpearLayer<>(this));
        // His eyes, the hot end of his sword, and the fire that smoulders in his heart: 8 x 9 pictures, 7.2 seconds in all.
        this.addLayer(new GlowLayer<>(this, GLOW_TEXTURE, 8, 9, 2));
    }

    @Override
    public ResourceLocation getTextureLocation(DraugrEntity animatable) {
        return TEXTURE;
    }

    @Override
    public Vec3 getRenderOffset(DraugrEntity draugr, float partialTick) {
        return super.getRenderOffset(draugr, partialTick).add(MotosignirClient.trembles(draugr, partialTick));
    }

    @Override
    public RenderType getRenderType(DraugrEntity animatable, float partialTick, PoseStack poseStack,
                                    @Nullable MultiBufferSource bufferSource,
                                    @Nullable VertexConsumer buffer, int packedLight, ResourceLocation texture) {

        poseStack.scale(1.2f, 1.2f, 1.2f);

        return super.getRenderType(animatable, partialTick, poseStack, bufferSource, buffer, packedLight, texture);
    }
}
