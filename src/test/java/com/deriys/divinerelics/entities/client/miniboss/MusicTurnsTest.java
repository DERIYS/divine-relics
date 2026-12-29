package com.deriys.divinerelics.entities.client.miniboss;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** MB-18 and MB-19: when which music is on. */
class MusicTurnsTest {
    private final Player player = new Player();
    private final MusicTurns<Boss> turns = new MusicTurns<>(this.player);
    private final Boss hateful = new Boss("Hateful");
    private final Boss dreki = new Boss("Dreki");

    /** Like entities, two of them are the same if they have the same number. */
    private record Boss(String name) {
    }

    private static final class Player implements MusicTurns.Speaker<Boss> {
        private final List<String> played = new ArrayList<>();
        private boolean turnedOff;
        private boolean playing;
        private Boss kept;

        @Override
        public void begin(Boss boss) {
            this.playing = !this.turnedOff;
            if (this.playing) {
                this.played.add("music of " + boss.name);
            }
        }

        @Override
        public void keep(Boss boss) {
            this.kept = boss;
        }

        @Override
        public void end(Boss boss) {
            this.playing = !this.turnedOff;
            this.played.add("ending of " + boss.name);
        }

        @Override
        public boolean isPlaying() {
            return this.playing;
        }
    }

    @Test
    void theMusicBreaksOffWithTheDeathAndTheEndingIsPlayedOnce() {
        for (int tick = 0; tick < 5; tick++) {
            this.turns.tick(this.hateful, true);
        }
        assertEquals(List.of("music of Hateful"), this.player.played);
        this.turns.tick(this.hateful, false);
        this.player.playing = false; // the ending is over, and she still lies there
        this.turns.tick(this.hateful, false);
        assertEquals(List.of("music of Hateful", "ending of Hateful"), this.player.played);
    }

    @Test
    void ofTwoBossesTheFirstKeepsTheMusicAndTheOtherWaitsForItsEnding() {
        this.turns.tick(this.hateful, true);
        this.turns.tick(this.dreki, true);
        this.turns.tick(this.hateful, false);
        this.turns.tick(this.dreki, true);
        assertEquals(List.of("music of Hateful", "ending of Hateful"), this.player.played);
        this.player.playing = false;
        this.turns.tick(this.dreki, true);
        assertEquals(List.of("music of Hateful", "ending of Hateful", "music of Dreki"), this.player.played);
    }

    @Test
    void whoeverDiesWithoutTheMusicHasNoEnding() {
        this.turns.tick(this.hateful, true);
        this.turns.tick(this.dreki, true);
        this.turns.tick(this.dreki, false);
        assertEquals(List.of("music of Hateful"), this.player.played);
    }

    @Test
    void whoeverOnlySeesTheDeadHearsNothing() {
        this.turns.tick(this.hateful, false);
        assertEquals(List.of(), this.player.played);
    }

    @Test
    void anotherOneTakesOverWhenTheFirstIsGone() {
        this.turns.tick(this.hateful, true);
        this.player.playing = false; // the player has got away from her, and her music has faded out
        this.turns.tick(this.dreki, true);
        assertEquals(List.of("music of Hateful", "music of Dreki"), this.player.played);
    }

    @Test
    void theMusicGoesOnAfterThePlayerHasComeBackToLife() {
        this.turns.tick(this.hateful, true);
        Boss again = new Boss("Hateful");
        this.turns.tick(again, true);
        assertEquals(List.of("music of Hateful"), this.player.played);
        assertSame(again, this.player.kept);
    }

    @Test
    void theMusicComesBackWhenItIsTurnedOnInTheFight() {
        this.player.turnedOff = true;
        this.turns.tick(this.hateful, true);
        this.turns.tick(this.hateful, true);
        this.player.turnedOff = false;
        this.turns.tick(this.hateful, true);
        this.turns.tick(this.hateful, true);
        assertEquals(List.of("music of Hateful"), this.player.played);
    }
}
