package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Draws particles in their own colours, no matter how dark it is: right through {@link UnshadedRenderType#LIGHTNING}. */
@OnlyIn(Dist.CLIENT)
enum UnshadedParticles implements ParticleRenderType {
    LIGHTNING, SPEAR_BLAST;

    @Override
    public void begin(BufferBuilder builder, TextureManager textureManager) {
        RenderSystem.depthMask(false);
        UnshadedRenderType.LIGHTNING.setupRenderState();
        builder.begin(UnshadedRenderType.LIGHTNING.mode(), UnshadedRenderType.LIGHTNING.format());
    }

    @Override
    public void end(Tesselator tesselator) {
        tesselator.end();
        UnshadedRenderType.LIGHTNING.clearRenderState();
        // The render type switches the depth test off when it is done, but the particles drawn after these need it.
        RenderSystem.enableDepthTest();
    }

    @Override
    public String toString() {
        return "DIVINERELICS_" + this.name();
    }
}
