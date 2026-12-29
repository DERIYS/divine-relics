package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.model.ThorModel;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.client.thor.DefeatShadow;
import com.deriys.divinerelics.entities.client.thor.DefeatShow;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.thor.ThorDefeat;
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

public class ThorRenderer extends CreatureRenderer<ThorEntity> {
    // Asked for on every drawn frame, so created once instead of each time.
    private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/thor.png");
    private static final ResourceLocation GLOW_TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/thor_glow.png");
    private static final float SCALE = 0.7F;
    private static final float SHADOW = 1.0F;
    private static final double AFTERGLOW_TICKS = 44.0D;
    private final ThorHammerLightning hammerLightning = new ThorHammerLightning();

    public ThorRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new ThorModel());
        this.shadowRadius = SHADOW;
        this.addLayer(new StuckSpearLayer<>(this));
        this.addLayer(new GlowLayer<>(this, GLOW_TEXTURE).withStrength(DefeatShow::runes)); // the runes of Mjölnir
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
        this.shadowRadius = thor.defeat().isOn() ? 0.0F : SHADOW; // he walks away from where he is for the game, and Minecraft's shadow would stay there
        if (thor.defeat().isOn()) {
            this.renderDefeat(thor, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            return;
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
            this.renderHammerLightning(thor, partialTick, poseStack, bufferSource);
        }
        poseStack.popPose();
        ThorFallTrail.render(thor, ticksLeft, partialTick, poseStack, bufferSource);
    }

    /** After Thor himself, because it needs the pose he was just drawn in. */
    private void renderHammerLightning(ThorEntity thor, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource) {
        ResourceLocation modelFile = this.modelProvider.getModelResource(thor);
        this.hammerLightning.render(thor, modelFile, this.modelProvider.getModel(modelFile), SCALE, partialTick, poseStack, bufferSource);
    }

    /** He has been beaten: he walks away, and at last he shoots up into the sky. */
    private void renderDefeat(ThorEntity thor, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        ThorDefeat defeat = thor.defeat();
        double ticks = defeat.ticksSinceLeaving(partialTick);
        Vec3 place = defeat.place(partialTick);
        if (!defeat.isGone(partialTick)) {
            poseStack.pushPose();
            poseStack.translate(place.x, place.y, place.z);
            super.render(thor, entityYaw, partialTick, poseStack, bufferSource, ticks > 0.0D ? LightTexture.FULL_BRIGHT : packedLight);
            this.renderHammerLightning(thor, partialTick, poseStack, bufferSource);
            poseStack.popPose();
            DefeatShow.drawn(thor, this.modelProvider.getModel(this.modelProvider.getModelResource(thor)), SCALE, partialTick);
            DefeatShadow.render(thor, partialTick, poseStack, bufferSource);
        }
        if (ticks > 0.0D) { // behind him, from where he has jumped off
            Vec3 feet = thor.getPosition(partialTick);
            Vec3 start = defeat.stance().body(ThorDefeat.LEAVES / 20.0D, feet).subtract(feet);
            double ground = defeat.stance().shift(partialTick).y;
            poseStack.pushPose();
            poseStack.translate(start.x, ground, start.z);
            ThorFallTrail.renderLeaving(thor, ticks, feet.add(start.x, ground, start.z), partialTick, poseStack, bufferSource);
            poseStack.popPose();
        }
    }
}
