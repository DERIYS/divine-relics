package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.PosedPlayer;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicClient;
import com.deriys.divinerelics.entities.client.spear.SpearClient;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.BladesOfChaos;
import com.deriys.divinerelics.miniboss.dreki.DrekiGrip;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix3f;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

/** Heimdall's Gauntlet on a client: who is protected by the Bifrost and dodges, from outside and through the own eyes. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class GauntletClient {
    /** Farther away nobody can make out the light. */
    private static final double TOO_FAR_AWAY = 64.0D;
    /** Around this height somebody leans who dodges. */
    private static final double HIPS = 0.7D;
    /** How far the own arm has to go down to be out of the picture. */
    private static final double SINKS = 1.2D;
    private static final Map<Player, Wearer> WEARERS = new WeakHashMap<>();
    /** Buffers of our own: the game's would be sent to the graphics card whenever something else follows. */
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediateWithBuffers(Map.of(UnshadedRenderType.LIGHTNING, new BufferBuilder(UnshadedRenderType.LIGHTNING.bufferSize()),
            FireRenderType.LIGHT, new BufferBuilder(FireRenderType.LIGHT.bufferSize())), new BufferBuilder(256));

    @Nullable
    private static ClientLevel level;
    /** Whether the world is drawn right now, and not a player in a menu. */
    private static boolean drawsWorld;
    /** How far the picture that is drawn right now, or was drawn last, is between two ticks. */
    private static float drawnAt;
    /** Whether the player that is drawn right now leans. */
    private static boolean leans;
    /** How far the game had lowered the own arm before the gauntlet was switched on. */
    private static float lowered;
    /** While somebody is drawn only to find out what they look like. */
    @Nullable
    private static Figure.Recorder looksAt;
    private static boolean cameraLookedUp;
    @Nullable
    private static Method moveCamera;

    private GauntletClient() {
    }

    @Nullable
    static Wearer wearerOf(@Nullable LivingEntity entity) {
        Wearer wearer = entity instanceof Player player ? WEARERS.get(player) : null;
        return wearer != null && wearer.isOf((Player) entity) ? wearer : null;
    }

    private static Wearer wearer(Player player) {
        Wearer wearer = wearerOf(player);
        if (wearer == null) {
            wearer = new Wearer(player, player == Minecraft.getInstance().player);
            WEARERS.remove(player); // the old one may belong to somebody who only looks like this player
            WEARERS.put(player, wearer);
        }
        return wearer;
    }

    static GauntletGlow glowOf(@Nullable LivingEntity holder) {
        Wearer wearer = wearerOf(holder);
        return wearer == null ? GauntletGlow.READY : wearer.glow(holder == Minecraft.getInstance().player ? Wearer.cooldownOver((Player) holder, partialTick()) : -1.0D, now());
    }

    /** The game's own clock runs in circles while it is paused. */
    private static float partialTick() {
        return Minecraft.getInstance().isPaused() ? drawnAt : Minecraft.getInstance().getFrameTime();
    }

    static double now() {
        return BladesFire.now(partialTick());
    }

    // ---------------------------------------------------------------- what happens

    /** The player at this computer switches the gauntlet on, before the server knows about it. */
    public static void switchesOn(Player player, InteractionHand hand) {
        if (player == Minecraft.getInstance().player) {
            wearer(player).clicks(hand, BladesFire.now());
        }
    }

    /** The server says that somebody dodges a blow. Here they are at the end of their way at once as well, and only drawn on the way there. */
    public static void hearDodge(AbstractClientPlayer player, Vec3 to, Vec3 blow) {
        double now = BladesFire.now(drawnAt);
        Wearer wearer = wearer(player);
        Wearer.Frame seen = wearer.lastFrame(now);
        Vec3 from = player.getPosition(drawnAt).add(wearer.behind(now));
        boolean isHeld = DrekiGrip.holds(player);
        wearer.dodges(new Dodge(player.clientLevel, BladesFire.now(), from, isHeld ? from : to, blow, seen == null ? null : seen.figure()));
        if (isHeld) {
            return;
        }
        player.setPos(to);
        player.xo = player.xOld = to.x;
        player.yo = player.yOld = to.y;
        player.zo = player.zOld = to.z;
        if (player != Minecraft.getInstance().player) {
            player.lerpTo(to.x, to.y, to.z, player.getYRot(), player.getXRot(), 1, true); // or an older message would still pull them back
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        ClientLevel now = Minecraft.getInstance().level;
        if (event.phase == TickEvent.Phase.END && now != level) {
            level = now;
            WEARERS.clear();
            LightPictures.forget();
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (event.phase != TickEvent.Phase.END || !player.level.isClientSide) {
            return;
        }
        Wearer wearer = player == Minecraft.getInstance().player || player.hasEffect(DREffects.BIFROST_PROTECTION.get()) ? wearer(player) : wearerOf(player);
        if (wearer != null) {
            wearer.tick(Wearer.Sight.of(player, player == Minecraft.getInstance().player), BladesFire.now());
            if (!wearer.isInteresting(BladesFire.now()) || !player.isAlive()) {
                WEARERS.remove(player);
            }
        }
    }

    // ---------------------------------------------------------------- how everybody else sees it

    private static boolean isLeft(Player player, InteractionHand hand) {
        return (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.LEFT);
    }

    private static boolean isSlim(AbstractClientPlayer player) {
        return "slim".equals(player.getModelName());
    }

    /** Before the {@link com.deriys.divinerelics.entities.client.render.HammerFlightView}, which relies on the player being drawn once it has been asked. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforePlayer(RenderPlayerEvent.Pre event) {
        if (PosedPlayer.isDrawing() || !(event.getEntity() instanceof AbstractClientPlayer player) || player.isSpectator() || player.isInvisible() || RunicClient.isPosing(player)
                || MotosignirClient.isPosing(player, event.getPartialTick()) || SpearClient.isDragged(player) || isPosedByTheirWeapon(player)) {
            return;
        }
        Wearer wearer = wearerOf(player);
        if (wearer == null) {
            return;
        }
        float partialTick = event.getPartialTick();
        double now = BladesFire.now(partialTick);
        double draws = wearer.switchesOn(player, now);
        Dodge dodge = wearer.lastDodge();
        double slips = dodge == null ? GauntletMove.SLIPS : now - dodge.time();
        if (draws < 0.0D && slips >= GauntletMove.SLIPS) {
            return;
        }
        PosedPlayer.drawHolding(event, player, model -> {
            if (draws >= 0.0D) {
                GauntletPose.switchOn(model, isLeft(player, wearer.hand()) ? HumanoidArm.LEFT : HumanoidArm.RIGHT, isSlim(player), draws);
            }
            if (slips < GauntletMove.SLIPS) {
                GauntletPose.slip(model, slips, Turn.y(Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot)).apply(dodge.to().subtract(dodge.from())));
            }
        });
    }

    /** These weapons put the body of whoever holds them into poses of their own at any time. Such a player only leans when they dodge. */
    private static boolean isPosedByTheirWeapon(Player player) {
        return BladesOfChaos.isHeldBy(player) || player.getMainHandItem().is(DRItems.DRAUPNIR_SPEAR.get());
    }

    /** Whoever dodges is drawn on the way there, and leans to where they go. Last of all, so it does not matter who else poses or draws them. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void lean(RenderPlayerEvent.Pre event) {
        Wearer wearer = drawsWorld ? wearerOf(event.getEntity()) : null;
        Dodge dodge = wearer == null ? null : wearer.lastDodge();
        double now = BladesFire.now(event.getPartialTick());
        if (dodge == null || now - dodge.time() >= GauntletMove.SLIPS) {
            return;
        }
        Vec3 behind = wearer.behind(now);
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        leans = true;
        poseStack.translate(behind.x, behind.y + HIPS, behind.z);
        PlayerPose.turn(poseStack, GauntletMove.leans(now - dodge.time(), dodge.to().subtract(dodge.from())));
        poseStack.translate(0.0D, -HIPS, 0.0D);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void stopLeaning(RenderPlayerEvent.Post event) {
        if (leans) {
            event.getPoseStack().popPose();
            leans = false;
        }
    }

    // ---------------------------------------------------------------- what somebody looks like

    /** Where to take down what this player looks like, or {@code null} if nobody wants to know. */
    @Nullable
    static Figure.Recorder recorderFor(Player player) {
        if (looksAt != null) {
            return looksAt;
        }
        Wearer wearer = drawsWorld && !player.isInvisible() ? wearerOf(player) : null;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (wearer == null || !wearer.isWatched(BladesFire.now(drawnAt)) || eye.distanceTo(player.position()) > TOO_FAR_AWAY) {
            return null;
        }
        return new Figure.Recorder(eye, RenderSystem.getInverseViewRotationMatrix());
    }

    static void recorded(Player player, Figure.Recorder recorder, Joint head, Joint rightArm, Joint leftArm) {
        Wearer wearer = recorder == looksAt ? null : wearerOf(player);
        if (wearer != null) {
            double now = BladesFire.now(drawnAt);
            wearer.remember(new Wearer.Frame(now, player.getPosition(drawnAt).add(wearer.behind(now)), recorder.figure(), head, rightArm, leftArm));
        }
    }

    /** What somebody looks like who is not drawn, because one looks through their eyes. */
    private static Figure lookAt(AbstractClientPlayer player, Vec3 place, float partialTick) {
        Matrix3f asItIs = new Matrix3f();
        asItIs.setIdentity();
        Figure.Recorder recorder = new Figure.Recorder(place, asItIs);
        looksAt = recorder;
        try {
            Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player).render(player, player.getYRot(), partialTick, new PoseStack(), type -> new Figure.Nothing(), LightTexture.FULL_BRIGHT);
        } finally {
            looksAt = null;
        }
        return recorder.figure();
    }

    // ---------------------------------------------------------------- the light

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            drawsWorld = true; // now the players follow
            drawnAt = event.getPartialTick();
        }
        if (level == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        drawsWorld = false;
        float partialTick = event.getPartialTick();
        BladesFire.View view = new BladesFire.View(event.getPoseStack(), event.getCamera(), BladesFire.now(partialTick));
        BifrostBrush brush = BifrostBrush.inWorld(new Canvas(view, level, BUFFERS, partialTick, false));
        for (AbstractClientPlayer player : level.players()) {
            Wearer wearer = wearerOf(player);
            if (wearer == null || player.isSpectator() || player.isInvisible() || view.eye.distanceTo(player.position()) > TOO_FAR_AWAY) {
                continue;
            }
            for (Dodge dodge : wearer.dodges()) {
                if (dodge.figure() == null) {
                    dodge.stays(lookAt(player, dodge.from(), partialTick));
                }
            }
            InteractionHand hand = Wearer.wornOn(player);
            new WearerLight(view, brush, wearer, view.isThrough(player), hand != null, hand != null && isLeft(player, hand), isSlim(player), player.isOnGround()).draw();
        }
        BUFFERS.endBatch(UnshadedRenderType.LIGHTNING);
        BUFFERS.endBatch(FireRenderType.LIGHT);
    }

    // ---------------------------------------------------------------- through one's own eyes

    /** The game has the player at the end of a dodge at once. Their eyes need a moment to get there. */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        Wearer wearer = camera.getEntity() instanceof Player player ? wearerOf(player) : null;
        Vec3 behind = wearer == null ? Vec3.ZERO : wearer.behind(BladesFire.now((float) event.getPartialTick()));
        if (behind.lengthSqr() > 1.0E-8D) {
            move(camera, camera.getPosition().add(behind));
        }
    }

    private static void move(Camera camera, Vec3 place) {
        try {
            if (!cameraLookedUp) {
                cameraLookedUp = true;
                moveCamera = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90581_", Vec3.class);
            }
            if (moveCamera != null) {
                moveCamera.invoke(camera, place);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            moveCamera = null; // no access to the camera: it jumps, as it does with everything else that moves a player
        }
    }

    /** The gauntlet is worn, so one sees the own arm with it. Whoever needs that arm for something else has already said so before. */
    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !event.getItemStack().is(DRItems.HEIMDALL_GAUNTLET.get()) || BladesOfChaos.isHeldBy(player)) {
            return;
        }
        event.setCanceled(true);
        if (player.isScoping()) {
            return;
        }
        Wearer wearer = wearer(player);
        double now = BladesFire.now(event.getPartialTick());
        boolean isSwitchedOn = wearer.hand() == event.getHand();
        double draws = isSwitchedOn ? wearer.sinceClick(now) : -1.0D;
        boolean left = isLeft(player, event.getHand());
        boolean isHeld = player.getItemInHand(event.getHand()).is(DRItems.HEIMDALL_GAUNTLET.get());
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        OwnGauntlet arm;
        if (draws < 0.0D || draws >= GauntletMove.LENGTH) {
            lowered = event.getEquipProgress();
            arm = OwnGauntlet.usual(event.getSwingProgress(), event.getEquipProgress(), left, isSlim(player));
        } else { // the game lowers whatever has just been used
            arm = OwnGauntlet.usual(event.getSwingProgress(), lowered * (float) (1.0D - GauntletMove.share(Math.min(draws, 1.5D))), left, isSlim(player)).switchedOn(draws);
            poseStack.translate(0.0D, isHeld ? 0.0D : -SINKS * event.getEquipProgress(), 0.0D);
        }
        arm.draw(poseStack, event.getMultiBufferSource(), player, event.getItemStack(), event.getPackedLight());
        if (isHeld && event.getHand() == Wearer.handOf(player)) {
            if (event.getMultiBufferSource() instanceof MultiBufferSource.BufferSource source) {
                source.endBatch(); // the light belongs in front of the arm
            }
            WearerLight.inOwnView(BifrostBrush.inOwnView(event.getMultiBufferSource(), poseStack.last().pose()), wearer, arm, isSwitchedOn, now);
        }
        poseStack.popPose();
    }
}
