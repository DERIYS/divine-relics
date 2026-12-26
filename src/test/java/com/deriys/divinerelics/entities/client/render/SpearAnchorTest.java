package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.bernie.geckolib3.geo.raw.pojo.Converter;
import software.bernie.geckolib3.geo.raw.tree.RawGeometryTree;
import software.bernie.geckolib3.geo.render.GeoBuilder;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.geo.render.built.GeoVertex;
import software.bernie.geckolib3.util.RenderUtils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Throws spears at the mod's own models, in many poses. */
class SpearAnchorTest {
    private static final int THROWS = 400;
    /** Thin parts can be shallower than the least a spear goes in. */
    private static final float MARGIN = 2.0F / 16.0F;

    @ParameterizedTest(name = "{0}")
    @CsvSource({"hel_walker, 1.0, 0.7, 1.8", "draugr, 1.2, 0.7, 1.8", "brok, 0.9, 0.5, 1.6", "sindri, 0.9, 0.5, 1.6", "thor, 0.7, 1.0, 2.8"})
    void spearsStickInTheBodyAndFollowIt(String name, float scale, float width, float height) throws Exception {
        GeoModel model = load(name);
        Random random = new Random(42L);
        float leastVisible = Float.MAX_VALUE;
        for (int i = 0; i < THROWS; i++) {
            pose(model, random);
            StuckSpear spear = thrownAt(width, height, random);
            SpearAnchor anchor = SpearAnchor.find(model, spear, scale);
            assertNotNull(anchor, "throw " + i + " sticks in nothing");
            assertFalse(List.of("sword", "mjolnir", "hammer").contains(anchor.bone), "throw " + i + " sticks in the weapon");

            GeoBone bone = model.getBone(anchor.bone).orElseThrow();
            Vec3 tip = anchor.pointFromTip(bone, 0.0F, scale);
            assertTrue(isInside(bone, tip, scale, MARGIN), "throw " + i + ": the tip is not inside " + anchor.bone);
            // The way it points is the way it flew.
            Vec3 along = tip.subtract(anchor.pointFromTip(bone, 0.5F, scale)).normalize();
            assertEquals(1.0D, along.dot(new Vec3(spear.dirX, spear.dirY, spear.dirZ)), 0.001D, "throw " + i + " is turned");
            float visible = 0.0F;
            for (int step = 0; step < 40; step++) {
                Vec3 point = anchor.pointFromTip(bone, StuckSpear.LENGTH * (step + 0.5F) / 40.0F, scale);
                if (model.topLevelBones.stream().noneMatch(top -> isInsideAny(top, point, scale))) {
                    visible += StuckSpear.LENGTH / 40.0F;
                }
            }
            leastVisible = Math.min(leastVisible, visible);

            pose(model, random);
            assertTrue(isInside(bone, anchor.pointFromTip(bone, 0.0F, scale), scale, MARGIN), "throw " + i + " does not follow " + anchor.bone);
        }
        assertTrue(leastVisible > 0.25F, "a spear almost disappears: only " + leastVisible + " blocks of it can be seen");
    }

    /** The drawing and {@link SpearAnchor#pointFromTip} have to agree on where the spear is. */
    @ParameterizedTest(name = "{0}")
    @CsvSource({"hel_walker, 1.0", "thor, 0.7"})
    void drawnTipIsWhereTheTipIsSaidToBe(String name, float scale) throws Exception {
        GeoModel model = load(name);
        Random random = new Random(7L);
        for (int i = 0; i < 50; i++) {
            pose(model, random);
            SpearAnchor anchor = SpearAnchor.find(model, thrownAt(0.7F, 1.8F, random), scale);
            GeoBone bone = model.getBone(anchor.bone).orElseThrow();
            // The same steps as StuckSpearRenderer.renderOnModel, from the space the model is drawn in.
            PoseStack poseStack = new PoseStack();
            SpearAnchor.moveToBone(poseStack, bone);
            poseStack.translate(anchor.origin.x(), anchor.origin.y(), anchor.origin.z());
            poseStack.mulPose(anchor.rotation);
            float spearScale = StuckSpear.RENDER_SCALE / scale;
            poseStack.scale(spearScale, spearScale, spearScale);
            Vector4f drawn = new Vector4f(0.0F, StuckSpear.MODEL_TIP_Y, 0.0F, 1.0F);
            drawn.transform(poseStack.last().pose());
            Vec3 tip = anchor.pointFromTip(bone, 0.0F, scale);
            assertEquals(tip.x, -drawn.x() * scale, 0.002D);
            assertEquals(tip.y - 0.01D, drawn.y() * scale, 0.002D);
            assertEquals(tip.z, -drawn.z() * scale, 0.002D);
        }
    }

    private static GeoModel load(String name) throws Exception {
        try (InputStream stream = SpearAnchorTest.class.getResourceAsStream("/assets/divinerelics/geo/" + name + ".geo.json")) {
            String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            return GeoBuilder.getGeoBuilder("divinerelics").constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(json)));
        }
    }

    private static void pose(GeoModel model, Random random) {
        for (GeoBone bone : model.topLevelBones) {
            pose(bone, random);
        }
    }

    private static void pose(GeoBone bone, Random random) {
        bone.setRotationX((random.nextFloat() - 0.5F) * 1.2F);
        bone.setRotationY((random.nextFloat() - 0.5F) * 0.8F);
        bone.setRotationZ((random.nextFloat() - 0.5F) * 0.5F);
        bone.childBones.forEach(child -> pose(child, random));
    }

    /** A spear as ThrownDraupnirSpear.stickInto records it: aimed near the centre line of the hitbox. */
    private static StuckSpear thrownAt(float width, float height, Random random) {
        double yaw = random.nextDouble() * Math.PI * 2.0D;
        double pitch = (random.nextDouble() - 0.5D) * 1.4D;
        Vec3 direction = new Vec3(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        double radius = Math.min(0.15D, width * 0.25D) * random.nextDouble();
        double angle = random.nextDouble() * Math.PI * 2.0D;
        Vec3 core = new Vec3(Math.cos(angle) * radius, height * (0.4D + 0.5D * random.nextDouble()), Math.sin(angle) * radius);
        AABB box = new AABB(-width / 2.0D, 0.0D, -width / 2.0D, width / 2.0D, height, width / 2.0D);
        Vec3 entry = box.clip(core.subtract(direction.scale(16.0D)), core).orElse(core);
        float depth = (float) Mth.clamp(entry.distanceTo(core), 0.15D, StuckSpear.MAX_DEPTH);
        return new StuckSpear(entry.x, entry.y, entry.z, (float) direction.x, (float) direction.y, (float) direction.z, depth, random.nextFloat() * 360.0F);
    }

    private static boolean isInsideAny(GeoBone bone, Vec3 point, float scale) {
        return isInside(bone, point, scale, 0.0F) || bone.childBones.stream().anyMatch(child -> isInsideAny(child, point, scale));
    }

    /** Whether a point of the entity's body frame is inside one of the bone's own parts. */
    private static boolean isInside(GeoBone bone, Vec3 point, float scale, float margin) {
        PoseStack poseStack = new PoseStack();
        SpearAnchor.moveToBone(poseStack, bone);
        for (GeoCube cube : bone.childCubes) {
            poseStack.pushPose();
            RenderUtils.translateToPivotPoint(poseStack, cube);
            RenderUtils.rotateMatrixAroundCube(poseStack, cube);
            RenderUtils.translateAwayFromPivotPoint(poseStack, cube);
            Matrix4f toCube = poseStack.last().pose().copy();
            poseStack.popPose();
            toCube.invert();
            Vector4f local = new Vector4f((float) -point.x / scale, (float) (point.y - 0.01D) / scale, (float) -point.z / scale, 1.0F);
            local.transform(toCube);
            AABB box = null;
            for (GeoQuad quad : cube.quads) {
                for (GeoVertex vertex : quad == null ? new GeoVertex[0] : quad.vertices) {
                    AABB corner = new AABB(vertex.position.x(), vertex.position.y(), vertex.position.z(), vertex.position.x(), vertex.position.y(), vertex.position.z());
                    box = box == null ? corner : box.minmax(corner);
                }
            }
            if (box != null && box.inflate(margin).contains(local.x(), local.y(), local.z())) {
                return true;
            }
        }
        return false;
    }

    /** A dying body falls over. The server has to know where its spears are then, or they explode beside the picture. */
    @Test
    void theServerKnowsWhereASpearInAFallenBodyIs() {
        for (float fallen : new float[]{0.0F, 35.0F, 90.0F, 180.0F}) {
            for (float yaw : new float[]{0.0F, 70.0F, -130.0F}) {
                Vec3 inBody = new Vec3(0.2D, 1.1D, -0.4D);
                PoseStack drawn = new PoseStack(); // as StuckSpearRenderer does it
                drawn.mulPose(Vector3f.YP.rotationDegrees(-yaw));
                drawn.mulPose(Vector3f.ZP.rotationDegrees(-fallen));
                Vector4f there = new Vector4f((float) inBody.x, (float) inBody.y, (float) inBody.z, 1.0F);
                there.transform(drawn.last().pose());
                Vec3 known = StuckSpear.bodyToWorld(StuckSpear.whenFallen(inBody, fallen), Vec3.ZERO, yaw);
                assertEquals(0.0D, known.distanceTo(new Vec3(there.x(), there.y(), there.z())), 1.0E-3D, "fallen by " + fallen + ", yaw " + yaw);
            }
        }
    }
}
