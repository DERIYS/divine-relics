package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.items.ShieldParry;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.MiniBossSettings;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

/** Server: what she does when somebody strikes her again and again, or stays so close that her blows would go over them. After her longest attacks she does neither for a second. */
final class SigrunPressed {
    /** So many ticks she does nothing after her longest attacks: the moment to strike back. */
    static final int REST = 20;
    /** Blows follow one another if no more ticks lie between them, and only somebody so near makes her close her wings. */
    private static final int IN_A_ROW = 40;
    private static final double PRESSES = 4.0D;

    private final Sigrun sigrun;
    /** How many blows in a row have hurt her, and how old she was at the last one. */
    private int blows;
    private int lastBlow;
    /** Who struck the last one. It need not be her target. */
    @Nullable
    private LivingEntity striker;
    /** For so many ticks somebody has been too close, while she could have begun an attack. She bears that for as long as a breath takes. */
    private int tooClose;
    private int patience;
    /** Before she is this old she only gets her breath back. */
    private int restsUntil;

    SigrunPressed(Sigrun sigrun) {
        this.sigrun = sigrun;
    }

    static boolean wearsOut(@Nullable BossMove move) {
        return move == SigrunMoves.SCYTHE || move == SigrunMoves.PLUNGE_THRICE;
    }

    /** A blow has hurt her. A parry is none. */
    void countBlow(DamageSource source) {
        if (!ShieldParry.isStrikingBack() && this.sigrun.getMove() != SigrunMoves.STAGGER && source.getEntity() instanceof LivingEntity attacker && this.sigrun.distanceBetweenBodies(attacker) <= PRESSES) {
            this.blows = this.sigrun.tickCount - this.lastBlow <= IN_A_ROW ? this.blows + 1 : 1;
            this.lastBlow = this.sigrun.tickCount;
            this.striker = attacker;
        }
    }

    void tick() {
        int age = this.sigrun.tickCount;
        if (wearsOut(this.sigrun.getMove())) {
            this.restsUntil = age + REST;
        }
        LivingEntity target = this.closest();
        boolean free = target != null && this.sigrun.isAlive() && this.sigrun.isIntroduced() && this.sigrun.isFree() && this.sigrun.getStreak().next() == null;
        double distance = target == null ? 0.0D : this.sigrun.distanceBetweenBodies(target);
        boolean isIgnored = target != this.sigrun.aimsAt(); // her attack is for somebody else, and that does not make her forget who stands beside her
        this.tooClose = target != null && (free || isIgnored) && distance < SigrunMoves.CLOSEST && this.sigrun.canReach(target) ? this.tooClose + 1 : 0;
        if (this.tooClose == 1) {
            this.patience = this.sigrun.breathe();
        }
        if (!free || age < this.restsUntil || !this.sigrun.keepsStreak()) {
            return;
        }
        if (this.blows >= SigrunSettings.GUARD_AFTER.get() && this.sigrun.isReady(SigrunMoves.GUARD)) {
            LivingEntity striker = this.striker;
            this.blows = 0;
            this.striker = null;
            if (age - this.lastBlow <= 2 * IN_A_ROW && striker != null && striker.isAlive() && this.sigrun.distanceBetweenBodies(striker) <= PRESSES && this.sigrun.canReach(striker)) {
                this.closeWings(striker);
            }
        } else if (this.tooClose > this.patience) {
            this.breakAway(target);
        }
    }

    /** Whoever is closest to her, also if she goes for somebody else. */
    @Nullable
    private LivingEntity closest() {
        return this.sigrun.getFoes().all().stream().min(Comparator.comparingDouble(this.sigrun::distanceBetweenBodies)).orElse(null);
    }

    /** Nothing gets through them from the front. Sometimes their burst is only the beginning, but only if she is after this one anyway: a streak goes for her target. */
    private void closeWings(LivingEntity striker) {
        if (striker == this.sigrun.getTarget() && this.sigrun.getRandom().nextDouble() < MiniBossSettings.STREAKS.get()) {
            this.sigrun.begin(SigrunMoves.DOORS, striker);
        } else {
            this.sigrun.begin(SigrunMoves.GUARD, striker);
        }
    }

    /** She gets away from them and attacks from there, or closes her wings. */
    private void breakAway(LivingEntity target) {
        this.sigrun.setTarget(target);
        int answer = this.sigrun.getRandom().nextInt(SigrunMoves.BREAKS_AWAY.size() + 1);
        if (answer == SigrunMoves.BREAKS_AWAY.size() && this.sigrun.isReady(SigrunMoves.GUARD)) {
            this.sigrun.begin(SigrunMoves.GUARD, target);
        } else {
            this.sigrun.begin(SigrunMoves.BREAKS_AWAY.get(answer % SigrunMoves.BREAKS_AWAY.size()), target);
        }
    }
}
