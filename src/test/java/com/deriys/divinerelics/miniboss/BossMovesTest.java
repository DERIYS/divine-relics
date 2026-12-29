package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.miniboss.dreki.DrekiMoves;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientMoves;
import com.deriys.divinerelics.miniboss.hateful.HatefulMoves;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MB-4: every move lasts as long as its animation, so that blows, pictures and sounds stay together. */
class BossMovesTest {
    private static final Map<String, List<BossMove>> BOSSES = Map.of("hateful", HatefulMoves.ALL, "traveller", TravellerMoves.ALL,
            "frost_ancient", FrostAncientMoves.ALL, "dreki", DrekiMoves.ALL);

    private static JsonObject animations(String boss) throws Exception {
        try (InputStreamReader reader = new InputStreamReader(Objects.requireNonNull(BossMovesTest.class.getResourceAsStream(
                "/assets/divinerelics/animations/" + boss + ".animation.json")), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
        }
    }

    @Test
    void everyMoveLastsAsLongAsItsAnimation() throws Exception {
        for (Map.Entry<String, List<BossMove>> boss : BOSSES.entrySet()) {
            JsonObject animations = animations(boss.getKey());
            for (BossMove move : boss.getValue()) {
                JsonObject animation = animations.getAsJsonObject("animation." + boss.getKey() + "." + move.getName());
                assertTrue(animation != null, boss.getKey() + " has no animation for " + move);
                assertEquals(animation.get("animation_length").getAsDouble() * 20.0D, move.getDuration(), 0.51D, boss.getKey() + " " + move);
            }
        }
    }

    @Test
    void everyOneCanIntroduceItselfStaggerAndDie() {
        BOSSES.forEach((boss, moves) -> {
            for (String name : List.of(BossMove.INTRO, BossMove.STAGGER, BossMove.DEATH)) {
                assertTrue(moves.stream().anyMatch(move -> move.getName().equals(name)), boss + " has no " + name);
            }
        });
    }

    @Test
    void blowsLandWithinTheirMoveAndAfterTheLastTurn() {
        BOSSES.forEach((boss, moves) -> moves.forEach(move -> {
            for (int tick = 0; tick < 400; tick++) {
                if (move.hitsAt(tick)) {
                    assertTrue(tick < move.getDuration(), boss + " " + move + " hits after its end");
                    assertTrue(!move.aimsAt(tick) && !move.aimsAt(tick - 1) && !move.aimsAt(tick - 2), boss + " " + move + " still turns while it hits: nobody could get out of the way");
                }
            }
        }));
    }

    @Test
    void whoeverFollowsTurnsBetweenItsBlowsAndNotAfterTheLast() {
        BossMove move = BossMove.of("blows", 3.0D).hits(1.0D, 2.0D).follows(0.1D, 9.0D);
        for (int tick = 0; tick < 60; tick++) {
            assertEquals(tick < 18 || tick > 20 && tick < 38, move.aimsAt(tick), "at tick " + tick);
        }
    }

    @Test
    void theWindUpEndsWithTheFirstBlowOrTheFirstStep() {
        assertEquals(20, BossMove.of("blow", 3.0D).hits(1.0D, 2.0D).getWindUp());
        assertEquals(10, BossMove.of("leap", 3.0D).hits(1.0D).way(new double[]{0.5D, 0.0D}, new double[]{1.0D, 3.0D}).getWindUp());
        assertEquals(60, BossMove.of("nothing", 3.0D).getWindUp());
    }

    @Test
    void theWayAheadRunsEvenlyBetweenItsKeys() {
        BossMove move = BossMove.of("leap", 2.0D).way(new double[]{0.5D, 0.0D}, new double[]{1.0D, 3.0D});
        assertEquals(0.0D, move.ahead(0), 1.0E-9D);
        assertEquals(0.0D, move.ahead(10), 1.0E-9D);
        assertEquals(1.5D, move.ahead(15), 1.0E-9D);
        assertEquals(3.0D, move.ahead(20), 1.0E-9D);
        assertEquals(3.0D, move.ahead(39), 1.0E-9D);
    }
}
