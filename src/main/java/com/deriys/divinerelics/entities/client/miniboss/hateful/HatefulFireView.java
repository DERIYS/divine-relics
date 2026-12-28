package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.miniboss.hateful.HatefulFire;
import com.deriys.divinerelics.runic.Wielder;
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
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/** What one sees of the fire that runs away from the Hateful's axes: flames, embers, and burnt ground. */
@OnlyIn(Dist.CLIENT)
public final class HatefulFireView {
    /** A fire that burns longer than this is the high one of her slam, otherwise one of the three tongues. */
    private static final int LONG = 20;
    /** Its flames can be seen for at least so many ticks, however short the ground is set to burn. */
    private static final double SHORTEST = 8.0D;
    /** So many for every tick of its way. */
    private static final int FLAMES = 6;

    private HatefulFireView() {
    }

    /**
     * It has run on for a tick.
     *
     * @param places where it has been in this tick
     * @param late   how many ticks ago that was, for somebody who has only just come
     */
    public static void runs(HatefulFire fire, List<HatefulFire.Place> places, int late) {
        if (places.isEmpty() || places.get(places.size() - 1).way() < HatefulFire.FIRST || !(fire.level instanceof ClientLevel level) || !RunicEffects.isNear(fire.position())) {
            return;
        }
        Vec3 place = places.get(places.size() - 1).ground();
        Vec3 heading = fire.heading();
        boolean high = fire.getLasting() > LONG;
        double height = high ? 1.35D : 1.15D;
        FireWheelEffects.burn(level, place, some() < 0.5D);
        for (int i = 0; i < FLAMES; i++) {
            burns(level, beside(place, heading), (high ? 15.0D + 8.0D * some() : Math.max(SHORTEST, fire.getLasting()) + 3.0D * some()) - late, height * (0.5D + 0.6D * some()), 0.6D);
        }
        for (int i = 0; high && i < 3; i++) { // as long as it hurts, it can be seen
            burns(level, beside(place, heading), fire.getLasting() + 3.0D * both() - late, 0.5D + 0.3D * some(), 0.45D);
        }
        if (late > 0) {
            return;
        }
        for (int i = 0; i < many(4.0D); i++) {
            ember(place.add(both() * 0.5D, 0.3D + 0.6D * some(), both() * 0.4D), heading.scale(0.12D).add(both() * 0.05D, 0.08D + 0.12D * some(), 0.0D), 8.0D + 10.0D * some(), 0.05D + 0.05D * some());
        }
        if (fire.getAge() % 2 == 0) {
            HatefulShow.rubble(place, 2, 0.2D, 0.28D, 0.09D);
            lights(place, 2.2D, FIRE, 12.0D, 0.6D);
        }
    }

    private static Vec3 beside(Vec3 place, Vec3 heading) {
        return place.add(Wielder.left(heading).scale(both() * 0.55D)).add(heading.scale(both() * 0.5D));
    }

    private static void burns(ClientLevel level, Vec3 place, double life, double height, double width) {
        if (life > 1.0D) {
            flame(Wielder.onGround(level, place), life, height, width);
        }
    }
}
