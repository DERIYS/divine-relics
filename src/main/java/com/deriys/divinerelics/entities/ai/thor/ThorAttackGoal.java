package com.deriys.divinerelics.entities.ai.thor;

import com.deriys.divinerelics.entities.ai.foes.AttackArea;
import com.deriys.divinerelics.entities.ai.foes.Foes;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.TimedAttack;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.items.DraupnirSpear.RAND;

/**
 * Chases Thor's target and decides which attack he starts when. Once started, an attack is carried out by
 * {@link ThorEntity} itself, so it finishes (hit included, in time with its animation) even if the target is gone. Until
 * then this goal keeps him from walking away.
 */
public class ThorAttackGoal extends MeleeAttackGoal {
    private final ThorEntity entity;
    private ThorAttackState lastAttack = ThorAttackState.NONE;
    /** Age of Thor at which he may call lightning into red circles again. */
    private int nextLightning;
    /** Ticks until he thinks again about whom he goes for, if several fight him. After every attack he does so at once. */
    private int untilThought;

    public static double CLAP_ATTACK_FORCE = DivineRelicsCommonConfig.THOR_CLAP_FORCE.get();
    public static double GROUND_ATTACK_FORCE = DivineRelicsCommonConfig.THOR_GROUND_FORCE.get();

    /** Extra reach of Thor's close attacks on top of the usual melee reach. */
    private static final float CLOSE_ATTACK_RANGE = 2.8F;
    /** His hammer throw, his shockwave and his lightning are for enemies farther away than this many times his close range (squared): about 8 blocks. */
    private static final double FAR = 5.0D;
    /** Ticks between two of his lightning attacks. */
    private static final int LIGHTNING_PAUSE = 400;
    /** The wave climbs hills, but somebody high above or deep below is out of its reach. */
    private static final double SHOCKWAVE_HEIGHT = 6.0D;

    /** On his way he thinks about whom he goes for after so many ticks at least, and at most twice as many. */
    private static final int THINKS_AGAIN = 20;
    /** So many times as likely he stays with whom he goes for already. */
    private static final double STAYS = 1.5D;

    // What he does, as a chance per tick.
    private static final double CLAP = 0.078D;
    private static final double QUAKE = 0.04D;
    private static final double THROW = 0.03D;
    private static final double SHOCKWAVE = 0.015D;
    private static final double LIGHTNING = 0.02D;
    /** Right after he caught his hammer: a shockwave within half a second or so, seldom anything else. */
    private static final double FOLLOW_UP_SHOCKWAVE = 0.12D;
    private static final double FOLLOW_UP_THROW = 0.02D;
    /** At somebody who hides behind a wall. */
    private static final double SHOCKWAVE_AT_WALL = 0.006D;
    private static final double AREA_ATTACK_AT_WALL = 0.01D;
    /** How many of the attacks at a middle distance he makes although he does not see his enemy: he would hardly get around the wall otherwise. */
    private static final double ATTACK_WITHOUT_SEEING = 0.2D;

    public ThorAttackGoal(PathfinderMob pathfinderMob, double pSpeedModifier, boolean pFollowingTargetEvenIfNotSeen) {
        super(pathfinderMob, pSpeedModifier, pFollowingTargetEvenIfNotSeen);
        entity = ((ThorEntity) pathfinderMob);
    }

    /** Squared distance within which Thor's close attacks (melee, leg kick) reach {@code target}. */
    public static double attackRangeSqr(Mob thor, LivingEntity target) {
        return TimedAttack.meleeRangeSqr(thor, target, CLOSE_ATTACK_RANGE);
    }

    /** Whether somebody is far enough away for his hammer throw, his shockwave and his lightning. */
    public static boolean isFar(Mob thor, LivingEntity target) {
        return thor.distanceToSqr(target) > attackRangeSqr(thor, target) * FAR;
    }

    @Override
    public boolean canContinueToUse() {
        return this.entity.isAttacking() || super.canContinueToUse();
    }

    @Override
    public void tick() {
        if (this.entity.isAttacking()) {
            this.entity.getNavigation().stop(); // his feet stand on the ground in all of his attacks
            this.untilThought = 0;
        } else {
            this.thinkAgain();
            super.tick();
        }
    }

    /** If several fight him he goes for one of them after the other, see {@link Foes}. */
    private void thinkAgain() {
        if (--this.untilThought > 0) {
            return;
        }
        this.untilThought = THINKS_AGAIN + RAND.nextInt(THINKS_AGAIN);
        LivingEntity target = this.entity.getTarget();
        LivingEntity foe = this.entity.getFoes().choose(one -> one == target || this.entity.canSeeTarget(one), STAYS);
        if (foe != null && foe != target) {
            this.entity.setTarget(foe);
        }
    }

    /** So many times as likely he does something that reaches everybody within so many blocks around him. */
    private double crowd(LivingEntity enemy, double radius) {
        return this.entity.getFoes().crowd(AttackArea.around(radius), enemy);
    }

    /** A chance that has become so many times as likely, compared with everything else. */
    private static double likelier(double chance, double times) {
        return chance * times / (1.0D - chance + chance * times);
    }

    /** Starts an attack on {@code pEnemy} when Thor is free and it is in range of one. */
    @Override
    protected void checkAndPerformAttack(LivingEntity pEnemy, double pDistToEnemySqr) {
        ThorEntity thor = this.entity;
        if (thor.isAttacking()) {
            return; // the running attack plays out on its own
        }
        ThorAttackState attack = this.chooseAttack(pEnemy, pDistToEnemySqr, attackRangeSqr(thor, pEnemy));
        if (attack != null) {
            this.lastAttack = attack;
            if (attack == ThorAttackState.LIGHTNING_ATTACK) {
                this.nextLightning = thor.tickCount + LIGHTNING_PAUSE;
            }
            thor.startAttack(attack, pEnemy);
        }
    }

    @Nullable
    private ThorAttackState chooseAttack(LivingEntity enemy, double distSqr, double range) {
        if (distSqr > range * FAR) {
            return this.chooseFarAttack(enemy, distSqr);
        }
        if (distSqr <= range) {
            if (this.entity.canSeeTarget(enemy)) {
                return this.chooseCloseAttack(enemy);
            }
            // There is a wall between them. He has to walk around it instead of hammering at it for ever.
            return RAND.nextDouble() < AREA_ATTACK_AT_WALL ? this.chooseAreaAttack() : null;
        }
        ThorAttackState attack = this.chooseAttackInBetween(enemy, distSqr, range);
        return attack != null && (this.entity.canSeeTarget(enemy) || RAND.nextDouble() < ATTACK_WITHOUT_SEEING) ? attack : null;
    }

    private ThorAttackState chooseAreaAttack() {
        return this.lastAttack == ThorAttackState.GROUND_ATTACK ? ThorAttackState.CLAP_ATTACK : ThorAttackState.GROUND_ATTACK;
    }

    /** Too far away for his arms, too close for a throw. */
    @Nullable
    private ThorAttackState chooseAttackInBetween(LivingEntity enemy, double distSqr, double range) {
        if (distSqr <= range * 2.0D && RAND.nextDouble() < CLAP * this.crowd(enemy, DivineRelicsCommonConfig.THOR_CLAP_RADIUS.get()) && this.lastAttack != ThorAttackState.CLAP_ATTACK) {
            return ThorAttackState.CLAP_ATTACK;
        }
        return RAND.nextDouble() < QUAKE * this.crowd(enemy, DivineRelicsCommonConfig.THOR_GROUND_RADIUS.get()) && this.lastAttack != ThorAttackState.GROUND_ATTACK ? ThorAttackState.GROUND_ATTACK : null;
    }

    private ThorAttackState chooseCloseAttack(LivingEntity enemy) {
        double crowd = this.crowd(enemy, DivineRelicsCommonConfig.THOR_CLAP_RADIUS.get());
        if (RAND.nextDouble() < likelier(0.2D, crowd) && (crowd > 1.0D || this.lastAttack != ThorAttackState.CLAP_ATTACK)) {
            return crowd > 1.0D ? this.chooseAreaAttack() : ThorAttackState.CLAP_ATTACK;
        }
        if (!this.entity.hasMjolnir() || RAND.nextFloat() < 0.3F) {
            return ThorAttackState.LEG_ATTACK;
        }
        float blow = RAND.nextFloat();
        return blow < 0.4F ? ThorAttackState.MELEE_ATTACK : blow < 0.7F ? ThorAttackState.MELEE_ATTACK_LEFT : ThorAttackState.MELEE_ATTACK_RIGHT;
    }

    /** Throw, shockwave or lightning. Whether he sees his enemy is only checked when he is about to attack: it costs far more than rolling the dice. */
    @Nullable
    private ThorAttackState chooseFarAttack(LivingEntity enemy, double distSqr) {
        ThorEntity thor = this.entity;
        if (!thor.hasMjolnir()) {
            return null;
        }
        double reach = DivineRelicsCommonConfig.THOR_SHOCKWAVE_RANGE.get();
        boolean inReach = distSqr < reach * reach && Math.abs(enemy.getY() - thor.getY()) <= SHOCKWAVE_HEIGHT;
        boolean followUp = thor.wantsToFollowUp() && inReach;
        double shockwave = !inReach ? 0.0D : followUp ? FOLLOW_UP_SHOCKWAVE : SHOCKWAVE;
        double hammerThrow = followUp ? FOLLOW_UP_THROW : THROW;
        double lightning = inReach && !followUp && this.canCallLightning() ? LIGHTNING * this.entity.getFoes().crowd(foe -> isFar(thor, foe), enemy) : 0.0D;
        double roll = RAND.nextDouble();
        if (roll >= shockwave + hammerThrow + lightning) {
            return null;
        }
        if (thor.canSeeTarget(enemy)) {
            return roll < shockwave ? ThorAttackState.SHOCKWAVE : roll < shockwave + hammerThrow ? ThorAttackState.MJOLNIR_THROW : ThorAttackState.LIGHTNING_ATTACK;
        }
        // Behind a wall nobody is safe either: the wave breaks a hole into it.
        return inReach && roll < SHOCKWAVE_AT_WALL && ForgeEventFactory.getMobGriefingEvent(thor.level, thor) ? ThorAttackState.SHOCKWAVE : null;
    }

    private boolean canCallLightning() {
        return this.entity.tickCount >= this.nextLightning;
    }
}
