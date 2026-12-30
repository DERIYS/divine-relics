package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.entities.ai.foes.AttackArea;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;

import java.util.List;

/** Everything the Traveller does. The times are those of his animations. */
public final class TravellerMoves {
    public static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 3.6D).lies(0.95D, 1.95D);
    public static final BossMove DEATH = BossMove.of(BossMove.DEATH, 2.3D);
    public static final BossMove SWEEP = BossMove.of("sweep_attack", 2.95D).hits(1.50D).red().range(0.0D, 2.6D).weight(3).cooldown(4.0D).aims(1.15D, 9.0D).freeFrom(2.0D).covers(AttackArea.sweep(3.1D, 95.0D));
    public static final BossMove SPIN = BossMove.of("spin_attack", 2.6D).hits(1.30D).range(0.0D, 2.6D).weight(3).cooldown(3.0D).aims(0.9D, 12.0D).freeFrom(1.72D).covers(AttackArea.around(3.2D));
    /** At 3.55 seconds the sword is still raised and he stands on both feet again, so the next slam follows without a jolt. */
    public static final BossMove SLAM = BossMove.of("slam_attack", 4.0D).hits(1.40D).range(0.8D, 5.4D).weight(3).cooldown(5.0D).aims(0.9D, 10.0D).freeFrom(3.55D).covers(AttackArea.there(2.0D))
            .way(new double[]{1.02D, 0.0D}, new double[]{1.24D, 3.2D});
    /** It strikes all along its way, not at one moment. From nearer than three and a half blocks nobody could get out of its way, not even sprinting. */
    public static final BossMove CHARGE = BossMove.of("charge_attack", 4.25D).red().range(5.0D, 12.0D).inStreakFrom(3.5D).weight(4).cooldown(9.0D).aims(0.6D, 14.0D).covers(AttackArea.ahead(12.0D, 0.9D))
            .way(new double[]{0.77D, 0.0D}, new double[]{0.86D, 2.2D}, new double[]{1.10D, 6.8D}, new double[]{1.40D, 8.9D}, new double[]{1.67D, 9.5D});
    /** The sword goes into the ground, and he throws his weight on it. What runs out from there is in {@link PlantedSword}. */
    public static final BossMove PLANTED = BossMove.of("planted_attack", 4.72D).hits(1.08D, 2.49D).red().range(0.0D, 4.5D).weight(2).cooldown(14.0D).aims(0.8D, 10.0D).covers(AttackArea.around(6.5D));
    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 7.2D), STAGGER, DEATH, SWEEP, SPIN, SLAM, CHARGE, PLANTED);

    /** Sweep and spin do not go together: the sweep throws farther than the spin reaches. */
    public static final List<BossStreak> STREAKS = List.of(
            BossStreak.of(SPIN, CHARGE), // the spin throws somebody away, and he charges after them
            BossStreak.of(SWEEP, SLAM), // the sweep does not throw as far, and he leaps after them; when he is badly hurt more slams follow, see Traveller
            BossStreak.of(PLANTED, CHARGE)); // the burst out of the planted sword throws them away, too

    private TravellerMoves() {
    }
}
