package com.deriys.divinerelics.gateway;

import java.util.Locale;

/** Where the runes of a Mystic Gateway lead to. The nine realms are closed. The tenth is a place apart, where Sigrun waits. The order is the one they are sent in. */
public enum Realm {
    ASGARD, JOTUNHEIM, SVARTALFHEIM, MUSPELHEIM, MIDGARD, HELHEIM, NIFLHEIM, VANAHEIM, ALFHEIM, VALKYRIE_PEAKS;

    public boolean isOpen() {
        return this == VALKYRIE_PEAKS;
    }

    public String getName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
