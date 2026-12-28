package com.deriys.divinerelics.entities.client;

import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** A number that is drawn between its values in the last tick and in this one. */
@OnlyIn(Dist.CLIENT)
public final class Gradual {
    private float now;
    private float before;

    public void approach(float target, float part) {
        this.set(this.now + (target - this.now) * part);
    }

    public void set(float value) {
        this.before = this.now;
        this.now = value;
    }

    public float now() {
        return this.now;
    }

    public float at(float partialTick) {
        return Mth.lerp(partialTick, this.before, this.now);
    }
}
