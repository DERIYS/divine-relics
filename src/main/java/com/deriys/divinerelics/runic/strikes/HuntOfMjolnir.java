package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/**
 * Thrown from the side, the hammer jumps from enemy to enemy, five blows in all, and comes back into the hand. It never strikes the same one twice in a row: somebody who is
 * alone is hit with every second blow. The item itself stays in its slot all the time.
 */
public final class HuntOfMjolnir extends Strike {
    public static final int LEAVES = 11;
    public static final int[] BLOWS = {15, 20, 25, 30, 35};
    public static final int IS_BACK = 44;
    private static final double FIRST = 15.0D;
    private static final double IN_FRONT = 40.0D;
    /** How far it is at most from one enemy to the next one. */
    private static final double NEXT = 10.0D;
    private static final double TALL = 5.0D;
    /** Without an enemy it flies through the air: this far ahead at first, then in a circle of this size. */
    public static final double FREE_AHEAD = 7.0D;
    private static final double FREE_AROUND = 2.6D;
    public static final double FREE_HIGH = 1.5D;
    /** Whoever is suddenly farther away than this from where they were has got away. */
    private static final double GONE = 8.0D;
    private static final int HOLDS = 18;
    private static final int BURNS = 30;

    private final Map<Integer, Integer> hits = new HashMap<>();
    /** On the ground below the place where the hammer began its way. */
    private Vec3 from = Vec3.ZERO;
    private LivingEntity last;
    private LivingEntity target;
    private Vec3 place = Vec3.ZERO;

    @Override
    public void tick(int time) {
        if (time == LEAVES) {
            this.from = this.feet();
            this.choose(0);
        }
        int blow = Arrays.binarySearch(BLOWS, time);
        if (blow >= 0) {
            this.arrive(blow);
            if (blow + 1 < BLOWS.length) {
                this.choose(blow + 1);
            }
        }
    }

    private int hits(LivingEntity target) {
        return this.hits.getOrDefault(target.getId(), 0);
    }

    /** The first one is in front of the player. Then it goes for whoever was hit least, and is nearest. */
    private void choose(int blow) {
        if (blow == 0) {
            this.target = this.lockOn(FIRST, IN_FRONT);
        } else {
            this.target = this.wielder.around(this.from, NEXT, TALL).stream().filter(other -> other != this.last && this.hits(other) < RunicSettings.HUNT_MOST.get())
                    .min(Comparator.<LivingEntity>comparingInt(this::hits).thenComparingDouble(other -> Wielder.far(this.from, other))).orElse(null);
        }
        if (this.target != null) {
            this.place = this.target.position();
        } else {
            double angle = blow * 2.2D + 1.0D;
            Vec3 there = blow == 0 ? this.feet().add(this.ahead().scale(FREE_AHEAD)) : this.from.add(Math.sin(angle) * FREE_AROUND, 0.0D, Math.cos(angle) * FREE_AROUND);
            this.place = this.wielder.untilWall(this.from, there);
        }
        this.wielder.tell(new RunicEvent(RunicEvent.Kind.HUNT_FLIES, this.target == null ? RunicEvent.NOBODY : this.target.getId(), this.place.add(0.0D, FREE_HIGH, 0.0D), Vec3.ZERO, blow));
    }

    private void arrive(int blow) {
        LivingEntity victim = this.target;
        this.last = null;
        if (victim == null || !this.wielder.canHit(victim) || victim.position().distanceTo(this.place) > GONE) {
            this.from = this.wielder.onGround(this.place);
            return;
        }
        Vec3 way = Wielder.away(this.from, victim, this.ahead());
        this.last = victim;
        this.from = victim.position();
        this.hits.merge(victim.getId(), 1, Integer::sum);
        if (this.wielder.hit(victim, RunicSettings.HUNT_HIT.get(), Wielder.Element.LIGHTNING, way.scale(0.22D).add(0.0D, 0.20D, 0.0D))) {
            this.wielder.zap(victim, HOLDS, BURNS);
            this.wielder.tell(RunicEvent.Kind.HUNT_HITS, victim, way, blow);
        }
    }
}
