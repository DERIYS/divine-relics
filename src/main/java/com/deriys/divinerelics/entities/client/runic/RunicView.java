package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Feet;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.Lying;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.BurningPath;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.runic.RunicAct;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicFight;
import com.deriys.divinerelics.runic.strikes.ArtilleryOfTheAncients;
import com.deriys.divinerelics.runic.strikes.FallenStar;
import com.deriys.divinerelics.runic.strikes.HuntOfMjolnir;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * What a player looks like who uses a runic attack with the Leviathan Axe, the Draupnir Spear or Mjölnir, for everybody else and through their own eyes. It takes the place of the
 * game's own pose when the attack begins and gives it back at the end. The Blades of Chaos have a view of their own, which performs their runic attacks as well.
 */
@OnlyIn(Dist.CLIENT)
final class RunicView {
    private static final double PIXEL = Motion.PIXEL;
    private static final double FADE = 3.5D;
    /** In so many ticks before its end the attack gives the player back to the game. */
    private static final double GIVES_BACK = 4.0D;
    private static final double STREAMS = 4.2D;
    private static final double STREAMS_IN_OWN_VIEW = 3.9D;
    private static final int REMEMBERED = 6;
    private static final double LEAST_IN_HAND = 0.02D;
    private static final double OUT_OF_SIGHT = -1.1D;

    /**
     * How a weapon is made: where it is held, in pixels of its model, how large it is drawn, and which part of it cuts.
     *
     * @param from where the cutting part begins, in blocks from the fist
     */
    private record Weapon(Vec3 grip, double size, double from, double to, FireColors.Palette trail) {
        private static final Weapon AXE = new Weapon(new Vec3(8.25D, 2.2D, 8.0D), 0.9D * 0.9375D, 0.34D, 0.92D, FireColors.FROST);
        private static final Weapon SPEAR = new Weapon(new Vec3(8.0D, 8.0D, 8.0D), 0.9375D, 0.62D, 1.36D, FireColors.WIND);
        private static final Weapon HAMMER = new Weapon(new Vec3(8.0D, 4.5D, 8.0D), 0.8D * 0.9375D, 0.28D, 0.80D, FireColors.LIGHTNING);

        private static Weapon of(RunicAttack attack) {
            return switch (attack.weapon) {
                case LEVIATHAN_AXE -> AXE;
                case MJOLNIR -> HAMMER;
                default -> SPEAR;
            };
        }
    }

    /** Where a weapon is: the place of its grip, where its tip and its edge point, and how large it is. */
    private record Grip(Vec3 place, Vec3 way, Vec3 edge, double size) {
        private Grip towards(Grip other, double share) {
            Turn turn = this.turn().towards(other.turn(), share);
            return new Grip(this.place.lerp(other.place, share), turn.apply(0.0D, 1.0D, 0.0D), turn.apply(-1.0D, 0.0D, 0.0D), Mth.lerp(share, this.size, other.size));
        }

        private Turn turn() {
            Vec3 across = this.edge.subtract(this.way.scale(this.edge.dot(this.way))).normalize().scale(-1.0D);
            Vec3 front = across.cross(this.way);
            return new Turn(across.x, this.way.x, front.x, across.y, this.way.y, front.y, across.z, this.way.z, front.z);
        }
    }

    final RunicFight fight = new RunicFight();
    @Nullable
    private RunicAct act;
    private double time;
    private double oldTime;
    /** How much the attack decides about the pose, and not the game. */
    private float share;
    private float oldShare;
    /** How far the legs walk by themselves again, although the weapon is still on its way back. */
    private float walks;
    private float oldWalks;
    @Nullable
    private Motion fadesFrom;
    private double fadeTime;
    private int fadeAge = 100;
    private final Feet feet = new Feet();
    private final Feet oldFeet = new Feet();
    private final Feet shownFeet = new Feet();
    private final Deque<BurningPath.Mark> marks = new ArrayDeque<>();
    private int idle;

    /** The attack that is shown right now, also for the effects. */
    @Nullable
    RunicAct act() {
        return this.act;
    }

    /** Whether the game's own drawing has to make room. */
    boolean isPosing() {
        return this.act != null && this.act.attack().weapon != RunicAttack.Weapon.BLADES_OF_CHAOS && (this.share > 0.0F || this.oldShare > 0.0F);
    }

    // ---------------------------------------------------------------- once per tick

    /** @return whether there is anything to remember about this player */
    boolean tick(Player player) {
        RunicAct now = this.fight.act();
        this.fadeAge++;
        if (now != this.act) {
            if (now != null && this.act != null && this.share > 0.3F) {
                this.fadesFrom = this.act.motion();
                this.fadeTime = this.time;
                this.fadeAge = 0;
            } else if (now != null) {
                this.fadesFrom = null;
                this.share = 0.0F;
            }
            this.act = now;
            this.marks.clear();
            this.oldTime = now == null ? 0.0D : now.before();
        } else if (now != null) {
            this.oldTime = this.time;
            if (now.before() > this.time + 1.0D) { // the button was let go, and the beam ends earlier
                this.fadesFrom = now.motion();
                this.fadeTime = this.time;
                this.fadeAge = 0;
                this.oldTime = now.before();
            }
        }
        this.time = now == null ? 0.0D : now.time();
        this.oldShare = this.share;
        this.oldWalks = this.walks;
        boolean doesSomethingElse = now != null && now.isFree() && (player.swinging || player.isUsingItem());
        boolean attacks = now != null && now.duration() - now.time() > GIVES_BACK && !doesSomethingElse;
        this.share = now == null ? 0.0F : Mth.clamp(this.share + (attacks ? 0.34F : -0.25F), 0.0F, 1.0F);
        this.walks = PlayerPose.walks(this.walks, now != null && !now.holdsFeet(), player);
        this.idle = now == null ? this.idle + 1 : 0;
        if (now != null) {
            if (!now.isFree()) {
                player.yBodyRot = Mth.rotLerp(0.6F, player.yBodyRot, now.yaw());
            }
            this.step(player);
            this.remember(player);
        }
        return now != null || this.fight.isResting() || this.idle < 100;
    }

    /** The feet stand on the ground and take steps when the body has moved on. */
    private void step(Player player) {
        this.oldFeet.copy(this.feet);
        if (!player.isOnGround()) {
            this.feet.stand(player.getX(), player.getZ(), -player.yBodyRot);
            return;
        }
        if (this.time <= 1.0D) {
            this.feet.stand(player.xo, player.zo, -player.yBodyRotO);
        }
        for (int i = 1; i <= Curves.STEPS; i++) {
            double part = (double) i / Curves.STEPS;
            this.feet.follow(Mth.lerp(part, player.xo, player.getX()), Mth.lerp(part, player.zo, player.getZ()), -Mth.rotLerp((float) part, player.yBodyRotO, player.yBodyRot),
                    this.act.motion().stance(Mth.lerp(part, this.oldTime, this.time)), Curves.STEP);
        }
    }

    /** Where the weapon was, for the frost or the wind behind it. */
    private void remember(Player player) {
        double now = BladesFire.now();
        while (!this.marks.isEmpty() && this.marks.getFirst().when() < now - REMEMBERED) {
            this.marks.removeFirst();
        }
        if (this.time == this.oldTime || this.act.attack().weapon == RunicAttack.Weapon.BLADES_OF_CHAOS) {
            return;
        }
        Weapon weapon = Weapon.of(this.act.attack());
        for (int i = 1; i <= Curves.STEPS; i++) {
            double part = (double) i / Curves.STEPS;
            double tick = Mth.lerp(part, this.oldTime, this.time);
            Motion motion = this.act.motion();
            Motion.Hand hand = motion.hand(true, tick, motion.body(tick).upright(this.walks((float) part)).shoulder(true), null, 0.0D);
            Turn turn = Turn.y(-Mth.rotLerp((float) part, player.yBodyRotO, player.yBodyRot));
            Vec3 place = new Vec3(Mth.lerp(part, player.xo, player.getX()), Mth.lerp(part, player.yo, player.getY()), Mth.lerp(part, player.zo, player.getZ()));
            Lying lying = Lying.of(player, (float) part);
            Vec3 grip = turn.apply(lying.place(this.mirrored(player, hand.grip))).add(place);
            Vec3 way = turn.apply(lying.direction(this.mirrored(player, hand.blade)));
            this.marks.addLast(new BurningPath.Mark(now + part, grip.add(way.scale(weapon.from)), grip.add(way.scale(weapon.to)), BurningPath.power(hand.speed, 0.5D, 0.95D, hand.cutting, 0.0D)));
        }
    }

    // ---------------------------------------------------------------- the pose

    private Vec3 mirrored(Player player, Vec3 v) {
        return player.getMainArm() == HumanoidArm.LEFT ? new Vec3(-v.x, v.y, v.z) : v;
    }

    private double tick(float partialTick) {
        return Mth.lerp(partialTick, this.oldTime, this.time);
    }

    double share(float partialTick) {
        return Curves.smooth(Mth.lerp(partialTick, this.oldShare, this.share));
    }

    /** How far the legs walk by themselves, and the body has come up out of the crouch for that. */
    double walks(float partialTick) {
        return Curves.smooth(Mth.lerp(partialTick, this.oldWalks, this.walks));
    }

    /** How much of the new movement there is already, if one follows right after another. */
    private double fade(float partialTick) {
        return this.fadesFrom == null ? 1.0D : Curves.smooth((this.fadeAge + partialTick) / FADE);
    }

    private Motion.Hand hand(double tick, Vec3 shoulder, float partialTick) {
        double fade = this.fade(partialTick);
        Motion motion = this.act.motion();
        return fade >= 1.0D ? motion.hand(true, tick, shoulder, null, 0.0D) : motion.hand(true, tick, shoulder, null, 0.0D, this.fadesFrom.hand(true, this.fadeTime, shoulder, null, 0.0D), fade);
    }

    /** What {@link #pose} finds out for {@link #drawWeapon}. */
    private Vec3 shoulder = Vec3.ZERO;
    private PoseStack gameHand = new PoseStack();

    /** Poses the model, right after the game has done it in its own way. */
    void pose(PlayerModel<?> model, Player player, float partialTick, boolean slim) {
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        double tick = this.tick(partialTick);
        double part = this.share(partialTick);
        Motion motion = this.act.motion();
        this.shownFeet.between(this.oldFeet, this.feet, partialTick);
        double walks = this.walks(partialTick);
        Motion.Body body = motion.body(tick, this.shownFeet.sink() + motion.crouch(tick), 0.0D);
        double fade = this.fade(partialTick);
        if (fade < 1.0D) {
            body = this.fadesFrom.body(this.fadeTime, this.shownFeet.sink() + this.fadesFrom.crouch(this.fadeTime), 0.0D).towards(body, fade);
        }
        body = body.upright(walks);
        Turn head = PlayerPose.turn(model.head);
        PlayerPose.towards(model.head, this.mirrored(player, body.neck()), (leftHanded ? body.head().mirrored() : body.head()).towards(head, 0.45D), part);
        PlayerPose.towards(model.body, this.mirrored(player, body.neck()), leftHanded ? body.chest().mirrored() : body.chest(), part);
        PlayerPose.legs(model, body, this.shownFeet, motion, tick, leftHanded, part, part * (1.0D - walks));
        this.shoulder = body.shoulder(true);
        Motion.Hand weapon = this.hand(tick, this.shoulder, partialTick);
        for (boolean right : new boolean[]{true, false}) {
            boolean rightArm = right != leftHanded;
            ModelPart arm = rightArm ? model.rightArm : model.leftArm;
            Vec3 middle = new Vec3((rightArm ? -1.0D : 1.0D) * (slim ? 0.5D : 1.0D) * PIXEL, 0.0D, 0.0D);
            Vec3 shoulder = body.shoulder(right);
            Vec3 pointing = right ? weapon.arm : motion.leftArm(tick, shoulder, weapon);
            Turn turn = PlayerPose.arm(this.mirrored(player, pointing), PlayerPose.AHEAD);
            PlayerPose.towards(arm, this.mirrored(player, shoulder).subtract(turn.apply(middle)), turn, part);
        }
        PlayerPose.dress(model);
        this.gameHand = new PoseStack(); // where the game would hold the weapon in this arm, seen from the feet
        this.gameHand.mulPose(Vector3f.XP.rotationDegrees(180.0F));
        this.gameHand.scale(0.9375F, 0.9375F, 0.9375F);
        this.gameHand.translate(0.0D, -1.501D, 0.0D);
        model.translateToHand(player.getMainArm(), this.gameHand);
        this.gameHand.mulPose(Vector3f.XP.rotationDegrees(-90.0F));
        this.gameHand.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        this.gameHand.translate((leftHanded ? -1.0D : 1.0D) / 16.0D, 0.125D, -0.625D);
    }

    // ---------------------------------------------------------------- the weapon

    /** Whether the weapon is somewhere else right now: in the sky, or on the hunt. */
    private boolean isGone(double tick) {
        return switch (this.act.attack()) {
            case ARTILLERY_OF_THE_ANCIENTS -> tick >= ArtilleryOfTheAncients.THROWS + 0.3D && tick < ArtilleryOfTheAncients.IS_BACK;
            case HUNT_OF_MJOLNIR -> tick >= HuntOfMjolnir.LEAVES && tick < HuntOfMjolnir.IS_BACK;
            case FALLEN_STAR -> tick >= FallenStar.THROWS && tick < FallenStar.IS_BACK;
            default -> false;
        };
    }

    private static BakedModel model(ItemStack stack, Player player) {
        return Minecraft.getInstance().getItemRenderer().getModel(stack, player.level, player, player.getId());
    }

    /** Where the game itself would hold a weapon. */
    private static Grip gameGrip(PoseStack hand, BakedModel model, TransformType type, boolean leftHanded, Weapon weapon) {
        model.getTransforms().getTransform(type).apply(leftHanded, hand);
        Vec3 place = seen(hand, weapon.grip.scale(1.0D / 16.0D).subtract(0.5D, 0.5D, 0.5D), 1.0F);
        Vec3 way = seen(hand, new Vec3(0.0D, 1.0D, 0.0D), 0.0F);
        Vec3 edge = seen(hand, new Vec3(1.0D, 0.0D, 0.0D), 0.0F);
        return new Grip(place, way.normalize(), edge.normalize(), way.length());
    }

    private static Vec3 seen(PoseStack poseStack, Vec3 v, float place) {
        Vector4f seen = new Vector4f((float) v.x, (float) v.y, (float) v.z, place);
        seen.transform(poseStack.last().pose());
        return new Vec3(seen.x(), seen.y(), seen.z());
    }

    private static void draw(PoseStack poseStack, MultiBufferSource buffers, ItemStack stack, BakedModel model, Weapon weapon, Grip grip, int light) {
        ItemRenderer renderer = Minecraft.getInstance().getItemRenderer();
        poseStack.pushPose();
        poseStack.translate(grip.place.x, grip.place.y, grip.place.z);
        PlayerPose.turn(poseStack, grip.turn());
        poseStack.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        poseStack.scale((float) grip.size, (float) grip.size, (float) grip.size);
        poseStack.translate((8.0D - weapon.grip.x) / 16.0D, (8.0D - weapon.grip.y) / 16.0D, (8.0D - weapon.grip.z) / 16.0D);
        renderer.render(stack, TransformType.NONE, false, poseStack, buffers, light, OverlayTexture.NO_OVERLAY, model);
        poseStack.popPose();
    }

    /** Draws the weapon in the hand of somebody. The pose is the one of the player's feet, looking along +z. */
    void drawWeapon(PoseStack poseStack, MultiBufferSource buffers, Player player, float partialTick, int light) {
        double tick = this.tick(partialTick);
        if (this.isGone(tick)) {
            return;
        }
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        ItemStack stack = player.getMainHandItem();
        BakedModel model = model(stack, player);
        Weapon weapon = Weapon.of(this.act.attack());
        Motion.Hand hand = this.hand(tick, this.shoulder, partialTick);
        Grip ours = new Grip(this.mirrored(player, hand.grip), this.mirrored(player, hand.blade), this.mirrored(player, hand.edge), weapon.size);
        Grip game = gameGrip(this.gameHand, model, leftHanded ? TransformType.THIRD_PERSON_LEFT_HAND : TransformType.THIRD_PERSON_RIGHT_HAND, leftHanded, weapon);
        draw(poseStack, buffers, stack, model, weapon, game.towards(ours, this.share(partialTick)), light);
    }

    /** The frost, the wind or the lightning that the weapon leaves behind in the air. */
    void drawPath(Canvas canvas, Player player) {
        if (this.act != null && !this.marks.isEmpty() && !canvas.view.isThrough(player)) {
            BurningPath.draw(canvas.buffers().getBuffer(FireRenderType.FIRE), canvas.view.pose, List.copyOf(this.marks), canvas.view.eye, canvas.now(), STREAMS, 1, Weapon.of(this.act.attack()).trail);
        }
    }

    // ---------------------------------------------------------------- through one's own eyes

    /** From one's own picture (to the right, up, ahead) to how the game sees it (to the right, up, towards the eyes). */
    private Vec3 inView(Player player, Vec3 v) {
        return new Vec3(player.getMainArm() == HumanoidArm.LEFT ? -v.x : v.x, v.y, -v.z);
    }

    private Motion.OwnHand own(boolean right, double tick, float partialTick) {
        Motion.OwnHand now = this.act.motion().ownHand(right, tick);
        double fade = this.fade(partialTick);
        if (fade >= 1.0D) {
            return now;
        }
        Motion.OwnHand before = this.fadesFrom.ownHand(right, this.fadeTime);
        return new Motion.OwnHand(before.fist().lerp(now.fist(), fade), before.blade().lerp(now.blade(), fade).normalize(), before.edge().lerp(now.edge(), fade).normalize(), now.speed(), now.cutting(),
                Mth.lerp(fade, before.slide(), now.slide()));
    }

    /** One's own arms and the weapon in them. */
    void drawOwn(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, float partialTick, int light) {
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        boolean slim = "slim".equals(player.getModelName());
        double tick = this.tick(partialTick);
        double part = this.share(partialTick);
        Vec3 below = new Vec3(0.0D, -0.9D * (1.0D - part), 0.0D);
        for (boolean right : new boolean[]{true, false}) {
            Vec3 fist = this.own(right, tick, partialTick).fist();
            if (fist.y < OUT_OF_SIGHT || part < LEAST_IN_HAND) {
                continue;
            }
            Vec3 arm = fist.subtract(PlayerPose.ownShoulder(right, fist.y)).normalize();
            Vec3 shoulder = fist.add(below).subtract(arm.scale(Motion.HAND * PlayerPose.OWN_ARM));
            PlayerPose.drawOwnArm(poseStack, buffers, player, this.inView(player, shoulder), this.inView(player, arm), right != leftHanded, slim, ItemStack.EMPTY, light);
        }
        if (!this.isGone(tick)) {
            ItemStack stack = player.getMainHandItem();
            BakedModel model = model(stack, player);
            Weapon weapon = Weapon.of(this.act.attack());
            Motion.OwnHand hand = this.own(true, tick, partialTick);
            Grip ours = new Grip(this.inView(player, hand.grip()), this.inView(player, hand.blade()), this.inView(player, hand.edge()), weapon.size);
            PoseStack game = new PoseStack();
            game.translate(leftHanded ? -0.56D : 0.56D, -0.52D, -0.72D);
            Grip held = gameGrip(game, model, leftHanded ? TransformType.FIRST_PERSON_LEFT_HAND : TransformType.FIRST_PERSON_RIGHT_HAND, leftHanded, weapon);
            draw(poseStack, buffers, stack, model, weapon, held.towards(ours, part), light);
            this.drawOwnPath(poseStack, buffers, player, tick, weapon);
        }
    }

    /** The trail hangs in the picture, wide and near, because that is what a swing is felt by. */
    private void drawOwnPath(PoseStack poseStack, MultiBufferSource buffers, Player player, double tick, Weapon weapon) {
        List<BurningPath.Mark> path = new ArrayList<>();
        for (int i = (int) Math.ceil(Math.max(0.0D, tick - STREAMS_IN_OWN_VIEW) * Curves.STEPS); i <= tick * Curves.STEPS + 1; i++) {
            double when = Math.min(tick, i * Curves.STEP);
            Motion.OwnHand hand = this.act.motion().ownHand(true, when);
            Vec3 grip = this.inView(player, hand.grip());
            Vec3 way = this.inView(player, hand.blade());
            path.add(new BurningPath.Mark(when, grip.add(way.scale(weapon.from)), grip.add(way.scale(weapon.to)), BurningPath.power((hand.speed() - 0.22D) * 2.6D, 0.0D, 1.3D, hand.cutting(), 0.0D)));
        }
        if (path.stream().anyMatch(mark -> mark.power() > 0.02D)) {
            BurningPath.draw(buffers.getBuffer(FireRenderType.FIRE), poseStack.last().pose(), path, Vec3.ZERO, tick, STREAMS_IN_OWN_VIEW, 1, weapon.trail);
        }
    }
}
