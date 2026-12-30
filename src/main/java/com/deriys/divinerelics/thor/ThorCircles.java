package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.entities.ai.foes.Foes;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThorLightningTrap;
import com.deriys.divinerelics.init.DREffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Server: the red circles in which Thor's lightning strikes. They appear where his enemy will be if they just walk on. If several fight him, each of them gets one after the other. */
public final class ThorCircles {
    /** A red circle is there this long before lightning strikes it: just enough to get out of it. The next one appears a moment before that. */
    private static final int WARNING_TICKS = 15;
    /** Whoever moves farther than this in one tick was thrown or teleported. That says nothing about where they are walking. */
    private static final double FASTEST_WALK = 0.7D;

    private final ThorEntity thor;
    /** Whom they are for, one after the other, if there are several, and how many there have been. */
    private List<LivingEntity> inTurn = List.of();
    private int placed;
    /** Whom he watches for the next one, and whom the last one was for. */
    @Nullable
    private LivingEntity watched;
    @Nullable
    private LivingEntity last;
    /** Where his enemy was a tick ago, and how far they walk per tick. */
    @Nullable
    private Vec3 enemyBefore;
    private Vec3 enemyMotion = Vec3.ZERO;
    private int enemyStandsFor;
    /** The red circle that appeared last. */
    @Nullable
    private ThorLightningTrap latest;

    public ThorCircles(ThorEntity thor) {
        this.thor = thor;
    }

    /** He begins an attack. */
    public void begin(List<LivingEntity> inTurn) {
        this.inTurn = inTurn;
        this.placed = 0;
        this.watched = null;
        this.last = null;
    }

    /** Whom the next one is for if there are several, otherwise null. */
    @Nullable
    public LivingEntity next() {
        return Foes.nextOf(this.inTurn, this.placed, this.thor);
    }

    /**
     * @param tick  of his lightning attack
     * @param enemy whom the next one is for
     */
    public void tick(int tick, @Nullable LivingEntity enemy) {
        this.watchEnemy(enemy, tick == 0 || enemy != this.watched);
        this.watched = enemy;
        if (this.last != null && this.last.hasEffect(DREffects.ZAPPED.get()) && this.latest != null) {
            this.latest = this.latest.follow(this.last);
        }
        if (ThorAttackState.LIGHTNING_ATTACK.hitsAt(tick + WARNING_TICKS)) {
            this.place(enemy);
            this.last = enemy;
            this.placed++;
        }
    }

    /** Finds out where his enemy is walking. The server does not know the speed of players, only where they are in every tick. */
    private void watchEnemy(@Nullable LivingEntity enemy, boolean anew) {
        Vec3 now = enemy == null ? null : enemy.position();
        if (anew || now == null || this.enemyBefore == null) {
            this.enemyMotion = Vec3.ZERO;
            this.enemyStandsFor = 0;
        } else {
            Vec3 step = now.subtract(this.enemyBefore).multiply(1.0D, 0.0D, 1.0D);
            // Smoothed over a few ticks, because the messages of a player do not come evenly.
            this.enemyMotion = step.lengthSqr() > FASTEST_WALK * FASTEST_WALK ? Vec3.ZERO : this.enemyMotion.scale(0.6D).add(step.scale(0.4D));
            // Whoever has stopped, or cannot move, is not going anywhere: no smoothing, or the circle would still lie a bit ahead of them.
            this.enemyStandsFor = step.lengthSqr() < 1.0E-4D ? this.enemyStandsFor + 1 : 0;
            if (this.enemyStandsFor >= 2 || enemy.hasEffect(DREffects.ZAPPED.get())) {
                this.enemyMotion = Vec3.ZERO;
            }
        }
        this.enemyBefore = now;
    }

    /**
     * Puts the next red circle where his enemy will be when it is struck, if they just walk on: they have to stop or turn away. If they do not
     * move, it lies right below them, also while they cannot move because the last one has struck them. Without an enemy it lies in front of him.
     */
    private void place(@Nullable LivingEntity enemy) {
        Vec3 from = enemy == null ? this.thor.position() : enemy.position();
        Vec3 way = enemy == null ? this.thor.inFrontOf(3.0D, 0.0D).subtract(from) : this.enemyMotion.scale(WARNING_TICKS);
        this.latest = ThorLightningTrap.place(this.thor, from, way, WARNING_TICKS);
    }
}
