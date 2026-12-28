package com.deriys.divinerelics.entities.client.miniboss;

import org.jetbrains.annotations.Nullable;

/** Whose fight music is on. There is only one at a time: whoever was there first keeps it until it dies or is gone, and its ending is not talked over either. */
final class MusicTurns<B> {
    /** Plays what has been decided here. */
    interface Speaker<B> {
        /** The music of this one begins. It may not succeed, for example when the music is turned off. Then it is asked again. */
        void begin(B boss);

        /** The music goes on for this one. After the player has come back to life it is the same boss, but another object. */
        void keep(B boss);

        /** This one is dead: its music breaks off, and its ending is played. */
        void end(B boss);

        /** Whether a music, or an ending, can be heard. */
        boolean isPlaying();
    }

    private final Speaker<B> speaker;
    @Nullable
    private B fighting;

    MusicTurns(Speaker<B> speaker) {
        this.speaker = speaker;
    }

    /** Every tick, for every boss that the player's game knows. */
    void tick(B boss, boolean alive) {
        if (boss.equals(this.fighting)) {
            if (!alive) {
                this.fighting = null;
                this.speaker.end(boss);
            } else if (this.speaker.isPlaying()) {
                this.speaker.keep(boss);
            } else {
                this.speaker.begin(boss);
            }
        } else if (alive && !this.speaker.isPlaying()) {
            this.fighting = boss;
            this.speaker.begin(boss);
        }
    }
}
