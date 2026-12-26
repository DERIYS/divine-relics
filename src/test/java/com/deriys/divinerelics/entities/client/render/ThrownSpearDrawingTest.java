package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThrownSpearDrawingTest {
    private static final float DELTA = 1.0E-5F;

    @Test
    void slidesInOnceAndGently() {
        assertEquals(0.0D, ThrownSpearDrawing.slidIn(-1.0E9D));
        assertEquals(0.0D, ThrownSpearDrawing.slidIn(0.0D));
        assertEquals(1.0D, ThrownSpearDrawing.slidIn(ThrownSpearDrawing.SLIDE_SECONDS));
        assertEquals(1.0D, ThrownSpearDrawing.slidIn(Double.MAX_VALUE));
        double before = 0.0D;
        for (int i = 1; i <= 200; i++) {
            double now = ThrownSpearDrawing.slidIn(ThrownSpearDrawing.SLIDE_SECONDS * i / 200.0D);
            assertTrue(now > before && now - before < 0.008D, "it jumps or goes back at step " + i);
            before = now;
        }
    }

    /** The slide has to end where the short spear ends, or it would jump at the end. */
    @Test
    void slideFitsTheModels() throws Exception {
        assertEquals(11.0D, edge("thrown_shaft", "to", true), "the lower half begins at the ring");
        double shortEnd = edge("thrown_glow", "from", false);
        double longEnd = edge("thrown_shaft_glow", "from", false) - 11.0D;
        assertEquals(shortEnd, longEnd + ThrownSpearDrawing.SLIDE, 1.0E-6D);
        assertEquals(StuckSpear.LENGTH, (edge("thrown", "to", true) - shortEnd) / 16.0D * StuckSpear.RENDER_SCALE, 1.0E-6D);
        assertEquals(edge("spear", "to", true) - edge("spear", "from", false), edge("thrown", "to", true) - longEnd, 1.0E-6D, "it does not fly at full length");
    }

    @Test
    void cutsTheFaceAndItsPictureAtTheRing() {
        // A face 4 high (0 to 4), its picture from 0 at the top to 8 at the bottom.
        int[] face = face(new float[][]{{1, 4, 0, 5, 0}, {1, 0, 0, 5, 8}, {2, 0, 0, 7, 8}, {2, 4, 0, 7, 0}});
        assertCorners(new float[][]{{1, 0, 0, 5, 2}, {1, -3, 0, 5, 8}, {2, -3, 0, 7, 8}, {2, 0, 0, 7, 2}}, ThrownSpearDrawing.cut(face, -3.0F, 0.0F));
        assertCorners(new float[][]{{1, -1, 0, 5, 0}, {1, -5, 0, 5, 8}, {2, -5, 0, 7, 8}, {2, -1, 0, 7, 0}}, ThrownSpearDrawing.cut(face, -5.0F, 0.0F));
        assertNull(ThrownSpearDrawing.cut(face, 0.0F, 0.0F), "it is completely inside the ring");
        int[] level = face(new float[][]{{1, 4, 1, 5, 0}, {1, 4, 0, 5, 8}, {2, 4, 0, 7, 8}, {2, 4, 1, 7, 0}});
        assertNull(ThrownSpearDrawing.cut(level, -3.0F, 0.0F));
        assertCorners(new float[][]{{1, -1, 1, 5, 0}, {1, -1, 0, 5, 8}, {2, -1, 0, 7, 8}, {2, -1, 1, 7, 0}}, ThrownSpearDrawing.cut(level, -5.0F, 0.0F));
        assertEquals(4.0F, Float.intBitsToFloat(face[1]), "the model itself was changed");
    }

    /** A spear must not turn at the moment it goes into its target: the flying and the stuck one are drawn in different ways. */
    @Test
    void sitsInTheTargetAsItWasTurnedInTheAir() {
        Random random = new Random(5L);
        for (int i = 0; i < 500; i++) {
            float yaw = random.nextFloat() * 360.0F - 180.0F;
            float pitch = random.nextFloat() * 170.0F - 85.0F;
            float spin = random.nextFloat() * 3000.0F;
            float bodyYaw = random.nextFloat() * 720.0F - 360.0F;

            // As in ThrownDraupnirSpearRenderer.
            Quaternion inFlight = Vector3f.YP.rotationDegrees(yaw - 90.0F);
            inFlight.mul(Vector3f.ZP.rotationDegrees(pitch + 90.0F));
            inFlight.mul(Vector3f.YN.rotationDegrees(spin));
            inFlight.mul(Vector3f.ZP.rotationDegrees(180.0F));

            // As in ThrownDraupnirSpear.stickInto and StuckSpearRenderer.render.
            double yawRadians = Math.toRadians(yaw);
            double pitchRadians = Math.toRadians(pitch);
            Vec3 direction = new Vec3(Math.sin(yawRadians) * Math.cos(pitchRadians), Math.sin(pitchRadians), Math.cos(yawRadians) * Math.cos(pitchRadians))
                    .yRot((float) Math.toRadians(bodyYaw));
            StuckSpear stuck = new StuckSpear(0.0D, 0.0D, 0.0D, (float) direction.x, (float) direction.y, (float) direction.z, 0.0F, StuckSpear.rollInFlight(spin, yaw, bodyYaw));
            Quaternion inTarget = Vector3f.YP.rotationDegrees(-bodyYaw);
            inTarget.mul(stuck.modelRotation());

            for (Vector3f axis : new Vector3f[]{Vector3f.XP, Vector3f.YP, Vector3f.ZP}) {
                Vector3f expected = axis.copy();
                expected.transform(inFlight);
                Vector3f actual = axis.copy();
                actual.transform(inTarget);
                assertTrue(expected.dot(actual) > 0.999F, "throw " + i + ": " + expected + " becomes " + actual);
            }
        }
    }

    private static double edge(String model, String corner, boolean highest) throws Exception {
        try (InputStream stream = ThrownSpearDrawingTest.class.getResourceAsStream("/assets/divinerelics/models/item/draupnir_spear/" + model + ".json")) {
            double edge = highest ? -Double.MAX_VALUE : Double.MAX_VALUE;
            for (JsonElement element : JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("elements")) {
                double y = element.getAsJsonObject().getAsJsonArray(corner).get(1).getAsDouble();
                edge = highest ? Math.max(edge, y) : Math.min(edge, y);
            }
            return edge;
        }
    }

    /** Corners as x, y, z and the place in the picture, in the format of baked models. */
    private static int[] face(float[][] corners) {
        int[] vertices = new int[32];
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < 5; k++) {
                vertices[i * 8 + (k < 3 ? k : k + 1)] = Float.floatToRawIntBits(corners[i][k]);
            }
        }
        return vertices;
    }

    private static void assertCorners(float[][] expected, int[] vertices) {
        for (int i = 0; i < 4; i++) {
            float[] corner = new float[5];
            for (int k = 0; k < 5; k++) {
                corner[k] = Float.intBitsToFloat(vertices[i * 8 + (k < 3 ? k : k + 1)]);
            }
            assertArrayEquals(expected[i], corner, DELTA, "corner " + i);
        }
    }
}
