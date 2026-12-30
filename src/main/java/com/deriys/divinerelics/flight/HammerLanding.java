package com.deriys.divinerelics.flight;

import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.util.ImpactBurst;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Server: the hammer comes down with its owner. This only looks and sounds like Thor's smash: what it does to others is up to {@link HammerDive}. */
final class HammerLanding {
    /** Whoever comes down slower than this, in blocks per tick, just lands. From here on the hammer smashes the ground, the faster the harder. */
    private static final double SOFTEST_SMASH = 0.5D;
    private static final double HARDEST_SMASH = 2.5D;
    /** From this power on, between 0.5 and 1.15, a smash sounds like one. Below, it is only a hard landing. */
    private static final double LOUD_SMASH = 0.7D;
    /** Nobody falls faster than this. Whoever does was teleported. */
    private static final double FASTEST_FALL = 4.5D;

    /** How high the player was at the start of the last ticks, newest first. */
    private final double[] heights = {Double.NaN, Double.NaN, Double.NaN};

    void remember(double height) {
        this.heights[2] = this.heights[1];
        this.heights[1] = this.heights[0];
        this.heights[0] = height;
    }

    /** @return whether the player was fast enough for that */
    boolean smashGround(ServerPlayer player) {
        double speed = this.speed(player.getY());
        if (speed < SOFTEST_SMASH || player.isInWater() || player.isInLava()) {
            return false;
        }
        double power = Mth.clampedLerp(0.5D, 1.15D, (speed - SOFTEST_SMASH) / (HARDEST_SMASH - SOFTEST_SMASH));
        ImpactBurst.send(player.level, DRParticles.HAMMER_LANDING.get(), player.position(), new Vec3(0.0D, 1.0D, 0.0D), power);
        player.level.playSound(null, player, (power < LOUD_SMASH ? RelicSound.MJOLNIR_LAND_SOFT : RelicSound.MJOLNIR_DIVE_HIT).get(), SoundSource.PLAYERS, (float) (0.5D + 0.7D * power),
                (float) (1.1D - 0.35D * power));
        return true;
    }

    /** The last bit of the way to the ground says nothing, so the ticks before it count as well. */
    private double speed(double ground) {
        double speed = 0.0D;
        double below = ground;
        for (double height : this.heights) {
            if (height - below > speed && height - below < FASTEST_FALL) { // never true for the missing heights of a flight that is younger than that
                speed = height - below;
            }
            below = height;
        }
        return speed;
    }
}
