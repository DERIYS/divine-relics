package com.deriys.divinerelics.entities.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The wind of a bursting Draupnir Spear: a piece of a whirl that turns the same way round as the spear. */
@OnlyIn(Dist.CLIENT)
class SpearGustParticle extends WindLineParticle {
    /**
     * How a piece of the whirl moves; radius and height are in blocks, angles in radians.
     *
     * @param lag  how much closer to the middle its back end is than its front end, as a share of the radius
     * @param turn how far it goes round in its life
     * @param arc  how much of the circle it covers
     */
    record Course(double fromRadius, double toRadius, double lag, double fromHeight, double toHeight, double turn, double arc, double ticks, double halfWidth) {
    }

    private final Vec3 middle;
    private final Vec3 side;
    private final Vec3 axis;
    private final Vec3 out;
    private final Course course;
    private final double angle;

    /** @param axis the whirl turns around it */
    SpearGustParticle(ClientLevel level, Vec3 middle, Vec3 axis, Course course, double angle, double delay) {
        super(level, middle, delay, course.ticks, course.halfWidth, 0.85F);
        this.middle = middle;
        this.axis = axis;
        this.side = SpearBlast.across(axis);
        this.out = this.side.cross(axis);
        this.course = course;
        this.angle = angle;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return SpearBlast.litUp(super.getLightColor(partialTick), 14);
    }

    @Override
    Vec3 point(double share, double part, double ticks) {
        double gone = SpearBlast.slowingDown(part, 2.2D);
        // The front end is further out and higher than the back end: the piece unwinds.
        double radius = Mth.lerp(gone, this.course.fromRadius, this.course.toRadius) * (1.0D - this.course.lag * (1.0D - share));
        double angle = this.angle + this.course.turn * gone + this.course.arc * (1.0D - 0.5D * part) * share;
        double up = Mth.lerp(gone, this.course.fromHeight, this.course.toHeight) * (0.82D + 0.18D * share);
        return this.middle.add(this.side.scale(radius * Math.cos(angle))).add(this.out.scale(-radius * Math.sin(angle))).add(this.axis.scale(up));
    }
}
