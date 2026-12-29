package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.entities.client.gauntlet.Bifrost;

/** The colours of King Hrolf's light, from the middle outwards. The first five have a row each in the picture {@code hrolf_light.png}, in this order; the others are only for lines and faces. */
enum KingLight {
    /** His own: emerald. */
    KING(0xDBFFEB, 0x57ED9C, 0x0D9E59),
    /** Where somebody has struck him down. */
    YELLOW(0xFFF273, 0xFACC1F, 0xB3800A),
    FIRE(0xFFFCE6, 0xFFC247, 0xF55C0F),
    LIGHTNING(0xFFFFE6, 0xEDF56B, 0x99AD1F),
    BIFROST(0xF2F0FF, 0x6B57FF, 0x302BE0),
    /** Only at the edges of the light of the Bifrost. */
    CYAN(0xF0FCFF, Bifrost.hue(0.05D), 0x2E6BFA),
    ROSE(0xFFF2FC, Bifrost.hue(0.80D), 0x8033EB),
    /** The crest of his largest wave: nearly white. */
    CREST(0xDBFFEB, 0xDBFFEB, 0x57ED9C),
    /** The edge of what one has to get out of. */
    RED(0xFF1F12, 0xED0D0A, 0x9E0303);

    private final int[] colors;

    KingLight(int core, int bright, int deep) {
        this.colors = new int[]{core, bright, deep};
    }

    int core() {
        return this.colors[0];
    }

    int bright() {
        return this.colors[1];
    }

    int deep() {
        return this.colors[2];
    }

    /** One of the three, by chance or in turns. */
    int color(int i) {
        return this.colors[Math.floorMod(i, this.colors.length)];
    }
}
