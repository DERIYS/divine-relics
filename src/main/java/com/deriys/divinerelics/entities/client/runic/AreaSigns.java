package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.TargetArea;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.around;

/** The signs on the ground where something will come down out of the sky: rings, and arrows that point to the middle as long as the area still moves. */
@OnlyIn(Dist.CLIENT)
final class AreaSigns {
    /** No area moves for so many ticks. One that still does belongs to an attack that was broken off. */
    private static final int OLD = 42;

    /** The area of one player, on this client. */
    private static final class Area {
        private LivingEntity target;
        private Vec3 place;
        private Vec3 before;
        private boolean stays;
        private int age;
    }

    private final Map<Player, Area> areas = new WeakHashMap<>();
    private final double wide;
    private final int life;
    private final int light;
    private final int ring;
    private final int otherRing;

    AreaSigns(double wide, int life, int light, int ring, int otherRing) {
        this.wide = wide;
        this.life = life;
        this.light = light;
        this.ring = ring;
        this.otherRing = otherRing;
    }

    /** The server says where it is, and whether it stays there. */
    void hear(Player player, RunicEvent event, boolean stays, @Nullable LivingEntity target) {
        Area area = this.areas.get(player);
        if (area == null || area.stays || area.age > OLD && !stays) {
            if (stays) {
                return;
            }
            area = new Area();
            area.place = event.place();
            area.before = event.place();
            this.areas.put(player, area);
            this.show(area);
        }
        area.target = target;
        if (stays) {
            area.stays = true;
            area.place = event.place();
        } else if (target == null) {
            area.place = event.place();
        }
    }

    void forget() {
        this.areas.clear();
    }

    /** Where it is right now, or {@code null} if there is none. */
    @Nullable
    Vec3 of(Player player) {
        Area area = this.areas.get(player);
        return area == null ? null : area.place;
    }

    private void show(Area area) {
        RunicEffects.every(this.life + 5, age -> {
            area.age = age;
            area.before = area.place;
            if (!area.stays && area.target != null && area.target.isAlive()) {
                area.place = area.place.lerp(RunicEffects.onGround(area.target.position()), TargetArea.FOLLOWS);
            }
        });
        float[] flat = new float[24];
        RunicEffects.light(this.life, 0.0D, (canvas, age, part) -> {
            Vec3 middle = area.before.lerp(area.place, canvas.partialTick);
            double now = canvas.now();
            double strong = Curves.smooth(age / 10.0D) * Curves.smooth((1.0D - part) * 4.0D);
            canvas.shine(middle, this.wide * 1.25D, area.stays ? RunicEffects.heights(middle, this.wide * 1.25D) : flat, this.light, 0.26D * strong * (area.stays ? 1.0D : 0.55D + 0.25D * Math.sin(now * 0.8D)));
            for (int k = 0; k < 3; k++) {
                Vec3[] points = new Vec3[17];
                for (int i = 0; i < points.length; i++) {
                    points[i] = canvas.ground(middle.add(around(now * 0.15D + k * Mth.TWO_PI / 3.0D + i / 16.0D * 1.45D).scale(this.wide)), middle.y).add(0.0D, 0.08D, 0.0D);
                }
                canvas.ribbon(points, 0.045D, k % 2 == 1 ? this.otherRing : this.ring, 0.8D * strong, false);
            }
            for (int k = 0; !area.stays && k < 4; k++) {
                Vec3 out = around(k * Mth.TWO_PI / 4.0D - now * 0.10D);
                double inner = this.wide * (0.42D + 0.05D * Math.sin(now * 0.5D));
                canvas.dart(canvas.ground(middle.add(out.scale(inner + 0.7D)), middle.y).add(0.0D, 0.09D, 0.0D), canvas.ground(middle.add(out.scale(inner)), middle.y).add(0.0D, 0.09D, 0.0D), 0.07D, this.light, 0.9D * strong);
            }
        });
    }
}
