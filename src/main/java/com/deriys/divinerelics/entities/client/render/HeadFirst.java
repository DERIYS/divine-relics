package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.client.Gradual;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/**
 * The body of a player who goes through the air head first, with one arm stretched out ahead. What they hold in that hand leads the way. Every value is kept for
 * this tick and the last one, and changes gradually, so one movement goes over into the next.
 */
@OnlyIn(Dist.CLIENT)
public final class HeadFirst {
    /** How far the thing in the outstretched hand is ahead of the waist, in blocks. */
    private final double ahead;
    private final Gradual lying = new Gradual();
    private final Gradual reach = new Gradual();
    private final Gradual diving = new Gradual();
    private Vec3 heading = new Vec3(0.0D, 0.0D, 1.0D);
    private Vec3 oldHeading = this.heading;

    public HeadFirst(double ahead) {
        this.ahead = ahead;
    }

    /** From here on it goes there. {@code null}: on as before. */
    public void head(@Nullable Vec3 heading) {
        this.oldHeading = this.heading;
        if (heading != null) {
            this.heading = heading;
        }
    }

    /** A new flight does not turn from where the last one went. */
    public void startTo(Vec3 heading) {
        this.heading = heading;
    }

    /**
     * Once per tick.
     *
     * @param headFirst whether the body goes head first
     * @param dives     whether it goes down that way
     * @param otherwise how far the body lies if it does not go head first
     */
    public void tick(boolean headFirst, boolean dives, float otherwise) {
        boolean landed = !dives && this.isDiving(); // nearly upside down in the ground, so the player is on their feet again at once
        this.lying.approach(headFirst ? 1.0F : otherwise, headFirst ? 0.4F : landed ? 0.5F : 0.2F);
        this.reach.approach(headFirst ? 1.0F : 0.0F, headFirst || landed ? 0.5F : 0.25F);
        this.diving.approach(dives ? 1.0F : 0.0F, dives ? 0.35F : 0.5F);
    }

    /** In the air the body turns to where it goes. */
    public void turnBody(Player player) {
        if (this.lying.now() > 0.1F && this.heading.horizontalDistanceSqr() > 0.01D) {
            player.yBodyRot = Mth.rotLerp(0.6F, player.yBodyRot, yaw(this.heading));
        }
    }

    public static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Going down head first, or not yet quite back on the feet after it. */
    public boolean isDiving() {
        return this.diving.now() > 0.02F;
    }

    public boolean isOver() {
        return this.lying.now() <= 0.01F && this.reach.now() <= 0.01F && this.diving.now() <= 0.01F;
    }

    public Vec3 heading() {
        return this.heading;
    }

    public Vec3 heading(float partialTick) {
        return this.oldHeading.lerp(this.heading, partialTick).normalize();
    }

    /** How far the arm is stretched out. */
    public float reach(float partialTick) {
        return this.reach.at(partialTick);
    }

    /** Whether the arm is stretched out so far that what it holds is held in another way. */
    public boolean isReaching() {
        return this.reach.now() > 0.15F;
    }

    public float diving(float partialTick) {
        return this.diving.at(partialTick);
    }

    /** How the body lies now, at the end of the tick. */
    FlightTilt tilt(Player player) {
        return FlightTilt.along(this.heading, player.yBodyRot, this.lying.now(), this.diving.now(), this.ahead);
    }

    /** Lays the player down who is drawn next. */
    public FlightTilt lay(PoseStack poseStack, HumanoidModel<?> model, Player player, float partialTick) {
        if (this.isDiving() && model.crouching) {
            // Diving players hold the key for sneaking. Minecraft would bend their back and push their legs aside, and it has already lowered them.
            model.crouching = false;
            poseStack.translate(0.0D, PlayerPose.SNEAKING_OFFSET, 0.0D);
        }
        float lying = this.lying.at(partialTick);
        FlightTilt tilt = FlightTilt.along(this.heading(partialTick), Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot), lying, this.diving.at(partialTick), this.ahead);
        if (lying > 0.001F) {
            tilt.apply(poseStack);
        }
        return tilt;
    }

    /** Arms, legs and head, right after the game has posed them. */
    public void pose(HumanoidModel<?> model, HumanoidArm arm, int tick, float partialTick) {
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float time = tick + partialTick;
        float lying = this.lying.at(partialTick);
        turn(arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, this.reach.at(partialTick), -Mth.PI, side * 0.04F);
        turn(arm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm, lying, 0.3F, -side * 0.38F);
        // The legs trail behind and move a little in the wind.
        turn(model.rightLeg, lying, 0.12F + 0.10F * Mth.sin(time * 0.75F), 0.04F);
        turn(model.leftLeg, lying, 0.20F - 0.09F * Mth.sin(time * 0.62F), -0.04F);
        // The head looks ahead, not at the ground.
        model.head.xRot = Mth.lerp(lying, model.head.xRot, -1.05F);
        model.head.yRot = Mth.lerp(lying, model.head.yRot, 0.0F);
    }

    private static void turn(ModelPart part, float share, float xRot, float zRot) {
        part.xRot = Mth.lerp(share, part.xRot, xRot);
        part.yRot = Mth.lerp(share, part.yRot, 0.0F);
        part.zRot = Mth.lerp(share, part.zRot, zRot);
    }

    /** Going down fast, the player sees more of what is around them. */
    public static float widerView(Player player) {
        return 1.0F + 0.35F * (float) Mth.clamp(player.getDeltaMovement().length() / 3.0D, 0.0D, 1.0D);
    }
}
