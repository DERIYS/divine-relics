package com.deriys.divinerelics.entities.client.gauntlet;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Draws nothing. It takes down what a player looks like who is protected by the Bifrost, whoever has posed and drawn them, because the light around them needs it. */
@OnlyIn(Dist.CLIENT)
final class FigureLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final HumanoidArmorLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>, HumanoidModel<AbstractClientPlayer>> armor;

    FigureLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet models, boolean slim) {
        super(parent);
        this.armor = new HumanoidArmorLayer<>(parent, new HumanoidModel<>(models.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_INNER_ARMOR : ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(models.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_OUTER_ARMOR : ModelLayers.PLAYER_OUTER_ARMOR)));
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        Figure.Recorder recorder = GauntletClient.recorderFor(player);
        if (recorder == null) {
            return;
        }
        PlayerModel<AbstractClientPlayer> model = this.getParentModel();
        model.renderToBuffer(poseStack, recorder.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation())), light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        this.armor.render(poseStack, recorder, light, player, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
        GauntletClient.recorded(player, recorder, joint(poseStack, model.head, recorder), joint(poseStack, model.rightArm, recorder), joint(poseStack, model.leftArm, recorder));
    }

    private static Joint joint(PoseStack poseStack, ModelPart part, Figure.Recorder recorder) {
        poseStack.pushPose();
        part.translateAndRotate(poseStack);
        Joint joint = Joint.of(poseStack, recorder::place);
        poseStack.popPose();
        return joint;
    }
}
