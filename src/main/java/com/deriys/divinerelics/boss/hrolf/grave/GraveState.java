package com.deriys.divinerelics.boss.hrolf.grave;

import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/** What King Hrolf's grave does. Each of these is one of its animations. */
public enum GraveState implements StringRepresentable {
    /** It waits for somebody who brings the key. */
    ASLEEP(0, 2),
    /** The key slides in and turns, the runes light up, and the stone trembles. */
    WAKE(52, 8),
    /** The stone flies apart, and he is there. */
    BURST(32, 12),
    /** The pieces lie around it and crumble. Then nothing is left of it. */
    BROKEN(30, 0);

    private final int ticks;
    private final int light;

    GraveState(int ticks, int light) {
        this.ticks = ticks;
        this.light = light;
    }

    /** After so many ticks the next one follows, or it is gone. 0 if it stays as it is. */
    public int getTicks() {
        return this.ticks;
    }

    public int getLight() {
        return this.light;
    }

    /** Whether the stone still stands there. */
    public boolean isWhole() {
        return this == ASLEEP || this == WAKE;
    }

    @Override
    public @NotNull String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
