package com.deriys.divinerelics.entities.client.flight;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.HammerPullC2SPacket;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.flight.PullSteps;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The player's own part of a pull with Mjölnir, on their own computer: the sneak key, and what the server has to hear. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class HammerFlightClient {
    private static final PullSteps STEPS = new PullSteps();

    private HammerFlightClient() {
    }

    /** Minecraft asks for the keys once per tick, right before it moves the player. */
    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        event.getInput().shiftKeyDown = HammerFlight.letsSneak(event.getEntity(), event.getInput().shiftKeyDown);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player.isLocalPlayer()) {
            HammerPullC2SPacket news = STEPS.after(event.player);
            if (news != null) {
                DRMessages.sendToServer(news);
            }
        }
    }
}
