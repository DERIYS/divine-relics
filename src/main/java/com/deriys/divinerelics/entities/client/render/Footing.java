package com.deriys.divinerelics.entities.client.render;

import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.core.processor.IBone;
import software.bernie.geckolib3.core.snapshot.BoneSnapshot;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntToDoubleFunction;

/**
 * Keeps the feet of a creature out of the ground while the pose of its last movement fades out. Every joint goes its own way from the old pose to the new one, and halfway a leg is often longer than the
 * way from the hip to the ground. Then the whole body has to go up by what is missing, as it would on real legs.
 * <p>
 * It works in blocks of the model. A pose is what an animation adds to the resting one: x, y, z of the turn in radians, then of the place in pixels.
 */
public final class Footing {
    private static final int CHANNELS = 6;
    private static final double PIXELS = 16.0D;

    /** A bone on the way to a foot. @param corners of the cubes on it, or none if it is only on the way */
    private record Joint(String bone, int parent, double[] pivot, double[] rest, double[] corners) {
    }

    /** Where the directions of a bone go and where its own beginning is, for each of them. Only there to be used over and over again. */
    private record Place(double[] turn, double[] at) {
    }

    private final IBone first;
    private final List<Joint> joints = new ArrayList<>();
    private final Map<String, Integer> numbers = new HashMap<>();
    private final List<Place> places = new ArrayList<>();
    /** The pose of each of them as the new animation has it, and as one sees it. */
    private final List<double[]> own = new ArrayList<>();
    private final List<double[]> shown = new ArrayList<>();

    /** @param legs parts of the names of the bones it stands on */
    public Footing(List<IBone> bones, Collection<String> legs) {
        this.first = bones.get(0);
        for (IBone bone : bones) {
            if (bone instanceof GeoBone leg && legs.stream().anyMatch(leg.getName()::contains)) {
                this.add(leg, true);
            }
        }
    }

    /** @return its number. Whatever carries it comes before it */
    private int add(GeoBone bone, boolean stands) {
        Integer known = this.numbers.get(bone.getName());
        if (known != null) {
            return known;
        }
        int parent = bone.parent == null ? -1 : this.add(bone.parent, false);
        BoneSnapshot rest = bone.getInitialSnapshot();
        this.joints.add(new Joint(bone.getName(), parent, new double[]{bone.getPivotX() / PIXELS, bone.getPivotY() / PIXELS, bone.getPivotZ() / PIXELS},
                new double[]{rest.rotationValueX, rest.rotationValueY, rest.rotationValueZ}, stands ? CubeFace.cornersOn(bone) : new double[0]));
        this.places.add(new Place(new double[9], new double[3]));
        this.own.add(new double[CHANNELS]);
        this.shown.add(new double[CHANNELS]);
        this.numbers.put(bone.getName(), this.joints.size() - 1);
        return this.joints.size() - 1;
    }

    /** Whether it was made for these. When resources are loaded again there are new ones. */
    public boolean isOf(List<IBone> bones) {
        return bones.get(0) == this.first;
    }

    /** The bone that carries all of it, or nothing if it has no such legs. */
    @Nullable
    public String root() {
        return this.joints.isEmpty() ? null : this.joints.get(0).bone;
    }

    /** The pose of a bone in this picture, as its new animation has it, and as one sees it because the old pose is still fading out. */
    public void see(String bone, double[] own, IntToDoubleFunction shown) {
        Integer number = this.numbers.get(bone);
        if (number != null) {
            System.arraycopy(own, 0, this.own.get(number), 0, CHANNELS);
            for (int channel = 0; channel < CHANNELS; channel++) {
                this.shown.get(number)[channel] = shown.applyAsDouble(channel);
            }
        }
    }

    /**
     * How much too low it stands, in pixels. A foot may be as deep as the new animation wants it.
     *
     * @param aboveGround so far it is above the ground: there its legs may hang lower
     */
    public double missing(double aboveGround) {
        return Math.max(0.0D, Math.min(0.0D, this.lowest(this.own)) - aboveGround - this.lowest(this.shown)) * PIXELS;
    }

    /** How high the lowest corner of its legs is in a pose. */
    private double lowest(List<double[]> pose) {
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < this.joints.size(); i++) {
            Joint joint = this.joints.get(i);
            Place place = this.places.get(i);
            this.put(joint, pose.get(i), place);
            for (int c = 0; c < joint.corners.length; c += 3) {
                lowest = Math.min(lowest, place.turn[3] * joint.corners[c] + place.turn[4] * joint.corners[c + 1] + place.turn[5] * joint.corners[c + 2] + place.at[1]);
            }
        }
        return lowest;
    }

    /** The same as GeckoLib does when it draws a bone: it turns around its pivot, first around x, then y, then z. */
    private void put(Joint joint, double[] pose, Place place) {
        double cosX = Math.cos(joint.rest[0] + pose[0]);
        double sinX = Math.sin(joint.rest[0] + pose[0]);
        double cosY = Math.cos(joint.rest[1] + pose[1]);
        double sinY = Math.sin(joint.rest[1] + pose[1]);
        double cosZ = Math.cos(joint.rest[2] + pose[2]);
        double sinZ = Math.sin(joint.rest[2] + pose[2]);
        double[] turn = {
                cosZ * cosY, cosZ * sinY * sinX - sinZ * cosX, cosZ * sinY * cosX + sinZ * sinX,
                sinZ * cosY, sinZ * sinY * sinX + cosZ * cosX, sinZ * sinY * cosX - cosZ * sinX,
                -sinY, cosY * sinX, cosY * cosX};
        double[] pivot = joint.pivot;
        double[] at = {pivot[0] - pose[3] / PIXELS, pivot[1] + pose[4] / PIXELS, pivot[2] + pose[5] / PIXELS}; // GeckoLib counts x from the other side
        for (int row = 0; row < 3; row++) {
            at[row] -= turn[row * 3] * pivot[0] + turn[row * 3 + 1] * pivot[1] + turn[row * 3 + 2] * pivot[2];
        }
        if (joint.parent < 0) {
            System.arraycopy(turn, 0, place.turn, 0, turn.length);
            System.arraycopy(at, 0, place.at, 0, at.length);
            return;
        }
        Place on = this.places.get(joint.parent);
        for (int row = 0; row < 3; row++) {
            double a = on.turn[row * 3];
            double b = on.turn[row * 3 + 1];
            double c = on.turn[row * 3 + 2];
            for (int column = 0; column < 3; column++) {
                place.turn[row * 3 + column] = a * turn[column] + b * turn[3 + column] + c * turn[6 + column];
            }
            place.at[row] = a * at[0] + b * at[1] + c * at[2] + on.at[row];
        }
    }
}
