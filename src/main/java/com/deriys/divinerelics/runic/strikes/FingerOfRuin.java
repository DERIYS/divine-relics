package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Whirlwind;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The spear is whirled over the head and driven into the ground. A whirlwind breaks out of it and walks ahead by itself. */
public final class FingerOfRuin extends Strike {
    public static final int STABS = 41;
    public static final int BREAKS_OUT = 46;
    public static final double AHEAD = 2.45D;

    @Override
    public void tick(int time) {
        if (time != BREAKS_OUT) {
            return;
        }
        Vec3 place = this.groundAhead(AHEAD);
        for (LivingEntity target : this.wielder.around(place, 2.0D)) {
            this.wielder.hit(target, RunicSettings.FINGER_ERUPTION.get(), Wielder.Element.WIND, new Vec3(0.0D, 0.42D, 0.0D));
        }
        Whirlwind.start(this.wielder, place, this.ahead());
    }
}
