package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.bounce.BounceFlight;
import com.deriys.divinerelics.bounce.HammerBounce;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.recall.ReturnFlight;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.init.DRItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Random;

/** Mjölnir in the air, with the lightning that plays around it. */
@OnlyIn(Dist.CLIENT)
public class ThrownMjolnirRenderer extends ReturningWeaponRenderer<ThrownMjolnir> {
    private static final float SCALE = 0.8F;
    /** How many bolts play around its head on the way out, and on the way back. */
    private static final int BOLTS_OUT = 4;
    private static final int BOLTS_BACK = 2;
    /** How many more than one there are at most while it bounces off, and where the middle of its head is then. */
    private static final int BOLTS_GATHERED = 5;
    private static final double HEAD = 0.17D;
    /** From the corners and the middle of the head, and from the handle. */
    private static final ReturnTrail TRAIL = new ReturnTrail(new double[][]{{0.38D, 0.32D}, {-0.38D, 0.32D}, {0.38D, 0.02D}, {-0.38D, 0.02D}, {0.0D, 0.1D}, {0.0D, 0.55D}}, new double[]{0.0D, -SCALE}, new int[]{0x6F, 0xD0, 0xFF});

    public ThrownMjolnirRenderer(EntityRendererProvider.Context context) {
        super(context, new ItemStack(DRItems.MJOLNIR.get()));
    }

    @Override
    protected ReturnPose.Style style(LivingEntity owner) {
        return owner instanceof ThorEntity ? ReturnPose::hammerOfThor : ReturnPose::hammer;
    }

    @Override
    protected void returns(ThrownMjolnir hammer, LivingEntity owner, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        ReturnFlight flight = hammer.returnFlight();
        double age = flight.age() - 1 + partialTick;
        double time = flight.path().time(age);
        ReturnPose.Style style = this.style(owner);
        ReturnPose pose = ReturnPose.now(style, flight, owner, partialTick);
        TRAIL.render(style, flight, pose, ReturnFlight.hand(owner, partialTick), age, poseStack, buffers);
        if (time > 0.15D && time < 0.9D) {
            Vec3 head = pose.point(0.0D, -SCALE * pose.grip()).subtract(pose.position());
            Vec3 back = flight.path().heading(age, ReturnFlight.hand(owner, partialTick)).reverse();
            crackle(hammer, partialTick, poseStack, buffers, head, back, BOLTS_BACK, 1.0D);
        }
        poseStack.mulPose(Vector3f.YP.rotationDegrees(pose.yaw() - 90.0F));
        // Called back in the middle of a bounce, it straightens up at first.
        poseStack.mulPose(Vector3f.XP.rotationDegrees(hammer.bounce().restLean() * (1.0F - ReturnPose.smooth(time / 0.25D))));
        poseStack.mulPose(Vector3f.ZP.rotationDegrees(pose.angle()));
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.translate(0.0D, Mth.lerp(pose.grip(), 0.75D, -0.25D), 0.0D);
    }

    @Override
    protected void bounces(ThrownMjolnir hammer, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        tether(hammer, partialTick, poseStack, buffers);
        BounceFlight bounce = hammer.bounce();
        WeaponPose pose = bounce.pose(partialTick);
        double time = bounce.time(partialTick);
        TRAIL.render(bounce::earlier, time, 0.0D, streaks(bounce, partialTick), poseStack, buffers);
        if (bounce.sinceLanding(partialTick) < 0.0D && bounce.path() instanceof HammerBounce way) {
            float charge = way.charge(time);
            crackle(hammer, partialTick, poseStack, buffers, pose.point(0.0D, HEAD).subtract(pose.position()), Vec3.ZERO, Math.round(1.0F + BOLTS_GATHERED * charge), 0.5D + 0.25D * charge);
        }
        poseStack.mulPose(Vector3f.YP.rotationDegrees(pose.yaw() - 90.0F));
        poseStack.mulPose(Vector3f.XP.rotationDegrees(pose.lean()));
        poseStack.mulPose(Vector3f.ZP.rotationDegrees(pose.angle()));
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.translate(0.0D, 0.75D, 0.0D);
    }

    @Override
    protected void flies(ThrownMjolnir hammer, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        tether(hammer, partialTick, poseStack, buffers);
        if (hammer.isCrackling()) {
            crackle(hammer, partialTick, poseStack, buffers, Vec3.ZERO, hammer.getDeltaMovement().normalize().reverse(), BOLTS_OUT, 1.0D);
        }
        poseStack.mulPose(Vector3f.YP.rotationDegrees(Mth.lerp(partialTick, hammer.yRotO, hammer.getYRot()) - 90.0F));
        poseStack.mulPose(Vector3f.ZP.rotationDegrees(hammer.restingAngle(partialTick)));
        poseStack.scale(SCALE, SCALE, SCALE);
        // The entity's origin lies 1.25 blocks along the handle, with the head pointing away from it.
        poseStack.translate(0.0D, 0.75D, 0.0D);
    }

    /** The lightning to its owner can still be in view when the hammer itself is not. */
    @Override
    public boolean shouldRender(ThrownMjolnir hammer, Frustum frustum, double x, double y, double z) {
        return HammerFlight.isTowing(hammer) || super.shouldRender(hammer, frustum, x, y, z);
    }

    /**
     * Bolts that leap from the head of the flying hammer. Each lasts for two to three ticks and changes its shape in every tick.
     *
     * @param head where the head is, seen from the place that is being drawn
     * @param back against the direction of the flight; most of the bolts go there
     * @param size how long they are, 1 as in the flight
     */
    private static void crackle(ThrownMjolnir hammer, float partialTick, PoseStack poseStack, MultiBufferSource buffers, Vec3 head, Vec3 back, int bolts, double size) {
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        double time = hammer.tickCount + partialTick;
        for (int i = 0; i < bolts; i++) {
            double turn = time / 2.6D + i * 0.37D;
            long number = (long) turn;
            double part = turn - number;
            if (part > 0.8D) {
                continue; // a short pause before the next one
            }
            Random random = new Random(hammer.getId() * 31L + i * 1009L + number * 7907L);
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().add(back.scale(0.8D)).normalize();
            Vec3 root = head.add(way.scale(0.28D));
            LightningArc.draw(buffer, matrix, root, root.add(way.scale(size * (0.6D + 0.8D * random.nextDouble()))), random.nextLong() + (long) time, 0.024D, (float) Math.min(1.0D, (0.8D - part) * 4.0D));
        }
    }

    /** Lightning between the hammer and the player it pulls along, if it does. */
    private static void tether(ThrownMjolnir hammer, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!(hammer.getOwner() instanceof Player rider) || !HammerFlight.isTowing(hammer)) {
            return;
        }
        Vec3 way = ReturnFlight.hand(rider, partialTick).subtract(hammer.getPosition(partialTick));
        if (rider != Minecraft.getInstance().player || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            way = rider.getPosition(partialTick).add(0.0D, 0.4D, 0.0D).add(way.normalize().scale(-1.1D)).subtract(hammer.getPosition(partialTick));
        }
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        int parts = Mth.clamp((int) Math.ceil(way.length() / 5.0D), 1, 14);
        for (int strand = 0; strand < 2; strand++) {
            Random random = new Random(hammer.getId() * 31L + strand * 1009L + hammer.tickCount * 7907L);
            Vec3 from = Vec3.ZERO;
            for (int i = 1; i <= parts; i++) {
                double wild = i == parts ? 0.0D : 0.28D;
                Vec3 to = way.scale((double) i / parts).add(wild * random.nextGaussian(), wild * random.nextGaussian(), wild * random.nextGaussian());
                LightningArc.draw(buffer, matrix, from, to, random.nextLong(), strand == 0 ? 0.034D : 0.02D, strand == 0 ? 1.0F : 0.75F);
                from = to;
            }
        }
    }
}
