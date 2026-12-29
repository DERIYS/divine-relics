package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.Gradual;
import com.deriys.divinerelics.entities.client.particle.ParrySparksParticle;
import com.deriys.divinerelics.entities.client.render.HeadFirst;
import com.deriys.divinerelics.entities.client.render.Hold;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.GuardianShield;
import com.deriys.divinerelics.sound.RelicSound;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/** How one player raises, lowers and swings the Guardian Shield, and falls behind it. It exists as long as anything of that can be seen. */
@OnlyIn(Dist.CLIENT)
final class ShieldView {
    /** From the waist to the face of the shield in the outstretched hand, in blocks. */
    private static final double TO_SHIELD = 1.19D;
    /** In a fall the fist holds the strap, and the disc is square in front of it. */
    private static final Vec3 IN_FRONT_OF_FIST = new Vec3(0.0D, 0.0D, -0.15D);
    /** Where a weapon meets the shield: to the side of the shield, up and ahead, from the feet and from one's own eyes. */
    private static final Vec3 CONTACT = new Vec3(0.12D, 1.38D, 0.72D);
    private static final Vec3 CONTACT_IN_VIEW = new Vec3(0.20D, 0.08D, 1.02D);

    /** The player that is being drawn right now. */
    @Nullable
    private static ShieldView drawn;
    private static float drawnTick;

    private final ShieldSignals signals = new ShieldSignals();
    private ShieldMoves moves = new ShieldMoves();
    private final HeadFirst fall = new HeadFirst(TO_SHIELD);
    private final ShieldFall falling = new ShieldFall();
    /** While a shield is raised, the game lets the other arm hang loosely. Going over to that takes a moment. */
    private final Gradual loose = new Gradual();
    private InteractionHand hand;
    private boolean right;
    /** The parry turns the upper body. As soon as the player strikes a blow, that belongs to the blow until the next movement begins. */
    private boolean turnsBody = true;
    private boolean pushed;
    /** How the game would hold the arm with the shield, if something else has taken its place, and the other arm. */
    @Nullable
    private ArmPose instead;
    private ArmPose other = ArmPose.EMPTY;

    ShieldView(Player player) {
        this.hand = GuardianShield.isHeldUp(player) ? player.getUsedItemHand()
                : player.getOffhandItem().getItem() instanceof GuardianShield ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        this.right = isRight(player, this.hand);
    }

    private static boolean isRight(Player player, InteractionHand hand) {
        return (player.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
    }

    // ---------------------------------------------------------------- once per tick

    void parry() {
        this.signals.parry();
    }

    /** @return whether there is still something to be seen */
    boolean tick(Player player) {
        boolean up = GuardianShield.isHeldUp(player);
        if (up && player.getUsedItemHand() != this.hand) { // another shield, on the other arm
            this.hand = player.getUsedItemHand();
            this.moves = new ShieldMoves();
        }
        this.right = isRight(player, this.hand);
        this.moves.tick();
        ShieldMotion next = this.signals.next(up, player.getTicksUsingItem(), this.moves.age());
        if (next == ShieldMotion.RAISE) {
            Recordings.playWith(player, DRSounds.GUARDIAN_SHIELD_OPEN);
        } else if (this.moves.foldsAloud(next)) {
            Recordings.playWith(player, RelicSound.GUARDIAN_SHIELD_CLOSE);
        }
        if (next != null) {
            this.moves.start(next);
            this.turnsBody = true;
        }
        if (next == ShieldMotion.PARRY) {
            this.sparks(player);
        }
        this.turnsBody &= !player.swinging;
        this.loose.approach(up ? 1.0F : 0.0F, 0.4F);
        this.fall(player);
        return player.isAlive() && (up || !this.moves.isOver() || !this.fall.isOver());
    }

    private void fall(Player player) {
        boolean fell = this.falling.isFalling();
        boolean falls = this.falling.tick(player);
        Vec3 heading = falls ? ShieldFall.heading(player) : null;
        if (falls && !fell) {
            this.fall.startTo(heading);
        }
        this.fall.head(heading);
        this.fall.tick(falls, falls, 0.0F);
        if (falls) {
            this.fall.turnBody(player);
        }
    }

    private void sparks(Player player) {
        Minecraft mc = Minecraft.getInstance();
        boolean ownEyes = player == mc.player && mc.options.getCameraType().isFirstPerson();
        double side = this.right ? 1.0D : -1.0D;
        Vec3 place = ownEyes ? player.getEyePosition().add(fromView(player.getXRot(), player.getYRot(), CONTACT_IN_VIEW, side))
                : player.position().add(fromView(0.0F, player.yBodyRot, CONTACT, side));
        ParrySparksParticle.fly((ClientLevel) player.level, place, ownEyes ? 0.62D : 1.0D);
    }

    private static Vec3 fromView(float pitch, float yaw, Vec3 place, double side) {
        Vec3 aside = Vec3.directionFromRotation(0.0F, yaw + 90.0F);
        return aside.scale(side * place.x).add(Vec3.directionFromRotation(pitch - 90.0F, yaw).scale(place.y)).add(Vec3.directionFromRotation(pitch, yaw).scale(place.z));
    }

    // ---------------------------------------------------------------- what others need to know

    boolean isIn(InteractionHand hand) {
        return this.hand == hand;
    }

    boolean isRightArm() {
        return this.right;
    }

    boolean isFalling() {
        return this.falling.isFalling();
    }

    boolean isOpen() {
        return this.moves.pose(0.0D).open() > 0.0D;
    }

    private float partialTick() {
        return drawn == this ? drawnTick : Minecraft.getInstance().getFrameTime();
    }

    double open() {
        return this.moves.pose(this.partialTick()).open();
    }

    // ---------------------------------------------------------------- the body

    void begin(PoseStack poseStack, PlayerModel<?> model, Player player, float partialTick) {
        poseStack.pushPose();
        this.pushed = true;
        drawn = this;
        drawnTick = partialTick;
        this.fall.lay(poseStack, model, player, partialTick);
        ArmPose mine = this.right ? model.rightArmPose : model.leftArmPose;
        ArmPose other = this.right ? model.leftArmPose : model.rightArmPose;
        boolean holdsShield = player.getItemInHand(this.hand).getItem() instanceof GuardianShield;
        if (!holdsShield && (this.fall.isOver() || !isKnown(mine))) {
            return; // something else has taken its place
        }
        this.instead = holdsShield ? null : mine;
        this.other = other;
        if (this.right) {
            model.rightArmPose = ShieldClient.SHIELD;
            model.leftArmPose = isKnown(other) ? ShieldClient.BESIDE_SHIELD : other;
        } else {
            model.leftArmPose = ShieldClient.SHIELD;
            model.rightArmPose = isKnown(other) ? ShieldClient.BESIDE_SHIELD : other;
        }
    }

    /** Whether {@link #poseUsual} can hold an arm like that. */
    private static boolean isKnown(ArmPose pose) {
        return pose == ArmPose.ITEM || pose == ArmPose.EMPTY || pose == ArmPose.THROW_SPEAR;
    }

    void end(PoseStack poseStack) {
        if (this.pushed) {
            poseStack.popPose();
            this.pushed = false;
        }
        drawn = null;
    }

    /** While a player uses an item, the game only asks for the arm that does it. The other one still belongs to the movement. */
    static void poseShieldArm(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        if (drawn != null) {
            ShieldPose pose = drawn.moves.pose(drawnTick);
            boolean both = (drawn.right ? model.leftArmPose : model.rightArmPose) == ShieldClient.BESIDE_SHIELD;
            drawn.poseShield(model, pose);
            if (both && entity.isUsingItem()) {
                drawn.poseOther(model);
            }
            if (!both || entity.isUsingItem() || arm == entity.getMainArm()) { // the main arm comes last
                drawn.finish(model, entity, pose);
            }
        }
    }

    static void poseOtherArm(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        if (drawn != null) {
            ShieldPose pose = drawn.moves.pose(drawnTick);
            drawn.poseOther(model);
            if (entity.isUsingItem()) {
                drawn.poseShield(model, pose);
            }
            if (entity.isUsingItem() || arm == entity.getMainArm()) {
                drawn.finish(model, entity, pose);
            }
        }
    }

    private void poseShield(HumanoidModel<?> model, ShieldPose pose) {
        float side = this.right ? 1.0F : -1.0F;
        ModelPart arm = this.right ? model.rightArm : model.leftArm;
        if (this.instead != null) {
            poseUsual(arm, this.instead);
            return;
        }
        arm.xRot = arm.xRot * 0.5F + (float) pose.armForward() * Mth.DEG_TO_RAD; // the game lets an arm swing half as much that holds something
        arm.yRot = side * (float) pose.armOutward() * Mth.DEG_TO_RAD;
        arm.zRot = side * (float) pose.armAside() * Mth.DEG_TO_RAD;
    }

    private void poseOther(HumanoidModel<?> model) {
        ModelPart arm = this.right ? model.leftArm : model.rightArm;
        float hanging = arm.xRot;
        poseUsual(arm, this.other);
        if (this.other == ArmPose.ITEM) {
            arm.xRot = Mth.lerp(this.loose.at(drawnTick), arm.xRot, hanging);
        }
    }

    /** As the game does it. */
    private static void poseUsual(ModelPart arm, ArmPose pose) {
        if (pose != ArmPose.EMPTY) {
            arm.xRot = arm.xRot * 0.5F - (pose == ArmPose.THROW_SPEAR ? Mth.PI : Mth.PI / 10.0F);
        }
        arm.yRot = 0.0F;
    }

    /** What concerns both arms, as soon as both are posed. */
    private void finish(HumanoidModel<?> model, LivingEntity entity, ShieldPose pose) {
        if (this.turnsBody && model.attackTime <= 0.0F) {
            float turn = (this.right ? 1.0F : -1.0F) * (float) pose.bodyTurn() * Mth.DEG_TO_RAD;
            model.body.yRot = turn;
            model.rightArm.x = -Mth.cos(turn) * 5.0F;
            model.rightArm.z = Mth.sin(turn) * 5.0F;
            model.leftArm.x = Mth.cos(turn) * 5.0F;
            model.leftArm.z = -Mth.sin(turn) * 5.0F;
            model.rightArm.yRot += turn;
            model.leftArm.yRot += turn;
            (this.right ? model.rightArm : model.leftArm).z -= (float) pose.push();
        }
        this.fall.pose(model, this.right ? HumanoidArm.RIGHT : HumanoidArm.LEFT, entity.tickCount, drawnTick);
    }

    /** Where the shield is on the arm, seen from the hand. */
    Hold onArm(Hold folded, Hold open) {
        float partialTick = this.partialTick();
        Hold hold = folded.towards(open, (float) Curves.smooth(this.open()));
        float reach = this.fall.reach(partialTick);
        return reach <= 0.0F ? hold : hold.towards(new Hold(IN_FRONT_OF_FIST, Vector3f.YP.rotationDegrees(90.0F), hold.scale()), reach);
    }

    // ---------------------------------------------------------------- through one's own eyes

    void drawOwn(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, ItemStack stack, float partialTick, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getItemRenderer().getItemModelShaper().getItemModel(stack) instanceof ShieldModel model)) {
            return;
        }
        float side = this.right ? 1.0F : -1.0F;
        float share = this.fall.diving(partialTick);
        ShieldPose pose = this.moves.pose(partialTick);
        Hold hold = ShieldInFront.hold(Hold.usual(ShieldModel.inFront(this.right), side), pose, side, share, player.tickCount + partialTick);
        if (!player.isInvisible()) {
            ShieldInFront.Arm.in(hold, side, share).draw(poseStack, buffers, player, this.right, light);
        }
        poseStack.pushPose();
        hold.apply(poseStack);
        mc.getItemRenderer().render(stack, TransformType.NONE, !this.right, poseStack, buffers, light, OverlayTexture.NO_OVERLAY, model.opened(pose.open()));
        poseStack.popPose();
    }
}
