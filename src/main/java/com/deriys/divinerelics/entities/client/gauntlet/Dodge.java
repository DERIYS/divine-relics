package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/** Somebody has slipped out of the way of a blow. It hits the picture of them that has stayed behind. */
@OnlyIn(Dist.CLIENT)
final class Dodge {
    static final double LASTS = 26.0D;
    /** How far the light on the ground reaches. */
    static final double LIGHTS = 1.2D;

    private final double time;
    private final Vec3 from;
    private final Vec3 to;
    private final Vec3 blow;
    private final float[] ground;
    /** What stays behind, or {@code null} if nobody has seen them in that moment, for example because they are looking through their own eyes. */
    @Nullable
    private Figure figure;

    Dodge(ClientLevel level, double time, Vec3 from, Vec3 to, Vec3 blow, @Nullable Figure figure) {
        this.time = time;
        this.from = from;
        this.to = to;
        this.blow = blow;
        this.figure = figure;
        this.ground = FireWheelEffects.heights(level, from, LIGHTS);
    }

    double time() {
        return this.time;
    }

    Vec3 from() {
        return this.from;
    }

    Vec3 to() {
        return this.to;
    }

    /** Where the blow goes. */
    Vec3 blow() {
        return this.blow;
    }

    float[] ground() {
        return this.ground;
    }

    /** Always the same for this one, and another one for the next. */
    double seed() {
        return Math.abs(this.time * 7.0D) % 900.0D;
    }

    boolean isOver(double now) {
        return now - this.time > LASTS;
    }

    @Nullable
    Figure figure() {
        return this.figure;
    }

    void stays(Figure figure) {
        this.figure = figure;
    }
}
