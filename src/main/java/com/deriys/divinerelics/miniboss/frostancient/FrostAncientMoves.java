package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.entities.ai.foes.AttackArea;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;

import java.util.List;

/** Everything the Frost Ancient does. The times are those of his animations. */
public final class FrostAncientMoves {
    /** His answer to somebody who stays close, see {@link FrostAncient#canBegin}. */
    public static final BossMove CORE_BURST = BossMove.of("core_burst", 1.8D).hits(0.81D).red().range(0.0D, 2.4D).weight(8).cooldown(6.0D).aims(0.4D, 6.0D).covers(AttackArea.around(2.4D));
    /** Its blows are in {@link FrostBeam}: it hurts wherever it is just then. */
    public static final BossMove BEAM = BossMove.of("beam", 3.55D).range(1.6D, 8.5D).weight(4).cooldown(9.0D).aims(1.5D, 5.0D).covers(AttackArea.sweep(12.0D, 30.0D));
    public static final BossMove ICE_MISSILES = BossMove.of("ice_missiles", 1.95D).hits(0.73D, 0.88D).range(2.6D, 18.0D).weight(4).cooldown(4.0D).aims(0.6D, 8.0D).inTurn();
    public static final BossMove ARM_SMASH = BossMove.of("arm_smash", 2.55D).hits(0.67D, 1.53D).oneStroke().range(0.0D, 2.8D).weight(4).cooldown(3.0D).aims(0.42D, 8.0D).covers(AttackArea.sweep(4.0D, 75.0D));
    public static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 6.7D).lies(0.75D, 5.55D);
    public static final BossMove INTRO = BossMove.of(BossMove.INTRO, 5.1D);
    /** The tick of his introduction at which his core bursts open. */
    public static final int CORE_OPENS = BossMove.ticks(2.9D);
    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(INTRO, STAGGER, BossMove.of(BossMove.DEATH, 3.6D), CORE_BURST, BEAM, ICE_MISSILES, ARM_SMASH);

    /** The beam never comes after the ice: that throws farther than the beam reaches, because it goes down to the ground. */
    public static final List<BossStreak> STREAKS = List.of(
            BossStreak.of(ARM_SMASH, ICE_MISSILES), // the smash throws somebody away, and his ice flies after them
            BossStreak.of(BEAM, ICE_MISSILES), // the beam pushes them away and makes them slow, and then the ice comes too
            BossStreak.of(ARM_SMASH, BEAM, ICE_MISSILES).below(0.5D)); // badly hurt he does all three

    private FrostAncientMoves() {
    }
}
