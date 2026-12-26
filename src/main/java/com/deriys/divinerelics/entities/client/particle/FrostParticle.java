package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRParticles;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The cold of the Leviathan Axe: mist, flakes and splinters of ice, and the burst of all three where it hits. Also the smoke of Mjölnir. */
@OnlyIn(Dist.CLIENT)
public class FrostParticle extends TextureSheetParticle {
    /** The ice catches a little light even in the dark. */
    private static final int LEAST_LIGHT = 6;

    /** Like Minecraft's own for translucent particles, but it hides nothing behind it. Smoke that can hardly be seen would cut holes into flashes and lightning otherwise. */
    private static final ParticleRenderType SMOKE_SHEET = new ParticleRenderType() {
        @Override
        public void begin(BufferBuilder builder, TextureManager textureManager) {
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public void end(Tesselator tesselator) {
            tesselator.end();
            RenderSystem.depthMask(true);
        }

        @Override
        public String toString() {
            return "DIVINERELICS_SMOKE";
        }
    };

    private enum Kind {
        /** Cold air: spreads, slows down quickly and sinks. */
        MIST(0.86F, 0.018F, 0.42F),
        /** Sways while it falls. */
        FLAKE(0.93F, 0.05F, 1.0F),
        /** Flies like a stone, stays where it falls and melts. */
        SHARD(0.975F, 0.85F, 1.0F),
        /** Dark, hot air: spreads and rises. */
        SMOKE(0.88F, -0.03F, 0.85F);

        private final float friction;
        private final float gravity;
        private final float alpha;

        Kind(float friction, float gravity, float alpha) {
            this.friction = friction;
            this.gravity = gravity;
            this.alpha = alpha;
        }
    }

    private final Kind kind;
    private final float spin;
    private final float phase;

    private FrostParticle(Kind kind, SpriteSet sprites, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        super(level, x, y, z);
        this.kind = kind;
        this.friction = kind.friction;
        this.gravity = kind.gravity;
        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;
        this.phase = this.random.nextFloat() * Mth.TWO_PI;
        this.roll = this.phase;
        this.oRoll = this.phase;
        float spread = this.random.nextFloat();
        switch (kind) {
            case MIST -> {
                this.lifetime = 14 + this.random.nextInt(14);
                this.quadSize = 0.12F + 0.07F * spread;
                this.spin = (this.random.nextFloat() - 0.5F) * 0.06F;
                float shade = 0.88F + 0.12F * spread;
                this.setColor(shade * 0.93F, shade, 1.0F);
            }
            case SMOKE -> {
                this.lifetime = 24 + this.random.nextInt(22);
                this.quadSize = 0.12F + 0.07F * spread;
                this.spin = (this.random.nextFloat() - 0.5F) * 0.05F;
                float shade = 0.24F + 0.24F * this.random.nextFloat();
                this.setColor(shade * 0.92F, shade * 0.97F, shade * 1.1F);
            }
            case FLAKE -> {
                this.lifetime = 24 + this.random.nextInt(26);
                this.quadSize = 0.045F + 0.035F * spread;
                this.spin = (this.random.nextFloat() - 0.5F) * 0.12F;
            }
            default -> {
                this.lifetime = 22 + this.random.nextInt(22);
                this.quadSize = 0.055F + 0.075F * spread * spread;
                this.spin = (this.random.nextFloat() - 0.5F) * 1.3F;
            }
        }
        this.setAlpha(kind == Kind.MIST || kind == Kind.SMOKE ? 0.0F : kind.alpha);
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        if (!this.onGround) {
            this.roll += this.spin;
        }
        float time = Math.min(1.0F, (float) this.age / this.lifetime);
        switch (this.kind) {
            case MIST, SMOKE -> this.setAlpha(this.kind.alpha * Math.min(1.0F, this.age / 2.0F) * (1.0F - time) * (1.0F - 0.4F * time));
            case FLAKE -> {
                this.xd += Mth.sin(this.age * 0.35F + this.phase) * 0.0025D;
                this.zd += Mth.cos(this.age * 0.29F + this.phase) * 0.0025D;
                this.setAlpha(Math.min(1.0F, (1.0F - time) * 3.0F));
            }
            default -> {
            }
        }
    }

    @Override
    public float getQuadSize(float partialTick) {
        float time = Mth.clamp((this.age + partialTick) / this.lifetime, 0.0F, 1.0F);
        return switch (this.kind) {
            case MIST, SMOKE -> this.quadSize * (0.55F + 1.35F * (1.0F - (1.0F - time) * (1.0F - time)));
            case FLAKE -> this.quadSize;
            case SHARD -> this.quadSize * Math.min(1.0F, (1.0F - time) * 4.0F);
        };
    }

    @Override
    protected int getLightColor(float partialTick) {
        int light = super.getLightColor(partialTick);
        if (this.kind == Kind.SMOKE) {
            return light;
        }
        return LightTexture.pack(Math.max(LightTexture.block(light), LEAST_LIGHT), LightTexture.sky(light));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return this.kind == Kind.SMOKE ? SMOKE_SHEET : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** Ice splinters fly off the surface, mist rolls along it, and snow hangs in the air. */
    private static void burst(ClientLevel level, Vec3 place, Vec3 away) {
        RandomSource random = level.random;
        double amount = amount();
        for (int i = 0; i < 20 * amount; i++) {
            Vec3 way = away.scale(0.55D).add(outwards(random, away).scale(0.75D)).scale(0.12D + 0.26D * random.nextDouble()).add(0.0D, 0.07D, 0.0D);
            add(DRParticles.FROST_SHARD.get(), place, way, 1.0F);
        }
        for (int i = 0; i < 12 * amount; i++) {
            Vec3 way = outwards(random, away);
            way = way.subtract(away.scale(way.dot(away))).normalize().scale(0.10D + 0.12D * random.nextDouble()).add(away.scale(0.025D));
            add(DRParticles.FROST_MIST.get(), place.add(way), way, 2.3F);
        }
        for (int i = 0; i < 6 * amount; i++) {
            add(DRParticles.FROST_MIST.get(), place, away.scale(0.05D + 0.09D * random.nextDouble()).add(outwards(random, away).scale(0.05D)), 3.0F);
        }
        for (int i = 0; i < 18 * amount; i++) {
            add(DRParticles.FROST_FLAKE.get(), place, outwards(random, away).scale(0.05D + 0.17D * random.nextDouble()).add(away.scale(0.05D)), 1.0F);
        }
    }

    /** How many particles the player wants to see, from the video settings. */
    static double amount() {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0D;
            case DECREASED -> 0.5D;
            case MINIMAL -> 0.15D;
        };
    }

    /** Any direction on the side of the surface that {@code away} points to. */
    static Vec3 outwards(RandomSource random, Vec3 away) {
        Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
        double side = way.dot(away);
        return side < 0.0D ? way.subtract(away.scale(2.0D * side)) : way;
    }

    public static void add(SimpleParticleType type, Vec3 place, Vec3 speed, float scale) {
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(type, place.x, place.y, place.z, speed.x, speed.y, speed.z);
        if (particle != null) {
            particle.scale(scale);
        }
    }

    /**
     * Must not have the same name as the one in {@link SpearSparkParticle}: Forge tells event handlers apart only by package, simple class name and
     * method. With equal names it called that one twice and this one never, and the game crashed when it loaded the pictures.
     */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class FrostRegistration {
        private FrostRegistration() {
        }

        @SubscribeEvent
        public static void register(RegisterParticleProvidersEvent event) {
            event.register(DRParticles.FROST_MIST.get(), provider(Kind.MIST));
            event.register(DRParticles.FROST_FLAKE.get(), provider(Kind.FLAKE));
            event.register(DRParticles.FROST_SHARD.get(), provider(Kind.SHARD));
            event.register(DRParticles.THUNDER_SMOKE.get(), provider(Kind.SMOKE));
            event.register(DRParticles.FROST_BURST.get(), (options, level, x, y, z, xSpeed, ySpeed, zSpeed) -> {
                burst(level, new Vec3(x, y, z), new Vec3(xSpeed, ySpeed, zSpeed).normalize());
                return null; // it only sets off the others
            });
        }

        private static ParticleEngine.SpriteParticleRegistration<SimpleParticleType> provider(Kind kind) {
            return sprites -> (options, level, x, y, z, xSpeed, ySpeed, zSpeed) -> new FrostParticle(kind, sprites, level, x, y, z, xSpeed, ySpeed, zSpeed);
        }
    }
}
