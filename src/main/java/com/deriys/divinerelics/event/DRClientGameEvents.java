package com.deriys.divinerelics.event;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.render.StuckSpearRenderer;
import com.deriys.divinerelics.entities.client.render.WeaponRunes;
import com.deriys.divinerelics.entities.entity.ReturningWeapon;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.init.DRKeyBindings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What happens on a client while somebody plays. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public class DRClientGameEvents {
    private static final OffhandShieldKeyHandler SHIELD_KEY =
            new OffhandShieldKeyHandler(down -> Minecraft.getInstance().options.keyUse.setDown(down));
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
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        SHIELD_KEY.tick(mc.player, mc.gameMode, mc.screen == null && mc.isWindowActive());
        StuckSpearRenderer.tickParticles();
        WeaponRunes.tick();
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (DRKeyBindings.OFFHAND_SHIELD_KEY.matches(event.getKey(), event.getScanCode())) {
            handleShieldKey(event.getAction());
        }
    }

    @SubscribeEvent
    public static void onMouseInput(InputEvent.MouseButton.Pre event) {
        if (DRKeyBindings.OFFHAND_SHIELD_KEY.matchesMouse(event.getButton()) && handleShieldKey(event.getAction())) {
            event.setCanceled(true);
        }
    }

    private static boolean handleShieldKey(int action) {
        Minecraft mc = Minecraft.getInstance();
        return SHIELD_KEY.handleInput(action, mc.player, mc.gameMode, mc.screen == null);
    }

    public static void interruptShieldUse() {
        Minecraft mc = Minecraft.getInstance();
        SHIELD_KEY.interrupt(mc.player);
    }
}
