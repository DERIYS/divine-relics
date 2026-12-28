package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.items.GuardianShield;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.DoubleSupplier;

/** When somebody falls head first behind the Guardian Shield, and where to. It only looks: the fall itself is Minecraft's. */
@OnlyIn(Dist.CLIENT)
final class ShieldFall {
    /** Nobody is hurt by a fall that is not deeper than this, so nobody turns over for it. In blocks. */
    static final double HARMLESS = 3.0D;
    /** Nor if the ground is so close that there is no time for it, in ticks. */
    static final double TOO_LATE = 3.0D;
    /** Slower than this nobody falls, in blocks per tick. */
    private static final double SLOWEST = 0.05D;
    /** However fast they move on ahead, the way goes down by at least 40 degrees, as in a dive with Mjölnir. */
    private static final double FLATTEST = 1.19D;

    private double fallen;
    private boolean falls;

    boolean isFalling() {
        return this.falls;
    }

    boolean tick(Player player) {
        double down = player.yo - player.getY();
        // Others are still on their way down here when the server says that they have landed.
        boolean landed = player.isOnGround() && (player.isLocalPlayer() || !this.falls);
        boolean inAir = down > SLOWEST && !landed && !player.isInWater() && !player.isInLava() && !player.isPassenger() && !player.isFallFlying()
                && !player.onClimbable() && !player.getAbilities().flying;
        return this.follow(inAir, GuardianShield.isHeldAgainstTheGround(player) && !isLedByHammer(player), down, () -> room(player, down));
    }

    /**
     * @param aims whether the shield is held towards the ground
     * @param down how fast the player falls, in blocks per tick
     * @param room how far it still is to the ground; only asked for if it matters
     */
    boolean follow(boolean inAir, boolean aims, double down, DoubleSupplier room) {
        this.fallen = inAir ? this.fallen + down : 0.0D;
        this.falls = inAir && aims && (this.falls || isWorthIt(this.fallen, down, room.getAsDouble()));
        return this.falls;
    }

    /**
     * @param fallen how deep the player has fallen already
     * @param down   how fast they fall, in blocks per tick
     * @param room   how far it still is to the ground
     */
    static boolean isWorthIt(double fallen, double down, double room) {
        return fallen + room > HARMLESS && room > down * TOO_LATE;
    }

    /** How far it is to the ground, but not farther than it matters. */
    private static double room(Player player, double down) {
        Vec3 feet = player.position();
        HitResult ground = player.level.clip(new ClipContext(feet, feet.subtract(0.0D, HARMLESS + down * TOO_LATE + 0.1D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        return feet.y - ground.getLocation().y;
    }

    /** Mjölnir has its own way to go down head first. */
    private static boolean isLedByHammer(Player player) {
        HammerFlight flight = HammerFlight.of(player);
        return flight != null && flight.kind() != HammerFlight.Kind.SAIL;
    }

    /** Down, and ahead as far as the player moves to where they look. Going aside or backwards does not turn the body. */
    static Vec3 heading(Player player) {
        return heading(new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo), player.getYRot());
    }

    static Vec3 heading(Vec3 moved, float yaw) {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, yaw);
        double far = Math.min(Math.max(0.0D, moved.dot(ahead)), -moved.y * FLATTEST);
        return ahead.scale(far).add(0.0D, moved.y, 0.0D).normalize();
    }
}
