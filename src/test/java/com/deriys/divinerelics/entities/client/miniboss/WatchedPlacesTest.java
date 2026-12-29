package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import software.bernie.geckolib3.geo.raw.pojo.Converter;
import software.bernie.geckolib3.geo.raw.tree.RawGeometryTree;
import software.bernie.geckolib3.geo.render.GeoBuilder;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.util.RenderUtils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The places on a boss from which its sparks and its lightning come lie where the model is drawn, on every bone. */
class WatchedPlacesTest {
    private static final Vec3 FEET = new Vec3(100.5D, 64.0D, -20.25D);
    private static final float SCALE = 0.9F;

    private static final class Show extends BossShow<MiniBoss> {
        private Show(MiniBoss boss, List<GeoBone> bones) {
            super(boss);
            for (GeoBone bone : bones) {
                this.watch(bone.name, bone.name, 3.0D, 20.0D, -5.0D);
            }
        }

        @Override
        protected void show(BossMove move, int tick) {
        }
    }

    @BeforeAll
    static void startMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @ParameterizedTest
    @ValueSource(strings = {"dreki", "hateful", "traveller", "frost_ancient"})
    void lieWhereTheModelIsDrawn(String name) throws Exception {
        GeoModel model;
        try (InputStream geo = WatchedPlacesTest.class.getResourceAsStream("/assets/divinerelics/geo/" + name + ".geo.json")) {
            model = GeoBuilder.getGeoBuilder("divinerelics").constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(new String(geo.readAllBytes(), StandardCharsets.UTF_8))));
        }
        List<GeoBone> bones = new ArrayList<>();
        model.topLevelBones.forEach(bone -> add(bones, bone));
        assertTrue(bones.size() > 30, "only " + bones.size() + " bones");
        MiniBoss boss = Mockito.mock(MiniBoss.class);
        Mockito.when(boss.getPosition(Mockito.anyFloat())).thenReturn(FEET);
        boss.yBodyRotO = boss.yBodyRot = 35.0F;
        Show show = new Show(boss, bones);
        Random random = new Random(2L);
        for (int picture = 0; picture < 5; picture++) {
            boss.tickCount = picture;
            for (GeoBone bone : bones) {
                bone.setRotationX((float) random.nextGaussian());
                bone.setRotationY((float) random.nextGaussian());
                bone.setPositionZ((float) random.nextGaussian());
                bone.setScaleX(0.7F + 0.6F * random.nextFloat()); // the Frost Ancient's heart beats, more to one side than to another
                bone.setScaleY(0.7F + 0.6F * random.nextFloat());
                bone.setScaleZ(random.nextInt(12) == 0 ? 0.0F : 0.7F + 0.6F * random.nextFloat());
            }
            show.drawn(model, SCALE, 0.5F);
            for (GeoBone bone : bones) {
                assertEquals(0.0D, show.at(bone.name).distanceTo(place(bone)), 1.0E-6D, bone.name);
            }
        }
    }

    private static void add(List<GeoBone> all, GeoBone bone) {
        all.add(bone);
        bone.childBones.forEach(child -> add(all, child));
    }

    /** From the root of the model to this bone, one after the other. */
    private static Vec3 place(GeoBone last) {
        List<GeoBone> way = new ArrayList<>();
        for (GeoBone bone = last; bone != null; bone = bone.parent) {
            way.add(0, bone);
        }
        PoseStack pose = new PoseStack();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - 35.0F));
        pose.scale(SCALE, SCALE, SCALE);
        way.forEach(bone -> RenderUtils.prepMatrixForBone(pose, bone));
        Vector4f place = new Vector4f(3.0F / 16.0F, 20.0F / 16.0F, -5.0F / 16.0F, 1.0F);
        place.transform(pose.last().pose());
        return FEET.add(place.x(), place.y(), place.z());
    }
}
