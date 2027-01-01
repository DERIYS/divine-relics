package com.deriys.divinerelics.gateway;

import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/** What a Mystic Gateway does. */
public enum GatewayState implements StringRepresentable {
    /** A heap of stones and boards. It waits for somebody with a Yggdrasil Seed. */
    BROKEN(0, 0),
    /** The stones fly up and find their places. */
    ASSEMBLING(64, 7),
    /** It stands until somebody has gone through and nobody is left near it. The door is the menu of the realms. */
    WHOLE(0, 6),
    /** Two beams of light climb up the edges of the door, while the world behind it is being made ready. */
    OPENING(90, 10),
    /** The door is made of light, and one can walk through. */
    OPEN(0, 14),
    /** The light goes out, the stones break loose and fall to where they have lain before. */
    FALLING(72, 0);

    private final int ticks;
    private final int light;

    GatewayState(int ticks, int light) {
        this.ticks = ticks;
        this.light = light;
    }

    /** It takes at least so many ticks until the next one follows, or 0 if nothing follows by itself. */
    public int getTicks() {
        return this.ticks;
    }

    public int getLight() {
        return this.light;
    }

    /** Whether the gate stands. */
    public boolean stands() {
        return this == WHOLE || this == OPENING || this == OPEN;
    }

    @Override
    public @NotNull String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
