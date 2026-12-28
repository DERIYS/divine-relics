package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.CameraShake;
import com.deriys.divinerelics.entities.client.Lying;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.PosedPlayer;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import com.deriys.divinerelics.entities.client.runic.RunicClient;
import com.deriys.divinerelics.entities.client.spear.SpearClient;
import com.deriys.divinerelics.entities.client.spear.SpearHold;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.items.Motosignir;
import com.deriys.divinerelics.motosignir.SoundWave;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** Motosignir on a client: who strikes it, from outside and through the own eyes, and who is stunned by it. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class MotosignirClient {
    /** Where the prongs meet the forearm: to the left, up and ahead of a player's feet. */
    private static final Vec3 STRUCK = new Vec3(0.231D, 1.300D, 0.696D);
    /** So much lower that is while a player sneaks. */
    private static final double LOWER_WHILE_SNEAKING = 0.37D;
    private static final double FLASH = 3.4D;
    private static final double OWN_SPARKS = 0.55D;
    /** In the own view the fork bounces off so quickly that a longer light would hang in the air alone. */
    private static final double OWN_FLASH = 1.7D;
    /** How much the own view jolts at the hit, see {@link CameraShake}. */
    private static final float JOLT = 0.35F;
    /** How far down the game takes something in the own view while it changes to it, and how far it has to go to be out of the picture. */
    private static final double LOWERED = 0.6D;
    private static final double SINKS = 1.2D;

    private static final Map<Player, Strike> STRIKES = new WeakHashMap<>();
    /** The sparks of the own strike, in front of the own eyes. */
    private static Sparks ownSparks = new Sparks(OWN_SPARKS, OWN_FLASH);
    /** How far the game had lowered the fork before it was struck. */
    private static double lowered;
    /** How far what is in the main hand has been pushed down in this picture. */
    private static double pushedDown;

    private MotosignirClient() {
    }

    @Nullable
    private static Strike strikeOf(@Nullable LivingEntity entity) {
        Strike strike = entity instanceof Player player ? STRIKES.get(player) : null;
        return strike != null && strike.isOf((Player) entity) ? strike : null;
    }

    private static Strike begin(Player player, InteractionHand hand) {
        Strike strike = new Strike(player, hand);
        STRIKES.remove(player); // the old one may belong to somebody who only looks like this player
        STRIKES.put(player, strike);
        if (player == Minecraft.getInstance().player) {
            ownSparks = new Sparks(OWN_SPARKS, OWN_FLASH);
        }
        return strike;
    }

    // ---------------------------------------------------------------- what happens

    /** The player at this computer strikes the fork, before the server knows about it. */
    public static void strikes(Player player, InteractionHand hand) {
        Strike strike = strikeOf(player);
        boolean waits = strike != null && strike.waitsForAnswer() && strike.isMoving(1.0F); // the button is held, and the server does not know about the first click yet
        if (player == Minecraft.getInstance().player && !waits) {
            begin(player, hand);
        }
    }

    /** The server says that somebody strikes the fork. */
    public static void hear(Player player, InteractionHand hand, float radius, int cooldown) {
        Strike strike = strikeOf(player);
        (strike != null && strike.waitsForAnswer() ? strike : begin(player, hand)).answer(radius, cooldown);
    }

    public static void hearStun(LivingEntity stunned, int ticks) {
        Stunned.start(stunned, ticks);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !Minecraft.getInstance().isPaused()) {
            Stunned.tick();
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        Strike strike = event.phase == TickEvent.Phase.END && player.level.isClientSide ? strikeOf(player) : null;
        if (strike == null) {
            return;
        }
        strike.tick();
        if (strike.lands() && player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson() && player.isAlive() && holdsIt(player, strike) && isOwnViewFree(player)) {
            CameraShake.start(player.getEyePosition(), JOLT);
        }
        if (player.isAlive() && strike.releases()) {
            RingingShell.start(player.position(), strike.radius());
            if (holdsIt(player, strike) && !player.isInvisible()) {
                spark(player, strike);
            }
        }
        if (strike.isForgotten() || !player.isAlive()) {
            STRIKES.remove(player);
        }
    }

    /** Sparks where everybody else sees the prongs meet the arm. */
    private static void spark(Player player, Strike strike) {
        Vec3 struck = Lying.of(player, 1.0F).place(ForkPose.mirrored(STRUCK, arm(player, strike.hand) == HumanoidArm.LEFT));
        Vec3 place = player.position().add(Turn.y(-player.yBodyRot).apply(struck)).subtract(0.0D, player.isCrouching() ? LOWER_WHILE_SNEAKING : 0.0D, 0.0D);
        if (RunicEffects.isNear(place)) {
            Sparks sparks = new Sparks(1.0D, FLASH);
            RunicEffects.light(Sparks.LIFE, 1.0D, (canvas, age, part) -> {
                if (!canvas.view.isThrough(player)) {
                    sparks.draw(GoldBrush.of(canvas), place, age);
                }
            });
        }
    }

    // ---------------------------------------------------------------- what is true right now

    /** What a fork looks like that this one holds, or nobody. */
    static ForkGlow glowOf(@Nullable LivingEntity holder) {
        Strike strike = strikeOf(holder);
        return strike == null ? ForkGlow.READY : strike.glow(Minecraft.getInstance().getFrameTime());
    }

    private static boolean isFork(ItemStack stack) {
        return stack.getItem() instanceof Motosignir;
    }

    private static boolean holdsIt(Player player, Strike strike) {
        return isFork(player.getItemInHand(strike.hand));
    }

    private static HumanoidArm arm(Player player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    private static boolean isSlim(AbstractClientPlayer player) {
        return "slim".equals(player.getModelName());
    }

    // ---------------------------------------------------------------- how everybody else sees it

    /** Whether the strike has this player's body right now, so that the spear in their other hand may not pose it. */
    public static boolean isPosing(Player player, float partialTick) {
        Strike strike = strikeOf(player);
        return strike != null && strike.isMoving(partialTick) && holdsIt(player, strike);
    }

    /** Before the {@link com.deriys.divinerelics.entities.client.render.HammerFlightView}, which relies on the player being drawn once it has been asked. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforePlayer(RenderPlayerEvent.Pre event) {
        if (PosedPlayer.isDrawing() || !(event.getEntity() instanceof AbstractClientPlayer player) || player.isSpectator() || player.isInvisible() || RunicClient.isPosing(player) || SpearClient.isDragged(player)
                || !isPosing(player, event.getPartialTick())) {
            return;
        }
        Strike strike = strikeOf(player);
        float partialTick = event.getPartialTick();
        boolean isInMainHand = strike.hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = arm(player, strike.hand);
        ItemStack fork = player.getItemInHand(strike.hand);
        ItemStack mainHand = player.getMainHandItem();
        ItemTransform inHand = WeaponGrip.model(fork, player).getTransforms().getTransform(arm == HumanoidArm.LEFT ? TransformType.THIRD_PERSON_LEFT_HAND : TransformType.THIRD_PERSON_RIGHT_HAND);
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        ItemTransform inMainHand = WeaponGrip.model(mainHand, player).getTransforms().getTransform(leftHanded ? TransformType.THIRD_PERSON_LEFT_HAND : TransformType.THIRD_PERSON_RIGHT_HAND);
        WeaponGrip[] grip = {null};
        PoseStack[] main = {null};
        WeaponGrip[] spear = {null};
        // On top of what the spear in the other hand does meanwhile.
        PoseStack feet = SpearClient.draw(event, player, isInMainHand ? player.getOffhandItem() : ItemStack.EMPTY, 0.0D, (model, hold) -> {
            grip[0] = new ForkPose(arm, isSlim(player), inHand).add(model, strike.age(partialTick));
            main[0] = WeaponGrip.handOf(model, player.getMainArm());
            spear[0] = hold == SpearHold.AS_THE_GAME ? null : hold.of(WeaponGrip.ofGame(WeaponGrip.handOf(model, player.getMainArm()), inMainHand, leftHanded, SpearHold.GRIP));
        });
        if (feet == null) {
            return;
        }
        MultiBufferSource buffers = event.getMultiBufferSource();
        if (spear[0] != null) {
            spear[0].draw(feet, buffers, mainHand, WeaponGrip.model(mainHand, player), SpearHold.GRIP, event.getPackedLight());
        } else if (!isInMainHand && !mainHand.isEmpty()) { // while the player was drawn, their main hand was empty
            feet.pushPose();
            feet.last().pose().multiply(main[0].last().pose());
            feet.last().normal().mul(main[0].last().normal());
            Minecraft.getInstance().getItemRenderer().renderStatic(player, mainHand, leftHanded ? TransformType.THIRD_PERSON_LEFT_HAND : TransformType.THIRD_PERSON_RIGHT_HAND, leftHanded, feet, buffers, player.level, event.getPackedLight(),
                    OverlayTexture.NO_OVERLAY, player.getId());
            feet.popPose();
        }
        grip[0].draw(feet, buffers, fork, WeaponGrip.model(fork, player), ForkPose.GRIP, event.getPackedLight());
    }

    // ---------------------------------------------------------------- through one's own eyes

    /** Whether the own strike can be seen, or something else has the own view. */
    private static boolean isOwnViewFree(Player player) {
        return !player.isScoping() && !RunicClient.isPosing(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        PoseStack poseStack = event.getPoseStack();
        boolean isMainHand = event.getHand() == InteractionHand.MAIN_HAND;
        if (!isMainHand && pushedDown != 0.0D) { // the game draws both hands one after the other from the same place
            poseStack.translate(0.0D, pushedDown, 0.0D);
        }
        pushedDown = 0.0D;
        Strike strike = strikeOf(player);
        if (strike == null || strike.age(event.getPartialTick()) >= OwnStrike.LENGTH || !isOwnViewFree(player)) {
            if (isFork(event.getItemStack())) {
                lowered = event.getEquipProgress();
            }
            return;
        }
        double ticks = strike.age(event.getPartialTick());
        if (event.getHand() != strike.hand) {
            double down = SINKS * OwnStrike.otherHandIsAway(ticks); // that hand has something else to do
            poseStack.translate(0.0D, -down, 0.0D);
            pushedDown = isMainHand ? down : 0.0D;
        } else if (isFork(event.getItemStack())) {
            event.setCanceled(true);
            poseStack.pushPose();
            poseStack.translate(0.0D, holdsIt(player, strike) ? 0.0D : -SINKS * event.getEquipProgress(), 0.0D);
            drawOwn(poseStack, event.getMultiBufferSource(), player, strike, event.getItemStack(), ticks, event.getPackedLight());
            poseStack.popPose();
        }
    }

    private static void drawOwn(PoseStack poseStack, MultiBufferSource buffers, LocalPlayer player, Strike strike, ItemStack fork, double ticks, int light) {
        boolean leftHanded = arm(player, strike.hand) == HumanoidArm.LEFT;
        Vec3 fist = OwnStrike.otherFist(ticks);
        if (OwnStrike.isInSight(fist)) {
            Vec3 arm = fist.subtract(PlayerPose.ownShoulder(false, fist.y)).normalize();
            Vec3 shoulder = fist.subtract(arm.scale(Motion.HAND * PlayerPose.OWN_ARM));
            PlayerPose.drawOwnArm(poseStack, buffers, player, inView(shoulder, leftHanded), inView(arm, leftHanded), leftHanded, isSlim(player), ItemStack.EMPTY, light);
        }
        BakedModel model = WeaponGrip.model(fork, player);
        PoseStack hand = new PoseStack();
        hand.translate(leftHanded ? -0.56D : 0.56D, -0.52D - LOWERED * lowered * (1.0D - Curves.smooth(ticks / 2.0D)), -0.72D);
        WeaponGrip rest = WeaponGrip.ofGame(hand, model.getTransforms().getTransform(leftHanded ? TransformType.FIRST_PERSON_LEFT_HAND : TransformType.FIRST_PERSON_RIGHT_HAND), leftHanded, ForkPose.GRIP);
        OwnStrike.fork(rest, ticks, leftHanded).draw(poseStack, buffers, fork, model, ForkPose.GRIP, light);
        double since = ticks - SoundWave.STRIKES;
        if (since >= 0.0D && since < Sparks.LIFE && !strike.waitsForAnswer()) {
            if (buffers instanceof MultiBufferSource.BufferSource source) {
                source.endBatch(); // the light belongs in front of the fork
            }
            GoldBrush brush = new GoldBrush(buffers, poseStack.last().pose(), Vec3.ZERO, new Vec3(-1.0D, 0.0D, 0.0D), new Vec3(0.0D, 1.0D, 0.0D), false);
            ownSparks.draw(brush, ForkPose.mirrored(OwnStrike.SPARKS, leftHanded), since);
        }
    }

    /** From one's own picture (to the right, up, ahead) to how the game sees it (to the right, up, towards the eyes). */
    private static Vec3 inView(Vec3 v, boolean leftHanded) {
        return new Vec3(leftHanded ? -v.x : v.x, v.y, -v.z);
    }

    // ---------------------------------------------------------------- whoever is stunned

    /** How far somebody trembles aside in this picture. The creatures that GeckoLib draws ask for it themselves, the game's own ones do not have to. */
    public static Vec3 trembles(LivingEntity entity, float partialTick) {
        return Stunned.trembles(entity, partialTick);
    }

    @SubscribeEvent
    public static void beforeCreature(RenderLivingEvent.Pre<?, ?> event) {
        Vec3 aside = trembles(event.getEntity(), event.getPartialTick());
        event.getPoseStack().translate(aside.x, aside.y, aside.z);
    }

    @SubscribeEvent
    public static void afterCreature(RenderLivingEvent.Post<?, ?> event) {
        Vec3 aside = trembles(event.getEntity(), event.getPartialTick());
        event.getPoseStack().translate(-aside.x, -aside.y, -aside.z);
    }
}
