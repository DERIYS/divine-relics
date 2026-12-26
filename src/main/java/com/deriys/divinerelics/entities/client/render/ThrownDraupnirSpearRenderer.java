package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The spear in the air and in blocks; {@link StuckSpearRenderer} draws those in creatures in the same way. */
@OnlyIn(Dist.CLIENT)
public class ThrownDraupnirSpearRenderer extends EntityRenderer<ThrownDraupnirSpear> {
    /** Puts the tip 0.44 blocks in front of the entity's position: the model's own tip is 0.75 blocks from its centre. */
    private static final double MODEL_CENTRE = 0.31D;
    /** The spear starts at the eyes of its thrower and is not drawn as long as the camera is this close to its shaft. */
    private static final double CLEARANCE = 0.8D;
    private static final int LEAVES_WITHIN_TICKS = 2;

    public ThrownDraupnirSpearRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    public void render(ThrownDraupnirSpear entityIn, float entityYaw, float partialTicks, PoseStack matrixStackIn, MultiBufferSource bufferIn, int packedLightIn) {
        if (entityIn.tickCount <= LEAVES_WITHIN_TICKS && this.isAroundCamera(entityIn, partialTicks)) {
            return;
        }
        matrixStackIn.pushPose();
        matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(Mth.lerp(partialTicks, entityIn.yRotO, entityIn.getYRot()) - 90.0F));
        matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(Mth.lerp(partialTicks, entityIn.xRotO, entityIn.getXRot()) + 90.0F));
        matrixStackIn.mulPose(Vector3f.YN.rotationDegrees(entityIn.spin(partialTicks)));
        matrixStackIn.translate(0.0D, MODEL_CENTRE, 0.0D);
        matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(180.0F));
        ThrownSpearDrawing.draw(matrixStackIn, bufferIn, packedLightIn, entityIn.secondsSinceLanding(partialTicks));
        matrixStackIn.popPose();
        super.render(entityIn, entityYaw, partialTicks, matrixStackIn, bufferIn, packedLightIn);
    }

    private boolean isAroundCamera(ThrownDraupnirSpear spear, float partialTicks) {
        Vec3 toCamera = this.entityRenderDispatcher.camera.getPosition().subtract(spear.getPosition(partialTicks));
        Vec3 direction = spear.flightDirection();
        double along = toCamera.dot(direction);
        return along > -ThrownDraupnirSpear.FULL_LENGTH_BEHIND - CLEARANCE && along < CLEARANCE
                && toCamera.subtract(direction.scale(along)).lengthSqr() < CLEARANCE * CLEARANCE;
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownDraupnirSpear thrownDraupnirSpear) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
