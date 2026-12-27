package com.deriys.divinerelics.entities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Light, trails and the returning hammer have to find the hand of somebody who swims or glides: compared with what the game's own PlayerRenderer does. */
class LyingTest {
    private static final Vec3[] PLACES = {new Vec3(-0.6D, 1.6D, 0.45D), new Vec3(0.3D, 0.9D, -0.2D), new Vec3(0.0D, 0.0D, 0.0D)};
    private static final Vec3 AHEAD = new Vec3(0.0D, 0.0D, 1.0D);

    /** The game's model looks along -z, ours along +z. */
    private static Vec3 inTheGame(PoseStack game, Vec3 place) {
        Vector4f v = new Vector4f((float) -place.x, (float) place.y, (float) -place.z, 1.0F);
        v.transform(game.last().pose());
        return new Vec3(-v.x(), v.y(), -v.z());
    }

    private static void sameAsInTheGame(PoseStack game, Lying lying, String when) {
        for (Vec3 place : PLACES) {
            assertEquals(0.0D, inTheGame(game, place).distanceTo(lying.place(place)), 1.0E-4D, when);
            assertEquals(0.0D, inTheGame(game, place).subtract(inTheGame(game, Vec3.ZERO)).distanceTo(lying.direction(place)), 1.0E-4D, when);
        }
    }

    @Test
    void swimmersLieAsInTheGame() {
        for (float share : new float[]{0.3F, 1.0F}) {
            for (float xRot : new float[]{-60.0F, 0.0F, 35.0F}) {
                for (boolean isStretched : new boolean[]{true, false}) {
                    PoseStack game = new PoseStack();
                    game.mulPose(Vector3f.XP.rotationDegrees(Mth.lerp(share, 0.0F, -90.0F - xRot)));
                    if (isStretched) {
                        game.translate(0.0D, -1.0D, 0.3F);
                    }
                    sameAsInTheGame(game, Lying.swimming(share, xRot, isStretched), share + " of swimming, looking down by " + xRot);
                }
            }
        }
        assertTrue(Lying.swimming(1.0F, 0.0F, true).place(new Vec3(0.0D, 1.6D, 0.0D)).y < 0.5D, "the hand of a swimmer is not above them");
    }

    @Test
    void glidersLieAsInTheGame() {
        for (float ticks : new float[]{0.0F, 4.0F, 30.0F}) {
            for (float xRot : new float[]{-30.0F, 0.0F, 50.0F}) {
                for (float aside : new float[]{-70.0F, 0.0F, 25.0F}) {
                    Vec3 way = AHEAD.yRot(aside * Mth.DEG_TO_RAD);
                    PoseStack game = new PoseStack();
                    game.mulPose(Vector3f.XP.rotationDegrees(Mth.clamp(ticks * ticks / 100.0F, 0.0F, 1.0F) * (-90.0F - xRot)));
                    game.mulPose(Vector3f.YP.rotation((float) (Math.signum(way.x * AHEAD.z - way.z * AHEAD.x) * Math.acos(Math.min(1.0D, way.dot(AHEAD))))));
                    sameAsInTheGame(game, Lying.gliding(ticks, xRot, AHEAD, way), "gliding for " + ticks + " ticks, looking down by " + xRot + ", " + aside + " aside");
                }
            }
        }
        assertEquals(1.0D, Lying.gliding(30.0D, 0.0F, AHEAD, Vec3.ZERO).direction(new Vec3(0.0D, 1.0D, 0.0D)).z, 1.0E-6D, "whoever hangs in the air");
    }
}
