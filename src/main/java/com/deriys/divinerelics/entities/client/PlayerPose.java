package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Feet;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Puts the parts of a player's model where a {@link Motion} wants them, and draws one's own arms the same way. */
@OnlyIn(Dist.CLIENT)
public final class PlayerPose {
    /** Where a player looks whose feet are at 0, and where one's own eyes look in their picture. */
    public static final Vec3 AHEAD = new Vec3(0.0D, 0.0D, 1.0D);
    public static final Vec3 AHEAD_IN_VIEW = new Vec3(0.0D, 0.0D, -1.0D);
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    private static final double PIXEL = Motion.PIXEL;
    /** How high Minecraft puts the feet of a model above the ground, in pixels from the neck. */
    private static final double GROUND = 24.016D;
    /** How far a leg is from the middle, in pixels. */
    private static final double HIP = 1.98D;
    /** So much lower Minecraft draws a sneaking player. */
    public static final double SNEAKING_OFFSET = 0.125D;
    /** Whoever moves on by so many blocks in a tick walks. */
    private static final double WALKS = 0.03D;
    /** How large one's own arms are, compared with those of others. */
    public static final double OWN_ARM = 0.74D;

    private PlayerPose() {
    }

    public static Turn turn(ModelPart part) {
        return Turn.z(part.zRot * Mth.RAD_TO_DEG).times(Turn.y(part.yRot * Mth.RAD_TO_DEG)).times(Turn.x(part.xRot * Mth.RAD_TO_DEG)).mirrored(); // the model stands on its head
    }

    public static Vec3 place(ModelPart part) {
        return new Vec3(part.x * PIXEL, (GROUND - part.y) * PIXEL, -part.z * PIXEL);
    }

    /**
     * How an arm is turned that points somewhere. It never twists around itself on the way, in no direction but straight back over the shoulder.
     *
     * @param ahead where the player looks
     */
    public static Turn arm(Vec3 pointing, Vec3 ahead) {
        Vec3 back = ahead.scale(-1.0D);
        return Turn.between(back, pointing.scale(-1.0D)).times(Turn.between(UP, back));
    }

    public static void set(ModelPart part, Vec3 place, Turn turn) {
        part.setPos((float) (place.x / PIXEL), (float) (GROUND - place.y / PIXEL), (float) (-place.z / PIXEL));
        part.yRot = (float) Math.asin(Mth.clamp(turn.g(), -1.0D, 1.0D));
        part.xRot = (float) Math.atan2(turn.h(), turn.i());
        part.zRot = (float) Math.atan2(-turn.d(), turn.a());
    }

    public static void towards(ModelPart part, Vec3 place, Turn turn, double share) {
        set(part, place(part).lerp(place, share), turn(part).towards(turn, share));
    }

    /**
     * How far the legs belong to the game again, one tick later: more and more as soon as the attack has let go of the player and they walk off. Whoever stands still stays as the
     * attack has left them, and whoever stops again does not go back down. The legs of somebody who rides belong to the game all the time.
     */
    public static float walks(float before, boolean isFree, Player player) {
        return walks(before, isFree, Mth.square(player.getX() - player.xo) + Mth.square(player.getZ() - player.zo) > WALKS * WALKS, player.isPassenger());
    }

    static float walks(float before, boolean isFree, boolean moves, boolean rides) {
        return rides ? 1.0F : Mth.clamp(before + (!isFree ? -0.34F : moves ? 0.25F : 0.0F), 0.0F, 1.0F);
    }

    /**
     * The legs, below the hips of the body wherever those are. When the player sneaks, the game puts the legs farther back than a body of ours.
     *
     * @param motion how the legs are held in the air
     * @param share  how much of the body is ours
     * @param steps  how much of the steps is ours: nothing any more if the player walks by themselves again
     */
    public static void legs(PlayerModel<?> model, Motion.Body body, Feet feet, Motion motion, double tick, boolean leftHanded, double share, double steps) {
        double air = motion.air(tick);
        for (boolean right : new boolean[]{true, false}) {
            boolean rightLeg = right != leftHanded;
            ModelPart leg = rightLeg ? model.rightLeg : model.leftLeg;
            Vec3 there = place(leg);
            Vec3 hip = there.lerp(body.hip().add((rightLeg ? -HIP : HIP) * PIXEL, 0.0D, 0.0D), share);
            Feet.Foot foot = right ? feet.right : feet.left;
            Feet.Leg stands = Feet.leg(foot.turn().towards(motion.legInAir(right, tick), air), feet.raise(foot, Feet.LEG - hip.y) * (1.0D - air));
            double shorter = 1.0D - (there.y - hip.y) / Feet.LEG; // a leg that the game moves gets as much shorter as the hips are lower, or it would stick out as well
            Turn swings = turn(leg);
            Turn turn = swings.towards(leftHanded ? stands.turn().mirrored() : stands.turn(), steps);
            set(leg, hip, turn);
            leg.yScale = (float) (Mth.lerp(steps, shorter * swings.e(), stands.length() * stands.turn().e()) / turn.e()); // on the way from one to the other it is blended how far down the leg reaches, not how long it is
        }
    }

    /** The second layer of the skin follows the first one. */
    public static void dress(PlayerModel<?> model) {
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /** Other players use the same model, and the game does not set everything anew. */
    public static void restore(PlayerModel<?> model) {
        for (ModelPart part : new ModelPart[]{model.head, model.hat, model.body, model.jacket}) {
            part.setPos(0.0F, 0.0F, 0.0F);
            part.zRot = 0.0F;
        }
        model.rightLeg.x = model.rightPants.x = -1.9F;
        model.leftLeg.x = model.leftPants.x = 1.9F;
        for (ModelPart part : new ModelPart[]{model.rightLeg, model.rightPants, model.leftLeg, model.leftPants}) {
            part.yScale = 1.0F;
        }
    }

    /**
     * One's own arm in the picture.
     *
     * @param arm    where it points, from the shoulder to the fist
     * @param shield lies on it, exactly where everybody else sees it
     */
    public static void drawOwnArm(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, Vec3 shoulder, Vec3 arm, boolean rightArm, boolean slim, ItemStack shield, int light) {
        float scale = (float) (0.9375D * OWN_ARM);
        poseStack.pushPose();
        poseStack.translate(shoulder.x, shoulder.y, shoulder.z);
        turn(poseStack, arm(arm, AHEAD_IN_VIEW));
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(Vector3f.XP.rotationDegrees(180.0F));
        poseStack.translate((rightArm ? 1.0D : -1.0D) * (slim ? 0.5D : 1.0D) / 16.0D, 0.0D, 0.0D);
        drawArm(poseStack, buffers, player, rightArm, slim, 3, light);
        if (!shield.isEmpty()) {
            drawOnArm(poseStack, buffers, player, shield, rightArm, slim, light);
        }
        poseStack.popPose();
    }

    /** What the player holds in that hand, exactly where everybody else sees it on the arm. */
    public static void drawOnArm(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, ItemStack stack, boolean rightArm, boolean slim, int light) {
        double side = rightArm ? 1.0D : -1.0D;
        poseStack.translate(slim ? 0.5D * side / 16.0D : 0.0D, 0.0D, 0.0D);
        poseStack.mulPose(Vector3f.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        poseStack.translate(side / 16.0D, 0.125D, -0.625D);
        Minecraft.getInstance().getItemRenderer().renderStatic(player, stack, rightArm ? TransformType.THIRD_PERSON_RIGHT_HAND : TransformType.THIRD_PERSON_LEFT_HAND, !rightArm, poseStack, buffers, player.level, light,
                OverlayTexture.NO_OVERLAY, player.getId());
    }

    /**
     * Only an arm with its sleeve, hanging down from the shoulder as the parts of the model do.
     *
     * @param longer how many times the upper end of the sleeve is added once more
     */
    public static void drawArm(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, boolean rightArm, boolean slim, int longer, int light) {
        PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player)).getModel();
        ModelPart part = rightArm ? model.rightArm : model.leftArm;
        ModelPart sleeve = rightArm ? model.rightSleeve : model.leftSleeve;
        for (ModelPart each : new ModelPart[]{part, sleeve}) {
            each.setPos(0.0F, 0.0F, 0.0F);
            each.setRotation(0.0F, 0.0F, 0.0F);
        }
        part.visible = true;
        VertexConsumer skin = buffers.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation()));
        part.render(poseStack, skin, light, OverlayTexture.NO_OVERLAY);
        lengthen(poseStack, skin, rightArm, slim, 0.0F, rightArm ? 40 : 32, rightArm ? 16 : 48, longer, light);
        if (player.isModelPartShown(rightArm ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
            sleeve.visible = true;
            sleeve.render(poseStack, skin, light, OverlayTexture.NO_OVERLAY);
            lengthen(poseStack, skin, rightArm, slim, 0.25F, rightArm ? 40 : 48, rightArm ? 32 : 48, longer, light);
        }
    }

    /** One's own arm comes into the picture from below, so it has to be longer than the arm of the model: the upper end of the sleeve once more, a few times. */
    private static void lengthen(PoseStack poseStack, VertexConsumer buffer, boolean rightArm, boolean slim, float grow, int textureX, int textureY, int times, int light) {
        PoseStack.Pose pose = poseStack.last();
        float width = slim ? 3.0F : 4.0F;
        float x0 = (rightArm ? slim ? -2.0F : -3.0F : -1.0F) - grow;
        float x1 = x0 + width + 2.0F * grow;
        float z0 = -2.0F - grow;
        float z1 = 2.0F + grow;
        // x and z of one edge and of the other one, where its picture begins and how wide it is, and which way the side looks (x and z)
        float[][] sides = {{x0, z1, x0, z0, 0.0F, 4.0F, -1.0F, 0.0F}, {x0, z0, x1, z0, 4.0F, width, 0.0F, -1.0F}, {x1, z0, x1, z1, 4.0F + width, 4.0F, 1.0F, 0.0F}, {x1, z1, x0, z1, 8.0F + width, width, 0.0F, 1.0F}};
        for (int i = 0; i < times; i++) {
            float y1 = -2.0F - 4.0F * i;
            float y0 = y1 - 4.0F;
            for (float[] side : sides) {
                float u0 = (textureX + side[4]) / 64.0F;
                float u1 = (textureX + side[4] + side[5]) / 64.0F;
                float v0 = (textureY + 4.0F) / 64.0F;
                float v1 = (textureY + 8.0F) / 64.0F;
                corner(buffer, pose, side[2], y0, side[3], u1, v0, side, light);
                corner(buffer, pose, side[0], y0, side[1], u0, v0, side, light);
                corner(buffer, pose, side[0], y1, side[1], u0, v1, side, light);
                corner(buffer, pose, side[2], y1, side[3], u1, v1, side, light);
            }
        }
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, float[] side, int light) {
        buffer.vertex(pose.pose(), x / 16.0F, y / 16.0F, z / 16.0F).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), side[6], 0.0F, side[7]).endVertex();
    }

    /** Where one's own arm comes from: from below, but from the side if the hand is raised. To the right, up and ahead of the eyes. */
    public static Vec3 ownShoulder(boolean right, double handHeight) {
        double raised = Curves.smooth((handHeight + 0.08D) / 0.42D);
        double side = right ? 1.0D : -1.0D;
        return new Vec3(side * Mth.lerp(raised, 0.74D, 1.45D), Mth.lerp(raised, -1.12D, -0.2D), Mth.lerp(raised, -0.02D, 0.02D));
    }

    /** Whether the player has the narrow arms. */
    public static boolean isSlim(AbstractClientPlayer player) {
        return "slim".equals(player.getModelName());
    }

    /** The middle of an arm at the shoulder is a little beside the joint of the model, and that is what an arm turns around. */
    public static Vec3 shoulder(boolean leftArm, boolean slim) {
        return new Vec3((leftArm ? 1.0D : -1.0D) * (slim ? 0.5D : 1.0D) * PIXEL, 0.0D, 0.0D);
    }

    /** The same place or direction for somebody who does everything with the other hand. */
    public static Vec3 mirrored(Vec3 v, boolean leftHanded) {
        return leftHanded ? new Vec3(-v.x, v.y, v.z) : v;
    }

    /** Turns everything that is drawn from now on. */
    public static void turn(PoseStack poseStack, Turn turn) {
        Matrix4f pose = new Matrix4f(new float[]{(float) turn.a(), (float) turn.b(), (float) turn.c(), 0.0F, (float) turn.d(), (float) turn.e(), (float) turn.f(), 0.0F,
                (float) turn.g(), (float) turn.h(), (float) turn.i(), 0.0F, 0.0F, 0.0F, 0.0F, 1.0F});
        poseStack.last().pose().multiply(pose);
        poseStack.last().normal().mul(new Matrix3f(pose));
    }
}
