package com.deriys.divinerelics.entities.client.thor;

import com.deriys.divinerelics.entities.client.TestModel;
import com.deriys.divinerelics.thor.DefeatStance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.core.manager.InstancedAnimationFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TH-33: plays his whole defeat, as GeckoLib draws it, for somebody who stands or walks around him, and measures where his face looks and what his feet do. */
class DefeatPoseTest {
    private static final Vec3 FEET = new Vec3(100.5D, 64.0D, -20.5D);
    private static final int PICTURES = 3;
    private static final double EYES = 1.62D;
    /** Seconds in which he says his two lines. */
    private static final double[][] LINES = {{6.37D, 8.18D}, {10.11D, 10.93D}};

    private final AnimationController.ModelFetcher<Thor> fetcher = animatable -> animatable instanceof Thor thor ? thor.model : null;

    @BeforeEach
    void register() {
        AnimationController.addModelFetcher(this.fetcher);
    }

    @AfterEach
    void unregister() {
        AnimationController.removeModelFetcher(this.fetcher);
    }

    /** Where whoever has beaten him is: degrees to the right of where Thor looks when he is struck, and blocks away. */
    private enum Victor {
        IN_FRONT(12.0D, 8.0D, second -> new double[]{0.0D, 5.0D}),
        CLOSE(12.0D, 10.0D, second -> new double[]{0.0D, 2.2D}),
        FAR(12.0D, 8.0D, second -> new double[]{10.0D, 40.0D}),
        TO_THE_RIGHT(12.0D, 8.0D, second -> new double[]{90.0D, 5.0D}),
        TO_THE_LEFT(12.0D, 8.0D, second -> new double[]{-90.0D, 5.0D}),
        BEHIND(12.0D, 8.0D, second -> new double[]{180.0D, 5.0D}),
        /** Walks around him all the time, 4.3 blocks a second. */
        AROUND_TO_THE_RIGHT(25.0D, 15.0D, second -> new double[]{49.0D * second, 5.0D}),
        AROUND_TO_THE_LEFT(25.0D, 15.0D, second -> new double[]{-49.0D * second, 5.0D}),
        /** Steps aside while he speaks. */
        STEPS_ASIDE(25.0D, 15.0D, second -> new double[]{40.0D * Math.max(0.0D, Math.min(1.0D, second - 6.5D)) + 50.0D * Math.max(0.0D, Math.min(1.0D, second - 9.6D)), 4.0D});

        private final double farthestOff;
        private final double usuallyOff;
        private final DoubleFunction<double[]> place;

        Victor(double farthestOff, double usuallyOff, DoubleFunction<double[]> place) {
            this.farthestOff = farthestOff;
            this.usuallyOff = usuallyOff;
            this.place = place;
        }

        private Vec3 eyes(double second, float yaw) {
            double[] now = this.place.apply(second);
            return FEET.add(Vec3.directionFromRotation(0.0F, yaw + (float) now[0]).scale(now[1])).add(0.0D, EYES, 0.0D);
        }
    }

    /** @param off how many degrees his face looks past them, and {@code body} and {@code eyes} what the numbers of the stance say about where they are */
    private record Picture(double second, double off, Vec3 left, Vec3 right, Vec3 body, Vec3 eyes, Vec3 saysBody, Vec3 saysEyes) {
    }

    private static List<Picture> play(Victor victor, float yaw) throws Exception {
        return play(victor, yaw, Vec3.ZERO);
    }

    /** @param aside how far the pose he was struck in moves him aside in the first half second */
    private static List<Picture> play(Victor victor, float yaw, Vec3 aside) throws Exception {
        Thor thor = new Thor();
        DefeatStance stance = new DefeatStance();
        stance.begin(yaw);
        List<Picture> pictures = new ArrayList<>();
        for (int tick = 0; tick < 242; tick++) {
            Vec3 eyes = victor == null ? null : victor.eyes(tick / 20.0D, yaw);
            stance.tick(tick / 20.0D, true, FEET, eyes, place -> FEET.y);
            if (tick < 10) {
                stance.stand(aside.scale(0.1D), tick / 20.0D);
            }
            for (int i = 0; i < PICTURES; i++) {
                float partialTick = (float) i / PICTURES;
                double time = tick + partialTick;
                double second = time / 20.0D;
                thor.model.processor.tickAnimation(thor, 1, time, new AnimationEvent<>(thor, 0.0F, 0.0F, 0.0F, false, List.of()), thor.model.parser, true);
                DefeatPose.look(thor.model.geo, stance, second, partialTick);
                Vec3 middle = at(thor, stance, partialTick, "head", 0.0D, 66.0D, 0.0D);
                Vec3 nose = at(thor, stance, partialTick, "head", 0.0D, 66.0D, -16.0D);
                double off = eyes == null ? 0.0D : Mth.wrapDegrees(yaw(nose.subtract(middle)) - yaw(eyes.subtract(middle)));
                pictures.add(new Picture(second, off, at(thor, stance, partialTick, "feet", -6.5D, 0.0D, -2.5D), at(thor, stance, partialTick, "feet2", 6.5D, 0.0D, -2.5D),
                        at(thor, stance, partialTick, "down", 0.0D, 29.5D, 0.0D), middle, stance.body(second, FEET), stance.eyes(second, FEET)));
            }
        }
        return pictures;
    }

    private static Vec3 at(Thor thor, DefeatStance stance, float partialTick, String bone, double x, double y, double z) {
        return FEET.add(stance.shift(partialTick)).add(DefeatPose.place(thor.model.geo.getBone(bone).orElseThrow(), new Vec3(x / 16.0D, y / 16.0D, z / 16.0D), stance.yaw(partialTick)));
    }

    private static double yaw(Vec3 way) {
        return Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG - 90.0D;
    }

    @ParameterizedTest
    @EnumSource(Victor.class)
    void looksAtWhoeverHasBeatenHimWhenHeTalks(Victor victor) throws Exception {
        List<Picture> pictures = play(victor, 35.0F);
        for (double[] line : LINES) {
            List<Picture> spoken = pictures.stream().filter(picture -> picture.second >= line[0] && picture.second <= line[1]).toList();
            double farthest = spoken.stream().mapToDouble(picture -> Math.abs(picture.off)).max().orElseThrow();
            double usually = spoken.stream().mapToDouble(picture -> Math.abs(picture.off)).average().orElseThrow();
            System.out.printf("%s, from %.1f s on: looks %.1f degrees past them on average, %.1f at most%n", victor, line[0], usually, farthest);
            assertTrue(farthest < victor.farthestOff, "looks " + farthest + " degrees past " + victor);
            assertTrue(usually < victor.usuallyOff, "looks " + usually + " degrees past " + victor + " on average");
        }
    }

    /** Struck in the middle of a lunge he is drawn up to a block and a quarter aside. When he looks back over his shoulder for the last time he has to be where the server knows him. */
    @Test
    void comesBackFromTheLungeInWhichHeWasStruck() throws Exception {
        List<Picture> lunge = play(Victor.IN_FRONT, 0.0F, new Vec3(0.3D, 0.0D, 1.2D));
        List<Picture> usual = play(Victor.IN_FRONT, 0.0F);
        double farthest = 0.0D;
        for (int i = 1; i < lunge.size() && lunge.get(i).second < 11.9D; i++) {
            Picture now = lunge.get(i);
            Picture before = lunge.get(i - 1);
            double off = now.body.subtract(usual.get(i).body).horizontalDistance();
            assertTrue(now.second < 0.5D || off < 1.4D, "after " + now.second + " seconds he is " + off + " blocks aside");
            assertTrue(now.second < 9.45D || off < 0.05D, "after " + now.second + " seconds he is still " + off + " blocks aside");
            if (now.second > 0.55D) {
                farthest = Math.max(farthest, Math.min(now.left.subtract(before.left).horizontalDistance(), now.right.subtract(before.right).horizontalDistance()));
            }
        }
        System.out.printf("out of a lunge: the foot he stands on slides %.3f blocks in a picture at most%n", farthest);
        assertTrue(farthest < 0.03D, "both feet slide " + farthest + " blocks in one picture");
    }

    /** One of his feet always stays where it is, also while he turns. */
    @ParameterizedTest
    @EnumSource(Victor.class)
    void turnsOnTheFootHeStandsOn(Victor victor) throws Exception {
        List<Picture> pictures = play(victor, -120.0F);
        double farthest = 0.0D;
        double when = 0.0D;
        for (int i = 1; i < pictures.size() && pictures.get(i).second < 11.9D; i++) {
            Picture before = pictures.get(i - 1);
            Picture now = pictures.get(i);
            double slides = Math.min(now.left.subtract(before.left).horizontalDistance(), now.right.subtract(before.right).horizontalDistance());
            if (slides > farthest) {
                farthest = slides;
                when = now.second;
            }
        }
        System.out.printf("%s: the foot he stands on slides %.3f blocks in a picture at most, at %.2f s%n", victor, farthest, when);
        assertTrue(farthest < 0.025D, "both feet slide " + farthest + " blocks in one picture after " + when + " seconds");
    }

    /** Server and clients only know from a few numbers where he is. They have to fit his movement, or his voice and his things would not be where he is. */
    @Test
    void theNumbersFitHisMovement() throws Exception {
        for (Picture picture : play(null, 80.0F)) {
            assertEquals(0.0D, picture.body.distanceTo(picture.saysBody), 0.16D, "his body after " + picture.second + " seconds");
            assertEquals(0.0D, picture.eyes.distanceTo(picture.saysEyes), 0.32D, "his eyes after " + picture.second + " seconds");
        }
    }

    private static final class Thor implements IAnimatable {
        private final AnimationFactory factory = new InstancedAnimationFactory(this);
        private final TestModel<Thor> model = new TestModel<>("thor");

        private Thor() throws Exception {
        }

        @Override
        public void registerControllers(AnimationData data) {
            data.addAnimationController(new AnimationController<>(this, "controller", 0, event -> {
                event.getController().setAnimation(new AnimationBuilder().addAnimation("animation.thor.defeat", ILoopType.EDefaultLoopTypes.PLAY_ONCE));
                return PlayState.CONTINUE;
            }));
        }

        @Override
        public AnimationFactory getFactory() {
            return this.factory;
        }
    }
}
