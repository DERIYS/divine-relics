package com.deriys.divinerelics.boss;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * How the game carries a boss through its movements, measured in the demo of its model: seconds, blocks ahead, blocks up. There are too many of these numbers for the code. Servers have the file
 * as well.
 */
public final class BossWays {
    private final Map<String, double[][]> ways = new HashMap<>();

    /** @param boss reads {@code boss_ways/<boss>.json} */
    public BossWays(String boss) {
        String file = "/assets/divinerelics/boss_ways/" + boss + ".json";
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(BossWays.class.getResourceAsStream(file), file), StandardCharsets.UTF_8)) {
            for (Map.Entry<String, JsonElement> way : ((JsonObject) JsonParser.parseReader(reader)).entrySet()) {
                this.ways.put(way.getKey(), read(way.getValue().getAsJsonArray()));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(file, e);
        }
    }

    private static double[][] read(JsonArray keys) {
        double[][] way = new double[keys.size()][3];
        for (int i = 0; i < way.length; i++) {
            for (int side = 0; side < 3; side++) {
                way[i][side] = keys.get(i).getAsJsonArray().get(side).getAsDouble();
            }
        }
        return way;
    }

    public double[][] of(String move) {
        return Objects.requireNonNull(this.ways.get(move), move);
    }
}
