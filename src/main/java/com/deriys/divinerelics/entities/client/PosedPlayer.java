package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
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
     * @param other what is in the other hand meanwhile
     * @param pose  poses the model, right after the game has done it in its own way
     * @return from where on something can be drawn that the player holds: at their feet, looking along +z. {@code null} if nothing of the player can be seen
     */
    @Nullable
    public static PoseStack draw(RenderPlayerEvent.Pre event, AbstractClientPlayer player, ItemStack other, Consumer<PlayerModel<AbstractClientPlayer>> pose) {
        event.setCanceled(true); // it is drawn right here instead
        drawing = true;
        posing = false;
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        PoseStack poseStack = event.getPoseStack();
        PoseStack[] inModel = {null};
        NonNullList<ItemStack> items = player.getInventory().items;
        NonNullList<ItemStack> offhand = player.getInventory().offhand;
        int selected = player.getInventory().selected;
        ItemStack held = items.get(selected);
        ItemStack before = offhand.get(0);
        try {
            items.set(selected, ItemStack.EMPTY); // nobody else looks into the hands in the meantime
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
            items.set(selected, held);
            offhand.set(0, before);
            PlayerPose.restore(model);
            drawing = false;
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
    }
}
