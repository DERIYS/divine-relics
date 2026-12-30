package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.*;

/** RS-5: while the game is paused its picture stands still. The clock behind {@code getFrameTime} runs in circles then, {@code getPartialTick} is the moment that is really drawn. */
class PausedGameTest {
    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theGlowOfABossStandsStill() {
        MiniBoss boss = mock(MiniBoss.class);
        when(boss.getMoveTick(anyFloat())).thenAnswer(call -> 30.0D + call.<Float>getArgument(0));
        Minecraft game = mock(Minecraft.class);
        when(game.isPaused()).thenReturn(true);
        when(game.getPartialTick()).thenReturn(0.25F);
        when(game.getFrameTime()).thenReturn(0.1F, 0.6F, 0.9F, 0.4F);
        try (MockedStatic<Minecraft> running = mockStatic(Minecraft.class)) {
            running.when(Minecraft::getInstance).thenReturn(game);
            for (int picture = 0; picture < 4; picture++) {
                assertEquals(30.25D / 20.0D, BossGlow.seconds(boss), 1.0E-9D, "picture " + picture);
            }
        }
    }

    /** So nobody draws with the wrong clock again, whatever it is. */
    @Test
    void nothingIsDrawnWithTheClockThatRunsOn() throws IOException, URISyntaxException {
        try (Stream<Path> all = Files.walk(Path.of(DivineRelics.class.getResource("DivineRelics.class").toURI()).getParent())) {
            List<Path> classes = all.filter(file -> file.toString().endsWith(".class")).toList();
            assertTrue(classes.size() > 500, "only " + classes.size() + " classes found, so this tests nothing");
            List<String> wrong = new ArrayList<>();
            for (Path file : classes) {
                if (Files.readString(file, StandardCharsets.ISO_8859_1).contains("getFrameTime")) {
                    wrong.add(file.getFileName().toString());
                }
            }
            assertEquals(List.of(), wrong);
        }
    }
}
