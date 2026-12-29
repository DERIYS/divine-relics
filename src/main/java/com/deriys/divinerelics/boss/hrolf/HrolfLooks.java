package com.deriys.divinerelics.boss.hrolf;

import java.util.List;

/** What of his model belongs to him before his wrath, and what only afterwards. Everything else is on both. */
public final class HrolfLooks {
    /** The bones that go when he bursts open, with everything on them: the whole mask, gold and red scales. */
    public static final List<String> ONLY_EARLY = List.of("mask_1", "breast_1", "skirt_right_1", "left_scales", "left_row_2", "left_row_3", "right_scales", "right_row_2", "right_row_3", "right_bare");
    /** And those that come: half a mask, a second pair of antlers, black shoulders, flames. */
    public static final List<String> ONLY_LATE = List.of("mask_2", "breast_2", "crown", "skirt_right_2", "sword_2", "right_wing_1", "right_wing_2", "right_wing_3", "right_bracer", "left_wing_1", "left_wing_2",
            "left_wing_3", "left_bracer", "mantle_right", "mantle_left", "cape_right_fire_2", "cape_right_fire_3", "cape_right_fire_4", "cape_left_fire_2", "cape_left_fire_3", "cape_left_fire_4");

    private HrolfLooks() {
    }
}
