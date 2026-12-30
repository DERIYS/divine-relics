package com.deriys.divinerelics.miniboss;

import java.util.List;

/** What a boss stands on: parts of the names of these bones in its model. */
public final class BossLegs {
    public static final List<String> TWO = List.of("leg", "knee", "shin", "foot", "toes");
    /** The Dreki has thighs, and its forelegs are arms with hands. */
    public static final List<String> FOUR = List.of("thigh", "shin", "foot", "forearm", "hand");

    private BossLegs() {
    }
}
