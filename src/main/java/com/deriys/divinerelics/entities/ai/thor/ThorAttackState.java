package com.deriys.divinerelics.entities.ai.thor;

import javax.annotation.Nullable;

/**
 * Thor's attacks. All numbers are ticks since the start of the attack and belong to its animation: the blows land exactly when they do
 * there, and Mjölnir leaps from his belt into his hand and back when the animation needs it.
 */
public enum ThorAttackState {
    // Saved worlds and the network know the attacks by their position in this list: new ones only at the end.
    NONE(null, 0),
    /** Two blows with the hammer, one from each side. */
    MELEE_ATTACK("animation.thor.melee_attack", 50, 17, 33),
    LEG_ATTACK("animation.thor.leg_attack", 32, 14),
    CLAP_ATTACK("animation.thor.clap_attack", 46, 22),
    GROUND_ATTACK("animation.thor.ground_attack", 50, 25),
    MJOLNIR_THROW("animation.thor.mjolnir_throw_attack", 44, 24),
    MELEE_ATTACK_LEFT("animation.thor.melee_attack_left", 34, 17),
    MELEE_ATTACK_RIGHT("animation.thor.melee_attack_right", 34, 16),
    /** Rips a wave of lightning out of the ground that runs at the target. No shield stops it. */
    SHOCKWAVE("animation.thor.mjolnir_shockwave_attack", 48, 25),
    /** Four blows on the ground. With each one lightning strikes a red circle that lies in his enemy's way. No shield stops it.
     * The blows come exactly when they are heard in its sound. */
    LIGHTNING_ATTACK("animation.thor.lightning_attack", 94, 27, 37, 48, 58),
    /** How his fight begins: he falls out of the sky, strikes the ground with his hammer, down on one knee, and gets up. He never chooses it himself. */
    ARRIVAL("animation.thor.arrival", 76, 30);

    /** values() clones the array on every call; this is read from synched data every tick and animation frame. */
    private static final ThorAttackState[] VALUES = values();

    @Nullable
    private final String animationName;
    private final int durationTicks;
    private final int[] impactTicks;

    ThorAttackState(@Nullable String animationName, int durationTicks, int... impactTicks) {
        this.animationName = animationName;
        this.durationTicks = durationTicks;
        this.impactTicks = impactTicks;
    }

    public static ThorAttackState getState(byte i) {
        // Out-of-range ordinals (corrupted or foreign NBT) fall back to NONE instead of throwing while ticking.
        return i >= 0 && i < VALUES.length ? VALUES[i] : NONE;
    }

    /** The GeckoLib animation played for this attack. */
    @Nullable
    public String getAnimationName() {
        return this.animationName;
    }

    /** How long the attack lasts, in ticks: exactly the length of its animation. */
    public int getDurationTicks() {
        return this.durationTicks;
    }

    /** The tick of the attack (counted from its start) at which it hits for the first time. */
    public int getImpactTick() {
        return this.impactTicks.length == 0 ? 0 : this.impactTicks[0];
    }

    /** Whether one of its blows lands at this tick. */
    public boolean hitsAt(int tick) {
        return this.hitNumber(tick) >= 0;
    }

    /** Which of its blows lands at this tick, counted from 0, or -1 if none does. */
    public int hitNumber(int tick) {
        for (int i = 0; i < this.impactTicks.length; i++) {
            if (this.impactTicks[i] == tick) {
                return i;
            }
        }
        return -1;
    }

    /** How many ticks are left until the next blow, or -1 after the last one. */
    public int ticksUntilHit(int tick) {
        for (int impact : this.impactTicks) {
            if (impact >= tick) {
                return impact - tick;
            }
        }
        return -1;
    }

    public boolean isMelee() {
        return this == MELEE_ATTACK || this == MELEE_ATTACK_LEFT || this == MELEE_ATTACK_RIGHT;
    }

    /** Whether Thor can only do this while he has his hammer. */
    public boolean needsMjolnir() {
        return this.isMelee() || this == MJOLNIR_THROW || this == SHOCKWAVE || this == LIGHTNING_ATTACK || this == ARRIVAL;
    }

    /** Whether Mjölnir is in his hand at this tick. Before and after that, and in all other attacks, it hangs on his belt. */
    public boolean holdsMjolnir(int tick) {
        if (!this.needsMjolnir()) {
            return false;
        }
        int drawn = this == ARRIVAL ? 0 : this == MJOLNIR_THROW || this == SHOCKWAVE ? 4 : 2;
        // A throw ends with an empty hand; whoever could not let go of the hammer puts it away like after every other attack.
        return tick >= drawn && tick < this.durationTicks - 3;
    }

    /** Which way the hammer goes in a blow at this tick: 1 is to his own right, -1 to his left, and 0 straight at whoever is there. */
    public int sideways(int tick) {
        return switch (this) {
            case MELEE_ATTACK_LEFT -> 1;
            case MELEE_ATTACK_RIGHT -> -1;
            case MELEE_ATTACK -> tick == this.getImpactTick() ? 1 : -1; // there, and back again
            default -> 0;
        };
    }

    /** How long before a blow Thor stops turning towards his target: from then on one can get out of its way. */
    public int ticksWithoutAiming() {
        return this == SHOCKWAVE ? 7 : 3;
    }
}
