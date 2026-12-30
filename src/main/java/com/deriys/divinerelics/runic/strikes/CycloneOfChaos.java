package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Both blades circle around the player on their chains, faster and faster. With the last turn their fire flies outwards. */
public final class CycloneOfChaos extends Strike {
    public static final int BEGINS = 17;
    public static final int LAST_TURN = 58;
    public static final int ENDS = 61;
    /** How far out the blades are. */
    public static final double FAR = 3.8D;
    public static final Wave.Shape FIRE = new Wave.Shape(FAR * 0.7D, FAR + 2.6D, 0.9D, 180.0D, 2.4D);
    private static final int BETWEEN_TWO = 8;
    private static final int FIRST_ANGLE = 15;
    private static final double[] ANGLES = angles();

    private final Map<Integer, Integer> hits = new HashMap<>();
    private final Map<Integer, Integer> lastHit = new HashMap<>();

    private static double[] angles() {
        double[] angles = new double[46];
        double angle = -96.0D;
        for (int i = 0; i < angles.length; i++) {
            int tick = FIRST_ANGLE + i;
            angle += Mth.lerp(Curves.smooth((tick - 15) / 13.0D), 7.0D, 40.0D) * Mth.lerp(Curves.smooth((tick - 54) / 6.0D), 1.0D, 0.55D);
            angles[i] = angle;
        }
        return angles;
    }

    /** Where the first blade is, in degrees to the left of where the player looks. The other one is on the other side. */
    public static double angle(double tick) {
        double place = Mth.clamp(tick - FIRST_ANGLE, 0.0D, ANGLES.length - 1.001D);
        int entry = (int) place;
        return Mth.lerp(place - entry, ANGLES[entry], ANGLES[entry + 1]);
    }

    /** Left-handers do everything the other way around: -1. */
    public static double side(Player player) {
        return player.getMainArm() == HumanoidArm.LEFT ? -1.0D : 1.0D;
    }

    @Override
    public void tick(int time) {
        if (time < BEGINS || time > ENDS) {
            return;
        }
        Vec3 feet = this.feet();
        double before = angle(time - 2.4D);
        double now = angle(time - 1.2D);
        for (LivingEntity target : this.wielder.around(feet, FAR + 0.95D, 2.2D)) {
            if (time < this.lastHit.getOrDefault(target.getId(), 0) || this.hits.getOrDefault(target.getId(), 0) >= RunicSettings.CYCLONE_MOST.get()) {
                continue;
            }
            Vec3 away = Wielder.away(feet, target, this.ahead());
            double side = side(this.player);
            double angle = side * (Mth.atan2(away.x, away.z) * Mth.RAD_TO_DEG + this.act.yaw());
            for (int blade = 0; blade < 2; blade++) {
                double off = Mth.positiveModulo(angle - before - blade * 180.0D, 360.0D);
                if (off <= now - before + 6.0D) {
                    Vec3 along = Wielder.left(away).scale(side);
                    if (this.wielder.hit(target, RunicSettings.CYCLONE_TURN.get(), Wielder.Element.FIRE, away.scale(0.4D).add(along.scale(0.16D)).add(0.0D, 0.18D, 0.0D))) {
                        this.hits.merge(target.getId(), 1, Integer::sum);
                        this.lastHit.put(target.getId(), time + BETWEEN_TWO);
                        target.setSecondsOnFire(2);
                        this.wielder.tell(RunicEvent.Kind.CYCLONE_HITS, target, along, 0);
                    }
                    break;
                }
            }
        }
        if (time == LAST_TURN) {
            Wave.start(this.wielder, feet, this.ahead(), FIRE, (target, away) -> {
                if (this.wielder.hit(target, RunicSettings.CYCLONE_LAST.get(), Wielder.Element.FIRE, away.scale(0.5D).add(0.0D, 0.26D, 0.0D))) {
                    target.setSecondsOnFire(3);
                }
            });
        }
    }
}
