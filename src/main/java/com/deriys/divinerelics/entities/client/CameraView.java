package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.blades.Curves;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/** From where everything is looked at in one frame. */
@OnlyIn(Dist.CLIENT)
public final class CameraView {
    public final PoseStack poseStack;
    public final Matrix4f pose;
    public final Camera camera;
    public final Vec3 eye;
    public final Vec3 left;
    public final Vec3 up;
    public final Vec3 ahead;
    public final double now;
    public final boolean firstPerson;

    public CameraView(PoseStack poseStack, Camera camera, double now) {
        this.poseStack = poseStack;
        this.pose = poseStack.last().pose();
        this.camera = camera;
        this.eye = camera.getPosition();
        this.left = new Vec3(camera.getLeftVector());
        this.up = new Vec3(camera.getUpVector());
        this.ahead = new Vec3(camera.getLookVector());
        this.now = now;
        this.firstPerson = !camera.isDetached();
    }

    /** Whether one looks through the eyes of this one. */
    public boolean isThrough(@Nullable Entity entity) {
        return this.firstPerson && entity != null && this.camera.getEntity() == entity;
    }

    /** Near things in front of the own eyes are drawn smaller: 0 right there, 1 a little farther away. */
    public double near(Vec3 fromEye, double from, double over) {
        return this.firstPerson ? Curves.smooth((fromEye.length() - from) / over) : 1.0D;
    }
}
