package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.GeoBlockRenderer;

/** Draws King Hrolf's grave, and its runes as bright as they are at the moment. */
public class HrolfGraveRenderer extends GeoBlockRenderer<HrolfGraveEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(DivineRelics.MODID, "geo/hrolf_grave.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/hrolf_grave.png");
    private static final ResourceLocation ANIMATIONS = new ResourceLocation(DivineRelics.MODID, "animations/hrolf_grave.animation.json");
    private static final RenderType GLOW = RenderType.entityTranslucentEmissive(new ResourceLocation(DivineRelics.MODID, "textures/entity/hrolf_grave_glow.png"));

    public HrolfGraveRenderer(BlockEntityRendererProvider.Context context) {
        super(context, new AnimatedGeoModel<>() {
            @Override
            public ResourceLocation getModelResource(HrolfGraveEntity grave) {
                return MODEL;
            }

            @Override
            public ResourceLocation getTextureResource(HrolfGraveEntity grave) {
                return TEXTURE;
            }

            @Override
            public ResourceLocation getAnimationResource(HrolfGraveEntity grave) {
                return ANIMATIONS;
            }
        });
    }

    @Override
    public void render(GeoModel model, HrolfGraveEntity grave, float partialTick, RenderType type, PoseStack poseStack, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer, int light, int overlay,
                       float red, float green, float blue, float alpha) {
        super.render(model, grave, partialTick, type, poseStack, buffers, buffer, light, overlay, red, green, blue, alpha);
        float glow = (float) GraveShow.glow(grave, partialTick);
        if (buffers != null && glow > 0.0F) {
            super.render(model, grave, partialTick, GLOW, poseStack, buffers, null, LightTexture.FULL_BRIGHT, overlay, 1.0F, 1.0F, 1.0F, glow);
        }
    }

    /** What lies around the block is still seen when the block itself is not. */
    @Override
    public boolean shouldRenderOffScreen(@NotNull BlockEntity grave) {
        return true;
    }
}
