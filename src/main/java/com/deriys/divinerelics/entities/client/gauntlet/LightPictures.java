package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/**
 * Skins and armor as they look when they are made of light: only bright and dark is left of their colours, so that a tint gives them any other one. It is worked out once for every picture.
 *
 * @param shines   what is seen
 * @param crumbles tells which pixels go first when a figure crumbles away: the shader leaves out a pixel whose alpha, times the one that is asked for, is less than a tenth
 */
@OnlyIn(Dist.CLIENT)
record LightPictures(DynamicTexture shines, DynamicTexture crumbles) {
    static final float LEFT_OUT = 0.1F;
    private static final Map<Integer, LightPictures> ALL = new HashMap<>();

    /** @param picture the number under which the graphics card knows it */
    static LightPictures of(int picture) {
        return ALL.computeIfAbsent(picture, LightPictures::make);
    }

    /** The graphics card may give the same number to another picture later. */
    static void forget() {
        ALL.values().forEach(pictures -> {
            pictures.shines.close();
            pictures.crumbles.close();
        });
        ALL.clear();
    }

    private static LightPictures make(int picture) {
        RenderSystem.bindTexture(picture);
        int width = Math.max(1, GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH));
        int height = Math.max(1, GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT));
        NativeImage shines = new NativeImage(width, height, false);
        shines.downloadTexture(0, false);
        NativeImage crumbles = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int color = shines.getPixelRGBA(x, y);
                boolean isThere = (color >>> 24) >= 255 * LEFT_OUT;
                double bright = (0.30D * (color & 255) + 0.59D * (color >> 8 & 255) + 0.11D * (color >> 16 & 255)) / 255.0D;
                int grey = (int) (255.0D * Math.min(1.0D, 0.55D + 0.75D * bright));
                shines.setPixelRGBA(x, y, isThere ? 0xFF000000 | grey << 16 | grey << 8 | grey : 0);
                crumbles.setPixelRGBA(x, y, isThere ? alpha(Shapes.chance(x, y)) << 24 | 0xFFFFFF : 0);
            }
        }
        return new LightPictures(new DynamicTexture(shines), new DynamicTexture(crumbles));
    }

    /** @param stays how long the pixel stays, from 0 to 1 */
    static int alpha(double stays) {
        return Mth.ceil(255.0D * Math.min(1.0D, LEFT_OUT / Math.max(LEFT_OUT, 1.0D - stays)));
    }
}
