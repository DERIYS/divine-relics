package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.model.provider.GeoModelProvider;
import software.bernie.geckolib3.renderers.geo.GeoLayerRenderer;

import java.util.function.ToDoubleFunction;

/** Charcoal that spreads over the Hateful when she dies. It does not glow, so it is as dark as the night around it. */
@OnlyIn(Dist.CLIENT)
class HuskLayer extends GeoLayerRenderer<Hateful> {
    private final RenderType picture;
    private final ToDoubleFunction<Hateful> strength;

    HuskLayer(HatefulRenderer renderer, ResourceLocation picture, ToDoubleFunction<Hateful> strength) {
        super(renderer);
        this.picture = RenderType.entityTranslucent(picture);
        this.strength = strength;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight, Hateful hateful, float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        float shown = hateful.isInvisible() ? 0.0F : (float) this.strength.applyAsDouble(hateful);
        if (shown <= 0.0F) {
            return;
        }
        GeoModelProvider<Hateful> provider = this.getEntityModel();
        VertexConsumer buffer = buffers.getBuffer(this.picture);
        for (GeoBone bone : provider.getModel(provider.getModelResource(hateful)).topLevelBones) {
            this.getRenderer().renderRecursively(bone, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, shown);
        }
    }
}
