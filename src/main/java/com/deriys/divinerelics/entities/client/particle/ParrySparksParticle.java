package com.deriys.divinerelics.entities.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** A few square golden sparks and a short glow, where the Guardian Shield strikes a weapon aside. All of them together are one particle. */
@OnlyIn(Dist.CLIENT)
public final class ParrySparksParticle extends Particle {
    private static final int SPARKS = 11;
    private static final int GOLD = 0xFFC747;
    private static final int PALE = 0xFFF2B8;
    private static final int GLOW = 0xFFCC66;
    private static final float GLOW_TICKS = 2.2F;
    private static final int GLOW_CORNERS = 20;
    private static final int LONGEST = 7;

    private final double size;
    private final Vec3[] ways = new Vec3[SPARKS];
    private final float[] lives = new float[SPARKS];

    private ParrySparksParticle(ClientLevel level, Vec3 place, double size) {
        super(level, place.x, place.y, place.z);
        this.size = size;
        this.lifetime = LONGEST;
        this.hasPhysics = false;
        for (int i = 0; i < SPARKS; i++) {
            double around = Mth.TWO_PI * this.random.nextDouble();
            double up = 1.4D * this.random.nextDouble() - 0.3D;
            Vec3 way = new Vec3(Math.cos(around) * Math.cos(up), Math.sin(up) + 0.35D, Math.sin(around) * Math.cos(up));
            this.ways[i] = way.scale((0.10D + 0.12D * this.random.nextDouble()) * size);
            this.lives[i] = 3.0F + (LONGEST - 3.0F) * this.random.nextFloat();
        }
    }

    /** @param size 1 for sparks in the world, less for those right in front of one's own eyes */
    public static void fly(ClientLevel level, Vec3 place, double size) {
        Minecraft.getInstance().particleEngine.add(new ParrySparksParticle(level, place, size));
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        float time = this.age + partialTick;
        Vec3 middle = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        Vec3 left = new Vec3(camera.getLeftVector());
        Vec3 up = new Vec3(camera.getUpVector());
        for (int i = 0; i < GLOW_CORNERS && time < GLOW_TICKS; i++) {
            Vec3 from = middle.add(corner(left, up, i));
            Vec3 to = middle.add(corner(left, up, i + 1));
            GroundDecal.quad(buffer, middle, middle, to, from, GLOW, 0.55F * (1.0F - time / GLOW_TICKS), GLOW, 0.0F);
        }
        for (int i = 0; i < SPARKS; i++) {
            if (time < this.lives[i]) {
                Vec3 place = middle.add(this.ways[i].scale(time)).add(0.0D, -0.012D * time * time * this.size, 0.0D);
                double half = (0.05D - 0.03D * time / this.lives[i]) * this.size;
                Vec3 aside = left.scale(half);
                Vec3 above = up.scale(half);
                int color = i % 3 == 0 ? PALE : GOLD;
                GroundDecal.quad(buffer, place.add(aside).add(above), place.subtract(aside).add(above), place.subtract(aside).subtract(above), place.add(aside).subtract(above), color, 1.0F, color, 1.0F);
            }
        }
    }

    private Vec3 corner(Vec3 left, Vec3 up, int corner) {
        double angle = Mth.TWO_PI * corner / GLOW_CORNERS;
        return left.scale(Math.cos(angle) * 0.55D * this.size).add(up.scale(Math.sin(angle) * 0.55D * this.size));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return UnshadedParticles.LIGHTNING;
    }

    @Override
    public boolean shouldCull() {
        return false; // the sparks fly out of the small box the game knows
    }
}
