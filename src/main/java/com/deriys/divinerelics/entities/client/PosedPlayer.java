package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.NonNullList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Draws a player in a pose of our own. Minecraft has no way in between posing the model of a player and drawing it. But it asks for a buffer at exactly that moment, so the
 * player is drawn with buffers that finish the pose first. Everything on the player, such as their armor, follows by itself.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class PosedPlayer {
    /** While a player is drawn a second time, with their arms in the right place. */
    private static boolean drawing;
    /** Whether the game has got so far that it poses the model next. Before that others may ask for buffers as well. */
    private static boolean posing;
    /** How the game holds the arms with what is really in the hands, if that is wanted: first the main hand. */
    @Nullable
    private static ArmPose[] arms;

    private PosedPlayer() {
    }

    private record PosingBuffers(MultiBufferSource buffers, Runnable pose) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            this.pose.run();
            return this.buffers.getBuffer(type);
        }
    }

    public static boolean isDrawing() {
        return drawing;
    }

    /**
     * Draws the player here and now instead of where the game would have done it. What is in the main hand is left out.
     *
     * @param other   what is in the other hand meanwhile
     * @param holding whether the game shall hold the arms as if nothing was missing in the hands. Needed when its own pose follows without a break
     * @param share   how much of the pose is ours. The game lowers somebody who sneaks, and our own feet would be in the ground then
     * @param pose    poses the model, right after the game has done it in its own way
     * @return from where on something can be drawn that the player holds: at their feet, looking along +z. {@code null} if nothing of the player can be seen
     */
    @Nullable
    public static PoseStack draw(RenderPlayerEvent.Pre event, AbstractClientPlayer player, ItemStack other, boolean holding, double share, Consumer<PlayerModel<AbstractClientPlayer>> pose) {
        return draw(event, player, ItemStack.EMPTY, other, holding, share, pose);
    }

    /** The same for somebody whose hands hold what they always do, so that the game draws it by itself. Our pose only adds to its own one. */
    public static void drawHolding(RenderPlayerEvent.Pre event, AbstractClientPlayer player, Consumer<PlayerModel<AbstractClientPlayer>> pose) {
        draw(event, player, player.getMainHandItem(), player.getOffhandItem(), false, 0.0D, pose);
    }

    @Nullable
    private static PoseStack draw(RenderPlayerEvent.Pre event, AbstractClientPlayer player, ItemStack main, ItemStack other, boolean holding, double share, Consumer<PlayerModel<AbstractClientPlayer>> pose) {
        event.setCanceled(true); // it is drawn right here instead
        drawing = true;
        posing = false;
        arms = holding ? new ArmPose[]{armPose(player, InteractionHand.MAIN_HAND), armPose(player, InteractionHand.OFF_HAND)} : null;
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        PoseStack poseStack = event.getPoseStack();
        PoseStack[] inModel = {null};
        NonNullList<ItemStack> items = player.getInventory().items;
        NonNullList<ItemStack> offhand = player.getInventory().offhand;
        int selected = player.getInventory().selected;
        ItemStack held = items.get(selected);
        ItemStack before = offhand.get(0);
        poseStack.pushPose();
        poseStack.translate(0.0D, player.isCrouching() ? PlayerPose.SNEAKING_OFFSET * share : 0.0D, 0.0D);
        try {
            items.set(selected, main); // nobody else looks into the hands in the meantime
            offhand.set(0, other);
            event.getRenderer().render(player, player.getYRot(), event.getPartialTick(), poseStack, new PosingBuffers(event.getMultiBufferSource(), () -> {
                if (inModel[0] == null && posing) {
                    inModel[0] = new PoseStack();
                    inModel[0].last().pose().load(poseStack.last().pose());
                    inModel[0].last().normal().load(poseStack.last().normal());
                    pose.accept(model);
                }
            }), event.getPackedLight());
        } finally {
            poseStack.popPose();
            items.set(selected, held);
            offhand.set(0, before);
            PlayerPose.restore(model);
            drawing = false;
            arms = null;
        }
        PoseStack feet = inModel[0];
        if (feet != null) { // from the model, which stands on its head, to somebody who looks along +z
            feet.translate(0.0D, 1.501D, 0.0D);
            feet.scale(1.0F / 0.9375F, 1.0F / 0.9375F, 1.0F / 0.9375F);
            feet.mulPose(Vector3f.XP.rotationDegrees(180.0F));
        }
        return feet;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeModel(RenderLivingEvent.Pre<?, ?> event) {
        posing = drawing;
        if (arms != null && event.getEntity() instanceof AbstractClientPlayer player && event.getRenderer().getModel() instanceof PlayerModel<?> model) {
            boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
            model.rightArmPose = arms[leftHanded ? 1 : 0];
            model.leftArmPose = arms[leftHanded ? 0 : 1];
        }
    }

    /** The game keeps this to itself. */
    private static ArmPose armPose(AbstractClientPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            return ArmPose.EMPTY;
        }
        ArmPose own = IClientItemExtensions.of(stack).getArmPose(player, hand, stack);
        ArmPose used = player.isUsingItem() && player.getUsedItemHand() == hand ? switch (stack.getUseAnimation()) {
            case BLOCK -> own == null ? ArmPose.BLOCK : own; // the Guardian Shield is raised in its own way
            case SPEAR -> ArmPose.THROW_SPEAR;
            case BOW -> ArmPose.BOW_AND_ARROW;
            case CROSSBOW -> ArmPose.CROSSBOW_CHARGE;
            case SPYGLASS -> ArmPose.SPYGLASS;
            case TOOT_HORN -> ArmPose.TOOT_HORN;
            default -> null;
        } : !player.swinging && stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack) ? ArmPose.CROSSBOW_HOLD : null;
        if (used != null) {
            return used;
        }
        return own == null ? ArmPose.ITEM : own;
    }
}
