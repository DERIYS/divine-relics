package com.deriys.divinerelics.entities.entity;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What bursts away where a thrown weapon hits: ice from the Leviathan Axe, lightning from Mjölnir. */
public final class ImpactBurst {
    /** From how far away it can be seen, in blocks. */
    private static final double RANGE = 96.0D;

    private ImpactBurst() {
    }

    /**
     * Tells every player nearby. One message is enough for the whole burst, their game does the rest.
     *
     * @param away the direction in which it flies off, usually away from the surface that was hit
     */
    public static void send(Level level, ParticleOptions burst, Vec3 place, Vec3 away) {
        send(level, burst, place, away, 1.0D);
    }

    /** @param power how long the direction is that the burst is given; what that means is up to the burst */
    public static void send(Level level, ParticleOptions burst, Vec3 place, Vec3 away, double power) {
        if (level instanceof ServerLevel serverLevel) {
            Vec3 way = away.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 1.0D, 0.0D) : away.normalize();
            Vec3 surface = place.add(way.scale(0.08D));
            for (ServerPlayer player : serverLevel.players()) {
                if (player.distanceToSqr(surface) < RANGE * RANGE) {
                    serverLevel.sendParticles(player, burst, true, surface.x, surface.y, surface.z, 0, way.x, way.y, way.z, power);
                }
            }
        }
    }
}
