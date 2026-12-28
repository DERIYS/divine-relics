package com.deriys.divinerelics.miniboss.traveller;

import java.util.List;

/** How his armour breaks off him, piece by piece. */
public final class TravellerArmor {
    /** The bones of his model that go each time, with everything on them: first the plates of his left arm, then the front of the breastplate and the plume. */
    public static final List<List<String>> BREAKS_OFF = List.of(List.of("left_shoulder", "left_arm_plate", "left_vambrace"), List.of("breastplate", "plume"));

    private TravellerArmor() {
    }

    /** At these parts of his health a piece breaks off and he staggers. */
    static double[] breaksAt() {
        return new double[]{TravellerSettings.FIRST_BREAK.get(), TravellerSettings.SECOND_BREAK.get()};
    }

    /**
     * How much armour he has left.
     *
     * @param whole  as long as nothing has broken off
     * @param broken how many pieces have
     */
    static int left(int whole, int broken) {
        return switch (broken) {
            case 0 -> whole;
            case 1 -> Math.min(whole, TravellerSettings.ARMOR_ONCE_BROKEN.get().intValue());
            default -> Math.min(whole, TravellerSettings.ARMOR_TWICE_BROKEN.get().intValue());
        };
    }
}
