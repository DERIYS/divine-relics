package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.render.LightningArc;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.init.DRParticles;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A small bolt that stands in the air for a moment and takes another shape in every tick, see {@link LightningArc}. */
@OnlyIn(Dist.CLIENT)
public class LightningParticle extends Particle {
    /** Draws without shading, right through {@link UnshadedRenderType#LIGHTNING}. Also for {@link ShockRingParticle}. */
    static final ParticleRenderType UNSHADED = new ParticleRenderType() {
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
            return "DIVINERELICS_LIGHTNING";
        }
    };

    /** Bolts that are nearer to the camera than this are drawn thinner, so that they do not fill the screen. */
    private static final double CLOSE = 3.0D;
    private final Vec3 way;
    private final double width;
    private final long seed;
    private int delay;

    LightningParticle(ClientLevel level, Vec3 from, Vec3 way, double width, int lifetime, int delay) {
        super(level, from.x, from.y, from.z);
        this.way = way;
        this.width = width;
        this.lifetime = lifetime;
        this.delay = delay;
        this.seed = this.random.nextLong();
        this.hasPhysics = false;
    }

    @Override
    public void tick() {
        if (this.delay > 0) {
            this.delay--;
        } else if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        if (this.delay > 0) {
            return;
        }
        long shape = this.seed + this.age * 7919L;
        float left = 1.0F - (this.age + partialTick) / (this.lifetime + 1.0F);
        // Flickers instead of fading evenly.
        float alpha = Math.min(1.0F, left * 1.8F) * ((shape >> 7 & 3) == 0 ? 0.45F : 1.0F);
        Vec3 from = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        double distance = distanceToEye(from, this.way);
        if (distance > 0.5D) { // whoever flies through a bolt would only see a white wall otherwise
            LightningArc.draw(buffer, null, from, from.add(this.way), shape, this.width * Math.min(1.0D, distance / CLOSE), alpha);
        }
    }

    /** How close the straight line of the bolt comes to the camera, which is at the origin. */
    private static double distanceToEye(Vec3 from, Vec3 way) {
        double part = Math.max(0.0D, Math.min(1.0D, -from.dot(way) / Math.max(1.0E-6D, way.lengthSqr())));
        return from.add(way.scale(part)).length();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return UNSHADED;
    }

    @Override
    public boolean shouldCull() {
        return false; // it is longer than the small box the game knows
    }

    /** Bolts jump off the surface, others crawl along it a moment later, and smoke rises. */
    private static void burst(ClientLevel level, Vec3 place, Vec3 away) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        ParticleEngine engine = Minecraft.getInstance().particleEngine;
        for (int i = 0; i < 9 * amount; i++) {
            Vec3 way = FrostParticle.outwards(random, away).add(away.scale(0.35D)).normalize().scale(1.1D + 1.7D * random.nextDouble());
            engine.add(new LightningParticle(level, place, way, 0.030D + 0.018D * random.nextDouble(), 2 + random.nextInt(4), random.nextInt(4)));
        }
        for (int i = 0; i < 8 * amount; i++) {
            Vec3 way = FrostParticle.outwards(random, away);
            way = way.subtract(away.scale(way.dot(away))).normalize();
            Vec3 from = place.add(way.scale(0.3D + 0.9D * random.nextDouble())).add(away.scale(0.06D));
            engine.add(new LightningParticle(level, from, way.scale(0.7D + 1.1D * random.nextDouble()).add(away.scale(0.12D * random.nextDouble())), 0.022D, 3 + random.nextInt(4), 1 + random.nextInt(11)));
        }
        for (int i = 0; i < 14 * amount; i++) {
            Vec3 way = FrostParticle.outwards(random, away);
            way = way.subtract(away.scale(way.dot(away))).normalize().scale(0.10D + 0.13D * random.nextDouble()).add(away.scale(0.03D));
            FrostParticle.add(DRParticles.THUNDER_SMOKE.get(), place.add(way), way, 2.6F);
        }
        for (int i = 0; i < 12 * amount; i++) {
            FrostParticle.add(DRParticles.THUNDER_SMOKE.get(), place, away.scale(0.05D + 0.12D * random.nextDouble()).add(FrostParticle.outwards(random, away).scale(0.06D)), 3.4F);
        }
    }

    /** See {@link FrostParticle.FrostRegistration} for why this class must have a name of its own. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class LightningRegistration {
        private LightningRegistration() {
        }

        @SubscribeEvent
        public static void register(RegisterParticleProvidersEvent event) {
            event.register(DRParticles.LIGHTNING_ARC.get(), (options, level, x, y, z, xWay, yWay, zWay) ->
                    new LightningParticle(level, new Vec3(x, y, z), new Vec3(xWay, yWay, zWay), 0.026D, 2 + level.random.nextInt(4), 0));
            event.register(DRParticles.THUNDER_BURST.get(), (options, level, x, y, z, xSpeed, ySpeed, zSpeed) -> {
                burst(level, new Vec3(x, y, z), new Vec3(xSpeed, ySpeed, zSpeed).normalize());
                return null; // it only sets off the others
            });
        }
    }
}
