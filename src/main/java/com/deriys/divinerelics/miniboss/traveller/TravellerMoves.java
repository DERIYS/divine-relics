package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.miniboss.BossMove;

import java.util.List;

/** Everything the Traveller does. The times are those of his animations. */
public final class TravellerMoves {
    public static final BossMove SWEEP = BossMove.of("sweep_attack", 2.95D).hits(1.50D).red().range(0.0D, 2.6D).weight(3).cooldown(4.0D).aims(1.15D, 9.0D).freeFrom(2.0D);
    public static final BossMove SPIN = BossMove.of("spin_attack", 2.6D).hits(1.30D).range(0.0D, 2.6D).weight(3).cooldown(3.0D).aims(0.9D, 12.0D).freeFrom(1.72D);
    public static final BossMove SLAM = BossMove.of("slam_attack", 4.0D).hits(1.40D).range(2.5D, 5.5D).weight(3).cooldown(5.0D).aims(1.0D, 10.0D)
            .way(new double[]{1.02D, 0.0D}, new double[]{1.24D, 3.2D});
    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 7.2D), BossMove.of(BossMove.STAGGER, 3.6D), BossMove.of(BossMove.DEATH, 2.3D), SWEEP, SPIN, SLAM);

    private TravellerMoves() {
    }
}
