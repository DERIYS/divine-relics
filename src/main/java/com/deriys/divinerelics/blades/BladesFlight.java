package com.deriys.divinerelics.blades;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** How the Blades of Chaos move the player who uses them. As always in Minecraft, only the player's own client does that. */
public final class BladesFlight {
    /** How far in front of a heavy target the player lands. */
    private static final double LANDS_BEFORE = 1.38D;
    /** With somebody this close in front there is no step ahead with a cut. */
    private static final double CLOSE = 1.15D;
    private static final double FASTEST = 2.5D;

    private BladesFlight() {
    }

    /** Before the player moves in this tick. */
    public static void moveOwn(Player player, @Nullable BladesFight.Act act) {
        if (act == null || player.isPassenger()) {
            return;
        }
        if (act.kind == BladesFight.Kind.FLY) {
            fly(player, act);
        } else if (act.kind == BladesFight.Kind.CUTS) {
            step(player, act);
        }
    }

    /** The chain pulls the player to the target in one low hop. Whoever lets go flies on with the speed they have. */
    private static void fly(Player player, BladesFight.Act act) {
        Motion motion = act.motion();
        double lifts = Moves.FLY_LIFTS_OFF;
        double far = motion.ahead(Timing.secondCuts(true, act.far()) + 1.0D);
        double part = Mth.clamp((motion.ahead(act.time()) - lifts) / Math.max(0.1D, far - lifts), 0.0D, 1.0D);
        Entity target = player.level.getEntity(act.target());
        if (act.letGo() > 0 || act.place() == null || target == null || !target.isAlive() || part <= 0.0D || act.time() > Timing.secondCuts(true, act.far()) + 1.0D) {
            return;
        }
        Vec3 way = target.position().subtract(act.place()).multiply(1.0D, 0.0D, 1.0D);
        double length = Math.max(0.0D, way.length() - LANDS_BEFORE - target.getBbWidth() / 2.0D);
        double rise = target.getY() - act.place().y;
        Vec3 wanted = act.place().add(way.normalize().scale(length * part)).add(0.0D, rise * part + motion.up(act.time()), 0.0D);
        double ground = GroundSurface.nearest(player.level, wanted.x, wanted.z, player.getY(), 2, 1);
        if (!Double.isInfinite(ground) && ground > wanted.y) { // over a step in the ground
            wanted = new Vec3(wanted.x, ground + 0.05D, wanted.z);
        }
        Vec3 movement = wanted.subtract(player.position());
        player.setDeltaMovement(movement.length() > FASTEST ? movement.normalize().scale(FASTEST) : movement);
        player.hasImpulse = true;
        player.resetFallDistance();
    }

    /** Every cut takes the player a little ahead, but not off an edge and not into somebody. */
    private static void step(Player player, BladesFight.Act act) {
        Motion motion = act.motion();
        double way = motion.ahead(act.time()) - motion.ahead(act.before());
        if (way > 0.0D && !player.isShiftKeyDown() && player.zza >= 0.0F) {
            step(player, player.getYRot(), way);
        }
    }

    /** A step ahead, or back if it is less than 0, but not off an edge and not into somebody. */
    public static void step(Player player, float yaw, double step) {
        double way = Math.abs(step);
        if (way < 1.0E-4D || !player.isOnGround()) {
            return;
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0F, yaw).scale(Math.signum(step));
        AABB next = player.getBoundingBox().move(ahead.scale(way + 0.3D));
        if (player.level.noCollision(player, next.move(0.0D, -player.maxUpStep, 0.0D))) {
            return;
        }
        for (Entity entity : player.level.getEntities(player, player.getBoundingBox().inflate(CLOSE + 1.0D), other -> other instanceof LivingEntity && other.isAlive())) {
            Vec3 to = entity.position().subtract(player.position()).multiply(1.0D, 0.0D, 1.0D);
            if (to.dot(ahead) > 0.0D && to.length() < CLOSE + entity.getBbWidth() / 2.0D) {
                return;
            }
        }
        player.move(MoverType.SELF, ahead.scale(way));
    }
}
