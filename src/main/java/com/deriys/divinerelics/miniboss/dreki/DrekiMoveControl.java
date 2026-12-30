package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.blades.Turn;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * Moves a body of eight blocks. It turns slowly for its size, or its head and its tail would sweep over the ground, and it only goes where it is heading: the farther it
 * still has to turn, the slower it gets.
 */
final class DrekiMoveControl extends MoveControl {
    /** Degrees a tick. */
    static final float TURNS = 6.5F;
    /** So many degrees off its way it still goes at full speed, and from there on it only turns. */
    private static final float STRAIGHT = 25.0F;
    private static final float ASIDE = 75.0F;

    /** How high the next place on its way lies, or how high its enemy is when it does not go anywhere. */
    private double height = Double.NaN;

    DrekiMoveControl(Dreki dreki) {
        super(dreki);
    }

    /** The height it wants to dive to after its enemy. On its way it has to pass every place at the right height, or it would swim round that place for ever. */
    double divesTo(LivingEntity target) {
        return Double.isNaN(this.height) ? target.getY() : this.height;
    }

    @Override
    public void tick() {
        this.height = this.operation == Operation.MOVE_TO ? this.wantedY : Double.NaN;
        if (this.operation != Operation.MOVE_TO) {
            super.tick();
            return;
        }
        this.operation = Operation.WAIT;
        double x = this.wantedX - this.mob.getX();
        double z = this.wantedZ - this.mob.getZ();
        if (x * x + z * z < 1.0E-4D) {
            this.mob.setZza(0.0F);
            return;
        }
        float yaw = Turn.minecraftYaw(x, z);
        float off = Mth.abs(Mth.wrapDegrees(yaw - this.mob.getYRot()));
        this.mob.setYRot(Mth.approachDegrees(this.mob.getYRot(), yaw, TURNS));
        double part = Mth.clamp((ASIDE - off) / (ASIDE - STRAIGHT), 0.0F, 1.0F);
        // A mob gets as fast as the square of this number.
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * Math.sqrt(part)));
    }
}
