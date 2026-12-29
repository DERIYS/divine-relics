package com.deriys.divinerelics.entities.client.thor;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.thor.DefeatStance;
import com.deriys.divinerelics.thor.ThorDefeat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * What his movement cannot know, on top of it: where whoever has beaten him stands, so that waist, head and the pointing arm turn there; the small steps with which he turns; and in
 * which pose he was struck, so that the foot he stands on does not slide while that pose fades out.
 */
@OnlyIn(Dist.CLIENT)
public final class DefeatPose {
    /** The size he is drawn in. */
    private static final double SCALE = 0.7D;
    /** From hip to knee and from knee to ankle, in blocks. */
    private static final double SHANK = 12.5D / 16.0D * SCALE;
    /** Farther than this his waist does not turn, in degrees. */
    private static final double WAIST = 32.0D;
    /** The soles of his feet, in blocks of the model at rest. */
    private static final Vec3 LEFT_SOLE = new Vec3(-6.5D / 16.0D, 0.0D, -2.5D / 16.0D);
    private static final Vec3 RIGHT_SOLE = new Vec3(6.5D / 16.0D, 0.0D, -2.5D / 16.0D);

    /** Where his feet were while the old pose fades out. */
    static final class Footing {
        @Nullable
        private Vec3 left;
        @Nullable
        private Vec3 right;
    }

    private DefeatPose() {
    }

    public static void bend(GeoModel model, ThorEntity thor, float partialTick) {
        ThorDefeat defeat = thor.defeat();
        DefeatShow show = DefeatShow.of(thor);
        if (show != null) {
            stand(model, defeat, show.footing, partialTick);
        }
        double seconds = defeat.seconds(partialTick);
        if (defeat.wayAt(partialTick) != ThorDefeat.Way.FALLING) {
            look(model, defeat.stance(), seconds, partialTick);
        }
    }

    // ---------------------------------------------------------------- waist, head and arm

    static void look(GeoModel model, DefeatStance stance, double seconds, float partialTick) {
        lift(model, "left_leg", "down2", "feet", stance.lift(true, seconds));
        lift(model, "right_leg", "down3", "feet2", stance.lift(false, seconds));
        double aim = stance.aim(partialTick);
        double pitch = stance.pitch(partialTick);
        if (Math.abs(aim) < 0.01D && Math.abs(pitch) < 0.01D) {
            return;
        }
        // While he points, his waist takes his arm along. When he looks back over his shoulder it is turned as far as it goes already.
        double points = Curves.smooth((seconds - 6.1D) / 0.4D) * Curves.smooth((8.6D - seconds) / 0.4D);
        double share = seconds > 9.0D ? aim < 0.0D ? 0.4D : 0.1D : 0.55D + 0.3D * points;
        double waist = Mth.clamp(aim * share, -WAIST, WAIST);
        double rest = aim - waist;
        double gaze = stance.gaze(seconds, partialTick);
        turn(model, "upper", Turn.y(-waist));
        turn(model, "right_arm", up(pitch * points, gaze));
        turn(model, "neck", Turn.y(-0.4D * rest).times(up(0.3D * pitch, gaze)));
        turn(model, "head", Turn.y(-0.6D * rest).times(up(0.7D * pitch, gaze)));
    }

    /** Lifts what looks so many degrees to the right of straight ahead. */
    private static Turn up(double degrees, double right) {
        return Turn.y(-right).times(Turn.x(-degrees)).times(Turn.y(right));
    }

    /** One foot leaves the ground, and stays level. */
    private static void lift(GeoModel model, String thigh, String shin, String foot, double high) {
        if (high > 0.0D) {
            double bent = Math.acos(1.0D - high / (2.0D * SHANK)) * Mth.RAD_TO_DEG;
            turn(model, thigh, Turn.x(-bent));
            turn(model, shin, Turn.x(2.0D * bent));
            turn(model, foot, Turn.x(-bent));
        }
    }

    /** Turns a bone, and everything on it, around its own joint. @param turn seen from somebody who looks ahead with his body, see {@link Turn} */
    private static void turn(GeoModel model, String name, Turn turn) {
        GeoBone bone = model.getBone(name).orElse(null);
        if (bone == null) {
            return;
        }
        Turn parent = bone.parent == null ? Turn.NONE : turned(bone.parent);
        // The model looks along -z. So does somebody who has turned half around, and for him that is ahead.
        Turn inModel = Turn.y(180.0D).times(turn).times(Turn.y(180.0D));
        Turn own = parent.reversed().times(inModel).times(parent).times(own(bone));
        bone.setRotationX((float) Mth.atan2(own.h(), own.i()));
        bone.setRotationY((float) Math.asin(Mth.clamp(-own.g(), -1.0D, 1.0D)));
        bone.setRotationZ((float) Mth.atan2(own.d(), own.a()));
    }

    private static Turn own(GeoBone bone) {
        return Turn.z(bone.getRotationZ() * Mth.RAD_TO_DEG).times(Turn.y(bone.getRotationY() * Mth.RAD_TO_DEG)).times(Turn.x(bone.getRotationX() * Mth.RAD_TO_DEG));
    }

    private static Turn turned(GeoBone bone) {
        return bone.parent == null ? own(bone) : turned(bone.parent).times(own(bone));
    }

    // ---------------------------------------------------------------- his feet

    /** While the old pose fades out his feet would slide. So he is moved over the one he stands on, see {@link DefeatStance#stand}. */
    static void stand(GeoModel model, ThorDefeat defeat, Footing footing, float partialTick) {
        GeoBone root = model.getBone("thor").orElse(null);
        GeoBone leftFoot = model.getBone("feet").orElse(null);
        GeoBone rightFoot = model.getBone("feet2").orElse(null);
        if (root == null || leftFoot == null || rightFoot == null) {
            return;
        }
        double seconds = defeat.seconds(partialTick);
        ThorDefeat.Way way = defeat.wayAt(partialTick);
        double lasts = way == ThorDefeat.Way.LANDED ? 1.36D : way == ThorDefeat.Way.KNEELING ? 0.2D : 0.5D;
        boolean isOnGround = way != ThorDefeat.Way.FALLING;
        float yaw = defeat.stance().yaw(partialTick);
        Vec3 place = defeat.stance().shift(partialTick);
        Vec3 slid = Vec3.ZERO;
        double deep = 0.0D;
        if (isOnGround && seconds >= 0.0D && seconds <= lasts) {
            Vec3 left = place(leftFoot, LEFT_SOLE, yaw).add(place);
            Vec3 right = place(rightFoot, RIGHT_SOLE, yaw).add(place);
            if (footing.left != null && footing.right != null) {
                boolean standsOnLeft = right.y > left.y + 1.0D / 16.0D && right.y - place.y > 1.0D / 16.0D;
                slid = (standsOnLeft ? footing.left.subtract(left) : footing.right.subtract(right)).multiply(1.0D, 0.0D, 1.0D);
                left = left.add(slid);
                right = right.add(slid);
                defeat.stance().stand(slid, seconds);
            }
            footing.left = left;
            footing.right = right;
            // And no foot sinks into the ground.
            deep = Math.max(0.0D, place.y - Math.min(left.y, right.y)) * Curves.smooth(seconds / 0.2D);
        }
        // The place where he is drawn in this picture was set before his pose was known. Back from the world into the model, which has its own idea of left and right.
        Vec3 moved = slid.yRot((yaw - 180.0F) * Mth.DEG_TO_RAD).scale(16.0D / SCALE);
        root.setPositionX(root.getPositionX() - (float) moved.x);
        root.setPositionY(root.getPositionY() + (float) (deep * 16.0D / SCALE));
        root.setPositionZ(root.getPositionZ() + (float) moved.z);
    }

    /** Where a place of the model is, from his feet, in blocks of the world. */
    static Vec3 place(GeoBone last, Vec3 inModel, float yaw) {
        PoseStack pose = new PoseStack();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - yaw));
        pose.scale((float) SCALE, (float) SCALE, (float) SCALE);
        List<GeoBone> bones = new ArrayList<>();
        for (GeoBone bone = last; bone != null; bone = bone.parent) {
            bones.add(0, bone);
        }
        bones.forEach(bone -> RenderUtils.prepMatrixForBone(pose, bone));
        Vector4f place = new Vector4f((float) inModel.x, (float) inModel.y, (float) inModel.z, 1.0F);
        place.transform(pose.last().pose());
        return new Vec3(place.x(), place.y(), place.z());
    }
}
