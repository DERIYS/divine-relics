package com.deriys.divinerelics.entities.client.runic;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/** RU-8: whoever is frozen solid wears a crust of ice, for exactly as long as the server says. */
class IceCrustsTest {
    private final IceCrusts crusts = new IceCrusts();
    private final LivingEntity target = mock(LivingEntity.class);

    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    IceCrustsTest() {
        when(this.target.isAlive()).thenReturn(true);
        when(this.target.position()).thenReturn(Vec3.ZERO);
        when(this.target.getPosition(0.5F)).thenReturn(Vec3.ZERO);
    }

    private static boolean isShown(EffectsOnPaper paper) {
        return mockingDetails(paper.draw()).getInvocations().stream().anyMatch(call -> call.getMethod().getName().equals("box"));
    }

    /** In every one of so many ticks there is ice on it, and it does not burst before the last one. */
    private void expectIce(EffectsOnPaper paper, int ticks) {
        for (int i = 1; i <= ticks; i++) {
            this.expectBursts(paper, 0);
            paper.tick();
            assertTrue(isShown(paper), "no ice in tick " + i + " of " + ticks);
        }
    }

    private void expectBursts(EffectsOnPaper paper, int bursts) {
        paper.shapes().verify(() -> Shapes.iceBurst(any(), anyDouble(), anyInt()), times(bursts));
    }

    private void expectItBreaks(EffectsOnPaper paper) {
        this.expectBursts(paper, 1);
        for (int i = 0; i < 400; i++) {
            paper.tick();
            assertFalse(isShown(paper), "ice " + i + " ticks after its end");
        }
        this.expectBursts(paper, 1);
    }

    @Test
    void itLastsAsLongAsTheIce() {
        for (int ticks : new int[]{40, 199, 200, 300, 1200}) {
            try (EffectsOnPaper paper = new EffectsOnPaper()) {
                this.crusts.freeze(this.target, ticks);
                this.expectIce(paper, ticks);
                this.expectItBreaks(paper);
            }
        }
    }

    /** Every blow freezes for longer. Together that is more than any single one. */
    @Test
    void itGoesOnWhenTheIceIsMadeToLastLonger() {
        try (EffectsOnPaper paper = new EffectsOnPaper()) {
            for (int blow = 0; blow < 8; blow++) {
                this.crusts.freeze(this.target, 60);
                this.expectIce(paper, 45);
            }
            this.expectIce(paper, 15);
            this.expectItBreaks(paper);
        }
    }

    @Test
    void itBreaksEarlierWhenTheServerSaysSo() {
        try (EffectsOnPaper paper = new EffectsOnPaper()) {
            this.crusts.freeze(this.target, 100);
            this.expectIce(paper, 30);
            this.crusts.freeze(this.target, 5);
            this.expectIce(paper, 5);
            this.expectItBreaks(paper);
        }
    }

    @Test
    void whoeverIsDeadWearsNone() {
        try (EffectsOnPaper paper = new EffectsOnPaper()) {
            this.crusts.freeze(this.target, 100);
            this.expectIce(paper, 30);
            when(this.target.isAlive()).thenReturn(false);
            assertFalse(isShown(paper));
            for (int i = 0; i < 100; i++) {
                paper.tick();
            }
            this.expectBursts(paper, 0);
        }
    }
}
