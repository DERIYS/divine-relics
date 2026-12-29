package com.deriys.divinerelics.entities.client.runic;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Pictures of frozen ground lie outside of Java's own memory, which nobody tidies up: one that is forgotten stays until the game is closed. */
class FrostGroundTest {
    @Test
    void thePictureIsFreedAsSoonAsTheGraphicsCardHasIt() {
        NativeImage image = new NativeImage(16, 8, true);
        try (MockedConstruction<DynamicTexture> textures = Mockito.mockConstruction(DynamicTexture.class, (texture, context) -> {
            NativeImage pixels = (NativeImage) context.arguments().get(0);
            assertDoesNotThrow(() -> pixels.getPixelRGBA(3, 3), "it is needed until then");
            Mockito.doAnswer(call -> { // what the game does
                pixels.close();
                return null;
            }).when(texture).setPixels(Mockito.any());
        })) {
            FrostGround.handOver(image);
        }
        assertThrows(IllegalStateException.class, () -> image.getPixelRGBA(3, 3), "it is still there");
    }
}
