package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.bounce.BounceFlight;
import com.deriys.divinerelics.recall.ReturningWeapon;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/**
 * Hammer and axe in the air. The item model itself is drawn, so they look the same there as in the hand. On the way back and in a bounce their place and how they are turned are worked
 * out for every picture.
 */
@OnlyIn(Dist.CLIENT)
abstract class ReturningWeaponRenderer<T extends ReturningWeapon> extends EntityRenderer<T> {
    private final ItemRenderer itemRenderer;
    private final ItemStack stack;

    protected ReturningWeaponRenderer(EntityRendererProvider.Context context, ItemStack stack) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
        this.stack = stack;
    }

    /** How it flies back to this owner. */
    protected abstract ReturnPose.Style style(LivingEntity owner);

    /** Turns and moves the picture to where the weapon is on its way back, and draws what it leaves behind. The dispatcher has already moved everything to the exact place, see {@link #getRenderOffset}. */
    protected abstract void returns(T weapon, LivingEntity owner, float partialTick, PoseStack poseStack, MultiBufferSource buffers);

    /** The same while it bounces off something. */
    protected abstract void bounces(T weapon, float partialTick, PoseStack poseStack, MultiBufferSource buffers);

    /** The same while it flies out, or lies somewhere. */
    protected abstract void flies(T weapon, float partialTick, PoseStack poseStack, MultiBufferSource buffers);

    /** How bright the streaks behind it are in a bounce: not at once at the hit, and gone soon after it lies still. */
    protected static float streaks(BounceFlight bounce, float partialTick) {
        return ReturnPose.smooth(bounce.time(partialTick) / 1.2D) * (1.0F - ReturnPose.smooth(bounce.sinceLanding(partialTick) / 3.5D));
    }

    @Override
    public void render(T weapon, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        LivingEntity owner = returnOwner(weapon);
        poseStack.pushPose();
        if (owner != null) {
            this.returns(weapon, owner, partialTick, poseStack, buffers);
        } else if (weapon.bounce().isShown()) {
            this.bounces(weapon, partialTick, poseStack, buffers);
        } else {
            this.flies(weapon, partialTick, poseStack, buffers);
        }
        poseStack.mulPose(Vector3f.ZP.rotationDegrees(180.0F));
        this.itemRenderer.renderStatic(null, this.stack, ItemTransforms.TransformType.NONE, false, poseStack, buffers, weapon.level, light, OverlayTexture.NO_OVERLAY, weapon.getId());
        poseStack.popPose();
        super.render(weapon, yaw, partialTick, poseStack, buffers, light);
    }

    /** Whose hand it is flying back to, or {@code null} if it is not on its way back (on this client). */
    @Nullable
    private static LivingEntity returnOwner(ReturningWeapon weapon) {
        return weapon.returnFlight().path() != null && weapon.getOwner() instanceof LivingEntity owner ? owner : null;
    }

    /** The game moves entities in straight lines from tick to tick. The way back is a curve and very fast, so it is worked out for every frame, and so is a bounce. */
    @Override
    public Vec3 getRenderOffset(T weapon, float partialTick) {
        LivingEntity owner = returnOwner(weapon);
        if (owner == null && weapon.bounce().isShown()) {
            return weapon.bounce().pose(partialTick).position().subtract(weapon.getPosition(partialTick));
        }
        return owner == null ? super.getRenderOffset(weapon, partialTick)
                : ReturnPose.now(this.style(owner), weapon.returnFlight(), owner, partialTick).position().subtract(weapon.getPosition(partialTick));
    }

    /** The streaks can still be in view when the weapon itself is not. */
    @Override
    public boolean shouldRender(T weapon, Frustum frustum, double x, double y, double z) {
        return weapon.returnFlight().path() != null || weapon.bounce().isShown() || super.shouldRender(weapon, frustum, x, y, z);
    }

    @Override
    public ResourceLocation getTextureLocation(T weapon) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
