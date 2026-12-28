package com.deriys.divinerelics.miniboss.hateful;

import com.deriys.divinerelics.miniboss.BossMove;

import java.util.List;

/** Everything the Hateful does. The times are those of her animations. */
public final class HatefulMoves {
    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(BossMove.of(BossMove.INTRO, 2.25D), BossMove.of(BossMove.STAGGER, 1.75D), BossMove.of(BossMove.DEATH, 1.85D));

    private HatefulMoves() {
    }
}
