package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.AxePose;
import com.deriys.divinerelics.entities.entity.BounceFlight;
import com.deriys.divinerelics.entities.entity.ReturnFlight;
import com.deriys.divinerelics.entities.entity.ThrownLeviathanAxe;
import com.deriys.divinerelics.init.DRItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/** Draws the item model itself, so the axe looks the same in the hand and in the air. */
@OnlyIn(Dist.CLIENT)
public class ThrownLeviathanRenderer extends EntityRenderer<ThrownLeviathanAxe> {
    private static final float SCALE = 0.95F;
    private static final ReturnPose.Style STYLE = ReturnPose::axe;
    /** From the edge of the blade, the top of the head, the spike behind it, and the handle. */
    private static final ReturnTrail TRAIL = new ReturnTrail(new double[][]{{-0.008D, 0.46D}, {-0.048D, 0.26D}, {-0.048D, 0.06D}, {0.012D, -0.08D}, {0.352D, -0.06D}, {0.74D, 0.06D}, {0.36D, 0.6D}}, new double[]{-0.375D * SCALE, -SCALE}, new int[]{0x74, 0xE8, 0xF0});
    private final ItemRenderer itemRenderer;
    private final ItemStack leviathanAxe = new ItemStack(DRItems.LEVIATHAN_AXE.get());

    public ThrownLeviathanRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    /** Whose hand the weapon is flying back to, or {@code null} if it is not on its way back (on this client). */
    @Nullable
    private static LivingEntity returnOwner(ThrownLeviathanAxe entityIn) {
        return entityIn.returnFlight().path() != null && entityIn.getOwner() instanceof LivingEntity owner ? owner : null;
    }

    /** The game moves entities in straight lines from tick to tick. The way back is a curve and very fast, so it is worked out for every frame, and so is a bounce. */
    @Override
    public Vec3 getRenderOffset(ThrownLeviathanAxe entityIn, float partialTicks) {
        LivingEntity owner = returnOwner(entityIn);
        if (owner == null && entityIn.bounce().isShown()) {
            return entityIn.bounce().pose(partialTicks).position().subtract(entityIn.getPosition(partialTicks));
        }
        return owner == null ? super.getRenderOffset(entityIn, partialTicks)
                : ReturnPose.now(STYLE, entityIn.returnFlight(), owner, partialTicks).position().subtract(entityIn.getPosition(partialTicks));
    }

    /** The streaks can still be in view when the weapon itself is not. */
    @Override
    public boolean shouldRender(ThrownLeviathanAxe entityIn, Frustum frustum, double x, double y, double z) {
        return entityIn.returnFlight().path() != null || entityIn.bounce().isShown() || super.shouldRender(entityIn, frustum, x, y, z);
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownLeviathanAxe thrownLeviathanAxe) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    public void render(ThrownLeviathanAxe entityIn, float entityYaw, float partialTicks, PoseStack matrixStackIn, MultiBufferSource bufferIn, int packedLightIn) {
        LivingEntity owner = returnOwner(entityIn);
        matrixStackIn.pushPose();
        if (owner != null) {
            // The dispatcher has already moved everything to the exact place, see getRenderOffset.
            ReturnFlight flight = entityIn.returnFlight();
            ReturnPose pose = ReturnPose.now(STYLE, flight, owner, partialTicks);
            TRAIL.render(STYLE, flight, pose, ReturnFlight.hand(owner, partialTicks), flight.age() - 1 + partialTicks, matrixStackIn, bufferIn);
            matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(pose.yaw() - 90.0F));
            // Called back in the middle of a bounce, it straightens up at first.
            float bounced = 1.0F - ReturnPose.smooth(flight.path().time(flight.age() - 1 + partialTicks) / 0.25D);
            matrixStackIn.mulPose(Vector3f.XP.rotationDegrees(entityIn.restLean() * bounced));
            matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(pose.angle()));
            matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(entityIn.restTwist() * bounced));
            matrixStackIn.scale(SCALE, SCALE, SCALE);
            matrixStackIn.translate(Mth.lerp(pose.grip(), 0.375D, 0.0D), Mth.lerp(pose.grip(), 0.625D, -0.375D), 0.0D);
        } else if (entityIn.bounce().isShown()) {
            BounceFlight bounce = entityIn.bounce();
            AxePose pose = bounce.pose(partialTicks);
            float strength = ReturnPose.smooth(bounce.time(partialTicks) / 1.2D) * (1.0F - ReturnPose.smooth(bounce.sinceLanding(partialTicks) / 3.5D));
            TRAIL.render(bounce::earlier, bounce.time(partialTicks), 0.0D, strength, matrixStackIn, bufferIn);
            matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(pose.yaw() - 90.0F));
            matrixStackIn.mulPose(Vector3f.XP.rotationDegrees(pose.lean()));
            matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(pose.angle()));
            matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(pose.twist()));
            matrixStackIn.scale(SCALE, SCALE, SCALE);
            matrixStackIn.translate(0.375D, 0.625D, 0.0D);
        } else {
            matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(Mth.lerp(partialTicks, entityIn.yRotO, entityIn.getYRot()) - 90.0F));
            matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(entityIn.restingAngle(partialTicks)));
            matrixStackIn.scale(SCALE, SCALE, SCALE);
            // The axe spins around a point in its blade, close to the head, not around the middle of the item model.
            matrixStackIn.translate(0.375D, 0.625D, 0.0D);
        }
        matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(180.0F));
        this.itemRenderer.renderStatic(null, this.leviathanAxe, ItemTransforms.TransformType.NONE, false, matrixStackIn, bufferIn, entityIn.level, packedLightIn, OverlayTexture.NO_OVERLAY, entityIn.getId());
        matrixStackIn.popPose();
        super.render(entityIn, entityYaw, partialTicks, matrixStackIn, bufferIn, packedLightIn);
    }
}