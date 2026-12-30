package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.entities.ai.foes.AttackArea;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;

import java.util.List;

/** Everything the Dreki does. The times are those of its animations. */
public final class DrekiMoves {
    /** From so near it bites and whips its tail. The same for all three: when it comes nearer, one that begins from farther away would always be the first. */
    private static final double CLOSE = 3.0D;

    /** Its head whips across, from its left to its right. In all its attacks the next one may begin before it has quite come to rest. */
    public static final BossMove SNAP = BossMove.of("snap", 1.16D).hits(0.58D).range(0.0D, CLOSE).weight(4).cooldown(1.2D).follows(0.15D, 8.0D).freeFrom(0.95D);
    /** Afterwards it lies there with its chin on the ground for almost a second. */
    public static final BossMove BITE = BossMove.of("lunge_bite", 2.2D).hits(0.72D).range(0.0D, CLOSE).weight(3).cooldown(3.2D).follows(0.15D, 8.0D).freeFrom(1.65D);
    /** The tail comes round from its left: in each of these moments it covers a stretch of its way. In front it is at 0.65. */
    public static final BossMove TAIL = BossMove.of("tail_sweep", 1.3D).hits(0.50D, 0.55D, 0.60D, 0.65D, 0.70D, 0.75D, 0.80D, 0.85D, 0.90D).oneStroke().range(0.0D, CLOSE).weight(2).cooldown(2.8D).aims(0.10D, 6.5D).freeFrom(1.1D).covers(AttackArea.sweep(3.6D, 110.0D));
    /** Seizes, slams down, shakes twice, flings away. It stops turning a little before it takes off, so that every screen shows the right way. How the game carries it ahead is measured for its most usual leap. */
    public static final BossMove GRAB = BossMove.of("grab", 3.1D).hits(1.24D, 1.57D, 2.23D, 2.42D, 2.54D).red().range(3.6D, 8.6D).weight(5).cooldown(6.0D).aims(0.58D, 6.5D).freeFrom(2.9D)
            .way(new double[]{0.70D, 0.0D}, new double[]{0.74D, 0.22D}, new double[]{0.78D, 0.63D}, new double[]{0.84D, 1.42D}, new double[]{0.90D, 2.25D},
                    new double[]{0.96D, 2.88D}, new double[]{1.02D, 3.38D}, new double[]{1.08D, 3.84D}, new double[]{1.13D, 4.19D}, new double[]{1.19D, 4.51D},
                    new double[]{1.24D, 4.69D}, new double[]{1.30D, DrekiLeap.USUAL});
    /** The lightning goes into the ground, and three smaller flashes follow. */
    public static final BossMove DISCHARGE = BossMove.of("discharge", 1.42D).hits(0.60D, 0.70D, 0.77D, 0.87D).red().range(0.0D, 3.2D).weight(3).cooldown(6.0D).aims(0.15D, 6.5D).freeFrom(1.15D).covers(AttackArea.around(4.0D));
    public static final BossMove SPIT = BossMove.of("spit", 1.3D).hits(0.52D).red().range(1.5D, 13.0D).weight(3).cooldown(4.0D).aims(0.40D, 6.5D).freeFrom(0.9D).covers(AttackArea.there(1.5D));
    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 5.1D), BossMove.of(BossMove.STAGGER, 3.1D).lies(0.80D, 2.10D), BossMove.of(BossMove.DEATH, 3.6D),
            SNAP, BITE, TAIL, GRAB, DISCHARGE, SPIT);

    public static final List<BossStreak> STREAKS = List.of(
            BossStreak.of(SNAP, BITE), // the quick bite to the side leads into the big one
            BossStreak.of(TAIL, GRAB), // the tail throws somebody away, and it leaps after them
            BossStreak.of(SPIT, GRAB), // its ball drives them out of their place, and it leaps right behind it
            BossStreak.of(SNAP, TAIL, SPIT).below(0.5D)); // charged, it whips them away with its tail and spits its lightning after them

    private DrekiMoves() {
    }
}
