package com.deriys.divinerelics.miniboss;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Goes after its enemy and chooses the next move: one that reaches, is not on a pause, and was not the last one if there is another. Or it begins a whole {@link BossStreak}, and then takes a
 * longer breath.
 */
public final class BossFightGoal extends Goal {
    /** Ticks between two looks for a new way. */
    private static final int LOOKS_FOR_WAY = 8;
    /** So many breaths it takes after a streak: that is the moment to strike back. */
    private static final int AFTER_STREAK = 2;

    private final MiniBoss boss;
    @Nullable
    private BossMove last;
    private int untilWay;
    private int breath;

    public BossFightGoal(MiniBoss boss) {
        this.boss = boss;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.boss.getTarget();
        return target != null && target.isAlive() && this.boss.isIntroduced();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.boss.setAggressive(true);
        this.untilWay = 0;
    }

    @Override
    public void stop() {
        this.boss.setAggressive(false);
        this.boss.getStreak().end(); // nobody else may get the rest of it, much later
        this.boss.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = this.boss.getTarget();
        if (target == null) {
            return;
        }
        if (!this.boss.isFree()) {
            this.boss.getNavigation().stop();
            this.breath = this.boss.breathe() * (this.boss.getStreak().isLast() ? AFTER_STREAK : 1);
            return;
        }
        if (this.boss.getMove() == null) {
            this.boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (!this.boss.hunt(target)) {
                this.follow(target);
            }
        }
        if (this.goesOn(target) || --this.breath > 0) {
            return;
        }
        BossStreak streak = this.boss.getRandom().nextDouble() < MiniBossSettings.STREAKS.get() ? this.chooseStreak(target) : null;
        if (streak != null) {
            this.last = streak.first();
            this.boss.begin(streak, target);
            return;
        }
        BossMove move = this.choose(target);
        if (move != null) {
            this.last = move;
            this.boss.begin(move, target);
        }
    }

    /** Whether it is in the middle of a streak: then it begins the next attack as soon as that reaches its enemy. */
    private boolean goesOn(LivingEntity target) {
        StreakProgress streak = this.boss.getStreak();
        BossMove next = streak.next();
        double distance = this.boss.distanceBetweenBodies(target);
        if (next == null) {
            return false;
        }
        if (!streak.isAfter(target) || !this.boss.keepsStreak() || next.isTooNearInStreak(distance)) {
            this.boss.breakOffStreak();
            return false;
        }
        if (next.reachesInStreak(distance) && this.boss.canFollow(next, target) && this.boss.getSensing().hasLineOfSight(target)) {
            this.last = next;
            this.boss.begin(next, target);
        } else {
            streak.waits();
            if (streak.get() == null) { // it has waited long enough
                this.boss.breakOffStreak();
            }
        }
        return true;
    }

    /** One of the streaks that it may begin here and now, with none of their attacks on a pause. */
    @Nullable
    private BossStreak chooseStreak(LivingEntity target) {
        double distance = this.boss.distanceBetweenBodies(target);
        BossStreak chosen = null;
        int all = 0;
        for (BossStreak streak : this.boss.getStreaks()) {
            BossMove first = streak.first();
            if (this.boss.isFit(streak) && distance >= first.getNearest() && distance <= first.getFarthest()
                    && streak.moves().stream().allMatch(this.boss::isReady) && this.boss.keepsStreak() && this.boss.canFollow(first, target) && this.boss.getRandom().nextInt(++all) == 0) {
                chosen = streak;
            }
        }
        return chosen != null && this.boss.getSensing().hasLineOfSight(target) ? chosen : null;
    }

    private void follow(LivingEntity target) {
        if (this.boss.distanceBetweenBodies(target) < 0.8D) {
            this.boss.getNavigation().stop();
        } else if (--this.untilWay <= 0) {
            this.untilWay = LOOKS_FOR_WAY;
            this.boss.getNavigation().moveTo(target, 1.0D);
        }
    }

    @Nullable
    private BossMove choose(LivingEntity target) {
        double distance = this.boss.distanceBetweenBodies(target);
        int all = 0;
        BossMove chosen = null;
        BossMove again = null;
        for (BossMove move : this.boss.getMoves()) {
            if (move.getWeight() <= 0 || distance < move.getNearest() || distance > move.getFarthest() || !this.boss.isReady(move) || !this.boss.canBegin(move, target)) {
                continue;
            }
            if (move == this.last) {
                again = move;
                continue;
            }
            all += move.getWeight();
            if (this.boss.getRandom().nextInt(all) < move.getWeight()) {
                chosen = move;
            }
        }
        chosen = chosen == null ? again : chosen;
        return chosen != null && this.boss.getSensing().hasLineOfSight(target) ? chosen : null;
    }
}
