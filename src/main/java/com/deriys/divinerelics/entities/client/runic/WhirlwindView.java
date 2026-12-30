package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.runic.Whirlwind;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** The whirlwind of the Finger of Ruin. */
@OnlyIn(Dist.CLIENT)
final class WhirlwindView {
    private static final int LASTS = Whirlwind.LASTS;
    private static final double HIGH = 6.8D;

    /** One on this client. The server says every now and then where it really is. */
    private static final class Whirl {
        private Vec3 place;
        private Vec3 before;
        private final Vec3 ahead;
        private double pace = Whirlwind.SLOW_START;

        private Whirl(Vec3 place, Vec3 ahead) {
            this.place = place;
            this.before = place;
            this.ahead = ahead;
        }

        private Vec3 at(float partialTick) {
            return this.before.lerp(this.place, partialTick);
        }
    }

    /**
     * A thin line that winds round it, and goes up with the wind again and again.
     *
     * @param start  where on its way up it begins, from 0 to 1
     * @param turned at which angle it begins, and {@code speed} by how much it turns in a tick
     * @param length how far round it reaches, as an angle
     */
    private record Line(double start, double turned, double speed, double length, double width, int color) {
    }

    /** The same, but a broad band of air. */
    private record Veil(double start, double turned, double speed, double seed) {
    }

    /** A lump of earth that is carried up. */
    private record Stone(double start, double turned, double speed, double size, double seed) {
    }

    private final Map<Player, Whirl> whirls = new WeakHashMap<>();

    /** It breaks out of the ground. */
    void begin(Player player, Vec3 place, Vec3 ahead) {
        RunicEffects.shake(place, 0.95D);
        RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 0.8D, 1.0D);
        RunicEffects.sound(place, SoundEvents.TRIDENT_RIPTIDE_3, 1.0D, 0.7D);
        crown(place, Tone.WIND, 80, 3.6D, 1.25D, 0.3D, 0.05D, 1.5D, 13.0D);
        windRing(place.add(0.0D, 0.12D, 0.0D), UP, 0.3D, 3.4D, 11.0D, 0.0D, AIR);
        windRing(place.add(0.0D, 1.2D, 0.0D), UP, 0.3D, 2.4D, 10.0D, 2.0D, AIR);
        windBall(place.add(0.0D, 1.0D, 0.0D), 1.8D, 12.0D, 12);
        flare(place.add(0.0D, 1.0D, 0.0D), 3.4D, SUN, 9.0D, 1.0D);
        lights(place, 4.8D, SUN, 18.0D, 1.0D);
        puffs(place, 18, 0.22D);
        stones(place, 14, 0.2D);
        ResourceLocation earth = earthAt(place);
        lumps(place, 14, 0.26D, 0.52D, 0.14D, 0.6D, earth);
        for (int i = 0; i < many(30.0D); i++) {
            RunicEffects.dash(place.add(both() * 0.4D, 0.2D, both() * 0.4D), new Vec3(both() * 0.10D + ahead.x * 0.05D, 0.35D + 0.45D * some(), both() * 0.10D + ahead.z * 0.05D), Tone.WIND.color(i), 14.0D, 0.0D, 0.86D, 0.02D, 2.4D, 0.03D);
        }
        Whirl whirl = new Whirl(place, ahead);
        this.whirls.put(player, whirl);
        this.show(whirl, earth);
    }

    /** The server says where it is by now. */
    void isAt(Player player, Vec3 place) {
        Whirl whirl = this.whirls.get(player);
        if (whirl != null) {
            double off = whirl.place.distanceTo(place);
            whirl.place = off > 3.0D ? place : whirl.place.lerp(place, 0.4D);
            whirl.pace = off > 0.4D ? Whirlwind.HELD_UP : whirl.pace; // somebody heavy stands in its way
        }
    }

    /** How wide it is so high above the ground. */
    private static double wide(double height) {
        return 0.40D + 0.30D * Math.pow(height, 1.18D);
    }

    /** How much of it is there, from 0 to 1. */
    private static double grown(double age) {
        return Curves.smooth(age / 8.0D) * Curves.smooth((LASTS - age) / 14.0D);
    }

    /** How high the wind has carried something, again and again from the ground to the top. */
    private static double rising(double start, double age) {
        return (start + age * 0.005D) % 1.0D;
    }

    private void show(Whirl whirl, ResourceLocation earth) {
        Line[] lines = new Line[40];
        for (int i = 0; i < lines.length; i++) {
            double kind = some();
            lines[i] = new Line((i + 0.5D) / lines.length, some() * Mth.TWO_PI, 0.32D + 0.26D * some(), 1.2D + 1.7D * some(), 0.022D + 0.036D * some(), kind < 0.2D ? GOLD : kind < 0.5D ? PURE : AIR);
        }
        Veil[] veils = new Veil[9];
        for (int i = 0; i < veils.length; i++) {
            veils[i] = new Veil((i + 0.4D) / veils.length, some() * Mth.TWO_PI, 0.36D + 0.2D * some(), some() * 60.0D);
        }
        Stone[] stones = new Stone[12];
        for (int i = 0; i < stones.length; i++) {
            stones[i] = new Stone(some(), some() * Mth.TWO_PI, 0.22D + 0.2D * some(), 0.10D + 0.12D * some(), some());
        }
        RunicEffects.solid(LASTS, 0.0D, (canvas, age, part) -> {
            Vec3 middle = whirl.at(canvas.partialTick);
            double grown = grown(age);
            double near = near(canvas, middle);
            for (Stone stone : stones) {
                double height = (stone.start + age * 0.006D) % 1.0D * HIGH * 0.75D * grown + 0.15D;
                Vec3 out = around(stone.turned + age * stone.speed).scale(wide(height) * 1.05D);
                lump(canvas, middle.add(out).add(0.0D, height, 0.0D), stone.size * grown, age, stone.seed, earth);
            }
            for (Veil veil : veils) {
                double height = 0.15D + (HIGH - 0.4D) * rising(veil.start, age) * grown;
                double radius = wide(height) * (0.92D + 0.1D * Math.sin(age * 0.2D + veil.seed));
                Vec3[] points = new Vec3[10];
                for (int i = 0; i < points.length; i++) {
                    double angle = veil.turned + age * veil.speed + i / 9.0D * 2.5D;
                    points[i] = middle.add(around(angle).scale(radius)).add(0.0D, height + 0.16D * Math.sin(angle * 2.0D), 0.0D);
                }
                canvas.band(points, u -> (0.16D + 0.05D * height) * Math.sin(Math.PI * Mth.clamp(u * 0.98D + 0.01D, 0.0D, 1.0D)), u -> 0.62D * grown * near, veil.seed, FireColors.WIND, 6.0D);
            }
        });
        RunicEffects.light(LASTS, 0.0D, (canvas, age, part) -> {
            Vec3 middle = whirl.at(canvas.partialTick);
            double grown = grown(age);
            double near = near(canvas, middle);
            canvas.shine(middle, 2.6D * grown, Canvas.FLAT, SUN, 0.40D * grown * near);
            canvas.glow(middle.add(0.0D, 1.2D, 0.0D), 1.9D * grown, 0xBFD9FF, 0.30D * near);
            for (Line line : lines) {
                double height = 0.08D + (HIGH - 0.1D) * rising(line.start, age) * grown;
                double radius = wide(height) * (0.92D + 0.22D * Math.sin(age * 0.21D + line.turned)) * (0.5D + 0.5D * grown);
                double bend = 0.22D * Math.sin(age * 0.09D + height * 0.9D) * height;
                Vec3[] points = new Vec3[12];
                for (int i = 0; i < points.length; i++) {
                    double angle = line.turned + age * line.speed + i / 11.0D * line.length;
                    points[i] = middle.add(around(angle).scale(radius)).add(bend * 0.35D, height + 0.10D * Math.sin(angle * 2.0D), bend * 0.2D);
                }
                canvas.ribbon(points, line.width, line.color, 0.72D * grown * near, false);
            }
        });
        RunicEffects.every(LASTS, age -> {
            whirl.before = whirl.place;
            whirl.pace = Mth.lerp(0.2D, whirl.pace, age < 8 ? Whirlwind.SLOW_START : Whirlwind.FAST);
            whirl.place = RunicEffects.onGround(whirl.place.add(whirl.ahead.scale(whirl.pace)));
            Vec3 middle = whirl.place;
            if (age < LASTS - 10) {
                for (int i = 0; i < many(3.0D); i++) {
                    Vec3 out = around(some() * Mth.TWO_PI);
                    mist(middle.add(out.scale(0.7D)).add(0.0D, 0.12D, 0.0D), new Vec3(-out.z * 0.17D, 0.03D, out.x * 0.17D), 0.40D);
                }
                for (int i = 0; i < many(2.0D); i++) {
                    Vec3 out = around(some() * Mth.TWO_PI);
                    double height = 0.3D + 5.0D * some();
                    streams(middle.add(out.scale(wide(height))).add(0.0D, height, 0.0D), new Vec3(-out.z * 0.36D, 0.07D, out.x * 0.36D), Tone.WIND.color(age + i), 9.0D, 2.0D);
                }
                if (age % 4 == 0) {
                    stones(middle, 2, 0.18D);
                }
                if (age % 14 == 1) {
                    RunicEffects.sound(middle, SoundEvents.ELYTRA_FLYING, 0.7D, 1.2D);
                }
            }
            if (age == LASTS - 12) {
                windRing(middle.add(0.0D, 1.0D, 0.0D), UP, 0.6D, 3.6D, 12.0D, 0.0D, AIR);
                sparkBall(middle.add(0.0D, 1.6D, 0.0D), 2.4D, 60, Tone.WIND, new Vec3(0.0D, 0.4D, 0.0D), 12.0D);
                puffs(middle, 12, 0.2D);
                RunicEffects.sound(middle, SoundEvents.TRIDENT_RIPTIDE_2, 0.8D, 0.8D);
            }
        });
    }

    /** Right in front of one's own eyes there is less of it. */
    private static double near(Canvas canvas, Vec3 middle) {
        return canvas.view.firstPerson ? Curves.smooth((middle.subtract(canvas.view.eye).horizontalDistance() - 0.8D) / 2.5D) : 1.0D;
    }
}
