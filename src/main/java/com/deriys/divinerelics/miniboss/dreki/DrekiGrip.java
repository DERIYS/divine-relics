package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.init.DRTags;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

/**
 * Whoever hangs in its jaws. To the game they ride it: that way their own computer carries them along with the head, and nothing they do moves them meanwhile.
 */
public final class DrekiGrip {
    /** So far around its mouth it catches somebody. */
    private static final double CATCHES = 1.0D;
    /** Nobody larger than that fits into its jaws. */
    private static final double WIDEST = 1.0D;
    private static final double TALLEST = 2.3D;
    /** How many blocks it flings them ahead and to its right, and how high. */
    private static final double FLUNG_AHEAD = 1.8D;
    private static final double FLUNG_RIGHT = 4.8D;
    private static final double FLUNG_UP = 0.7D;
    /** At how many places between its jaws and its trunk it looks for room to let them down. */
    private static final int PLACES = 6;

    private final Dreki dreki;

    DrekiGrip(Dreki dreki) {
        this.dreki = dreki;
    }

    @Nullable
    LivingEntity victim() {
        return this.dreki.getFirstPassenger() instanceof LivingEntity victim ? victim : null;
    }

    /** Whether somebody hangs in the jaws of any of them. */
    public static boolean holds(Entity entity) {
        return entity.getVehicle() instanceof Dreki;
    }

    static boolean fits(LivingEntity target) {
        EntityDimensions size = target.getDimensions(Pose.STANDING);
        return size.width <= WIDEST && size.height <= TALLEST && !target.getType().is(DRTags.EntityTypes.TOO_HEAVY_TO_PULL);
    }

    /** The jaws snap shut. @return whether somebody is in them */
    boolean seize() {
        Vec3 mouth = this.dreki.whereIs(DrekiBody.Place.MOUTH, 1.0F);
        AABB jaws = new AABB(mouth, mouth).inflate(CATCHES);
        LivingEntity nearest = this.dreki.level.getEntitiesOfClass(LivingEntity.class, jaws, target -> target != this.dreki && target.isAlive() && !target.isSpectator()).stream()
                .min(Comparator.comparingDouble(target -> target.getBoundingBox().getCenter().distanceToSqr(mouth))).orElse(null);
        return nearest != null && this.bite(nearest, DrekiSettings.GRAB_BITE_DAMAGE.get()) && nearest.isAlive() && this.dreki.isAlive() && fits(nearest)
                && !holds(nearest) && nearest.startRiding(this.dreki, true);
    }

    /** Every tick, before the game looks whether they want to get off: sneaking gets one off a horse, but not out of its jaws. */
    void hold() {
        if (this.dreki.getFirstPassenger() instanceof Player player) {
            player.setShiftKeyDown(false);
        }
    }

    /** Hurts them, however shortly after the last time. @return whether it did */
    boolean bite(LivingEntity target, double damage) {
        target.invulnerableTime = 0;
        return BossBlow.of(this.dreki, damage).red().one(target);
    }

    void fling() {
        LivingEntity victim = this.victim();
        this.letGo();
        if (victim != null) {
            Vec3 forward = this.dreki.forward();
            Vec3 way = new Vec3(forward.x * FLUNG_AHEAD - forward.z * FLUNG_RIGHT, 0.0D, forward.z * FLUNG_AHEAD + forward.x * FLUNG_RIGHT);
            ThorShieldKnockback.hurtAndThrow(victim, way, FLUNG_UP, 1.0D, OnShield.HOLDS, () -> true);
        }
    }

    void letGo() {
        this.dreki.ejectPassengers();
    }

    /** Where the feet of whoever hangs in it are, but never in the ground. Players make themselves small, as when they swim, so that they fit between the teeth. */
    Vec3 feet(Entity victim) {
        Vec3 mouth = this.dreki.whereIs(DrekiBody.Place.MOUTH, 1.0F);
        double ground = GroundSurface.nearest(this.dreki.level, mouth.x, mouth.z, this.dreki.getY(), 2, 1);
        return new Vec3(mouth.x, Math.max(Double.isInfinite(ground) ? this.dreki.getY() : ground, mouth.y - victim.getBbHeight() / 2.0D), mouth.z);
    }

    /** Called on both sides, like everything about riding. */
    static void makeSmall(Entity victim, boolean small) {
        if (victim instanceof Player player) {
            player.setForcedPose(small ? Pose.SWIMMING : null);
        }
    }

    /** The place nearest to its jaws where somebody can stand. */
    Vec3 placeToLand(LivingEntity victim) {
        EntityDimensions size = victim.getDimensions(Pose.STANDING);
        Vec3 jaws = this.feet(victim);
        Vec3 trunk = this.dreki.position();
        for (int i = 0; i < PLACES; i++) {
            Vec3 place = jaws.lerp(trunk, (double) i / PLACES);
            for (double up = 0.0D; up <= 1.0D; up += 0.5D) {
                if (this.dreki.level.noCollision(victim, size.makeBoundingBox(place.x, place.y + up, place.z).deflate(1.0E-3D))) {
                    return place.add(0.0D, up, 0.0D);
                }
            }
        }
        return trunk;
    }

    @Mod.EventBusSubscriber(modid = DivineRelics.MODID)
    public static final class DrekiGripEvents {
        private DrekiGripEvents() {
        }

        /** Whoever leaves the game leaves its jaws first. */
        @SubscribeEvent
        public static void onLeaving(PlayerEvent.PlayerLoggedOutEvent event) {
            if (event.getEntity().getVehicle() instanceof Dreki dreki) {
                dreki.getGrip().letGo();
            }
        }
    }
}
