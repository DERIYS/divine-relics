package com.deriys.divinerelics.entities.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.builder.Animation;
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

/** The model and the animations of a mob, for GeckoLib without the game around it. */
public final class TestModel<T extends IAnimatable> implements IAnimatableModel<T> {
    public final MolangParser parser = new MolangParser();
    private final Map<String, Animation> animations = new HashMap<>();
    public final GeoModel geo;
    public final List<GeoBone> bones = new ArrayList<>();
    public final AnimationProcessor<T> processor = new AnimationProcessor<>(this);

    public TestModel(String mob) throws Exception {
        this.geo = GeoBuilder.getGeoBuilder("divinerelics").constructGeoModel(
                RawGeometryTree.parseHierarchy(Converter.fromJsonString(read("geo/" + mob + ".geo.json"))));
        this.geo.topLevelBones.forEach(this::add);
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
        try (InputStream stream = TestModel.class.getResourceAsStream("/assets/divinerelics/" + path)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Override
    public AnimationProcessor<T> getAnimationProcessor() {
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
