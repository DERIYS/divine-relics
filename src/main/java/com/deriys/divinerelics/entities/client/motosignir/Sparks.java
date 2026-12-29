package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The blow itself: a flash where the prongs are struck, a few rays, and sparks of hot metal. */
@OnlyIn(Dist.CLIENT)
final class Sparks {
    static final double LIFE = 14.0D;
    private static final int COUNT = 9;
    private static final double DRAG = 0.88D;

    private record Ray(Vec3 way, double length) {
    }

    private record Spark(Vec3 way, double speed, double life) {
        private Vec3 at(double age) {
            return this.way.scale(this.speed * (1.0D - Math.pow(DRAG, age)) / (1.0D - DRAG)).subtract(0.0D, 0.018D * age * age, 0.0D);
        }
    }

    private final double size;
    private final double flash;
    private final Ray[] rays;
    private final Spark[] sparks;

    /**
     * @param size  compared with what others see
     * @param flash how many ticks the light in the middle lasts
     */
    Sparks(double size, double flash) {
        RandomSource random = BladesFire.random();
        int count = (int) Math.ceil(COUNT * BladesFire.amount());
        this.size = size;
        this.flash = flash;
        this.rays = new Ray[count];
        this.sparks = new Spark[count];
        for (int i = 0; i < count; i++) {
            this.rays[i] = new Ray(new Vec3(random.nextDouble() - 0.5D, random.nextDouble() - 0.38D, random.nextDouble() - 0.5D).normalize(), (0.35D + 0.75D * random.nextDouble()) * size);
            this.sparks[i] = new Spark(new Vec3(random.nextDouble() - 0.5D, 0.15D + 0.6D * random.nextDouble(), random.nextDouble() - 0.5D).normalize(), (0.13D + 0.14D * random.nextDouble()) * size, 8.0D + 6.0D * random.nextDouble());
        }
    }

    /** @param age since the strike, in ticks */
    void draw(GoldBrush brush, Vec3 place, double age) {
        double part = age / this.flash;
        if (age < 0.0D) {
            return;
        }
        if (part < 1.0D) {
            brush.glow(place, 0.55D * this.size * (0.6D + 0.5D * part), GoldBrush.AMBER, 0.7D * (1.0D - part));
            brush.square(place, 0.075D * this.size * (1.0D - part * part), GoldBrush.PALE, 1.0D);
            double out = Curves.smooth(part * 1.3D);
            for (int i = 0; i < this.rays.length; i++) {
                Ray ray = this.rays[i];
                brush.ray(place.add(ray.way.scale(ray.length * out * 0.45D)), place.add(ray.way.scale(ray.length * (0.25D + 0.9D * out))), 0.020D * (1.0D - 0.6D * part) * this.size, i % 3 == 0 ? GoldBrush.PALE : GoldBrush.GOLD,
                        1.0D - part * part);
            }
        }
        for (int i = 0; i < this.sparks.length; i++) {
            Spark spark = this.sparks[i];
            double over = age / spark.life;
            if (over < 1.0D) {
                brush.ray(place.add(spark.at(Math.max(0.0D, age - 1.1D))), place.add(spark.at(age + 0.2D)), 0.014D * this.size, i % 2 == 0 ? GoldBrush.PALE : GoldBrush.GOLD, 1.0D - over * over);
            }
        }
    }
}
