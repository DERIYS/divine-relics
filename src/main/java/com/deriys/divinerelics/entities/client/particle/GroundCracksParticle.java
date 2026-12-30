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

import java.util.ArrayList;
import java.util.List;

/**
 * Fine cracks in the ground where something struck it. They glow faintly for a moment and then fade. Only a hint: large ones were tried out and not wanted. The blocks
 * themselves are not changed.
 */
@OnlyIn(Dist.CLIENT)
class GroundCracksParticle extends Particle {
    /** The glow of Thor's lightning. */
    static final int BLUE = 0x3AA8F2;
    /** They stay dark. */
    static final int NO_GLOW = -1;
    private static final int BLACK = 0x07090C;
    private static final int LIFETIME = 45;
    private static final float OPENING_TICKS = 3.0F;
    private static final float GLOWING_TICKS = 16.0F;
    private static final int CORNERS = 20;
    /** So steep that it would hang in the air beside a block. */
    private static final float STEEPEST = 0.6F;

    private final double radius;
    private final int glow;
    private final List<Piece> pieces = new ArrayList<>();
    private final float[] ground;

    /** One straight part of a crack, from the place outwards. {@code start} says how far out it begins, 0 to 1. */
    private record Piece(Vec3 from, Vec3 to, double width, double endWidth, float start) {
    }

    GroundCracksParticle(ClientLevel level, Vec3 place, double radius, int cracks) {
        this(level, place, radius, cracks, BLUE);
    }

    /** @param glow the colour in which they glow at first, or {@link #NO_GLOW} */
    GroundCracksParticle(ClientLevel level, Vec3 place, double radius, int cracks, int glow) {
        super(level, place.x, place.y, place.z);
        this.glow = glow;
        place = GroundDecal.onGround(level, place);
        this.setPos(place.x, place.y, place.z);
        this.radius = radius;
        this.lifetime = LIFETIME;
        this.hasPhysics = false;
        this.ground = GroundDecal.heights(level, place, radius * 0.5D, CORNERS);
        double turn = this.random.nextDouble();
        for (int i = 0; i < cracks; i++) {
            double angle = Mth.TWO_PI * (i + turn + 0.5D * this.random.nextDouble()) / cracks;
            this.grow(place, Vec3.ZERO, angle, radius * (0.65D + 0.35D * this.random.nextDouble()), 0.016D + 0.006D * radius, 0.0D, true);
        }
    }

    private void grow(Vec3 place, Vec3 from, double angle, double length, double width, double way, boolean branches) {
        int parts = Math.max(2, (int) Math.ceil(length / 0.42D));
        double part = length / parts;
        for (int i = 0; i < parts; i++) {
            angle += 0.38D * this.random.nextGaussian();
            double x = from.x + Math.cos(angle) * part;
            double z = from.z + Math.sin(angle) * part;
            Vec3 to = new Vec3(x, GroundDecal.height(this.level, place, place.x + x, place.z + z), z);
            double next = width * (1.0D - 0.85D / parts * (branches ? 1.0D : 1.15D));
            if (Math.abs(to.y - from.y) < STEEPEST) {
                this.pieces.add(new Piece(from, to, width, Math.max(0.008D, next), (float) Math.min(1.0D, way / this.radius)));
            }
            if (branches && i > 0 && this.random.nextFloat() < 0.5F) {
                this.grow(place, to, angle + (this.random.nextBoolean() ? 0.8D : -0.8D), length * 0.32D, next * 0.7D, way + part, false);
            }
            from = to;
            width = Math.max(0.008D, next);
            way += part;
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
        float time = this.age + partialTick;
        float open = time / OPENING_TICKS;
        float glow = this.glow == NO_GLOW ? 0.0F : Mth.clamp(1.0F - time / GLOWING_TICKS, 0.0F, 1.0F);
        float left = Mth.clamp((this.lifetime - time) / 22.0F, 0.0F, 1.0F);
        Vec3 middle = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        // The scorched spot in the middle.
        GroundDecal.disc(buffer, middle, this.ground, this.radius * 0.5D, this.radius * 0.5D, 0.035D, BLACK, 0.20F * left * Math.min(1.0F, open), BLACK, 0.0F);
        for (Piece piece : this.pieces) {
            if (piece.start > open) {
                continue;
            }
            this.draw(buffer, middle, piece, 1.0D, 0.045D, BLACK, 0.42F * left);
            if (glow > 0.0F) {
                float light = glow * (1.0F - 0.4F * piece.start);
                this.draw(buffer, middle, piece, 1.2D, 0.055D, this.glow, 0.55F * light);
            }
        }
    }

    private void draw(VertexConsumer buffer, Vec3 middle, Piece piece, double thickness, double lift, int color, float alpha) {
        Vec3 way = piece.to.subtract(piece.from);
        Vec3 across = new Vec3(-way.z, 0.0D, way.x).normalize();
        Vec3 from = middle.add(piece.from.x, piece.from.y + lift, piece.from.z);
        Vec3 to = middle.add(piece.to.x, piece.to.y + lift, piece.to.z);
        Vec3 start = across.scale(piece.width * thickness);
        Vec3 end = across.scale(piece.endWidth * thickness);
        GroundDecal.quad(buffer, from.subtract(start), from.add(start), to.add(end), to.subtract(end), color, alpha, color, alpha);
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
