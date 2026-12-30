package com.deriys.divinerelics.entities.ai;

import com.deriys.divinerelics.entities.entity.WalkingDead;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * Chases the target of a Draugr or Hel Walker and starts an attack whenever they are free and the target is in reach. The attack
 * itself is carried out by {@link WalkingDead}, so it finishes in time with its animation even if this goal stops.
 */
public class WalkingDeadAttackGoal extends MeleeAttackGoal {
    private final WalkingDead walkingDead;

    public WalkingDeadAttackGoal(WalkingDead walkingDead) {
        super(walkingDead, 1.0D, true);
        this.walkingDead = walkingDead;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity enemy, double distanceSqr) {
        if (!this.walkingDead.isAttacking() && distanceSqr <= TimedAttack.meleeRangeSqr(this.walkingDead, enemy, WalkingDead.ATTACK_RANGE)
                && this.walkingDead.getSensing().hasLineOfSight(enemy)) { // not through walls
            this.walkingDead.startAttack(enemy);
        }
    }
}
