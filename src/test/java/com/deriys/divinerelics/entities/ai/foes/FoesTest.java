package com.deriys.divinerelics.entities.ai.foes;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CO-1, CO-2, CO-3: how likely a boss goes for whom. */
class FoesTest {
    @BeforeAll
    static void loadConfig() {
        CommentedConfig config = CommentedConfig.inMemory();
        DivineRelicsCommonConfig.SPEC.correct(config);
        DivineRelicsCommonConfig.SPEC.setConfig(config);
    }

    @AfterAll
    static void unloadConfig() {
        DivineRelicsCommonConfig.SPEC.setConfig(null);
    }

    @Test
    void nobodyIsEverSafeAndNearnessChangesNothingAllAtOnce() {
        double before = Foes.weight(0.0D, 0.0D, 0.0D, 0);
        for (double away = 0.25D; away <= 48.0D; away += 0.25D) {
            double now = Foes.weight(away, 0.0D, 0.0D, 0);
            assertTrue(now > 0.0D && now < before && now > before * 0.9D, away + " blocks away the chance leaps from " + before + " to " + now);
            before = now;
        }
        assertTrue(Foes.weight(3.0D, 0.0D, 0.0D, 0) > 5.0D * Foes.weight(14.0D, 0.0D, 0.0D, 0), "whoever is far closer is not much more likely");
    }

    @Test
    void whoeverHurtsItOrIsLeftAloneBecomesMoreLikelyAndWhoeverIsAttackedAllTheTimeLess() {
        double usual = Foes.weight(4.0D, 0.0D, 0.0D, 0);
        assertEquals(2.0D, Foes.weight(4.0D, 1.0D, 0.0D, 0) / usual, 1.0E-9D);
        assertEquals(2.0D, Foes.weight(4.0D, 0.0D, 8.0D, 0) / usual, 1.0E-9D);
        assertEquals(2.0D, Foes.weight(4.0D, 0.0D, 500.0D, 0) / usual, 1.0E-9D);
        assertTrue(Foes.weight(4.0D, 0.0D, 0.0D, 3) < 0.4D * usual && Foes.weight(4.0D, 0.0D, 0.0D, 1000) > 0.2D * usual);
    }

    @Test
    void theHeavierIsDrawnMoreOften() {
        RandomSource random = RandomSource.create(7L);
        int[] drawn = new int[3];
        for (int i = 0; i < 6000; i++) {
            drawn[Foes.draw(List.of(0, 1, 2), one -> new double[]{3.0D, 1.0D, 2.0D}[one], random)]++;
        }
        assertEquals(3000, drawn[0], 200);
        assertEquals(1000, drawn[1], 150);
        assertEquals(2000, drawn[2], 200);
    }

    @Test
    void anAttackIsLikelierForEveryoneItReaches() {
        assertEquals(1.0D, Foes.crowd(1), 1.0E-9D);
        assertEquals(3.0D, Foes.crowd(2), 1.0E-9D);
        assertEquals(5.0D, Foes.crowd(3), 1.0E-9D);
    }

    @Test
    void areasReachWhatTheySay() {
        Vec3 boss = Vec3.ZERO;
        Vec3 aimed = new Vec3(0.0D, 0.0D, 5.0D);
        assertTrue(AttackArea.around(4.0D).covers(boss, aimed, new Vec3(-4.5D, 0.0D, 0.0D), 0.8D));
        assertFalse(AttackArea.around(4.0D).covers(boss, aimed, new Vec3(-5.0D, 0.0D, 0.0D), 0.8D));
        assertFalse(AttackArea.around(4.0D).covers(boss, aimed, new Vec3(-2.0D, 5.0D, 0.0D), 0.8D), "somebody high above it");
        assertTrue(AttackArea.ahead(9.0D, 1.0D).covers(boss, aimed, new Vec3(1.0D, 0.0D, 8.0D), 0.8D));
        assertFalse(AttackArea.ahead(9.0D, 1.0D).covers(boss, aimed, new Vec3(2.0D, 0.0D, 8.0D), 0.8D));
        assertFalse(AttackArea.ahead(9.0D, 1.0D).covers(boss, aimed, new Vec3(0.0D, 0.0D, -3.0D), 0.8D), "somebody behind it");
        assertTrue(AttackArea.sweep(3.0D, 60.0D).covers(boss, aimed, new Vec3(2.0D, 0.0D, 1.5D), 0.8D));
        assertFalse(AttackArea.sweep(3.0D, 60.0D).covers(boss, aimed, new Vec3(2.5D, 0.0D, 0.0D), 0.8D));
        assertTrue(AttackArea.there(3.0D).covers(boss, aimed, new Vec3(2.0D, 0.0D, 7.0D), 0.3D));
        assertFalse(AttackArea.there(3.0D).covers(boss, aimed, new Vec3(0.0D, 0.0D, 1.0D), 0.3D));
    }
}
