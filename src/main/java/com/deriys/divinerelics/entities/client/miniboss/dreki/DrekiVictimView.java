package com.deriys.divinerelics.entities.client.miniboss.dreki;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Whoever hangs in the jaws of the Dreki lies across them on their back, held at the waist, and turns with its head. They are drawn together with it, in the
 * same moment: drawn by themselves they would always be a little behind or ahead of the teeth.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class DrekiVictimView {
    /** So much of somebody's height is below their waist. */
    private static final double WAIST = 0.5D;
    /** Whether somebody is being drawn in its jaws right now. */
    private static boolean drawing;

    private DrekiVictimView() {
    }

    /**
     * Right after the Dreki has been drawn.
     *
     * @param mouth where its mouth is in this picture
     * @param left  the direction to the left corner of its jaws, where the head of the victim is
     */
    static void draw(Dreki dreki, Vec3 mouth, Vec3 left, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft game = Minecraft.getInstance();
        if (!(dreki.getFirstPassenger() instanceof LivingEntity victim) || victim == game.getCameraEntity() && !game.gameRenderer.getMainCamera().isDetached()) {
            return;
        }
        EntityRenderer<? super LivingEntity> renderer = game.getEntityRenderDispatcher().getRenderer(victim);
        if (!(renderer instanceof LivingEntityRenderer<?, ?>)) {
            return;
        }
        Vec3 place = mouth.subtract(dreki.getPosition(partialTick));
        float yaw = Mth.rotLerp(partialTick, victim.yBodyRotO, victim.yBodyRot);
        pose.pushPose();
        pose.translate(place.x, place.y, place.z);
        pose.mulPose(Vector3f.YP.rotation((float) Mth.atan2(left.x, left.z)));
        pose.mulPose(Vector3f.XP.rotation(Mth.HALF_PI - (float) Math.asin(Mth.clamp(left.y, -1.0D, 1.0D))));
        pose.translate(0.0D, -victim.getDimensions(Pose.STANDING).height * WAIST, 0.0D);
        // What the game does with somebody who stands, or swims because they have made themselves small, is taken back beforehand.
        if (victim instanceof AbstractClientPlayer player && !player.isFallFlying() && player.getSwimAmount(partialTick) > 0.0F) {
            if (player.isVisuallySwimming()) {
                pose.translate(0.0D, 1.0D, -0.3D);
            }
            pose.mulPose(Vector3f.XP.rotationDegrees(player.getSwimAmount(partialTick) * (player.isInWater() ? 90.0F + player.getXRot() : 90.0F)));
        }
        pose.mulPose(Vector3f.YP.rotationDegrees(yaw - 180.0F));
        drawing = true;
        try {
            renderer.render(victim, yaw, partialTick, pose, buffers, light);
        } finally {
            drawing = false;
            pose.popPose();
        }
    }

    /** Before everybody else who does something with the picture of somebody: nobody is drawn twice. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeVictim(RenderLivingEvent.Pre<?, ?> event) {
        if (!drawing && event.getEntity().getVehicle() instanceof Dreki) {
            event.setCanceled(true);
        }
    }

    /** The game would say how to get off a horse. That does not help here. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.phase == TickEvent.Phase.END && player != null && player.getVehicle() instanceof Dreki) {
            Minecraft.getInstance().gui.setOverlayMessage(Component.translatable("message.divinerelics.dreki_grab"), false);
        }
    }
}
