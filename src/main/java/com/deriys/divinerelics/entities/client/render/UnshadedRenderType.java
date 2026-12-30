package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Shows parts of item models in exactly the colours they are painted in. Every render type of the game for items multiplies
 * them by the light and by the side a face looks at, down to 40 percent, even for faces with full emissivity. The shader of
 * the charged creeper does neither; only its additive blending is left out here, which would wash the colours out.
 */
@OnlyIn(Dist.CLIENT)
public final class UnshadedRenderType extends RenderType {
    public static final RenderType ITEM = create("divinerelics_item_unshaded", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENERGY_SWIRL_SHADER)
                    .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS, false, false))
                    .createCompositeState(false));

    /** Plain colours that can be seen through and from both sides, for the streaks behind a weapon. */
    static final RenderType TRAIL = plain("divinerelics_trail", true, COLOR_WRITE);
    /** The same, but everything is drawn in the order in which it comes: what comes last is on top. */
    public static final RenderType LIGHTNING = plain("divinerelics_lightning", false, COLOR_WRITE);
    /** For the bright core of the lightning from the sky: solid for everything drawn later, or the clouds would be painted over it. */
    static final RenderType LIGHTNING_CORE = plain("divinerelics_lightning_core", false, COLOR_DEPTH_WRITE);

    private static RenderType plain(String name, boolean farthestFirst, WriteMaskStateShard written) {
        return create(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, farthestFirst, CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(written)
                    .createCompositeState(false));
    }

    /** One corner of a light, for the types with plain colours. @param alpha from 0 to 1 */
    static void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 place, int color, float alpha) {
        buffer.vertex(matrix, (float) place.x, (float) place.y, (float) place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * alpha)).endVertex();
    }

    /** The same with a strength that may be beyond 0 and 1. */
    public static void corner(VertexConsumer buffer, Matrix4f matrix, Vec3 place, int color, double strong) {
        buffer.vertex(matrix, (float) place.x, (float) place.y, (float) place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0D * Mth.clamp(strong, 0.0D, 1.0D))).endVertex();
    }

    /** Only there to reach the building blocks of render types, which are protected. */
    private UnshadedRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }
}
