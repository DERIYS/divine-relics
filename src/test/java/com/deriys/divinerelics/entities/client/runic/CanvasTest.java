package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector4f;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** The lumps of ice and stone, the spikes and the whirling rocks are boxes with the picture of a block on them. */
class CanvasTest {
    private static final int COLOR = 0xE1F0FF;
    private static final int LIGHT = 0xB000A0;

    @BeforeAll
    static void startMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** The quick way to draw a corner takes its colour as a part of 1, and the game makes a number up to 255 out of that again. */
    @Test
    void boxesKeepTheirColoursToTheLastDigit() {
        for (int color = 0; color < 256; color++) {
            assertEquals(color, (int) (Canvas.shade(0xABCD00 | color) * 255.0F) & 255);
        }
        assertEquals(0xE1, (int) (Canvas.shade(COLOR >> 16) * 255.0F));
    }

    @Test
    void boxesHaveSixSidesWithThePixelsOfTheirBlock() {
        TextureAtlasSprite picture = Mockito.mock(TextureAtlasSprite.class);
        Mockito.when(picture.getU(Mockito.anyDouble())).thenAnswer(call -> (float) (0.25D + call.<Double>getArgument(0) / 1000.0D));
        Mockito.when(picture.getV(Mockito.anyDouble())).thenAnswer(call -> (float) (0.5D + call.<Double>getArgument(0) / 1000.0D));
        PoseStack poseStack = new PoseStack();
        Canvas canvas = new Canvas(new BladesFire.View(poseStack, new Camera(), 0.0D), null, type -> this.recorder(), 0.0F, true);
        Vec3 place = new Vec3(4.0D, -2.0D, 7.0D); // far enough away to be drawn in full size
        Turn turn = Turn.y(40.0D).times(Turn.x(25.0D));
        for (Vec3 size : new Vec3[]{new Vec3(0.3D, 0.2D, 0.25D), new Vec3(1.4D, 0.5D, 0.02D)}) {
            for (double seed : new double[]{0.0D, 0.37D, 0.91D}) {
                this.drawn.clear();
                canvas.box(place, turn, size, picture, COLOR, LIGHT, seed);
                List<float[]> expected = box(poseStack, place, turn, size, picture, seed);
                assertEquals(6 * 4, this.drawn.size());
                for (int corner = 0; corner < expected.size(); corner++) {
                    assertArrayEquals(expected.get(corner), this.drawn.get(corner), 1.0E-6F, "corner " + corner);
                }
            }
        }
    }

    private final List<float[]> drawn = new ArrayList<>();

    private VertexConsumer recorder() {
        return Mockito.mock(VertexConsumer.class, Mockito.withSettings().stubOnly().defaultAnswer(call -> {
            float[] corner = new float[call.getArguments().length];
            for (int i = 0; i < corner.length; i++) {
                corner[i] = ((Number) call.getArgument(i)).floatValue();
            }
            this.drawn.add(corner);
            return null;
        }));
    }

    /** Side by side, step by step. */
    private static List<float[]> box(PoseStack poseStack, Vec3 place, Turn turn, Vec3 size, TextureAtlasSprite picture, double seed) {
        List<float[]> corners = new ArrayList<>();
        poseStack.pushPose();
        poseStack.translate(place.x, place.y, place.z);
        PlayerPose.turn(poseStack, turn);
        poseStack.scale((float) size.x, (float) size.y, (float) size.z);
        for (Direction side : Direction.values()) {
            Vec3 n = Vec3.atLowerCornerOf(side.getNormal());
            Vec3 b = side.getAxis().isVertical() ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 a = b.cross(n);
            double wide = Mth.clamp(16.0D * (Math.abs(a.x) * size.x + Math.abs(a.z) * size.z), 1.0D, 16.0D);
            double high = Mth.clamp(16.0D * (Math.abs(b.y) * size.y + Math.abs(b.z) * size.z), 1.0D, 16.0D);
            double u = (16.0D - wide) * (seed * 97.0D % 1.0D);
            double v = (16.0D - high) * (seed * 53.0D % 1.0D);
            Vec3 normal = turn.apply(n);
            for (int corner = 0; corner < 4; corner++) {
                double x = corner < 2 ? -0.5D : 0.5D;
                double y = corner == 0 || corner == 3 ? 0.5D : -0.5D;
                Vec3 p = n.scale(0.5D).add(a.scale(x)).add(b.scale(y));
                Vector4f seen = new Vector4f((float) p.x, (float) p.y, (float) p.z, 1.0F);
                seen.transform(poseStack.last().pose());
                corners.add(new float[]{seen.x(), seen.y(), seen.z(), Canvas.shade(COLOR >> 16), Canvas.shade(COLOR >> 8), Canvas.shade(COLOR), 1.0F, picture.getU(u + (x + 0.5D) * wide), picture.getV(v + (0.5D - y) * high),
                        OverlayTexture.NO_OVERLAY, LIGHT, (float) normal.x, (float) normal.y, (float) normal.z});
            }
        }
        poseStack.popPose();
        return corners;
    }
}
