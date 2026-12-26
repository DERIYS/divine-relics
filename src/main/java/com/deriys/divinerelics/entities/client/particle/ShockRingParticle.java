package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.entities.entity.GroundSurface;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** A ring of light that runs outwards from one of Thor's blows: over the ground, up and down with it, or standing in the air. */
@OnlyIn(Dist.CLIENT)
class ShockRingParticle extends Particle {
    static final int LIGHT_BLUE = 0xBFE9FF;
    static final int BLUE = 0x4CB4F6;
    static final int RED = 0xFF4A5C;
    private static final int CORNERS = 40;
    private static final float[] SIN = new float[CORNERS + 1];
    private static final float[] COS = new float[CORNERS + 1];

    static {
        for (int i = 0; i <= CORNERS; i++) {
            SIN[i] = Mth.sin(Mth.TWO_PI * i / CORNERS);
            COS[i] = Mth.cos(Mth.TWO_PI * i / CORNERS);
        }
    }

    /** How the ring lies. */
    enum Plane {
        /** On the ground, following it. */
        GROUND,
        /** Upright, across the direction of the blow. */
        ACROSS,
        /** Always turned to the player. */
        CAMERA
    }

    private final Plane plane;
    /** Two directions across each other that span the plane. */
    private final Vec3 side;
    private final Vec3 up;
    private final double from;
    private final double to;
    private final double width;
    private final int color;
    private int delay;
    /** For a ring on the ground: how high it is at each corner, now and in the last tick. */
    private float[] heights;
    private float[] oldHeights;

    ShockRingParticle(ClientLevel level, Vec3 middle, Plane plane, Vec3 direction, double from, double to, double width, int color, int lifetime, int delay) {
        super(level, middle.x, middle.y, middle.z);
        this.plane = plane;
        this.side = plane == Plane.ACROSS ? new Vec3(direction.z, 0.0D, -direction.x) : new Vec3(1.0D, 0.0D, 0.0D);
        this.up = plane == Plane.ACROSS ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(0.0D, 0.0D, 1.0D);
        this.from = from;
        this.to = to;
        this.width = width;
        this.color = color;
        this.lifetime = lifetime;
        this.delay = delay;
        this.hasPhysics = false;
        if (plane == Plane.GROUND) {
            this.heights = new float[CORNERS + 1];
            this.oldHeights = new float[CORNERS + 1];
            this.measureGround();
            System.arraycopy(this.heights, 0, this.oldHeights, 0, this.heights.length);
        }
    }

    @Override
    public void tick() {
        if (this.delay > 0) {
            this.delay--;
        } else if (this.age++ >= this.lifetime) {
            this.remove();
        } else if (this.plane == Plane.GROUND) {
            float[] last = this.oldHeights;
            this.oldHeights = this.heights;
            this.heights = last;
            this.measureGround();
        }
    }

    private void measureGround() {
        double radius = this.radius(0.0F);
        for (int i = 0; i < CORNERS; i++) {
            double ground = GroundSurface.nearest(this.level, this.x + COS[i] * radius, this.z + SIN[i] * radius, this.y, 2, 3);
            // Over a hole or inside of a wall it keeps the height that it has there.
            this.heights[i] = Double.isInfinite(ground) ? this.oldHeights[i] : (float) (ground - this.y);
        }
        this.heights[CORNERS] = this.heights[0];
    }

    /** Fast at first, then slower and slower. */
    private double radius(float partialTick) {
        double left = 1.0D - Math.min(1.0D, (this.age + partialTick) / this.lifetime);
        return Mth.lerp(1.0D - Math.pow(left, 2.2D), this.from, this.to);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        if (this.delay > 0) {
            return;
        }
        float time = Math.min(1.0F, (this.age + partialTick) / this.lifetime);
        // The red warning has to be seen until the end, everything else dies down.
        float alpha = this.color == RED ? Math.min(1.0F, 4.0F * (1.0F - time)) : (float) Math.pow(1.0F - time, 1.2D);
        double radius = this.radius(partialTick);
        double band = this.width * (1.0D - 0.5D * time);
        this.band(buffer, camera, partialTick, Math.max(0.0D, radius - 5.0D * band), radius - band, 0.0F, 0.35F * alpha);
        this.band(buffer, camera, partialTick, radius - band, radius, alpha, alpha);
        this.band(buffer, camera, partialTick, radius, radius + 1.5D * band, 0.45F * alpha, 0.0F);
    }

    private void band(VertexConsumer buffer, Camera camera, float partialTick, double inner, double outer, float innerAlpha, float outerAlpha) {
        Vec3 eye = camera.getPosition();
        double sideX = this.side.x, sideY = this.side.y, sideZ = this.side.z;
        double upX = this.up.x, upY = this.up.y, upZ = this.up.z;
        if (this.plane == Plane.CAMERA) {
            sideX = camera.getLeftVector().x();
            sideY = camera.getLeftVector().y();
            sideZ = camera.getLeftVector().z();
            upX = camera.getUpVector().x();
            upY = camera.getUpVector().y();
            upZ = camera.getUpVector().z();
        }
        double x = this.x - eye.x;
        double y = this.y - eye.y;
        double z = this.z - eye.z;
        for (int i = 0; i < CORNERS; i++) {
            for (int corner = 0; corner < 4; corner++) {
                int at = corner == 0 || corner == 1 ? i : i + 1;
                boolean outside = corner == 1 || corner == 2;
                double distance = outside ? outer : inner;
                double height = this.plane == Plane.GROUND ? Mth.lerp(partialTick, this.oldHeights[at], this.heights[at]) + 0.07D : 0.0D;
                double a = COS[at] * distance;
                double b = SIN[at] * distance;
                buffer.vertex(x + sideX * a + upX * b, y + sideY * a + upY * b + height, z + sideZ * a + upZ * b)
                        .color(this.color >> 16 & 255, this.color >> 8 & 255, this.color & 255, (int) (255.0F * (outside ? outerAlpha : innerAlpha))).endVertex();
            }
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return LightningParticle.UNSHADED;
    }

    @Override
    public boolean shouldCull() {
        return false; // it is larger than the small box the game knows
    }
}
