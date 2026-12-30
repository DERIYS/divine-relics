package com.deriys.divinerelics.miniboss;

/** What somebody can do to bring a boss down. The same only does it once in a while: it is a chance to strike, and no way to keep the boss from ever fighting. */
public enum BossPush {
    /** A parry of the last blow of its attack. */
    PARRY,
    /** A runic attack. */
    RUNES,
    /** A blow in the right moment: a weapon thrown at it in the air, or whatever breaks off its attack. */
    BLOW
}
