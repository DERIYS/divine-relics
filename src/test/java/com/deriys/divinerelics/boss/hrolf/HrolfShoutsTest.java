package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.boss.BossVoice.Moment;
import com.deriys.divinerelics.boss.BossVoice.Shout;
import com.deriys.divinerelics.boss.BossVoiceTest;
import com.deriys.divinerelics.miniboss.BossMove;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SO-19 and SO-20 for King Hrolf. */
class HrolfShoutsTest {
    @Test
    void heOnlyShoutsInHisAttacks() throws Exception {
        BossVoiceTest.check("hrolf", HrolfShouts.ALL);
    }

    /** With words left out, there is another shout instead. */
    @Test
    void wordsOnlyComeBeforeHisGreatAttacksAndNeverHaveTo() {
        Set<BossMove> withWords = HrolfShouts.ALL.stream().filter(HrolfShoutsTest::isWords).map(Moment::move).collect(Collectors.toSet());
        assertEquals(Set.of(HrolfMoves.SMOKE_FALL, HrolfMoves.SMOKE_FROM_AFAR, HrolfMoves.MACE_CLAP, HrolfMoves.POISON_SLAM, HrolfMoves.STORM, HrolfMoves.BIFROST), withWords);
        for (BossMove move : withWords) {
            assertTrue(HrolfShouts.ALL.stream().anyMatch(moment -> moment.move() == move && !isWords(moment)), move + " would be silent without words");
        }
        Set<String> cries = HrolfShouts.ALL.stream().flatMap(moment -> moment.choice().stream()).map(Shout::event).filter(event -> event.startsWith("cry_")).collect(Collectors.toSet());
        assertEquals(Set.of("cry_kneel", "cry_bow", "cry_bifrost"), cries);
        assertTrue(HrolfShouts.ALL.stream().filter(moment -> moment.choice().stream().anyMatch(shout -> shout.event().equals("cry_bifrost"))).allMatch(moment -> moment.move() == HrolfMoves.BIFROST),
                "that is the name of the spell");
    }

    @Test
    void hisWordsAreOverWhenHeStrikes() {
        for (Moment moment : HrolfShouts.ALL) {
            for (Shout shout : moment.choice()) {
                assertTrue(!isWords(moment) || moment.tick() + shout.lasts() <= moment.move().getHit(0) + 1, shout + " is still heard when " + moment.move() + " strikes");
            }
        }
    }

    private static boolean isWords(Moment moment) {
        return moment.choice().stream().allMatch(shout -> shout.event().startsWith("cry_"));
    }
}
