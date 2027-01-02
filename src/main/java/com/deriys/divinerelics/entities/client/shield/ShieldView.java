package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.Gradual;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.particle.ParrySparksParticle;
import com.deriys.divinerelics.entities.client.render.FlightTilt;
import com.deriys.divinerelics.entities.client.render.HeadFirst;
import com.deriys.divinerelics.entities.client.render.Hold;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.BrokenGuard;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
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
    /** For so many ticks after a hard hit the feet scrape over the ground, if the player moves at least so far with each of them. */
    private static final int SLIDES = 6;
    private static final double SCRAPES = 0.06D;
    /** How large the open disc is on somebody's arm, and in front of one's own eyes, and how far back the air behind it can be seen, in blocks. */
    private static final double RADIUS = 0.80D;
    private static final double RADIUS_IN_VIEW = 0.55D;
    private static final double WIND_BEHIND = 3.6D;
    private static final double WIND_BEHIND_IN_VIEW = 2.0D;
    /** How long the legs are, in blocks. A body whose legs are apart is lower. */
    private static final double LEGS = 0.70D;

    /** The player that is being drawn right now. */
    @Nullable
    private static ShieldView drawn;
    private static float drawnTick;

    private final ShieldSignals signals = new ShieldSignals();
    private ShieldMoves moves = new ShieldMoves();
    private final HeadFirst fall = new HeadFirst(TO_SHIELD);
    private final ShieldFall falling = new ShieldFall();
    private final ShieldWind wind = new ShieldWind();
    /** How the body lies in the picture that is being drawn. */
    @Nullable
    private FlightTilt tilt;
    /** Where the shield is in the world in this picture, if the player can be seen from outside. */
    @Nullable
    private Vec3 shield;
    /** Which way the last hard hit pushed the shield. */
    private BrokenGuard broken = BrokenGuard.BACK;
    /** Ticks since then. */
    private int sinceBroken = SLIDES;
    /** What it knocked off, in front of one's own eyes. */
    @Nullable
    private ChipsInFront chips;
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

    /** A hard hit breaks the guard. */
    void breaks(BrokenGuard way) {
        this.broken = way;
        this.signals.broken(ShieldMotion.of(way, this.right));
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
        if (this.chips != null && !this.chips.tick()) {
            this.chips = null;
        }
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
        } else if (next != null && next.breaksGuard()) {
            this.breakGuard(player);
        }
        this.scrape(player);
        this.turnsBody &= !player.swinging;
        this.loose.approach(up ? 1.0F : 0.0F, 0.4F);
        this.fall(player);
        return player.isAlive() && (up || !this.moves.isOver() || !this.fall.isOver() || this.wind.isVisible());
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
        this.wind.tick(falls ? player.position().distanceTo(new Vec3(player.xo, player.yo, player.zo)) : 0.0D);
        if (falls) {
            this.fall.turnBody(player);
        }
    }

    private void breakGuard(Player player) {
        this.sinceBroken = 0;
        Recordings.playWith(player, RelicSound.GUARDIAN_SHIELD_KNOCKED_DOWN);
        if (isSeenByOwnEyes(player)) {
            this.chips = new ChipsInFront(player.level.random, Hold.usual(ShieldModel.inFront(this.right), this.right ? 1.0F : -1.0F), this.broken);
        } else {
            ShieldChipParticle.fly((ClientLevel) player.level, player, this.right, this.broken);
        }
    }

    /** Whoever is pushed over the ground throws up a little of it. */
    private void scrape(Player player) {
        double moved = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
        if (this.sinceBroken >= SLIDES) {
            return;
        }
        this.sinceBroken++;
        BlockPos below = player.getOnPos();
        BlockState ground = player.level.getBlockState(below);
        if (player.isOnGround() && moved > SCRAPES && ground.getRenderShape() != RenderShape.INVISIBLE) {
            for (int i = 0; i < 2; i++) {
                player.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground).setPos(below), player.getRandomX(0.5D), player.getY() + 0.1D, player.getRandomZ(0.5D), 0.0D, 0.15D, 0.0D);
            }
        }
    }

    private static boolean isSeenByOwnEyes(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return player == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    private void sparks(Player player) {
        boolean ownEyes = isSeenByOwnEyes(player);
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
        return drawn == this ? drawnTick : Minecraft.getInstance().getPartialTick();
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
        this.tilt = this.fall.lay(poseStack, model, player, partialTick);
        ArmPose mine = this.right ? model.rightArmPose : model.leftArmPose;
        ArmPose other = this.right ? model.leftArmPose : model.rightArmPose;
        boolean holdsShield = player.getItemInHand(this.hand).getItem() instanceof GuardianShield;
        if (!holdsShield && (this.fall.isOver() || !isKnown(mine))) {
            return; // something else has taken its place
        }
        this.lean(poseStack, player, partialTick);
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

    /** After a hard hit the whole body leans about the feet, and is lower as long as the legs are apart. */
    private void lean(PoseStack poseStack, Player player, float partialTick) {
        ShieldPose.Stagger stagger = this.moves.pose(partialTick).stagger();
        if (!isStanding(player) || stagger.back() == 0.0D && stagger.aside() == 0.0D) {
            return;
        }
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        double apart = Math.max(Math.abs(stagger.leg()), Math.abs(stagger.otherLeg())) * Mth.DEG_TO_RAD;
        poseStack.translate(0.0D, -LEGS * (1.0D - Math.cos(apart)), 0.0D);
        poseStack.mulPose(Vector3f.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Vector3f.XP.rotationDegrees((float) -stagger.back()));
        poseStack.mulPose(Vector3f.ZP.rotationDegrees((this.right ? 1.0F : -1.0F) * (float) stagger.aside()));
        poseStack.mulPose(Vector3f.YP.rotationDegrees(yaw));
    }

    /** Only somebody on their feet can stagger. */
    private static boolean isStanding(LivingEntity entity) {
        return !entity.isPassenger() && !entity.isVisuallySwimming() && !entity.isFallFlying() && !entity.isSleeping();
    }

    /** Whether {@link #poseUsual} can hold an arm like that. */
    private static boolean isKnown(ArmPose pose) {
        return pose == ArmPose.ITEM || pose == ArmPose.EMPTY || pose == ArmPose.THROW_SPEAR;
    }

    /** @param inWorld whether the player stands in the world, and not in a menu */
    void end(PoseStack poseStack, Player player, float partialTick, boolean inWorld) {
        if (this.pushed) {
            poseStack.popPose();
            this.pushed = false;
            if (inWorld && this.tilt != null && this.wind.isVisible() && !player.isInvisible()) {
                this.shield = player.getPosition(partialTick).add(0.0D, player.isCrouching() ? PlayerPose.SNEAKING_OFFSET : 0.0D, 0.0D)
                        .add(this.tilt.inHand(Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot), this.right ? HumanoidArm.RIGHT : HumanoidArm.LEFT, TO_SHIELD));
            }
        }
        drawn = null;
    }

    /**
     * The air that the shield tears along, for everybody who sees the player from outside. It comes after the whole world: water, clouds and the shield itself would cover it otherwise.
     *
     * @param poseStack where the camera is the origin
     */
    void drawWind(PoseStack poseStack, MultiBufferSource buffers, Vec3 camera, float partialTick) {
        if (this.shield != null) {
            this.wind.draw(poseStack, buffers, new ShieldWind.Disc(this.shield.subtract(camera), this.fall.heading(partialTick), RADIUS, WIND_BEHIND, 1.0D), partialTick);
            this.shield = null;
        }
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
        if (isStanding(entity)) {
            this.stagger(model, pose.stagger());
        }
        this.fall.pose(model, this.right ? HumanoidArm.RIGHT : HumanoidArm.LEFT, entity.tickCount, drawnTick);
    }

    /** The other arm, the legs and the head go along with a hard hit. As soon as the player strikes a blow, that arm belongs to the blow. */
    private void stagger(HumanoidModel<?> model, ShieldPose.Stagger stagger) {
        float side = this.right ? 1.0F : -1.0F;
        if (this.turnsBody && model.attackTime <= 0.0F && isKnown(this.other)) {
            ModelPart other = this.right ? model.leftArm : model.rightArm;
            other.xRot += (float) stagger.forward() * Mth.DEG_TO_RAD;
            other.yRot -= side * (float) stagger.outward() * Mth.DEG_TO_RAD;
            other.zRot -= side * (float) stagger.raised() * Mth.DEG_TO_RAD;
        }
        (this.right ? model.rightLeg : model.leftLeg).xRot += (float) stagger.leg() * Mth.DEG_TO_RAD;
        (this.right ? model.leftLeg : model.rightLeg).xRot += (float) stagger.otherLeg() * Mth.DEG_TO_RAD;
        model.head.xRot += (float) stagger.chin() * Mth.DEG_TO_RAD;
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
        if (this.wind.isVisible()) { // before the shield, which covers what is ahead of it
            this.wind.draw(poseStack, buffers, new ShieldWind.Disc(hold.place(), new Vec3(0.0D, 0.0D, -1.0D), RADIUS_IN_VIEW, WIND_BEHIND_IN_VIEW, 0.45D), partialTick);
        }
        if (!player.isInvisible()) {
            ShieldInFront.Arm.in(hold, side, share).draw(poseStack, buffers, player, this.right, light);
        }
        poseStack.pushPose();
        hold.apply(poseStack);
        mc.getItemRenderer().render(stack, TransformType.NONE, !this.right, poseStack, buffers, light, OverlayTexture.NO_OVERLAY, model.opened(pose.open()));
        poseStack.popPose();
        if (this.chips != null) {
            this.chips.draw(poseStack, buffers, partialTick, light);
        }
    }
}
