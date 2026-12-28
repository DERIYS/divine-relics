package com.deriys.divinerelics.entities.client.gauntlet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the light in the gauntlet and the bridge beside the hotbar tell the wearer (promise HG-13). */
class GauntletGlowTest {
    private static double brightness(GauntletGlow glow, int row, double seconds) {
        double sum = 0.0D;
        for (int place = 0; place < GauntletGlow.PLACES; place++) {
            int color = glow.tint(row * GauntletGlow.PLACES + place, seconds);
            sum += (0.3D * (color >> 16 & 255) + 0.59D * (color >> 8 & 255) + 0.11D * (color & 255)) / 255.0D;
        }
        return sum / GauntletGlow.PLACES;
    }

    private static double all(GauntletGlow glow) {
        double sum = 0.0D;
        for (int row = 0; row < GauntletGlow.ROWS; row++) {
            for (double seconds = 0.0D; seconds < 5.0D; seconds += 0.5D) {
                sum += brightness(glow, row, seconds) / 10.0D;
            }
        }
        return sum / GauntletGlow.ROWS;
    }

    @Test
    void theLightRunsOutFromTheElbowTowardsTheStone() {
        GauntletGlow half = GauntletGlow.burning(150.0D, 0.5D, 150.0D, -1.0D);
        double burning = brightness(half, 2, 1.0D);
        double dark = brightness(half, 8, 1.0D);
        assertTrue(burning > 3.0D * dark, "the lower half should burn and the upper one be dark, but they are " + burning + " and " + dark);
        assertTrue(brightness(GauntletGlow.burning(295.0D, 0.02D, 5.0D, -1.0D), 0, 1.0D) > dark, "the stone burns until the end");
    }

    @Test
    void itFillsUpAgainAndIsBrighterWhenItCanBeUsed() {
        double before = 0.0D;
        for (double rests = 0.0D; rests <= 1.0D; rests += 0.25D) {
            double now = all(GauntletGlow.resting(100.0D, rests));
            assertTrue(now > before, "it should fill up");
            before = now;
        }
        assertTrue(all(GauntletGlow.READY) > 1.25D * before, "ready should be brighter than almost ready");
        assertTrue(all(GauntletGlow.burning(100.0D, 1.0D, 200.0D, -1.0D)) > 1.2D * all(GauntletGlow.READY), "protected should be brighter than ready");
    }

    @Test
    void aDodgeLetsItFlareUp() {
        assertTrue(all(GauntletGlow.burning(100.0D, 0.7D, 200.0D, 0.0D)) > 1.15D * all(GauntletGlow.burning(100.0D, 0.7D, 200.0D, 30.0D)));
    }

    @Test
    void theBridgeGetsShorterFromTheRight() {
        int before = GauntletHud.WIDTH * GauntletHud.HEIGHT;
        for (double left = 1.0D; left >= 0.0D; left -= 0.1D) {
            int lit = 0;
            int farthest = -1;
            for (int row = 0; row < GauntletHud.HEIGHT; row++) {
                for (int column = 0; column < GauntletHud.WIDTH; column++) {
                    int color = GauntletHud.pixel(column, row, left);
                    if (color >= 0 && (color & 255) > 180) {
                        lit++;
                        farthest = Math.max(farthest, column);
                    }
                }
            }
            assertTrue(lit < before, "with " + left + " left there are " + lit + " pixels, before that " + before);
            assertTrue(left > 0.55D || farthest <= GauntletHud.WIDTH / 2 + 1, "less than half is left, but it reaches " + farthest);
            before = lit;
        }
        assertEquals(0, before);
    }

    @Test
    void whatCrumblesGoesPixelByPixel() {
        for (double stays = 0.0D; stays < 0.9D; stays += 0.05D) {
            float alpha = LightPictures.alpha(stays) / 255.0F;
            assertTrue(alpha * (1.0D - Math.max(0.0D, stays - 0.03D)) >= LightPictures.LEFT_OUT, "a pixel that stays until " + stays + " goes too early");
            assertTrue(alpha * (1.0D - (stays + 0.03D)) < LightPictures.LEFT_OUT, "a pixel that stays until " + stays + " goes too late");
        }
    }
}
