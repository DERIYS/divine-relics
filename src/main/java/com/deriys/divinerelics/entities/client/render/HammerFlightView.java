package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.FlightWind;
import com.deriys.divinerelics.entities.client.Gradual;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.shield.ShieldClient;
import com.deriys.divinerelics.flight.FlightPath;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.init.DRParticles;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.RenderHandEvent;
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
    @Nullable
    private static HammerFlightView drawn;
    private static float drawnTick;

    private final HeadFirst body = new HeadFirst(FlightTilt.TO_HAMMER);
    /** In a dive: how far the hammer swings ahead of the player into a new direction, in degrees to the right and down. */
    private final Gradual swingAside = new Gradual();
    private final Gradual swingDown = new Gradual();
    private boolean pushed;
    private final DiveLightning lightning = new DiveLightning();
    /** The tilt with which the player is being drawn. */
    @Nullable
    private FlightTilt tilt;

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
            this.body.startTo(flight.heading());
        }
        this.body.head(flight == null ? null : flight.heading());
        boolean dives = kind == HammerFlight.Kind.DIVE;
        boolean headFirst = powered || dives;
        this.body.tick(headFirst, dives, kind == HammerFlight.Kind.SAIL && !ShieldClient.isFalling(player) ? 0.3F : 0.0F);
        this.swing(player, dives);
        if (headFirst) {
            this.body.turnBody(player);
        }
        this.lightning.tick(dives && flight.age() > 1 ? player.position().add(this.body.tilt(player).hammer(player.yBodyRot, player.getMainArm())) : null);
        if (ownEyes && headFirst) {
            this.rushPast(player);
        }
        return flight != null || !this.body.isOver() || this.lightning.isVisible();
    }

    /** The dive needs a moment to go where the player looks. As long as there is a difference, the hammer pulls to that side. */
    private void swing(Player player, boolean dives) {
        float aside = 0.0F;
        float down = 0.0F;
        if (dives) {
            Vec3 heading = this.body.heading();
            // Going almost straight down there is hardly a side to turn from.
            float sideways = (float) Math.min(1.0D, 2.0D * heading.horizontalDistance());
            aside = Mth.clamp(0.7F * sideways * Mth.wrapDegrees(player.getYRot() - HeadFirst.yaw(heading)), -20.0F, 20.0F);
            float now = (float) Math.toDegrees(Math.asin(Mth.clamp(-heading.y, -1.0D, 1.0D)));
            down = Mth.clamp(0.6F * (Math.max(FlightPath.FLATTEST_DIVE, player.getXRot()) - now), -14.0F, 14.0F);
        }
        this.swingAside.approach(aside, 0.4F);
        this.swingDown.approach(down, 0.4F);
    }

    /** Through one's own eyes, bolts rush past: they show how fast it goes. */
    private void rushPast(Player player) {
        double speed = player.position().distanceTo(new Vec3(player.xo, player.yo, player.zo));
        if (speed > 0.8D) {
            Vec3 heading = this.body.heading();
            Vec3 side = random(player, 1.0D);
            side = side.subtract(heading.scale(side.dot(heading))).normalize();
            Vec3 place = player.getEyePosition().add(heading.scale(speed * 3.0D + 4.0D)).add(side.scale(2.0D + 2.5D * player.level.random.nextDouble()));
            bolt(player, place, heading.scale(-0.8D - speed * 0.5D));
        }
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
        view.tilt = view.body.lay(poseStack, model, player, partialTick);
    }

    @SubscribeEvent
    public static void afterPlayer(RenderPlayerEvent.Post event) {
        HammerFlightView view = VIEWS.get(event.getEntity());
        if (view != null && view.pushed) {
            Player player = event.getEntity();
            float partialTick = event.getPartialTick();
            PoseStack poseStack = event.getPoseStack();
            poseStack.popPose();
            view.pushed = false;
            if (view.lightning.isVisible() && view.tilt != null) {
                double lowered = player.isCrouching() ? PlayerPose.SNEAKING_OFFSET : 0.0D;
                Vec3 heading = view.body.heading(partialTick);
                Vec3 hammer = view.tilt.hammer(Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot), player.getMainArm());
                poseStack.pushPose();
                poseStack.translate(0.0D, lowered, 0.0D);
                view.lightning.render(poseStack, event.getMultiBufferSource(), player.getPosition(partialTick), hammer, heading, partialTick);
                poseStack.popPose();
            }
        }
        drawn = null;
    }

    private static void poseModel(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        if (drawn != null) {
            drawn.body.pose(model, arm, entity.tickCount, drawnTick);
        }
    }

    // ---------------------------------------------------------------- the hammer in the hand

    /** {@code null} if the player holds the hammer as usual. */
    @Nullable
    static HammerFlightView ofHammerIn(Player player) {
        HammerFlightView view = VIEWS.get(player);
        return view != null && (view.body.isReaching() || view.isLedByHammer()) ? view : null;
    }

    /** Whether the hammer is drawn in its own way in front of the player's eyes, instead of the usual one. */
    public static boolean turnsHammerInFirstPerson(Player player, HumanoidArm arm) {
        HammerFlightView view = VIEWS.get(player);
        return arm == player.getMainArm() && view != null && view.isLedByHammer();
    }

    /** In a dive, and until the hammer is back in its usual place after it. Right after the catch it comes into the hand like every other item. */
    boolean isLedByHammer() {
        return this.body.isDiving();
    }

    /** Puts the hammer in front of the player's eyes, which are the origin. */
    void transformInFront(PoseStack poseStack, float side, ItemTransform usual) {
        float partialTick = Minecraft.getInstance().getFrameTime();
        Hold.usual(usual, side).towards(this.pullingDown(partialTick, side), this.body.diving(partialTick)).apply(poseStack);
    }

    /** Puts the hammer into the hand, which is the origin, for everybody who sees the player. */
    void transformInHand(PoseStack poseStack) {
        float reach = this.body.reach(Minecraft.getInstance().getFrameTime());
        // From the usual grip to one in line with the arm: the head leads the way, and its wide sides look to the left and to the right,
        // as in front of the player's own eyes.
        poseStack.translate(0.0D, 0.0D, 0.125D * (1.0F - reach));
        poseStack.mulPose(Vector3f.YP.rotationDegrees(90.0F * (1.0F - reach)));
        poseStack.mulPose(Vector3f.XP.rotationDegrees(-90.0F * reach));
        poseStack.mulPose(Vector3f.YP.rotationDegrees(90.0F * reach));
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

    /** The lightning in front of the player's own eyes, before their hand is drawn. */
    @SubscribeEvent
    public static void beforeHand(RenderHandEvent event) {
        Player player = Minecraft.getInstance().player;
        HammerFlightView view = event.getHand() == InteractionHand.MAIN_HAND && player != null ? VIEWS.get(player) : null;
        if (view != null && view.isLedByHammer()) {
            Hold hold = view.pullingDown(event.getPartialTick(), player.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F);
            view.lightning.renderInFront(event.getPoseStack(), event.getMultiBufferSource(), hold.head(), event.getPartialTick());
        }
    }

    // ---------------------------------------------------------------- the view

    @SubscribeEvent
    public static void onFieldOfView(ComputeFovModifierEvent event) {
        HammerFlight flight = HammerFlight.of(event.getPlayer());
        if (flight != null && flight.kind() != HammerFlight.Kind.SAIL) {
            event.setNewFovModifier(event.getNewFovModifier() * HeadFirst.widerView(event.getPlayer()));
        }
    }
}
