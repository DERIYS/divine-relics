package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.boss.BossVoice.Moment;
import com.deriys.divinerelics.boss.BossVoice.Shout;
import com.deriys.divinerelics.miniboss.BossMove;

import java.util.List;

/**
 * When King Hrolf shouts, and what. A shout begins a fifth of a second before it is loudest, and that is just before his blow. Before his great attacks he sometimes shouts words; then the
 * shorter shouts that would fall into them are left out.
 */
final class HrolfShouts {
    private static final Shout SHORT = Shout.of("shout", 0.40D);
    private static final Shout LONG = Shout.of("shout_long", 0.90D);
    private static final Shout GROAN = Shout.of("groan", 0.50D);
    private static final Shout KNEEL = Shout.of("cry_kneel", 1.95D);
    private static final Shout BOW = Shout.of("cry_bow", 1.55D);
    /** The name of the spell, so only with that one. */
    private static final Shout BLASTR_BIFROST = Shout.of("cry_bifrost", 1.30D);

    static final List<Moment> ALL = List.of(
            words(HrolfMoves.SMOKE_FALL, 0.05D, KNEEL, BOW), Moment.of(HrolfMoves.SMOKE_FALL, 1.40D, LONG),
            words(HrolfMoves.SMOKE_FROM_AFAR, 0.05D, KNEEL, BOW), Moment.of(HrolfMoves.SMOKE_FROM_AFAR, 1.40D, LONG),
            words(HrolfMoves.MACE_CLAP, 0.15D, KNEEL, BOW), Moment.of(HrolfMoves.MACE_CLAP, 0.55D, GROAN), Moment.of(HrolfMoves.MACE_CLAP, 2.45D, LONG),
            words(HrolfMoves.POISON_SLAM, 0.40D, KNEEL, BOW), Moment.of(HrolfMoves.POISON_SLAM, 0.85D, GROAN), Moment.of(HrolfMoves.POISON_SLAM, 2.50D, LONG),
            words(HrolfMoves.STORM, 0.05D, KNEEL, BOW), Moment.of(HrolfMoves.STORM, 1.30D, SHORT), Moment.of(HrolfMoves.STORM, 2.80D, SHORT), Moment.of(HrolfMoves.STORM, 4.30D, SHORT),
            Moment.of(HrolfMoves.STORM, 5.90D, LONG),
            words(HrolfMoves.BIFROST, 1.20D, BLASTR_BIFROST), Moment.of(HrolfMoves.BIFROST, 1.45D, GROAN), Moment.of(HrolfMoves.BIFROST, 2.55D, LONG),
            Moment.of(HrolfMoves.LEAP_FIST, 0.90D, SHORT),
            Moment.of(HrolfMoves.SWORD_LEAP, 0.70D, SHORT), Moment.of(HrolfMoves.SWORD_LEAP, 1.60D, LONG),
            Moment.of(HrolfMoves.MAUL_SPIN, 0.80D, SHORT), Moment.of(HrolfMoves.MAUL_SPIN, 1.75D, SHORT), Moment.of(HrolfMoves.MAUL_SPIN, 2.80D, LONG),
            Moment.of(HrolfMoves.FIRE_ORBS, 1.00D, SHORT), Moment.of(HrolfMoves.FIRE_ORBS, 1.40D, SHORT));

    private HrolfShouts() {
    }

    private static Moment words(BossMove move, double seconds, Shout... words) {
        return Moment.of(move, seconds, words).sometimes(() -> HrolfSettings.BATTLE_CRIES.get());
    }
}
