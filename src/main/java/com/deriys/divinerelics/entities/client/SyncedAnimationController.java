package com.deriys.divinerelics.entities.client;

import net.minecraft.world.level.Level;
import org.apache.commons.lang3.tuple.Pair;
import software.bernie.geckolib3.core.AnimationState;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.builder.Animation;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.keyframe.AnimationPoint;
import software.bernie.geckolib3.core.keyframe.BoneAnimationQueue;
import software.bernie.geckolib3.core.molang.MolangParser;
import software.bernie.geckolib3.core.processor.IBone;
import software.bernie.geckolib3.core.snapshot.BoneSnapshot;
import software.bernie.geckolib3.core.util.MathUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/**
 * An animation controller that can start an animation part-way through, and blend from one animation into the next.
 * <p>
 * GeckoLib only evaluates animations while the entity is being drawn, so an animation the server started while nobody
 * looked would begin late. {@link #playSynced} starts it at the point the server is already at instead.
 * <p>
 * GeckoLib's own transitions hold back the new animation until they are over, which would make every attack's swing late
 * for its hit. With {@link #withBlending} the new animation starts at once and the old pose fades out on top of it.
 */
public class SyncedAnimationController<T extends IAnimatable> extends AnimationController<T> {
    /** Ticks to skip at the start of the next animation, or a negative value for none. */
    private double pendingSkipTicks = -1.0D;
    /** The moment of the picture that is being made, and of the one in which the next animation was chosen. */
    private double now;
    private double chosenAt;
    /** Server start time of the attack whose animation was started last. */
    private int playingStartTime = Integer.MIN_VALUE;
    /** Not drawn for longer than this many ticks: the last pose shown is too old to blend from. */
    private static final double MAX_FRAME_TICKS = 10.0D;
    private final Map<String, PoseBlend> poses = new HashMap<>();
    private boolean blending;
    private boolean animationChanged;
    private Fading fading = Fading.lasting(PoseBlend.USUAL);
    private double lastTick = Double.NaN;
    /** How fast animations play from the next picture on, see {@link #setRate}. */
    private double rate = 1.0D;
    /** The animation whose keys lie on {@link KeyTrack}s, or {@code null}. */
    private Animation laid;

    public SyncedAnimationController(T animatable, String name, float transitionLengthTicks, IAnimationPredicate<T> predicate) {
        super(animatable, name, transitionLengthTicks, predicate);
    }

    /** Makes every change of animation blend smoothly. */
    public SyncedAnimationController<T> withBlending() {
        this.blending = true;
        return this;
    }

    /**
     * Shows an attack from where the server is in it. GeckoLib only asks for it while the mob is drawn, so one that began while nobody looked is picked up part-way, at the same point as its hit.
     *
     * @param start game time at which it began on the server
     * @param lasts how many ticks it takes
     * @return whether it is still on
     */
    public static boolean playAttack(AnimationEvent<?> event, Level level, String animation, int start, int lasts) {
        double elapsed = ticksSince(level, start, event.getPartialTick());
        if (elapsed >= lasts) {
            return false;
        }
        if (event.getController() instanceof SyncedAnimationController<?> controller) {
            controller.playSynced(animation, start, elapsed);
        }
        return true;
    }

    /** How long the old pose fades out in the changes from now on: after so many ticks hardly anything of it is left. */
    public void setBlendTicks(double ticks) {
        this.fading = Fading.lasting(ticks);
    }

    /** The same with another length for each bone. */
    public void setFading(Fading fading) {
        this.fading = fading;
    }

    /** How the old pose of each bone fades out when the animation changes. */
    public interface Fading {
        /** After so many ticks hardly anything of it is left. */
        double ticks(String bone);

        /** How fast it may go on turning as it did, in radians per tick. */
        double fastest(String bone);

        private static Fading lasting(double ticks) {
            return new Fading() {
                @Override
                public double ticks(String bone) {
                    return ticks;
                }

                @Override
                public double fastest(String bone) {
                    return PoseBlend.MAX_ROTATION_SPEED;
                }
            };
        }
    }

    @Override
    public void setAnimation(AnimationBuilder builder) {
        AnimationBuilder previous = this.currentAnimationBuilder;
        super.setAnimation(builder);
        // GeckoLib only takes over the builder when this is a different animation, or the same one started again.
        this.animationChanged |= this.currentAnimationBuilder != previous;
    }

    @Override
    public void process(double tick, AnimationEvent<T> event, List<IBone> bones,
                        Map<String, Pair<IBone, BoneSnapshot>> snapshots, MolangParser parser, boolean crashWhenCantFindBone) {
        if (this.currentAnimation != null && this.currentAnimation != this.laid) {
            this.laid = this.currentAnimation;
            KeyTrack.lay(this.laid);
        }
        this.now = tick;
        super.process(tick, event, bones, snapshots, parser, crashWhenCantFindBone);
        KeyTrack.startAt(0.0D);
        if (this.blending) {
            this.blend(tick);
        }
    }

    /** Replaces the values the animation has for this frame with the blended ones. */
    private void blend(double tick) {
        double ticks = tick - this.lastTick;
        this.lastTick = tick;
        if (!(ticks >= 0.0D && ticks <= MAX_FRAME_TICKS)) {
            this.poses.clear();
            ticks = 0.0D;
        }
        // On the frame an animation is chosen GeckoLib only shows its first pose; it runs from the next frame on.
        boolean hold = this.getAnimationState() != AnimationState.Running;
        boolean start = this.animationChanged && !hold;
        if (start) {
            this.animationChanged = false;
        }

        double[] target = new double[PoseBlend.CHANNELS];
        for (BoneAnimationQueue queue : this.getBoneAnimationQueues().values()) {
            PoseBlend pose = this.poses.computeIfAbsent(queue.bone().getName(), name -> new PoseBlend());
            if (hold && pose.isKnown()) {
                this.show(queue, pose);
                continue;
            }
            // A bone the animation does not move belongs in its resting pose, which is 0 in every channel.
            target[0] = this.valueOf(queue.rotationXQueue());
            target[1] = this.valueOf(queue.rotationYQueue());
            target[2] = this.valueOf(queue.rotationZQueue());
            target[3] = this.valueOf(queue.positionXQueue());
            target[4] = this.valueOf(queue.positionYQueue());
            target[5] = this.valueOf(queue.positionZQueue());
            if (start && pose.isKnown()) {
                pose.start(target, this.fading.ticks(queue.bone().getName()), this.fading.fastest(queue.bone().getName()));
            }
            pose.next(target, ticks);
            if (pose.isBlending()) {
                this.show(queue, pose);
            }
        }
    }

    private double valueOf(Queue<AnimationPoint> queue) {
        AnimationPoint point = queue.peek();
        return point == null ? 0.0D : MathUtil.lerpValues(point, this.easingType, this.customEasingMethod);
    }

    private void show(BoneAnimationQueue queue, PoseBlend pose) {
        set(queue.rotationXQueue(), pose.value(0));
        set(queue.rotationYQueue(), pose.value(1));
        set(queue.rotationZQueue(), pose.value(2));
        set(queue.positionXQueue(), pose.value(3));
        set(queue.positionYQueue(), pose.value(4));
        set(queue.positionZQueue(), pose.value(5));
    }

    private static void set(Queue<AnimationPoint> queue, double value) {
        queue.clear();
        queue.add(new AnimationPoint(null, 0.0D, 0.0D, value, value));
    }

    /** Ticks (with the fraction of the current one) since server game time {@code startTime}, as seen by a client. */
    public static double ticksSince(Level level, int startTime, float partialTick) {
        return ((int) level.getGameTime() - startTime) + partialTick;
    }

    /**
     * Plays {@code animation} (once) for the attack the server started at game time {@code startTime}, from the point
     * {@code elapsedTicks} into it where the server is. Does nothing while that attack's animation is already playing.
     */
    public void playSynced(String animation, int startTime, double elapsedTicks) {
        if (startTime != this.playingStartTime) {
            this.playingStartTime = startTime;
            this.playFrom(new AnimationBuilder().addAnimation(animation, ILoopType.EDefaultLoopTypes.PLAY_ONCE), elapsedTicks);
        }
    }

    /** Plays {@code animation} from its start (even if it is already playing), already {@code ticksIn} ticks into it. */
    public void playFrom(AnimationBuilder animation, double ticksIn) {
        this.markNeedsReload();
        this.setAnimation(animation);
        this.pendingSkipTicks = Math.max(0.0D, ticksIn);
        this.chosenAt = this.now;
    }

    /** Lets the animation go on faster or slower from where it is. {@link #setAnimationSpeed} alone would make it jump to another place. */
    public void setRate(double rate) {
        this.rate = Math.max(0.01D, rate);
    }

    /** GeckoLib asks for the moment that this answers, or for the very beginning while it changes to another animation. */
    @Override
    protected double adjustTick(double tick) {
        double adjusted = this.timeOf(tick);
        KeyTrack.startAt(this.getAnimationState() == AnimationState.Running ? adjusted : 0.0D);
        return adjusted;
    }

    private double timeOf(double tick) {
        if (this.rate != this.animationSpeed) {
            this.tickOffset = tick - Math.max(0.0D, tick - this.tickOffset) * this.animationSpeed / this.rate;
            this.animationSpeed = this.rate;
        }
        // The animation starts running (its time is reset to 0) once the transition to it is over: start it later on.
        boolean startsRunning = this.shouldResetTick && this.getAnimationState() == AnimationState.Running;
        double adjusted = super.adjustTick(tick);
        if (startsRunning && this.pendingSkipTicks >= 0.0D) {
            // It runs from the picture after the one in which it was chosen. That time has passed as well, or it would be behind by a picture until its end.
            this.tickOffset -= (this.pendingSkipTicks + Math.max(0.0D, tick - this.chosenAt)) / this.animationSpeed;
            this.pendingSkipTicks = -1.0D;
            return this.animationSpeed * (tick - this.tickOffset);
        }
        return adjusted;
    }
}
