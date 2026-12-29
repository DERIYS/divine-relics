package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.miniboss.dreki.DrekiMoves;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientMoves;
import com.deriys.divinerelics.miniboss.hateful.HatefulMoves;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MB-16, MB-17: in which order the attacks of a streak come, and what ends it. */
class StreakProgressTest {
    private static final BossMove FIRST = BossMove.of("first", 1.0D);
    private static final BossMove SECOND = BossMove.of("second", 1.0D);
    private static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 1.0D);

    private static StreakProgress begun() {
        StreakProgress streak = new StreakProgress();
        streak.start(BossStreak.of(FIRST, SECOND), null);
        streak.begins(FIRST);
        return streak;
    }

    @Test
    void oneAttackFollowsTheOther() {
        StreakProgress streak = begun();
        assertEquals(SECOND, streak.next());
        streak.begins(SECOND);
        assertNull(streak.next());
        assertTrue(streak.isLast(), "after its last attack it takes a longer rest");
        streak.begins(SECOND);
        assertTrue(streak.isLast(), "the last attack once more belongs to it, as with the Traveller's slams");
        streak.begins(FIRST);
        assertNull(streak.get());
    }

    @Test
    void theSameAttackOnceMoreDoesNotEndIt() {
        StreakProgress streak = begun();
        streak.begins(FIRST);
        assertEquals(SECOND, streak.next());
    }

    @Test
    void whateverElseItDoesEndsIt() {
        StreakProgress streak = begun();
        streak.begins(STAGGER);
        assertNull(streak.next());
        assertNull(streak.get());
    }

    @Test
    void itDoesNotWaitForEver() {
        StreakProgress streak = begun();
        for (int tick = 0; tick < StreakProgress.PATIENCE; tick++) {
            streak.waits();
            assertEquals(SECOND, streak.next());
        }
        streak.waits();
        assertNull(streak.next());
    }

    @Test
    void theStreaksAreMadeOfTheirOwnAttacks() {
        Map.of(HatefulMoves.STREAKS, HatefulMoves.ALL, TravellerMoves.STREAKS, TravellerMoves.ALL, FrostAncientMoves.STREAKS, FrostAncientMoves.ALL, DrekiMoves.STREAKS, DrekiMoves.ALL)
                .forEach((streaks, all) -> {
                    for (BossStreak streak : streaks) {
                        List<BossMove> moves = streak.moves();
                        assertTrue(moves.size() >= 2 && all.containsAll(moves) && moves.stream().allMatch(move -> move.getWeight() > 0), "" + moves);
                        for (int i = 1; i < moves.size(); i++) {
                            assertNotEquals(moves.get(i - 1), moves.get(i), "twice the same in " + moves);
                        }
                    }
                });
    }
}
