package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Turns places of a gateway, in units, into places on the screen: x to the left of somebody in front of it, y up, z to the back. */
@OnlyIn(Dist.CLIENT)
final class GatewayPlace {
    private static final double UNIT = 1.0D / 16.0D;
    private static final Vec3 MIDDLE = new Vec3(0.5D, 0.0D, 0.5D);

    final Matrix4f pose;
    private final Vec3 left;
    private final Vec3 back;
    private final Vec3 screenLeft;
    private final Vec3 screenUp;

    GatewayPlace(MysticGatewayEntity gateway, PoseStack poseStack) {
        Direction facing = gateway.getFacing();
        this.pose = poseStack.last().pose();
        this.left = Vec3.atLowerCornerOf(facing.getClockWise().getNormal()).scale(UNIT);
        this.back = Vec3.atLowerCornerOf(facing.getOpposite().getNormal()).scale(UNIT);
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        this.screenLeft = vec(camera.getLeftVector()).scale(UNIT);
        this.screenUp = vec(camera.getUpVector()).scale(UNIT);
    }

    private static Vec3 vec(Vector3f vector) {
        return new Vec3(vector.x(), vector.y(), vector.z());
    }

    Vec3 at(double x, double y, double z) {
        return MIDDLE.add(this.left.scale(x)).add(this.back.scale(z)).add(0.0D, y * UNIT, 0.0D);
    }

    /** A little square that always looks at whoever sees it. */
    void speck(VertexConsumer buffer, double x, double y, double z, double half, int color) {
        Vec3 middle = this.at(x, y, z);
        Vec3 a = this.screenLeft.scale(half);
        Vec3 b = this.screenUp.scale(half);
        UnshadedRenderType.corner(buffer, this.pose, middle.add(a).add(b), color, 1.0D);
        UnshadedRenderType.corner(buffer, this.pose, middle.add(a).subtract(b), color, 1.0D);
        UnshadedRenderType.corner(buffer, this.pose, middle.subtract(a).subtract(b), color, 1.0D);
        UnshadedRenderType.corner(buffer, this.pose, middle.subtract(a).add(b), color, 1.0D);
    }
}
