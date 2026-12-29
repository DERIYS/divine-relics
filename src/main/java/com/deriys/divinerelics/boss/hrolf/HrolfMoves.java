package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.boss.BossWays;
import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossWarning;

import java.util.List;

/** Everything King Hrolf does. The times are those of his animations, and the ranges are measured from body to body. */
public final class HrolfMoves {
    private static final BossWays WAYS = new BossWays("hrolf");
    /** From the middle of him to the middle of a player there is so much more than from body to body. */
    private static final double BODIES = 0.8D;

    public static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 3.8D).lies(1.0D, 1.9D).way(WAYS.of(BossMove.STAGGER));
    public static final BossMove SMOKE_FALL = move("smoke_fall", 3.2D, 5.0D, 10.5D).hits(1.98D).red().warns(BossWarning.Kind.RED, 1.13D).marks(BossMark.of(1.13D, 1.38D, 1.98D, 3.0D))
            .flies(BossFlight.of(1.45D, 1.98D, 2.5D).looksFrom(0.36D));
    public static final BossMove LEAP_FIST = move("leap_fist", 2.5D, 4.0D, 8.0D).hits(1.32D).warns(BossWarning.Kind.YELLOW, 0.47D).flies(BossFlight.of(1.05D, 1.32D, 1.8D).looksFrom(0.06D))
            .turns(new double[]{1.18D, 1.32D});
    public static final BossMove SWORD_LEAP = move("sword_leap", 4.3D, 4.5D, 11.0D).hits(1.41D, 2.28D).warns(BossWarning.Kind.YELLOW, 0.56D, 1.43D)
            .flies(BossFlight.of(0.90D, 1.41D, 2.47D).looksFrom(0.05D), BossFlight.of(1.84D, 2.06D, 3.09D).looksFrom(1.44D)).turns(new double[]{1.12D, 1.41D}, new double[]{1.94D, 2.28D});
    public static final BossMove LEAP_BACK = BossMove.of("leap_back", 1.5D).way(WAYS.of("leap_back")).turns(new double[]{0.02D, 0.20D});
    public static final BossMove MAUL_SPIN = move("maul_spin", 5.0D, 3.2D, 5.4D).hits(1.34D, 2.34D, 3.36D).warns(BossWarning.Kind.YELLOW, 0.49D, 1.49D, 2.51D)
            .flies(BossFlight.of(1.01D, 1.225D, 2.6D).looksFrom(0.05D), BossFlight.of(2.03D, 2.235D, 2.63D).looksFrom(1.36D), BossFlight.of(2.71D, 2.915D, 3.26D).looksFrom(2.36D),
                    BossFlight.of(3.035D, 3.185D, 2.72D).looksFrom(2.80D).meets(3.36D)).turns(new double[]{1.10D, 1.34D}, new double[]{2.12D, 2.34D}, new double[]{3.10D, 3.36D});
    public static final BossMove POISON_SLAM = move("poison_slam", 4.1D, 2.0D, 8.5D).hits(3.0D).red().warns(BossWarning.Kind.RED, 0.55D).turns(new double[]{0.06D, 1.22D});
    public static final BossMove MACE_CLAP = move("mace_clap", 4.2D, 3.2D, 6.2D).hits(2.95D).warns(BossWarning.Kind.BLUE, 0.48D).flies(BossFlight.of(2.76D, 2.93D, 2.98D).looksFrom(0.05D))
            .turns(new double[]{2.84D, 2.95D});
    public static final BossMove STORM = move("storm", 7.9D, 4.0D, 24.0D).hits(1.93D, 3.43D, 4.93D, 6.43D).red().warns(BossWarning.Kind.RED, 1.08D, 2.58D, 4.08D, 5.58D)
            .marks(BossMark.of(1.08D, 1.33D, 1.93D, 1.75D), BossMark.of(2.58D, 2.83D, 3.43D, 1.75D), BossMark.of(4.08D, 4.33D, 4.93D, 1.75D), BossMark.of(5.58D, 5.83D, 6.43D, 1.75D))
            .turns(new double[]{0.72D, 1.93D}, new double[]{1.95D, 3.43D}, new double[]{3.45D, 4.93D}, new double[]{4.95D, 6.43D});
    public static final BossMove FIRE_ORBS = BossMove.of("fire_orbs", 4.0D).range(4.0D - BODIES, 24.0D - BODIES).hits(1.94D, 2.35D).turns(new double[]{0.06D, 1.32D}, new double[]{1.34D, 1.74D});
    public static final BossMove BIFROST = move("bifrost", 5.0D, 2.0D, 6.0D).hits(3.0D).red().warns(BossWarning.Kind.RED, 1.0D);
    public static final BossMove WRATH = BossMove.of("wrath", 4.0D).hits(1.30D).red().warns(BossWarning.Kind.RED, 0.45D);

    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 5.4D), STAGGER, BossMove.of(BossMove.DEATH, 6.6D).way(WAYS.of(BossMove.DEATH)),
            SMOKE_FALL, LEAP_FIST, SWORD_LEAP, LEAP_BACK, MAUL_SPIN, POISON_SLAM, MACE_CLAP, STORM, FIRE_ORBS, BIFROST, WRATH);

    private HrolfMoves() {
    }

    /** @param nearest from where he may begin it, and {@code farthest}: from middle to middle, as the demo measures it */
    private static BossMove move(String name, double seconds, double nearest, double farthest) {
        return BossMove.of(name, seconds).way(WAYS.of(name)).range(Math.max(0.0D, nearest - BODIES), farthest - BODIES);
    }
}
