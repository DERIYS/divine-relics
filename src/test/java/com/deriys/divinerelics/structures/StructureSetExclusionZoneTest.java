package com.deriys.divinerelics.structures;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StructureSetExclusionZoneTest {
    private static final String FOLDER = "data/divinerelics/worldgen/structure_set";

    /**
     * "Structure A stays away from B" rules (exclusion zones) must never lead back to where they started. Minecraft
     * follows them without checking for that, so a circle crashes world generation with a StackOverflowError.
     */
    @Test
    void exclusionZonesNeverFormACircle() throws Exception {
        Map<String, String> avoids = readExclusionZones();
        assertFalse(avoids.isEmpty(), "No exclusion zones found, is " + FOLDER + " still the right folder?");

        for (String start : avoids.keySet()) {
            Set<String> visited = new LinkedHashSet<>();
            for (String current = start; current != null; current = avoids.get(current)) {
                assertTrue(visited.add(current), "Exclusion zones form a circle: " + visited + " -> " + current);
            }
        }
    }

    /** For every structure set of the mod that has an exclusion zone: the set it stays away from. */
    private static Map<String, String> readExclusionZones() throws Exception {
        URL folder = StructureSetExclusionZoneTest.class.getClassLoader().getResource(FOLDER);
        assertNotNull(folder, FOLDER + " is missing");
        List<Path> files;
        try (Stream<Path> list = Files.list(Path.of(folder.toURI()))) {
            files = list.filter(file -> file.toString().endsWith(".json")).toList();
        }
        Map<String, String> avoids = new HashMap<>();
        for (Path file : files) {
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject placement = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("placement");
                if (placement.has("exclusion_zone")) {
                    String name = file.getFileName().toString().replace(".json", "");
                    avoids.put("divinerelics:" + name, placement.getAsJsonObject("exclusion_zone").get("other_set").getAsString());
                }
            }
        }
        return avoids;
    }
}
