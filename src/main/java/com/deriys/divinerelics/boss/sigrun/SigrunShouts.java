package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.boss.BossVoice.Moment;
import com.deriys.divinerelics.boss.BossVoice.Shout;

import java.util.List;

/** When Sigrun shouts, and what. A shout begins a fifth of a second before it is loudest, and that is just before her blow. */
final class SigrunShouts {
    private static final Shout SHORT = Shout.of("shout", 0.80D);
    private static final Shout LONG = Shout.of("shout_long", 1.05D);
    private static final Shout LAUGH = Shout.of("laugh", 1.40D);
    /** Whoever hears it knows what is coming, so it is never left out. */
    private static final Shout VALHALLA = Shout.of("cry_valhalla", 2.10D);

    static final List<Moment> ALL = List.of(
            Moment.of(SigrunMoves.WING_COMBO, 0.50D, SHORT), Moment.of(SigrunMoves.WING_COMBO, 1.80D, SHORT),
            Moment.of(SigrunMoves.WING_SPEAR, 0.45D, SHORT),
            Moment.of(SigrunMoves.LUNGE, 0.40D, LONG),
            Moment.of(SigrunMoves.PLUNGE, 0.75D, LONG),
            Moment.of(SigrunMoves.PLUNGE_THRICE, 0.0D, VALHALLA), Moment.of(SigrunMoves.PLUNGE_THRICE, 2.10D, SHORT), Moment.of(SigrunMoves.PLUNGE_THRICE, 3.30D, LONG),
            Moment.of(SigrunMoves.SWOOP, 0.0D, SHORT),
            Moment.of(SigrunMoves.FEATHERS, 0.20D, SHORT), Moment.of(SigrunMoves.FEATHERS, 1.00D, LONG),
            Moment.of(SigrunMoves.PILLARS, 0.30D, LAUGH),
            Moment.of(SigrunMoves.ICE, 1.00D, LAUGH), Moment.of(SigrunMoves.ICE, 3.35D, SHORT), Moment.of(SigrunMoves.ICE, 4.50D, SHORT),
            Moment.of(SigrunMoves.HAMMER, 2.25D, LONG),
            Moment.of(SigrunMoves.FLASH, 1.60D, LONG),
            Moment.of(SigrunMoves.SCYTHE, 0.45D, SHORT), Moment.of(SigrunMoves.SCYTHE, 1.60D, LONG),
            Moment.of(SigrunMoves.GUARD, 1.75D, SHORT));

    private SigrunShouts() {
    }
}
