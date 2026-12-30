package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.OwnArm;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import com.deriys.divinerelics.entities.client.motosignir.ForkPoseTest.Line;
import com.deriys.divinerelics.motosignir.SoundWave;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.function.ToDoubleFunction;

import static com.deriys.divinerelics.entities.client.motosignir.ForkPoseTest.degrees;
import static com.deriys.divinerelics.entities.client.motosignir.ForkPoseTest.difference;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Through one's own eyes the strike of Motosignir looks like a hard blow (promises MO-10 and MO-11). */
class OwnStrikeTest {
    private static final double HIT = SoundWave.STRIKES;
    private static final double STEP = 0.05D;
    private static final double NOTHING = 1.0E-3D;
    /** From the grip to the tips of the prongs. */
    private static final double PRONGS = 0.8D;
    /** Half as wide as a forearm in the own view, and half as wide as a prong. */
    private static final double FOREARM = 2.0D * OwnArm.SIZE * 0.9375D / 16.0D;
    private static final double PRONG = 0.75D * 0.76D / 16.0D;

    private static WeaponGrip rest(HumanoidArm arm) {
        boolean left = arm == HumanoidArm.LEFT;
        PoseStack hand = new PoseStack();
        hand.translate(left ? -0.56D : 0.56D, -0.52D, -0.72D);
        return WeaponGrip.ofGame(hand, ForkPoseTest.display(left ? "firstperson_lefthand" : "firstperson_righthand"), left, ForkPose.GRIP);
    }

    private static WeaponGrip fork(HumanoidArm arm, double ticks) {
        return OwnStrike.fork(rest(arm), ticks, arm == HumanoidArm.LEFT);
    }

    private static WeaponGrip fork(double ticks) {
        return fork(HumanoidArm.RIGHT, ticks);
    }

    private static Vec3 tips(double ticks) {
        return fork(ticks).place().add(fork(ticks).way().scale(PRONGS));
    }

    /** In blocks a tick. */
    private static double speedOfTips(double ticks) {
        return tips(ticks + STEP / 2.0D).distanceTo(tips(ticks - STEP / 2.0D)) / STEP;
    }

    private static double speedOfOtherFist(double ticks) {
        return OwnStrike.otherFist(ticks + STEP / 2.0D).distanceTo(OwnStrike.otherFist(ticks - STEP / 2.0D)) / STEP;
    }

    // ---------------------------------------------------------------- tests

    @Test
    void movesLikeTheDemo() {
        List<Line> demo = ForkPoseTest.demo("own_moments.txt");
        Turn around = Turn.y(180.0D); // from ahead to towards the eyes
        for (Line line : demo) {
            double off = line.part().equals("fist") ? OwnStrike.otherFist(line.ticks()).distanceTo(line.place().multiply(-1.0D, 1.0D, 1.0D))
                    : difference(fork(line.ticks()), WeaponGrip.of(around.apply(line.place()), around.times(line.turn()), 1.0D));
            assertTrue(off < 0.005D, String.format("%s at %.1f: %.3f beside the demo", line.part(), line.ticks(), off));
        }
        assertTrue(demo.size() > 40, "only " + demo.size() + " moments");
    }

    @ParameterizedTest
    @EnumSource(HumanoidArm.class)
    void beginsAndEndsWhereTheForkIsHeld(HumanoidArm arm) {
        for (double ticks : new double[]{0.0D, OwnStrike.LENGTH, OwnStrike.LENGTH + 10.0D}) {
            assertEquals(0.0D, difference(rest(arm), fork(arm, ticks)), NOTHING, "somewhere else at " + ticks);
            assertFalse(OwnStrike.isInSight(OwnStrike.otherFist(ticks)), "the other fist can be seen at " + ticks);
            assertEquals(0.0D, OwnStrike.otherHandIsAway(ticks), NOTHING, "the other hand is away at " + ticks);
        }
    }

    /** The heart of a hard blow: it never slows down before it lands. */
    @Test
    void bothArmsOnlyGetFasterUntilTheHit() {
        for (ToDoubleFunction<Double> speed : List.<ToDoubleFunction<Double>>of(OwnStrikeTest::speedOfTips, OwnStrikeTest::speedOfOtherFist)) {
            double before = 0.0D;
            for (double ticks = 3.5D; ticks < HIT - STEP; ticks += STEP) {
                double now = speed.applyAsDouble(ticks);
                assertTrue(now > before, "slower at " + ticks);
                before = now;
            }
        }
        assertTrue(speedOfTips(HIT - STEP) > 1.5D, "the tips only move " + speedOfTips(HIT - STEP) + " blocks a tick when they hit");
        assertTrue(fork(HIT).place().distanceTo(fork(2.7D).place()) > 0.4D, "the fist hardly moves for the blow");
    }

    @Test
    void stopsDeadAtTheHit() {
        for (double since = 0.1D; since < 0.75D; since += STEP) {
            assertTrue(speedOfTips(HIT + since) < 0.35D * speedOfTips(HIT - STEP), "still moves " + since + " ticks after the hit");
        }
        assertTrue(speedOfTips(6.3D) > 0.8D, "it does not bounce off");
    }

    /** The prongs lie on the other forearm, neither in the air nor inside of it, and never go through it. */
    @Test
    void landsOnTheForearm() {
        assertEquals(FOREARM + PRONG, betweenProngsAndForearm(HIT), 0.05D);
        for (double ticks = 0.0D; ticks < OwnStrike.LENGTH; ticks += STEP) {
            if (OwnStrike.isInSight(OwnStrike.otherFist(ticks))) {
                assertTrue(betweenProngsAndForearm(ticks) > FOREARM, "inside of the arm at " + ticks);
            }
        }
        Vec3 sparks = OwnStrike.SPARKS.subtract(fork(HIT).place());
        assertEquals(sparks.length(), sparks.dot(fork(HIT).way()), 0.01D, "the sparks are not between the prongs");
    }

    /** From the middle of the closer prong to the middle of the forearm. */
    private static double betweenProngsAndForearm(double ticks) {
        WeaponGrip fork = fork(ticks);
        Vec3 fist = OwnStrike.otherFist(ticks);
        Vec3 arm = fist.subtract(OwnArm.shoulder(false, fist.y)).normalize();
        double least = Double.MAX_VALUE;
        for (int side = -1; side <= 1; side += 2) {
            for (double along = 0.45D; along <= 0.89D; along += 0.02D) {
                Vec3 prong = fork.place().add(fork.way().scale(along)).add(fork.edge().scale(side * 1.5D * 0.76D / 16.0D)).multiply(1.0D, 1.0D, -1.0D);
                double back = Math.max(-0.13D, Math.min(0.39D, fist.subtract(prong).dot(arm)));
                least = Math.min(least, prong.distanceTo(fist.subtract(arm.scale(back))));
            }
        }
        return least;
    }

    /** The user did not want a pose between strike and hold, nor a slow way back. */
    @Test
    void isQuicklyBackWithoutStandingStill() {
        for (double ticks = HIT + 1.0D; ticks <= OwnStrike.LENGTH; ticks += STEP) {
            double away = degrees(rest(HumanoidArm.RIGHT).turn(), fork(ticks).turn());
            assertTrue(speedOfTips(ticks) > 0.2D || away < 12.0D, "it stands still at " + ticks + ", turned by " + away);
        }
        assertTrue(difference(rest(HumanoidArm.RIGHT), fork(12.0D)) < 0.05D, "after 0.6 seconds it should be back");
    }

    @ParameterizedTest
    @EnumSource(HumanoidArm.class)
    void nothingJumps(HumanoidArm arm) {
        for (double ticks = 0.0D; ticks < OwnStrike.LENGTH; ticks += 0.01D) {
            assertTrue(difference(fork(arm, ticks), fork(arm, ticks + 0.01D)) < 0.025D, "the fork jumps at " + ticks);
            assertTrue(OwnStrike.otherFist(ticks).distanceTo(OwnStrike.otherFist(ticks + 0.01D)) < 0.015D, "the other fist jumps at " + ticks);
        }
    }

    /** With the other hand everything is the other way round. */
    @Test
    void leftHandIsAMirror() {
        for (double ticks = 0.0D; ticks <= OwnStrike.LENGTH; ticks += 0.5D) {
            WeaponGrip right = fork(ticks);
            assertEquals(0.0D, difference(WeaponGrip.of(PlayerPose.mirrored(right.place(), true), right.turn().mirrored(), 1.0D), fork(HumanoidArm.LEFT, ticks)), 0.01D, "at " + ticks);
        }
    }

    /** Shield, spear or whatever is in the other hand has made way before the fist can be seen, at the lower edge of the picture. */
    @Test
    void otherHandMakesWayForTheFist() {
        for (double ticks = 0.0D; ticks <= OwnStrike.LENGTH; ticks += STEP) {
            Vec3 fist = OwnStrike.otherFist(ticks);
            if (fist.y > -0.7D * fist.z) {
                assertTrue(OwnStrike.otherHandIsAway(ticks) > 0.6D, "both can be seen at " + ticks);
            }
        }
    }

    /** The view jolts once, in the pictures in which the fork arrives. */
    @Test
    void landsOnceAndAtTheHit() {
        Strike strike = new Strike(null, InteractionHand.MAIN_HAND);
        int landed = 0;
        for (int tick = 0; tick < 40; tick++) {
            strike.tick();
            if (strike.lands()) {
                landed++;
                assertEquals(HIT, strike.age(0.0F));
            }
        }
        assertEquals(1, landed);
    }
}
