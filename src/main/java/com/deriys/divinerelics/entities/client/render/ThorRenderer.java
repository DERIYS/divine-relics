package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.model.ThorModel;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.thor.ThorFall;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

public class ThorRenderer extends GeoEntityRenderer<ThorEntity> {
    // Asked for on every drawn frame, so created once instead of each time.
    private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/thor.png");
    private static final ResourceLocation GLOW_TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/thor_glow.png");
    private static final float SCALE = 0.7F;
    private static final double AFTERGLOW_TICKS = 44.0D;
    private final ThorHammerLightning hammerLightning = new ThorHammerLightning();

    public ThorRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new ThorModel());
        this.shadowRadius = 1f;
        this.addLayer(new StuckSpearLayer<>(this));
        this.addLayer(new GlowLayer<>(this, GLOW_TEXTURE)); // the runes of Mjölnir
    }

    @Override
    public ResourceLocation getTextureLocation(ThorEntity animatable) {
        return TEXTURE;
    }

    @Override
    public Vec3 getRenderOffset(ThorEntity thor, float partialTick) {
        return super.getRenderOffset(thor, partialTick).add(MotosignirClient.trembles(thor, partialTick));
    }

    @Override
    public RenderType getRenderType(ThorEntity animatable, float partialTick, PoseStack poseStack,
                                    @Nullable MultiBufferSource bufferSource,
                                    @Nullable VertexConsumer buffer, int packedLight, ResourceLocation texture) {

        poseStack.scale(SCALE, SCALE, SCALE);

        return super.getRenderType(animatable, partialTick, poseStack, bufferSource, buffer, packedLight, texture);
    }

    @Override
    public void render(ThorEntity thor, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (!thor.isSummoningComplete() && thor.isInvisible()) {
            return; // spectators see everything invisible, but he is not here yet
        }
        double ticksLeft = thor.ticksUntilLanding(partialTick);
        boolean falls = ticksLeft > 0.0D;
        poseStack.pushPose();
        if (falls) { // he is drawn on his way through the sky, blazing with lightning
            Vec3 way = ThorFall.offset(ticksLeft, thor.getYRot());
            poseStack.translate(way.x, way.y, way.z);
            packedLight = LightTexture.FULL_BRIGHT;
        } else if (ticksLeft > -AFTERGLOW_TICKS) { // charged with lightning, he still glows when he gets up
            int light = (int) (15.0D * (1.0D + ticksLeft / AFTERGLOW_TICKS));
            packedLight = LightTexture.pack(Math.max(LightTexture.block(packedLight), light), LightTexture.sky(packedLight));
        }
        super.render(thor, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        if (!thor.isInvisible() && thor.isAlive()) {
            // After Thor himself, because it needs the pose he was just drawn in.
            ResourceLocation modelFile = this.modelProvider.getModelResource(thor);
            this.hammerLightning.render(thor, modelFile, this.modelProvider.getModel(modelFile), SCALE, partialTick, poseStack, bufferSource);
        }
        poseStack.popPose();
        ThorFallTrail.render(thor, ticksLeft, partialTick, poseStack, bufferSource);
    }
}
