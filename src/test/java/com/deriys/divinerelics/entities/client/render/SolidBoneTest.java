package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import software.bernie.geckolib3.geo.raw.pojo.Converter;
import software.bernie.geckolib3.geo.raw.tree.RawGeometryTree;
import software.bernie.geckolib3.geo.render.GeoBuilder;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The creatures look as if GeckoLib itself had drawn them: the same corners in the same order, with the same colours, pictures and shading. */
class SolidBoneTest {
    private static final int LIGHT = 0xA000B0;
    /** Where the direction of a corner begins among its numbers. */
    private static final int NORMAL = 11;
    private static final int OVERLAY = 0xA0000;
    /** GeckoLib's own way to draw a creature. Without a game there is no graphics card to make a real one for. */
    private static final GeoEntityRenderer<?> PLAIN = Mockito.mock(GeoEntityRenderer.class, Mockito.withSettings().stubOnly().defaultAnswer(Mockito.CALLS_REAL_METHODS));

    @ParameterizedTest
    @ValueSource(strings = {"dreki", "hateful", "traveller", "frost_ancient", "thor", "thor_no_mjolnir", "thor_w_mjolnir", "draugr", "hel_walker", "brok", "sindri"})
    void drawsWhatGeckoLibDraws(String creature) throws Exception {
        GeoModel model;
        try (InputStream geo = SolidBoneTest.class.getResourceAsStream("/assets/divinerelics/geo/" + creature + ".geo.json")) {
            model = GeoBuilder.getGeoBuilder("divinerelics").constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(new String(geo.readAllBytes(), StandardCharsets.UTF_8))));
        }
        List<SolidBone> ours = model.topLevelBones.stream().map(SolidBone::of).toList();
        Random random = new Random(5L);
        for (int i = 0; i < 4; i++) {
            model.topLevelBones.forEach(bone -> pose(bone, random));
            PoseStack poseStack = new PoseStack();
            poseStack.translate(4.0D, -2.0D, 9.0D);
            poseStack.mulPose(Vector3f.YP.rotationDegrees(random.nextFloat() * 360.0F));
            if (i == 3) { // pieces of armour can break off
                model.topLevelBones.forEach(bone -> breakOff(bone, random));
            }
            List<float[]> expected = new ArrayList<>();
            for (GeoBone bone : model.topLevelBones) {
                PLAIN.renderRecursively(bone, poseStack, recorder(expected), LIGHT, OVERLAY, 0.9F, 0.8F, 0.7F, 0.6F);
            }
            List<float[]> actual = new ArrayList<>();
            for (SolidBone bone : ours) {
                bone.draw(poseStack, recorder(actual), LIGHT, OVERLAY, 0.9F, 0.8F, 0.7F, 0.6F, new Vector4f(), new Vector3f());
            }
            assertTrue(expected.size() > (i == 3 ? 100 : 1000), "only " + expected.size() + " corners");
            assertEquals(expected.size(), actual.size());
            int withoutSize = 0;
            for (int corner = 0; corner < expected.size(); corner++) {
                float[] wanted = expected.get(corner);
                float[] drawn = actual.get(corner);
                if (!Float.isFinite(wanted[NORMAL] + wanted[NORMAL + 1] + wanted[NORMAL + 2])) { // a bone that has shrunk to nothing points nowhere
                    assertArrayEquals(Arrays.copyOf(expected.get(corner / 4 * 4), 3), Arrays.copyOf(wanted, 3), 1.0E-4F, "it has a size after all, corner " + corner);
                    wanted = Arrays.copyOf(wanted, NORMAL);
                    drawn = Arrays.copyOf(drawn, NORMAL);
                    withoutSize++;
                }
                assertArrayEquals(wanted, drawn, 1.0E-4F, "corner " + corner);
            }
            assertTrue(withoutSize < expected.size() / 2, "hardly anything can be seen, so this tests nothing");
        }
    }

    private static VertexConsumer recorder(List<float[]> corners) {
        return Mockito.mock(VertexConsumer.class, Mockito.withSettings().stubOnly().defaultAnswer(call -> {
            float[] corner = new float[call.getArguments().length];
            for (int i = 0; i < corner.length; i++) {
                corner[i] = ((Number) call.getArgument(i)).floatValue();
            }
            corners.add(corner);
            return null;
        }));
    }

    private static void pose(GeoBone bone, Random random) {
        bone.setRotationX((random.nextFloat() - 0.5F) * 2.0F);
        bone.setRotationY((random.nextFloat() - 0.5F) * 2.0F);
        bone.setRotationZ((random.nextFloat() - 0.5F) * 2.0F);
        bone.setPositionY(random.nextFloat());
        scale(bone, random);
        bone.childBones.forEach(child -> pose(child, random));
    }

    /** As the Frost Ancient's heart beats and his snow melts: to all sides alike, more to one side than to another, and to nothing. */
    private static void scale(GeoBone bone, Random random) {
        int kind = random.nextInt(10);
        float even = kind == 0 && bone.childBones.isEmpty() ? 0.0F : kind < 4 ? 0.7F + 0.6F * random.nextFloat() : 1.0F;
        bone.setScaleX(kind > 6 ? 0.7F + 0.6F * random.nextFloat() : even);
        bone.setScaleY(kind > 6 ? 0.7F + 0.6F * random.nextFloat() : even);
        bone.setScaleZ(kind > 6 ? 0.7F + 0.6F * random.nextFloat() : even);
    }

    private static void breakOff(GeoBone bone, Random random) {
        for (GeoBone child : bone.childBones) {
            child.setHidden(child.childBones.isEmpty() && random.nextInt(3) == 0);
            child.setCubesHidden(random.nextInt(5) == 0);
            breakOff(child, random);
        }
    }
}
