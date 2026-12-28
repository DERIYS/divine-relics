package com.deriys.divinerelics.miniboss.traveller;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TR-8: every time his armour breaks, something of it is gone from the model. */
class TravellerArmorTest {
    /** Without these bones the armour would silently stay on him, and they are easily lost when the model is exported again. */
    @Test
    void whatBreaksOffHangsOnBonesOfItsOwn() throws Exception {
        Set<String> bones = new HashSet<>();
        try (InputStreamReader reader = new InputStreamReader(Objects.requireNonNull(TravellerArmorTest.class.getResourceAsStream(
                "/assets/divinerelics/geo/traveller.geo.json")), StandardCharsets.UTF_8)) {
            JsonObject model = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray all = model.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
            all.forEach(bone -> bones.add(bone.getAsJsonObject().get("name").getAsString()));
        }
        assertEquals(TravellerArmor.BREAKS_AT.length, TravellerArmor.BREAKS_OFF.size());
        for (List<String> piece : TravellerArmor.BREAKS_OFF) {
            assertTrue(!piece.isEmpty() && bones.containsAll(piece), "the model lacks one of " + piece);
        }
    }
}
