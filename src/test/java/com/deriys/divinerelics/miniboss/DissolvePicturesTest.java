package com.deriys.divinerelics.miniboss;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MB-8: the pictures that say when which pixel of a boss dissolves fit its texture. With another layout, pieces of it would vanish at once or never. */
class DissolvePicturesTest {
    private static BufferedImage picture(String name) throws Exception {
        try (InputStream stream = Objects.requireNonNull(DissolvePicturesTest.class.getResourceAsStream("/assets/divinerelics/textures/entity/" + name + ".png"), name)) {
            return ImageIO.read(stream);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"traveller", "frost_ancient", "dreki"})
    void everyPixelOfTheTextureHasItsMoment(String boss) throws Exception {
        BufferedImage texture = picture(boss);
        BufferedImage when = picture(boss + "_dissolve");
        assertEquals(texture.getWidth(), when.getWidth());
        assertEquals(texture.getHeight(), when.getHeight());
        int[] many = new int[4];
        for (int x = 0; x < texture.getWidth(); x++) {
            for (int y = 0; y < texture.getHeight(); y++) {
                boolean painted = texture.getRGB(x, y) >>> 24 > 25;
                int moment = when.getRGB(x, y) >>> 24;
                assertTrue(!painted || moment > 0, boss + " has no moment for the pixel " + x + ", " + y);
                if (moment > 0) {
                    many[Math.min(3, moment / 64)]++;
                }
            }
        }
        for (int quarter : many) { // it goes bit by bit, not all at once
            assertTrue(quarter > 100, boss + " dissolves unevenly");
        }
    }
}
