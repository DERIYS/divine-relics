package com.deriys.divinerelics.entities.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Random;

/**
 * The energy that bursts out of the ground where Mjölnir or lightning strikes: for a moment the ground is white, and a crown of blue flames shoots up and
 * outwards from it. One particle draws all of it.
 */
@OnlyIn(Dist.CLIENT)
class ImpactCrownParticle extends Particle {
    private static final int WHITE = 0xF6FCFF;
    private static final int LIGHT = 0x9ADCFF;
    private static final int BLUE = 0x2B8FE0;
    private static final int FLAMES = 39;
    private static final int CORNERS = 28;

    private final double radius;
    private final double height;
    private final long seed;
    private final float[] ground;

    ImpactCrownParticle(ClientLevel level, Vec3 place, double radius, double height, int lifetime) {
        super(level, place.x, place.y, place.z);
        place = GroundDecal.onGround(level, place);
        this.setPos(place.x, place.y, place.z);
        this.radius = radius;
        this.height = height;
        this.lifetime = lifetime;
        this.hasPhysics = false;
        this.seed = this.random.nextLong();
        this.ground = GroundDecal.heights(level, place, radius, CORNERS);
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        float time = Math.min(1.0F, (this.age + partialTick) / this.lifetime);
        double grown = 1.0D - Math.pow(1.0D - Math.min(1.0D, time * 2.6D), 2.0D);
        Vec3 middle = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        // Whoever stands in the middle of it must still see something.
        float seen = (float) Mth.clamp((middle.length() - 0.8D) / (this.radius + 1.2D), 0.2D, 1.0D);
        float fade = (float) Math.pow(1.0F - time, 0.85D) * seen;

        double disc = this.radius * (0.55D + 0.6D * grown);
        GroundDecal.disc(buffer, middle, this.ground, disc, this.radius, 0.06D, WHITE, fade, LIGHT, 0.0F);

        Random random = new Random(this.seed);
        for (int i = 0; i < FLAMES; i++) {
            double angle = Mth.TWO_PI * (i + 0.8D * random.nextDouble()) / FLAMES;
            double length = 0.45D + 0.55D * random.nextDouble();
            boolean inner = i % 3 == 0;
            // They flicker from tick to tick.
            double flicker = 0.85D + 0.3D * new Random(this.seed + i * 31L + this.age * 7919L).nextDouble();
            double foot = this.radius * (inner ? 0.12D : 0.38D) * (0.7D + 0.6D * time);
            double reach = foot + this.radius * (inner ? 0.25D : 0.75D) * length * grown * (0.8D + 0.7D * time);
            double rise = this.height * (inner ? 1.25D : 0.90D) * length * flicker * grown * (1.0D - 0.45D * time);
            Vec3 way = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            Vec3 from = middle.add(way.scale(foot)).add(0.0D, 0.03D, 0.0D);
            Vec3 to = middle.add(way.scale(reach)).add(0.0D, rise, 0.0D);
            this.flame(buffer, from, to, this.radius * (inner ? 0.26D : 0.23D) * (1.0D - 0.35D * time), fade);
        }
    }

    /** White at the ground, light blue in the middle, and gone at the tip. Always turned to the player, so it is never seen from its thin side. */
    private void flame(VertexConsumer buffer, Vec3 from, Vec3 to, double width, float alpha) {
        Vec3 across = to.subtract(from).cross(from).normalize().scale(width);
        Vec3 middle = from.lerp(to, 0.42D);
        Vec3 half = across.scale(0.72D);
        GroundDecal.quad(buffer, from.subtract(across), from.add(across), middle.add(half), middle.subtract(half), WHITE, 0.90F * alpha, LIGHT, 0.66F * alpha);
        GroundDecal.quad(buffer, middle.subtract(half), middle.add(half), to, to, LIGHT, 0.66F * alpha, BLUE, 0.0F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return UnshadedParticles.LIGHTNING;
    }

    @Override
    public boolean shouldCull() {
        return false; // it is larger than the small box the game knows
    }
}
