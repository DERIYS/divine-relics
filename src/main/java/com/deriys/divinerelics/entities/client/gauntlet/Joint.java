package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Turn;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Where a part of a player's model is and how it is turned, so that light can be fixed to it.
 *
 * @param place around which it turns
 * @param x     one pixel of the skin along the part's own x, as y and z
 */
@OnlyIn(Dist.CLIENT)
record Joint(Vec3 place, Vec3 x, Vec3 y, Vec3 z) {
    private static final double PIXEL = 1.0D / 16.0D;
    /** On an arm, in pixels: the middle of the fist, and the stone on the back of the hand. */
    private static final double FIST = 9.0D;
    private static final double STONE = 8.5D;
    private static final double STONE_ABOVE = 3.2D;

    interface Space {
        Vec3 place(float x, float y, float z);
    }

    /** @param space where the things are that are drawn with this pose */
    static Joint of(PoseStack poseStack, Space space) {
        Matrix4f pose = poseStack.last().pose();
        Vec3 place = at(pose, space, 0.0F, 0.0F, 0.0F);
        return new Joint(place, at(pose, space, (float) PIXEL, 0.0F, 0.0F).subtract(place), at(pose, space, 0.0F, (float) PIXEL, 0.0F).subtract(place), at(pose, space, 0.0F, 0.0F, (float) PIXEL).subtract(place));
    }

    private static Vec3 at(Matrix4f pose, Space space, float x, float y, float z) {
        Vector4f place = new Vector4f(x, y, z, 1.0F);
        place.transform(pose);
        return space.place(place.x(), place.y(), place.z());
    }

    /** In pixels of the skin. */
    Vec3 at(double x, double y, double z) {
        return this.place.add(this.x.scale(x)).add(this.y.scale(y)).add(this.z.scale(z));
    }

    /** The middle of an arm at the shoulder is a little beside its joint. */
    static double middle(boolean left, boolean slim) {
        return (left ? 1.0D : -1.0D) * (slim ? 0.5D : 1.0D);
    }

    Vec3 shoulder(boolean left, boolean slim) {
        return this.at(middle(left, slim), 0.0D, 0.0D);
    }

    Vec3 fist(boolean left, boolean slim) {
        return this.at(middle(left, slim), FIST, 0.0D);
    }

    Vec3 stone(boolean left, boolean slim) {
        return this.at(middle(left, slim) + (left ? STONE_ABOVE : -STONE_ABOVE), STONE, 0.0D);
    }

    Turn turn() {
        Vec3 a = this.x.normalize();
        Vec3 b = this.y.normalize();
        Vec3 c = this.z.normalize();
        return new Turn(a.x, b.x, c.x, a.y, b.y, c.y, a.z, b.z, c.z);
    }

    Joint towards(Joint other, double share) {
        return new Joint(this.place.lerp(other.place, share), this.x.lerp(other.x, share), this.y.lerp(other.y, share), this.z.lerp(other.z, share));
    }
}
