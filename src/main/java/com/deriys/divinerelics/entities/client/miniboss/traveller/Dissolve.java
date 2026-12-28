package com.deriys.divinerelics.entities.client.miniboss.traveller;

import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How his body and then his sword dissolve in his death, pixel by pixel, from the head down. A picture of the same layout as his texture says when each
 * pixel goes: the later, the less transparent it is. Its colour is that of the glowing edge around the holes.
 * <p>
 * The game's shader for the dying dragon leaves out all pixels below a limit. First it draws what is still whole, then the real texture is laid exactly on
 * that, and at last the edge fills what is just about to go.
 */
@OnlyIn(Dist.CLIENT)
final class Dissolve extends RenderType {
    /** A pixel glows for so long before it goes, as a part of the whole death. */
    static final float EDGE = 0.07F;
    /** From then on nothing of his body is left that could throw a shadow. */
    private static final double BODY_GONE = 0.74D;
    /** And from then on nothing that a spear could stick in. */
    private static final double CHEST_GONE = 0.5D;

    private Dissolve(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    /** What is still whole. The alpha of its corners is the limit. */
    static RenderType whole(ResourceLocation when) {
        return limited("whole", when, LEQUAL_DEPTH_TEST);
    }

    /** What is just about to go: only where nothing whole is. */
    static RenderType edge(ResourceLocation when) {
        return limited("edge", when, new DepthTestStateShard("<", 513));
    }

    private static RenderType limited(String name, ResourceLocation when, DepthTestStateShard depth) {
        return create("divinerelics_dissolve_" + name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_ALPHA_SHADER)
                .setTextureState(new TextureStateShard(when, false, false))
                .setDepthTestState(depth)
                .createCompositeState(false));
    }

    /** A glow picture on what is still whole, as bright on every side as it was before: only the shader of the charged creeper leaves out the shading. */
    static RenderType glow(ResourceLocation picture) {
        return create("divinerelics_dissolve_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENERGY_SWIRL_SHADER)
                .setTextureState(new TextureStateShard(picture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setDepthTestState(EQUAL_DEPTH_TEST)
                .setCullState(NO_CULL)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false));
    }

    /** How much of his death is over, from 0 to 1. */
    static float part(Traveller traveller) {
        return traveller.isDoing(BossMove.DEATH) ? (float) Mth.clamp(TravellerGlow.seconds(traveller) * 20.0D / TravellerMoves.DEATH.getDuration(), 0.0D, 1.0D) : 0.0F;
    }

    static boolean holdsSpears(Traveller traveller) {
        return part(traveller) < CHEST_GONE;
    }

    static float shadow(Traveller traveller) {
        return (float) Math.max(0.0D, 1.0D - part(traveller) / BODY_GONE);
    }
}
