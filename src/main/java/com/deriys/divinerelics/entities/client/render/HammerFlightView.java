package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.FlightWind;
import com.deriys.divinerelics.flight.FlightPath;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.init.DRParticles;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * How a player looks who is pulled along by Mjölnir, see {@link HammerFlight}, who catches it or dives with it. Every value is kept for this
 * tick and the last one, and changes gradually, so one movement goes over into the next.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class HammerFlightView {
    private static final HumanoidModel.ArmPose POSE = HumanoidModel.ArmPose.create("DIVINERELICS_HAMMER_FLIGHT", false, HammerFlightView::poseModel);
    private static final Map<Player, HammerFlightView> VIEWS = new WeakHashMap<>();
    /** Half the height of a player, where the body turns when it lies down in the air, and how high it lies then. */
    private static final double WAIST = 0.95D;
    private static final double LYING_HEIGHT = 0.4D;
    /** How far the body leans forward in a dive straight down, and how much more in the flattest one, both as a part of lying. */
    private static final float DIVE_LEAN = 0.35F;
    private static final float DIVE_LEAN_FORWARD = 0.35F;
    @Nullable
    private static HammerFlightView drawn;
    private static float drawnTick;

    private final Value lying = new Value();
    private final Value reach = new Value();
    private final Value diving = new Value();
    /** In a dive: how far the hammer swings ahead of the player into a new direction, in degrees to the right and down. */
    private final Value swingAside = new Value();
    private final Value swingDown = new Value();
    private Vec3 heading = new Vec3(0.0D, 0.0D, 1.0D);
    private Vec3 oldHeading = this.heading;
    private boolean pushed;
    @Nullable
    private Vec3 lastTip;

    /** A number that is drawn between its values in the last tick and in this one. */
    private static final class Value {
        private float now;
        private float before;

        private void approach(float target, float part) {
            this.set(this.now + (target - this.now) * part);
        }

        private void set(float value) {
            this.before = this.now;
            this.now = value;
        }

        private float at(float partialTick) {
            return Mth.lerp(partialTick, this.before, this.now);
        }
    }

    // ---------------------------------------------------------------- once per tick

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) {
            return;
        }
        for (Player player : mc.level.players()) {
            HammerFlight flight = HammerFlight.of(player);
            HammerFlightView view = VIEWS.get(player);
            if (view == null) {
                if (flight == null) {
                    continue;
                }
                VIEWS.put(player, view = new HammerFlightView());
            }
            if (!view.tick(mc, player, flight)) {
                VIEWS.remove(player);
            }
        }
    }

    private boolean tick(Minecraft mc, Player player, @Nullable HammerFlight flight) {
        HammerFlight.Kind kind = flight == null ? null : flight.kind();
        boolean powered = flight != null && flight.isPowered();
        boolean ownEyes = player == mc.player && mc.options.getCameraType().isFirstPerson();
        if (flight != null && flight.age() <= 1 && powered) {
            if (player == mc.player) {
                mc.getSoundManager().play(new FlightWind(mc.player));
            }
            this.heading = flight.heading();
        }
        this.oldHeading = this.heading;
        if (flight != null) {
            this.heading = flight.heading();
        }
        this.lying.approach(powered ? 1.0F : kind == HammerFlight.Kind.SAIL ? 0.3F : 0.0F, powered ? 0.4F : 0.2F);
        this.reach.approach(powered ? 1.0F : 0.0F, powered ? 0.5F : 0.25F);
        boolean dives = kind == HammerFlight.Kind.DIVE;
        this.diving.approach(dives ? 1.0F : 0.0F, dives ? 0.35F : 0.5F);
        this.swing(player, dives);
        if (this.lying.now > 0.1F && powered && this.heading.horizontalDistanceSqr() > 0.01D) {
            player.yBodyRot = Mth.rotLerp(0.6F, player.yBodyRot, yaw(this.heading));
        }
        this.crackle(player, flight, ownEyes);
        return flight != null || this.lying.now > 0.01F || this.reach.now > 0.01F || this.diving.now > 0.01F;
    }

    /** The dive needs a moment to go where the player looks. As long as there is a difference, the hammer pulls to that side. */
    private void swing(Player player, boolean dives) {
        float aside = 0.0F;
        float down = 0.0F;
        if (dives) {
            // Going almost straight down there is hardly a side to turn from.
            float sideways = (float) Math.min(1.0D, 2.0D * this.heading.horizontalDistance());
            aside = Mth.clamp(0.7F * sideways * Mth.wrapDegrees(player.getYRot() - yaw(this.heading)), -20.0F, 20.0F);
            float now = (float) Math.toDegrees(Math.asin(Mth.clamp(-this.heading.y, -1.0D, 1.0D)));
            down = Mth.clamp(0.6F * (Math.max(FlightPath.FLATTEST_DIVE, player.getXRot()) - now), -14.0F, 14.0F);
        }
        this.swingAside.approach(aside, 0.4F);
        this.swingDown.approach(down, 0.4F);
    }

    /** The flatter the dive, the farther the body leans forward, as a part of lying. */
    private static float diveLean(Vec3 heading) {
        return DIVE_LEAN + DIVE_LEAN_FORWARD * (float) Math.min(1.0D, heading.horizontalDistance() / 0.77D);
    }

    private static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Lightning around the hammer. Through one's own eyes, bolts rush past instead: they show how fast it goes. */
    private void crackle(Player player, @Nullable HammerFlight flight, boolean ownEyes) {
        double speed = player.position().distanceTo(new Vec3(player.xo, player.yo, player.zo));
        Vec3 tip = null;
        if (flight != null && flight.kind() == HammerFlight.Kind.DIVE && flight.age() > 3) {
            double lean = Math.toRadians(90.0D) * diveLean(this.heading);
            Vec3 ahead = Vec3.directionFromRotation(0.0F, player.yBodyRot);
            tip = player.position().add(0.0D, WAIST + 1.45D * Math.cos(lean), 0.0D).add(ahead.scale(1.45D * Math.sin(lean)));
        }
        if (tip != null && !ownEyes) {
            // In turns: one bolt that stays in the air behind the hammer, and a small one around its head.
            if (player.tickCount % 2 == 0) {
                if (this.lastTip != null && this.lastTip.distanceToSqr(tip) < 25.0D) {
                    bolt(player, this.lastTip, tip.subtract(this.lastTip).add(random(player, 0.2D)));
                }
            } else {
                bolt(player, tip, random(player, 0.5D + 0.4D * player.level.random.nextDouble()));
            }
        } else if (ownEyes && flight != null && flight.kind() != HammerFlight.Kind.SAIL && speed > 0.8D) {
            Vec3 side = random(player, 1.0D);
            side = side.subtract(this.heading.scale(side.dot(this.heading))).normalize();
            Vec3 place = player.getEyePosition().add(this.heading.scale(speed * 3.0D + 4.0D)).add(side.scale(2.0D + 2.5D * player.level.random.nextDouble()));
            bolt(player, place, this.heading.scale(-0.8D - speed * 0.5D));
        }
        this.lastTip = tip;
    }

    private static Vec3 random(Player player, double length) {
        return new Vec3(player.level.random.nextGaussian(), player.level.random.nextGaussian(), player.level.random.nextGaussian()).normalize().scale(length);
    }

    private static void bolt(Player player, Vec3 place, Vec3 way) {
        player.level.addParticle(DRParticles.LIGHTNING_ARC.get(), place.x, place.y, place.z, way.x, way.y, way.z);
    }

    // ---------------------------------------------------------------- the body

    @SubscribeEvent
    public static void beforePlayer(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        HammerFlightView view = VIEWS.get(player);
        if (view == null) {
            return;
        }
        float partialTick = event.getPartialTick();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        view.pushed = true;
        drawn = view;
        drawnTick = partialTick;
        PlayerModel<?> model = event.getRenderer().getModel();
        if (player.getMainArm() == HumanoidArm.RIGHT) {
            model.rightArmPose = POSE;
        } else {
            model.leftArmPose = POSE;
        }
        float lying = view.lying.at(partialTick);
        Vec3 heading = view.oldHeading.lerp(view.heading, partialTick).normalize();
        float leaning = Math.max(lying, diveLean(heading) * view.diving.at(partialTick));
        if (leaning > 0.001F) {
            float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
            // Pulled downwards the head goes first. In a dive it is the hammer above the head, so the body never tips over.
            double up = lying > 0.01F ? heading.y : 0.0D;
            float rise = (float) Math.asin(Mth.clamp(up, view.diving.at(partialTick) > 0.0F ? 0.0D : -1.0D, 1.0D)) * Mth.RAD_TO_DEG;
            poseStack.translate(0.0D, Mth.lerp(lying, WAIST, LYING_HEIGHT), 0.0D);
            poseStack.mulPose(new Quaternion(new Vector3f(Mth.cos(bodyYaw), 0.0F, Mth.sin(bodyYaw)), (90.0F - rise) * leaning, true));
            poseStack.translate(0.0D, -WAIST, 0.0D);
        }
    }

    @SubscribeEvent
    public static void afterPlayer(RenderPlayerEvent.Post event) {
        HammerFlightView view = VIEWS.get(event.getEntity());
        if (view != null && view.pushed) {
            event.getPoseStack().popPose();
            view.pushed = false;
        }
        drawn = null;
    }

    private static void poseModel(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        HammerFlightView view = drawn;
        if (view == null) {
            return;
        }
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        ModelPart hammerArm = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        ModelPart otherArm = arm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
        float time = entity.tickCount + drawnTick;
        float lying = view.lying.at(drawnTick);
        float reach = view.reach.at(drawnTick);
        float diving = view.diving.at(drawnTick);
        turn(hammerArm, reach, -Mth.PI, side * 0.04F);
        turn(otherArm, lying, 0.3F, -side * 0.38F);
        turn(hammerArm, diving, -2.85F, -side * 0.12F);
        turn(otherArm, diving, -2.75F, side * 0.2F);
        // The legs trail behind and move a little in the wind.
        turn(model.rightLeg, Math.max(lying, diving), 0.12F + 0.10F * Mth.sin(time * 0.75F), 0.04F);
        turn(model.leftLeg, Math.max(lying, diving), 0.20F - 0.09F * Mth.sin(time * 0.62F), -0.04F);
        // The head looks ahead, not at the ground.
        model.head.xRot = Mth.lerp(lying, model.head.xRot, -1.05F);
        model.head.yRot = Mth.lerp(lying, model.head.yRot, 0.0F);
    }

    private static void turn(ModelPart part, float share, float xRot, float zRot) {
        part.xRot = Mth.lerp(share, part.xRot, xRot);
        part.yRot = Mth.lerp(share, part.yRot, 0.0F);
        part.zRot = Mth.lerp(share, part.zRot, zRot);
    }

    // ---------------------------------------------------------------- the hammer in the hand

    /** {@code null} if the player holds the hammer as usual. */
    @Nullable
    static HammerFlightView ofHammerIn(Player player) {
        HammerFlightView view = VIEWS.get(player);
        return view != null && (view.reach.now > 0.15F || view.isLedByHammer()) ? view : null;
    }

    /** Whether the hammer is drawn in its own way in front of the player's eyes, instead of the usual one. */
    public static boolean turnsHammerInFirstPerson(Player player, HumanoidArm arm) {
        HammerFlightView view = VIEWS.get(player);
        return arm == player.getMainArm() && view != null && view.isLedByHammer();
    }

    /** In a dive, and until the hammer is back in its usual place after it. Right after the catch it comes into the hand like every other item. */
    boolean isLedByHammer() {
        return this.diving.now > 0.02F;
    }

    /** Puts the hammer in front of the player's eyes, which are the origin. */
    void transformInFront(PoseStack poseStack, float side, ItemTransform usual) {
        float partialTick = Minecraft.getInstance().getFrameTime();
        Hold.usual(usual, side).towards(this.pullingDown(partialTick, side), this.diving.at(partialTick)).apply(poseStack);
    }

    /** Puts the hammer into the hand, which is the origin, for everybody who sees the player. */
    void transformInHand(PoseStack poseStack) {
        float reach = this.reach.at(Minecraft.getInstance().getFrameTime());
        // From the usual grip to one in line with the arm: the head leads the way.
        poseStack.translate(0.0D, 0.0D, 0.125D * (1.0F - reach));
        poseStack.mulPose(Vector3f.YP.rotationDegrees(90.0F * (1.0F - reach)));
        poseStack.mulPose(Vector3f.XP.rotationDegrees(-90.0F * reach));
        poseStack.scale(0.8F, 0.8F, 0.8F);
        poseStack.translate(0.0D, 0.3D * reach, 0.0D);
    }

    /**
     * In a dive the hammer points where the player wants to go. That is lower than where they look, if they look too far up. If they change the
     * direction, the hammer goes first and the player follows: it swings a little farther than they look.
     */
    private Hold pullingDown(float partialTick, float side) {
        float pitch = Minecraft.getInstance().player.getViewXRot(partialTick);
        float lower = Math.max(0.0F, FlightPath.FLATTEST_DIVE - pitch);
        return Hold.inDive(lower + this.swingDown.at(partialTick), this.swingAside.at(partialTick), side);
    }

    // ---------------------------------------------------------------- the view

    @SubscribeEvent
    public static void onFieldOfView(ComputeFovModifierEvent event) {
        HammerFlight flight = HammerFlight.of(event.getPlayer());
        if (flight != null && flight.kind() != HammerFlight.Kind.SAIL) {
            double speed = event.getPlayer().getDeltaMovement().length();
            event.setNewFovModifier(event.getNewFovModifier() * (1.0F + 0.35F * (float) Mth.clamp(speed / 3.0D, 0.0D, 1.0D)));
        }
    }
}
