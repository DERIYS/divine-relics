package com.deriys.divinerelics.miniboss;

import net.minecraft.world.BossEvent;

/** The colour of a mini boss: of its bar, and of its name wherever one reads it. */
public enum BossColor {
    RED(BossEvent.BossBarColor.RED, 0xFF4B2B),
    GREEN(BossEvent.BossBarColor.GREEN, 0x3FE03F),
    BLUE(BossEvent.BossBarColor.BLUE, 0x3FC4F5),
    YELLOW(BossEvent.BossBarColor.YELLOW, 0xF5E13F),
    WHITE(BossEvent.BossBarColor.WHITE, 0xFFE9B0),
    PURPLE(BossEvent.BossBarColor.PURPLE, 0xB07CFF);

    private final BossEvent.BossBarColor bar;
    private final int name;

    BossColor(BossEvent.BossBarColor bar, int name) {
        this.bar = bar;
        this.name = name;
    }

    public BossEvent.BossBarColor ofBar() {
        return this.bar;
    }

    public int ofName() {
        return this.name;
    }
}
