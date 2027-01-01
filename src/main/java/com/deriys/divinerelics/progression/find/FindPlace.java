package com.deriys.divinerelics.progression.find;

import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/** How something lies there that somebody has lost long ago. */
public enum FindPlace implements StringRepresentable {
    LYING, HANGING,
    /** At the bottom of the water. */
    SUNK,
    /** In a block of ice, which one has to open first. */
    FROZEN;

    @Override
    public @NotNull String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
