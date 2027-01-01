package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.GeoBlockRenderer;

import javax.annotation.Nullable;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

/**
 * Draws a Mystic Gateway. Every piece is drawn once with as much moss as it still has, then once more as brightly as it shines, and while ring and World Tree burn into the wood, their fire on top. Light and dust
 * around it: {@link GatewayLight} and {@link GatewayDust}.
 */
@OnlyIn(Dist.CLIENT)
public class GatewayRenderer extends GeoBlockRenderer<MysticGatewayEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(DivineRelics.MODID, "geo/mystic_gateway.geo.json");
    private static final ResourceLocation ANIMATIONS = new ResourceLocation(DivineRelics.MODID, "animations/mystic_gateway.animation.json");
    private static final ResourceLocation CLEAN = picture("");
    private static final int MOSS_STEPS = 5;
    private static final int BURN_STEPS = 10;
    /** The stones with all their moss, with less and less of it, and at last with none. */
    private static final RenderType[] STONES = IntStream.rangeClosed(0, MOSS_STEPS).mapToObj(step -> RenderType.entityCutout(step == MOSS_STEPS ? CLEAN : picture("_moss_" + step))).toArray(RenderType[]::new);
    private static final RenderType GLOW = RenderType.entityTranslucentEmissive(picture("_glow"));
    private static final RenderType[] BURNS = IntStream.rangeClosed(1, BURN_STEPS).mapToObj(step -> RenderType.entityTranslucentEmissive(picture("_burn_" + step))).toArray(RenderType[]::new);
    private static final double HARDLY = 0.02D;
    private static final int VIEW_DISTANCE = 96;

    /** How strongly each piece is drawn right now. Those with 0 are left out. */
    private ToDoubleFunction<String> strength = piece -> 1.0D;

    public GatewayRenderer(BlockEntityRendererProvider.Context context) {
        super(context, new AnimatedGeoModel<>() {
            @Override
            public ResourceLocation getModelResource(MysticGatewayEntity gateway) {
                return MODEL;
            }

            @Override
            public ResourceLocation getTextureResource(MysticGatewayEntity gateway) {
                return CLEAN;
            }

            @Override
            public ResourceLocation getAnimationResource(MysticGatewayEntity gateway) {
                return ANIMATIONS;
            }
        });
    }

    private static ResourceLocation picture(String name) {
        return new ResourceLocation(DivineRelics.MODID, "textures/entity/mystic_gateway/mystic_gateway" + name + ".png");
    }

    @Override
    public void render(MysticGatewayEntity gateway, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        super.render(gateway, partialTick, poseStack, buffers, light);
        GatewayLight.draw(gateway, partialTick, poseStack, buffers, light);
    }

    @Override
    public void render(GeoModel model, MysticGatewayEntity gateway, float partialTick, RenderType type, PoseStack poseStack, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer, int light, int overlay,
                       float red, float green, float blue, float alpha) {
        if (buffers == null) {
            return;
        }
        double falls = GatewayTimes.falling(gateway, partialTick);
        if (falls >= 0.0D) {
            for (int i = 0; i <= MOSS_STEPS; i++) {
                int step = i;
                this.strength = piece -> (int) (GatewayTimes.TIMES.stillClean(piece, falls) * MOSS_STEPS + 1.0E-4D) == step ? 1.0D : 0.0D;
                super.render(model, gateway, partialTick, STONES[step], poseStack, buffers, null, light, overlay, red, green, blue, alpha);
            }
            this.strength = piece -> GatewayTimes.TIMES.fading(piece, falls);
            super.render(model, gateway, partialTick, GLOW, poseStack, buffers, null, LightTexture.FULL_BRIGHT, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            this.strength = piece -> 1.0D;
            return;
        }
        double t = GatewayTimes.seconds(gateway, partialTick);
        for (int i = 0; i <= MOSS_STEPS; i++) {
            int step = i;
            boolean isMoving = t > 0.0D && t <= GatewayTimes.WHOLE;
            if (isMoving || step == (t <= 0.0D ? 0 : MOSS_STEPS)) {
                this.strength = isMoving ? piece -> (int) (GatewayTimes.TIMES.cleaned(piece, t) * MOSS_STEPS + 1.0E-4D) == step ? 1.0D : 0.0D : piece -> 1.0D;
                super.render(model, gateway, partialTick, STONES[step], poseStack, buffers, null, light, overlay, red, green, blue, alpha);
            }
        }
        if (t > 0.0D) {
            this.strength = piece -> GatewayTimes.TIMES.glow(gateway, piece, t, partialTick);
            super.render(model, gateway, partialTick, GLOW, poseStack, buffers, null, LightTexture.FULL_BRIGHT, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        if (t > GatewayTimes.RING && t < GatewayTimes.COLD) {
            double heat = 1.0D - GatewayTimes.smooth(GatewayTimes.part(t, GatewayTimes.COOLS, GatewayTimes.COLD));
            int step = Math.min(BURN_STEPS - 1, (int) ((t - GatewayTimes.RING) / (GatewayTimes.BURNT - GatewayTimes.RING) * BURN_STEPS));
            this.strength = piece -> piece.startsWith("stone") ? 0.0D : heat;
            super.render(model, gateway, partialTick, BURNS[step], poseStack, buffers, null, LightTexture.FULL_BRIGHT, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        this.strength = piece -> 1.0D;
    }

    @Override
    public void renderCubesOfBone(GeoBone bone, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, float red, float green, float blue, float alpha) {
        double strong = this.strength.applyAsDouble(bone.getName());
        if (strong > HARDLY) {
            super.renderCubesOfBone(bone, poseStack, buffer, light, overlay, red, green, blue, (float) (alpha * strong));
        }
    }

    /** What lies around the block is still seen when the block itself is not. */
    @Override
    public boolean shouldRenderOffScreen(@NotNull BlockEntity gateway) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
