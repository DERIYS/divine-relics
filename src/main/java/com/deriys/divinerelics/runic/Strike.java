package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.blades.BladesTargets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/** What one runic attack does on the server. Every attack that begins gets a new one of its own. */
public abstract class Strike {
    static final double BEFORE_WALLS = 0.1D;
    private static final double CLOSE = 1.2D;

    protected Wielder wielder;
    protected ServerPlayer player;
    protected RunicAct act;
    /** What the player began the attack with. They may have changed it at the very end. */
    protected ItemStack weapon;

    final void begin(ServerPlayer player, RunicAct act) {
        this.wielder = new Wielder(player, act.attack().heavy);
        this.player = player;
        this.act = act;
        this.weapon = player.getMainHandItem();
    }

    /** Whether the attack belongs to a player who is not here any more: they have died, left, or gone to another world. */
    final boolean isOver(ServerPlayer now) {
        return this.player != now || this.wielder.isGone();
    }

    /** @param time how many ticks ago the attack began */
    public abstract void tick(int time);

    /** Where the player stands. */
    protected Vec3 feet() {
        return this.player.position();
    }

    /** Where the attack goes, seen from above. */
    protected Vec3 ahead() {
        return Wielder.ahead(this.act.yaw());
    }

    /** A place on the ground that far in front of the player. A wall is an end to it. */
    protected Vec3 groundAhead(double far) {
        return groundAhead(this.player, this.ahead(), far);
    }

    /** The same for the clients, which show it. */
    public static Vec3 groundAhead(Player player, Vec3 ahead, double far) {
        return Wielder.onGround(player.level, untilWall(player, ahead.scale(far)));
    }

    /** From the player along a way, but not into a wall. */
    protected Vec3 untilWall(Vec3 way) {
        return untilWall(this.player, way);
    }

    private static Vec3 untilWall(Player player, Vec3 way) {
        Vec3 from = player.position().add(0.0D, Wielder.LOOKS_FROM, 0.0D);
        HitResult hit = player.level.clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 there = hit.getType() == HitResult.Type.MISS ? hit.getLocation() : hit.getLocation().subtract(way.normalize().scale(BEFORE_WALLS)); // or it would count as inside
        return there.subtract(0.0D, Wielder.LOOKS_FROM, 0.0D);
    }

    /** Everybody in front of the player, the nearest first. Whoever stands right next to them counts as well. */
    protected List<LivingEntity> inFront(double far, double angle, int most) {
        Vec3 feet = this.feet();
        Vec3 ahead = this.ahead();
        return this.wielder.around(feet, far).stream().filter(target -> Wielder.far(feet, target) < CLOSE || Wielder.degrees(Wielder.away(feet, target, ahead), ahead) < angle)
                .sorted(Comparator.comparingDouble(target -> Wielder.far(feet, target))).limit(most).toList();
    }

    /** Whom an area locks on: the enemy nearest to the middle of the view, up to a distance and in front of the player. */
    @Nullable
    protected LivingEntity lockOn(double far, double angle) {
        LivingEntity best = null;
        double least = angle;
        List<LivingEntity> all = this.player.level.getEntitiesOfClass(LivingEntity.class, this.player.getBoundingBox().inflate(far, 6.0D, far), this.wielder::canHit);
        for (LivingEntity target : all) {
            Vec3 way = target.position().subtract(this.feet()).multiply(1.0D, 0.0D, 1.0D);
            double off = way.lengthSqr() < 0.01D ? 0.0D : Wielder.degrees(way, Wielder.ahead(this.player.getYRot()));
            if (off < least && way.length() <= far + target.getBbWidth() / 2.0D && this.player.hasLineOfSight(target)) {
                least = off;
                best = target;
            }
        }
        return best;
    }

    protected static boolean isHeavy(LivingEntity target) {
        return BladesTargets.isHeavy(target);
    }
}
