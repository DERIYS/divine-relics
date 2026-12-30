package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.boss.BossWays;
import com.deriys.divinerelics.entities.ai.foes.AttackArea;
import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.BossWarning;

import java.util.List;

/** Everything King Hrolf does. The times are those of his animations, and the ranges are measured from body to body. */
public final class HrolfMoves {
    private static final BossWays WAYS = new BossWays("hrolf");
    /** From the middle of him to the middle of a player there is so much more than from body to body. */
    private static final double BODIES = 0.8D;
    /** How far his blows into the ground reach, in blocks. */
    public static final double FALL_RADIUS = 3.0D;
    public static final double POOL_RADIUS = 9.0D;
    public static final double STORM_RADIUS = 1.75D;
    public static final double BIFROST_RADIUS = 6.5D;
    public static final double WRATH_RADIUS = 5.0D;
    /** The ticks at which he is gone in smoke, and at which he takes shape again. */
    public static final int GONE = 7;
    static final int SHAPED = 26;
    private static final int SHAPED_ALOFT = 14;
    /** The same when he comes down from his storm. */
    static final int GONE_ALOFT = 136;
    private static final int SHAPED_BELOW = 141;
    /** When he goes up in smoke in the air, his next attack may already begin. */
    private static final double LEAVES_THE_STORM = 6.80D;

    public static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 3.8D).lies(1.0D, 1.9D).way(WAYS.of(BossMove.STAGGER));
    public static final BossMove SMOKE_FALL = smokeFall(5.0D, 10.5D).weight(3).cooldown(6.0D);
    /** The same from farther away: the smoke brings him closer first. It also follows on other attacks, wherever his enemy is by then. */
    public static final BossMove SMOKE_FROM_AFAR = smokeFall(10.5D, 30.0D).inStreakFrom(3.0D).weight(4).cooldown(6.0D);
    public static final BossMove LEAP_FIST = move("leap_fist", 2.5D, 4.0D, 8.0D).hits(1.32D).warns(BossWarning.Kind.YELLOW, 0.47D).flies(BossFlight.of(1.05D, 1.32D, 1.8D).looksFrom(0.06D))
            .turns(new double[]{1.18D, 1.32D}).weight(3).cooldown(5.0D).freeFrom(2.06D);
    public static final BossMove SWORD_LEAP = move("sword_leap", 4.3D, 4.5D, 11.0D).hits(1.41D, 2.28D).warns(BossWarning.Kind.YELLOW, 0.56D, 1.43D)
            .flies(BossFlight.of(0.90D, 1.41D, 2.47D).looksFrom(0.05D), BossFlight.of(1.84D, 2.06D, 3.09D).looksFrom(1.44D)).turns(new double[]{1.12D, 1.41D}, new double[]{1.94D, 2.28D})
            .weight(3).cooldown(7.0D);
    /** Never by itself: what follows needs the distance. */
    public static final BossMove LEAP_BACK = move("leap_back", 1.5D, 0.0D, 5.0D).turns(new double[]{0.02D, 0.20D}).weight(0).cooldown(8.0D).freeFrom(1.02D);
    /** Whoever stands closer than 3.2 blocks is hit as well: he hops back before the blow. */
    public static final BossMove MAUL_SPIN = move("maul_spin", 5.0D, 0.0D, 5.4D).hits(1.34D, 2.34D, 3.36D).warns(BossWarning.Kind.YELLOW, 0.49D, 1.49D, 2.51D)
            .flies(BossFlight.of(1.01D, 1.225D, 2.6D).looksFrom(0.05D), BossFlight.of(2.03D, 2.235D, 2.63D).looksFrom(1.36D), BossFlight.of(2.71D, 2.915D, 3.26D).looksFrom(2.36D),
                    BossFlight.of(3.035D, 3.185D, 2.72D).looksFrom(2.80D).meets(3.36D)).turns(new double[]{1.10D, 1.34D}, new double[]{2.12D, 2.34D}, new double[]{3.10D, 3.36D})
            .weight(4).cooldown(4.0D).covers(AttackArea.there(2.2D));
    public static final BossMove POISON_SLAM = move("poison_slam", 4.1D, 0.0D, 7.0D).hits(3.0D).red().warns(BossWarning.Kind.RED, 0.55D).turns(new double[]{0.06D, 1.22D})
            .weight(3).freeFrom(3.72D).covers(AttackArea.around(POOL_RADIUS - 1.0D));
    public static final BossMove MACE_CLAP = move("mace_clap", 4.2D, 2.2D, 6.2D).hits(2.95D).warns(BossWarning.Kind.BLUE, 0.48D).flies(BossFlight.of(2.76D, 2.93D, 2.98D).looksFrom(0.05D))
            .turns(new double[]{2.84D, 2.95D}).weight(2).cooldown(14.0D);
    public static final BossMove STORM = move("storm", 7.9D, 4.0D, 24.0D).hits(1.93D, 3.43D, 4.93D, 6.43D).red().warns(BossWarning.Kind.RED, 1.08D, 2.58D, 4.08D, 5.58D)
            .marks(BossMark.of(1.08D, 1.33D, 1.93D, STORM_RADIUS), BossMark.of(2.58D, 2.83D, 3.43D, STORM_RADIUS), BossMark.of(4.08D, 4.33D, 4.93D, STORM_RADIUS),
                    BossMark.of(5.58D, 5.83D, 6.43D, STORM_RADIUS))
            .turns(new double[]{0.72D, 1.93D}, new double[]{1.95D, 3.43D}, new double[]{3.45D, 4.93D}, new double[]{4.95D, 6.43D}).weight(3).freeFrom(LEAVES_THE_STORM).inTurn();
    public static final BossMove FIRE_ORBS = BossMove.of("fire_orbs", 4.0D).range(4.0D - BODIES, 24.0D - BODIES).hits(1.94D, 2.35D).turns(new double[]{0.06D, 1.32D}, new double[]{1.34D, 1.74D})
            .weight(2).cooldown(10.0D).freeFrom(2.60D).inTurn();
    public static final BossMove BIFROST = move("bifrost", 5.0D, 0.8D, 6.0D).hits(3.0D).red().warns(BossWarning.Kind.RED, 1.0D).weight(3).covers(AttackArea.around(BIFROST_RADIUS));
    public static final BossMove WRATH = BossMove.of("wrath", 4.0D).hits(1.30D).red().unstoppable().warns(BossWarning.Kind.RED, 0.45D);

    /** The clients know them by their place in this list. How often the storm, the poison slam and the light of the Bifrost come is up to the settings. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 5.4D), STAGGER, BossMove.of(BossMove.DEATH, 6.6D).way(WAYS.of(BossMove.DEATH)),
            SMOKE_FALL, SMOKE_FROM_AFAR, LEAP_FIST, SWORD_LEAP, LEAP_BACK, MAUL_SPIN, POISON_SLAM, MACE_CLAP, STORM, FIRE_ORBS, BIFROST, WRATH);

    /** For streaks that he only knows after his wrath, whenever that comes. */
    static final double ONLY_LATE = 0.0D;
    /** He gives way, and whoever runs after him is just where the sword needs them. */
    static final BossStreak AWAY_AND_BACK = BossStreak.of(LEAP_BACK, SWORD_LEAP);
    static final List<BossStreak> STREAKS = List.of(
            BossStreak.of(LEAP_FIST, MAUL_SPIN), // the punch throws somebody just out of his reach, and the maul comes round where they get up
            BossStreak.of(SMOKE_FALL, LEAP_FIST), // whoever has got up with the shield raised learns what the yellow ring means
            AWAY_AND_BACK,
            BossStreak.of(POISON_SLAM, MACE_CLAP), // whoever has waited too long in the pool cannot run from the clap any more
            BossStreak.of(FIRE_ORBS, SMOKE_FROM_AFAR), // the fire holds a shield up, and the maces go through it
            BossStreak.of(STORM, SMOKE_FROM_AFAR).below(ONLY_LATE), // the circles make one run in one direction, and he falls out of the smoke there
            BossStreak.of(LEAP_FIST, SMOKE_FROM_AFAR, MAUL_SPIN).below(ONLY_LATE));

    private HrolfMoves() {
    }

    /** @param nearest from where he may begin it, and {@code farthest}: from middle to middle, as the demo measures it */
    private static BossMove move(String name, double seconds, double nearest, double farthest) {
        return BossMove.of(name, seconds).way(WAYS.of(name)).range(Math.max(0.0D, nearest - BODIES), farthest - BODIES);
    }

    private static BossMove smokeFall(double nearest, double farthest) {
        return move("smoke_fall", 3.2D, nearest, farthest).hits(1.98D).red().warns(BossWarning.Kind.RED, 1.13D).marks(BossMark.of(1.13D, 1.38D, 1.98D, FALL_RADIUS))
                .flies(BossFlight.of(1.45D, 1.98D, 2.5D).looksFrom(0.36D)).freeFrom(2.90D).covers(AttackArea.there(FALL_RADIUS));
    }

    /** Whether it is his falling blow out of the smoke, from wherever he begins it. */
    public static boolean isSmokeFall(BossMove move) {
        return move == SMOKE_FALL || move == SMOKE_FROM_AFAR;
    }

    /** Whether he is only smoke at this tick, so that nothing gets at him. */
    static boolean isSmoke(BossMove move, int tick) {
        if (isSmokeFall(move)) {
            return tick >= GONE && tick < SHAPED;
        }
        return (move == STORM || move == BIFROST) && tick >= GONE && tick < SHAPED_ALOFT || move == STORM && tick >= GONE_ALOFT && tick < SHAPED_BELOW;
    }
}
