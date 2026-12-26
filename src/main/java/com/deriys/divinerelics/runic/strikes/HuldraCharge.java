package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.RunicSpears;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.function.Predicate;

/** The player shoots ahead and runs somebody through. The spear stays in them. */
public final class HuldraCharge extends Strike {
    public static final int LEAVES = 15;
    /** How far the player gets in each tick from then on. */
    private static final double[] SPEED = {1.35D, 1.35D, 1.15D, 0.85D, 0.5D};
    /** How far in front of somebody the charge ends. */
    private static final double STOPS_BEFORE = 1.75D;
    private static final double REACH = 2.45D;
    private static final double WIDE = 0.75D;
    /** What the player's own client has done reaches the server a little later. */
    private static final int LATEST = LEAVES + SPEED.length + 4;

    private boolean struck;

    /** How far the charge takes the player in this tick, if nobody is in the way. */
    public static double speed(int x) {
        return x < LEAVES || x >= LEAVES + SPEED.length ? 0.0D : SPEED[x - LEAVES];
    }

    /** The first one in the way, up to a distance from the edge of their body. */
    @Nullable
    public static LivingEntity inTheWay(Player player, Vec3 ahead, double reach, Predicate<Entity> whom) {
        LivingEntity best = null;
        double nearest = reach;
        for (LivingEntity target : player.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach + 2.0D, 0.5D, reach + 2.0D), whom)) {
            Vec3 way = target.position().subtract(player.position());
            double along = way.dot(ahead) - target.getBbWidth() / 2.0D;
            double aside = Math.abs(way.x * ahead.z - way.z * ahead.x);
            if (along + target.getBbWidth() > 0.0D && along < nearest && aside < WIDE + target.getBbWidth() / 2.0D) {
                nearest = along;
                best = target;
            }
        }
        return best;
    }

    /** How far the player still has to go until they stand right in front of somebody. */
    public static double untilInFront(Player player, Vec3 ahead, LivingEntity target) {
        return Math.max(0.0D, target.position().subtract(player.position()).dot(ahead) - target.getBbWidth() / 2.0D - STOPS_BEFORE);
    }

    public static double reach(int x) {
        return REACH + speed(x);
    }

    @Override
    public void tick(int x) {
        if (this.struck || x < LEAVES || x > LATEST) {
            return;
        }
        Vec3 ahead = this.ahead();
        LivingEntity target = inTheWay(this.player, ahead, REACH, entity -> entity instanceof LivingEntity living && this.wielder.canHit(living));
        if (target == null || !this.player.hasLineOfSight(target)) {
            return;
        }
        this.struck = true;
        this.act.lands();
        this.wielder.tell(RunicEvent.Kind.LUNGE_HITS, target, ahead, 0);
        if (this.wielder.hit(target, RunicSettings.HULDRA_LUNGE.get(), Wielder.Element.WIND, ahead.scale(1.05D).add(0.0D, 0.34D, 0.0D))) { // a shield stops the spear as well
            if (target.isAlive()) {
                RunicSpears.pierce(this.wielder, this.weapon, target, ahead);
            } else {
                RunicSpears.drop(this.wielder, this.weapon, target);
            }
        }
        for (LivingEntity other : this.wielder.around(target.position(), 1.8D)) {
            if (other != target) {
                Vec3 away = Wielder.away(target.position(), other, ahead);
                this.wielder.hit(other, RunicSettings.HULDRA_WIND.get(), Wielder.Element.WIND, away.scale(0.45D).add(0.0D, 0.24D, 0.0D));
            }
        }
    }
}
