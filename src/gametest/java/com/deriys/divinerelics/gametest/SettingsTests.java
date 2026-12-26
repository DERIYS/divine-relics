package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.gametest.ForgeGameTestHooks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** The settings file that players edit: config/divinerelics-common.toml. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class SettingsTests {
    /** Written into the settings file by build.gradle before the test server starts. The normal value is 40. */
    private static final String CHANGED_BY_THE_PLAYER = "\"NoWaterNearby Distance\" = 41";

    /**
     * WHAT: A setting that a player has changed is still there after the game was started.
     * WHY: ST-1 (Changes: "Fixed config reset bug"; Minecraft: settings are for keeping).
     * HOW: Before the test server starts, one harmless setting is changed from 40 to 41 in the file, as a player would do it with a text
     * editor. When the game is running, the file must still say 41.
     * Inside your own game this test does nothing, because there it would have to change your settings.
     */
    @GameTest(template = Arena.SMALL)
    public static void settings_surviveAStartOfTheGame(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        arena.after(5, () -> {
            if (ForgeGameTestHooks.isGametestServer()) {
                String line = lineAbout("NoWaterNearby Distance");
                arena.expect(line.equals(CHANGED_BY_THE_PLAYER), "The settings file should still say [" + CHANGED_BY_THE_PLAYER + "], but says [" + line + "]");
            }
            arena.succeed();
        });
    }

    private static String lineAbout(String setting) {
        Path file = FMLPaths.CONFIGDIR.get().resolve("divinerelics-common.toml");
        try {
            List<String> lines = Files.readAllLines(file);
            return lines.stream().map(String::trim).filter(line -> line.startsWith("\"" + setting + "\"")).findFirst().orElse("nothing about it");
        } catch (IOException e) {
            return "nothing, it cannot be read: " + e.getMessage();
        }
    }
}
