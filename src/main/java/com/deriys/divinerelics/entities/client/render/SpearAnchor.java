package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.geo.render.built.GeoVertex;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.Set;

/**
 * A stuck spear fixed to a part of a GeckoLib model, so it follows that part through every animation.
 * <p>
 * The server only knows the hitbox, which is wider than the model and does not lean, walk or lunge. So the client looks
 * for the part the spear hits in the pose the model is in when the spear is first drawn, and fixes it there.
 */
final class SpearAnchor {
    /** Height of the ground offset GeckoLib draws every entity at, in blocks. */
    private static final float GECKOLIB_OFFSET_Y = 0.01F;
    /** What a creature holds in its hands: a spear goes past it, into the body. */
    private static final Set<String> HELD_BONES = Set.of("sword", "mjolnir", "hammer");
    /** Parts thinner than this (in blocks) are cloth, hair or spikes: a spear goes through them if it hits more behind. */
    private static final float SOLID_THICKNESS = 1.5F / 16.0F;
    /** How deep the tip goes in: this share of the part it hits, and never less or more than the limits (in blocks). */
    private static final float DEPTH_SHARE = 0.75F;
    private static final float MIN_DEPTH = 0.1F;

    /** The bone the spear is fixed to. */
    final String bone;
    /** Where the spear model's centre goes and how it is turned, in the space of that bone. */
    final Vector3f origin;
    final Quaternion rotation;
    /** The spear's direction in the space of that bone. */
    final Vector3f direction;

    private SpearAnchor(String bone, Vector3f origin, Quaternion rotation, Vector3f direction) {
        this.bone = bone;
        this.origin = origin;
        this.rotation = rotation;
        this.direction = direction;
    }

    /**
     * Fixes {@code spear} to the part of {@code model} it hits in the model's current pose, or returns null if the
     * model has no parts. {@code scale} is the scale the model is drawn at.
     */
    @Nullable
    static SpearAnchor find(GeoModel model, StuckSpear spear, float scale) {
        // From the entity's body frame (facing +z, in blocks) to the model's own space (facing -z, before scaling).
        Vector3f direction = new Vector3f(-spear.dirX, spear.dirY, -spear.dirZ);
        Vec3 tip = spear.pointFromTip(0.0D);
        Vector3f start = new Vector3f((float) -tip.x / scale, (float) (tip.y - GECKOLIB_OFFSET_Y) / scale, (float) -tip.z / scale);
        addScaled(start, direction, -8.0F / scale);

        Hit hit = search(model, start, direction, scale);
        if (hit != null && hit.shift != null) {
            // It flies past the body: move it sideways to the closest part, and see what it hits first on that line.
            start.add(hit.shift);
            hit = search(model, start, direction, scale);
        }
        if (hit == null) {
            return null;
        }

        float depth = (spear.isWhole() ? hit.thickness * scale + StuckSpear.OUT_AT_THE_BACK : Math.max(MIN_DEPTH, Math.min(StuckSpear.MAX_DEPTH, hit.thickness * DEPTH_SHARE * scale))) / scale;
        Vector3f origin = start.copy();
        addScaled(origin, direction, hit.distance + depth - StuckSpear.RENDER_SCALE * StuckSpear.MODEL_TIP_Y / scale);

        Matrix4f toBone = hit.boneMatrix.copy();
        toBone.invert();
        Quaternion rotation = hit.boneRotation.copy();
        rotation.conj();
        rotation.mul(Vector3f.YP.rotationDegrees(180.0F));
        rotation.mul(spear.modelRotation());
        return new SpearAnchor(hit.bone, transform(toBone, origin, 1.0F), rotation, transform(toBone, direction, 0.0F));
    }

    @Nullable
    private static Hit search(GeoModel model, Vector3f start, Vector3f direction, float scale) {
        Search search = new Search(start, direction, SOLID_THICKNESS / scale);
        for (GeoBone bone : model.topLevelBones) {
            search.visit(bone, new PoseStack(), Quaternion.ONE.copy());
        }
        return search.result();
    }

    /** Moves {@code poseStack} from the model's space to the space of {@code bone}, in the model's current pose. */
    static void moveToBone(PoseStack poseStack, GeoBone bone) {
        if (bone.parent != null) {
            moveToBone(poseStack, bone.parent);
        }
        RenderUtils.prepMatrixForBone(poseStack, bone);
    }

    /** The point {@code distance} blocks back from the tip, in the entity's body frame. */
    Vec3 pointFromTip(GeoBone bone, float distance, float scale) {
        PoseStack poseStack = new PoseStack();
        moveToBone(poseStack, bone);
        Vector3f point = this.origin.copy();
        addScaled(point, this.direction, (StuckSpear.RENDER_SCALE * StuckSpear.MODEL_TIP_Y - distance) / scale);
        Vector3f inModel = transform(poseStack.last().pose(), point, 1.0F);
        return new Vec3(-inModel.x() * scale, inModel.y() * scale + GECKOLIB_OFFSET_Y, -inModel.z() * scale);
    }

    private static void addScaled(Vector3f vector, Vector3f other, float factor) {
        vector.set(vector.x() + other.x() * factor, vector.y() + other.y() * factor, vector.z() + other.z() * factor);
    }

    /** Transforms a point ({@code w} = 1) or a direction ({@code w} = 0). */
    private static Vector3f transform(Matrix4f matrix, Vector3f vector, float w) {
        Vector4f result = new Vector4f(vector.x(), vector.y(), vector.z(), w);
        result.transform(matrix);
        return new Vector3f(result.x(), result.y(), result.z());
    }

    /**
     * @param distance  how far along the flight line the part is entered
     * @param thickness how long the line stays inside the part
     * @param shift     how far the flight line has to move sideways to hit the part, or null if it already does
     */
    private record Hit(String bone, Matrix4f boneMatrix, Quaternion boneRotation, float distance, float thickness, @Nullable Vector3f shift) {
    }

    /** Looks for the first solid part on the spear's flight line, or else the part it passes closest to. */
    private static final class Search {
        private final Vector3f start;
        private final Vector3f direction;
        private final float solidThickness;
        private Hit firstSolid;
        private Hit firstThin;
        private Hit closest;
        private float closestShift = Float.MAX_VALUE;

        private Search(Vector3f start, Vector3f direction, float solidThickness) {
            this.start = start;
            this.direction = direction;
            this.solidThickness = solidThickness;
        }

        @Nullable
        private Hit result() {
            return this.firstSolid != null ? this.firstSolid : this.firstThin != null ? this.firstThin : this.closest;
        }

        private void visit(GeoBone bone, PoseStack poseStack, Quaternion rotation) {
            if (bone.isHidden() || HELD_BONES.contains(bone.name)) {
                return;
            }
            poseStack.pushPose();
            RenderUtils.prepMatrixForBone(poseStack, bone);
            Quaternion boneRotation = rotation.copy();
            boneRotation.mul(Vector3f.ZP.rotation(bone.getRotationZ()));
            boneRotation.mul(Vector3f.YP.rotation(bone.getRotationY()));
            boneRotation.mul(Vector3f.XP.rotation(bone.getRotationX()));
            Matrix4f boneMatrix = poseStack.last().pose().copy();
            for (GeoCube cube : bone.childCubes) {
                this.test(cube, bone.name, boneMatrix, boneRotation, poseStack);
            }
            for (GeoBone child : bone.childBones) {
                this.visit(child, poseStack, boneRotation);
            }
            poseStack.popPose();
        }

        private void test(GeoCube cube, String bone, Matrix4f boneMatrix, Quaternion boneRotation, PoseStack poseStack) {
            float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
            float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            for (GeoQuad quad : cube.quads) {
                if (quad == null) {
                    continue;
                }
                for (GeoVertex vertex : quad.vertices) {
                    float[] position = {vertex.position.x(), vertex.position.y(), vertex.position.z()};
                    for (int i = 0; i < 3; i++) {
                        min[i] = Math.min(min[i], position[i]);
                        max[i] = Math.max(max[i], position[i]);
                    }
                }
            }
            if (min[0] > max[0]) {
                return;
            }

            poseStack.pushPose();
            RenderUtils.translateToPivotPoint(poseStack, cube);
            RenderUtils.rotateMatrixAroundCube(poseStack, cube);
            RenderUtils.translateAwayFromPivotPoint(poseStack, cube);
            Matrix4f cubeMatrix = poseStack.last().pose().copy();
            poseStack.popPose();
            Matrix4f toCube = cubeMatrix.copy();
            toCube.invert();
            Vector3f localStart = transform(toCube, this.start, 1.0F);
            Vector3f localDirection = transform(toCube, this.direction, 0.0F);

            boolean solid = Math.min(max[0] - min[0], Math.min(max[1] - min[1], max[2] - min[2])) >= this.solidThickness;
            float[] span = clip(localStart, localDirection, min, max);
            if (span != null) {
                Hit hit = new Hit(bone, boneMatrix, boneRotation, span[0], span[1] - span[0], null);
                if (solid && (this.firstSolid == null || hit.distance < this.firstSolid.distance)) {
                    this.firstSolid = hit;
                } else if (!solid && (this.firstThin == null || hit.distance < this.firstThin.distance)) {
                    this.firstThin = hit;
                }
                return;
            }
            if (!solid || this.firstSolid != null) {
                return;
            }

            // A miss: how far would the line have to move sideways to go through the middle of this part?
            Vector3f center = transform(cubeMatrix, new Vector3f((min[0] + max[0]) / 2.0F, (min[1] + max[1]) / 2.0F, (min[2] + max[2]) / 2.0F), 1.0F);
            Vector3f shift = center.copy();
            shift.sub(this.start);
            addScaled(shift, this.direction, -shift.dot(this.direction));
            float length = (float) Math.sqrt(shift.dot(shift));
            if (length < this.closestShift) {
                Vector3f moved = this.start.copy();
                moved.add(shift);
                float[] movedSpan = clip(transform(toCube, moved, 1.0F), localDirection, min, max);
                if (movedSpan != null) {
                    this.closestShift = length;
                    this.closest = new Hit(bone, boneMatrix, boneRotation, movedSpan[0], movedSpan[1] - movedSpan[0], shift);
                }
            }
        }

        /** Where a line enters and leaves a box, or null if it misses. */
        @Nullable
        private static float[] clip(Vector3f start, Vector3f direction, float[] min, float[] max) {
            float[] from = {start.x(), start.y(), start.z()};
            float[] along = {direction.x(), direction.y(), direction.z()};
            float enter = 0.0F;
            float leave = Float.MAX_VALUE;
            for (int i = 0; i < 3; i++) {
                if (Math.abs(along[i]) < 1.0E-6F) {
                    if (from[i] < min[i] || from[i] > max[i]) {
                        return null;
                    }
                    continue;
                }
                float a = (min[i] - from[i]) / along[i];
                float b = (max[i] - from[i]) / along[i];
                enter = Math.max(enter, Math.min(a, b));
                leave = Math.min(leave, Math.max(a, b));
            }
            return enter < leave ? new float[]{enter, leave} : null;
        }
    }
}
