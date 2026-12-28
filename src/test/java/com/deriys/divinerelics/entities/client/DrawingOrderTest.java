package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.entities.client.blades.BladesClient;
import com.deriys.divinerelics.entities.client.gauntlet.GauntletClient;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.client.render.HammerFlightView;
import com.deriys.divinerelics.entities.client.runic.RunicClient;
import com.deriys.divinerelics.entities.client.spear.SpearClient;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Whoever draws a player instead of the game ({@link PosedPlayer}) has to be asked before the {@link HammerFlightView}. That one lays the player down and gets everything back in order once
 * the game has drawn them. If it never does, the game crashes. Who comes first among equals is up to the order of the classes in the jar, so equal is not enough.
 */
class DrawingOrderTest {
    @Test
    void theHammerIsAskedAfterEverybodyWhoDrawsThePlayer() {
        EventPriority hammer = priority(HammerFlightView.class);
        for (Class<?> each : List.of(BladesClient.class, RunicClient.class, SpearClient.class, MotosignirClient.class, GauntletClient.class)) {
            assertTrue(priority(each).ordinal() < hammer.ordinal(), each.getSimpleName() + " may be asked after the hammer");
        }
    }

    private static EventPriority priority(Class<?> handler) {
        return Arrays.stream(handler.getDeclaredMethods()).filter(method -> method.getName().equals("beforePlayer")).filter(method -> Arrays.equals(method.getParameterTypes(), new Class<?>[]{RenderPlayerEvent.Pre.class}))
                .map(method -> method.getAnnotation(SubscribeEvent.class)).findAny().orElseThrow().priority();
    }
}
