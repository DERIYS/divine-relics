package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A splinter of a burst Draupnir Spear: wood, gold or steel. It tumbles, falls, and lies on the ground for a moment. */
@OnlyIn(Dist.CLIENT)
public class SpearShardParticle extends TextureSheetParticle {
    private float spin;

    private SpearShardParticle(SpriteSet sprites, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        super(level, x, y, z);
        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;
        this.gravity = 0.8F;
        this.friction = 0.97F;
        this.lifetime = 18 + this.random.nextInt(20);
        this.quadSize = 0.09F + 0.05F * this.random.nextFloat();
        this.spin = (this.random.nextFloat() - 0.5F) * 1.6F;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        if (this.onGround) {
            this.spin = 0.0F;
        }
        this.roll += this.spin;
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.quadSize * Mth.clamp((this.lifetime - this.age - partialTick) / 6.0F, 0.0F, 1.0F);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return SpearBlast.litUp(super.getLightColor(partialTick), 10);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    /** See {@link FrostParticle.FrostRegistration} for why this class must have a name of its own. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class SpearShardRegistration {
        private SpearShardRegistration() {
        }

        @SubscribeEvent
        public static void register(RegisterParticleProvidersEvent event) {
            event.register(DRParticles.SPEAR_SHARD.get(), sprites -> (options, level, x, y, z, xSpeed, ySpeed, zSpeed) ->
                    new SpearShardParticle(sprites, level, x, y, z, xSpeed, ySpeed, zSpeed));
        }
    }
}
