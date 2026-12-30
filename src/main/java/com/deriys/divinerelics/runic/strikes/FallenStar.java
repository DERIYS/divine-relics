package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.TargetArea;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.phys.Vec3;

/**
 * The hammer is thrown into the clouds and falls out of them like a star. The area below it follows somebody in front of the player until right before that. The item itself
 * stays in its slot all the time.
 */
public final class FallenStar extends Strike {
    public static final int THROWS = 15;
    public static final int STAYS = 37;
    /** How long after the area has stopped the hammer can be seen, and when it hits the ground. */
    public static final int APPEARS = 3;
    public static final int LANDS = 9;
    public static final int IS_BACK = 58;
    public static final double WIDE = 3.2D;
    public static final Wave.Shape WAVE = new Wave.Shape(0.9D, 6.6D, 0.95D, 180.0D, 3.0D);
    private static final int LOCKS = 3;
    private static final double MIDDLE = 2.6D;
    private static final int BURNS = 60;

    private final TargetArea area = new TargetArea(this, RunicEvent.Kind.STAR_AREA, RunicEvent.Kind.STAR_FALLS);

    @Override
    public void tick(int time) {
        if (time == LOCKS) {
            this.area.lock();
        } else if (time > LOCKS && time < STAYS) {
            this.area.follow(time);
        } else if (time == STAYS) {
            Vec3 place = this.area.stay();
            Vec3 ahead = this.ahead();
            Lasting.after(this.wielder, LANDS, () -> this.land(place, ahead)); // it is on its way now, whatever the player takes into the hand
        }
    }

    private void land(Vec3 place, Vec3 ahead) {
        Wave.start(this.wielder, place, ahead, WAVE, (target, away) -> {
            boolean middle = Wielder.far(place, target) < MIDDLE;
            if (this.wielder.blast(target, middle ? RunicSettings.STAR_MIDDLE.get() : RunicSettings.STAR_RING.get(), Wielder.Element.LIGHTNING, middle ? away.scale(0.42D).add(0.0D, 0.58D, 0.0D) : away.scale(0.5D).add(0.0D, 0.34D, 0.0D))) {
                this.wielder.zap(target, middle ? 50 : 24, BURNS);
                this.wielder.tell(RunicEvent.Kind.STAR_HITS, target, away, 0);
            }
        });
    }
}
