package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.miniboss.BossMove;

import java.util.List;

/** Everything the Frost Ancient does. The times are those of his animations. */
public final class FrostAncientMoves {
    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 5.1D), BossMove.of(BossMove.STAGGER, 6.7D), BossMove.of(BossMove.DEATH, 3.6D));

    private FrostAncientMoves() {
    }
}
