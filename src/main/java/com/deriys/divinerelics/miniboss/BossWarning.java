package com.deriys.divinerelics.miniboss;

/**
 * A ring that spreads from the chest of a boss and says what helps against the blow that follows.
 *
 * @param tick when it begins
 */
public record BossWarning(int tick, Kind kind) {
    public enum Kind {
        /** No shield helps: get away. */
        RED(0xFF3B2B),
        /** It breaks a shield that is only held up: parry it. */
        YELLOW(0xFFD23C),
        /** Break it off yourself. */
        BLUE(0x4FB4FF);

        private final int color;

        Kind(int color) {
            this.color = color;
        }

        public int color() {
            return this.color;
        }
    }
}
