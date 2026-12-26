package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The glowing part of a bursting Draupnir Spear: a flash with rays. Where the wielder strikes the ground it is a golden ring instead,
 * which runs out from the spear. All of it is one particle, in its own colours no matter how dark it is.
 */
@OnlyIn(Dist.CLIENT)
class SpearBlastParticle extends Particle {
    private static final ParticleRenderType GLOWING = new ParticleRenderType() {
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
            return "DIVINERELICS_SPEAR_BLAST";
        }
    };

    /** The gold of the spear, from the shadow to the shine. */
    private static final int[] GOLD = {0x6E4F20, 0xB28E45, 0xE0C274, 0xFFF3C8};
    private static final int WHITE = 0xFFFFFF;
    /** Where the light on the ring comes from. */
    private static final Vec3 LIGHT = new Vec3(0.35D, 0.85D, 0.4D).normalize();

    private static final double FLASH_STAYS = 4.5D;
    private static final double RAYS_STAY = 6.0D;
    private static final double RING_STAYS = 11.0D;
    /** Enough pieces for the ring to look round, along it and around its thickness. */
    private static final int RING_PIECES = 96;
    private static final int RING_SIDES = 10;

    private final SpearBlast.Size size;
    private final Vec3 middle;
    private final Vec3 axis;
    private final Vec3 side;
    private final Vec3 out;
    private final Vec3[] rays;

    SpearBlastParticle(ClientLevel level, SpearBlast.Size size, Vec3 middle, Vec3 axis) {
        super(level, middle.x, middle.y, middle.z);
        this.size = size;
        this.middle = middle;
        this.axis = axis;
        this.side = SpearBlast.across(axis);
        this.out = this.side.cross(axis);
        this.hasPhysics = false;
        this.lifetime = Mth.ceil(size.ring > 0.0D ? RING_STAYS : RAYS_STAY);
        this.rays = new Vec3[size.rays];
        for (int i = 0; i < this.rays.length; i++) {
            Vec3 way = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize();
            this.rays[i] = way.scale(size.flash * (0.9D + 1.2D * this.random.nextDouble()));
        }
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        double ticks = this.age + partialTick;
        Vec3 origin = this.middle.subtract(camera.getPosition());
        if (this.size.ring > 0.0D) {
            this.drawRing(buffer, origin, ticks / RING_STAYS);
        }
        if (this.size.flash > 0.0D) {
            this.drawFlash(buffer, camera, origin, ticks);
        }
    }

    private void drawFlash(VertexConsumer buffer, Camera camera, Vec3 origin, double ticks) {
        for (Vec3 ray : this.rays) {
            double part = ticks / RAYS_STAY;
            if (part < 1.0D) {
                double from = 0.75D * SpearBlast.slowingDown(part, 2.0D);
                double to = SpearBlast.slowingDown(Math.min(1.0D, part * 1.6D), 3.0D);
                if (to > from) {
                    Vec3[] corners = WindLineParticle.corners(origin.add(ray.scale(from)), origin.add(ray.scale(to)), 0.035D * (1.0D - part));
                    quad(buffer, corners[0], corners[1], corners[2], corners[3], mix(WHITE, GOLD[2], part * 1.5D), 1.0D - part * part);
                }
            }
        }
        double part = ticks / FLASH_STAYS;
        if (part < 1.0D) {
            double wide = this.size.flash * Math.min(1.0D, 0.35D + ticks * 0.8D) * (1.0D - part * part);
            Vec3 left = new Vec3(camera.getLeftVector());
            Vec3 up = new Vec3(camera.getUpVector());
            Vec3 slant = left.add(up).scale(Math.sqrt(0.5D));
            Vec3 otherSlant = left.subtract(up).scale(Math.sqrt(0.5D));
            square(buffer, origin, slant.scale(wide * 0.42D), otherSlant.scale(wide * 0.42D), GOLD[3], 0.35D);
            square(buffer, origin, left.scale(wide * 0.38D), up.scale(wide * 0.38D), GOLD[3], 0.6D);
            square(buffer, origin, slant.scale(wide * 0.3D), otherSlant.scale(wide * 0.3D), WHITE, 1.0D);
            square(buffer, origin, left.scale(wide * 0.26D), up.scale(wide * 0.26D), WHITE, 1.0D);
        }
    }

    /** A round golden ring that gets wider and thinner and fades. */
    private void drawRing(VertexConsumer buffer, Vec3 origin, double part) {
        if (part >= 1.0D) {
            return;
        }
        double radius = this.size.reach * (0.08D + 0.92D * SpearBlast.slowingDown(part, 2.5D));
        double thick = this.size.ring * (1.0D - 0.6D * part);
        double alpha = Math.min(1.0D, (1.0D - part) * 2.2D);
        double heat = 0.8D - part * 2.5D;
        Vec3[][] normals = new Vec3[RING_PIECES + 1][RING_SIDES + 1];
        Vec3[][] places = new Vec3[RING_PIECES + 1][RING_SIDES + 1];
        for (int i = 0; i <= RING_PIECES; i++) {
            double angle = Math.PI * 2.0D * i / RING_PIECES;
            Vec3 outwards = this.side.scale(Math.cos(angle)).add(this.out.scale(Math.sin(angle)));
            Vec3 core = origin.add(outwards.scale(radius));
            for (int k = 0; k <= RING_SIDES; k++) {
                double round = Math.PI * 2.0D * k / RING_SIDES;
                normals[i][k] = outwards.scale(Math.cos(round)).add(this.axis.scale(Math.sin(round)));
                places[i][k] = core.add(normals[i][k].scale(thick));
            }
        }
        for (int i = 0; i < RING_PIECES; i++) {
            for (int k = 0; k < RING_SIDES; k++) {
                // Only the sides that look at the camera, which is at 0, 0, 0.
                if (normals[i][k].add(normals[i + 1][k + 1]).dot(places[i][k]) >= 0.0D) {
                    continue;
                }
                this.ringCorner(buffer, places[i][k], normals[i][k], heat, alpha);
                this.ringCorner(buffer, places[i + 1][k], normals[i + 1][k], heat, alpha);
                this.ringCorner(buffer, places[i + 1][k + 1], normals[i + 1][k + 1], heat, alpha);
                this.ringCorner(buffer, places[i][k + 1], normals[i][k + 1], heat, alpha);
            }
        }
    }

    /** Polished gold: every corner gets its own shade, and the graphics card blends them, so no edges can be seen. */
    private void ringCorner(VertexConsumer buffer, Vec3 place, Vec3 normal, double heat, double alpha) {
        double light = 0.5D + 0.5D * normal.dot(LIGHT);
        double shine = Math.pow(Math.max(0.0D, normal.dot(LIGHT.subtract(place.normalize()).normalize())), 18.0D);
        double shade = Mth.clamp(light * 2.1D + shine, 0.0D, 2.999D);
        corner(buffer, place, mix(mix(GOLD[(int) shade], GOLD[(int) shade + 1], shade % 1.0D), WHITE, heat), alpha);
    }

    private static void square(VertexConsumer buffer, Vec3 middle, Vec3 right, Vec3 up, int color, double alpha) {
        quad(buffer, middle.subtract(right).subtract(up), middle.subtract(right).add(up), middle.add(right).add(up), middle.add(right).subtract(up), color, alpha);
    }

    private static int mix(int from, int to, double part) {
        double share = Mth.clamp(part, 0.0D, 1.0D);
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 255;
            int b = to >> shift & 255;
            color |= (int) (a + (b - a) * share) << shift;
        }
        return color;
    }

    private static void quad(VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double alpha) {
        for (Vec3 corner : new Vec3[]{a, b, c, d}) {
            corner(buffer, corner, color, alpha);
        }
    }

    private static void corner(VertexConsumer buffer, Vec3 place, int color, double alpha) {
        buffer.vertex(place.x, place.y, place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0D * Mth.clamp(alpha, 0.0D, 1.0D))).endVertex();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return GLOWING;
    }

    @Override
    public boolean shouldCull() {
        return false; // it is larger than the small box the game knows
    }
}
