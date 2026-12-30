package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Both blades fly far out to the sides and are torn together in front of the player. What is in between is crushed, and burning pieces rain down all around. */
public final class NemeanCrush extends Strike {
    public static final int SPREAD = 12;
    public static final int CRUSHES = 35;
    public static final double AHEAD = 3.3D;
    public static final double WIDE = 3.6D;
    private static final int PIECES = 8;

    @Override
    public void tick(int time) {
        if (time != CRUSHES) {
            return;
        }
        Vec3 place = this.groundAhead(AHEAD);
        Vec3 ahead = this.ahead();
        for (LivingEntity target : this.wielder.around(place, WIDE)) {
            Vec3 push = Wielder.away(place, target, ahead).scale(0.38D).add(ahead.scale(0.16D)).add(0.0D, 0.6D, 0.0D);
            if (this.wielder.blast(target, RunicSettings.NEMEAN_CRUSH.get(), Wielder.Element.FIRE, push)) {
                target.setSecondsOnFire(4);
            }
        }
        for (int i = 0; i < PIECES; i++) {
            double angle = (i + 0.5D * this.wielder.random().nextDouble()) / PIECES * Mth.TWO_PI;
            double far = 3.0D + 2.8D * this.wielder.random().nextDouble();
            Vec3 to = this.wielder.onGround(this.wielder.untilWall(place, place.add(Math.cos(angle) * far, 0.0D, Math.sin(angle) * far)));
            int flies = 21 + this.wielder.random().nextInt(12);
            this.wielder.tell(RunicEvent.Kind.PIECE_FLIES, place, to, flies);
            Lasting.after(this.wielder, flies, () -> this.land(to));
        }
    }

    private void land(Vec3 place) {
        for (LivingEntity target : this.wielder.around(place, 1.2D)) {
            if (this.wielder.blast(target, RunicSettings.NEMEAN_PIECE.get(), Wielder.Element.FIRE, new Vec3(0.0D, 0.18D, 0.0D))) {
                target.setSecondsOnFire(2);
            }
        }
    }
}
