package com.deriys.divinerelics.entities.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.bernie.geckolib3.core.ConstantValue;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.Animation;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.keyframe.BoneAnimation;
import software.bernie.geckolib3.core.keyframe.KeyFrame;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.core.manager.InstancedAnimationFactory;
import software.bernie.geckolib3.core.molang.MolangParser;
import software.bernie.geckolib3.core.processor.AnimationProcessor;
import software.bernie.geckolib3.geo.raw.pojo.Converter;
import software.bernie.geckolib3.geo.raw.tree.RawGeometryTree;
import software.bernie.geckolib3.geo.render.GeoBuilder;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.util.json.JsonAnimationUtils;
import software.bernie.shadowed.eliotlash.mclib.math.IValue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Leaving out the keys that are over changes nothing about the movements, and spares almost all of the work. */
class KeyTrackTest {
    private final AnimationController.ModelFetcher<Mob> fetcher = animatable -> animatable instanceof Mob mob ? mob : null;

    @BeforeEach
    void register() {
        AnimationController.addModelFetcher(this.fetcher);
    }

    @AfterEach
    void unregister() {
        AnimationController.removeModelFetcher(this.fetcher);
        KeyTrack.startAt(0.0D);
    }

    /** Every animation of every creature, one after the other, those that go on and on for more than one round, beside GeckoLib's own controller. */
    @ParameterizedTest
    @ValueSource(strings = {"dreki", "hateful", "traveller", "frost_ancient", "thor", "draugr", "hel_walker", "brok", "sindri"})
    void everyPictureIsExactlyTheSame(String creature) throws Exception {
        Mob plain = new Mob(creature, false);
        Mob ours = new Mob(creature, true);
        double tick = 3.0D;
        int moved = 0;
        for (Animation animation : ours.animations.values()) {
            float[] before = null;
            for (double end = tick + animation.animationLength * 1.4D + 1.0D; tick < end; tick += 0.37D) {
                float[] expected = plain.play(animation.animationName, tick);
                float[] actual = ours.play(animation.animationName, tick);
                assertArrayEquals(expected, actual, 0.0F, animation.animationName + " at " + tick);
                moved += before != null && !Arrays.equals(before, actual) ? 1 : 0;
                before = actual;
            }
        }
        assertTrue(moved > 100, "hardly anything moves, so this tests nothing");
        for (Animation animation : ours.animations.values()) {
            for (BoneAnimation bone : animation.boneAnimations) {
                assertTrue(bone.rotationKeyFrames.xKeyFrames.size() <= 8 || bone.rotationKeyFrames.xKeyFrames instanceof KeyTrack, bone.boneName + " in " + animation.animationName + " is still searched from its beginning");
            }
        }
    }

    @Test
    void onlyAFewKeysAreLookedAt() {
        List<KeyFrame<IValue>> keys = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            keys.add(new KeyFrame<>(i == 0 ? 0.0D : 0.25D, ConstantValue.fromDouble(i), ConstantValue.fromDouble(i + 1)));
        }
        List<KeyFrame<IValue>> track = KeyTrack.of(keys, null);
        for (double tick : new double[]{0.0D, 0.1D, 0.25D, 100.0D, 200.13D, 249.7D, 400.0D}) {
            KeyTrack.startAt(tick);
            int looked = 0;
            double time = 0.0D;
            KeyFrame<IValue> found = null;
            for (KeyFrame<IValue> key : track) { // the way GeckoLib does it
                looked++;
                time += key.getLength();
                if (time > tick) {
                    found = key;
                    break;
                }
            }
            assertTrue(looked <= 2, "looked at " + looked + " keys at " + tick);
            assertSame(tick >= 249.75D ? null : keys.get((int) (tick / 0.25D) + 1), found, "at " + tick);
        }
    }

    @Test
    void shortOrUnorderedListsStayAsTheyAre() {
        List<KeyFrame<IValue>> keys = new ArrayList<>(List.of(new KeyFrame<>(0.0D, null, null), new KeyFrame<>(1.0D, null, null)));
        assertSame(keys, KeyTrack.of(keys, null));
        for (int i = 0; i < 20; i++) {
            keys.add(new KeyFrame<>(i == 7 ? -0.5D : 1.0D, null, null));
        }
        assertSame(keys, KeyTrack.of(keys, null), "GeckoLib would find another key in such a list");
        assertEquals(22, keys.size());
    }

    private static final class Mob implements IAnimatable, IAnimatableModel<Mob> {
        private final AnimationFactory factory = new InstancedAnimationFactory(this);
        private final MolangParser parser = new MolangParser();
        private final Map<String, Animation> animations = new TreeMap<>();
        private final List<GeoBone> bones = new ArrayList<>();
        private final AnimationProcessor<Mob> processor = new AnimationProcessor<>(this);
        private final boolean ours;
        private String playing;

        private Mob(String name, boolean ours) throws Exception {
            this.ours = ours;
            GeoBuilder.getGeoBuilder("divinerelics").constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(read("geo/" + name + ".geo.json")))).topLevelBones.forEach(this::add);
            JsonObject json = JsonParser.parseString(read("animations/" + name + ".animation.json")).getAsJsonObject();
            for (var entry : JsonAnimationUtils.getAnimations(json)) {
                this.animations.put(entry.getKey(), JsonAnimationUtils.deserializeJsonToAnimation(entry, this.parser));
            }
        }

        private static String read(String path) throws Exception {
            try (InputStream stream = KeyTrackTest.class.getResourceAsStream("/assets/divinerelics/" + path)) {
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        private void add(GeoBone bone) {
            this.bones.add(bone);
            this.processor.registerModelRenderer(bone);
            bone.childBones.forEach(this::add);
        }

        private float[] play(String animation, double tick) {
            this.playing = animation;
            this.processor.tickAnimation(this, 1, tick, new AnimationEvent<>(this, 0.0F, 0.0F, 0.0F, false, List.of()), this.parser, true);
            float[] pose = new float[this.bones.size() * 9];
            int i = 0;
            for (GeoBone bone : this.bones) {
                for (float value : new float[]{bone.getRotationX(), bone.getRotationY(), bone.getRotationZ(), bone.getPositionX(), bone.getPositionY(), bone.getPositionZ(), bone.getScaleX(), bone.getScaleY(),
                        bone.getScaleZ()}) {
                    pose[i++] = value;
                }
            }
            return pose;
        }

        private PlayState choose(AnimationEvent<Mob> event) {
            event.getController().setAnimation(new AnimationBuilder().addAnimation(this.playing));
            return PlayState.CONTINUE;
        }

        @Override
        public void registerControllers(AnimationData data) {
            data.addAnimationController(this.ours ? new SyncedAnimationController<>(this, "controller", 0, this::choose) : new AnimationController<>(this, "controller", 0, this::choose));
        }

        @Override
        public AnimationFactory getFactory() {
            return this.factory;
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
