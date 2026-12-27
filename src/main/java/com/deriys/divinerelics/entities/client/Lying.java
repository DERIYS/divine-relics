package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.blades.Turn;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How Minecraft lays a player down who swims, crawls or glides. Our light, trails and flying weapons do not go through its drawing, so they need it to find the hand. Everything is
 * seen from the feet of somebody who looks along +z.
 *
 * @param offset where the feet are put before that
 */
@OnlyIn(Dist.CLIENT)
public record Lying(Turn turn, Vec3 offset) {
    private static final Lying UPRIGHT = new Lying(Turn.NONE, Vec3.ZERO);
    private static final Vec3 SWIMMERS_FEET = new Vec3(0.0D, -1.0D, -0.3D);

    public static Lying of(Player player, float partialTick) {
        if (player.isFallFlying()) {
            return gliding(player.getFallFlyingTicks() + partialTick, player.getXRot(), player.getViewVector(partialTick), player.getDeltaMovement());
        }
        float swims = player.getSwimAmount(partialTick);
        return swims > 0.0F ? swimming(swims, player.isInWater() ? player.getXRot() : 0.0F, player.isVisuallySwimming()) : UPRIGHT;
    }

    static Lying swimming(float share, float xRot, boolean isStretched) {
        return new Lying(Turn.x(share * (90.0D + xRot)), isStretched ? SWIMMERS_FEET : Vec3.ZERO);
    }

    /** Whoever glides aside is also turned to where they go. */
    static Lying gliding(double ticks, float xRot, Vec3 look, Vec3 way) {
        Turn turn = Turn.x(Mth.clamp(ticks * ticks / 100.0D, 0.0D, 1.0D) * (90.0D + xRot));
        double both = Math.sqrt(way.horizontalDistanceSqr() * look.horizontalDistanceSqr());
        if (both > 0.0D) {
            double aside = Math.acos(Mth.clamp((way.x * look.x + way.z * look.z) / both, -1.0D, 1.0D));
            turn = turn.times(Turn.y(Math.signum(way.x * look.z - way.z * look.x) * aside * Mth.RAD_TO_DEG));
        }
        return new Lying(turn, Vec3.ZERO);
    }

    public Vec3 place(Vec3 place) {
        return this.turn.apply(place.add(this.offset));
    }

    public Vec3 direction(Vec3 direction) {
        return this.turn.apply(direction);
    }
}
