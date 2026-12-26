package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.init.DRParticles;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Rises slowly like smoke, but is white and drawn with the render type of the runes and the lightning of Mjolnir: always in
 * its own colours, no matter how dark it is. That render type is solid, so the particle does not fade but shrinks at the end.
 */
@OnlyIn(Dist.CLIENT)
public class SpearSparkParticle extends TerrainParticle {
    /** The same picture as the glowing end of the thrown spear. */
    private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "item/draupnir_glow");

    /** The last part of its life in which it gets smaller. */
    private static final float SHRINKING = 0.4F;

    private static final ParticleRenderType UNSHADED = new ParticleRenderType() {
        @Override
        public void begin(BufferBuilder builder, TextureManager textureManager) {
            RenderSystem.depthMask(true);
            UnshadedRenderType.ITEM.setupRenderState();
            builder.begin(UnshadedRenderType.ITEM.mode(), UnshadedRenderType.ITEM.format());
        }

        @Override
        public void end(Tesselator tesselator) {
            tesselator.end();
            UnshadedRenderType.ITEM.clearRenderState();
            // The render type switches the depth test off when it is done, but the particles drawn after these need it.
            RenderSystem.enableDepthTest();
        }

        @Override
        public String toString() {
            return "DIVINERELICS_UNSHADED";
        }
    };

    private SpearSparkParticle(ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed, Blocks.WHITE_CONCRETE.defaultBlockState());
        this.setSprite(Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(TEXTURE));
        this.setColor(1.0F, 1.0F, 1.0F);
        this.lifetime = 24 + this.random.nextInt(17);
        this.quadSize = 0.05F + 0.05F * this.random.nextFloat();
        this.xd = (this.random.nextDouble() - 0.5D) * 0.012D;
        this.yd = 0.01D + 0.01D * this.random.nextDouble();
        this.zd = (this.random.nextDouble() - 0.5D) * 0.012D;
        this.gravity = -0.035F;
        this.friction = 0.97F;
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.quadSize * Mth.clamp((this.lifetime - this.age - partialTick) / (this.lifetime * SHRINKING), 0.0F, 1.0F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return UNSHADED;
    }

    /** The square of {@code SingleQuadParticle}, facing the camera, in the vertex format of the runes. */
    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        Vec3 view = camera.getPosition();
        float x = (float) (Mth.lerp(partialTick, this.xo, this.x) - view.x());
        float y = (float) (Mth.lerp(partialTick, this.yo, this.y) - view.y());
        float z = (float) (Mth.lerp(partialTick, this.zo, this.z) - view.z());
        float size = this.getQuadSize(partialTick);
        this.corner(consumer, camera, x, y, z, -size, -size, this.getU1(), this.getV1());
        this.corner(consumer, camera, x, y, z, -size, size, this.getU1(), this.getV0());
        this.corner(consumer, camera, x, y, z, size, size, this.getU0(), this.getV0());
        this.corner(consumer, camera, x, y, z, size, -size, this.getU0(), this.getV1());
    }

    private void corner(VertexConsumer consumer, Camera camera, float x, float y, float z, float right, float up, float u, float v) {
        Vector3f corner = new Vector3f(right, up, 0.0F);
        corner.transform(camera.rotation());
        consumer.vertex(x + corner.x(), y + corner.y(), z + corner.z()).color(this.rCol, this.gCol, this.bCol, this.alpha).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0.0F, 1.0F, 0.0F).endVertex();
    }

    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(RegisterParticleProvidersEvent event) {
            event.register(DRParticles.SPEAR_SPARK.get(), (options, level, x, y, z, xSpeed, ySpeed, zSpeed) ->
                    new SpearSparkParticle(level, x, y, z, xSpeed, ySpeed, zSpeed));
        }
    }
}
