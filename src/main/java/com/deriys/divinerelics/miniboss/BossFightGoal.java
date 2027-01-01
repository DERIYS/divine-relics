package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.entities.ai.foes.Foes;
import com.deriys.divinerelics.progression.Veterans;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * Goes after its enemy and chooses the next move: one that reaches, is not on a pause, and was not the last one if there is another. Or it begins a whole {@link BossStreak}, and then takes a
 * longer breath. If several fight it, it chooses one of them before every attack, see {@link Foes}. What it has begun it carries through.
 */
public final class BossFightGoal extends Goal {
    /** Ticks between two looks for a new way. */
    private static final int LOOKS_FOR_WAY = 8;
    /** So many breaths it takes after a streak: that is the moment to strike back. */
    private static final int AFTER_STREAK = 2;
    /** On its way it thinks about whom it goes for after so many ticks at least, and at most twice as many. */
    private static final int THINKS_AGAIN = 20;
    /** So many times as likely it stays with whom it goes for already: before an attack, on its way, where it would turn round all the time otherwise, and in the middle of a streak. */
    private static final double STAYS = 1.25D;
    private static final double STAYS_ON_ITS_WAY = 2.0D;
    private static final double STAYS_IN_STREAK = 3.0D;

    /** For so many ticks it only goes for whom it has chosen, also if it has to turn round to them first. After that whoever is in its reach will do. */
    private static final int INSISTS = 24;

    private final MiniBoss boss;
    @Nullable
    private BossMove last;
    private int untilWay;
    private int untilThought;
    /** Whether it knows already whom the next attack is for. */
    private boolean isDecided;
    private int insists;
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
        this.isDecided = false;
    }

    @Override
    public void stop() {
        this.boss.setAggressive(false);
        this.boss.breakOffStreak(); // nobody else may get the rest of it, much later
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
            this.isDecided = false;
            return;
        }
        if (!this.isDecided && this.boss.getStreak().next() == null) {
            target = this.decide(target);
        }
        if (this.boss.getMove() == null) {
            this.insists--;
            target = this.thinkAgain(target);
            this.boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (!this.boss.hunt(target)) {
                this.follow(target);
            }
        }
        if (!this.goesOn(target) && --this.breath <= 0) {
            this.attack(target);
        }
    }

    // ---------------------------------------------------------------- whom it goes for

    /** As soon as an attack is over it chooses whom the next one is for: somebody whom it sees, and who is where one of its attacks gets to. */
    private LivingEntity decide(LivingEntity target) {
        this.isDecided = true;
        this.insists = INSISTS;
        this.untilThought = Mth.nextInt(this.boss.getRandom(), THINKS_AGAIN, 2 * THINKS_AGAIN);
        LivingEntity foe = this.boss.getFoes().choose(one -> one == target || this.isInReach(one) && this.sees(one), STAYS);
        return foe == null ? target : this.goFor(foe);
    }

    private boolean isInReach(LivingEntity foe) {
        double distance = this.boss.distanceBetweenBodies(foe);
        return this.boss.getMoves().stream().anyMatch(move -> move.getWeight() > 0 && distance >= move.getNearest() && distance <= move.getFarthest() && this.boss.isReady(move));
    }

    /** On its way it sometimes goes for somebody else. */
    private LivingEntity thinkAgain(LivingEntity target) {
        if (--this.untilThought > 0 || this.boss.getStreak().next() != null) {
            return target;
        }
        this.untilThought = Mth.nextInt(this.boss.getRandom(), THINKS_AGAIN, 2 * THINKS_AGAIN);
        LivingEntity other = this.boss.getFoes().choose(foe -> foe == target || this.sees(foe), STAYS_ON_ITS_WAY);
        return other == null ? target : this.goFor(other);
    }

    private LivingEntity goFor(LivingEntity foe) {
        if (foe != this.boss.getTarget()) {
            this.boss.setTarget(foe);
            this.untilWay = 0;
        }
        return foe;
    }

    private boolean sees(LivingEntity foe) {
        return this.boss.getSensing().hasLineOfSight(foe);
    }

    private void follow(LivingEntity target) {
        if (this.boss.distanceBetweenBodies(target) < 0.8D) {
            this.boss.getNavigation().stop();
        } else if (--this.untilWay <= 0) {
            this.untilWay = LOOKS_FOR_WAY;
            this.boss.getNavigation().moveTo(target, 1.0D);
        }
    }

    // ---------------------------------------------------------------- streaks

    /** Whether it is in the middle of a streak: then it begins the next attack as soon as that reaches its enemy, or somebody else if they have got away. */
    private boolean goesOn(LivingEntity target) {
        StreakProgress streak = this.boss.getStreak();
        BossMove next = streak.next();
        if (next == null) {
            return false;
        }
        if (!streak.isAfter(target) || !this.boss.keepsStreak()) {
            this.boss.breakOffStreak();
            return false;
        }
        LivingEntity foe = this.boss.getFoes().choose(one -> next.reachesInStreak(this.boss.distanceBetweenBodies(one)) && this.boss.turnsTo(next, one) && this.boss.canFollow(next, one) && this.sees(one), STAYS_IN_STREAK);
        if (foe != null) {
            streak.goesFor(this.goFor(foe));
            this.last = next;
            this.boss.begin(next, foe);
            return true;
        }
        if (next.isTooNearInStreak(this.boss.distanceBetweenBodies(target))) {
            this.boss.breakOffStreak();
            return false;
        }
        streak.waits();
        if (streak.get() == null) { // it has waited long enough
            this.boss.breakOffStreak();
        }
        return true;
    }

    // ---------------------------------------------------------------- attacks

    private void attack(LivingEntity chosen) {
        LivingEntity first = this.boss.mustAnswer();
        LivingEntity target = first == null ? chosen : this.goFor(first);
        boolean onlyTarget = this.insists > 0 && this.boss.getFoes().all().size() > 1;
        if (this.boss.getRandom().nextDouble() < Veterans.streaks(this.boss, target)) {
            LivingEntity foe = this.boss.getFoes().choose(one -> (one == target || !onlyTarget) && !this.streaksAt(one).isEmpty(), STAYS);
            if (foe != null) {
                BossStreak streak = Foes.draw(this.streaksAt(foe), some -> some.moves().stream().mapToDouble(move -> this.boss.crowd(move, foe)).max().orElse(1.0D), this.boss.getRandom());
                this.last = streak.first();
                this.boss.begin(streak, this.goFor(foe));
                return;
            }
        }
        LivingEntity foe = this.boss.getFoes().choose(one -> (one == target || !onlyTarget) && !this.movesAt(one).isEmpty(), STAYS);
        if (foe != null) {
            BossMove move = Foes.draw(this.movesAt(foe), some -> some.getWeight() * this.boss.crowd(some, foe), this.boss.getRandom());
            this.last = move;
            this.boss.begin(move, this.goFor(foe));
        }
    }

    /** The streaks that it may begin against this one here and now, with none of their attacks on a pause. */
    private List<BossStreak> streaksAt(LivingEntity foe) {
        double distance = this.boss.distanceBetweenBodies(foe);
        List<BossStreak> all = this.boss.getStreaks().stream().filter(streak -> {
            BossMove first = streak.first();
            return this.boss.isFit(streak) && distance >= first.getNearest() && distance <= first.getFarthest() && streak.moves().stream().allMatch(this.boss::isReady) && this.boss.keepsStreak()
                    && this.boss.turnsTo(first, foe) && this.boss.canFollow(first, foe);
        }).toList();
        return all.isEmpty() || this.sees(foe) ? all : List.of();
    }

    /** The attacks that it may begin against this one here and now. The last one only if there is no other. */
    private List<BossMove> movesAt(LivingEntity foe) {
        double distance = this.boss.distanceBetweenBodies(foe);
        List<BossMove> all = new ArrayList<>(this.boss.getMoves().stream().filter(move -> move.getWeight() > 0 && distance >= move.getNearest() && distance <= move.getFarthest() && this.boss.isReady(move)
                && this.boss.turnsTo(move, foe) && this.boss.canBegin(move, foe)).toList());
        if (all.size() > 1) {
            all.remove(this.last);
        }
        return all.isEmpty() || this.sees(foe) ? all : List.of();
    }
}
