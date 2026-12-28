package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.miniboss.BossMove;

import java.util.List;

/** Everything the Dreki does. The times are those of its animations. */
public final class DrekiMoves {
    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 5.1D), BossMove.of(BossMove.STAGGER, 3.1D), BossMove.of(BossMove.DEATH, 3.6D));

    private DrekiMoves() {
    }
}
