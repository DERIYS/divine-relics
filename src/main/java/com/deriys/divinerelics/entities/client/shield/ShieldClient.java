package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.render.HeadFirst;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.items.BrokenGuard;
import com.deriys.divinerelics.items.GuardianShield;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** The Guardian Shield on a client: it follows what every player does with theirs, and hooks that into the game's drawing. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class ShieldClient {
    /**
     * How the arm with the shield is held, and the other one meanwhile. They have to exist when the game starts, and this class is loaded then: as soon as Minecraft has drawn the
     * first player, it crashes with every pose that is added later.
     */
    static final HumanoidModel.ArmPose SHIELD = HumanoidModel.ArmPose.create("DIVINERELICS_GUARDIAN_SHIELD", false, ShieldView::poseShieldArm);
    static final HumanoidModel.ArmPose BESIDE_SHIELD = HumanoidModel.ArmPose.create("DIVINERELICS_BESIDE_GUARDIAN_SHIELD", false, ShieldView::poseOtherArm);
    private static final Map<Player, ShieldView> VIEWS = new WeakHashMap<>();
    /** A buffer of our own: the game's would be sent to the graphics card whenever something else follows. */
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediateWithBuffers(Map.of(UnshadedRenderType.LIGHTNING, new BufferBuilder(UnshadedRenderType.LIGHTNING.bufferSize())),
            new BufferBuilder(256));

    /** Whether the world is drawn right now, and not a player in a menu. */
    private static boolean drawsWorld;

    private ShieldClient() {
    }

    /**
     * {@code null} if the player holds the shield as the game does it. Somebody may raise it in between two ticks, and is drawn before the next one: from then on the shield is
     * ours, or it would be completely open for a moment before it starts to open.
     */
    @Nullable
    static ShieldView viewOf(Player player) {
        ShieldView view = VIEWS.get(player);
        if (view == null && GuardianShield.isHeldUp(player)) {
            VIEWS.put(player, view = new ShieldView(player));
        }
        return view;
    }

    /** The server says that somebody has parried an attack. */
    public static void hearParry(Player player) {
        VIEWS.computeIfAbsent(player, ShieldView::new).parry();
    }

    /** The server says that a hard hit has broken somebody's guard. */
    public static void hearBroken(Player player, BrokenGuard way) {
        VIEWS.computeIfAbsent(player, ShieldView::new).breaks(way);
    }

    /** How the arm is held that moves the shield. {@code null} if the game holds it as usual. */
    @Nullable
    public static HumanoidModel.ArmPose armPose(LivingEntity holder, InteractionHand hand) {
        ShieldView view = holder instanceof Player player ? viewOf(player) : null;
        return view != null && view.isIn(hand) ? SHIELD : null;
    }

    /** Whether somebody falls head first behind the shield. */
    public static boolean isFalling(Player player) {
        ShieldView view = VIEWS.get(player);
        return view != null && view.isFalling();
    }

    /** Whether the shield is at least partly open on somebody's arm. That goes on for a moment after they have lowered it. */
    public static boolean isOpen(Player player) {
        ShieldView view = VIEWS.get(player);
        return view != null && view.isOpen();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) {
            return;
        }
        for (Player player : mc.level.players()) {
            ShieldView view = viewOf(player);
            if (view != null && !view.tick(player)) {
                VIEWS.remove(player);
            }
        }
    }

    // ---------------------------------------------------------------- how others see a player

    /** After {@link com.deriys.divinerelics.entities.client.render.HammerFlightView}, and before it at the end: what is pushed last is taken away first. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void beforePlayer(RenderPlayerEvent.Pre event) {
        ShieldView view = event.getEntity().isSpectator() ? null : viewOf(event.getEntity());
        if (view != null) {
            view.begin(event.getPoseStack(), event.getRenderer().getModel(), event.getEntity(), event.getPartialTick());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void afterPlayer(RenderPlayerEvent.Post event) {
        ShieldView view = VIEWS.get(event.getEntity());
        if (view != null) {
            view.end(event.getPoseStack(), event.getEntity(), event.getPartialTick(), drawsWorld);
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            drawsWorld = true; // now the players follow
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            drawsWorld = false;
            VIEWS.values().forEach(view -> view.drawWind(event.getPoseStack(), BUFFERS, event.getCamera().getPosition(), event.getPartialTick()));
            BUFFERS.endBatch(UnshadedRenderType.LIGHTNING);
        }
    }

    // ---------------------------------------------------------------- one's own eyes

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        ShieldView view = player == null ? null : viewOf(player);
        if (view == null || !view.isIn(event.getHand()) || player.isScoping() || !(event.getItemStack().getItem() instanceof GuardianShield)) {
            return;
        }
        event.setCanceled(true); // it is drawn right here instead
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        if (!(player.getItemInHand(event.getHand()).getItem() instanceof GuardianShield)) {
            poseStack.translate(0.0D, -0.6D * event.getEquipProgress(), 0.0D); // the game takes it out of the picture for another item
        }
        view.drawOwn(poseStack, event.getMultiBufferSource(), player, event.getItemStack(), event.getPartialTick(), event.getPackedLight());
        poseStack.popPose();
    }

    @SubscribeEvent
    public static void onFieldOfView(ComputeFovModifierEvent event) {
        if (isFalling(event.getPlayer())) {
            event.setNewFovModifier(event.getNewFovModifier() * HeadFirst.widerView(event.getPlayer()));
        }
    }

    /** No item uses these models by name, so the game has to be told to load them. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ShieldModels {
        private ShieldModels() {
        }

        @SubscribeEvent
        public static void register(ModelEvent.RegisterAdditional event) {
            event.register(ShieldParts.OPEN);
            ShieldParts.ALL.forEach(part -> event.register(part.model()));
        }
    }
}
