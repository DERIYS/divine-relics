package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.boss.BossWays;
import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossWarning;

import java.util.List;

/** Everything Sigrun does. The times are those of her animations, and the ranges are measured from body to body. */
public final class SigrunMoves {
    private static final BossWays WAYS = new BossWays("sigrun");
    /** From the middle of her to the middle of a player there is so much more than from body to body. */
    private static final double BODIES = 0.75D;
    /** Around a plunge the ground is red so far. */
    private static final double PLUNGE_RADIUS = 3.0D;

    public static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 2.0D).lies(0.85D, 1.10D);
    public static final BossMove WING_COMBO = move("wing_combo", 2.75D, 2.6D, 5.2D).hits(0.97D, 2.12D, 2.36D)
            .flies(BossFlight.of(0.76D, 0.97D, 2.4D), BossFlight.of(1.93D, 2.12D, 2.65D), BossFlight.of(2.14D, 2.36D, 2.75D));
    public static final BossMove WING_SPEAR = move("wing_spear", 1.9D, 3.2D, 5.6D).hits(0.98D).warns(BossWarning.Kind.YELLOW, 0.13D).flies(BossFlight.of(0.78D, 0.98D, 3.2D));
    public static final BossMove LUNGE = move("lunge", 1.9D, 6.0D, 16.0D).hits(1.13D).warns(BossWarning.Kind.YELLOW, 0.28D).flies(BossFlight.of(0.24D, 1.13D, 2.0D));
    public static final BossMove PLUNGE = move("plunge", 2.38D, 2.5D, 11.0D).hits(1.36D).red().warns(BossWarning.Kind.RED, 0.51D)
            .marks(BossMark.of(0.51D, 0.76D, 1.36D, PLUNGE_RADIUS)).flies(BossFlight.of(0.42D, 1.36D, 0.35D));
    public static final BossMove PLUNGE_THRICE = move("plunge_thrice", 5.04D, 2.5D, 11.0D).hits(1.36D, 2.54D, 4.02D).red().warns(BossWarning.Kind.RED, 0.51D, 1.69D, 2.66D)
            .marks(BossMark.of(0.51D, 0.76D, 1.36D, PLUNGE_RADIUS), BossMark.of(1.69D, 1.94D, 2.54D, PLUNGE_RADIUS), BossMark.of(3.17D, 3.42D, 4.02D, PLUNGE_RADIUS))
            .flies(BossFlight.of(0.42D, 1.36D, 0.35D), BossFlight.of(1.76D, 2.54D, 0.35D), BossFlight.of(3.06D, 4.02D, 0.35D));
    public static final BossMove SWOOP = move("swoop", 2.1D, 3.0D, 6.3D).hits(0.78D).flies(BossFlight.of(0.40D, 0.78D, 0.9D));
    public static final BossMove FEATHERS = move("feathers", 2.6D, 3.5D, 14.0D).hits(1.0D, 1.4D, 1.87D).turns(new double[]{0.15D, 0.58D}, new double[]{0.72D, 0.98D}, new double[]{1.14D, 1.46D});
    public static final BossMove PILLARS = move("pillars", 2.9D, 3.0D, 14.0D).hits(1.33D, 1.80D).red().warns(BossWarning.Kind.RED, 0.48D).turns(new double[]{0.15D, 0.95D}, new double[]{1.34D, 1.50D});
    public static final BossMove ICE = move("ice", 5.9D, 4.5D, 16.0D).hits(2.64D, 3.36D, 3.90D, 4.65D, 5.16D)
            .turns(new double[]{0.30D, 1.30D}, new double[]{1.88D, 2.30D}, new double[]{2.60D, 3.02D}, new double[]{3.14D, 3.56D}, new double[]{3.89D, 4.31D}, new double[]{4.40D, 4.82D});
    public static final BossMove HAMMER = move("hammer", 4.3D, 3.0D, 12.0D).hits(2.98D).red().warns(BossWarning.Kind.RED, 0.66D).turns(new double[]{0.15D, 1.0D}, new double[]{1.95D, 2.70D});
    public static final BossMove FLASH = move("flash", 3.4D, 2.5D, 12.0D).hits(2.27D).red().warns(BossWarning.Kind.RED, 0.56D).turns(new double[]{0.15D, 1.0D}, new double[]{1.20D, 2.10D});
    public static final BossMove SCYTHE = move("scythe", 3.1D, 2.6D, 5.8D).hits(1.02D, 1.92D, 2.48D).warns(BossWarning.Kind.YELLOW, 0.17D, 1.12D, 1.98D)
            .flies(BossFlight.of(0.78D, 1.02D, 2.6D), BossFlight.of(1.68D, 1.92D, 2.5D), BossFlight.of(2.26D, 2.48D, 2.35D));
    public static final BossMove GUARD = BossMove.of("guard", 2.7D).way(WAYS.of("guard")).hits(2.30D).turns(new double[]{0.60D, 2.05D});
    public static final BossMove DODGE = BossMove.of("dodge", 0.75D).way(WAYS.of("dodge"));
    public static final BossMove FURY = BossMove.of("fury", 3.0D).way(WAYS.of("fury")).hits(1.62D).red().warns(BossWarning.Kind.RED, 0.77D);

    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 6.2D).way(WAYS.of(BossMove.INTRO)), STAGGER, BossMove.of(BossMove.DEATH, 4.6D),
            WING_COMBO, WING_SPEAR, LUNGE, PLUNGE, PLUNGE_THRICE, SWOOP, FEATHERS, PILLARS, ICE, HAMMER, FLASH, SCYTHE, GUARD, DODGE, FURY);

    private SigrunMoves() {
    }

    /** @param nearest from where she may begin it, and {@code farthest}: from middle to middle, as the demo measures it */
    private static BossMove move(String name, double seconds, double nearest, double farthest) {
        return BossMove.of(name, seconds).way(WAYS.of(name)).range(Math.max(0.0D, nearest - BODIES), farthest - BODIES);
    }
}
