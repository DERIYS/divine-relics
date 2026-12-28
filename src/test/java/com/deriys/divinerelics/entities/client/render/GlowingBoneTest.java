package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultedVertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.bernie.geckolib3.geo.raw.pojo.Converter;
import software.bernie.geckolib3.geo.raw.tree.RawGeometryTree;
import software.bernie.geckolib3.geo.render.GeoBuilder;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.provider.GeoModelProvider;
import software.bernie.geckolib3.renderers.geo.IGeoRenderer;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the glow of the Hel Walker and the Draugr with drawing their whole models in the glow texture. */
class GlowingBoneTest {

    @ParameterizedTest
    @CsvSource({"hel_walker, 1, 1", "draugr, 8, 9"})
    void drawsExactlyTheFacesWithGlowingPixels(String mob, int columns, int rows) throws Exception {
        GlowFrames frames = new GlowFrames(columns, rows, 2);
        GeoModel model;
        NativeImage texture;
        try (InputStream geo = open("geo/" + mob + ".geo.json"); InputStream png = open("textures/entity/" + mob + "_glow.png")) {
            String json = new String(geo.readAllBytes(), StandardCharsets.UTF_8);
            model = GeoBuilder.getGeoBuilder("divinerelics").constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(json)));
            texture = NativeImage.read(png);
        }
        List<GlowingBone> glowing = GlowingBone.find(model.topLevelBones, texture, frames);
        IGeoRenderer<Object> renderer = new Renderer();
        Random random = new Random(3L);
        for (int i = 0; i < 20; i++) {
            model.topLevelBones.forEach(bone -> pose(bone, random));
            PoseStack poseStack = new PoseStack();
            poseStack.translate(1.0D, 2.0D, -3.0D);
            poseStack.mulPose(Vector3f.YP.rotationDegrees(random.nextFloat() * 360.0F));

            Recorder whole = new Recorder();
            for (GeoBone bone : model.topLevelBones) {
                renderer.renderRecursively(bone, poseStack, whole, LightTexture.FULL_BRIGHT, 0, 1.0F, 1.0F, 1.0F, 1.0F);
            }
            Recorder glow = new Recorder();
            int frame = random.nextInt(frames.count());
            GlowingBone.draw(glowing, poseStack, glow, 0, frames, frame, 1.0F, false);

            // Same faces, same corners, same order: only those without a glowing pixel are missing, and all use the chosen frame.
            List<List<Corner>> expected = whole.faces().stream().filter(face -> hasGlowingPixel(face, texture, frames, frame))
                    .map(face -> face.stream().map(corner -> corner.on(frames, frame)).toList()).toList();
            assertEquals(expected.size(), glow.faces().size());
            for (int face = 0; face < expected.size(); face++) {
                for (int corner = 0; corner < 4; corner++) {
                    assertSame(expected.get(face).get(corner), glow.faces().get(face).get(corner));
                }
            }
            // A glow that shines on every side is the same, only shaded as if every face pointed up, and a hair's breadth in front of the body.
            Recorder even = new Recorder();
            GlowingBone.draw(glowing, poseStack, even, 0, frames, frame, 1.0F, true);
            assertEquals(expected.size(), even.faces().size());
            for (int face = 0; face < expected.size(); face++) {
                for (int corner = 0; corner < 4; corner++) {
                    Corner lit = even.faces().get(face).get(corner);
                    Corner body = expected.get(face).get(corner);
                    double out = (lit.x - body.x) * body.normalX + (lit.y - body.y) * body.normalY + (lit.z - body.z) * body.normalZ;
                    assertEquals(0.002D, Math.abs(out), 1.0E-4D);
                    assertEquals(0.0F, lit.normalX, 1.0E-4F);
                    assertEquals(1.0F, lit.normalY, 1.0E-4F);
                    assertEquals(0.0F, lit.normalZ, 1.0E-4F);
                }
            }
            if (i == 0) {
                System.out.println(mob + ": glow draws " + glow.faces().size() + " of " + whole.faces().size() + " faces");
                assertTrue(glow.faces().size() < whole.faces().size() / 2, "draws almost everything");
            }
        }
        texture.close();
    }

    /** Equal except for rounding: the glow applies the rotation of the cubes beforehand, GeckoLib while it draws. */
    private static void assertSame(Corner expected, Corner actual) {
        assertEquals(expected.x, actual.x, 1.0E-4F);
        assertEquals(expected.y, actual.y, 1.0E-4F);
        assertEquals(expected.z, actual.z, 1.0E-4F);
        assertEquals(expected.u, actual.u, 1.0E-6F);
        assertEquals(expected.v, actual.v, 1.0E-6F);
        assertEquals(expected.light, actual.light);
        assertEquals(expected.normalX, actual.normalX, 1.0E-4F);
        assertEquals(expected.normalY, actual.normalY, 1.0E-4F);
        assertEquals(expected.normalZ, actual.normalZ, 1.0E-4F);
    }

    @Test
    void framesPlayInOrderAndGroupsDoNotGlowInStep() {
        GlowFrames frames = new GlowFrames(8, 9, 2);
        int first = frames.at(0.0F, 7);
        for (int tick = 0; tick < 1000; tick++) {
            assertEquals((first + tick / 2) % 72, frames.at(tick + 0.5F, 7));
        }
        // Mobs that appeared together, whose numbers follow each other, are at least half a second apart.
        for (int other = 8; other < 14; other++) {
            int apart = Math.floorMod(frames.at(0.0F, other) - first, 72);
            assertTrue(Math.min(apart, 72 - apart) >= 5, "mob " + other + " is only " + apart + " frames ahead");
        }
        // Whoever has been in the world for days still gets a frame.
        assertTrue(frames.at(20.0F * 60 * 60 * 24 * 30, Integer.MAX_VALUE) >= 0);
        assertEquals(0, GlowFrames.STILL.at(1234.5F, 99));
    }

    private static InputStream open(String path) {
        return GlowingBoneTest.class.getResourceAsStream("/assets/divinerelics/" + path);
    }

    private static void pose(GeoBone bone, Random random) {
        bone.setRotationX((random.nextFloat() - 0.5F) * 2.0F);
        bone.setRotationY((random.nextFloat() - 0.5F) * 2.0F);
        bone.setRotationZ((random.nextFloat() - 0.5F) * 2.0F);
        bone.setPositionY(random.nextFloat());
        bone.childBones.forEach(child -> pose(child, random));
    }

    /** Whether the middle of any visible pixel of the frame lies on the face. */
    private static boolean hasGlowingPixel(List<Corner> face, NativeImage texture, GlowFrames frames, int frame) {
        int width = texture.getWidth() / frames.columns();
        int height = texture.getHeight() / frames.rows();
        double minU = face.stream().mapToDouble(Corner::u).min().orElseThrow();
        double maxU = face.stream().mapToDouble(Corner::u).max().orElseThrow();
        double minV = face.stream().mapToDouble(Corner::v).min().orElseThrow();
        double maxV = face.stream().mapToDouble(Corner::v).max().orElseThrow();
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                double u = (x + 0.5D) / width;
                double v = (y + 0.5D) / height;
                if (u > minU && u < maxU && v > minV && v < maxV && (texture.getPixelRGBA(frame % frames.columns() * width + x, frame / frames.columns() * height + y) >>> 24) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private record Corner(float x, float y, float z, float u, float v, int light, float normalX, float normalY, float normalZ) {
        private Corner on(GlowFrames frames, int frame) {
            return new Corner(this.x, this.y, this.z, (frame % frames.columns() + this.u) / frames.columns(),
                    (frame / frames.columns() + this.v) / frames.rows(), this.light, this.normalX, this.normalY, this.normalZ);
        }
    }

    private static final class Recorder extends DefaultedVertexConsumer {
        private final List<Corner> corners = new ArrayList<>();

        private List<List<Corner>> faces() {
            List<List<Corner>> faces = new ArrayList<>();
            for (int i = 0; i < this.corners.size(); i += 4) {
                faces.add(List.copyOf(this.corners.subList(i, i + 4)));
            }
            return faces;
        }

        @Override
        public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v,
                           int overlay, int light, float normalX, float normalY, float normalZ) {
            // Adding 0 makes -0 and 0 the same.
            this.corners.add(new Corner(x, y, z, u, v, light, normalX + 0.0F, normalY + 0.0F, normalZ + 0.0F));
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void endVertex() {
            throw new UnsupportedOperationException();
        }
    }

    private static final class Renderer implements IGeoRenderer<Object> {
        @Override
        public MultiBufferSource getCurrentRTB() {
            return null;
        }

        @Override
        public GeoModelProvider getGeoModelProvider() {
            return null;
        }

        @Override
        public ResourceLocation getTextureLocation(Object animatable) {
            return null;
        }
    }
}
