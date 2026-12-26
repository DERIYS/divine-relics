package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.DivineRelics;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How the fire of the Blades of Chaos is drawn: out of one picture and with the shader of the game's own particles, so all of it together is hardly more work than a
 * single object. Its pixels are either there or not, never half; how many are there follows from the alpha of the picture times the one that is asked for.
 */
@OnlyIn(Dist.CLIENT)
public final class FireRenderType extends RenderType {
    private static final ResourceLocation PICTURE = new ResourceLocation(DivineRelics.MODID, "textures/effect/blades_of_chaos_fire.png");
    static final float SHEET = 512.0F;
    /** Flames, sparks, burning paths. */
    public static final RenderType FIRE = create("divinerelics_blades_fire", NO_TRANSPARENCY, COLOR_DEPTH_WRITE, NO_LAYERING);
    /** The same on the ground, which must not flicker through. */
    public static final RenderType GROUND = create("divinerelics_blades_ground", NO_TRANSPARENCY, COLOR_DEPTH_WRITE, POLYGON_OFFSET_LAYERING);
    /** Light on the ground: this may be half transparent. */
    public static final RenderType SOFT = create("divinerelics_blades_soft", TRANSLUCENT_TRANSPARENCY, COLOR_WRITE, POLYGON_OFFSET_LAYERING);
    /** Light that makes everything behind it brighter. */
    public static final RenderType LIGHT = create("divinerelics_light", LIGHTNING_TRANSPARENCY, COLOR_WRITE, POLYGON_OFFSET_LAYERING);

    /** A part of the picture, in pixels. */
    public record Tile(float x, float y, float width, float height) {
        /** One of many pictures of the same size, side by side and one above the other. */
        public Tile cell(int column, int row) {
            return new Tile(this.x + column * this.width, this.y + row * this.height, this.width, this.height);
        }
    }

    public static final Tile WHITE = new Tile(402.0F, 210.0F, 4.0F, 4.0F);
    public static final Tile GLOW = new Tile(400.0F, 220.0F, 32.0F, 32.0F);
    public static final Tile[] BALLS = {new Tile(0.0F, 356.0F, 8.0F, 8.0F), new Tile(0.0F, 300.0F, 14.0F, 14.0F), new Tile(0.0F, 204.0F, 24.0F, 24.0F)};
    public static final int BALL_STEPS = 16;
    public static final int BALL_KINDS = 4;
    static final Tile FLAME = new Tile(0.0F, 388.0F, 7.0F, 9.0F);
    static final int FLAME_STEPS = 24;
    static final int FLAME_POWERS = 3;

    /** Something that lies on the ground, out of another picture. */
    public static RenderType ground(ResourceLocation picture) {
        return create("divinerelics_ground_" + picture.getPath(), NO_TRANSPARENCY, COLOR_DEPTH_WRITE, POLYGON_OFFSET_LAYERING, picture);
    }

    private static RenderType create(String name, TransparencyStateShard transparency, WriteMaskStateShard written, LayeringStateShard layering) {
        return create(name, transparency, written, layering, PICTURE);
    }

    private static RenderType create(String name, TransparencyStateShard transparency, WriteMaskStateShard written, LayeringStateShard layering, ResourceLocation picture) {
        return create(name, DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 32768, false, false, CompositeState.builder()
                .setShaderState(new ShaderStateShard(GameRenderer::getParticleShader))
                .setTextureState(new TextureStateShard(picture, false, false))
                .setTransparencyState(transparency)
                .setLightmapState(LIGHTMAP)
                .setCullState(NO_CULL)
                .setWriteMaskState(written)
                .setLayeringState(layering)
                .createCompositeState(false));
    }

    /** Only there to reach the building blocks of render types, which are protected. */
    private FireRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    // ---------------------------------------------------------------- quads

    public static void vertex(VertexConsumer buffer, Matrix4f pose, Vec3 place, float u, float v, int color, float alpha, int light) {
        buffer.vertex(pose, (float) place.x, (float) place.y, (float) place.z).uv(u / SHEET, v / SHEET).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * alpha)).uv2(light).endVertex();
    }

    /** One colour that glows by itself. */
    public static void plain(VertexConsumer buffer, Matrix4f pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        float u = WHITE.x + 2.0F;
        float v = WHITE.y + 2.0F;
        vertex(buffer, pose, a, u, v, color, 1.0F, LightTexture.FULL_BRIGHT);
        vertex(buffer, pose, b, u, v, color, 1.0F, LightTexture.FULL_BRIGHT);
        vertex(buffer, pose, c, u, v, color, 1.0F, LightTexture.FULL_BRIGHT);
        vertex(buffer, pose, d, u, v, color, 1.0F, LightTexture.FULL_BRIGHT);
    }

    /** A picture, from its upper left corner around to the upper right one. */
    public static void picture(VertexConsumer buffer, Matrix4f pose, Tile tile, Vec3 upperLeft, Vec3 lowerLeft, Vec3 lowerRight, Vec3 upperRight, int color, float alpha, int light) {
        vertex(buffer, pose, upperLeft, tile.x, tile.y, color, alpha, light);
        vertex(buffer, pose, lowerLeft, tile.x, tile.y + tile.height, color, alpha, light);
        vertex(buffer, pose, lowerRight, tile.x + tile.width, tile.y + tile.height, color, alpha, light);
        vertex(buffer, pose, upperRight, tile.x + tile.width, tile.y, color, alpha, light);
    }
}
