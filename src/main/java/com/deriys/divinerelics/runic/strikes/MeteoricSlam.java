package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Both blades are flung over the head and stick in the ground behind the player. Stones come loose in front and rise, glowing hotter and hotter; when the blades are torn out
 * and heaved back over the head, they hit whoever stands behind once more, and when they hit the ground in front, the stones fall.
 */
public final class MeteoricSlam extends Strike {
    public static final int STICKS = 16;
    public static final int HEAVES = 38;
    private static final int TEARS_OUT = HEAVES + 1;
    public static final int SLAMS = 46;
    public static final double BEHIND = 3.5D;
    public static final double APART = 1.3D;
    public static final double SLAMS_AHEAD = 1.45D;
    /** How long a stone falls. */
    public static final int FALLS = 5;
    private static final int STONES = 13;
    private static final double REACH = 10.5D;
    private static final double HALF = 75.0D;
    private static final double FINDS = 3.2D;
    private static final double METEOR = 1.8D;

    private final Map<Integer, Integer> burned = new HashMap<>();

    /** Where one of the blades sticks behind the player: -1 for the right one, 1 for the left one. */
    public static Vec3 bladeBehind(Vec3 feet, Vec3 ahead, int side) {
        return feet.add(Wielder.left(ahead).scale(side * APART)).subtract(ahead.scale(BEHIND));
    }

    @Override
    public void tick(int time) {
        Vec3 ahead = this.ahead();
        if (time == STICKS) {
            for (int side = -1; side <= 1; side += 2) {
                for (LivingEntity target : this.wielder.around(this.behind(side), 1.5D)) { // they do not get far: the blades are still there
                    this.blade(target, Wielder.away(this.behind(side), target, ahead).scale(0.08D).add(0.0D, 0.16D, 0.0D));
                }
            }
            this.loosen(ahead);
        } else if (time == TEARS_OUT) {
            this.tearOut(ahead);
        } else if (time == SLAMS) {
            Vec3 place = this.groundAhead(SLAMS_AHEAD);
            for (LivingEntity target : this.wielder.around(place, 2.4D)) {
                this.blade(target, Wielder.away(place, target, ahead).scale(0.3D).add(0.0D, 0.26D, 0.0D));
            }
        }
    }

    private Vec3 behind(int side) {
        return this.wielder.onGround(this.untilWall(bladeBehind(Vec3.ZERO, this.ahead(), side)));
    }

    /** The blades come out of the ground again, and whoever stands there or between them and the player is thrown away. */
    private void tearOut(Vec3 ahead) {
        Vec3 feet = this.feet();
        Set<LivingEntity> targets = new LinkedHashSet<>();
        for (int side = -1; side <= 1; side += 2) {
            Vec3 place = this.behind(side);
            targets.addAll(this.wielder.around(place, 1.9D));
            targets.addAll(this.wielder.around(place.lerp(feet, 0.5D), 1.1D));
        }
        for (LivingEntity target : targets) {
            Vec3 away = Wielder.away(feet, target, ahead.scale(-1.0D));
            if (away.dot(ahead) < 0.0D && this.blade(target, away.scale(0.55D).add(0.0D, 0.34D, 0.0D))) {
                this.wielder.tell(RunicEvent.Kind.BLADES_TEAR, target, away, 0);
            }
        }
    }

    private boolean blade(LivingEntity target, Vec3 push) {
        boolean hurt = this.wielder.hit(target, RunicSettings.METEORIC_BLADES.get(), Wielder.Element.FIRE, push);
        if (hurt) {
            target.setSecondsOnFire(2);
        }
        return hurt;
    }

    /** The stones come out of the ground where enemies are in front of the player, and in between. */
    private void loosen(Vec3 ahead) {
        Vec3 feet = this.feet();
        List<LivingEntity> targets = this.wielder.around(feet, REACH, 4.0D).stream().filter(target -> Wielder.far(feet, target) < 1.5D
                || Wielder.away(feet, target, ahead).dot(ahead) > Math.cos(HALF * Mth.DEG_TO_RAD)).toList();
        for (int i = 0; i < STONES; i++) {
            LivingEntity target = targets.isEmpty() || i % (targets.size() * 2) >= targets.size() ? null : targets.get(i % (targets.size() * 2));
            Vec3 place;
            if (target != null) {
                place = target.position().add(this.wielder.both() * 1.1D, 0.0D, this.wielder.both() * 1.1D);
            } else {
                double angle = ((i * 0.618D + 0.13D) % 1.0D - 0.5D) * 2.0D * HALF * Mth.DEG_TO_RAD;
                double far = 3.2D + 6.2D * Math.sqrt((i * 0.381D + 0.2D) % 1.0D);
                place = this.untilWall(ahead.scale(Math.cos(angle) * far).add(Wielder.left(ahead).scale(Math.sin(angle) * far)));
            }
            Vec3 ground = this.wielder.onGround(place);
            double high = 5.6D + 2.4D * this.wielder.random().nextDouble();
            double large = 0.44D + 0.34D * this.wielder.random().nextDouble();
            int number = i;
            this.wielder.tell(RunicEvent.Kind.STONE_RISES, ground, new Vec3(high, large, 1.0D + this.wielder.random().nextInt(6)), number);
            Lasting.after(this.wielder, SLAMS - STICKS + 2 + (int) Math.round(i * 2.3D), () -> this.fall(ground, number));
        }
    }

    /** It goes for the nearest one below. */
    private void fall(Vec3 from, int number) {
        LivingEntity nearest = this.wielder.around(from, FINDS, 4.0D).stream().filter(target -> this.burned.getOrDefault(target.getId(), 0) < RunicSettings.METEORIC_MOST.get())
                .min((a, b) -> Double.compare(Wielder.far(from, a), Wielder.far(from, b))).orElse(null);
        Vec3 to = nearest == null ? from : this.wielder.onGround(nearest.position().add(this.wielder.both() * 0.5D, 0.0D, this.wielder.both() * 0.5D));
        this.wielder.tell(RunicEvent.Kind.STONE_FALLS, to, Vec3.ZERO, number);
        Lasting.after(this.wielder, FALLS, () -> this.land(to));
    }

    private void land(Vec3 place) {
        for (LivingEntity target : this.wielder.around(place, METEOR)) {
            Vec3 away = Wielder.away(place, target, this.ahead());
            if (this.burned.getOrDefault(target.getId(), 0) < RunicSettings.METEORIC_MOST.get()
                    && this.wielder.blast(target, RunicSettings.METEORIC_METEOR.get(), Wielder.Element.FIRE, away.scale(0.22D).add(0.0D, 0.32D, 0.0D))) {
                this.burned.merge(target.getId(), 1, Integer::sum);
                target.setSecondsOnFire(3);
            }
        }
    }
}
