package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.HrolfFire;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.any;
import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/** What one sees of a ball of fire that King Hrolf has thrown: the ball, two lines of fire that wind round its way, and how it bursts. All of it is of one colour, from the first glow in his hands on. */
@OnlyIn(Dist.CLIENT)
public final class HrolfFireView {
    private static final double SIZE = 0.40D;
    private static final double LONGEST = 100.0D;
    /** So many ticks of its way glow behind it. */
    private static final double TAIL = 3.0D;

    /** Every ball that is drawn, and whether it has burst. */
    private static final Map<HrolfFire, Boolean> SEEN = new WeakHashMap<>();

    private HrolfFireView() {
    }

    /** Every tick of one of them on the client. */
    public static void tick(HrolfFire fire) {
        Boolean burst = SEEN.get(fire);
        if (burst == null) {
            burst = false;
            SEEN.put(fire, burst);
            fly(fire);
        }
        if (!fire.hasBurst()) {
            embers(fire.middle(1.0F), 2);
        } else if (!burst) {
            SEEN.put(fire, true);
            bursts((ClientLevel) fire.level, fire.middle(1.0F));
        }
    }

    static void draw(KingBrush brush, Vec3 place, double size) {
        brush.ball(place, size * (1.0D + 0.04D * Math.sin(brush.canvas().now() * 1.9D)), 1.0D, KingLight.FIRE);
        for (int i = 0; i < 4; i++) { // tongues that lick up along it
            double angle = i / 4.0D * Mth.TWO_PI + brush.canvas().now() * 0.25D;
            Vec3[] way = new Vec3[3];
            for (int j = 0; j < way.length; j++) {
                double radius = size * (0.9D + 0.23D * j);
                double turned = angle + 0.4D * j;
                way[j] = place.add(brush.canvas().view.left.scale(Math.cos(turned) * radius)).add(brush.canvas().view.up.scale(Math.sin(turned) * radius + 0.17D * j));
            }
            brush.line(way, 0.07D, at -> 1.0D - at, KingLight.FIRE, 0.1D);
        }
    }

    static void embers(Vec3 place, int count) {
        for (int i = 0; i < Shapes.many(count); i++) {
            Shapes.ember(place.add(any(0.22D)), new Vec3(0.02D * both(), 0.03D + 0.04D * some(), 0.02D * both()), 7.0D + 7.0D * some(), 0.05D + 0.05D * some());
        }
    }

    private static void fly(HrolfFire fire) {
        Vec3 start = fire.middle(1.0F);
        KingShapes.light(LONGEST, 0.0D, (brush, age, part) -> {
            if (fire.isRemoved() || fire.hasBurst()) {
                return;
            }
            Vec3 now = fire.middle(brush.canvas().partialTick);
            Vec3 speed = fire.getDeltaMovement();
            double flown = Math.min(TAIL, now.distanceTo(start) / Math.max(0.05D, speed.length()));
            if (speed.lengthSqr() > 1.0E-4D && flown > 0.1D) {
                Vec3[] axes = Shapes.across(speed.normalize());
                Vec3[] tail = new Vec3[5];
                for (int i = 0; i < tail.length; i++) {
                    tail[i] = now.subtract(speed.scale(flown * i / 4.0D));
                }
                brush.line(tail, 0.22D, at -> 0.8D * (1.0D - at), KingLight.FIRE, 0.2D);
                for (int thread = 0; thread < 2; thread++) {
                    Vec3[] way = new Vec3[9];
                    for (int i = 0; i < way.length; i++) {
                        double back = flown * i / 8.0D;
                        double angle = (age - back) * 1.8D + thread * Math.PI;
                        way[i] = now.subtract(speed.scale(back)).add(axes[0].scale(Math.cos(angle) * 0.34D)).add(axes[1].scale(Math.sin(angle) * 0.34D));
                    }
                    brush.line(way, 0.05D, at -> 0.9D * (1.0D - at), KingLight.FIRE, 0.2D);
                }
            }
            draw(brush, now, SIZE);
            brush.field(ground(fire, now), 3.2D, 0.5D, KingLight.FIRE);
        });
    }

    private static Vec3 ground(HrolfFire fire, Vec3 place) {
        double ground = GroundSurface.nearest(fire.level, place.x, place.z, place.y, 1, 6);
        return new Vec3(place.x, Double.isInfinite(ground) ? place.y - 1.0D : ground, place.z);
    }

    private static void bursts(ClientLevel level, Vec3 place) {
        KingShapes.hit(place, 1.35D, KingLight.FIRE);
        KingShapes.flash(place, 2.2D, 1.0D, 7.0D, KingLight.FIRE);
        embers(place, 14);
        double height = GroundSurface.nearest(level, place.x, place.z, place.y, 1, 3);
        if (Double.isInfinite(height)) {
            return; // high in the air
        }
        Vec3 foot = new Vec3(place.x, height, place.z);
        FireWheelEffects.blast(level, null, foot, 1.35D, 0.35D, Shapes.UP);
        FireWheelEffects.burn(level, foot, false);
        KingShapes.shines(foot, 4.0D, 1.0D, 12.0D, KingLight.FIRE);
        KingShapes.wall(foot, 0.4D, 2.4D, 0.7D, 9.0D, KingLight.FIRE, 1.0D, 0.0D);
        KingShapes.flames(i -> KingShapes.nearby(foot, 1.5D), 11, 0.7D, 34.0D, KingLight.FIRE);
    }
}
