package com.deriys.divinerelics.entities.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** A round flash in the air, for the moment in which Thor's hands meet. */
@OnlyIn(Dist.CLIENT)
class FlashParticle extends Particle {
    private static final int WHITE = 0xF6FCFF;
    private static final int LIGHT = 0x7CCBFF;
    private static final int CORNERS = 20;

    private final double radius;

    FlashParticle(ClientLevel level, Vec3 place, double radius, int lifetime) {
        super(level, place.x, place.y, place.z);
        this.radius = radius;
        this.lifetime = lifetime;
        this.hasPhysics = false;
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
        Vec3 middle = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        Vec3 left = vector(camera.getLeftVector());
        Vec3 up = vector(camera.getUpVector());
        double size = this.radius * (0.6D + 0.7D * time);
        float alpha = 0.9F * (1.0F - time) * (float) Mth.clamp((middle.length() - 0.5D) / 2.0D, 0.2D, 1.0D);
        for (int i = 0; i < CORNERS; i++) {
            Vec3 from = middle.add(corner(left, up, i, size));
            Vec3 to = middle.add(corner(left, up, i + 1, size));
            Vec3 innerFrom = middle.lerp(from, 0.45D);
            Vec3 innerTo = middle.lerp(to, 0.45D);
            GroundDecal.quad(buffer, middle, middle, innerTo, innerFrom, WHITE, alpha, WHITE, 0.75F * alpha);
            GroundDecal.quad(buffer, innerFrom, innerTo, to, from, WHITE, 0.75F * alpha, LIGHT, 0.0F);
        }
    }

    private static Vec3 corner(Vec3 left, Vec3 up, int corner, double size) {
        double angle = Mth.TWO_PI * corner / CORNERS;
        return left.scale(Math.cos(angle) * size).add(up.scale(Math.sin(angle) * size));
    }

    private static Vec3 vector(Vector3f vector) {
        return new Vec3(vector.x(), vector.y(), vector.z());
    }

    @Override
    public ParticleRenderType getRenderType() {
        return UnshadedParticles.LIGHTNING;
    }

    @Override
    public boolean shouldCull() {
        return false;
    }
}
