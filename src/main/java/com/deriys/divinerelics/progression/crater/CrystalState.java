package com.deriys.divinerelics.progression.crater;

import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/** What a crystal of the Bifröst does. */
public enum CrystalState implements StringRepresentable {
    WHOLE(10),
    /** Its light calls the dead. */
    CALLS(15),
    /** Everybody has run away, and it has sunk back into the stone for a while. */
    ASLEEP(2);

    private final int light;

    CrystalState(int light) {
        this.light = light;
    }

    public int getLight() {
        return this.light;
    }

    @Override
    public @NotNull String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
