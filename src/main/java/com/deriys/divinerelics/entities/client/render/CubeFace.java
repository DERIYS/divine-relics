package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.geo.render.built.GeoVertex;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.Arrays;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * One face of a GeckoLib model as it lies in its bone. How a cube is turned within its bone never changes, so that is worked out once and not in every picture.
 *
 * @param corners x, y, z, u and v of each corner
 * @param out     where each corner goes when its cube grows by one block on every side: in front of the face, and away from the two corners beside it
 * @param flatX   whether its cube has no width, see {@link #toTheLight}
 */
record CubeFace(float[] corners, float[] out, Vector3f normal, boolean flatX, boolean flatY, boolean flatZ) {
    static final int CORNER_SIZE = 5;

    /** x, y and z of all corners of the cubes on a bone, as they lie in it. */
    static double[] cornersOn(GeoBone bone) {
        return bone.childCubes.stream().flatMap(cube -> Arrays.stream(cube.quads).filter(Objects::nonNull).map(face -> of(face, cube).corners)).flatMapToDouble(
                corners -> IntStream.range(0, corners.length).filter(i -> i % CORNER_SIZE < 3).mapToDouble(i -> corners[i])).toArray();
    }

    /** The face with the rotation of its cube already applied. */
    static CubeFace of(GeoQuad face, GeoCube cube) {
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
        return new CubeFace(corners, outwards(corners, normal), normal, cube.size.x() == 0.0F, cube.size.y() == 0.0F, cube.size.z() == 0.0F);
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

    /** Where the face points in the pose of its bone, for its shading. {@code shaded} takes the answer, so that nothing new is made for it. */
    void shade(PoseStack.Pose pose, Vector3f shaded) {
        shaded.set(this.normal.x(), this.normal.y(), this.normal.z());
        shaded.transform(pose.normal());
        toTheLight(shaded, this.flatX, this.flatY, this.flatZ);
    }

    /** GeckoLib turns the normals of flat cubes to the light, so both of their sides look the same. */
    static void toTheLight(Vector3f normal, boolean flatX, boolean flatY, boolean flatZ) {
        normal.set(flatY || flatZ ? Math.abs(normal.x()) : normal.x(), flatX || flatZ ? Math.abs(normal.y()) : normal.y(), flatX || flatY ? Math.abs(normal.z()) : normal.z());
    }
}
