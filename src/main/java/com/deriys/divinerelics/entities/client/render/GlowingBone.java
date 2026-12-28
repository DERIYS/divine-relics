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
record GlowingBone(GeoBone bone, List<Face> faces, List<GlowingBone> children) {
    private static final int CORNER_SIZE = 5;
    /** So many blocks in front of the body a glow lies that shines on every side. On tilted cubes the two round differently, and the body would show in stripes. */
    private static final float IN_FRONT = 0.002F;

    /**
     * One glowing face, as it lies in its bone.
     *
     * @param corners x, y, z, u and v of each corner
     * @param out     where each corner goes when its cube grows by one block on every side: in front of the face, and away from the two corners beside it
     * @param flatX   whether its cube has no width; GeckoLib turns the normals of flat cubes to the light, so both of their sides look the same
     */
    record Face(float[] corners, float[] out, Vector3f normal, boolean flatX, boolean flatY, boolean flatZ) {
    }

    /** The glowing parts of {@code bones}, leaving out every bone and face where nothing glows in any frame. */
    static List<GlowingBone> find(List<GeoBone> bones, NativeImage glowTexture, GlowFrames frames) {
        List<GlowingBone> glowing = new ArrayList<>();
        for (GeoBone bone : bones) {
            List<Face> faces = new ArrayList<>();
            for (GeoCube cube : bone.childCubes) {
                for (GeoQuad face : cube.quads) {
                    if (face != null && glows(face, glowTexture, frames)) {
                        faces.add(place(face, cube));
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

    /** The face with the rotation of its cube already applied. */
    private static Face place(GeoQuad face, GeoCube cube) {
        PoseStack poseStack = new PoseStack();
        RenderUtils.translateToPivotPoint(poseStack, cube);
        RenderUtils.rotateMatrixAroundCube(poseStack, cube);
        RenderUtils.translateAwayFromPivotPoint(poseStack, cube);
        float[] corners = new float[face.vertices.length * CORNER_SIZE];
        for (int i = 0; i < face.vertices.length; i++) {
            GeoVertex vertex = face.vertices[i];
            Vector4f position = new Vector4f(vertex.position.x(), vertex.position.y(), vertex.position.z(), 1.0F);
            position.transform(poseStack.last().pose());
            corners[i * CORNER_SIZE] = position.x();
            corners[i * CORNER_SIZE + 1] = position.y();
            corners[i * CORNER_SIZE + 2] = position.z();
            corners[i * CORNER_SIZE + 3] = vertex.textureU;
            corners[i * CORNER_SIZE + 4] = vertex.textureV;
        }
        Vector3f normal = face.normal.copy();
        normal.transform(poseStack.last().normal());
        return new Face(corners, outwards(corners, normal), normal, cube.size.x() == 0.0F, cube.size.y() == 0.0F, cube.size.z() == 0.0F);
    }

    private static float[] outwards(float[] corners, Vector3f normal) {
        int count = corners.length / CORNER_SIZE;
        float[] out = new float[count * 3];
        for (int i = 0; i < count; i++) {
            Vector3f way = normal.copy();
            for (int beside : new int[]{(i + 1) % count, (i + count - 1) % count}) {
                Vector3f edge = new Vector3f(corners[i * CORNER_SIZE] - corners[beside * CORNER_SIZE], corners[i * CORNER_SIZE + 1] - corners[beside * CORNER_SIZE + 1],
                        corners[i * CORNER_SIZE + 2] - corners[beside * CORNER_SIZE + 2]);
                edge.normalize(); // stays 0 on a cube without that side
                way.add(edge);
            }
            out[i * 3] = way.x();
            out[i * 3 + 1] = way.y();
            out[i * 3 + 2] = way.z();
        }
        return out;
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
                Face face = this.faces.get(i);
                normal.set(face.normal.x(), face.normal.y(), face.normal.z());
                normal.transform(pose.normal());
                float normalX = up != null ? up.x() : face.flatY || face.flatZ ? Math.abs(normal.x()) : normal.x();
                float normalY = up != null ? up.y() : face.flatX || face.flatZ ? Math.abs(normal.y()) : normal.y();
                float normalZ = up != null ? up.z() : face.flatX || face.flatY ? Math.abs(normal.z()) : normal.z();
                float[] corners = face.corners;
                float grown = up == null ? 0.0F : IN_FRONT;
                for (int c = 0, o = 0; c < corners.length; c += CORNER_SIZE, o += 3) {
                    position.set(corners[c] + face.out[o] * grown, corners[c + 1] + face.out[o + 1] * grown, corners[c + 2] + face.out[o + 2] * grown, 1.0F);
                    position.transform(pose.pose());
                    buffer.vertex(position.x(), position.y(), position.z(), 1.0F, 1.0F, 1.0F, strength,
                            (column + corners[c + 3]) / frames.columns(), (row + corners[c + 4]) / frames.rows(),
                            packedOverlay, LightTexture.FULL_BRIGHT, normalX, normalY, normalZ);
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
