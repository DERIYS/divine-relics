package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Frozen;
import com.deriys.divinerelics.runic.IceField;
import com.deriys.divinerelics.runic.IceSheet;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.phys.Vec3;

/**
 * The axe comes down: everybody around that place freezes in the air. Then it is torn out of the ground, and a second wave throws them all away. Both leave spikes of ice.
 */
public final class IvaldisAnvil extends Strike {
    public static final int SLAMS = 25;
    public static final int PULLS = 47;
    public static final Wave.Shape FIRST_WAVE = new Wave.Shape(0.9D, 5.2D, 1.0D, 180.0D, 2.4D);
    public static final Wave.Shape SECOND_WAVE = new Wave.Shape(0.8D, 6.4D, 1.15D, 180.0D, 6.0D);
    public static final IceSheet FIRST_ICE = IceSheet.round(5.1D, 150.0D);
    public static final IceSheet SECOND_ICE = IceSheet.round(7.0D, 196.0D);
    private static final int FREEZES = 70;
    private static final int HANGS = 30;
    private static final double CLOSE = 2.0D;
    /** How far in front of the player the axe hits the ground. The ice grows from there, and both waves begin there. */
    public static final double AHEAD = 1.35D;

    private Vec3 place = Vec3.ZERO;

    @Override
    public void tick(int time) {
        if (time == SLAMS) {
            this.place = this.groundAhead(AHEAD);
            FIRST_ICE.lay(this.wielder, this.place, this.ahead());
            IceField.grow(this.wielder, this.place, this.act.yaw(), false);
            Wave.start(this.wielder, this.place, this.ahead(), FIRST_WAVE, (target, away) -> {
                if (this.wielder.hit(target, RunicSettings.ANVIL_SLAM.get(), Wielder.Element.FROST, away.scale(0.1D).add(0.0D, 0.5D, 0.0D))) {
                    this.wielder.freeze(target, FREEZES);
                    this.wielder.hang(target, HANGS);
                    this.wielder.tell(RunicEvent.Kind.ANVIL_HITS, target, away, 0);
                }
            });
        } else if (time == PULLS) {
            SECOND_ICE.lay(this.wielder, this.place, this.ahead());
            IceField.grow(this.wielder, this.place, this.act.yaw(), true);
            Wave.start(this.wielder, this.place, this.ahead(), SECOND_WAVE, (target, away) -> {
                this.wielder.breakIce(target, 16);
                // Whoever stands between the player and the axe would fly right over the player otherwise.
                Vec3 thrown = Wielder.far(this.feet(), target) < CLOSE ? Wielder.away(this.feet(), target, away) : away;
                if (this.wielder.hit(target, RunicSettings.ANVIL_WAVE.get(), Wielder.Element.FROST, thrown.scale(0.86D).add(0.0D, 0.44D, 0.0D))) {
                    Frozen.slow(target, 70);
                    this.wielder.tell(RunicEvent.Kind.ANVIL_WAVE_HITS, target, thrown, 0);
                }
            });
        }
    }
}
