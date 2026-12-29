package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.entities.client.blades.BladesClient;
import com.deriys.divinerelics.entities.client.render.CreatureRenderer;
import com.deriys.divinerelics.entities.client.runic.RunicClient;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.level.LevelEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import software.bernie.geckolib3.core.molang.MolangParser;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Whoever leaves a world does not take it along: a single field that still knows their old player keeps all of its blocks in the memory. */
class LeftWorldTest {
    @BeforeAll
    static void startMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static LevelEvent.Unload leaves() {
        ClientLevel level = Mockito.mock(ClientLevel.class);
        Mockito.when(level.isClientSide()).thenReturn(true);
        return new LevelEvent.Unload(level);
    }

    @Test
    void nothingHoldsOnToTheOldPlayer() throws Exception {
        LocalPlayer player = Mockito.mock(LocalPlayer.class);
        remember(BladesClient.class, player);
        remember(RunicClient.class, player);
        BladesClient.onUnload(leaves());
        RunicClient.onUnload(leaves());
        forgotten(BladesClient.class);
        forgotten(RunicClient.class);
    }

    /** GeckoLib's formulas may ask the creature that was drawn last for its health, for example, and only a creature that is known can be asked. */
    @Test
    void theFormulasForgetTheLastCreature() {
        MolangParser parser = new MolangParser();
        parser.setValue("query.health", () -> 240.0D);
        double pi = MolangParser.VARIABLES.get("PI").get();
        assertEquals(240.0D, MolangParser.VARIABLES.get("query.health").get());
        CreatureRenderer.onUnload(leaves());
        assertEquals(0.0D, MolangParser.VARIABLES.get("query.health").get());
        assertEquals(Math.PI, pi, 1.0E-3D);
        assertEquals(pi, MolangParser.VARIABLES.get("PI").get(), "what is no question to a creature stays");
    }

    private static void remember(Class<?> client, Player player) throws IllegalAccessException {
        int fields = 0;
        for (Field field : client.getDeclaredFields()) {
            if (field.getType() == Player.class && Modifier.isStatic(field.getModifiers())) {
                field.setAccessible(true);
                field.set(null, player);
                fields++;
            }
        }
        assertTrue(fields > 0, client.getSimpleName() + " knows no player any more, so this tests nothing");
    }

    private static void forgotten(Class<?> client) throws IllegalAccessException {
        for (Field field : client.getDeclaredFields()) {
            if ((field.getType() == Player.class || field.getType().getSimpleName().endsWith("Control")) && Modifier.isStatic(field.getModifiers())) {
                field.setAccessible(true);
                assertNull(field.get(null), client.getSimpleName() + "." + field.getName());
            }
        }
    }
}
