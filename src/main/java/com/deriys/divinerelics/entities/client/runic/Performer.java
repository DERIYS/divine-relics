package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.Lying;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.blades.BladesClient;
import com.deriys.divinerelics.runic.RunicAct;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.DoubleFunction;

/** A player in the middle of a runic attack, for the effects: where they stand, where they look and where their weapon is. */
@OnlyIn(Dist.CLIENT)
record Performer(Player player, RunicAct act, RunicView view) {
    /** From the fist to the head of the axe and of the hammer, and to the tip of the spear. */
    private static final double AXE_HEAD = 0.64D;
    private static final double HAMMER_HEAD = 0.54D;
    private static final double SPEAR_TIP = 1.3D;

    /** A weapon in the world: where the fist holds it, where its tip and its edge point, and a link of its chain, from 0 at the hand to 1 at the blade. */
    record Held(Vec3 grip, Vec3 way, Vec3 edge, DoubleFunction<Vec3> chain) {
        Vec3 along(double far) {
            return this.grip.add(this.way.scale(far));
        }
    }

    Vec3 feet() {
        return this.player.position();
    }

    Vec3 ahead() {
        return Wielder.ahead(this.act.yaw());
    }

    Vec3 look() {
        return this.player.getLookAngle();
    }

    private Vec3 mirrored(Vec3 v) {
        return PlayerPose.mirrored(v, this.player.getMainArm() == HumanoidArm.LEFT);
    }

    /** From the player's point of view into the world, on the body as it is drawn. */
    private Held held(boolean right, float partialTick, Vec3 place) {
        double tick = this.tick(partialTick);
        Motion motion = this.act.motion();
        Motion.Hand hand = motion.hand(right, tick, motion.body(tick).upright(this.view.walks(partialTick)).shoulder(right), motion.stuckAt(right), 0.0D);
        Turn turn = Turn.y(-Mth.rotLerp(partialTick, this.player.yBodyRotO, this.player.yBodyRot));
        Lying lying = Lying.of(this.player, partialTick);
        return new Held(place.add(turn.apply(lying.place(this.mirrored(hand.grip)))), turn.apply(lying.direction(this.mirrored(hand.blade))), turn.apply(lying.direction(this.mirrored(hand.edge))),
                part -> place.add(turn.apply(lying.place(this.mirrored(hand.link((int) (part * Motion.LINKS)))))));
    }

    /** The weapon as everybody else sees it, in this tick. */
    Held weapon(boolean right) {
        return this.held(right, 1.0F, this.feet());
    }

    /** The point where strength gathers: the head of the axe or the hammer, the tip of the spear. */
    Vec3 point() {
        return this.weapon(true).along(this.reach());
    }

    /** The same where it is drawn in this frame, also in one's own picture. */
    Vec3 shownPoint(Canvas canvas) {
        return this.shown(canvas, true).along(this.reach());
    }

    private double reach() {
        return switch (this.act.attack().weapon) {
            case LEVIATHAN_AXE -> AXE_HEAD;
            case MJOLNIR -> HAMMER_HEAD;
            default -> SPEAR_TIP;
        };
    }

    /** Whether the attack still goes on, for something that lasts longer than a tick. */
    boolean isStill() {
        return this.view.act() == this.act;
    }

    double tick(float partialTick) {
        return this.act.before() + (this.act.time() - this.act.before()) * partialTick;
    }

    boolean isSeenByThemself(Canvas canvas) {
        return canvas.view.isThrough(this.player);
    }

    /** The weapon where it is drawn in this frame, also in one's own picture. */
    Held shown(Canvas canvas, boolean right) {
        if (!this.isSeenByThemself(canvas)) {
            return this.held(right, canvas.partialTick, this.player.getPosition(canvas.partialTick));
        }
        Motion.OwnHand own = this.act.motion().ownHand(right, this.tick(canvas.partialTick));
        return new Held(canvas.view.eye.add(this.fromPicture(canvas, own.grip(), BladesClient.wider())), this.fromPicture(canvas, own.blade(), 1.0D), this.fromPicture(canvas, own.edge(), 1.0D), part -> canvas.view.eye);
    }

    private Vec3 fromPicture(Canvas canvas, Vec3 v, double wider) {
        double side = this.player.getMainArm() == HumanoidArm.LEFT ? -v.x : v.x;
        return canvas.view.left.scale(-side * wider).add(canvas.view.up.scale(v.y * wider)).add(canvas.view.ahead.scale(v.z));
    }
}
