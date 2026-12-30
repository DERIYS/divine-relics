package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.bounce.BounceFlight;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.recall.ReturnFlight;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.entities.client.ice.FrozenViews;
import com.deriys.divinerelics.init.DRItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The Leviathan Axe in the air. */
@OnlyIn(Dist.CLIENT)
public class ThrownLeviathanRenderer extends ReturningWeaponRenderer<ThrownLeviathanAxe> {
    private static final float SCALE = 0.95F;
    private static final ReturnPose.Style STYLE = ReturnPose::axe;
    /** From the edge of the blade, the top of the head, the spike behind it, and the handle. */
    private static final ReturnTrail TRAIL = new ReturnTrail(new double[][]{{-0.008D, 0.46D}, {-0.048D, 0.26D}, {-0.048D, 0.06D}, {0.012D, -0.08D}, {0.352D, -0.06D}, {0.74D, 0.06D}, {0.36D, 0.6D}}, new double[]{-0.375D * SCALE, -SCALE}, new int[]{0x74, 0xE8, 0xF0});

    public ThrownLeviathanRenderer(EntityRendererProvider.Context context) {
        super(context, new ItemStack(DRItems.LEVIATHAN_AXE.get()));
    }

    @Override
    protected ReturnPose.Style style(LivingEntity owner) {
        return STYLE;
    }

    @Override
    protected void returns(ThrownLeviathanAxe axe, LivingEntity owner, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        ReturnFlight flight = axe.returnFlight();
        double age = flight.age() - 1 + partialTick;
        ReturnPose pose = ReturnPose.now(STYLE, flight, owner, partialTick);
        TRAIL.render(STYLE, flight, pose, ReturnFlight.hand(owner, partialTick), age, poseStack, buffers);
        poseStack.mulPose(Vector3f.YP.rotationDegrees(pose.yaw() - 90.0F));
        // Called back in the middle of a bounce, it straightens up at first.
        float bounced = 1.0F - ReturnPose.smooth(flight.path().time(age) / 0.25D);
        poseStack.mulPose(Vector3f.XP.rotationDegrees(axe.bounce().restLean() * bounced));
        poseStack.mulPose(Vector3f.ZP.rotationDegrees(pose.angle()));
        poseStack.mulPose(Vector3f.YP.rotationDegrees(axe.bounce().restTwist() * bounced));
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.translate(Mth.lerp(pose.grip(), 0.375D, 0.0D), Mth.lerp(pose.grip(), 0.625D, -0.375D), 0.0D);
    }

    @Override
    protected void bounces(ThrownLeviathanAxe axe, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        BounceFlight bounce = axe.bounce();
        WeaponPose pose = bounce.pose(partialTick);
        TRAIL.render(bounce::earlier, bounce.time(partialTick), 0.0D, streaks(bounce, partialTick), poseStack, buffers);
        poseStack.mulPose(Vector3f.YP.rotationDegrees(pose.yaw() - 90.0F));
        poseStack.mulPose(Vector3f.XP.rotationDegrees(pose.lean()));
        poseStack.mulPose(Vector3f.ZP.rotationDegrees(pose.angle()));
        poseStack.mulPose(Vector3f.YP.rotationDegrees(pose.twist()));
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.translate(0.375D, 0.625D, 0.0D);
    }

    /** In somebody's ice it is drawn together with them, before the ice through which one sees it. */
    @Override
    public boolean shouldRender(ThrownLeviathanAxe axe, Frustum frustum, double x, double y, double z) {
        return !FrozenViews.draws(axe) && super.shouldRender(axe, frustum, x, y, z);
    }

    @Override
    protected void flies(ThrownLeviathanAxe axe, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        WeaponPose stuck = FrozenViews.pose(axe, partialTick);
        poseStack.mulPose(Vector3f.YP.rotationDegrees((stuck == null ? Mth.lerp(partialTick, axe.yRotO, axe.getYRot()) : stuck.yaw()) - 90.0F));
        poseStack.mulPose(Vector3f.ZP.rotationDegrees(stuck == null ? axe.restingAngle(partialTick) : stuck.angle()));
        poseStack.scale(SCALE, SCALE, SCALE);
        // The axe spins around a point in its blade, close to the head, not around the middle of the item model.
        poseStack.translate(0.375D, 0.625D, 0.0D);
    }
}
