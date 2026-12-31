package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.RunicActionC2SPacket;
import com.deriys.divinerelics.core.networking.packets.RunicChoiceC2SPacket;
import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.PosedPlayer;
import com.deriys.divinerelics.entities.client.blades.BladesClient;
import com.deriys.divinerelics.entities.client.ice.FrozenViews;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.entities.client.spear.SpearClient;
import com.deriys.divinerelics.init.DRKeyBindings;
import com.deriys.divinerelics.items.BladesOfChaos;
import com.deriys.divinerelics.runic.RunicAct;
import com.deriys.divinerelics.runic.RunicAction;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicControl;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicMovement;
import com.deriys.divinerelics.runic.RunicServer;
import com.deriys.divinerelics.runic.Runes;
import com.deriys.divinerelics.sound.RelicSound;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** The runic attacks on a client: it reads the keys of its own player, follows what the others do, and hooks both into the game's drawing. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class RunicClient {
    private static final Map<Player, RunicView> VIEWS = new WeakHashMap<>();
    /** What can still come of an attack when the player is free again, or has begun the next one. */
    private static final Map<RunicEvent.Kind, RunicAttack> COMES_LATER = Map.of(RunicEvent.Kind.SPEAR_FALLS, RunicAttack.ARTILLERY_OF_THE_ANCIENTS,
            RunicEvent.Kind.STONE_FALLS, RunicAttack.METEORIC_SLAM, RunicEvent.Kind.FLARE_BITES, RunicAttack.HELIOS_FLARE, RunicEvent.Kind.FLARE_BURSTS, RunicAttack.HELIOS_FLARE,
            RunicEvent.Kind.RIFT_HITS, RunicAttack.RIFT_OF_THRUDHEIM, RunicEvent.Kind.CLAP_ECHOES, RunicAttack.THUNDERCLAP, RunicEvent.Kind.SPIKE_BURSTS, RunicAttack.IVALDIS_ANVIL);

    /** The player at this computer. */
    @Nullable
    private static RunicControl control;
    @Nullable
    private static Player controlled;
    /** Whether these keys have been clicked since the last tick. */
    private static boolean lightClicked;
    private static boolean heavyClicked;
    /** The player at this computer if somebody has frozen them solid, and until when, on their own clock. */
    @Nullable
    private static Player frozen;
    private static int frozenUntil;

    private RunicClient() {
    }

    private static RunicView viewOf(Player player) {
        return VIEWS.computeIfAbsent(player, key -> new RunicView());
    }

    /** What the runes of the player at this computer are doing, or {@code null} if their weapon has none. */
    @Nullable
    static RunicControl control() {
        Player player = Minecraft.getInstance().player;
        return player != null && player == controlled && RunicAttack.Weapon.of(player.getMainHandItem()) != null ? control : null;
    }

    /** The player leaves this world: nothing here may hold on to them, or all of it would stay in the memory. */
    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            control = null;
            controlled = null;
            frozen = null;
        }
    }

    // ---------------------------------------------------------------- what the server says

    public static void hear(Player player, RunicAction action) {
        RunicView view = viewOf(player);
        view.fight.follow(action, player.getYRot());
        begins(player, view, action);
    }

    /** The server knows for how long the attacks of the player at this computer have to rest. */
    public static void hearRest(Player player, int[] rests) {
        RunicView view = viewOf(player);
        VIEWS.remove(player); // after dying or in another world this may be a new one, who only looks like the old one
        VIEWS.put(player, view);
        view.fight.rest(rests);
    }

    public static void hear(Player player, RunicEvent event) {
        if (event.kind() == RunicEvent.Kind.FROZEN && Minecraft.getInstance().player != null && event.target() == Minecraft.getInstance().player.getId()) {
            frozen = Minecraft.getInstance().player;
            frozenUntil = frozen.tickCount + event.number();
        }
        RunicView view = viewOf(player);
        RunicAct act = view.fight.act();
        if (event.kind() == RunicEvent.Kind.LUNGE_HITS && act != null && act.attack() == RunicAttack.HULDRA_CHARGE) {
            act.lands();
        }
        if (RunicEffects.isNear(event.place())) {
            RunicEffects.quietly(isRecorded(view, event.kind()), () -> AttackEffects.of(event.kind()).hear(player, event));
        }
    }

    /** Whether there is a recording of the whole attack. */
    private static boolean isRecorded(@Nullable RunicAct act) {
        return act != null && Recordings.has(RelicSound.of(act.attack()).get());
    }

    /** Whether something the server tells of is in the recording of the attack it comes from. Only the spikes of ice stay behind, and nobody knows when somebody runs into one. */
    static boolean isRecorded(RunicView view, RunicEvent.Kind kind) {
        RunicAct now = view.fight.act();
        RunicAttack from = COMES_LATER.get(kind);
        if (from == null || now != null && now.attack() == from) {
            return isRecorded(now);
        }
        return kind != RunicEvent.Kind.SPIKE_BURSTS && isRecorded(view.done(from));
    }

    private static void begins(Player player, RunicView view, RunicAction action) {
        if (action.type() == RunicAction.Type.BEGIN && BladesOfChaos.isHeldBy(player)) {
            BladesClient.perform(player, view.fight.act());
        }
    }

    // ---------------------------------------------------------------- keys and movement

    /** Whether the player at this computer holds the key of the runes and has a weapon for it. */
    private static boolean isCalling(Player player) {
        return DRKeyBindings.RUNIC_ATTACK_KEY.isDown() && RunicAttack.Weapon.of(player.getMainHandItem()) != null && !player.isSpectator();
    }

    /** Whether somebody else's frost holds the player at this computer. */
    private static boolean isFrozen(Player player) {
        return player == frozen && player.tickCount < frozenUntil && player.isAlive();
    }

    private static boolean isBusy(Player player) {
        RunicView view = VIEWS.get(player);
        return view != null && view.fight.isBusy();
    }

    /** Takes the clicks before anybody else does something with them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.START || mc.player == null || mc.screen != null) {
            return;
        }
        boolean calling = isCalling(mc.player);
        if (calling || isBusy(mc.player)) {
            while (mc.options.keyAttack.consumeClick()) {
                lightClicked |= calling;
            }
            while (mc.options.keyUse.consumeClick()) {
                heavyClicked |= calling;
            }
        }
    }

    /** No ordinary blow and no use of the weapon in between, also not while a button is held. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouse(InputEvent.InteractionKeyMappingTriggered event) {
        Player player = Minecraft.getInstance().player;
        if (player != null && (event.isAttack() || event.isUseItem()) && (isCalling(player) || isBusy(player))) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** With the key held, the mouse wheel changes the light attack, and the heavy one while sneaking. */
    @SubscribeEvent
    public static void onWheel(InputEvent.MouseScrollingEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().screen != null || !isCalling(player)) {
            return;
        }
        event.setCanceled(true);
        RunicAttack next = Runes.after(player.getMainHandItem(), player.isShiftKeyDown());
        if (next != null && !isBusy(player) && event.getScrollDelta() != 0.0D) {
            Runes.put(player.getMainHandItem(), next);
            DRMessages.sendToServer(new RunicChoiceC2SPacket(next));
            player.displayClientMessage(next.title(), true);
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
            } else if (VIEWS.containsKey(player)) {
                RunicView view = VIEWS.get(player);
                stopWithout(player, view);
                view.fight.tick(player.getYRot());
            }
            return;
        }
        RunicView view = VIEWS.get(player);
        if (view == null) {
            return;
        }
        RunicAct act = view.fight.act();
        boolean remembers = view.tick(player);
        if (act != null && act.time() > act.before()) {
            RunicEffects.quietly(isRecorded(act), () -> AttackEffects.of(act.attack().weapon).tick(new Performer(player, act, view), act.attack(), (int) act.time()));
        }
        if (!remembers && player != controlled) {
            VIEWS.remove(player);
        }
    }

    private static void stopWithout(Player player, RunicView view) {
        RunicAct act = view.fight.act();
        if (act != null && (RunicAttack.Weapon.of(player.getMainHandItem()) != act.attack().weapon || !player.isAlive())) {
            view.fight.cancel();
        }
    }

    private static void tickOwn(LocalPlayer player) {
        boolean lightNow = lightClicked;
        boolean heavyNow = heavyClicked;
        lightClicked = false;
        heavyClicked = false;
        RunicView view = viewOf(player);
        if (control == null || controlled != player || control.fight() != view.fight) {
            controlled = player;
            control = new RunicControl(view.fight, action -> {
                DRMessages.sendToServer(new RunicActionC2SPacket(action));
                begins(player, view, action);
            });
        }
        stopWithout(player, view);
        Minecraft mc = Minecraft.getInstance();
        ItemStack weapon = player.getMainHandItem();
        BladesFight blades = BladesOfChaos.isHeldBy(player) ? BladesClient.fightOf(player) : null;
        boolean ready = RunicServer.canUse(player) && !isFrozen(player) && !FrozenViews.holdsLegs(player) && mc.screen == null && (blades == null || blades.isReadyForRunes(0));
        control.tick(new RunicControl.Buttons(lightNow, heavyNow, mc.options.keyAttack.isDown()), Runes.in(weapon, false), Runes.in(weapon, true), ready, player.getYRot());
        if (!FrozenViews.holdsLegs(player)) {
            RunicMovement.moveOwn(player, view.fight.act());
        }
    }

    /** The attacks take part of the player's own movement away, but only until their work is done. */
    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (isFrozen(event.getEntity())) {
            Zapped.ZappedKeys.letGo(event.getInput());
            return;
        }
        RunicView view = VIEWS.get(event.getEntity());
        RunicAct act = view == null ? null : view.fight.act();
        if (act == null || !act.holdsFeet() || event.getEntity().isPassenger()) {
            return;
        }
        Input input = event.getInput();
        float slow = (float) act.attack().slow(act.time());
        input.forwardImpulse *= slow;
        input.leftImpulse *= slow;
        input.jumping = false;
        event.getEntity().setSprinting(false);
    }

    /** No shield, no throwing and no eating in the middle of an attack. */
    @SubscribeEvent
    public static void onUse(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity().level.isClientSide && event.getEntity() instanceof Player player && isBusy(player)) {
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- how it looks

    /** Whether a runic attack has this player's body right now, so that nobody else may pose it. */
    public static boolean isPosing(Player player) {
        RunicView view = VIEWS.get(player);
        return view != null && view.isPosing();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforePlayer(RenderPlayerEvent.Pre event) {
        if (event.isCanceled() || PosedPlayer.isDrawing() || !(event.getEntity() instanceof AbstractClientPlayer player) || player.isSpectator()) {
            return;
        }
        RunicView view = VIEWS.get(player);
        if (view == null || !view.isPosing()) {
            return;
        }
        float partialTick = event.getPartialTick();
        boolean slim = PlayerPose.isSlim(player);
        ItemStack other = view.share(partialTick) > 0.5D ? ItemStack.EMPTY : player.getOffhandItem(); // that hand has something else to do
        PoseStack feet = SpearClient.draw(event, player, other, view.share(partialTick), (model, hold) -> view.pose(model, hold, player, partialTick, slim));
        if (feet != null) {
            view.drawWeapon(feet, event.getMultiBufferSource(), player, partialTick, event.getPackedLight());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        RunicView view = player == null ? null : VIEWS.get(player);
        if (view == null || !view.isPosing() || player.isScoping()) {
            return;
        }
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            event.setCanceled(true);
            view.drawOwn(event.getPoseStack(), event.getMultiBufferSource(), player, event.getPartialTick(), event.getPackedLight());
        } else if (view.share(event.getPartialTick()) > 0.3D) {
            event.setCanceled(true);
        }
    }

    /** Everything that is fixed to a weapon but belongs into the world: trails, beams, light. */
    static void renderInWorld(Canvas canvas) {
        for (Player player : canvas.level.players()) {
            RunicView view = VIEWS.get(player);
            RunicAct act = view == null ? null : view.act();
            if (act == null) {
                continue;
            }
            if (canvas.isSolid() && view.isPosing()) {
                view.drawPath(canvas, player);
            }
            Performer performer = new Performer(player, act, view);
            AttackEffects.of(act.attack().weapon).draw(performer, act.attack(), canvas, performer.tick(canvas.partialTick));
        }
    }
}
