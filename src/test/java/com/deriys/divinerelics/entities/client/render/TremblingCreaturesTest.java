package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.client.runic.EffectsOnPaper;
import com.deriys.divinerelics.entities.entity.BrokEntity;
import com.deriys.divinerelics.entities.entity.DraugrEntity;
import com.deriys.divinerelics.entities.entity.HelWalkerEntity;
import com.deriys.divinerelics.entities.entity.SindriEntity;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib3.core.IAnimatable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

/** MO-9: whoever is stunned by the Motosignir trembles. GeckoLib does not tell anybody when it draws a creature, so its renderers have to ask for it. Thor and the bosses do it in the same place, but can not be made up in a test. */
class TremblingCreaturesTest {
    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        CommentedConfig settings = CommentedConfig.inMemory();
        DivineRelicsCommonConfig.SPEC.correct(settings);
        DivineRelicsCommonConfig.SPEC.setConfig(settings);
    }

    @AfterAll
    static void forgetTheSettings() {
        DivineRelicsCommonConfig.SPEC.setConfig(null);
    }

    private static <T extends LivingEntity & IAnimatable> void expect(Class<? extends CreatureRenderer<T>> renderer, Class<T> creature) {
        try (EffectsOnPaper paper = new EffectsOnPaper()) {
            CreatureRenderer<T> draws = mock(renderer, CALLS_REAL_METHODS);
            T one = mock(creature);
            assertEquals(Vec3.ZERO, draws.getRenderOffset(one, 0.5F), creature.getSimpleName() + " trembles for no reason");
            MotosignirClient.hearStun(one, 60);
            double farthest = 0.0D;
            for (int tick = 0; tick < 3; tick++) { // back and forth: at a single moment one may be right in the middle
                paper.tick();
                for (float partialTick = 0.0F; partialTick < 1.0F; partialTick += 0.1F) {
                    farthest = Math.max(farthest, draws.getRenderOffset(one, partialTick).length());
                }
            }
            assertTrue(farthest > 0.01D, creature.getSimpleName() + " should tremble, but is drawn aside by no more than " + farthest);
        }
    }

    @Test
    void theHuldraBrothersTremble() {
        expect(BrokRenderer.class, BrokEntity.class);
        expect(SindriRenderer.class, SindriEntity.class);
    }

    @Test
    void draugrAndHelWalkersTremble() {
        expect(DraugrRenderer.class, DraugrEntity.class);
        expect(HelWalkerRenderer.class, HelWalkerEntity.class);
    }
}
