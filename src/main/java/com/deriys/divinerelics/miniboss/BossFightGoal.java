package com.deriys.divinerelics.miniboss;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Goes after its enemy and chooses the next move: one that reaches, is not on a pause, and was not the last one if there is another. */
public final class BossFightGoal extends Goal {
    /** Ticks between two looks for a new way. */
    private static final int LOOKS_FOR_WAY = 8;
    /** The shortest and longest breath between two moves, in ticks. */
    private static final int SHORT_BREATH = 6;
    private static final int LONG_BREATH = 20;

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
            this.breath = SHORT_BREATH + this.boss.getRandom().nextInt(LONG_BREATH - SHORT_BREATH + 1);
            return;
        }
        if (this.boss.getMove() == null) {
            this.boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.follow(target);
        }
        if (--this.breath > 0) {
            return;
        }
        BossMove move = this.choose(target);
        if (move != null) {
            this.last = move;
            this.boss.begin(move, target);
        }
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
