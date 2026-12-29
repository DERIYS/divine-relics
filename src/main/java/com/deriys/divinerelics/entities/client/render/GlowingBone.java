package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.renderer.LightTexture;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.geo.render.built.GeoVertex;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * The part of a model's bone (and the bones below it) that glows: only the faces with something on them in the glow
 * texture. Drawing the whole model again for a pair of eyes would cost more than drawing the mob itself.
 * <p>
 * This runs for every glowing mob on every drawn frame. So everything that never changes, such as the way a cube is
 * turned within its bone, is worked out once in {@link #find}, and drawing creates no objects for faces or corners.
 */
record GlowingBone(GeoBone bone, List<CubeFace> faces, List<GlowingBone> children) {
    /** So many blocks in front of the body a glow lies that shines on every side. On tilted cubes the two round differently, and the body would show in stripes. */
    private static final float IN_FRONT = 0.002F;

    /** The glowing parts of {@code bones}, leaving out every bone and face where nothing glows in any frame. */
    static List<GlowingBone> find(List<GeoBone> bones, NativeImage glowTexture, GlowFrames frames) {
        List<GlowingBone> glowing = new ArrayList<>();
        for (GeoBone bone : bones) {
            List<CubeFace> faces = new ArrayList<>();
            for (GeoCube cube : bone.childCubes) {
                for (GeoQuad face : cube.quads) {
                    if (face != null && glows(face, glowTexture, frames)) {
                        faces.add(CubeFace.of(face, cube));
                    }
                }
            }
            List<GlowingBone> children = find(bone.childBones, glowTexture, frames);
            if (!faces.isEmpty() || !children.isEmpty()) {
                glowing.add(new GlowingBone(bone, List.copyOf(faces), List.copyOf(children)));
            }
        }
        return glowing;
    }

    /** Whether any pixel of the texture is visible on {@code face}, in any frame. */
    private static boolean glows(GeoQuad face, NativeImage texture, GlowFrames frames) {
        int width = texture.getWidth() / frames.columns();
        int height = texture.getHeight() / frames.rows();
        float minU = Float.MAX_VALUE;
        float minV = Float.MAX_VALUE;
        float maxU = -Float.MAX_VALUE;
        float maxV = -Float.MAX_VALUE;
        for (GeoVertex vertex : face.vertices) {
            minU = Math.min(minU, vertex.textureU);
            minV = Math.min(minV, vertex.textureV);
            maxU = Math.max(maxU, vertex.textureU);
            maxV = Math.max(maxV, vertex.textureV);
        }
        int fromX = Math.max(0, (int) Math.floor(minU * width + 0.01F));
        int fromY = Math.max(0, (int) Math.floor(minV * height + 0.01F));
        int toX = Math.min(width, (int) Math.ceil(maxU * width - 0.01F));
        int toY = Math.min(height, (int) Math.ceil(maxV * height - 0.01F));
        for (int frame = 0; frame < frames.count(); frame++) {
            int left = frame % frames.columns() * width;
            int top = frame / frames.columns() * height;
            for (int y = fromY; y < toY; y++) {
                for (int x = fromX; x < toX; x++) {
                    if (texture.getPixelRGBA(left + x, top + y) >>> 24 != 0) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Draws the glowing faces of {@code bones} at full brightness, in the pose the model is in and with the given frame of the glow.
     *
     * @param strength from 0, where nothing glows, to 1
     * @param evenly   whether every face is as bright as one that points up, and never hidden by the body in some of its pixels. Otherwise the game still shades
     *                 them a little, down to less than half
     */
    static void draw(List<GlowingBone> bones, PoseStack poseStack, VertexConsumer buffer, int packedOverlay, GlowFrames frames, int frame, float strength,
                     boolean evenly) {
        Vector4f position = new Vector4f();
        Vector3f normal = new Vector3f();
        Vector3f up = null;
        if (evenly) {
            up = new Vector3f(0.0F, 1.0F, 0.0F);
            up.transform(poseStack.last().normal());
        }
        for (int i = 0; i < bones.size(); i++) {
            bones.get(i).draw(poseStack, buffer, packedOverlay, frames, frame % frames.columns(), frame / frames.columns(), strength, up, position, normal);
        }
    }

    /**
     * @param up what is up in the world, if every face is to be shaded as if it pointed there. {@code position} and {@code normal} are only there to be used over
     *           and over again
     */
    private void draw(PoseStack poseStack, VertexConsumer buffer, int packedOverlay, GlowFrames frames, int column, int row, float strength,
                      @Nullable Vector3f up, Vector4f position, Vector3f normal) {
        poseStack.pushPose();
        RenderUtils.prepMatrixForBone(poseStack, this.bone);
        if (!this.bone.isHidden() && !this.bone.cubesAreHidden()) {
            PoseStack.Pose pose = poseStack.last();
            for (int i = 0; i < this.faces.size(); i++) {
                CubeFace face = this.faces.get(i);
                Vector3f shaded = up;
                if (shaded == null) {
                    face.shade(pose, normal);
                    shaded = normal;
                }
                float[] corners = face.corners();
                float[] out = face.out();
                float grown = up == null ? 0.0F : IN_FRONT;
                for (int c = 0, o = 0; c < corners.length; c += CubeFace.CORNER_SIZE, o += 3) {
                    position.set(corners[c] + out[o] * grown, corners[c + 1] + out[o + 1] * grown, corners[c + 2] + out[o + 2] * grown, 1.0F);
                    position.transform(pose.pose());
                    buffer.vertex(position.x(), position.y(), position.z(), 1.0F, 1.0F, 1.0F, strength,
                            (column + corners[c + 3]) / frames.columns(), (row + corners[c + 4]) / frames.rows(),
                            packedOverlay, LightTexture.FULL_BRIGHT, shaded.x(), shaded.y(), shaded.z());
                }
            }
        }
        if (!this.bone.childBonesAreHiddenToo()) {
            for (int i = 0; i < this.children.size(); i++) {
                this.children.get(i).draw(poseStack, buffer, packedOverlay, frames, column, row, strength, up, position, normal);
            }
        }
        poseStack.popPose();
    }
}
