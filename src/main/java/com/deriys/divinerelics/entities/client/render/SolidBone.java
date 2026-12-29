package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * A bone of a GeckoLib model with everything on it and beyond it, ready to be drawn. The corners are those that GeckoLib would draw, in the same order.
 * <p>
 * GeckoLib turns everything to and fro for every cube and makes new objects for every corner, in every picture, and a mini boss has up to 150 cubes. Above all, each of those
 * numbers lies somewhere else in the memory, and the processor waits for them longer than it calculates. Here all numbers of a bone lie in one row, and each cube is already
 * turned the way it lies in its bone.
 *
 * @param faces of all its cubes, {@link #FACE} numbers for each: where it points, in which directions its cube is flat, and x, y, z, u and v of its corners
 */
record SolidBone(GeoBone bone, float[] faces, SolidBone[] children) {
    private static final int CORNERS = 4;
    /** Where the corners begin, and how many numbers a face has. */
    private static final int FIRST_CORNER = 4;
    private static final int FACE = FIRST_CORNER + CORNERS * CubeFace.CORNER_SIZE;
    private static final int FLAT_X = 1;
    private static final int FLAT_Y = 2;
    private static final int FLAT_Z = 4;

    static SolidBone of(GeoBone bone) {
        List<CubeFace> all = new ArrayList<>();
        for (GeoCube cube : bone.childCubes) {
            for (GeoQuad quad : cube.quads) {
                if (quad != null) {
                    all.add(CubeFace.of(quad, cube));
                }
            }
        }
        float[] faces = new float[all.size() * FACE];
        for (int i = 0; i < all.size(); i++) {
            CubeFace face = all.get(i);
            int at = i * FACE;
            faces[at] = face.normal().x();
            faces[at + 1] = face.normal().y();
            faces[at + 2] = face.normal().z();
            faces[at + 3] = (face.flatX() ? FLAT_X : 0) + (face.flatY() ? FLAT_Y : 0) + (face.flatZ() ? FLAT_Z : 0);
            System.arraycopy(face.corners(), 0, faces, at + FIRST_CORNER, face.corners().length);
        }
        return new SolidBone(bone, faces, bone.childBones.stream().map(SolidBone::of).toArray(SolidBone[]::new));
    }

    /** @param direction and {@code normal} are only there to be used over and over again */
    void draw(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha, Vector4f direction, Vector3f normal) {
        if (this.bone.isHidden()) {
            return; // and nothing beyond it either
        }
        poseStack.pushPose();
        RenderUtils.prepMatrixForBone(poseStack, this.bone);
        if (this.faces.length > 0 && !this.bone.cubesAreHidden()) {
            this.drawFaces(poseStack.last(), buffer, packedLight, packedOverlay, red, green, blue, alpha, direction, normal);
        }
        for (SolidBone child : this.children) {
            child.draw(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, direction, normal);
        }
        poseStack.popPose();
    }

    private void drawFaces(PoseStack.Pose pose, VertexConsumer buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha, Vector4f direction, Vector3f normal) {
        // The numbers of the pose, taken out once for all corners: where the three directions of the bone go, and where it is itself.
        direction.set(1.0F, 0.0F, 0.0F, 0.0F);
        direction.transform(pose.pose());
        float xx = direction.x();
        float xy = direction.y();
        float xz = direction.z();
        direction.set(0.0F, 1.0F, 0.0F, 0.0F);
        direction.transform(pose.pose());
        float yx = direction.x();
        float yy = direction.y();
        float yz = direction.z();
        direction.set(0.0F, 0.0F, 1.0F, 0.0F);
        direction.transform(pose.pose());
        float zx = direction.x();
        float zy = direction.y();
        float zz = direction.z();
        direction.set(0.0F, 0.0F, 0.0F, 1.0F);
        direction.transform(pose.pose());
        float atX = direction.x();
        float atY = direction.y();
        float atZ = direction.z();
        float[] all = this.faces;
        for (int face = 0; face < all.length; face += FACE) {
            normal.set(all[face], all[face + 1], all[face + 2]);
            normal.transform(pose.normal());
            float normalX = normal.x();
            float normalY = normal.y();
            float normalZ = normal.z();
            int flat = (int) all[face + 3];
            if (flat != 0) { // GeckoLib turns the normals of flat cubes to the light, so both of their sides look the same
                normalX = (flat & (FLAT_Y | FLAT_Z)) != 0 ? Math.abs(normalX) : normalX;
                normalY = (flat & (FLAT_X | FLAT_Z)) != 0 ? Math.abs(normalY) : normalY;
                normalZ = (flat & (FLAT_X | FLAT_Y)) != 0 ? Math.abs(normalZ) : normalZ;
            }
            for (int corner = face + FIRST_CORNER; corner < face + FACE; corner += CubeFace.CORNER_SIZE) {
                float x = all[corner];
                float y = all[corner + 1];
                float z = all[corner + 2];
                buffer.vertex(xx * x + yx * y + zx * z + atX, xy * x + yy * y + zy * z + atY, xz * x + yz * y + zz * z + atZ, red, green, blue, alpha, all[corner + 3], all[corner + 4],
                        packedOverlay, packedLight, normalX, normalY, normalZ);
            }
        }
    }
}
