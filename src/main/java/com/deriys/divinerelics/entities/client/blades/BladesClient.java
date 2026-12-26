package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.blades.BladesControl;
import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.BladesFlight;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.BladesActionC2SPacket;
import com.deriys.divinerelics.items.BladesOfChaos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.NonNullList;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The Blades of Chaos on a client: it reads the mouse of its own player, follows what the others do, and hooks both into the game's drawing. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class BladesClient {
    private static final Map<Player, BladesView> VIEWS = new WeakHashMap<>();
    /** The field of view that hands are always drawn with. */
    private static final double HAND_FOV = 70.0D;

    /** The player at this computer. */
    @Nullable
    private static BladesControl control;
    @Nullable
    private static Player controlled;
    private static int clicks;
    private static boolean holdsRight;
    private static double fov = HAND_FOV;
    /** While a player is drawn a second time, with their arms in the right place. */
    private static boolean drawing;
    /** Whether the game has got so far that it poses the model next. Before that others may ask for buffers as well. */
    private static boolean posing;

    private BladesClient() {
    }

    private static BladesView viewOf(Player player) {
        return VIEWS.computeIfAbsent(player, key -> new BladesView());
    }

    /** What the blades of the player at this computer are doing, or {@code null} if they do not hold them. */
    @Nullable
    static BladesControl control() {
        Player player = Minecraft.getInstance().player;
        return player != null && player == controlled && BladesOfChaos.isHeldBy(player) ? control : null;
    }

    // ---------------------------------------------------------------- what the server says

    public static void hear(Player player, BladesAction action) {
        viewOf(player).hear(player, action);
    }

    public static void hearCharge(Player player, float charge, boolean full) {
        viewOf(player).fight.showCharge(charge, full);
    }

    // ---------------------------------------------------------------- mouse and movement

    /** Takes the clicks with the left button before the game makes an ordinary blow of them. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START && mc.player != null && mc.screen == null && BladesOfChaos.isReadyIn(mc.player) && !mc.player.isSpectator()) {
            while (mc.options.keyAttack.consumeClick()) {
                clicks++;
            }
        }
        if (event.phase == TickEvent.Phase.START && mc.level != null && !mc.isPaused()) {
            VIEWS.forEach((player, view) -> view.drag(player));
        }
    }

    /** Holding the button would break the block in front of the player. */
    @SubscribeEvent
    public static void onAttackKey(InputEvent.InteractionKeyMappingTriggered event) {
        Player player = Minecraft.getInstance().player;
        if (event.isAttack() && player != null && BladesOfChaos.isReadyIn(player) && !player.isSpectator()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    private static BladesControl.Buttons buttons(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        boolean used = BladesOfChaos.wasUsed();
        int left = clicks;
        clicks = 0;
        if (mc.screen != null || !BladesOfChaos.isReadyIn(player) || player.isSpectator()) {
            holdsRight = false;
            return BladesControl.Buttons.NONE;
        }
        boolean down = mc.options.keyUse.isDown();
        boolean fresh = used && !holdsRight; // the game says so only if the click did not open a door, for example
        holdsRight = down && (holdsRight || used);
        return new BladesControl.Buttons(mc.options.keyAttack.isDown(), left, holdsRight || fresh, fresh, player.isShiftKeyDown());
    }

    private record Eyes(LocalPlayer player) implements BladesControl.Eyes {
        @Nullable
        @Override
        public BladesControl.Aim aim(double reach) {
            LivingEntity target = BladesTargets.aim(this.player, reach);
            if (target == null) {
                return null;
            }
            Vec3 way = target.position().subtract(this.player.position());
            float yaw = way.horizontalDistanceSqr() < 0.01D ? this.player.getYRot() : (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
            return new BladesControl.Aim(target.getId(), BladesTargets.farAway(this.player, target), BladesTargets.isHeavy(target), yaw);
        }

        @Override
        public Vec3 place() {
            return this.player.position();
        }

        @Override
        public float yaw() {
            return this.player.getYRot();
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (!player.level.isClientSide) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            if (player instanceof LocalPlayer own && own == Minecraft.getInstance().player) {
                tickOwn(own);
            } else if (VIEWS.containsKey(player) || BladesOfChaos.isHeldBy(player)) {
                viewOf(player).fight.tick();
            }
        } else {
            BladesView view = VIEWS.get(player);
            if (view != null && !view.tick(player)) {
                VIEWS.remove(player);
            }
        }
    }

    private static void tickOwn(LocalPlayer player) {
        BladesControl.Buttons buttons = buttons(player);
        if (!BladesOfChaos.isHeldBy(player)) {
            BladesView view = VIEWS.get(player);
            if (view != null) {
                view.fight.cancel();
                view.fight.tick(); // the waiting times go on
            }
            return;
        }
        BladesView view = viewOf(player);
        if (control == null || controlled != player || control.fight() != view.fight) {
            controlled = player;
            control = new BladesControl(view.fight, action -> {
                DRMessages.sendToServer(new BladesActionC2SPacket(action));
                view.begins(player, action);
            });
        }
        if (!BladesOfChaos.isReadyIn(player) || !player.isAlive()) {
            view.fight.cancel();
        }
        control.tick(buttons, new Eyes(player));
        BladesFlight.moveOwn(player, view.fight.act());
    }

    /** The attacks take part of the player's own movement away, and the ones that go to a certain place all of it. But only until the blow has landed. */
    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        BladesView view = VIEWS.get(event.getEntity());
        BladesFight.Act act = view == null ? null : view.fight.act();
        if (act == null || act.isFree() || event.getEntity().isPassenger()) {
            return;
        }
        float left = act.place() != null ? 0.0F : act.kind == BladesFight.Kind.WHEEL ? 0.4F : 0.6F;
        Input input = event.getInput();
        input.forwardImpulse *= left;
        input.leftImpulse *= left;
        input.jumping = false;
    }

    // ---------------------------------------------------------------- how others see a player

    /**
     * Minecraft has no way in between posing the model of a player and drawing it. But it asks for a buffer at exactly that moment, so the player is drawn with buffers that
     * finish the pose first. Everything on the player, such as their armor, follows by itself.
     */
    private record PosingBuffers(MultiBufferSource buffers, Runnable pose) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            this.pose.run();
            return this.buffers.getBuffer(type);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforePlayer(RenderPlayerEvent.Pre event) {
        if (drawing || !(event.getEntity() instanceof AbstractClientPlayer player) || !BladesOfChaos.isHeldBy(player) || player.isSpectator()) {
            return;
        }
        event.setCanceled(true); // it is drawn right here instead
        drawing = true;
        posing = false;
        BladesView view = viewOf(player);
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        PoseStack poseStack = event.getPoseStack();
        float partialTick = event.getPartialTick();
        boolean slim = "slim".equals(player.getModelName());
        boolean bothHands = BladesOfChaos.isReadyIn(player);
        boolean withShield = BladesOfChaos.isWithShield(player); // has to be asked before the hands are emptied
        PoseStack[] inModel = {null};
        NonNullList<ItemStack> items = player.getInventory().items;
        NonNullList<ItemStack> offhand = player.getInventory().offhand;
        int selected = player.getInventory().selected;
        ItemStack blades = items.get(selected);
        ItemStack other = offhand.get(0);
        try {
            // The blades are drawn by the view, and the second one is where the other item would be. Nobody else looks into the hands in the meantime.
            items.set(selected, ItemStack.EMPTY);
            if (bothHands && !withShield) {
                offhand.set(0, ItemStack.EMPTY); // the Guardian Shield lies on the forearm, everything else would be where the second blade is
            } else if (!bothHands && withShield && view.shieldWaits(partialTick) > 0.15D) {
                offhand.set(0, other.copy()); // a copy is not the shield that is being raised, so it stays folded until the second blade is out of its way
            }
            event.getRenderer().render(player, player.getYRot(), partialTick, poseStack, new PosingBuffers(event.getMultiBufferSource(), () -> {
                if (inModel[0] == null && posing) {
                    inModel[0] = new PoseStack();
                    inModel[0].last().pose().load(poseStack.last().pose());
                    inModel[0].last().normal().load(poseStack.last().normal());
                    view.pose(model, player, partialTick, slim);
                }
            }), event.getPackedLight());
        } finally {
            items.set(selected, blades);
            offhand.set(0, other);
            BladesView.restore(model);
            drawing = false;
        }
        if (inModel[0] == null) { // nothing of the player can be seen, but their weapon can
            return;
        }
        PoseStack feet = inModel[0]; // from the model, which stands on its head, to somebody who looks along +z
        feet.translate(0.0D, 1.501D, 0.0D);
        feet.scale(1.0F / 0.9375F, 1.0F / 0.9375F, 1.0F / 0.9375F);
        feet.mulPose(Vector3f.XP.rotationDegrees(180.0F));
        boolean inMenu = Minecraft.getInstance().screen != null && partialTick == 1.0F && event.getPackedLight() == LightTexture.FULL_BRIGHT;
        view.drawBlades(feet, event.getMultiBufferSource(), player, partialTick, event.getPackedLight(), slim, !inMenu);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeModel(RenderLivingEvent.Pre<?, ?> event) {
        posing = drawing;
    }

    /** Everything that is in the world and not on somebody: the fire behind the blades, and one's own blade on its chain. */
    static void renderInWorld(BladesFire.View view, MultiBufferSource buffers, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        for (Player player : mc.level == null ? List.<Player>of() : mc.level.players()) {
            BladesView blades = VIEWS.get(player);
            if (blades == null) {
                continue;
            }
            boolean own = view.isThrough(player);
            blades.drawPaths(view, buffers.getBuffer(FireRenderType.FIRE), own);
            if (own && player instanceof AbstractClientPlayer me && BladesOfChaos.isReadyIn(player)) {
                blades.drawOwnInWorld(view, buffers, me, partialTick, Math.tan(Math.toRadians(fov / 2.0D)) / Math.tan(Math.toRadians(HAND_FOV / 2.0D)));
            }
        }
    }

    // ---------------------------------------------------------------- one's own eyes

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFieldOfView(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov()) {
            fov = event.getFOV();
        }
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !BladesOfChaos.isHeldBy(player)) {
            return;
        }
        BladesView view = viewOf(player);
        PoseStack poseStack = event.getPoseStack();
        if (event.getHand() == InteractionHand.OFF_HAND && !BladesOfChaos.isReadyIn(player)) {
            poseStack.translate(0.0D, -1.2D * view.shieldWaits(event.getPartialTick()), 0.0D); // the game draws the raised shield itself
            return;
        }
        event.setCanceled(true);
        if (event.getHand() == InteractionHand.MAIN_HAND && !player.isScoping()) {
            poseStack.pushPose();
            poseStack.translate(0.0D, -0.6D * view.comingUp(event.getPartialTick()), 0.0D);
            view.drawOwn(poseStack, event.getMultiBufferSource(), player, event.getPartialTick(), event.getPackedLight());
            poseStack.popPose();
        }
    }
}
