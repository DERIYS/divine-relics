package com.deriys.divinerelics.entities.ai.thor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The numbers of an attack and its animation have to belong together, or he strikes before or after one sees it. */
class ThorAttackStateTest {
    private static JsonObject animations;

    @BeforeAll
    static void readAnimations() throws Exception {
        try (Reader reader = new InputStreamReader(ThorAttackStateTest.class.getResourceAsStream("/assets/divinerelics/animations/thor.animation.json"), StandardCharsets.UTF_8)) {
            animations = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
        }
    }

    @ParameterizedTest
    @EnumSource(value = ThorAttackState.class, mode = EnumSource.Mode.EXCLUDE, names = "NONE")
    void lastsAsLongAsItsAnimation(ThorAttackState attack) {
        JsonObject animation = animations.getAsJsonObject(attack.getAnimationName());
        assertNotNull(animation, "There is no animation " + attack.getAnimationName());
        assertEquals(animation.get("animation_length").getAsDouble() * 20.0D, attack.getDurationTicks(), 1.0E-6D);
        assertTrue(attack.getImpactTick() > 0 && attack.getImpactTick() < attack.getDurationTicks());
    }

    @Test
    void walkingAndStandingExistAsWell() {
        assertTrue(animations.has("animation.thor.walk") && animations.has("animation.thor.idle"));
    }

    @Test
    void knowsEveryBlowOfAnAttackWithSeveral() {
        int blows = 0;
        for (int tick = 0; tick < ThorAttackState.LIGHTNING_ATTACK.getDurationTicks(); tick++) {
            blows += ThorAttackState.LIGHTNING_ATTACK.hitsAt(tick) ? 1 : 0;
        }
        assertEquals(4, blows);
        assertEquals(17, ThorAttackState.MELEE_ATTACK.ticksUntilHit(0));
        assertEquals(0, ThorAttackState.MELEE_ATTACK.ticksUntilHit(17));
        assertEquals(15, ThorAttackState.MELEE_ATTACK.ticksUntilHit(18));
        assertEquals(-1, ThorAttackState.MELEE_ATTACK.ticksUntilHit(34));
    }

    @ParameterizedTest
    @EnumSource(value = ThorAttackState.class, mode = EnumSource.Mode.EXCLUDE, names = "NONE")
    void holdsTheHammerExactlyWhenABlowNeedsIt(ThorAttackState attack) {
        for (int tick = 0; tick < attack.getDurationTicks(); tick++) {
            if (attack.hitsAt(tick)) {
                assertEquals(attack.needsMjolnir(), attack.holdsMjolnir(tick), attack + " at tick " + tick);
            }
        }
        assertEquals(attack == ThorAttackState.ARRIVAL, attack.holdsMjolnir(0)); // he falls out of the sky with the hammer raised
        assertFalse(attack.holdsMjolnir(attack.getDurationTicks() - 1));
    }
}
