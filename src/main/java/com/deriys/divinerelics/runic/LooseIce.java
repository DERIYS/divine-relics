package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A piece of ice that lies on a block. If that is broken, it falls onto the next one below. The server and every client work that out for themselves. */
public final class LooseIce {
    private static final double GRAVITY = 0.08D;
    private static final double FASTEST = 2.0D;
    private static final double ROUNDING = 1.0E-3D;
    /** It does not come back from a hole deeper than that. */
    private static final double DEEPEST = 48.0D;

    private final Vec3 start;
    private double height;
    private double before;
    private double speed;

    /** @param start where it lies, right on the ground */
    public LooseIce(Vec3 start) {
        this.start = start;
        this.height = start.y;
        this.before = start.y;
    }

    public Vec3 place() {
        return new Vec3(this.start.x, this.height, this.start.z);
    }

    /** The same between two ticks. */
    public Vec3 place(float partialTick) {
        return new Vec3(this.start.x, Mth.lerp(partialTick, this.before, this.height), this.start.z);
    }

    /** It has fallen out of reach. */
    public boolean isGone() {
        return this.start.y - this.height > DEEPEST;
    }

    /** @return whether it has just landed on another block */
    public boolean tick(Level level) {
        this.before = this.height;
        if (this.isGone()) {
            return false;
        }
        double falls = Math.min(FASTEST, this.speed + GRAVITY);
        double ground = GroundSurface.at(level, this.start.x, this.start.z, this.height, 0.0D, Mth.ceil(falls));
        if (ground == GroundSurface.WALL || ground > this.height - ROUNDING) { // or somebody has built something into it
            this.speed = 0.0D;
            return false;
        }
        if (ground >= this.height - falls) {
            this.height = ground;
            this.speed = 0.0D;
            return true;
        }
        this.height -= falls;
        this.speed = falls;
        return false;
    }
}
