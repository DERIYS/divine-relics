package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The own arm with the gauntlet on it, exactly where the game shows an empty hand. Seen from the eyes: to the right, up, and towards the eyes.
 *
 * @param fist its middle, at the end of the arm
 * @param turn how the arm of the model is turned
 */
@OnlyIn(Dist.CLIENT)
record OwnGauntlet(Vec3 fist, Turn turn, boolean left, boolean slim) {
    /** From the shoulder to the end of the arm the game says 10 pixels; the middle of the fist is one before that. */
    private static final double FIST = 9.0D / 16.0D;

    /**
     * Where the game shows an empty hand.
     *
     * @param swing  of an ordinary blow, from 0 to 1
     * @param lowers how far it is still below the picture, from 0 to 1
     */
    static OwnGauntlet usual(float swing, float lowers, boolean left, boolean slim) {
        float side = left ? -1.0F : 1.0F;
        float root = Mth.sqrt(swing);
        float blow = Mth.sin(root * Mth.PI);
        PoseStack arm = new PoseStack(); // the same steps as in the game's ItemInHandRenderer
        arm.translate(side * (-0.3F * blow + 0.64F), 0.4F * Mth.sin(root * Mth.TWO_PI) - 0.6F - 0.6F * lowers, -0.4F * Mth.sin(swing * Mth.PI) - 0.72F);
        arm.mulPose(Vector3f.YP.rotationDegrees(side * (45.0F + 70.0F * blow)));
        arm.mulPose(Vector3f.ZP.rotationDegrees(side * -20.0F * Mth.sin(swing * swing * Mth.PI)));
        arm.translate(-side, 3.6D, 3.5D);
        arm.mulPose(Vector3f.ZP.rotationDegrees(side * 120.0F));
        arm.mulPose(Vector3f.XP.rotationDegrees(200.0F));
        arm.mulPose(Vector3f.YP.rotationDegrees(side * -135.0F));
        arm.translate(side * 5.6D, 0.0D, 0.0D);
        arm.translate(-side * 5.0D / 16.0D, 2.0D / 16.0D, 0.0D); // the shoulder of the model
        arm.mulPose(Vector3f.ZP.rotation(side * 0.1F));
        Joint joint = Joint.of(arm, Vec3::new);
        return new OwnGauntlet(joint.fist(left, slim), joint.turn(), left, slim);
    }

    /** While the hand draws the light, so many ticks after the click. */
    OwnGauntlet switchedOn(double ticks) {
        double share = GauntletMove.share(ticks);
        return new OwnGauntlet(this.fist.lerp(BifrostEffects.inView(GauntletMove.ownFist(ticks), this.left), share), this.turn.towards(BifrostEffects.inView(GauntletMove.ownArm(ticks), this.left), share), this.left, this.slim);
    }

    Vec3 stone() {
        return this.joint().stone(this.left, this.slim);
    }

    /** The shoulder of the model. */
    private Joint joint() {
        Vec3 shoulder = this.fist.subtract(this.turn.apply(Joint.middle(this.left, this.slim) / 16.0D, FIST, 0.0D));
        return new Joint(shoulder, this.turn.apply(1.0D / 16.0D, 0.0D, 0.0D), this.turn.apply(0.0D, 1.0D / 16.0D, 0.0D), this.turn.apply(0.0D, 0.0D, 1.0D / 16.0D));
    }

    void draw(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, ItemStack gauntlet, int light) {
        PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player)).getModel();
        Vec3 shoulder = this.joint().place();
        poseStack.pushPose();
        poseStack.translate(shoulder.x, shoulder.y, shoulder.z);
        PlayerPose.turn(poseStack, this.turn);
        if (!player.isInvisible()) {
            draw(this.left ? model.leftArm : model.rightArm, poseStack, buffers, RenderType.entitySolid(player.getSkinTextureLocation()), light);
            if (player.isModelPartShown(this.left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) {
                draw(this.left ? model.leftSleeve : model.rightSleeve, poseStack, buffers, RenderType.entityTranslucent(player.getSkinTextureLocation()), light);
            }
        }
        double side = this.left ? -1.0D : 1.0D;
        poseStack.translate(this.slim ? side * 0.5D / 16.0D : 0.0D, 0.0D, 0.0D); // and now where everybody else sees it on the arm, too
        poseStack.mulPose(Vector3f.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        poseStack.translate(side / 16.0D, 0.125D, -0.625D);
        Minecraft.getInstance().getItemRenderer().renderStatic(player, gauntlet, this.left ? TransformType.THIRD_PERSON_LEFT_HAND : TransformType.THIRD_PERSON_RIGHT_HAND, this.left, poseStack, buffers, player.level, light,
                OverlayTexture.NO_OVERLAY, player.getId());
        poseStack.popPose();
    }

    private static void draw(ModelPart part, PoseStack poseStack, MultiBufferSource buffers, RenderType type, int light) {
        part.setPos(0.0F, 0.0F, 0.0F);
        part.setRotation(0.0F, 0.0F, 0.0F);
        part.visible = true;
        part.render(poseStack, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
    }
}
