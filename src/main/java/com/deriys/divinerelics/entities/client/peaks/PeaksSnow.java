package com.deriys.divinerelics.entities.client.peaks;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.peaks.ValkyriePeaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Snow that the wind blows off the peaks around {@link ValkyriePeaks}, and the spray of the four waterfalls. The sky there is always clear, whatever the weather is at home. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class PeaksSnow {
    /** So many new flakes in every tick, and how far away they appear: none right before the eyes, and most of them far off, where the peaks are. */
    private static final int FLAKES = 24;
    private static final double NEAREST = 7.0D;
    private static final double FARTHEST = 34.0D;
    private static final double HIGHEST = 16.0D;
    /** Small ones. */
    private static final float SIZE = 0.8F;
    /** From the west, a little uneven. */
    private static final double WIND = 0.16D;
    private static final double ASIDE = 0.05D;
    private static final double[][] WATERFALLS = {{-26.5D, -44.5D}, {27.5D, -44.5D}, {-8.5D, -49.5D}, {9.5D, -49.5D}};
    private static final double WATER = 64.55D;

    private PeaksSnow() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (event.phase != TickEvent.Phase.END || level == null || minecraft.isPaused() || !ValkyriePeaks.isIn(level)) {
            return;
        }
        level.setRainLevel(0.0F);
        level.setThunderLevel(0.0F);
        RandomSource random = level.random;
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        for (int i = 0; i < FLAKES; i++) {
            flake(minecraft, random, eye);
        }
        for (double[] waterfall : WATERFALLS) {
            level.addParticle(ParticleTypes.CLOUD, waterfall[0] + random.nextGaussian() * 1.2D, WATER + random.nextGaussian() * 0.27D, waterfall[1] + random.nextGaussian() * 0.7D, 0.0D, 0.012D, 0.0D);
        }
    }

    /** It comes in from the side the wind blows from, so that it drifts through the picture. */
    private static void flake(Minecraft minecraft, RandomSource random, Vec3 eye) {
        double far = NEAREST + (FARTHEST - NEAREST) * Math.sqrt(random.nextDouble());
        double angle = random.nextDouble() * Math.PI * 2.0D;
        double x = eye.x + Math.cos(angle) * far;
        double y = eye.y + (random.nextDouble() - 0.25D) * HIGHEST;
        double z = eye.z + Math.sin(angle) * far;
        Particle flake = minecraft.particleEngine.createParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0.0D, 0.0D, 0.0D);
        if (flake != null) { // as many as the player's settings allow
            flake.setParticleSpeed(WIND * (0.6D + 0.8D * random.nextDouble()), -0.03D * random.nextDouble(), ASIDE + 0.04D * random.nextGaussian());
            flake.scale(SIZE);
        }
    }
}
