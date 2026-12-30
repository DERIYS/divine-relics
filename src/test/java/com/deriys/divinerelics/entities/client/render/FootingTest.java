package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.entities.client.TestModel;
import com.deriys.divinerelics.miniboss.BossLegs;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector4f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.core.manager.InstancedAnimationFactory;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MB-24: brought down in the middle of an attack, a boss does not go into the ground while one pose fades into the other. Plays the bosses' own animations, picture by picture. */
class FootingTest {
    /** Besides its legs these may not go into the ground. Cloth, wings and weapons may. */
    private static final List<String> TRUNK = List.of("head", "chest", "body", "waist");
    private static final int PICTURES_PER_TICK = 3;
    private static final double PIXELS = 16.0D;
    /** The tick of the test at which the attack is cut off. */
    private static final int CUT = 6;

    private final AnimationController.ModelFetcher<Boss> fetcher = animatable -> animatable instanceof Boss boss ? boss.model : null;

    @BeforeEach
    void register() {
        AnimationController.addModelFetcher(this.fetcher);
    }

    @AfterEach
    void unregister() {
        AnimationController.removeModelFetcher(this.fetcher);
    }

    @ParameterizedTest(name = "{0}, {1} cut off after {2} seconds")
    @CsvSource({"hrolf, maul_spin, 2.15", "hrolf, maul_spin, 3.4", "hrolf, maul_spin, 0.95", "hrolf, sword_leap, 2.55", "hrolf, leap_fist, 1.55", "hrolf, poison_slam, 2.95", "hateful, cleave, 1.35",
            "hateful, dash, 0.35", "traveller, slam_attack, 1.65", "sigrun, wing_combo, 1.0", "sigrun, scythe, 1.5", "frost_ancient, arm_smash, 1.2", "dreki, walk, 1.85", "dreki, tail_sweep, 0.75"})
    void nothingGoesIntoTheGround(String name, String attack, double seconds) throws Exception {
        double own = lowest(new Boss(name, "stagger", 0.0D, true, 0.0D)); // some kneel a little deeper than the ground anyway
        double loose = lowest(new Boss(name, attack, seconds, false, 0.0D));
        double kept = lowest(new Boss(name, attack, seconds, true, 0.0D));
        System.out.printf("%s, %s cut off at %.2f: deepest %.1f pixels, %.1f if nothing lifts it, %.1f in the stagger itself%n", name, attack, seconds, kept, loose, own);
        assertTrue(kept > Math.min(own, 0.0D) - 1.0D, "it goes " + -kept + " pixels into the ground");
        assertTrue(loose > -12.0D, "it turns upside down: " + -loose + " pixels deep");
    }

    @Test
    void whoeverIsInTheAirIsNotLifted() throws Exception {
        double grounded = lowest(new Boss("hrolf", "sword_leap", 2.55D, true, 0.0D));
        double aloft = lowest(new Boss("hrolf", "sword_leap", 2.55D, true, 3.0D));
        double loose = lowest(new Boss("hrolf", "sword_leap", 2.55D, false, 0.0D));
        assertTrue(grounded > -1.0D && loose < -4.0D, "grounded " + grounded + ", loose " + loose + ": this tests nothing");
        assertEquals(loose, aloft, 0.01D);
    }

    /** The lift comes and goes softly, also when a knee was in the ground already, and in the end it is exactly where its animation has it. */
    @ParameterizedTest(name = "{0}, {1} cut off after {2} seconds by its {3}")
    @CsvSource({"hrolf, leap_fist, 1.55, stagger, 3.0", "traveller, stagger, 1.5, death, 0.0"})
    void theLiftDoesNotJump(String name, String attack, double seconds, String next, double atLeast) throws Exception {
        Boss lifted = new Boss(name, attack, seconds, true, 0.0D);
        Boss loose = new Boss(name, attack, seconds, false, 0.0D);
        lifted.next = next;
        loose.next = next;
        double before = 0.0D;
        double highest = 0.0D;
        for (int picture = 0; picture < (CUT + 16) * PICTURES_PER_TICK; picture++) {
            lifted.show(picture);
            loose.show(picture);
            double lift = lifted.root().getPositionY() - loose.root().getPositionY();
            assertTrue(Math.abs(lift - before) < 2.5D, "it jumps from " + before + " to " + lift + " pixels in picture " + picture);
            before = lift;
            highest = Math.max(highest, lift);
        }
        assertTrue(highest >= atLeast, "it is only lifted by " + highest + " pixels, so this tests nothing");
        assertEquals(0.0D, before, 1.0E-4D);
    }

    /** @return the lowest corner in pixels, from the moment on in which the attack is cut off */
    private static double lowest(Boss boss) {
        double lowest = Double.POSITIVE_INFINITY;
        for (int picture = 0; picture < (CUT + 16) * PICTURES_PER_TICK; picture++) {
            boss.show(picture);
            if (picture >= CUT * PICTURES_PER_TICK) {
                lowest = Math.min(lowest, boss.lowestCorner());
            }
        }
        return lowest * PIXELS;
    }

    /** One that does an attack and is brought down so many seconds after it began. */
    private static final class Boss implements IAnimatable {
        private final AnimationFactory factory = new InstancedAnimationFactory(this);
        private final TestModel<Boss> model;
        private final String name;
        private final String attack;
        private final double cutAt;
        private final boolean standsOnLegs;
        private final double aboveGround;
        private String next = "stagger";
        private double tick;

        private Boss(String name, String attack, double cutAt, boolean standsOnLegs, double aboveGround) throws Exception {
            this.name = name;
            this.attack = attack;
            this.cutAt = cutAt * 20.0D;
            this.standsOnLegs = standsOnLegs;
            this.aboveGround = aboveGround;
            this.model = new TestModel<>(name);
        }

        private GeoBone root() {
            return this.model.geo.topLevelBones.get(0);
        }

        private void show(int picture) {
            this.tick = (double) picture / PICTURES_PER_TICK;
            AnimationEvent<Boss> event = new AnimationEvent<>(this, 0.0F, 0.0F, (float) (this.tick % 1.0D), false, new ArrayList<>());
            this.model.processor.tickAnimation(this, 0, this.tick, event, this.model.parser, true);
        }

        private PlayState predicate(AnimationEvent<Boss> event) {
            boolean isCut = this.tick >= CUT - 1.0E-6D;
            ((SyncedAnimationController<Boss>) event.getController()).playSynced("animation." + this.name + "." + (isCut ? this.next : this.attack), isCut ? CUT : 0,
                    Math.max(0.0D, isCut ? this.tick - CUT : this.cutAt - CUT + this.tick));
            return PlayState.CONTINUE;
        }

        /** In blocks, by the way GeckoLib itself draws the model. */
        private double lowestCorner() {
            return this.lowestCorner(this.root(), new PoseStack());
        }

        private List<String> legs() {
            return this.name.equals("dreki") ? BossLegs.FOUR : BossLegs.TWO;
        }

        private double lowestCorner(GeoBone bone, PoseStack poseStack) {
            double lowest = Double.POSITIVE_INFINITY;
            poseStack.pushPose();
            RenderUtils.prepMatrixForBone(poseStack, bone);
            if (Stream.concat(this.legs().stream(), TRUNK.stream()).anyMatch(bone.getName()::contains)) {
                double[] corners = CubeFace.cornersOn(bone);
                for (int i = 0; i < corners.length; i += 3) {
                    Vector4f corner = new Vector4f((float) corners[i], (float) corners[i + 1], (float) corners[i + 2], 1.0F);
                    corner.transform(poseStack.last().pose());
                    lowest = Math.min(lowest, corner.y());
                }
            }
            for (GeoBone child : bone.childBones) {
                lowest = Math.min(lowest, this.lowestCorner(child, poseStack));
            }
            poseStack.popPose();
            return lowest;
        }

        @Override
        public void registerControllers(AnimationData data) {
            SyncedAnimationController<Boss> controller = new SyncedAnimationController<>(this, "controller", 0, this::predicate).withBlending();
            data.addAnimationController(this.standsOnLegs ? controller.standingOn(this.legs(), partialTick -> this.aboveGround) : controller);
        }

        @Override
        public AnimationFactory getFactory() {
            return this.factory;
        }
    }
}
