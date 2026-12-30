package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;

import java.util.Arrays;
import java.util.List;

/** The hammer is raised and calls the storm: for two seconds lightning strikes everybody around the player again and again. Then all of it goes into the ground. */
public final class EyeOfTheStorm extends Strike {
    public static final int CALLS = 18;
    public static final int SLAMS = 66;
    /** How far in front of the player the hammer hits the ground. */
    public static final double AHEAD = 1.2D;
    public static final Wave.Shape WAVE = new Wave.Shape(1.0D, 9.0D, 1.15D, 180.0D, 4.0D);
    private static final int[] VOLLEYS = {24, 34, 44, 54};
    private static final double REACH = 8.4D;
    private static final double TALL = 4.0D;

    @Override
    public void tick(int time) {
        if (Arrays.binarySearch(VOLLEYS, time) >= 0) {
            List<LivingEntity> targets = this.wielder.around(this.feet(), REACH, TALL);
            for (int i = 0; i < targets.size(); i++) {
                LivingEntity target = targets.get(i);
                Lasting.after(this.wielder, 1 + i % 4, () -> this.wielder.callDown(target, RunicSettings.EYE_BOLT.get(), 16, 70)); // not all at the same moment
            }
        } else if (time == SLAMS) {
            Wave.start(this.wielder, this.feet(), this.ahead(), WAVE, (target, away) -> {
                if (this.wielder.hit(target, RunicSettings.EYE_LAST.get(), Wielder.Element.LIGHTNING, away.scale(0.62D).add(0.0D, 0.40D, 0.0D))) {
                    this.wielder.zap(target, 30, 60);
                    this.wielder.tell(RunicEvent.Kind.EYE_HITS, target, away, 0);
                }
            });
        }
    }
}
