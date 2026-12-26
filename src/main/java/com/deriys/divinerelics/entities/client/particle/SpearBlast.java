package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.init.DRParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Everything that can be seen when a Draupnir Spear bursts, and smaller versions of it for the blow that sets it off and for hits. */
@OnlyIn(Dist.CLIENT)
public final class SpearBlast {
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    private static final double GOLDEN_ANGLE = Math.PI * (3.0D - Math.sqrt(5.0D));

    /** What each of them consists of. */
    enum Size {
        /** A spear bursts. */
        BLAST(0.9D, 0.75D, 7, 0.0D, 0, 13, 11, 1),
        /** The wielder strikes the ground to make the spears burst. */
        STRIKE(1.7D, 0.0D, 0, 0.065D, 5, 0, 0, 1),
        /** A spear goes into a creature. */
        HIT(0.0D, 0.45D, 4, 0.0D, 0, 0, 4, 0);

        /** How far the wind and the ring get, in blocks. */
        final double reach;
        final double flash;
        final int rays;
        /** Half the thickness of the golden ring, in blocks. */
        final double ring;
        /** Wind that runs along the ground, and wind that races around the middle on all sides, like a ball. */
        private final int groundWind;
        private final int ballWind;
        private final int shards;
        private final int sparks;

        Size(double reach, double flash, int rays, double ring, int groundWind, int ballWind, int shards, int sparks) {
            this.reach = reach;
            this.flash = flash;
            this.rays = rays;
            this.ring = ring;
            this.groundWind = groundWind;
            this.ballWind = ballWind;
            this.shards = shards;
            this.sparks = sparks;
        }
    }

    private SpearBlast() {
    }

    /** A spear bursts at {@code place}. */
    public static void burst(ClientLevel level, Vec3 place) {
        play(level, Size.BLAST, place, UP);
    }

    /** The wielder strikes the ground at {@code place}. */
    public static void strike(ClientLevel level, Vec3 place) {
        play(level, Size.STRIKE, place, UP);
    }

    /** A spear goes into a creature at {@code place}, flying along {@code direction}. */
    public static void hit(ClientLevel level, Vec3 place, Vec3 direction) {
        play(level, Size.HIT, place, direction);
    }

    private static void play(ClientLevel level, Size size, Vec3 place, Vec3 axis) {
        ParticleEngine engine = Minecraft.getInstance().particleEngine;
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        engine.add(new SpearBlastParticle(level, size, place, axis));
        int groundWind = (int) Math.ceil(size.groundWind * amount);
        for (int i = 0; i < groundWind; i++) {
            double high = size.reach * 0.14D * random.nextDouble();
            SpearGustParticle.Course course = new SpearGustParticle.Course(size.reach * 0.1D, size.reach * (0.7D + 0.27D * random.nextDouble()), 0.14D, high * 0.3D, high,
                    1.1D + 0.8D * random.nextDouble(), 0.8D + 0.8D * random.nextDouble(), 9.0D + 4.0D * random.nextDouble(), size.reach * 0.0095D);
            engine.add(new SpearGustParticle(level, place, axis, course, Math.PI * 2.0D * (i + random.nextDouble()) / groundWind, random.nextDouble()));
        }
        int ballWind = (int) Math.ceil(size.ballWind * amount);
        double start = random.nextDouble() * Math.PI * 2.0D;
        for (int i = 0; i < ballWind; i++) {
            SpearGustParticle.Course course = new SpearGustParticle.Course(size.reach * 0.15D, size.reach * (0.89D + 0.11D * random.nextDouble()), 0.03D, 0.0D, 0.0D,
                    1.8D + 0.8D * random.nextDouble(), 1.0D + 0.7D * random.nextDouble(), 10.0D + 4.0D * random.nextDouble(), 0.017D);
            engine.add(new SpearGustParticle(level, place, spread(i, ballWind, start), course, random.nextDouble() * Math.PI * 2.0D, random.nextDouble()));
        }
        for (int i = 0; i < size.shards * amount; i++) {
            // A spear in a creature throws its splinters back the way it came.
            Vec3 way = size == Size.HIT ? FrostParticle.outwards(random, axis.reverse()).add(axis.reverse()).scale(0.5D) : FrostParticle.outwards(random, axis);
            Vec3 speed = way.scale(size == Size.HIT ? 0.12D + 0.12D * random.nextDouble() : 0.16D + 0.26D * random.nextDouble()).add(0.0D, 0.10D, 0.0D);
            FrostParticle.add(DRParticles.SPEAR_SHARD.get(), place.add(way.scale(0.15D)), speed, 1.0F);
        }
        for (int i = 0; i < size.sparks * amount; i++) {
            Vec3 spot = place.add((random.nextDouble() - 0.5D) * 0.9D, 0.1D + 0.5D * random.nextDouble(), (random.nextDouble() - 0.5D) * 0.9D);
            FrostParticle.add(DRParticles.SPEAR_SPARK.get(), spot, Vec3.ZERO, 1.0F);
        }
    }

    /** One of {@code count} directions that are spread evenly over a ball. */
    static Vec3 spread(int index, int count, double start) {
        double y = 1.0D - 2.0D * (index + 0.5D) / count;
        double wide = Math.sqrt(1.0D - y * y);
        double angle = start + index * GOLDEN_ANGLE;
        return new Vec3(wide * Math.cos(angle), y, wide * Math.sin(angle));
    }

    /** The light at a particle that is lit up by the flash, however dark the place is. */
    static int litUp(int light, int least) {
        return LightTexture.pack(Math.max(LightTexture.block(light), least), LightTexture.sky(light));
    }

    /** Runs from 0 to 1, quickly at first; the higher {@code power}, the more so. */
    static double slowingDown(double part, double power) {
        return 1.0D - Math.pow(1.0D - part, power);
    }

    /** Any direction at a right angle to {@code direction}; both have the length 1. */
    static Vec3 across(Vec3 direction) {
        Vec3 upwards = Math.abs(direction.y) > 0.99D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        return direction.cross(upwards).normalize();
    }
}
