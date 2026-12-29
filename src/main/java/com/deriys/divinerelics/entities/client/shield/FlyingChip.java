package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.items.BrokenGuard;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A chip that a hard hit knocks off the Guardian Shield, at the moment in which it springs off. The shield itself stays whole. In the world and in front of one's own eyes they begin alike.
 *
 * @param from  where it was on the shield
 * @param speed in blocks per tick
 * @param turn  how it lies at first
 * @param axis  around which it tumbles, and how fast, in degrees per tick
 */
@OnlyIn(Dist.CLIENT)
record FlyingChip(ShieldChip chip, Vec3 from, Vec3 speed, Quaternion turn, Vector3f axis, float spin) {
    /** How much faster they fall with every tick, in blocks per tick. */
    static final double GRAVITY = 0.038D;
    private static final int CHIPS = 16;
    /** So many places on the disc are tried, and those next to the hit are taken. */
    private static final int PLACES = 64;
    /** The disc without the boss, in blocks. */
    private static final double INNER = 2.5D / 16.0D;
    private static final double OUTER = 8.0D / 16.0D;
    private static final double RIM = 7.0D / 16.0D;

    /** Where the shield is: its middle, and the directions of its face, of one end and of its side, each as long as the shield is large. */
    record Disc(Vec3 middle, Vec3 face, Vec3 up, Vec3 side) {
        Vec3 at(double up, double side) {
            return this.middle.add(this.face.scale(1.0D / 16.0D)).add(this.up.scale(up)).add(this.side.scale(side));
        }

        /** Turned about the vertical axis, and moved. */
        Disc turned(float yaw, Vec3 to) {
            float angle = (float) Math.toRadians(-yaw);
            return new Disc(this.middle.yRot(angle).add(to), this.face.yRot(angle), this.up.yRot(angle), this.side.yRot(angle));
        }
    }

    private record Place(double up, double side, Vec3 out, double far) {
    }

    /**
     * Where the hit pushes: to the left, up and ahead, seen by whoever holds the shield.
     */
    static Vec3 push(BrokenGuard way) {
        return switch (way) {
            case LEFT -> new Vec3(1.0D, 0.1D, -0.25D);
            case RIGHT -> new Vec3(-1.0D, 0.1D, -0.25D);
            case DOWN -> new Vec3(0.0D, -0.9D, -0.35D);
            case BACK -> new Vec3(0.0D, 0.25D, -0.9D);
        };
    }

    /**
     * @param way   on which side of the disc the weapon hits: the one away from where it pushes, or the middle
     * @param push  where it pushes, in the same directions as the disc
     * @param speed 1 in the world; everything goes slower in front of one's own eyes
     */
    static List<FlyingChip> of(RandomSource random, Disc disc, BrokenGuard way, Vec3 push, double speed) {
        Vec3 face = disc.face.normalize();
        Vec3 flat = push.subtract(face.scale(push.dot(face))).normalize();
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < PLACES; i++) {
            double radius = INNER + (OUTER - INNER) * Math.sqrt(random.nextDouble());
            double angle = 2.0D * Math.PI * random.nextDouble();
            double up = radius * Math.cos(angle);
            double side = radius * Math.sin(angle);
            Vec3 out = disc.up.scale(up).add(disc.side.scale(side));
            places.add(new Place(up, side, out, (way == BrokenGuard.BACK ? out.length() : out.dot(flat)) + 0.22D * random.nextDouble()));
        }
        places.sort(Comparator.comparingDouble(Place::far));
        List<FlyingChip> chips = new ArrayList<>();
        for (Place place : places.subList(0, CHIPS)) {
            Vec3 along = face.cross(place.out).normalize();
            Vec3 springs = place.out.scale((0.5D + 0.9D * random.nextDouble()) * 0.22D)
                    .add(face.scale(0.035D + 0.075D * random.nextDouble()))
                    .add(push.scale((0.2D + 0.8D * random.nextDouble()) * 0.05D))
                    .add(along.scale((random.nextDouble() - 0.5D) * 0.07D))
                    .add(0.0D, 0.03D + 0.085D * random.nextDouble(), 0.0D);
            Vector3f axis = new Vector3f(random.nextFloat() - 0.5F, random.nextFloat() - 0.5F, random.nextFloat() - 0.5F);
            axis.normalize();
            float spin = (16.0F + 34.0F * random.nextFloat()) * (random.nextBoolean() ? 1.0F : -1.0F);
            chips.add(new FlyingChip(ShieldChip.random(random, Math.hypot(place.up, place.side) > RIM), disc.at(place.up, place.side), springs.scale(speed),
                    axis.rotationDegrees(360.0F * random.nextFloat()), axis, spin));
        }
        return chips;
    }

    /** How it is turned after so many ticks. */
    Quaternion turned(float ticks) {
        Quaternion turned = this.axis.rotationDegrees(this.spin * ticks);
        turned.mul(this.turn);
        return turned;
    }
}
