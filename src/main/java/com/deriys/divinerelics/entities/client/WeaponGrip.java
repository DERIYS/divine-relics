package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.blades.Turn;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Where a weapon is: the place of its grip, where its tip and its edge point, and how large it is. The grip itself is given in pixels of the weapon's model. */
@OnlyIn(Dist.CLIENT)
public record WeaponGrip(Vec3 place, Vec3 way, Vec3 edge, double size) {
    public WeaponGrip towards(WeaponGrip other, double share) {
        return of(this.place.lerp(other.place, share), this.turn().towards(other.turn(), share), Mth.lerp(share, this.size, other.size));
    }

    public static WeaponGrip of(Vec3 place, Turn turn, double size) {
        return new WeaponGrip(place, turn.apply(0.0D, 1.0D, 0.0D), turn.apply(-1.0D, 0.0D, 0.0D), size);
    }

    public Turn turn() {
        Vec3 across = this.edge.subtract(this.way.scale(this.edge.dot(this.way))).normalize().scale(-1.0D);
        return Turn.ofAxes(across, this.way, across.cross(this.way));
    }

    public static BakedModel model(ItemStack stack, Player player) {
        return Minecraft.getInstance().getItemRenderer().getModel(stack, player.level, player, player.getId());
    }

    /** Where the game would hold something in this arm of a posed model, seen from the player's feet. */
    public static PoseStack handOf(PlayerModel<?> model, HumanoidArm arm) {
        PoseStack hand = new PoseStack();
        hand.mulPose(Vector3f.XP.rotationDegrees(180.0F));
        hand.scale(0.9375F, 0.9375F, 0.9375F);
        hand.translate(0.0D, -1.501D, 0.0D);
        model.translateToHand(arm, hand);
        hand.mulPose(Vector3f.XP.rotationDegrees(-90.0F));
        hand.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        hand.translate((arm == HumanoidArm.LEFT ? -1.0D : 1.0D) / 16.0D, 0.125D, -0.625D);
        return hand;
    }

    /** Where the game itself would hold a weapon. */
    public static WeaponGrip ofGame(PoseStack hand, ItemTransform inHand, boolean leftHanded, Vec3 grip) {
        inHand.apply(leftHanded, hand);
        Vec3 place = seen(hand, grip.scale(1.0D / 16.0D).subtract(0.5D, 0.5D, 0.5D), 1.0F);
        Vec3 way = seen(hand, new Vec3(0.0D, 1.0D, 0.0D), 0.0F);
        Vec3 edge = seen(hand, new Vec3(1.0D, 0.0D, 0.0D), 0.0F);
        return new WeaponGrip(place, way.normalize(), edge.normalize(), way.length());
    }

    /**
     * Where the game itself would hold a weapon in the player's own view.
     *
     * @param lowered how far down it is right now, in blocks
     */
    public static WeaponGrip inOwnView(BakedModel model, double lowered, boolean leftHanded, Vec3 grip) {
        PoseStack hand = new PoseStack();
        hand.translate(leftHanded ? -0.56D : 0.56D, -0.52D - lowered, -0.72D);
        return ofGame(hand, model.getTransforms().getTransform(leftHanded ? TransformType.FIRST_PERSON_LEFT_HAND : TransformType.FIRST_PERSON_RIGHT_HAND), leftHanded, grip);
    }

    private static Vec3 seen(PoseStack poseStack, Vec3 v, float place) {
        Vector4f seen = new Vector4f((float) v.x, (float) v.y, (float) v.z, place);
        seen.transform(poseStack.last().pose());
        return new Vec3(seen.x(), seen.y(), seen.z());
    }

    public void draw(PoseStack poseStack, MultiBufferSource buffers, ItemStack stack, BakedModel model, Vec3 grip, int light) {
        poseStack.pushPose();
        poseStack.translate(this.place.x, this.place.y, this.place.z);
        PlayerPose.turn(poseStack, this.turn());
        poseStack.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        poseStack.scale((float) this.size, (float) this.size, (float) this.size);
        poseStack.translate((8.0D - grip.x) / 16.0D, (8.0D - grip.y) / 16.0D, (8.0D - grip.z) / 16.0D);
        Minecraft.getInstance().getItemRenderer().render(stack, TransformType.NONE, false, poseStack, buffers, light, OverlayTexture.NO_OVERLAY, model);
        poseStack.popPose();
    }
}
