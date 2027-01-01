package com.deriys.divinerelics.entities.client.progression;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.WingBeatC2SPacket;
import com.deriys.divinerelics.progression.reward.ValkyrieWings;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

/** The Valkyrie Wings on the back of a player, and their beat when the jump key is pressed in the middle of the flight. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class WingsClient {
    /** The jump that begins the flight is no beat yet. */
    private static final int FLIES_FIRST = 4;

    private static int flying;
    private static boolean pressed;
    private static int nextBeat;

    private WingsClient() {
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        boolean presses = event.getInput().jumping && !pressed;
        pressed = event.getInput().jumping;
        flying = player.isFallFlying() && ValkyrieWings.areWornBy(player) ? flying + 1 : 0;
        if (nextBeat - player.tickCount > ValkyrieWings.rest()) { // another life or another world
            nextBeat = 0;
        }
        if (presses && flying > FLIES_FIRST && player.tickCount >= nextBeat) {
            nextBeat = player.tickCount + ValkyrieWings.rest();
            player.setDeltaMovement(ValkyrieWings.beaten(player.getDeltaMovement(), player.getLookAngle()));
            DRMessages.sendToServer(new WingBeatC2SPacket());
        }
    }

    /** Minecraft's own wings with other feathers. */
    private static final class Feathers<T extends LivingEntity, M extends EntityModel<T>> extends ElytraLayer<T, M> {
        private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/valkyrie_wings.png");

        private Feathers(LivingEntityRenderer<T, M> renderer, EntityModelSet models) {
            super(renderer, models);
        }

        @Override
        public boolean shouldRender(@NotNull ItemStack stack, @NotNull T bearer) {
            return stack.getItem() instanceof ValkyrieWings;
        }

        @Override
        public @NotNull ResourceLocation getElytraTexture(@NotNull ItemStack stack, @NotNull T bearer) {
            return TEXTURE;
        }
    }

    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class WingsSetup {
        @SubscribeEvent
        public static void onLayers(EntityRenderersEvent.AddLayers event) {
            for (String skin : event.getSkins()) {
                PlayerRenderer renderer = event.getSkin(skin);
                if (renderer != null) {
                    renderer.addLayer(new Feathers<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(renderer, event.getEntityModels()));
                }
            }
        }
    }
}
