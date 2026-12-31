package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.entities.client.render.Footing;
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

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.function.ToDoubleFunction;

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
    /** Where the animation is, for the part of the current tick that has passed, if it does not go on by itself; see {@link #playInStep}. */
    private ToDoubleFunction<Float> pace;
    private float partialTick;
    /** How fast animations play from the next picture on, see {@link #setRate}. */
    private double rate = 1.0D;
    /** What it stands on, if its feet have to stay out of the ground, and how high above it this creature is. */
    private Collection<String> legs = List.of();
    private ToDoubleFunction<Float> aboveGround = partialTick -> 0.0D;
    private Footing footing;
    /** Whether an old pose was still fading out in the last picture, since how many ticks, and by how many pixels the whole creature was lifted. */
    private boolean fades;
    private double fadesSince;
    private double lift;
    /** So many pixels it was too low already in the picture in which the old pose began to fade. That goes as softly as the pose itself, or the creature would jump out of the ground. */
    private double wasTooLow;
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
     * Keeps its feet out of the ground while an old pose fades out, see {@link Footing}.
     *
     * @param legs        parts of the names of the bones it stands on
     * @param aboveGround how many blocks it is above the ground, for the part of the current tick that has passed. A creature that is drawn smaller than its model is lifted a moment too early by this
     */
    public SyncedAnimationController<T> standingOn(Collection<String> legs, ToDoubleFunction<Float> aboveGround) {
        this.legs = legs;
        this.aboveGround = aboveGround;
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
        this.partialTick = event.getPartialTick();
        super.process(tick, event, bones, snapshots, parser, crashWhenCantFindBone);
        KeyTrack.startAt(0.0D);
        if (this.blending) {
            this.blend(tick, this.footing(bones), event.getPartialTick());
        }
    }

    private Footing footing(List<IBone> bones) {
        if (this.legs.isEmpty() || bones.isEmpty()) {
            return null;
        }
        if (this.footing == null || !this.footing.isOf(bones)) {
            this.footing = new Footing(bones, this.legs);
        }
        return this.footing.root() == null ? null : this.footing;
    }

    /** Replaces the values the animation has for this frame with the blended ones. */
    private void blend(double tick, Footing footing, float partialTick) {
        double ticks = tick - this.lastTick;
        this.lastTick = tick;
        if (!(ticks >= 0.0D && ticks <= MAX_FRAME_TICKS)) {
            this.poses.clear();
            this.fades = false;
            this.lift = 0.0D;
            ticks = 0.0D;
        }
        // On the frame an animation is chosen GeckoLib only shows its first pose; it runs from the next frame on.
        boolean hold = this.getAnimationState() != AnimationState.Running;
        boolean start = this.animationChanged && !hold;
        if (start) {
            this.animationChanged = false;
        }

        boolean watches = footing != null && (start || this.fades);
        boolean stillFades = false;
        double[] target = new double[PoseBlend.CHANNELS];
        for (BoneAnimationQueue queue : this.getBoneAnimationQueues().values()) {
            PoseBlend pose = this.poses.computeIfAbsent(queue.bone().getName(), name -> new PoseBlend(queue.bone().getInitialSnapshot().rotationValueY));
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
                stillFades = true;
            }
            if (watches) {
                footing.see(queue.bone().getName(), target, pose::value);
            }
        }
        if (!hold) {
            this.fades = stillFades;
            this.lift = watches && stillFades ? this.lift(footing, start, ticks, partialTick) : 0.0D;
        }
        if (this.lift > 0.0D) {
            this.show(this.getBoneAnimationQueues().get(footing.root()), this.poses.get(footing.root()), this.lift);
        }
    }

    private double lift(Footing footing, boolean starts, double ticks, float partialTick) {
        double missing = footing.missing(this.aboveGround.applyAsDouble(partialTick));
        if (starts) {
            this.fadesSince = 0.0D;
            this.wasTooLow = missing - this.lift;
        } else {
            this.fadesSince += ticks;
        }
        double gone = Math.min(1.0D, this.fadesSince / this.fading.ticks(footing.root()));
        return Math.max(0.0D, missing - this.wasTooLow * (1.0D - gone * gone * (3.0D - 2.0D * gone)));
    }

    private double valueOf(Queue<AnimationPoint> queue) {
        AnimationPoint point = queue.peek();
        return point == null ? 0.0D : MathUtil.lerpValues(point, this.easingType, this.customEasingMethod);
    }

    private void show(BoneAnimationQueue queue, PoseBlend pose) {
        this.show(queue, pose, 0.0D);
    }

    private void show(BoneAnimationQueue queue, PoseBlend pose, double lift) {
        set(queue.rotationXQueue(), pose.value(0));
        set(queue.rotationYQueue(), pose.value(1));
        set(queue.rotationZQueue(), pose.value(2));
        set(queue.positionXQueue(), pose.value(3));
        set(queue.positionYQueue(), pose.value(4) + lift);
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

    /**
     * The same for an attack that waits and hurries, see {@link com.deriys.divinerelics.miniboss.MoveClock}: the animation is always where {@code pace} says, until another one is played or {@link #setRate}
     * lets it go on by itself.
     */
    public void playInStep(String animation, int startTime, ToDoubleFunction<Float> pace) {
        this.playSynced(animation, startTime, pace.applyAsDouble(this.partialTick));
        this.pace = pace;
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
        this.pace = null;
    }

    /** GeckoLib asks for the moment that this answers, or for the very beginning while it changes to another animation. */
    @Override
    protected double adjustTick(double tick) {
        double adjusted = this.timeOf(tick);
        if (this.pace != null && this.getAnimationState() == AnimationState.Running) {
            adjusted = Math.max(0.0D, this.pace.applyAsDouble(this.partialTick));
        }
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
