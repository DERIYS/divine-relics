package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.gametest.ForgeGameTestHooks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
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

    /**
     * WHAT: The explanations in the settings file say what a number really does: a higher number for the veins of the two steels gives less ore, and the radius of Mjölnir's strike is measured in blocks.
     * WHY: ST-2 (Decision).
     * HOW: Reads what the game has written above these settings into the file. That the ore really gets rarer is up to rareOrePlacement in DRPlacedFeatures: the number must stand there as "one vein in
     * so many chunks".
     */
    @GameTest(template = Arena.SMALL)
    public static void settings_sayWhatTheirNumbersDo(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        arena.after(5, () -> {
            for (String steel : List.of("Svartalfheim Steel", "Asgardian Steel")) {
                String says = explanationOf(steel + " Veins");
                arena.expect(says.contains("one vein in this many chunks") && says.contains("less ore"), "A higher number gives less " + steel + ", but the settings file only says [" + says + "]");
            }
            String says = explanationOf("Thrown Mjölnir Strike Radius");
            arena.expect(says.contains("(in blocks)") && !says.contains("ticks"), "The radius of the strike is measured in blocks, but the settings file says [" + says + "]");
            arena.succeed();
        });
    }

    /** What is written above a setting. */
    private static String explanationOf(String setting) {
        List<String> lines = lines();
        int at = 0;
        while (at < lines.size() && !lines.get(at).startsWith("\"" + setting + "\"")) {
            at++;
        }
        int from = at;
        while (from > 0 && lines.get(from - 1).startsWith("#")) {
            from--;
        }
        return at == lines.size() ? "nothing about it" : String.join(" ", lines.subList(from, at));
    }

    private static String lineAbout(String setting) {
        return lines().stream().filter(line -> line.startsWith("\"" + setting + "\"")).findFirst().orElse("nothing about it");
    }

    private static List<String> lines() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("divinerelics-common.toml");
        try {
            return Files.readAllLines(file).stream().map(String::trim).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("The settings file cannot be read", e);
        }
    }
}
