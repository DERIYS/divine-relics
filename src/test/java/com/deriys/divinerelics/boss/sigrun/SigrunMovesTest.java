package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.BossWarning;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MB-4, GB-3, SG-19: her moves last as long as her animations, and everything in them happens in the right order. */
class SigrunMovesTest {
    @Test
    void everyMoveLastsAsLongAsItsAnimation() throws Exception {
        try (InputStreamReader reader = new InputStreamReader(Objects.requireNonNull(SigrunMovesTest.class.getResourceAsStream("/assets/divinerelics/animations/sigrun.animation.json")), StandardCharsets.UTF_8)) {
            JsonObject animations = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
            for (BossMove move : SigrunMoves.ALL) {
                JsonObject animation = animations.getAsJsonObject("animation.sigrun." + move.getName());
                assertTrue(animation != null, "there is no animation for " + move);
                assertEquals(animation.get("animation_length").getAsDouble() * 20.0D, move.getDuration(), 0.51D, move.getName());
            }
            for (String name : List.of("idle", "walk", "fly", "hover")) {
                assertTrue(animations.has("animation.sigrun." + name), "there is no " + name);
            }
        }
    }

    /** SG-7: a veil, a thick one, and only with the third lash one sees nothing. Nowhere it leaps, and at the end one sees again. */
    @Test
    void herFeathersTakeTheSightWithoutALeap() {
        double[] most = new double[3];
        double before = 0.0D;
        Sigrun.Blinded now = null;
        for (int step = 0; step < 4 * 90; step++) {
            double time = step / 4.0D;
            for (int lash = 0; lash < 3; lash++) {
                if (time == SigrunMoves.FEATHERS.getHit(lash)) {
                    now = new Sigrun.Blinded(1, (int) time, 40, lash + 1, now == null ? 0 : (int) Math.round(now.strength(time) * 100.0D));
                }
            }
            double blind = now == null ? 0.0D : now.strength(time);
            assertTrue(Math.abs(blind - before) < 0.07D, "within a quarter of a tick it leaps from " + before + " to " + blind + " at " + time);
            if (now != null) {
                most[now.step() - 1] = Math.max(most[now.step() - 1], blind);
            }
            before = blind;
        }
        assertEquals(0.3D, most[0], 0.05D, "after the first lash");
        assertEquals(0.6D, most[1], 0.05D, "after the second one");
        assertEquals(1.0D, most[2], 1.0E-6D, "after the third one");
        assertEquals(0.0D, before, 1.0E-6D, "two seconds later");
        assertEquals(1.0D, new Sigrun.Blinded(1, 0, 80, Sigrun.Blinded.FULLY, 100).strength(0.0D), 1.0E-6D, "her light blinds at once");
    }

    @Test
    void sheFliesUpToTheMomentOfABlow() {
        for (BossMove move : SigrunMoves.ALL) {
            for (BossFlight flight : move.getFlights()) {
                assertTrue(move.getHits() == 0 || move.hitsAt(flight.to()), move + " flies until tick " + flight.to() + ", but no blow lands then");
            }
        }
    }

    @Test
    void everyBlowThatBreaksAShieldIsAnnouncedInTime() {
        for (BossMove move : SigrunMoves.ALL) {
            for (int hit = 0; hit < move.getWarnings().size() && move.getWarnings().size() == move.getHits(); hit++) {
                BossWarning warning = move.getWarnings().get(hit);
                int before = move.getHit(hit) - warning.tick();
                boolean right = hit > 0 && warning.tick() <= move.getHit(hit - 1) + 3; // in a series the next one comes right after the blow before it
                assertTrue(before >= 16 || right && before >= 10, move + " warns only " + before + " ticks before blow " + hit);
                assertEquals(move.isRed() ? BossWarning.Kind.RED : BossWarning.Kind.YELLOW, warning.kind(), move.getName());
            }
        }
        for (BossMove move : List.of(SigrunMoves.WING_SPEAR, SigrunMoves.LUNGE, SigrunMoves.SCYTHE)) {
            assertEquals(move.getHits(), move.getWarnings().size(), move + " does not announce every blow");
        }
    }

    @Test
    void whatSheThrowsIsAimedAfterTheLastThingWasThrown() {
        for (BossMove move : List.of(SigrunMoves.FEATHERS, SigrunMoves.ICE)) {
            int[] thrown = SigrunMoves.thrown(move);
            assertEquals(move.getHits(), thrown.length, move.getName());
            for (int i = 0; i < thrown.length; i++) {
                assertTrue(thrown[i] < move.getHit(i), move + " " + i);
                // Two places are remembered, so the one before the last has to have arrived when a new one is chosen.
                assertTrue(i < 2 || thrown[i] - SigrunMoves.AIMS_BEFORE >= move.getHit(i - 2), move + " forgets where " + (i - 2) + " flies");
            }
        }
        List<BossMark> pillars = SigrunMoves.PILLAR_MARKS;
        for (int i = 0; i < pillars.size(); i++) {
            assertEquals(SigrunMoves.PILLARS.getHit(i), pillars.get(i).blow());
            assertTrue(pillars.get(i).blow() - pillars.get(i).locked() >= 13, "pillar " + i + " stays too short to run out of it");
            assertTrue(pillars.get(i).blow() - pillars.get(i).shown() >= 17, "pillar " + i + " is marked too late");
        }
    }

    @Test
    void theRingOfTheHammerIsAsFastAsPromised() {
        double perSecond = (SigrunMoves.HAMMER_RING.radius(11.0D) - SigrunMoves.HAMMER_RING.radius(1.0D)) * 2.0D;
        assertEquals(13.0D, perSecond, 0.3D);
    }

    @Test
    void whatBelongsToHerFuryIsInNoStreakBefore() {
        for (BossStreak streak : SigrunMoves.STREAKS) {
            assertEquals(streak.moves().stream().anyMatch(SigrunMoves.OF_HER_FURY::contains), streak.below() < 1.0D, streak.moves().toString());
        }
        assertEquals(8, SigrunMoves.STREAKS.size());
        assertFalse(SigrunMoves.GUARD.getWeight() > 0 || SigrunMoves.DODGE.getWeight() > 0 || SigrunMoves.DASH.getWeight() > 0 || SigrunMoves.FURY.getWeight() > 0, "she must not choose these by herself");
    }
}
