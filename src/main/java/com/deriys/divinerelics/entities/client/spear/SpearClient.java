package com.deriys.divinerelics.entities.client.spear;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.Lying;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.PosedPlayer;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import com.deriys.divinerelics.entities.client.particle.SpearBlast;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.client.runic.RunicClient;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.DraupnirSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

/**
 * Hits with the Draupnir Spear and its blow on the ground, on a client. A hit follows the game's own swing, so it is always just as long, and everybody else sees it because they are
 * told about the swing anyway. The spear's runic attacks and its throwing pose go before both.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class SpearClient {
    /** From the player to the middle of the golden ring if there is no blow, in blocks. */
    private static final double RING_AHEAD = 0.7D;
    private static final double RING_HEIGHT = 0.08D;
    private static final float LOUD = 2.0F;
    /** So far a server tells players about a sound of this volume. Nobody farther away than this has to do anything for it. */
    private static final double HEARD = 16.0D * LOUD;
    /** How much of the look up and down the spear follows. The shoulder is below the eyes. */
    private static final float AIM = 0.85F;

    private static final Map<Player, Striking> STRIKES = new WeakHashMap<>();
    private static final OwnSpear OWN = new OwnSpear();
    /** What we drew in the last picture of the own view, if anything. The game may have forgotten it already. */
    private static ItemStack lastDrawn = ItemStack.EMPTY;

    /** The blow of this very player. Entities count as equal if they have the same number, and after dying or in another world that is a new one. */
    private record Striking(WeakReference<Player> player, SpearStrike strike) {
    }

    private SpearClient() {
    }

    // ---------------------------------------------------------------- the blow on the ground

    /** A player strikes the ground to make the thrown spears explode. With the spear in the other hand there is no blow, only what can be seen and heard of it. */
    public static void strikes(Player player) {
        STRIKES.remove(player);
        if (isSpear(player.getMainHandItem())) {
            STRIKES.put(player, new Striking(new WeakReference<>(player), new SpearStrike()));
        } else {
            showLanding(player, Vec3.directionFromRotation(0.0F, player.getYRot()).scale(RING_AHEAD));
        }
    }

    @Nullable
    private static SpearStrike strikeOf(Player player) {
        Striking striking = STRIKES.get(player);
        return striking == null || striking.player.get() != player ? null : striking.strike;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        SpearStrike strike = event.phase == TickEvent.Phase.END && player.level.isClientSide ? strikeOf(player) : null;
        if (strike == null) {
            return;
        }
        if (strike.isOnItsWay() && !player.isPassenger()) {
            player.yBodyRot = Mth.rotLerp(0.5F, player.yBodyRot, player.getYHeadRot());
        }
        if (strike.tick(player.swinging && player.swingTime == 0 && isSwinging(player))) {
            showLanding(player, SpearStrike.spot(player.yBodyRot, player.getMainArm() == HumanoidArm.LEFT));
        }
        if (strike.isOver()) {
            STRIKES.remove(player);
        }
    }

    /** Everything that can be seen and heard when the spear hits the ground, {@code spot} away from the player's feet. */
    private static void showLanding(Player player, Vec3 spot) {
        Vec3 place = player.position().add(spot).add(0.0D, RING_HEIGHT, 0.0D);
        SpearBlast.strike((ClientLevel) player.level, place);
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().closerThan(place, HEARD)) {
            player.level.playLocalSound(place.x, place.y, place.z, DRSounds.DRAUPNIR_SPEAR_EXPLOSION_HIT.get(), SoundSource.PLAYERS, LOUD, DraupnirSpear.getRandomPitch(), false);
        }
    }

    // ---------------------------------------------------------------- what happens right now

    private static boolean isSpear(ItemStack stack) {
        return stack.getItem() instanceof DraupnirSpear;
    }

    /** Whether the spear is about to be thrown, or its owner whirls about with it. Then the game has a pose of its own. */
    private static boolean isBusy(Player player) {
        return player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND || player.isAutoSpinAttack();
    }

    /** Whether Mjölnir drags this player along. Their body hangs stretched out behind it then, and with a movement of another weapon it would fold up. */
    public static boolean isDragged(Player player) {
        HammerFlight flight = HammerFlight.of(player);
        return flight != null && flight.isPowered();
    }

    /** Whether the main hand swings, or did so a moment ago. */
    private static boolean isSwinging(Player player) {
        return player.swingingArm != InteractionHand.OFF_HAND && (player.swinging || player.attackAnim > 0.0F || player.oAttackAnim > 0.0F);
    }

    /** What the spear does right now. */
    private static List<SpearStrike.Part> partsOf(Player player, float partialTick) {
        return isBusy(player) ? List.of() : SpearStrike.partsOf(strikeOf(player), isSwinging(player) ? player.getAttackAnim(partialTick) : 0.0D, partialTick);
    }

    // ---------------------------------------------------------------- how everybody else sees it

    /**
     * Like {@link PosedPlayer#draw}, but with the hits and blows of the spear instead of the game's own swing. What {@code pose} does comes on top of them.
     *
     * @param pose is also told how the spear lies in the hand. With any other weapon that is as the game holds it
     */
    @Nullable
    public static PoseStack draw(RenderPlayerEvent.Pre event, AbstractClientPlayer player, ItemStack other, double share, BiConsumer<PlayerModel<AbstractClientPlayer>, SpearHold> pose) {
        if (!isSpear(player.getMainHandItem())) {
            return PosedPlayer.draw(event, player, other, true, share, model -> pose.accept(model, SpearHold.AS_THE_GAME));
        }
        float partialTick = event.getPartialTick();
        List<SpearStrike.Part> parts = partsOf(player, partialTick);
        ItemTransform inHand = inHand(player); // meanwhile the hand is empty
        float swing = player.attackAnim;
        float oldSwing = player.oAttackAnim;
        if (!parts.isEmpty() && isSwinging(player)) {
            player.attackAnim = player.oAttackAnim = 0.0F; // nothing of the game's own swing
        }
        try {
            return PosedPlayer.draw(event, player, other, true, share, model -> pose.accept(model, moved(model, player, inHand, parts, partialTick)));
        } finally {
            player.attackAnim = swing;
            player.oAttackAnim = oldSwing;
        }
    }

    private static SpearHold moved(PlayerModel<?> model, AbstractClientPlayer player, ItemTransform inHand, List<SpearStrike.Part> parts, float partialTick) {
        SpearHold hold = SpearHold.AS_THE_GAME;
        for (SpearStrike.Part part : parts) {
            hold = poseOf(model, player, inHand, part.move(), partialTick).add(model, hold, part.move(), part.time(), part.weight());
        }
        if (!parts.isEmpty()) {
            PlayerPose.dress(model);
        }
        return hold;
    }

    private static SpearPose poseOf(PlayerModel<?> model, AbstractClientPlayer player, ItemTransform inHand, SpearMove move, float partialTick) {
        Turn lies = Lying.of(player, partialTick).turn();
        Turn aside = Turn.y(-model.head.yRot * Mth.RAD_TO_DEG);
        Turn look = move == SpearMove.THRUST ? aside.times(Turn.x(player.getViewXRot(partialTick) * AIM)) : aside;
        boolean isUpright = lies == Turn.NONE;
        return new SpearPose(player.getMainArm(), "slim".equals(player.getModelName()), inHand, lies.reversed().times(look),
                isUpright ? OptionalDouble.of(player.isCrouching() ? PlayerPose.SNEAKING_OFFSET : 0.0D) : OptionalDouble.empty());
    }

    private static ItemTransform inHand(Player player) {
        BakedModel model = WeaponGrip.model(player.getMainHandItem(), player);
        return model.getTransforms().getTransform(player.getMainArm() == HumanoidArm.LEFT ? TransformType.THIRD_PERSON_LEFT_HAND : TransformType.THIRD_PERSON_RIGHT_HAND);
    }

    /**
     * Before the {@link com.deriys.divinerelics.entities.client.render.HammerFlightView}, which relies on the player being drawn once it has been asked. The runic attacks come here by
     * themselves. Of somebody invisible there is no body to pose, so their spear swings as the game wants it.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforePlayer(RenderPlayerEvent.Pre event) {
        if (PosedPlayer.isDrawing() || !(event.getEntity() instanceof AbstractClientPlayer player) || player.isSpectator() || player.isInvisible()
                || RunicClient.isPosing(player) || MotosignirClient.isPosing(player, event.getPartialTick()) || isDragged(player) || !isSpear(player.getMainHandItem()) || partsOf(player, event.getPartialTick()).isEmpty()) {
            return;
        }
        ItemTransform inHand = inHand(player);
        WeaponGrip[] grip = {null};
        PoseStack feet = draw(event, player, player.getOffhandItem(), 0.0D, (model, hold) -> grip[0] = hold.of(SpearPose.gameGrip(model, player.getMainArm(), inHand)));
        if (feet != null) {
            ItemStack spear = player.getMainHandItem();
            grip[0].draw(feet, event.getMultiBufferSource(), spear, WeaponGrip.model(spear, player), SpearPose.GRIP, event.getPackedLight());
        }
    }

    // ---------------------------------------------------------------- through one's own eyes

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        float partialTick = event.getPartialTick();
        double now = player.tickCount + (double) partialTick;
        if (!OWN.isInTheLastPicture(now) || isBusy(player) || player.isScoping()) {
            leaveToTheGame(now, event.getEquipProgress());
        }
        boolean isShown = isSpear(event.getItemStack());
        ItemStack spear = isShown ? event.getItemStack() : lastDrawn;
        if (spear.isEmpty() || isBusy(player) || player.isScoping()) {
            return;
        }
        List<SpearStrike.Part> parts = partsOf(player, partialTick);
        boolean isHeld = isShown && isSpear(player.getMainHandItem());
        OWN.follow(now, event.getEquipProgress(), isHeld, isOnItsWayOut(player, partialTick));
        if (OWN.isPutAway() || parts.isEmpty() && (isHeld ? OWN.isWhereTheGameHasIt() : lastDrawn.isEmpty())) {
            leaveToTheGame(now, event.getEquipProgress());
            return;
        }
        lastDrawn = spear;
        event.setCanceled(isShown); // something else already comes up while the spear still sinks
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        BakedModel model = WeaponGrip.model(spear, player);
        PoseStack hand = new PoseStack();
        hand.translate(leftHanded ? -0.56D : 0.56D, -0.52D - OwnSpear.LOWERED * OWN.low(), -0.72D);
        WeaponGrip rest = WeaponGrip.ofGame(hand, model.getTransforms().getTransform(leftHanded ? TransformType.FIRST_PERSON_LEFT_HAND : TransformType.FIRST_PERSON_RIGHT_HAND), leftHanded, SpearPose.GRIP);
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(0.0D, -OwnSpear.SINKS * OWN.putAway(), 0.0D);
        inOwnView(rest, parts, OwnSpear.LOWERED * OWN.low(), leftHanded).draw(poseStack, event.getMultiBufferSource(), spear, model, SpearPose.GRIP, event.getPackedLight());
        poseStack.popPose();
    }

    private static void leaveToTheGame(double now, double low) {
        lastDrawn = ItemStack.EMPTY;
        OWN.let(now, low);
    }

    /** Whether a hit or a blow has not landed yet, so that nothing may pull the spear down. */
    private static boolean isOnItsWayOut(Player player, float partialTick) {
        SpearStrike strike = strikeOf(player);
        return strike != null && strike.isOnItsWay() || isSwinging(player) && player.getAttackAnim(partialTick) < 0.5F;
    }

    private static WeaponGrip inOwnView(WeaponGrip rest, List<SpearStrike.Part> parts, double lowered, boolean leftHanded) {
        WeaponGrip grip = rest;
        for (SpearStrike.Part part : parts) {
            grip = SpearPose.inOwnView(rest, grip, part.move(), part.time(), part.weight(), lowered, leftHanded);
        }
        return grip;
    }

    /** Where a runic attack begins and ends in the player's own view: {@code rest}, unless the spear is in the middle of a hit or a blow or has not come up again after one. */
    public static WeaponGrip inOwnView(Player player, WeaponGrip rest, float partialTick) {
        if (!isSpear(player.getMainHandItem())) {
            return rest;
        }
        lastDrawn = ItemStack.EMPTY;
        OWN.follow(player.tickCount + (double) partialTick, 0.0D, true, false);
        double lowered = OwnSpear.LOWERED * OWN.low();
        WeaponGrip low = WeaponGrip.of(rest.place().subtract(0.0D, lowered, 0.0D), rest.turn(), rest.size());
        return inOwnView(low, partsOf(player, partialTick), lowered, player.getMainArm() == HumanoidArm.LEFT);
    }
}
