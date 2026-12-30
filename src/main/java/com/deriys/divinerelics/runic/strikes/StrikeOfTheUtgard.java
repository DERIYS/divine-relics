package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Frozen;
import com.deriys.divinerelics.runic.IceSheet;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;

/** Two wide blows, each of which sends a crescent of frost out in front of the player. The second one is stronger. */
public final class StrikeOfTheUtgard extends Strike {
    public static final int FIRST = 17;
    public static final int SECOND = 34;
    public static final double HALF = 48.0D;
    public static final Wave.Shape FIRST_WAVE = new Wave.Shape(1.5D, 8.6D, 1.05D, HALF, 2.4D);
    public static final Wave.Shape SECOND_WAVE = new Wave.Shape(1.5D, 10.0D, 1.05D, HALF, 2.4D);

    /** What a crescent leaves on the ground behind it. */
    public static IceSheet ice(Wave.Shape shape) {
        return new IceSheet(shape.far() - 0.4D, 92.0D, shape.half());
    }

    @Override
    public void tick(int time) {
        if (time == FIRST) {
            this.crescent(FIRST_WAVE, RunicSettings.UTGARD_FIRST.get(), 0.9D);
        } else if (time == SECOND) {
            this.crescent(SECOND_WAVE, RunicSettings.UTGARD_SECOND.get(), 1.05D);
        }
    }

    private void crescent(Wave.Shape shape, double damage, double strong) {
        ice(shape).lay(this.wielder, this.feet(), this.ahead());
        Wave.start(this.wielder, this.feet(), this.ahead(), shape, (target, away) -> {
            if (this.wielder.hit(target, damage, Wielder.Element.FROST, away.scale(0.34D * strong).add(0.0D, 0.17D, 0.0D))) {
                Frozen.slow(target, 80);
                this.wielder.tell(RunicEvent.Kind.CRESCENT_HITS, target, away, 0);
            }
        });
    }
}
