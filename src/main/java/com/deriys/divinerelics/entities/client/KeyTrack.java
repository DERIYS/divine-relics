package com.deriys.divinerelics.entities.client;

import software.bernie.geckolib3.core.builder.Animation;
import software.bernie.geckolib3.core.keyframe.BoneAnimation;
import software.bernie.geckolib3.core.keyframe.KeyFrame;
import software.bernie.geckolib3.core.keyframe.VectorKeyFrameList;
import software.bernie.shadowed.eliotlash.mclib.math.IValue;

import java.util.AbstractList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * The keys of one bone in an animation, which know where in time they are.
 * <p>
 * To find the key for a moment, GeckoLib goes through all of them from the beginning and adds up how long they last, in every picture and for every direction of every
 * bone. The animations of the mini bosses have thousands of keys, so that took more time than anything else about animating them. This list begins shortly before the moment
 * that is asked for: a single key stands for all those that are over, and lasts as long as they did.
 */
final class KeyTrack extends AbstractList<KeyFrame<IValue>> {
    /** With so few keys it is quicker to go through them. */
    private static final int FEW = 8;
    /**
     * How far the animation is that is being worked out right now, in ticks. GeckoLib never asks for an earlier moment meanwhile. At 0, no key is left out. All of this only
     * happens in the game's own thread.
     */
    private static double now;

    private final List<KeyFrame<IValue>> keys;
    /** When each key is over, added up in the same way as by GeckoLib, so that nothing is rounded differently. */
    private final double[] ends;

    private KeyTrack(List<KeyFrame<IValue>> keys, double[] ends) {
        this.keys = keys;
        this.ends = ends;
    }

    /** From here on GeckoLib asks for nothing before this moment. */
    static void startAt(double tick) {
        now = tick;
    }

    /** Makes tracks of all the longer lists of keys in an animation. It belongs to all of a kind, so for most of them that has been done already. */
    static void lay(Animation animation) {
        for (BoneAnimation bone : animation.boneAnimations) {
            lay(bone.rotationKeyFrames);
            lay(bone.positionKeyFrames);
            lay(bone.scaleKeyFrames);
        }
    }

    private static void lay(VectorKeyFrameList<KeyFrame<IValue>> keys) {
        keys.xKeyFrames = of(keys.xKeyFrames, null);
        keys.yKeyFrames = of(keys.yKeyFrames, keys.xKeyFrames);
        keys.zKeyFrames = of(keys.zKeyFrames, keys.xKeyFrames);
    }

    /** @param beside another direction of the same bone, whose keys mostly lie at the same moments */
    static List<KeyFrame<IValue>> of(List<KeyFrame<IValue>> keys, List<KeyFrame<IValue>> beside) {
        if (keys instanceof KeyTrack || keys.size() <= FEW) {
            return keys;
        }
        double[] ends = new double[keys.size()];
        double end = 0.0D;
        for (int i = 0; i < ends.length; i++) {
            double length = keys.get(i).getLength();
            if (!(length >= 0.0D)) {
                return keys; // out of order: better slow than wrong
            }
            end += length;
            ends[i] = end;
        }
        return new KeyTrack(keys, beside instanceof KeyTrack track && Arrays.equals(track.ends, ends) ? track.ends : ends);
    }

    @Override
    public KeyFrame<IValue> get(int index) {
        return this.keys.get(index);
    }

    @Override
    public int size() {
        return this.keys.size();
    }

    /** The first key that is not over yet. */
    private int first() {
        int from = 0;
        int until = this.ends.length;
        while (from < until) {
            int middle = (from + until) >>> 1;
            if (this.ends[middle] > now) {
                until = middle;
            } else {
                from = middle + 1;
            }
        }
        return from;
    }

    /** All keys that are not over yet, after one that stands for the others. */
    @Override
    public Iterator<KeyFrame<IValue>> iterator() {
        int first = this.first();
        return new Iterator<>() {
            private int next = first == 0 ? 0 : first - 1;

            @Override
            public boolean hasNext() {
                return this.next < KeyTrack.this.ends.length;
            }

            @Override
            public KeyFrame<IValue> next() {
                if (!this.hasNext()) {
                    throw new NoSuchElementException();
                }
                int key = this.next++;
                return first > 0 && key == first - 1 ? new KeyFrame<>(KeyTrack.this.ends[key], null, null) : KeyTrack.this.keys.get(key);
            }
        };
    }
}
