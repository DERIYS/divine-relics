package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Frozen;
import com.deriys.divinerelics.runic.IceSheet;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** The axe is held up, and a blizzard rages around the player. When it lets go, everything flies outwards. */
public final class BreathOfThamur extends Strike {
    public static final int BEGINS = 19;
    public static final int LETS_GO = 97;
    public static final double REACH = 7.5D;
    public static final Wave.Shape GUST = new Wave.Shape(1.2D, REACH, 1.2D, 180.0D, 5.0D);
    public static final IceSheet ICE = IceSheet.round(5.6D, 132.0D);
    private static final int PULSE = 10;
    private static final double SWIRL = 0.034D;
    /** With the sixth blow of the storm somebody freezes solid. */
    private static final int COLD_ENOUGH = 6;
    private static final int FREEZES = 50;

    private final Map<Integer, Integer> cold = new HashMap<>();

    @Override
    public void tick(int time) {
        if (time == BEGINS) {
            ICE.lay(this.wielder, this.feet(), this.ahead());
        }
        if (time >= BEGINS && time < LETS_GO) {
            for (LivingEntity target : this.wielder.around(this.feet(), REACH, 5.0D)) {
                Vec3 away = Wielder.away(this.feet(), target, this.ahead());
                Vec3 around = new Vec3(-away.z, 0.0D, away.x);
                if (!Frozen.isFrozen(target) && !isHeavy(target)) {
                    Wielder.push(target, around.scale(SWIRL));
                }
                if ((time - BEGINS) % PULSE == PULSE / 2 && this.wielder.hit(target, RunicSettings.BREATH_STORM.get(), Wielder.Element.FROST, Vec3.ZERO)) {
                    Frozen.slow(target, 40);
                    if (this.cold.merge(target.getId(), 1, Integer::sum) == COLD_ENOUGH) {
                        this.wielder.freeze(target, FREEZES);
                    }
                    this.wielder.tell(RunicEvent.Kind.STORM_HITS, target, around, 0);
                }
            }
        } else if (time == LETS_GO) {
            Wave.start(this.wielder, this.feet(), this.ahead(), GUST, (target, away) -> {
                if (this.wielder.hit(target, RunicSettings.BREATH_GUST.get(), Wielder.Element.FROST, away.scale(0.6D).add(0.0D, 0.32D, 0.0D))) {
                    Frozen.slow(target, 60);
                    this.wielder.tell(RunicEvent.Kind.GUST_HITS, target, away, 0);
                }
            });
        }
    }
}
