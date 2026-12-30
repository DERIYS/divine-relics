package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.RunicSpears;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Eight quick stabs, every second of which leaves a spear, and one great thrust. */
public final class ThrustOfAThousandSoldiers extends Strike {
    public static final int LAST = 46;
    /** When each stab hits. */
    private static final int[] STABS = {11, 14, 17, 21, 24, 27, 30, 33};
    private static final double REACH = 3.8D;
    private static final double LAST_REACH = 4.2D;
    private static final double GENEROUS = 0.45D;

    /** Which stab this is, from 0 on, or -1. */
    public static int stab(int time) {
        for (int i = 0; i < STABS.length; i++) {
            if (STABS[i] == time) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void tick(int time) {
        int stab = stab(time);
        if (stab < 0 && time != LAST) {
            return;
        }
        LivingEntity target = BladesTargets.aim(this.player, time == LAST ? LAST_REACH : REACH, GENEROUS);
        if (target == null) {
            return;
        }
        Vec3 look = this.player.getLookAngle();
        if (time == LAST) {
            this.wielder.tell(RunicEvent.Kind.LAST_THRUST_HITS, target, look, 0);
            this.wielder.hit(target, RunicSettings.THRUST_LAST.get(), Wielder.Element.WIND, new Vec3(look.x * 0.85D, 0.3D, look.z * 0.85D));
        } else if (this.wielder.hit(target, RunicSettings.THRUST_STAB.get(), Wielder.Element.WIND, new Vec3(look.x * 0.03D, 0.02D, look.z * 0.03D))) {
            this.wielder.tell(RunicEvent.Kind.STAB_HITS, target, look, stab);
            if (stab % 2 == 1) {
                Vec3 way = look.add(this.wielder.both() * 0.32D, -0.1D + this.wielder.both() * 0.22D, this.wielder.both() * 0.32D).normalize();
                RunicSpears.stick(this.wielder, this.weapon, target, way);
            }
        }
    }
}
