package com.deriys.divinerelics.entities.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/** Moving air, drawn as a thin, half transparent line that bends and fades. It is lit by the world and does not glow. */
@OnlyIn(Dist.CLIENT)
abstract class WindLineParticle extends TextureSheetParticle {
    private static final int PIECES = 10;
    /** Closer to the camera than this they are not drawn: they would cross the whole picture. */
    private static final double CLEARANCE = 0.7D;
    /** Far away a line would be thinner than a pixel and flicker; it is never narrower than this share of its distance. */
    private static final double LEAST_WIDTH = 0.0008D;

    /** The white picture of all lines, set when the game loads its particles. */
    static SpriteSet sprites;

    /** Ticks after which the line appears, and how many it stays. */
    private final double delay;
    private final double stays;
    private final double halfWidth;
    private final float strength;

    WindLineParticle(ClientLevel level, Vec3 place, double delay, double stays, double halfWidth, float strength) {
        super(level, place.x, place.y, place.z);
        this.delay = delay;
        this.stays = stays;
        this.halfWidth = halfWidth;
        this.strength = strength;
        this.lifetime = Mth.ceil(delay + stays);
        this.hasPhysics = false;
        this.setSprite(sprites.get(this.random));
    }

    /**
     * A point of the line in the world, or null where the line has not come yet.
     *
     * @param share 0 for its back end, 1 for its front end
     * @param part  how much of its time is over
     * @param ticks the same in ticks
     */
    @Nullable
    abstract Vec3 point(double share, double part, double ticks);

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        double ticks = this.age + partialTick - this.delay;
        if (ticks < 0.0D || ticks >= this.stays) {
            return;
        }
        double part = ticks / this.stays;
        double width = this.halfWidth * (1.0D - 0.5D * part);
        float alpha = (float) (this.strength * Math.pow(1.0D - part, 0.8D));
        int light = this.getLightColor(partialTick);
        Vec3 before = null;
        for (int i = 0; i <= PIECES; i++) {
            Vec3 point = this.point((double) i / PIECES, part, ticks);
            if (point == null) {
                break;
            }
            Vec3 next = point.subtract(camera.getPosition());
            if (before != null && Math.min(before.lengthSqr(), next.lengthSqr()) > CLEARANCE * CLEARANCE) {
                this.piece(buffer, before, next, width, alpha, light);
            }
            before = next;
        }
    }

    private void piece(VertexConsumer buffer, Vec3 from, Vec3 to, double halfWidth, float alpha, int light) {
        Vec3[] corners = corners(from, to, halfWidth);
        this.corner(buffer, corners[0], this.getU0(), this.getV0(), alpha, light);
        this.corner(buffer, corners[1], this.getU0(), this.getV1(), alpha, light);
        this.corner(buffer, corners[2], this.getU1(), this.getV1(), alpha, light);
        this.corner(buffer, corners[3], this.getU1(), this.getV0(), alpha, light);
    }

    /** A flat piece of the line. Its front looks at the camera, which is at 0, 0, 0; the game does not draw the back. */
    static Vec3[] corners(Vec3 from, Vec3 to, double halfWidth) {
        Vec3 across = from.cross(to.subtract(from)).normalize();
        Vec3 fromWidth = across.scale(Math.max(halfWidth, from.length() * LEAST_WIDTH));
        Vec3 toWidth = across.scale(Math.max(halfWidth, to.length() * LEAST_WIDTH));
        return new Vec3[]{from.subtract(fromWidth), from.add(fromWidth), to.add(toWidth), to.subtract(toWidth)};
    }

    private void corner(VertexConsumer buffer, Vec3 place, float u, float v, float alpha, int light) {
        buffer.vertex(place.x, place.y, place.z).uv(u, v).color(0.96F, 0.98F, 1.0F, alpha).uv2(light).endVertex();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public boolean shouldCull() {
        return false; // it is longer than the small box the game knows
    }
}
