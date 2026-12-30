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

/**
 * White-hot sparks that spray up from an impact, fall, and bounce once or twice. All of them together are one particle with a few numbers for each spark:
 * fifty particles of their own would cost many times as much.
 */
@OnlyIn(Dist.CLIENT)
class SparkShowerParticle extends Particle {
    private static final int HOT = 0xFFFFFF;
    private static final int COOLER = 0x6CC8FF;
    private static final double GRAVITY = 0.045D;
    private static final double DRAG = 0.955D;
    /** Numbers for each spark: place, place a tick ago, speed. */
    private static final int NUMBERS = 9;

    private final double[] sparks;
    /** The ground on which they bounce, compared with where they start. */
    private final double ground;
    private final int[] lives;

    /**
     * @param radius they start this far around the place at most
     * @param aside  how fast they fly to the side, in blocks per tick
     * @param up     how fast they fly up
     */
    SparkShowerParticle(ClientLevel level, Vec3 place, int count, double radius, double aside, double up) {
        this(level, place, count, radius, aside, up, Vec3.ZERO, 0.0D);
    }

    /**
     * @param push  all of them fly on in this direction as well
     * @param above how high above the ground they start
     */
    SparkShowerParticle(ClientLevel level, Vec3 place, int count, double radius, double aside, double up, Vec3 push, double above) {
        super(level, place.x, place.y, place.z);
        this.hasPhysics = false;
        this.ground = 0.03D - above;
        this.sparks = new double[count * NUMBERS];
        this.lives = new int[count];
        for (int i = 0; i < count; i++) {
            double angle = Mth.TWO_PI * this.random.nextDouble();
            double start = radius * Math.sqrt(this.random.nextDouble());
            double fast = 0.25D + 0.75D * this.random.nextDouble();
            int at = i * NUMBERS;
            this.sparks[at] = this.sparks[at + 3] = Math.cos(angle) * start;
            this.sparks[at + 1] = this.sparks[at + 4] = 0.1D;
            this.sparks[at + 2] = this.sparks[at + 5] = Math.sin(angle) * start;
            this.sparks[at + 6] = Math.cos(angle) * aside * fast + push.x * fast;
            this.sparks[at + 7] = up * (0.3D + 0.7D * this.random.nextDouble()) + push.y * fast;
            this.sparks[at + 8] = Math.sin(angle) * aside * fast + push.z * fast;
            this.lives[i] = 9 + this.random.nextInt(18);
            this.lifetime = Math.max(this.lifetime, this.lives[i]);
        }
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        for (int at = 0; at < this.sparks.length; at += NUMBERS) {
            System.arraycopy(this.sparks, at, this.sparks, at + 3, 3);
            this.sparks[at] += this.sparks[at + 6];
            this.sparks[at + 1] += this.sparks[at + 7];
            this.sparks[at + 2] += this.sparks[at + 8];
            this.sparks[at + 6] *= DRAG;
            this.sparks[at + 7] = (this.sparks[at + 7] - GRAVITY) * DRAG;
            this.sparks[at + 8] *= DRAG;
            if (this.sparks[at + 1] < this.ground && this.sparks[at + 7] < 0.0D) {
                this.sparks[at + 1] = this.ground;
                this.sparks[at + 6] *= 0.6D;
                this.sparks[at + 7] *= -0.4D;
                this.sparks[at + 8] *= 0.6D;
            }
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        Vec3 middle = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        for (int i = 0; i < this.lives.length; i++) {
            float left = 1.0F - (this.age + partialTick) / this.lives[i];
            if (left <= 0.0F) {
                continue;
            }
            int at = i * NUMBERS;
            Vec3 head = middle.add(Mth.lerp(partialTick, this.sparks[at + 3], this.sparks[at]), Mth.lerp(partialTick, this.sparks[at + 4], this.sparks[at + 1]),
                    Mth.lerp(partialTick, this.sparks[at + 5], this.sparks[at + 2]));
            Vec3 way = new Vec3(this.sparks[at + 6], this.sparks[at + 7], this.sparks[at + 8]);
            // The faster the longer, but they stay sparks: neither dots nor spears.
            Vec3 tail = head.subtract(way.normalize().scale(Mth.clamp(way.length() * 0.7D, 0.06D, 0.26D)));
            // Not thinner than a pixel when it is far away.
            double width = 0.009D + 0.0013D * head.length();
            Vec3 across = tail.subtract(head).cross(head).normalize().scale(width);
            float alpha = Math.min(1.0F, 2.5F * left);
            GroundDecal.quad(buffer, head.subtract(across), head.add(across), tail.add(across.scale(0.3D)), tail.subtract(across.scale(0.3D)), HOT, alpha, COOLER, 0.45F * alpha);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return UnshadedParticles.LIGHTNING;
    }

    @Override
    public boolean shouldCull() {
        return false; // the sparks fly far out of the small box the game knows
    }
}
