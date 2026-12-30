package com.deriys.divinerelics.miniboss.hateful;

import com.deriys.divinerelics.entities.ai.foes.AttackArea;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;

import java.util.List;

/**
 * Everything the Hateful does. The times are those of her animations. She turns after her enemy until right before each blow, as fast as somebody walks round her: walking aside is not
 * enough, one has to run, jump back, or be faster than her last moment.
 */
public final class HatefulMoves {
    /** Three blows: the right axe twice, then both together. She follows two blocks. */
    public static final BossMove FLURRY = BossMove.of("flurry", 3.0D).hits(0.67D, 1.31D, 2.13D).range(0.0D, 2.2D).weight(4).cooldown(2.5D).follows(0.1D, 12.0D).freeFrom(2.6D)
            .way(key(0.44D, 0.0D), key(0.70D, 0.23D), key(0.98D, 0.28D), key(1.28D, 1.07D), key(1.62D, 1.18D), key(1.90D, 1.41D), key(2.13D, 1.97D), key(2.35D, 2.02D));
    /** Two long cuts, one axe after the other, out of two lunges. */
    public static final BossMove CLEAVE = BossMove.of("cleave", 1.85D).hits(0.65D, 1.22D).range(0.0D, 3.4D).weight(3).cooldown(3.5D).follows(0.1D, 12.0D).freeFrom(1.32D).covers(AttackArea.sweep(2.4D, 60.0D))
            .way(key(0.52D, 0.0D), key(0.68D, 0.84D), key(0.95D, 0.96D), key(1.22D, 1.91D), key(1.32D, 1.97D));
    /** Both axes into the ground, and a line of fire that runs away from there. No shield helps, so she stops turning early enough for whoever sprints aside. Then she has nothing left. */
    public static final BossMove SLAM = BossMove.of("slam", 2.5D).hits(1.10D).red().range(0.0D, 7.0D).weight(3).cooldown(8.0D).follows(0.25D, 10.0D).covers(AttackArea.ahead(9.0D, 1.0D));
    /** Both axes pass, one right after the other, but that is one blow. */
    public static final BossMove SPIN = BossMove.of("spin", 1.5D).hits(0.88D).red().range(0.0D, 2.2D).weight(2).cooldown(6.0D).aims(0.6D, 12.0D).covers(AttackArea.around(2.9D));
    /** Three tongues of fire, from afar. */
    public static final BossMove WAVE = BossMove.of("wave", 1.62D).hits(0.85D).range(3.5D, 8.0D).weight(3).cooldown(5.0D).follows(0.15D, 12.0D).covers(AttackArea.sweep(8.0D, 30.0D));
    /** Only when she has lost enough of her health, see {@link Hateful#canBegin}. Then from any distance. */
    public static final BossMove ROAR = BossMove.of("roar", 2.3D).unstoppable().hits(1.83D).red().range(0.0D, 1000.0D).aims(0.0D, 0.0D);
    /** Closes the distance. The way is the longest one: she stops in front of her enemy. She is off too soon to turn before, see {@link Hateful#canBegin}. */
    public static final BossMove DASH = BossMove.of("dash", 0.82D).range(4.5D, 14.0D).weight(4).cooldown(5.0D).aims(0.0D, 0.0D).freeFrom(0.62D)
            .way(key(0.09D, 0.0D), key(0.15D, 0.45D), key(0.46D, 7.31D), key(0.55D, 7.99D));

    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 2.25D), BossMove.of(BossMove.STAGGER, 1.75D).lies(0.85D, 1.05D), BossMove.of(BossMove.DEATH, 1.85D),
            FLURRY, CLEAVE, SLAM, SPIN, WAVE, ROAR, DASH);

    /**
     * She lets her fire run ahead, rushes in behind it and cuts. Out of the dash she cuts, too. The two cuts turn her round, and she goes on turning with her fire. The flurry throws somebody
     * back, and her fire runs after them. Furious, she ends it with both axes in the ground.
     */
    public static final List<BossStreak> STREAKS = List.of(BossStreak.of(WAVE, DASH, CLEAVE), BossStreak.of(DASH, CLEAVE), BossStreak.of(CLEAVE, SPIN), BossStreak.of(FLURRY, WAVE),
            BossStreak.of(CLEAVE, SPIN, SLAM).below(0.6D));

    private HatefulMoves() {
    }

    private static double[] key(double seconds, double blocks) {
        return new double[]{seconds, blocks};
    }
}
