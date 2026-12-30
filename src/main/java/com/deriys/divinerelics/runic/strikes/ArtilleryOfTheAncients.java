package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.RunicSpears;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.TargetArea;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The spear is hurled into the sky and comes back as many. The area locks on somebody in front of the player and goes with them until the first spear falls; from then on it
 * stays where it is. The last spears stay standing.
 */
public final class ArtilleryOfTheAncients extends Strike {
    public static final int LOCKS = 3;
    public static final int THROWS = 19;
    public static final int STAYS = 31;
    public static final int IS_BACK = 34;
    public static final double WIDE = 3.8D;
    /** How long a spear can be seen falling. */
    public static final int FALLS = 11;
    private static final int SPEARS = 44;
    private static final double PACE = 1.12D;
    private static final double HITS_WITHIN = 1.1D;

    private final TargetArea area = new TargetArea(this, RunicEvent.Kind.AREA, RunicEvent.Kind.AREA_STAYS);
    private Vec3 place = Vec3.ZERO;
    private final Map<Integer, Integer> hits = new HashMap<>();

    @Override
    public void tick(int time) {
        if (time == LOCKS) {
            this.area.lock();
        } else if (time > LOCKS && time < STAYS) {
            this.area.follow(time);
        } else if (time == STAYS) {
            this.place = this.area.stay();
            this.rain(this.weapon);
        }
    }

    private void rain(ItemStack spear) {
        Vec3 ahead = this.ahead();
        int stay = Math.min(SPEARS / 2, RunicSettings.SPEARS_LEFT.get());
        for (int i = 0; i < SPEARS; i++) {
            int number = i;
            Lasting.after(this.wielder, (int) Math.round(i * PACE), () -> this.fall(spear, ahead, number, stay));
        }
    }

    /** Every second spear goes for somebody in the area, the others come down anywhere. The last ones of those stay standing, evenly spread. */
    private void fall(ItemStack spear, Vec3 ahead, int number, int stay) {
        List<LivingEntity> near = this.wielder.around(this.place, WIDE);
        int left = SPEARS - 1 - number;
        boolean stays = number % 2 == 1 && left / 2 < stay;
        Vec3 to;
        if (stays) {
            double angle = left / 2 * Mth.TWO_PI / stay + 0.4D;
            to = this.place.add(new Vec3(Math.cos(angle), 0.0D, Math.sin(angle)).scale(WIDE * (left / 2 % 2 == 1 ? 0.45D : 0.8D)));
        } else if (number % 2 == 0 && !near.isEmpty()) {
            to = near.get(number / 2 % near.size()).position().add(this.wielder.both() * 0.45D, 0.0D, this.wielder.both() * 0.45D);
        } else {
            double angle = Mth.TWO_PI * this.wielder.random().nextDouble();
            to = this.place.add(new Vec3(Math.cos(angle), 0.0D, Math.sin(angle)).scale(WIDE * 0.95D * Math.sqrt(this.wielder.random().nextDouble())));
        }
        Vec3 ground = this.wielder.onGround(to);
        Vec3 way = new Vec3(this.wielder.both() * 0.1D + ahead.x * 0.14D, -1.0D, this.wielder.both() * 0.1D + ahead.z * 0.14D).normalize();
        this.wielder.tell(RunicEvent.Kind.SPEAR_FALLS, ground, way, stays ? 1 : 0);
        Lasting.after(this.wielder, FALLS, () -> this.land(spear, ground, way, stays));
    }

    private void land(ItemStack spear, Vec3 place, Vec3 way, boolean stays) {
        for (LivingEntity target : this.wielder.around(place, HITS_WITHIN)) {
            if (this.hits.getOrDefault(target.getId(), 0) < RunicSettings.ARTILLERY_MOST.get()
                    && this.wielder.hit(target, RunicSettings.ARTILLERY_SPEAR.get(), Wielder.Element.WIND, new Vec3(0.0D, 0.13D, 0.0D))) {
                this.hits.merge(target.getId(), 1, Integer::sum);
                this.wielder.tell(RunicEvent.Kind.SPEAR_HITS, target, Vec3.ZERO, 0);
            }
        }
        if (stays) {
            RunicSpears.plant(this.wielder, spear, place, way);
        }
    }
}
