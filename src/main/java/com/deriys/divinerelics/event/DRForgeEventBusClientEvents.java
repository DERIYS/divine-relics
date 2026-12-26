package com.deriys.divinerelics.event;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.render.StuckSpearRenderer;
import com.deriys.divinerelics.entities.client.render.WeaponRunes;
import com.deriys.divinerelics.entities.entity.ReturningWeapon;
import com.deriys.divinerelics.flight.HammerFlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class DRForgeEventBusClientEvents {
    /** A hammer that vanishes this close to somebody it was pulling has been caught, in blocks. The server is a step ahead of what one sees. */
    private static final double CAUGHT_NEARBY = 10.0D;

    /** Vanilla-style renderers; GeckoLib ones draw their spears themselves (they never fire this event). */
    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<LivingEntity, EntityModel<LivingEntity>> event) {
        StuckSpearRenderer.render(event.getEntity(), event.getPoseStack(), event.getMultiBufferSource(),
                event.getPackedLight(), event.getPartialTick());
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            WeaponRunes.onEntityRemoved(event.getEntity());
            Player player = Minecraft.getInstance().player;
            if (player != null && event.getEntity() instanceof ReturningWeapon weapon && event.getEntity() instanceof Projectile thrown && thrown.getOwner() == player
                    && (weapon.returnFlight().hasArrived() || HammerFlight.of(player) != null && thrown.distanceToSqr(player) < CAUGHT_NEARBY * CAUGHT_NEARBY)) {
                // Otherwise the game would first lower the empty hand, and the weapon would be gone for a moment.
                Minecraft.getInstance().gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.MAIN_HAND);
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            StuckSpearRenderer.tickParticles();
            WeaponRunes.tick();
        }
    }
}
