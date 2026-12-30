package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.client.blades.BladesClient;
import com.deriys.divinerelics.entities.client.runic.RunicClient;
import com.deriys.divinerelics.event.DRGameEvents;
import com.deriys.divinerelics.items.ShieldParry;
import com.deriys.divinerelics.leviathan.IceGrip;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import software.bernie.geckolib3.core.molang.MolangParser;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** RS-3: whoever leaves a world does not take it along. A single field that still knows somebody in it keeps all of its blocks in the memory. */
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
        List<Field> blades = remember(BladesClient.class);
        List<Field> runes = remember(RunicClient.class);
        assertEquals(2, blades.size(), "the player and what their mouse does");
        assertEquals(3, runes.size(), "the player, what their keys do, and whoever was frozen");
        BladesClient.onUnload(leaves());
        RunicClient.onUnload(leaves());
        forgotten(blades);
        forgotten(runes);
    }

    @Test
    void theServerForgetsWhoBlockedAndWhichPotionBroke() throws Exception {
        List<Field> shields = remember(ThorShieldKnockback.class);
        shields.addAll(remember(ShieldParry.class));
        assertEquals(2, shields.size());
        DRGameEvents.onServerStopped(Mockito.mock(ServerStoppedEvent.class));
        forgotten(shields);
    }

    /** Whoever is in the ice of a thrown axe is known by the axe, and the axe by its world. */
    @Test
    void nobodyStaysInTheIce() throws Exception {
        Field seen = IceGrip.class.getDeclaredField("SEEN");
        seen.setAccessible(true);
        @SuppressWarnings("unchecked") Map<Object, Object> all = (Map<Object, Object>) seen.get(null);
        all.put(Mockito.mock(LivingEntity.class), null);
        IceGrip.onUnload(leaves());
        assertTrue(all.isEmpty());
    }

    /** GeckoLib's formulas may ask the creature that was drawn last for its health, for example, and only a creature that is known can be asked. */
    @Test
    void theFormulasForgetTheLastCreature() {
        MolangParser parser = new MolangParser();
        LastCreature.ASKED.forEach(name -> parser.setValue(name, () -> 240.0D));
        parser.setValue("query.of_another_mod", () -> 7.0D);
        LastCreature.ASKED.forEach(name -> assertEquals(240.0D, MolangParser.VARIABLES.get(name).get(), name));
        LastCreature.onUnload(leaves());
        LastCreature.ASKED.forEach(name -> assertEquals(0.0D, MolangParser.VARIABLES.get(name).get(), name));
        assertEquals(7.0D, MolangParser.VARIABLES.get("query.of_another_mod").get(), "that is none of our business");
    }

    @Test
    void aRendererForgetsWhomItHasDrawn() throws Exception {
        CreatureRenderer<?> renderer = Mockito.mock(CreatureRenderer.class, Mockito.CALLS_REAL_METHODS);
        Field last = GeoEntityRenderer.class.getDeclaredField("animatable");
        last.setAccessible(true);
        last.set(renderer, Mockito.mock(Dreki.class));
        assertThrows(NullPointerException.class, () -> renderer.render(null, 0.0F, 0.0F, null, null, 0), "there is nothing to draw with here");
        assertNull(last.get(renderer));
    }

    /** Fills every static field that can lead to somebody in the world. */
    private static List<Field> remember(Class<?> where) throws IllegalAccessException {
        List<Field> fields = new ArrayList<>();
        for (Field field : where.getDeclaredFields()) {
            Class<?> type = field.getType();
            if (Modifier.isStatic(field.getModifiers()) && (Entity.class.isAssignableFrom(type) || type.getSimpleName().endsWith("Control"))) {
                field.setAccessible(true);
                field.set(null, type.isAssignableFrom(LocalPlayer.class) ? Mockito.mock(LocalPlayer.class) : Mockito.mock(type));
                fields.add(field);
            }
        }
        return fields;
    }

    private static void forgotten(List<Field> fields) throws IllegalAccessException {
        for (Field field : fields) {
            assertNull(field.get(null), field.getDeclaringClass().getSimpleName() + "." + field.getName());
        }
    }
}
