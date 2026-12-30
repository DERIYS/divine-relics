package com.deriys.divinerelics.leviathan;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** How a block of ice with a creature in it moves, on the server: the blow pushes it back a little, then it stands. In the air it drops like a stone, and in water it floats. */
final class IceDrift {
    private static final double GRAVITY = 0.08D;
    /** Somebody who is hit in the air stays up there for so many ticks: that long it takes until the wings are frozen. */
    private static final int STAYS_UP = 5;
    /** So much of it is below the surface when it floats. */
    private static final double DEEP = 0.72D;
    private static final int STEPS = 3;

    private final LivingEntity frozen;
    private final Vec3 away;
    private final double slides;
    private int age;
    private double speed;
    /** Client: where the server says it is, and in how many ticks it gets there. */
    @Nullable
    private Vec3 goal;
    private int stepsLeft;

    IceDrift(LivingEntity frozen, Vec3 away) {
        this.frozen = frozen;
        this.away = away;
        this.slides = 0.30D / Math.max(0.8D, frozen.getBbWidth());
    }

    void tick() {
        this.age++;
        if (this.frozen.invulnerableTime > 0) {
            this.frozen.invulnerableTime--;
        }
        if (this.frozen.hurtTime > 0) {
            this.frozen.hurtTime--;
        }
        double sunk = this.sunk();
        if (sunk > 0.0D) {
            this.speed = (this.speed + GRAVITY * 0.5D * (Math.min(1.0D, sunk) / DEEP - 1.0D)) * 0.88D;
        } else if (this.frozen.isOnGround() || this.age > STAYS_UP) {
            this.speed = ((this.frozen.isOnGround() ? 0.0D : this.speed) - GRAVITY) * 0.98D;
        }
        double slide = this.slides * (Math.exp(-(this.age - 1) / 1.7D) - Math.exp(-this.age / 1.7D));
        boolean ghost = this.frozen.noPhysics;
        this.frozen.noPhysics = false; // in the ice a vex does not go through walls either
        this.frozen.move(MoverType.SELF, new Vec3(this.away.x * slide, this.speed, this.away.z * slide));
        this.frozen.noPhysics = ghost;
        this.frozen.resetFallDistance(); // the ice takes the fall
        this.frozen.setDeltaMovement(Vec3.ZERO);
        this.frozen.hasImpulse = false;
    }

    /** The same on a client, which only follows the server: that says where the ice is every few ticks. */
    void follow() {
        if (this.frozen.hurtTime > 0) {
            this.frozen.hurtTime--;
        }
        Vec3 said = this.frozen.getPositionCodec().decode(0L, 0L, 0L);
        if (!said.equals(this.goal)) {
            this.goal = said;
            this.stepsLeft = STEPS;
        }
        if (this.stepsLeft > 0) {
            this.frozen.setPos(this.frozen.position().lerp(this.goal, 1.0D / this.stepsLeft--));
        }
        this.frozen.setDeltaMovement(Vec3.ZERO);
    }

    /** How much of it is in water, from 0 to 1. */
    private double sunk() {
        double top = this.frozen.getY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(this.frozen.getY()); y <= this.frozen.getY() + this.frozen.getBbHeight() + 1.0D; y++) {
            FluidState fluid = this.frozen.level.getFluidState(pos.set(this.frozen.getX(), y, this.frozen.getZ()));
            if (fluid.isEmpty()) {
                break;
            }
            top = y + fluid.getHeight(this.frozen.level, pos);
        }
        return (top - this.frozen.getY()) / this.frozen.getBbHeight();
    }
}
