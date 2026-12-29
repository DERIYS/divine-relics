package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.items.BrokenGuard;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** A small chip of the Guardian Shield in the world. It goes along with whoever is thrown, falls, and lies on the ground for a moment. */
@OnlyIn(Dist.CLIENT)
final class ShieldChipParticle extends Particle {
    /** Where the raised shield is on the arm, from the feet: to the left, up and ahead. The two hands do not hold it alike. */
    private static final FlyingChip.Disc ON_RIGHT_ARM = new FlyingChip.Disc(new Vec3(-0.32D, 1.09D, 0.32D), new Vec3(-1.01D, 0.10D, 0.59D), new Vec3(-0.40D, 0.73D, -0.82D), new Vec3(-0.44D, -0.91D, -0.60D));
    private static final FlyingChip.Disc ON_LEFT_ARM = new FlyingChip.Disc(new Vec3(0.28D, 1.17D, 0.37D), new Vec3(0.39D, 0.33D, 1.06D), new Vec3(0.57D, 0.90D, -0.49D), new Vec3(-0.95D, 0.68D, 0.14D));
    /** Minecraft lets a particle fall by this much more with every tick. */
    private static final double USUAL_GRAVITY = 0.04D;
    private static final float SIZE = 1.17F;
    /** Lit like creatures and things in the hand. */
    private static final Vec3 LIGHT = new Vec3(0.2D, 1.0D, -0.7D).normalize();
    private static final Vec3 OTHER_LIGHT = new Vec3(-0.2D, 1.0D, 0.7D).normalize();

    private final FlyingChip chip;
    private final Player player;
    /** How much of the player's own way it goes along. */
    private final double share;
    private Vec3 last;
    private float tumbled;
    private float oldTumbled;

    private ShieldChipParticle(ClientLevel level, FlyingChip chip, Player player) {
        super(level, chip.from().x, chip.from().y, chip.from().z);
        this.chip = chip;
        this.player = player;
        this.last = player.position();
        this.share = 0.55D + 0.4D * this.random.nextDouble();
        this.xd = chip.speed().x;
        this.yd = chip.speed().y;
        this.zd = chip.speed().z;
        this.gravity = (float) (FlyingChip.GRAVITY / USUAL_GRAVITY);
        this.lifetime = 13 + this.random.nextInt(10);
        this.setSize(0.06F, 0.06F);
    }

    /** All chips of one hit. */
    static void fly(ClientLevel level, Player player, boolean right, BrokenGuard way) {
        float yaw = player.yBodyRot;
        FlyingChip.Disc disc = (right ? ON_RIGHT_ARM : ON_LEFT_ARM).turned(yaw, player.position());
        Vec3 push = FlyingChip.push(way).yRot(-yaw * Mth.DEG_TO_RAD);
        FlyingChip.of(level.random, disc, way, push, 1.0D).forEach(chip -> Minecraft.getInstance().particleEngine.add(new ShieldChipParticle(level, chip, player)));
    }

    @Override
    public void tick() {
        Vec3 moved = this.player.position().subtract(this.last).scale(this.share);
        this.last = this.player.position();
        this.oldTumbled = this.tumbled;
        super.tick();
        if (!this.onGround && !this.removed) {
            this.tumbled++;
            this.move(moved.x, Math.max(0.0D, moved.y), moved.z);
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        Vec3 eye = camera.getPosition();
        float x = (float) (Mth.lerp(partialTick, this.xo, this.x) - eye.x);
        float y = (float) (Mth.lerp(partialTick, this.yo, this.y) - eye.y + SIZE * this.chip.chip().size() / 32.0D);
        float z = (float) (Mth.lerp(partialTick, this.zo, this.z) - eye.z);
        Quaternion turn = this.chip.turned(Mth.lerp(partialTick, this.oldTumbled, this.tumbled));
        float size = SIZE * left((this.age + partialTick) / this.lifetime);
        int light = this.getLightColor(partialTick);
        this.chip.chip().draw((cx, cy, cz, u, v, normal) -> {
            Vector3f corner = new Vector3f(cx * size, cy * size, cz * size);
            corner.transform(turn);
            normal.transform(turn);
            float shade = shade(new Vec3(normal));
            buffer.vertex(x + corner.x(), y + corner.y(), z + corner.z()).uv(u, v).color(shade, shade, shade, 1.0F).uv2(light).endVertex();
        });
    }

    /** How much of a chip is left: it shrinks to nothing in the last quarter of its time. */
    static float left(float age) {
        double gone = Mth.clamp((age - 0.72D) / 0.28D, 0.0D, 1.0D);
        return (float) (1.0D - Math.pow(gone, 1.6D));
    }

    static float shade(Vec3 normal) {
        return (float) Math.min(1.0D, 0.4D + 0.6D * (Math.max(0.0D, normal.dot(LIGHT)) + Math.max(0.0D, normal.dot(OTHER_LIGHT))));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.TERRAIN_SHEET; // the picture of the shield lies on the same sheet as those of the blocks
    }
}
