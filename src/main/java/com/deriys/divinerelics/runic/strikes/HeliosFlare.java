package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** The blades are banged together, a fire grows between them and is flung away. It bites into somebody, burns there and explodes a moment later. */
public final class HeliosFlare extends Strike {
    public static final int BANGS = 12;
    public static final int FIRES = 31;
    public static final double REACH = 24.0D;
    /** In blocks per tick. */
    public static final double SPEED = 1.7D;
    /** How long it burns before it explodes. */
    public static final int FUSE = 16;
    private static final double WIDE = 0.35D;
    private static final double BURST = 2.4D;

    private Vec3 at = Vec3.ZERO;

    @Override
    public void tick(int time) {
        if (time != FIRES) {
            return;
        }
        Vec3 eye = this.player.getEyePosition();
        Vec3 look = this.player.getLookAngle();
        LivingEntity aimed = BladesTargets.aim(this.player, REACH, WIDE);
        Vec3 to = aimed != null ? aimed.getBoundingBox().getCenter().add(0.0D, aimed.getBbHeight() * 0.1D, 0.0D)
                : this.player.level.clip(new ClipContext(eye, eye.add(look.scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.player)).getLocation();
        Vec3 from = this.untilWall(this.ahead().scale(0.85D)).add(0.0D, 1.34D, 0.0D);
        Vec3 way = to.subtract(from).normalize();
        double far = to.distanceTo(from);
        this.at = from;
        this.wielder.tell(RunicEvent.Kind.FLARE_FLIES, from, to, 0);
        Lasting.start(this.wielder, () -> this.fly(from, way, far));
    }

    private boolean fly(Vec3 from, Vec3 way, double far) {
        Vec3 next = this.at.add(way.scale(SPEED));
        HitResult wall = this.player.level.clip(new ClipContext(this.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.player));
        if (wall.getType() != HitResult.Type.MISS) {
            next = wall.getLocation();
        }
        Vec3 before = this.at;
        this.at = next;
        LivingEntity met = this.met(before, next);
        if (met != null) {
            Vec3 place = new Vec3(met.getX(), Math.min(next.y, met.getY() + met.getBbHeight() * 0.7D), met.getZ()).subtract(way.scale(met.getBbWidth() * 0.3D));
            this.bite(met, place, way);
            return false;
        }
        if (wall.getType() != HitResult.Type.MISS || next.distanceTo(from) >= far) {
            this.bite(null, next.subtract(way.scale(0.15D)), way);
            return false;
        }
        return true;
    }

    @Nullable
    private LivingEntity met(Vec3 from, Vec3 to) {
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity target : this.player.level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0D), this.wielder::canHit)) {
            AABB box = target.getBoundingBox().inflate(WIDE, 0.25D, WIDE);
            double distance = box.contains(from) ? 0.0D : box.clip(from, to).map(from::distanceTo).orElse(Double.MAX_VALUE);
            if (distance < nearest) {
                nearest = distance;
                best = target;
            }
        }
        return best;
    }

    private void bite(@Nullable LivingEntity target, Vec3 place, Vec3 way) {
        this.wielder.tell(new RunicEvent(RunicEvent.Kind.FLARE_BITES, target == null ? RunicEvent.NOBODY : target.getId(), place, way, 0));
        Vec3 inside = target == null ? Vec3.ZERO : place.subtract(target.position());
        if (target != null && this.wielder.blast(target, RunicSettings.HELIOS_BITE.get(), Wielder.Element.FIRE, new Vec3(way.x * 0.22D, 0.14D, way.z * 0.22D))) {
            target.setSecondsOnFire(4);
        }
        Lasting.after(this.wielder, FUSE, () -> this.burst(target == null || target.isRemoved() ? place : target.position().add(inside), way));
    }

    private void burst(Vec3 place, Vec3 way) {
        this.wielder.tell(RunicEvent.Kind.FLARE_BURSTS, place, way, 0);
        for (LivingEntity target : this.wielder.around(place.subtract(0.0D, 0.6D, 0.0D), BURST)) {
            Vec3 push = Wielder.away(place, target, way).add(way.x * 0.6D, 0.0D, way.z * 0.6D).scale(0.36D);
            if (this.wielder.blast(target, RunicSettings.HELIOS_BURST.get(), Wielder.Element.FIRE, new Vec3(push.x, 0.36D, push.z))) {
                target.setSecondsOnFire(4);
            }
        }
    }
}
