package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.boss.BossVoice.Moment;
import com.deriys.divinerelics.boss.BossVoice.Shout;
import com.deriys.divinerelics.boss.BossVoiceTest;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SO-19 and SO-20 for Sigrun. */
class SigrunShoutsTest {
    @Test
    void sheOnlyShoutsInHerAttacks() throws Exception {
        BossVoiceTest.check("sigrun", SigrunShouts.ALL);
    }

    /** Nothing that she shouts before, also in a streak, may be in its way. */
    @Test
    void valhallaAnnouncesHerThreePlungesEveryTime() {
        List<Moment> cries = SigrunShouts.ALL.stream().filter(moment -> moment.choice().stream().anyMatch(shout -> shout.event().equals("cry_valhalla"))).toList();
        assertEquals(1, cries.size());
        assertEquals(SigrunMoves.PLUNGE_THRICE, cries.get(0).move());
        assertEquals(1.0D, cries.get(0).chance().getAsDouble());
        assertEquals(1, cries.get(0).choice().size());
        for (BossStreak streak : SigrunMoves.STREAKS) {
            for (int i = 1; i < streak.moves().size(); i++) {
                BossMove before = streak.moves().get(i - 1);
                if (streak.moves().get(i) == SigrunMoves.PLUNGE_THRICE) {
                    for (Moment moment : SigrunShouts.ALL) {
                        for (Shout shout : moment.choice()) {
                            assertTrue(moment.move() != before || moment.tick() + shout.lasts() <= before.getFreeFrom() + cries.get(0).tick(), shout + " in " + before + " is still heard then");
                        }
                    }
                }
            }
        }
    }
}
