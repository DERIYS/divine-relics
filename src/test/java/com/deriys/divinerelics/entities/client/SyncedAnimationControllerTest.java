package com.deriys.divinerelics.entities.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.Animation;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.core.manager.InstancedAnimationFactory;
import software.bernie.geckolib3.core.molang.MolangParser;
import software.bernie.geckolib3.core.processor.AnimationProcessor;
import software.bernie.geckolib3.geo.raw.pojo.Converter;
import software.bernie.geckolib3.geo.raw.tree.RawGeometryTree;
import software.bernie.geckolib3.geo.render.GeoBuilder;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.util.json.JsonAnimationUtils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plays the own animations of the mobs through GeckoLib, frame by frame, the way their renderers do. */
class SyncedAnimationControllerTest {
    private static final double FIRST_ATTACK = 47.0D;
    private static final double SECOND_ATTACK = 101.0D;
    private static final double END = 160.0D;
    /** While they walk between the two attacks. */
    private static final double HURRIES = 85.0D;

    private final AnimationController.ModelFetcher<Mob> fetcher = animatable -> animatable instanceof Mob mob ? mob.model : null;

    @BeforeEach
    void register() {
        AnimationController.addModelFetcher(this.fetcher);
    }

    @AfterEach
    void unregister() {
        AnimationController.removeModelFetcher(this.fetcher);
    }

    /** Between them, the fights use every attack of these mobs. */
    private enum Fight {
        HEL_WALKER_CHOP_THRUST("hel_walker", "attack_1", "attack_2", 30, 15),
        HEL_WALKER_BACKHAND_CHOP("hel_walker", "attack_3", "attack_1", 30, 15),
        DRAUGR_SWEEP_BACKHAND("draugr", "attack_2", "attack_3", 30, 15),
        DRAUGR_LEAP_SWEEP("draugr", "attack", "attack_2", 30, 15),
        BROK("brok", "attack", "attack", 20, 8),
        SINDRI("sindri", "attack", "attack", 20, 8);

        private final String mob;
        private final String firstAttack;
        private final String secondAttack;
        private final double attackTicks;
        private final double impactTick;

        Fight(String mob, String firstAttack, String secondAttack, double attackTicks, double impactTick) {
            this.mob = mob;
            this.firstAttack = firstAttack;
            this.secondAttack = secondAttack;
            this.attackTicks = attackTicks;
            this.impactTick = impactTick;
        }

        /** Idle, walk, an attack, walk, the other attack, idle. */
        private String animationAt(double tick) {
            String name;
            if (tick >= FIRST_ATTACK && tick < FIRST_ATTACK + this.attackTicks) {
                name = this.firstAttack;
            } else if (tick >= SECOND_ATTACK && tick < SECOND_ATTACK + this.attackTicks) {
                name = this.secondAttack;
            } else {
                name = tick >= 20.0D && tick < SECOND_ATTACK ? "walk" : "idle";
            }
            return "animation." + this.mob + "." + name;
        }
    }

    /**
     * The limits are in degrees per frame. The Draugr's is higher because the front of his skirt has 80 degrees to go from a stride to the
     * start of an attack; Sindri lifts his forearm as far, from walking to looking at his hammer.
     */
    @ParameterizedTest(name = "{0}, {1} frames per second")
    @CsvSource({
            "HEL_WALKER_CHOP_THRUST, 144, 3.5", "HEL_WALKER_CHOP_THRUST, 60, 8.0", "HEL_WALKER_CHOP_THRUST, 30, 15.0",
            "HEL_WALKER_BACKHAND_CHOP, 60, 8.0", "DRAUGR_SWEEP_BACKHAND, 60, 10.0", "DRAUGR_LEAP_SWEEP, 60, 10.0", "BROK, 60, 10.0", "SINDRI, 60, 15.0"
    })
    void changesOfAnimationDoNotJump(Fight fight, int framesPerSecond, float limit) throws Exception {
        List<Frame> blended = play(fight, true, framesPerSecond);
        List<Frame> snapping = play(fight, false, framesPerSecond);
        System.out.printf("%s, %d fps: biggest turn in a frame around a change: %.1f degrees blended, %.1f snapping%n",
                fight, framesPerSecond, biggestTurnAtChanges(blended), biggestTurnAtChanges(snapping));
        assertTrue(biggestTurnAtChanges(snapping) > 25.0F, "the animations do not differ, so this tests nothing");
        assertTrue(biggestTurnAtChanges(blended) < limit, "jumps by " + biggestTurnAtChanges(blended) + " degrees");
    }

    @ParameterizedTest
    @EnumSource(Fight.class)
    void attacksReachTheirImpactPoseOnTime(Fight fight) throws Exception {
        List<Frame> blended = play(fight, true, 60);
        List<Frame> snapping = play(fight, false, 60);
        for (double start : new double[]{FIRST_ATTACK, SECOND_ATTACK}) {
            for (int i = 0; i < blended.size(); i++) {
                double elapsed = blended.get(i).tick - start;
                if (elapsed >= fight.impactTick - 1.0D && elapsed <= fight.impactTick + 1.0D) {
                    float off = biggestDifference(blended.get(i), snapping.get(i));
                    // One tick before a quick blow lands, the last traces of the blend may still be there.
                    assertTrue(off < (elapsed < fight.impactTick ? 2.0F : 0.5F), off + " degrees off " + elapsed + " ticks into the attack");
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Fight.class)
    void walkingEndsUpExactlyAsAnimated(Fight fight) throws Exception {
        List<Frame> blended = play(fight, true, 60);
        List<Frame> snapping = play(fight, false, 60);
        for (int i = 0; i < blended.size(); i++) {
            double walking = blended.get(i).tick - (FIRST_ATTACK + fight.attackTicks);
            if (walking > 12.0D && blended.get(i).tick < SECOND_ATTACK) {
                assertTrue(biggestDifference(blended.get(i), snapping.get(i)) < 0.01F, "still off after " + walking + " ticks");
            }
        }
    }

    /** From {@link #HURRIES} on it walks twice as fast: every picture must be the one that comes at twice the time since then, beginning where it was. */
    @ParameterizedTest
    @EnumSource(value = Fight.class, names = {"HEL_WALKER_CHOP_THRUST", "DRAUGR_SWEEP_BACKHAND"})
    void anotherPaceGoesOnFromWhereTheWalkWas(Fight fight) throws Exception {
        List<Frame> steady = play(new Mob(fight, false), 60);
        Mob hurrying = new Mob(fight, false);
        hurrying.hurries = true;
        List<Frame> faster = play(hurrying, 60);
        int from = (int) Math.round(HURRIES * 3.0D) + 1; // 3 pictures a tick, and the pace changes from the next one on
        assertTrue(biggestDifference(steady.get(from), steady.get(from + 20)) > 5.0F, "the walk does not move, so this tests nothing");
        for (int i = 0; steady.get(from + 2 * i).tick < SECOND_ATTACK - 1.0D; i++) {
            float off = biggestDifference(faster.get(from + i), steady.get(from + 2 * i));
            assertTrue(off < 0.1F, off + " degrees off " + i + " pictures after the change of pace");
        }
    }

    private record Frame(double tick, String animation, Map<String, float[]> rotations) {
    }

    private static List<Frame> play(Fight fight, boolean blending, int framesPerSecond) throws Exception {
        return play(new Mob(fight, blending), framesPerSecond);
    }

    private static List<Frame> play(Mob mob, int framesPerSecond) {
        List<Frame> frames = new ArrayList<>();
        for (double tick = 0.0D; tick < END; tick += 20.0D / framesPerSecond) {
            mob.tick = tick;
            AnimationEvent<Mob> event = new AnimationEvent<>(mob, 0.0F, 0.0F, 0.0F, false, List.of());
            mob.model.processor.tickAnimation(mob, 1, tick, event, mob.model.parser, true);
            Map<String, float[]> rotations = new HashMap<>();
            for (GeoBone bone : mob.model.bones) {
                rotations.put(bone.name, new float[]{bone.getRotationX(), bone.getRotationY(), bone.getRotationZ()});
            }
            frames.add(new Frame(tick, mob.fight.animationAt(tick), rotations));
        }
        return frames;
    }

    /** The most any bone turns between two frames, in the first two ticks after each change of animation. */
    private static float biggestTurnAtChanges(List<Frame> frames) {
        float biggest = 0.0F;
        double changed = Double.NEGATIVE_INFINITY;
        for (int i = 1; i < frames.size(); i++) {
            if (!frames.get(i).animation.equals(frames.get(i - 1).animation)) {
                changed = frames.get(i).tick;
            }
            if (frames.get(i).tick - changed <= 2.0D) {
                biggest = Math.max(biggest, biggestDifference(frames.get(i), frames.get(i - 1)));
            }
        }
        return biggest;
    }

    private static float biggestDifference(Frame a, Frame b) {
        float biggest = 0.0F;
        for (Map.Entry<String, float[]> entry : a.rotations.entrySet()) {
            float[] other = b.rotations.get(entry.getKey());
            for (int i = 0; i < 3; i++) {
                double turn = entry.getValue()[i] - other[i];
                biggest = Math.max(biggest, (float) Math.abs(Math.toDegrees(Math.IEEEremainder(turn, 2.0D * Math.PI))));
            }
        }
        return biggest;
    }

    private static final class Mob implements IAnimatable {
        private final AnimationFactory factory = new InstancedAnimationFactory(this);
        private final Fight fight;
        private final Model model;
        private final boolean blending;
        private boolean hurries;
        private double tick;

        private Mob(Fight fight, boolean blending) throws Exception {
            this.fight = fight;
            this.model = new Model(fight.mob);
            this.blending = blending;
        }

        /** The same choices as the predicates of the mobs. */
        private PlayState predicate(AnimationEvent<Mob> event) {
            String animation = this.fight.animationAt(this.tick);
            if (animation.contains("attack")) {
                double start = this.tick < SECOND_ATTACK ? FIRST_ATTACK : SECOND_ATTACK;
                ((SyncedAnimationController<Mob>) event.getController()).playSynced(animation, (int) start, this.tick - start);
            } else {
                event.getController().setAnimation(new AnimationBuilder().addAnimation(animation, ILoopType.EDefaultLoopTypes.LOOP));
                ((SyncedAnimationController<Mob>) event.getController()).setRate(this.hurries && this.tick >= HURRIES - 1.0E-6D ? 2.0D : 1.0D);
            }
            return PlayState.CONTINUE;
        }

        @Override
        public void registerControllers(AnimationData data) {
            SyncedAnimationController<Mob> controller = new SyncedAnimationController<>(this, "controller", 0, this::predicate);
            data.addAnimationController(this.blending ? controller.withBlending() : controller);
        }

        @Override
        public AnimationFactory getFactory() {
            return this.factory;
        }
    }

    private static final class Model implements IAnimatableModel<Mob> {
        private final MolangParser parser = new MolangParser();
        private final Map<String, Animation> animations = new HashMap<>();
        private final List<GeoBone> bones = new ArrayList<>();
        private final AnimationProcessor<Mob> processor = new AnimationProcessor<>(this);

        private Model(String mob) throws Exception {
            GeoModel model = GeoBuilder.getGeoBuilder("divinerelics").constructGeoModel(
                    RawGeometryTree.parseHierarchy(Converter.fromJsonString(read("geo/" + mob + ".geo.json"))));
            model.topLevelBones.forEach(this::add);
            JsonObject json = JsonParser.parseString(read("animations/" + mob + ".animation.json")).getAsJsonObject();
            for (var entry : JsonAnimationUtils.getAnimations(json)) {
                this.animations.put(entry.getKey(), JsonAnimationUtils.deserializeJsonToAnimation(entry, this.parser));
            }
        }

        private void add(GeoBone bone) {
            this.bones.add(bone);
            this.processor.registerModelRenderer(bone);
            bone.childBones.forEach(this::add);
        }

        private static String read(String path) throws Exception {
            try (InputStream stream = SyncedAnimationControllerTest.class.getResourceAsStream("/assets/divinerelics/" + path)) {
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        @Override
        public AnimationProcessor<Mob> getAnimationProcessor() {
            return this.processor;
        }

        @Override
        public Animation getAnimation(String name, IAnimatable animatable) {
            return this.animations.get(name);
        }

        @Override
        public void setMolangQueries(IAnimatable animatable, double seekTime) {
        }
    }
}
