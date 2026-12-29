package com.deriys.divinerelics.boss;

import com.deriys.divinerelics.boss.BossVoice.Moment;
import com.deriys.divinerelics.boss.BossVoice.Shout;
import com.deriys.divinerelics.miniboss.BossMove;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SO-19 and SO-20: when the great bosses shout, and what. */
public class BossVoiceTest {
    private static final Set<String> NOT_ATTACKS = Set.of(BossMove.INTRO, BossMove.STAGGER, BossMove.DEATH);

    /** For the lists of both bosses: every shout lies within an attack, there is a sound for it, and none is left out because of another one. Only words, which do not always come, may be in the way of others. */
    public static void check(String boss, List<Moment> moments) throws Exception {
        JsonObject sounds;
        try (InputStreamReader reader = new InputStreamReader(Objects.requireNonNull(BossVoiceTest.class.getResourceAsStream("/assets/divinerelics/sounds.json")), StandardCharsets.UTF_8)) {
            sounds = JsonParser.parseReader(reader).getAsJsonObject();
        }
        for (Moment moment : moments) {
            BossMove move = moment.move();
            assertTrue(move.getHits() > 0 && !NOT_ATTACKS.contains(move.getName()), move + " is no attack");
            for (Shout shout : moment.choice()) {
                assertTrue(sounds.has(boss + "_" + shout.event()), boss + " has no sound " + shout.event());
                assertTrue(moment.tick() + shout.lasts() <= move.getDuration(), shout + " goes on after " + move);
                for (Moment next : moments) {
                    assertTrue(next.move() != move || next.tick() <= moment.tick() || !moment.isAlwaysUsed() || moment.tick() + shout.lasts() <= next.tick(),
                            shout + " in " + move + " is in the way of " + next.choice());
                }
            }
        }
    }

    @Test
    void theSameWordsNeverComeTwiceInARow() {
        Shout kneel = Shout.of("cry_kneel", 1.95D);
        Shout bow = Shout.of("cry_bow", 1.55D);
        Moment moment = Moment.of(BossMove.of("test", 3.0D), 0.0D, kneel, bow);
        RandomSource random = RandomSource.create(1L);
        Set<Shout> heard = new HashSet<>();
        Shout last = null;
        for (int i = 0; i < 40; i++) {
            Shout now = moment.choose(last, random);
            assertNotEquals(last, now);
            heard.add(now);
            last = now;
        }
        assertEquals(Set.of(kneel, bow), heard);
        Moment only = Moment.of(BossMove.of("test", 3.0D), 0.0D, kneel);
        assertEquals(kneel, only.choose(kneel, random), "with nothing else to say it says the same again");
    }
}
