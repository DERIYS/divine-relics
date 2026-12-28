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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.Random;

/** Draws the item model itself, so the hammer looks the same in the hand and in the air. */
@OnlyIn(Dist.CLIENT)
public class ThrownMjolnirRenderer extends EntityRenderer<ThrownMjolnir> {
    private static final float SCALE = 0.8F;
    /** How many bolts play around its head on the way out, and on the way back. */
    private static final int BOLTS_OUT = 4;
    private static final int BOLTS_BACK = 2;
    /** How many more than one there are at most while it bounces off, and where the middle of its head is then. */
    private static final int BOLTS_GATHERED = 5;
    private static final double HEAD = 0.17D;
    /** From the corners and the middle of the head, and from the handle. */
    private static final ReturnTrail TRAIL = new ReturnTrail(new double[][]{{0.38D, 0.32D}, {-0.38D, 0.32D}, {0.38D, 0.02D}, {-0.38D, 0.02D}, {0.0D, 0.1D}, {0.0D, 0.55D}}, new double[]{0.0D, -SCALE}, new int[]{0x6F, 0xD0, 0xFF});
    private final ItemRenderer itemRenderer;
    private final ItemStack mjolnir = new ItemStack(DRItems.MJOLNIR.get());

    public ThrownMjolnirRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    public void render(ThrownMjolnir entityIn, float entityYaw, float partialTicks, PoseStack matrixStackIn, MultiBufferSource bufferIn, int packedLightIn) {
        LivingEntity owner = returnOwner(entityIn);
        matrixStackIn.pushPose();
        if (owner != null) {
            // The dispatcher has already moved everything to the exact place, see getRenderOffset.
            ReturnFlight flight = entityIn.returnFlight();
            ReturnPose.Style style = style(owner);
            ReturnPose pose = ReturnPose.now(style, flight, owner, partialTicks);
            TRAIL.render(style, flight, pose, ReturnFlight.hand(owner, partialTicks), flight.age() - 1 + partialTicks, matrixStackIn, bufferIn);
            double age = flight.age() - 1 + partialTicks;
            double time = flight.path().time(age);
            if (time > 0.15D && time < 0.9D) {
                Vec3 head = pose.point(0.0D, -SCALE * pose.grip()).subtract(pose.position());
                Vec3 back = flight.path().heading(age, ReturnFlight.hand(owner, partialTicks)).reverse();
                crackle(entityIn, partialTicks, matrixStackIn, bufferIn, head, back, BOLTS_BACK, 1.0D);
            }
            matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(pose.yaw() - 90.0F));
            // Called back in the middle of a bounce, it straightens up at first.
            matrixStackIn.mulPose(Vector3f.XP.rotationDegrees(entityIn.bounce().restLean() * (1.0F - ReturnPose.smooth(time / 0.25D))));
            matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(pose.angle()));
            matrixStackIn.scale(SCALE, SCALE, SCALE);
            matrixStackIn.translate(Mth.lerp(pose.grip(), 0.0D, 0.0D), Mth.lerp(pose.grip(), 0.75D, -0.25D), 0.0D);
        } else if (entityIn.bounce().isShown() && entityIn.bounce().path() instanceof HammerBounce way) {
            if (entityIn.getOwner() instanceof Player rider && HammerFlight.isTowing(entityIn)) {
                tether(entityIn, rider, partialTicks, matrixStackIn, bufferIn);
            }
            BounceFlight bounce = entityIn.bounce();
            WeaponPose pose = bounce.pose(partialTicks);
            double time = bounce.time(partialTicks);
            float strength = ReturnPose.smooth(time / 1.2D) * (1.0F - ReturnPose.smooth(bounce.sinceLanding(partialTicks) / 3.5D));
            TRAIL.render(bounce::earlier, time, 0.0D, strength, matrixStackIn, bufferIn);
            if (bounce.sinceLanding(partialTicks) < 0.0D) {
                float charge = way.charge(time);
                crackle(entityIn, partialTicks, matrixStackIn, bufferIn, pose.point(0.0D, HEAD).subtract(pose.position()), Vec3.ZERO, Math.round(1.0F + BOLTS_GATHERED * charge), 0.5D + 0.25D * charge);
            }
            matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(pose.yaw() - 90.0F));
            matrixStackIn.mulPose(Vector3f.XP.rotationDegrees(pose.lean()));
            matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(pose.angle()));
            matrixStackIn.scale(SCALE, SCALE, SCALE);
            matrixStackIn.translate(0.0D, 0.75D, 0.0D);
        } else {
            if (entityIn.getOwner() instanceof Player rider && HammerFlight.isTowing(entityIn)) {
                tether(entityIn, rider, partialTicks, matrixStackIn, bufferIn);
            }
            if (entityIn.isCrackling()) {
                crackle(entityIn, partialTicks, matrixStackIn, bufferIn, Vec3.ZERO, entityIn.getDeltaMovement().normalize().reverse(), BOLTS_OUT, 1.0D);
            }
            matrixStackIn.mulPose(Vector3f.YP.rotationDegrees(Mth.lerp(partialTicks, entityIn.yRotO, entityIn.getYRot()) - 90.0F));
            matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(entityIn.restingAngle(partialTicks)));
            matrixStackIn.scale(SCALE, SCALE, SCALE);
            // The entity's origin lies 1.25 blocks along the handle, with the head pointing away from it.
            matrixStackIn.translate(0.0D, 0.75D, 0.0D);
        }
        matrixStackIn.mulPose(Vector3f.ZP.rotationDegrees(180.0F));
        this.itemRenderer.renderStatic(null, this.mjolnir, ItemTransforms.TransformType.NONE, false, matrixStackIn, bufferIn, entityIn.level, packedLightIn, OverlayTexture.NO_OVERLAY, entityIn.getId());
        matrixStackIn.popPose();
        super.render(entityIn, entityYaw, partialTicks, matrixStackIn, bufferIn, packedLightIn);
    }

    /**
     * Bolts that leap from the head of the flying hammer. Each lasts for two to three ticks and changes its shape in every tick.
     *
     * @param head where the head is, seen from the place that is being drawn
     * @param back against the direction of the flight; most of the bolts go there
     * @param size how long they are, 1 as in the flight
     */
    private static void crackle(ThrownMjolnir hammer, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, Vec3 head, Vec3 back, int bolts, double size) {
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        double time = hammer.tickCount + partialTicks;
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

    /** Lightning between the hammer and the player it pulls along. */
    private static void tether(ThrownMjolnir hammer, Player rider, float partialTicks, PoseStack poseStack, MultiBufferSource buffers) {
        Vec3 way = ReturnFlight.hand(rider, partialTicks).subtract(hammer.getPosition(partialTicks));
        if (rider != Minecraft.getInstance().player || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            way = rider.getPosition(partialTicks).add(0.0D, 0.4D, 0.0D).add(way.normalize().scale(-1.1D)).subtract(hammer.getPosition(partialTicks));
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

    private static ReturnPose.Style style(LivingEntity owner) {
        return owner instanceof ThorEntity ? ReturnPose::hammerOfThor : ReturnPose::hammer;
    }

    /** Whose hand the weapon is flying back to, or {@code null} if it is not on its way back (on this client). */
    @Nullable
    private static LivingEntity returnOwner(ThrownMjolnir entityIn) {
        return entityIn.returnFlight().path() != null && entityIn.getOwner() instanceof LivingEntity owner ? owner : null;
    }

    /** The game moves entities in straight lines from tick to tick. The way back is a curve and very fast, so it is worked out for every frame, and so is a bounce. */
    @Override
    public Vec3 getRenderOffset(ThrownMjolnir entityIn, float partialTicks) {
        LivingEntity owner = returnOwner(entityIn);
        if (owner == null && entityIn.bounce().isShown()) {
            return entityIn.bounce().pose(partialTicks).position().subtract(entityIn.getPosition(partialTicks));
        }
        return owner == null ? super.getRenderOffset(entityIn, partialTicks)
                : ReturnPose.now(style(owner), entityIn.returnFlight(), owner, partialTicks).position().subtract(entityIn.getPosition(partialTicks));
    }

    /** The streaks and the lightning to its owner can still be in view when the weapon itself is not. */
    @Override
    public boolean shouldRender(ThrownMjolnir entityIn, Frustum frustum, double x, double y, double z) {
        return entityIn.returnFlight().path() != null || entityIn.bounce().isShown() || HammerFlight.isTowing(entityIn) || super.shouldRender(entityIn, frustum, x, y, z);
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownMjolnir thrownMjolnir) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
