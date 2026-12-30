package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.DivineRelics;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * How ice that one can look through is drawn. It is drawn twice: first only how far away it is, then its colours. So one sees one layer of ice and the body behind it, and never ice
 * behind ice.
 * <p>
 * Its picture is made out of the packed ice of the resource pack that is in use, only paler. Snow and frost on it are the same white that a creeper gets before it explodes.
 */
@OnlyIn(Dist.CLIENT)
final class IceRenderType extends RenderType {
    private static final ResourceLocation PICTURE = new ResourceLocation(DivineRelics.MODID, "ice_around_somebody");
    static final RenderType DEPTH = create("divinerelics_ice_depth", new WriteMaskStateShard(false, true));
    static final RenderType COLOR = create("divinerelics_ice", COLOR_WRITE);
    private static boolean painted;

    private static RenderType create(String name, WriteMaskStateShard written) {
        return create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 65536, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER)
                .setTextureState(new TextureStateShard(PICTURE, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setWriteMaskState(written)
                .createCompositeState(false));
    }

    /** Only there to reach the building blocks of render types, which are protected. */
    private IceRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    /** Before anything is drawn with it. */
    static void paint() {
        if (painted) {
            return;
        }
        painted = true;
        TextureAtlasSprite ice = Canvas.sprite(Canvas.ICE);
        int size = ice.getWidth();
        NativeImage image = new NativeImage(size, size, false);
        for (int i = 0; i < size * size; i++) {
            int pixel = ice.getPixelRGBA(0, i % size, i / size); // the game keeps its pictures the other way around
            double red = (pixel & 255) / 255.0D;
            double green = (pixel >> 8 & 255) / 255.0D;
            double blue = (pixel >> 16 & 255) / 255.0D;
            double grey = 0.3D * red + 0.5D * green + 0.2D * blue;
            double shade = 1.04D * (0.94D + 0.12D * Grain.at(i, 3, 0));
            image.setPixelRGBA(i % size, i / size, 0xFF000000 | part(shade * Mth.lerp(0.75D, blue, grey * 1.17D)) << 16 | part(shade * Mth.lerp(0.75D, green, grey * 1.09D)) << 8 | part(shade * Mth.lerp(0.75D, red, grey * 0.92D)));
        }
        Minecraft.getInstance().getTextureManager().register(PICTURE, new DynamicTexture(image));
    }

    private static int part(double much) {
        return Mth.clamp((int) Math.round(255.0D * much), 0, 255);
    }

    /** Another resource pack has other ice. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class IcePictures {
        private IcePictures() {
        }

        @SubscribeEvent
        public static void onStitched(TextureStitchEvent.Post event) {
            if (event.getAtlas().location().equals(TextureAtlas.LOCATION_BLOCKS)) {
                painted = false;
            }
        }
    }
}
