package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.miniboss.hateful.HatefulFire;
import com.deriys.divinerelics.runic.Wielder;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

import static com.deriys.divinerelics.entities.client.runic.Shapes.FIRE;
import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.ember;
import static com.deriys.divinerelics.entities.client.runic.Shapes.flame;
import static com.deriys.divinerelics.entities.client.runic.Shapes.lights;
import static com.deriys.divinerelics.entities.client.runic.Shapes.many;
import static com.deriys.divinerelics.entities.client.runic.Shapes.random;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/** What one sees of the fire that runs away from the Hateful's axes: flames, embers, and burnt ground. */
@OnlyIn(Dist.CLIENT)
public final class HatefulFireView {
    /** So many flames at every place while it runs by, and as many low ones that stay as long as it hurts there. */
    private static final int FLAMES = 2;
    /** A flame that shows where it still hurts looks after so many times its life at the latest whether it is over. The server decides that, and it may be slow. */
    private static final double SLOWEST = 5.0D;

    private HatefulFireView() {
    }

    /**
     * It has run on for a tick.
     *
     * @param places where it has been in this tick
     * @param before how many places it had been at before
     * @param late   how many ticks ago that was, for somebody who has only just come
     */
    public static void runs(HatefulFire fire, List<HatefulFire.Place> places, int before, int late) {
        if (places.isEmpty() || !(fire.level instanceof ClientLevel level) || !RunicEffects.isNear(fire.position())) {
            return;
        }
        Vec3 heading = fire.heading();
        boolean stays = fire.getLasting() > 0; // the high one of her slam, otherwise one of the three tongues
        for (int i = 0; i < places.size(); i++) {
            HatefulFire.Place place = places.get(i);
            if (!place.burns()) {
                continue;
            }
            for (int j = 0; j < FLAMES; j++) {
                double life = (stays ? 15.0D + 8.0D * some() : 9.0D + 4.0D * some()) - late;
                if (life > 1.0D) {
                    flame(beside(level, place.ground(), heading), life, (stays ? 1.35D : 1.15D) * (0.5D + 0.6D * some()), 0.6D);
                }
                if (stays) {
                    burnsOn(fire, place, beside(level, place.ground(), heading));
                }
            }
            if ((before + i) % HatefulFire.STEPS == 1) { // once for every tick of its way, from the first place that burns on
                FireWheelEffects.burn(level, place.ground(), some() < 0.5D);
            }
        }
        HatefulFire.Place last = places.get(places.size() - 1);
        if (late > 0 || !last.burns()) {
            return;
        }
        Vec3 place = last.ground();
        for (int i = 0; i < many(4.0D); i++) {
            ember(place.add(both() * 0.5D, 0.3D + 0.6D * some(), both() * 0.4D), heading.scale(0.12D).add(both() * 0.05D, 0.08D + 0.12D * some(), 0.0D), 8.0D + 10.0D * some(), 0.05D + 0.05D * some());
        }
        if (fire.getAge() % 2 == 0) {
            HatefulShow.rubble(place, 2, 0.2D, 0.28D, 0.09D);
            lights(place, 2.2D, FIRE, 12.0D, 0.6D);
        }
    }

    /** Somewhere on the ground near this place, but not beside a narrow bridge in the air. */
    private static Vec3 beside(ClientLevel level, Vec3 place, Vec3 heading) {
        Vec3 near = place.add(Wielder.left(heading).scale(both() * 0.55D)).add(heading.scale(both() * 0.2D));
        double ground = GroundSurface.nearest(level, near.x, near.z, near.y, 1, 1);
        return Double.isInfinite(ground) ? place : new Vec3(near.x, ground, near.z);
    }

    /** A low flame that is there as long as the ground hurts, no longer and no shorter. */
    private static void burnsOn(HatefulFire fire, HatefulFire.Place place, Vec3 foot) {
        double height = 0.5D + 0.3D * some();
        int shift = random().nextInt(100);
        RunicEffects.solid(fire.getLasting() * SLOWEST, 0.0D, (canvas, age, part) -> {
            double left = fire.isRemoved() ? 0.0D : place.since() + fire.getLasting() - fire.getAge() - canvas.partialTick;
            if (left > 0.0D) {
                double grown = Curves.smooth(age / 2.5D) * Curves.smooth(left / 5.0D);
                canvas.flame(foot, 0.45D * (0.7D + 0.3D * grown), height * (0.45D + 0.55D * grown), 0.55D + 0.4D * grown, shift);
            }
        });
    }
}
